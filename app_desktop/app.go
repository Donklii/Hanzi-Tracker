package main

import (
	"bytes"
	"context"
	"encoding/base64"
	"encoding/json"
	"fmt"
	"hash/fnv"
	"image"
	"image/png"
	"io"
	"net/http"
	"strings"
	"sync"
	"sync/atomic"
	"time"

	"hanzitracker/nucleo"
	"hanzitracker/app_desktop/overlay"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/app_desktop/atualizacao"

	goRuntime "runtime"
	"github.com/wailsapp/wails/v2/pkg/runtime"
	"hanzitracker/app_desktop/bandeja"
	"hanzitracker/nucleo/config"
	"hanzitracker/app_desktop/tela"
	"hanzitracker/nucleo/dicionario"
	"hanzitracker/app_desktop/ocr"
	"hanzitracker/app_desktop/stt"
	"hanzitracker/app_desktop/tts"
	"hanzitracker/nucleo/nuvem"
	"hanzitracker/nucleo/progresso"
	"hanzitracker/app_desktop/util"
)

// Aliases dos DTOs compartilhados no núcleo (mantêm o contrato JSON/Wails intacto).
type LinhaTraduzida = nucleo.LinhaTraduzida
type InfoCotaTraducao = nucleo.InfoCotaTraducao
type OcrResult = nucleo.ResultadoOcr
type FlashcardCard = nucleo.FlashcardCard

// App struct
type App struct {
	ctx         context.Context
	Nucleo      *nucleo.Nucleo
	Config      config.Config
	Dicionario  *dicionario.GerenciadorDicionario
	Frases      *dicionario.GerenciadorFrases
	Compreensao *dicionario.GerenciadorCompreensao
	revisao     *revisao.GerenciadorRevisao
	atalhos     *util.GerenciadorAtalhos

	// mu protege o estado do último scan (lastCards/lastLinhas/lastImagemPng/lastImageHash) e
	// popupsTodosVisivel — os bindings do Wails rodam em goroutines próprias e o atalho de "pop-up de
	// tudo" chega por outra goroutine ainda (loop.go).
	mu                 sync.RWMutex
	lastImageHash      string
	lastCards          []FlashcardCard
	lastLinhas         []LinhaTraduzida
	lastImagemPng      []byte // última captura JÁ CENSURADA, guardada para o modo resumo do Gemini poder enviar a imagem
	popupsTodosVisivel bool

	// vigia confere, entre um scan e outro, se os cards do último OCR continuam na tela (highlights
	// fantasmas — ver vigia_cards.go). Reconstruído por inteiro a cada scan; o ponteiro é protegido
	// por mu. vigiaMutex serializa os ticks (TryLock: tick atrasado é pulado, nunca enfileirado) e
	// ocrEmAndamento faz o vigia ceder a vez enquanto um scan completo está no meio do caminho.
	vigia          *estadoVigia
	vigiaMutex     sync.Mutex
	ocrEmAndamento atomic.Bool

	// motorOcr é dono do ciclo de vida do processo de OCR (subir/derrubar/trocar). A posse migrou do
	// orquestrador (main.go) para o app para permitir trocar de motor em runtime (Fase 5, Passo 1).
	motorOcr *ocr.GerenciadorMotorOcr

	// motorTts é dono do ciclo de vida do processo de TTS (Kokoro-82M/ChatTTS). Criado
	// PREGUIÇOSAMENTE na primeira leitura em voz alta (garantirMotorTts) — nil até lá. ttsMutex
	// serializa as leituras e protege essa criação (ver tts.go).
	motorTts *tts.GerenciadorMotorTts
	ttsMutex sync.Mutex

	// geracaoTts é o contador de "contexto" das sínteses superáveis da revisão (FalarPinyinRevisao):
	// InvalidarSintesesTts o incrementa quando a revisão muda de questão ou sai, e cada síntese
	// enfileirada que, ao chegar na vez, vê uma geração mais nova é descartada sem sintetizar — assim
	// o motor não mói um backlog de questões que o usuário já passou (ver bindings_audio.go).
	geracaoTts atomic.Int64

	// motorStt é dono do ciclo de vida do processo de STT (Paraformer-ZH…). Criado PREGUIÇOSAMENTE
	// quando a revisão de pronúncia precisa escutar o microfone (garantirMotorStt) — nil até lá.
	// sttMutex serializa as escutas e protege essa criação (ver stt.go). sttParcialParar encerra o
	// laço de polling dos parciais da escuta em andamento (nil quando não há laço; sob sttMutex).
	motorStt        *stt.GerenciadorMotorStt
	sttMutex        sync.Mutex
	sttParcialParar chan struct{}

	// Pré-carregamento do cache de TTS (ver tts_precache.go): sintetiza EM LOTE a fala de todas as
	// palavras dos dicionários. Um lote longo por vez — preCacheTtsAtivo barra reentrância e
	// preCacheTtsCancelar sinaliza o cancelamento cooperativo. Protegidos por preCacheTtsMutex.
	preCacheTtsMutex    sync.Mutex
	preCacheTtsAtivo    bool
	preCacheTtsCancelar chan struct{}

	// nuvem sincroniza o banco de progresso com o Google Drive do usuário (ver bindings_sistema.go).
	nuvem *nuvem.Gerenciador
	tela  *tela.GerenciadorTela

	// Controle de ciclo de vida e estado da atualização automática
	onceIniciarServicos       sync.Once
	sinalVerificacaoInicial   chan struct{}
	fecharSinalVerificacaoOnce sync.Once
	atualizacaoEmAndamento    atomic.Bool
	estadoAtualizacaoMutex    sync.RWMutex
	faseAtualizacao           string // "normal" | "atualizando" | "falhou"
	versaoAlvoAtualizacao     string
	erroAtualizacao           string

	// Gerenciamento da bandeja, fechamento e pop-ups de atividade
	bandeja                          bandeja.Gerenciador
	forcarEncerramento               atomic.Bool
	popupAtividadeJanelaModoCompacto atomic.Bool
	popupAtividadeCancel             chan struct{}
	popupAtividadeMutex              sync.Mutex
	larguraJanelaAnterior            int
	alturaJanelaAnterior             int
	posXJanelaAnterior               int
	posYJanelaAnterior               int
	janelaVisivel                    bool
}

// NewApp creates a new App application struct
func NewApp() *App {
	canalPadrao := atualizacao.CANAL_ESTAVEL
	if atualizacao.CanalDoBuild() == atualizacao.CANAL_DEV {
		canalPadrao = atualizacao.CANAL_DEV
	}

	app := &App{
		sinalVerificacaoInicial: make(chan struct{}),
		faseAtualizacao:         "normal",
	}

	core, err := nucleo.Novo(nucleo.OpcoesInicializacao{
		CanalAtualizacaoPadrao: canalPadrao,
		AoRecarregarConfig: func(novas config.Config) {
			app.Config = novas
			app.AtualizarAtalhosGlobais()
		},
	})
	if err != nil {
		fmt.Printf("Aviso: falha ao inicializar núcleo: %v\n", err)
	}

	app.Nucleo = core
	app.sincronizarCamposNucleo()
	return app
}


func (a *App) sincronizarCamposNucleo() {
	if a.Nucleo == nil {
		return
	}
	a.Config = a.Nucleo.ObterConfig()
	a.Dicionario = a.Nucleo.Dicionario
	a.Frases = a.Nucleo.Frases
	a.Compreensao = a.Nucleo.Compreensao
	a.revisao = a.Nucleo.Revisao
	a.nuvem = a.Nucleo.Nuvem
}

// startup is called when the app starts. The context is saved
// so we can call the runtime methods
func (a *App) startup(ctx context.Context) {
	a.ctx = ctx

	// Verificação inicial síncrona sob orçamento total de 8 segundos.
	ctxVerificacao, cancel := context.WithTimeout(ctx, 8*time.Second)
	defer cancel()

	precisaAtualizar, alvo, motivo := a.verificarAtualizacaoInicial(ctxVerificacao)
	if !precisaAtualizar {
		if motivo != "" {
			fmt.Printf("Atualização automática: %s\n", motivo)
		}
		a.definirFaseAtualizacao("normal", "", "")
		a.liberarSinalVerificacaoInicial()
		a.iniciarServicos()
		return
	}

	fmt.Printf("Atualização automática: nova versão %s encontrada (%s). Baixando atualização…\n", alvo.Manifesto.Versao, alvo.Tag)
	a.definirFaseAtualizacao("atualizando", alvo.Manifesto.Versao, "")
	a.liberarSinalVerificacaoInicial()
	go a.executarAtualizacao(alvo)
}


// iniciarServicos inicializa a tela, os loops de fundo, nuvem, OCR e overlays.
// Protegida por sync.Once para garantir execução única (seja no boot normal ou após falha de atualização).
func (a *App) iniciarServicos() {
	a.onceIniciarServicos.Do(func() {
		a.tela = tela.NovoGerenciadorTela(a.ctx, func() config.Config { return a.Config })
		a.StartBackgroundLoop()
		fmt.Println("Backend Go Inicializado.")

		// Sincronização do banco com o Google Drive (se o usuário conectou; ver nuvem_bindings.go).
		a.iniciarNuvem(a.ctx)

		// Aplica a escolha de motores feita na tela custom do instalador (ver instalador.go), ANTES de
		// resolver/bootstrapar o motor — é o que faz bootstrapMotorPadrao baixar o motor ESCOLHIDO em vez
		// do padrão do catálogo. No-op silencioso em builds de dev (sem instalador, sem marcador).
		a.aplicarEscolhaDoInstalador()

		// O app é dono do processo de OCR (subir/derrubar/trocar). Todo motor é um EXECUTÁVEL — baixado no
		// AppData ou empacotado num bundle ao lado do app; NÃO há mais fallback para `python server.py`
		// (tudo é modular/baixável). motoresocr.ResolverMotorInicial escolhe o motor preferido/padrão
		// instalado ou o bundle; se NADA existe (first-run), o bootstrap baixa+instala+ativa o RapidOCR
		// padrão sozinho.
		a.motorOcr = ocr.NovoGerenciadorMotorOcr()
		if desc, ok := ocr.ResolverMotorInicial(a.Config.MotorOcrAtivo); ok {
			if err := a.motorOcr.Iniciar(desc); err != nil {
				fmt.Printf("Aviso: falha ao subir o backend de OCR: %v\n", err)
			}

			// Espera o motor responder o healthcheck antes de anunciá-lo pronto. Roda em segundo plano
			// para não travar a UI; o frontend ouve "ocr_pronto"/"ocr_indisponivel".
			go func() {
				if err := ocr.AguardarBackend(30 * time.Second); err != nil {
					fmt.Printf("Aviso: motor de OCR indisponível: %v\n", err)
					runtime.EventsEmit(a.ctx, "ocr_indisponivel", err.Error())
					return
				}
				fmt.Println("Motor de OCR pronto (healthcheck ok).")
				runtime.EventsEmit(a.ctx, "ocr_pronto")
			}()

			// Inicializa o overlay embutido.
			overlay.Iniciar()
		} else {
			// First-run: nenhum motor instalado nem em bundle. Baixa o motor padrão (+ overlay) e ativa — tudo
			// em segundo plano; a UI acompanha por "motor_bootstrap_inicio"/"motor_download_progresso"/"ocr_pronto".
			fmt.Println("Nenhum motor de OCR encontrado — iniciando o bootstrap do motor padrão…")
			go a.bootstrapMotorPadrao()
		}

		// Inicialização da bandeja do sistema (se no Windows)
		if goRuntime.GOOS == "windows" {
			a.bandeja = bandeja.NovoGerenciador()
			_ = a.bandeja.Iniciar(bandeja.AcoesBandeja{
				AoAbrir: func() {
					a.RestaurarJanelaPrincipal()
				},
				AoAtividade: func() {
					a.DispararPopupAtividade()
				},
				AoEncerrar: func() {
					a.EncerrarAplicativo()
				},
			})
		}
		a.janelaVisivel = true

		// Inicia o ciclo de atividades espontâneas em segundo plano
		a.IniciarLoopPopupAtividade(a.ctx)
	})
}

// beforeClose intercepta o fechamento da janela para minimizar para a bandeja ou perguntar.
func (a *App) beforeClose(ctx context.Context) (prevent bool) {
	if a.forcarEncerramento.Load() {
		return false
	}

	if a.popupAtividadeJanelaModoCompacto.Load() {
		a.FecharPopupAtividade(false)
		return true
	}

	switch a.Config.AcaoAoFechar {
	case "minimizar":
		a.MinimizarParaBandeja()
		return true
	case "encerrar":
		return false
	default:
		runtime.EventsEmit(ctx, "solicitar_fechamento")
		return true
	}
}

// shutdown is called at termination
func (a *App) shutdown(ctx context.Context) {
	if a.bandeja != nil {
		a.bandeja.Encerrar()
	}
	if a.popupAtividadeCancel != nil {
		close(a.popupAtividadeCancel)
	}

	// Derruba o motor de OCR (e sua árvore) — o app é dono desse processo desde a migração da posse.
	if a.motorOcr != nil {
		a.motorOcr.Encerrar()
	}
	// Derruba o motor de TTS, se alguma leitura em voz alta o subiu nesta sessão (é preguiçoso).
	if a.motorTts != nil {
		a.motorTts.Encerrar()
	}
	// Derruba o motor de STT, se a revisão de pronúncia o subiu nesta sessão (também preguiçoso).
	if a.motorStt != nil {
		a.motorStt.Encerrar()
	}
	overlay.Encerrar()
	if a.atalhos != nil {
		a.atalhos.DesativarTodos()
	}
	if a.Nucleo != nil {
		a.Nucleo.Encerrar()
		return
	}
	progresso.LimparImagensSessao()
	// Depois da limpeza das imagens de sessão, para o snapshot final subir já enxuto.
	a.encerrarNuvem()
}

// GetConfig returns the current configuration
func (a *App) GetConfig() (config.Config, error) {
	if a.Nucleo != nil {
		return a.Nucleo.ObterConfig(), nil
	}
	return a.Config, nil
}

// SaveConfig saves the configuration and updates the App state and global hotkeys dynamically
func (a *App) SaveConfig(newConfig config.Config) error {
	a.Config = newConfig
	a.AtualizarAtalhosGlobais()
	if a.Nucleo != nil {
		return a.Nucleo.SalvarConfig(newConfig)
	}
	return config.SaveConfig(newConfig)
}

// AtualizarAtalhosGlobais ajusta reativamente os atalhos globais do SO.
func (a *App) AtualizarAtalhosGlobais() map[string]string {
	if a.atalhos == nil {
		a.atalhos = util.NovoGerenciadorAtalhos()
	}

	atalhos := map[string]string{
		"atalhoEscanear":           a.Config.AtalhoEscanear,
		"atalhoPopupTodos":         a.Config.AtalhoPopupTodos,
		"atalhoMarcarEstudo":       a.Config.AtalhoMarcarEstudo,
		"atalhoAlternarPopupHover": a.Config.AtalhoAlternarPopupHover,
	}

	handlers := map[string]func(){
		"atalhoEscanear":           func() { runtime.EventsEmit(a.ctx, "trigger_scan") },
		"atalhoPopupTodos":         a.alternarTodosPopups,
		"atalhoMarcarEstudo":       func() { runtime.EventsEmit(a.ctx, "trigger_save") },
		"atalhoAlternarPopupHover": func() { runtime.EventsEmit(a.ctx, "toggle_popup_hover") },
	}

	return a.atalhos.AtualizarAtalhos(atalhos, handlers)
}

// GetLastScreenshot retorna a última imagem escaneada codificada em base64 com prefixo data URI.
// É chamada pelo frontend para exibir o print na seção Descobrimento.
func (a *App) GetLastScreenshot() string {
	a.mu.RLock()
	defer a.mu.RUnlock()
	if len(a.lastImagemPng) == 0 {
		return ""
	}
	encoded := base64.StdEncoding.EncodeToString(a.lastImagemPng)
	return "data:image/png;base64," + encoded
}

// GetCotaTraducao retorna o estado atual da cota de tradução para exibição no frontend.
func (a *App) GetCotaTraducao() InfoCotaTraducao {
	return a.Nucleo.ObterCotaTraducao()
}

// ----- Pop-ups e destaques sobre a tela (overlay nativo) -----

// ShowHoverPopup exibe o card único perto do mouse.
func (a *App) ShowHoverPopup(pinyin, hanzi, sig string, x, y int) {
	overlay.MostrarHover(pinyin, hanzi, sig, x, y)
}

// HideHoverPopup oculta o card único.
func (a *App) HideHoverPopup() {
	overlay.OcultarHover()
}

// alternarTodosPopups liga/desliga a exibição simultânea dos pop-ups de todos os cards atuais.
// Acionado pelo atalho "mostrar pop-up de tudo" (AtalhoPopupTodos).
func (a *App) alternarTodosPopups() {
	a.mu.Lock()
	visivel := a.popupsTodosVisivel
	a.popupsTodosVisivel = !visivel
	a.mu.Unlock()

	if visivel {
		a.ocultarTodosPopups()
		return
	}
	a.mostrarTodosPopups()
}

// mostrarTodosPopups envia todos os cards do último scan ao overlay nativo para exibição simultânea.
// Quando a tradução está ativa e há linhas traduzidas, monta os pop-ups por LINHA (um pop-up por
// linha OCR com a tradução) em vez do modo padrão (um pop-up por palavra com pinyin/significado).
func (a *App) mostrarTodosPopups() {
	bounds := a.limitesMonitorAlvo()
	offX := bounds.Min.X
	offY := bounds.Min.Y

	a.mu.RLock()
	linhasCopia := make([]LinhaTraduzida, len(a.lastLinhas))
	copy(linhasCopia, a.lastLinhas)
	cardsCopia := make([]FlashcardCard, len(a.lastCards))
	copy(cardsCopia, a.lastCards)
	a.mu.RUnlock()

	// Desvio para Gemini: se ativo, tem chave e temos linhas, tentamos exibir pelo Gemini primeiro.
	if a.Config.GeminiAtivo && a.Config.GeminiApiKey != "" && len(linhasCopia) > 0 {
		if a.Config.GeminiPopupResumo {
			if a.mostrarResumoGemini(linhasCopia, offX, offY, bounds.Dx(), bounds.Dy()) {
				return
			}
		} else if a.Config.GeminiPopupLinha {
			if a.mostrarPopupsLinhaGemini(linhasCopia, offX, offY, bounds.Dx(), bounds.Dy()) {
				return
			}
		}
	}

	// Modo LINHA: se a tradução está ativa e há pelo menos uma linha com tradução não-vazia,
	// mostra um pop-up por LINHA (Hanzi = texto original, Sig = tradução, Pinyin = "").
	if !a.Config.GeminiAtivo && a.Config.TraducaoAtiva && a.Config.TraducaoApiKey != "" && len(linhasCopia) > 0 {
		a.traduzirLinhasPendentes(linhasCopia)

		var itens []overlay.ItemPopup
		temTraducao := false
		for i := range linhasCopia {
			l := &linhasCopia[i]
			if l.Traducao == "" {
				continue
			}
			temTraducao = true
			if len(l.Caixa) == 4 {
				itens = append(itens, overlay.ItemPopup{
					Pinyin:     "",
					Hanzi:      "",
					Sig:        l.Traducao,
					SoTraducao: true,
					X0:         int(l.Caixa[0]) + offX,
					Y0:         int(l.Caixa[1]) + offY,
					X1:         int(l.Caixa[2]) + offX,
					Y1:         int(l.Caixa[3]) + offY,
				})
			}
		}

		if temTraducao {
			overlay.MostrarTodos(itens, bounds.Dx(), bounds.Dy())
			return
		}
	}

	// Modo PALAVRA (padrão): um pop-up por palavra com pinyin/significado. Card fantasma (o texto
	// já saiu da tela — ver vigia_cards.go) não gera pop-up.
	var itens []overlay.ItemPopup
	for _, c := range cardsCopia {
		if len(c.Caixa) != 4 || c.Fantasma {
			continue
		}
		itens = append(itens, overlay.ItemPopup{
			Pinyin:     "",
			Hanzi:      "",
			Sig:        strings.Join(c.Significados, ", "),
			SoTraducao: true,
			X0:         int(c.Caixa[0]) + offX,
			Y0:         int(c.Caixa[1]) + offY,
			X1:         int(c.Caixa[2]) + offX,
			Y1:         int(c.Caixa[3]) + offY,
		})
	}

	overlay.MostrarTodos(itens, bounds.Dx(), bounds.Dy())
}

// ocultarTodosPopups remove todos os pop-ups exibidos pelo "mostrar pop-up de tudo".
func (a *App) ocultarTodosPopups() {
	overlay.OcultarTodos()
	overlay.OcultarResumo()
}

// traduzirLinhasPendentes preenche in place a Traducao das linhas com hanzi que ainda não a têm.
func (a *App) traduzirLinhasPendentes(linhas []LinhaTraduzida) {
	a.Nucleo.TraduzirLinhasPendentes(linhas)
}

// ShowHighlight desenha uma borda ao redor de uma área específica
func (a *App) ShowHighlight(x0, y0, x1, y1 int) {
	bounds := a.limitesMonitorAlvo()
	overlay.MostrarDestaque(x0+bounds.Min.X, y0+bounds.Min.Y, x1+bounds.Min.X, y1+bounds.Min.Y)
}

// ShowEstudoHighlights envia molduras azuis para indicar palavras em estudo
func (a *App) ShowEstudoHighlights(boxes [][]float64) {
	overlay.MostrarDestaquesEstudo(a.ajustarCaixasAoMonitor(boxes))
}

// ShowEstudoParcialHighlights envia molduras amarelas para indicar caracteres individuais em estudo dentro de palavras
func (a *App) ShowEstudoParcialHighlights(boxes [][]float64) {
	overlay.MostrarDestaquesEstudoParcial(a.ajustarCaixasAoMonitor(boxes))
}

// ajustarCaixasAoMonitor desloca caixas locais do monitor de captura para coordenadas absolutas de
// tela (multi-monitor: o monitor alvo pode não começar em 0,0).
func (a *App) ajustarCaixasAoMonitor(boxes [][]float64) [][]float64 {
	bounds := a.limitesMonitorAlvo()

	ajustadas := make([][]float64, 0, len(boxes))
	for _, box := range boxes {
		if len(box) != 4 {
			continue
		}
		ajustadas = append(ajustadas, []float64{
			box[0] + float64(bounds.Min.X),
			box[1] + float64(bounds.Min.Y),
			box[2] + float64(bounds.Min.X),
			box[3] + float64(bounds.Min.Y),
		})
	}
	return ajustadas
}

// ----- Captura de tela + OCR -----

// codificadorPng é o encoder compartilhado das capturas e dos crops. BestSpeed porque os PNGs ou
// vão ao sidecar por localhost ou viram crops minúsculos de card — em ambos os casos o tamanho
// extra é irrelevante e a compressão padrão gastava CPU visível a cada scan.
var codificadorPng = png.Encoder{CompressionLevel: png.BestSpeed}
var clienteHttpOcr = &http.Client{}





func (a *App) CaptureAndOCR() ([]FlashcardCard, error) {
	// Sinaliza o scan completo para o vigia de fantasmas ceder a vez (ver vigia_cards.go).
	a.ocrEmAndamento.Store(true)
	defer a.ocrEmAndamento.Store(false)

	// As regiões censuradas são ignoradas aqui: o OCR não lê o preto da censura, e o vigia — o único
	// interessado nelas — recebe as da SUA captura a cada tick.
	img, bounds, _, err := a.tela.CapturarMonitorCensurado()
	if err != nil {
		return nil, err
	}

	// Fingerprint nos PIXELS CRUS (FNV-1a), ANTES de codificar: no auto-scan o caso comum é a tela
	// não ter mudado, e hashear os bytes do RGBA é muito mais barato que pagar a compressão PNG do
	// frame inteiro só para descobrir isso. A censura já foi aplicada acima, então o hash a reflete.
	hasher := fnv.New64a()
	_, _ = hasher.Write(img.Pix)
	hash := fmt.Sprintf("%x", hasher.Sum64())

	a.mu.Lock()
	if a.lastImageHash == hash {
		cards := a.lastCards
		a.mu.Unlock()
		return cards, nil
	}
	a.lastImageHash = hash
	// A tela mudou: o overlay de "pop-up de tudo" ficou obsoleto, então o ocultamos.
	popupsEstavamVisiveis := a.popupsTodosVisivel
	a.popupsTodosVisivel = false
	a.mu.Unlock()

	if popupsEstavamVisiveis {
		a.ocultarTodosPopups()
	}

	// Encode to PNG bytes. BestSpeed: a imagem vai ao sidecar por localhost, então o payload maior
	// não custa nada — e a compressão padrão gastava dezenas de ms de CPU por scan.
	var buf bytes.Buffer
	err = codificadorPng.Encode(&buf, img)
	if err != nil {
		return nil, fmt.Errorf("failed to encode PNG: %w", err)
	}
	imagemPng := append([]byte(nil), buf.Bytes()...)

	results, err := a.enviarParaOcr(&buf, a.ladoMaximoOcr(bounds))
	if err != nil {
		return nil, err
	}

	processado := a.Nucleo.ProcessarResultadosOcr(results, nucleo.OpcoesProcessamentoOcr{
		GerarCropBase64: func(caixaCard []float64) string {
			return a.croparCardEmBase64(img, caixaCard)
		},
		SalvarCropsNoBanco: true,
	})

	vigiaEmConstrucao := &estadoVigia{limites: bounds}
	guardarTemplates := a.Config.RastrearPalavrasPerdidas
	for i, card := range processado.Cards {
		var entradaCedict *dicionario.EntradaDicionario
		if i < len(processado.EntradasPorCard) {
			entradaCedict = processado.EntradasPorCard[i]
		}
		vigiaEmConstrucao.registrarCard(img, i, formasDoHanzi(card.Hanzi, entradaCedict), card.Caixa, guardarTemplates)
	}

	a.mu.Lock()
	a.lastCards = processado.Cards
	a.lastLinhas = processado.Linhas
	a.lastImagemPng = imagemPng
	a.vigia = vigiaEmConstrucao
	a.mu.Unlock()

	if a.ctx != nil {
		runtime.EventsEmit(a.ctx, "ocr_imagem_atualizada")
	}

	return processado.Cards, nil
}


// montarCardDinamico delega ao núcleo a criação de um FlashcardCard consultando dicionário e ranking.
func (a *App) montarCardDinamico(hanzi string, confianca float64, caixa []float64) FlashcardCard {
	return a.Nucleo.MontarCardDinamico(hanzi, confianca, caixa)
}



// enviarParaOcr manda um PNG ao sidecar de OCR com os headers de configuração e devolve as
// detecções decodificadas. ladoMaximo limita o lado maior da imagem no sidecar (0 = sem redução) —
// o scan completo passa a escala configurada, o vigia manda recortes minúsculos sem downscale.
func (a *App) enviarParaOcr(corpoPng *bytes.Buffer, ladoMaximo int) ([]OcrResult, error) {
	req, err := http.NewRequest("POST", ocr.EnderecoBase()+"/api/ocr", corpoPng)
	if err != nil {
		return nil, fmt.Errorf("failed to create request: %w", err)
	}
	req.Header.Set("Content-Type", "application/octet-stream")

	// Inject Config from App
	req.Header.Set("X-Ocr-Model", a.Config.ModeloOcr)
	req.Header.Set("X-Ocr-Device", a.Config.DispositivoOcr)
	req.Header.Set("X-Ocr-Hardware", a.Config.HardwareSelecionado)
	req.Header.Set("X-Ocr-Threads", fmt.Sprintf("%d", a.Config.ThreadsCpuOcr))
	req.Header.Set("X-Ocr-Max-Side", fmt.Sprintf("%d", ladoMaximo))

	resp, err := clienteHttpOcr.Do(req)
	if err != nil {
		return nil, fmt.Errorf("failed to call Python API: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != 200 {
		body, _ := io.ReadAll(resp.Body)
		return nil, fmt.Errorf("API error (%d): %s", resp.StatusCode, string(body))
	}

	var results []OcrResult
	if err := json.NewDecoder(resp.Body).Decode(&results); err != nil {
		return nil, fmt.Errorf("failed to decode JSON response: %w", err)
	}
	return results, nil
}

// ladoMaximoOcr converte a Escala de Resolução configurada (%) no limite do lado maior da captura
// (em px) enviado ao sidecar. 0 = resolução nativa (sem redução).
func (a *App) ladoMaximoOcr(bounds image.Rectangle) int {
	maxSidePct := a.Config.EscalaResolucaoOcr
	if maxSidePct <= 0 || maxSidePct > 100 {
		maxSidePct = 100
	}
	if maxSidePct == 100 {
		return 0
	}

	maior := bounds.Dx()
	if bounds.Dy() > maior {
		maior = bounds.Dy()
	}
	return int(float64(maior) * (float64(maxSidePct) / 100.0))
}

// croparCardEmBase64 recorta a região do card na captura (com o respiro padrão) e devolve o PNG
// em base64 — "" quando a caixa é inválida ou a codificação falha (o card só fica sem imagem).
func (a *App) croparCardEmBase64(img *image.RGBA, caixaCard []float64) string {
	rect, ok := retanguloDoCrop(img.Bounds(), caixaCard)
	if !ok {
		return ""
	}

	var bufImg bytes.Buffer
	if err := codificadorPng.Encode(&bufImg, img.SubImage(rect)); err != nil {
		return ""
	}
	return base64.StdEncoding.EncodeToString(bufImg.Bytes())
}

// Respiro ao redor da caixa do card nos recortes (crop salvo no banco e recorte vigiado).
const RESPIRO_CROP_PX = 10

// retanguloDoCrop devolve o retângulo do recorte de um card (caixa + respiro, contido na imagem).
// É a fonte única da geometria do recorte: o crop do card e o vigia de fantasmas precisam olhar
// exatamente para os mesmos pixels (ver vigia_cards.go). ok=false para caixa inválida/recorte vazio.
func retanguloDoCrop(limites image.Rectangle, caixaCard []float64) (image.Rectangle, bool) {
	if len(caixaCard) != 4 {
		return image.Rectangle{}, false
	}

	rect := image.Rect(
		int(caixaCard[0])-RESPIRO_CROP_PX,
		int(caixaCard[1])-RESPIRO_CROP_PX,
		int(caixaCard[2])+RESPIRO_CROP_PX,
		int(caixaCard[3])+RESPIRO_CROP_PX,
	)
	rect = rect.Intersect(limites) // certifica que não ultrapassa os limites da imagem
	if rect.Empty() {
		return image.Rectangle{}, false
	}
	return rect, true
}

// ----- Getters do último scan -----

func (a *App) GetLastCards() []FlashcardCard {
	a.mu.RLock()
	defer a.mu.RUnlock()
	return a.lastCards
}

// GetSessionImage returns the base64 image from SQLite
func (a *App) GetSessionImage(id int) string {
	base64, err := progresso.GetImagemSessao(id)
	if err != nil {
		return ""
	}
	return base64
}

func (a *App) ehHanziOuPalavraNoDicionario(texto string) bool {
	return a.Nucleo.EhHanziOuPalavraNoDicionario(texto)
}
