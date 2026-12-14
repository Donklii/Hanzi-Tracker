// Package ponteandroid expõe uma API compatível com `gomobile bind` sobre o núcleo
// compartilhado (`hanzitracker/nucleo`). Todos os tipos complexos cruzam a fronteira JNI como JSON.
package ponteandroid

import (
	"context"
	"encoding/json"
	"fmt"
	"sync/atomic"

	"hanzitracker/nucleo"
	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/nucleo/revisao/busca"
)

// ----- Interfaces e Estrutura Exportada -----

type CallbackNavegador interface {
	AbrirUrl(url string)
}

type Ponte struct {
	core     *nucleo.Nucleo
	cancelar context.CancelFunc
	temTts   atomic.Bool
	temStt   atomic.Bool
}



// ----- Ciclo de Vida -----

// Iniciar inicializa o núcleo na pasta de dados do Android e inicia a sincronização na nuvem.
func Iniciar(pastaDados string, callbackNavegador CallbackNavegador) (*Ponte, error) {
	ctx, cancelar := context.WithCancel(context.Background())

	core, err := nucleo.Novo(nucleo.OpcoesInicializacao{
		PastaDados: pastaDados,
	})
	if err != nil {
		cancelar()
		return nil, err
	}

	ponte := &Ponte{
		core:     core,
		cancelar: cancelar,
	}
	core.Revisao.DefinirCapacidadesAudio(ponte.temTts.Load, ponte.temStt.Load)

	if callbackNavegador != nil {
		core.IniciarNuvem(ctx, func(url string) {
			callbackNavegador.AbrirUrl(url)
		})
	} else {
		core.IniciarNuvem(ctx, func(_ string) {})
	}

	return ponte, nil
}


// Encerrar finaliza a sincronização de nuvem e libera o banco de dados com segurança.
func (p *Ponte) Encerrar() {
	if p == nil {
		return
	}
	if p.cancelar != nil {
		p.cancelar()
	}
	if p.core != nil {
		p.core.Encerrar()
	}
}


// DefinirCapacidadesAudio informa ao núcleo se TTS e STT nativos do Android estão disponíveis.
func (p *Ponte) DefinirCapacidadesAudio(temTts bool, temStt bool) {
	if p == nil {
		return
	}
	p.temTts.Store(temTts)
	p.temStt.Store(temStt)
}


// RegistrarImagensDisponiveisJson registra as palavras que possuem imagem empacotada no app Android.
func (p *Ponte) RegistrarImagensDisponiveisJson(palavrasJson string) error {
	var palavras []string
	if err := json.Unmarshal([]byte(palavrasJson), &palavras); err != nil {
		return fmt.Errorf("json de palavras inválido: %w", err)
	}
	busca.RegistrarImagensDisponiveis(palavras)
	return nil
}



// ----- Configuração -----

func (p *Ponte) ObterConfigJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.ObterConfig())
}


func (p *Ponte) SalvarConfigJson(configJson string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}

	var cfg config.Config
	if err := json.Unmarshal([]byte(configJson), &cfg); err != nil {
		return fmt.Errorf("configuração JSON inválida: %w", err)
	}
	return p.core.SalvarConfig(cfg)
}



// ----- OCR, Tradução e Gemini -----

func (p *Ponte) ProcessarOcrJson(resultadosJson string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}

	var resultados []nucleo.ResultadoOcr
	if err := json.Unmarshal([]byte(resultadosJson), &resultados); err != nil {
		return "", fmt.Errorf("resultados OCR JSON inválidos: %w", err)
	}

	res := p.core.ProcessarResultadosOcr(resultados, nucleo.OpcoesProcessamentoOcr{
		SalvarCropsNoBanco: false,
	})
	return serializarJson(res)
}


func (p *Ponte) TraduzirLinhasJson(linhasJson string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}

	var linhas []nucleo.LinhaTraduzida
	if err := json.Unmarshal([]byte(linhasJson), &linhas); err != nil {
		return "", fmt.Errorf("linhas JSON inválidas: %w", err)
	}

	p.core.TraduzirLinhasPendentes(linhas)
	return serializarJson(linhas)
}


func (p *Ponte) ResumirTelaGemini(linhasJson string, imagemPng []byte) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}

	var linhas []nucleo.LinhaTraduzida
	if err := json.Unmarshal([]byte(linhasJson), &linhas); err != nil {
		return "", fmt.Errorf("linhas JSON inválidas: %w", err)
	}
	return p.core.ResumirTelaComGemini(linhas, imagemPng)
}


func (p *Ponte) TraduzirLinhasGeminiJson(linhasJson string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}

	var linhas []nucleo.LinhaTraduzida
	if err := json.Unmarshal([]byte(linhasJson), &linhas); err != nil {
		return "", fmt.Errorf("linhas JSON inválidas: %w", err)
	}

	traduzidas, err := p.core.TraduzirLinhasComGemini(linhas)
	if err != nil {
		return "", err
	}
	return serializarJson(traduzidas)
}


func (p *Ponte) ObterCotaTraducaoJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.ObterCotaTraducao())
}


func (p *Ponte) ObterCotaGeminiJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.ObterCotaGemini())
}



// ----- Dicionário e Busca -----

func (p *Ponte) BuscarPalavraJson(palavra string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.BuscarPalavra(palavra))
}


func (p *Ponte) BuscarNoDicionarioGeralJson(termo string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.BuscarNoDicionarioGeral(termo))
}


func (p *Ponte) BuscarPorPinyinJson(pinyin string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.BuscarPorPinyin(pinyin))
}


func (p *Ponte) AvaliarTipoHanzi(hanzi string) string {
	if err := p.garantirAtiva(); err != nil {
		return ""
	}
	return p.core.AvaliarTipoHanzi(hanzi)
}


func (p *Ponte) ObterInformacaoExpansaoJson(palavra string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.ObterInformacaoExpansao(palavra))
}


func (p *Ponte) DecomporCaractereJson(caractere string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.DecomporCaractere(caractere))
}


func (p *Ponte) BuscarCaracteresCompostosPorJson(caractere string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.BuscarCaracteresCompostosPor(caractere))
}


func (p *Ponte) CaractereCompleto(abreviacao string) string {
	if err := p.garantirAtiva(); err != nil {
		return ""
	}
	return p.core.CaractereCompleto(abreviacao)
}


func (p *Ponte) ObterTotalHanzisDicionario() int {
	if err := p.garantirAtiva(); err != nil {
		return 0
	}
	return p.core.ObterTotalHanzisDicionario()
}


func (p *Ponte) ConverterTexto(texto string, tipo string) string {
	if err := p.garantirAtiva(); err != nil {
		return texto
	}
	return p.core.ConverterTexto(texto, tipo)
}


func (p *Ponte) SegmentarTextoJson(texto string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.SegmentarTexto(texto))
}



// ----- Vocabulário e Estudos -----

func (p *Ponte) AdicionarVocab(hanzi string, status string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.AdicionarVocab(hanzi, status)
}


func (p *Ponte) RemoverVocab(hanzi string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.RemoverVocab(hanzi)
}


func (p *Ponte) ObterVocabJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	vocab, err := p.core.ObterVocab()
	if err != nil {
		return "", err
	}
	return serializarJson(vocab)
}


func (p *Ponte) MarcarVistoSilencioso(hanzi string) {
	if err := p.garantirAtiva(); err != nil {
		return
	}
	p.core.MarcarVistoSilencioso(hanzi)
}


func (p *Ponte) ObterSugestoesEstudoOcrJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	sugestoes, err := p.core.ObterSugestoesEstudoOcr()
	if err != nil {
		return "", err
	}
	return serializarJson(sugestoes)
}


func (p *Ponte) OcultarSugestoesEstudoOcrJson(hanzisJson string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	var hanzis []string
	if err := json.Unmarshal([]byte(hanzisJson), &hanzis); err != nil {
		return fmt.Errorf("lista de hanzis JSON inválida: %w", err)
	}
	return p.core.OcultarSugestoesEstudoOcr(hanzis)
}


func (p *Ponte) ObterRecomendacoesBaralhoJson(forcarNovo bool) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	baralho, err := p.core.ObterRecomendacoesBaralho(forcarNovo)
	if err != nil {
		return "", err
	}
	return serializarJson(baralho)
}


func (p *Ponte) VirarCartaBaralho(hanzi string, revelada bool) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.VirarCartaBaralho(hanzi, revelada)
}



// ----- Revisão e Jornada -----

func (p *Ponte) ObterDadosEscritaHanzi(caractere string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return p.core.ObterDadosEscritaHanzi(caractere)
}


func (p *Ponte) ObterQuestoesRevisaoJson(modo string, quantidade int) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	questoes, err := p.core.ObterQuestoesRevisao(modo, quantidade)
	if err != nil {
		return "", err
	}
	return serializarJson(questoes)
}


func (p *Ponte) ObterPrimeiraQuestaoRevisaoJson(modo string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	questao, err := p.core.ObterPrimeiraQuestaoRevisao(modo)
	if err != nil {
		return "", err
	}
	return serializarJson(questao)
}


func (p *Ponte) ObterQuestoesRevisaoComPrimeiraJson(modo string, quantidade int, primeiraJson string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	var primeira revisao.QuestaoRevisao
	if err := json.Unmarshal([]byte(primeiraJson), &primeira); err != nil {
		return "", fmt.Errorf("primeira questão JSON inválida: %w", err)
	}
	questoes, err := p.core.ObterQuestoesRevisaoComPrimeira(modo, quantidade, primeira)
	if err != nil {
		return "", err
	}
	return serializarJson(questoes)
}


func (p *Ponte) DecomporTextoRevisaoJson(texto string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.DecomporTextoRevisao(texto))
}


func (p *Ponte) ObterFocoRevisaoJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	foco, err := p.core.ObterFocoRevisao()
	if err != nil {
		return "", err
	}
	return serializarJson(foco)
}


func (p *Ponte) AdicionarHanziFoco(texto string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.AdicionarHanziFoco(texto)
}


func (p *Ponte) RemoverHanziFoco(texto string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.RemoverHanziFoco(texto)
}


func (p *Ponte) RegistrarRespostaRevisao(hanzi string, categoria string, acertou bool) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.RegistrarRespostaRevisao(hanzi, categoria, acertou)
}


func (p *Ponte) RegistrarRespostaFraseJson(palavrasJson string, categoriasJson string, acertou bool) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	var palavras []revisao.PalavraRevisao
	if err := json.Unmarshal([]byte(palavrasJson), &palavras); err != nil {
		return fmt.Errorf("palavras JSON inválidas: %w", err)
	}
	var categorias []string
	if err := json.Unmarshal([]byte(categoriasJson), &categorias); err != nil {
		return fmt.Errorf("categorias JSON inválidas: %w", err)
	}
	return p.core.RegistrarRespostaFrase(palavras, categorias, acertou)
}


func (p *Ponte) ObterEstatisticasPalavraJson(hanzi string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	stats, err := p.core.ObterEstatisticasPalavra(hanzi)
	if err != nil {
		return "", err
	}
	return serializarJson(stats)
}


func (p *Ponte) ObterSugestoesAprendidoLoteJson(palavrasJson string, modosJson string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	var palavras []string
	if err := json.Unmarshal([]byte(palavrasJson), &palavras); err != nil {
		return "", fmt.Errorf("palavras JSON inválidas: %w", err)
	}
	var modos []string
	if err := json.Unmarshal([]byte(modosJson), &modos); err != nil {
		return "", fmt.Errorf("modos JSON inválidos: %w", err)
	}
	sugs, err := p.core.ObterSugestoesAprendidoLote(palavras, modos)
	if err != nil {
		return "", err
	}
	return serializarJson(sugs)
}


func (p *Ponte) ObterProgressoRevisaoPalavrasJson(palavrasJson string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	var palavras []string
	if err := json.Unmarshal([]byte(palavrasJson), &palavras); err != nil {
		return "", fmt.Errorf("palavras JSON inválidas: %w", err)
	}
	prog, err := p.core.ObterProgressoRevisaoPalavras(palavras)
	if err != nil {
		return "", err
	}
	return serializarJson(prog)
}


func (p *Ponte) ObterArvoreJornadaJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	arvore, err := p.core.ObterArvoreJornada()
	if err != nil {
		return "", err
	}
	return serializarJson(arvore)
}


func (p *Ponte) ObterProgressoJornadaJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	prog, err := p.core.ObterProgressoJornada()
	if err != nil {
		return "", err
	}
	return serializarJson(prog)
}


func (p *Ponte) ObterQuestoesJornadaJson(nivelId string, revIndex int) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	questoes, err := p.core.ObterQuestoesJornada(nivelId, revIndex)
	if err != nil {
		return "", err
	}
	return serializarJson(questoes)
}


func (p *Ponte) ObterPrimeiraQuestaoJornadaJson(nivelId string, revIndex int) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	questao, err := p.core.ObterPrimeiraQuestaoJornada(nivelId, revIndex)
	if err != nil {
		return "", err
	}
	return serializarJson(questao)
}


func (p *Ponte) ObterQuestoesJornadaComPrimeiraJson(nivelId string, revIndex int, primeiraJson string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	var primeira revisao.QuestaoRevisao
	if err := json.Unmarshal([]byte(primeiraJson), &primeira); err != nil {
		return "", fmt.Errorf("primeira questão JSON inválida: %w", err)
	}
	questoes, err := p.core.ObterQuestoesJornadaComPrimeira(nivelId, revIndex, primeira)
	if err != nil {
		return "", err
	}
	return serializarJson(questoes)
}


func (p *Ponte) RegistrarRevisaoJornadaConcluida(nivelId string, revIndex int) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.RegistrarRevisaoJornadaConcluida(nivelId, revIndex)
}



// ----- Geração de Conteúdo com IA -----

func (p *Ponte) GerarFrasesComIA(quantidade int) (int, error) {
	if err := p.garantirAtiva(); err != nil {
		return 0, err
	}
	return p.core.GerarFrasesComIA(quantidade)
}


func (p *Ponte) ObterFrasesIAJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	frases, err := p.core.ObterFrasesIA()
	if err != nil {
		return "", err
	}
	return serializarJson(frases)
}


func (p *Ponte) DescartarFraseIA(chines string) (bool, error) {
	if err := p.garantirAtiva(); err != nil {
		return false, err
	}
	return p.core.DescartarFraseIA(chines)
}


func (p *Ponte) GerarPerguntasCompreensaoComIA(quantidade int) (int, error) {
	if err := p.garantirAtiva(); err != nil {
		return 0, err
	}
	return p.core.GerarPerguntasCompreensaoComIA(quantidade)
}


func (p *Ponte) ObterPerguntasCompreensaoIAJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	perguntas, err := p.core.ObterPerguntasCompreensaoIA()
	if err != nil {
		return "", err
	}
	return serializarJson(perguntas)
}


func (p *Ponte) DescartarPerguntaCompreensaoIA(contexto string) (bool, error) {
	if err := p.garantirAtiva(); err != nil {
		return false, err
	}
	return p.core.DescartarPerguntaCompreensaoIA(contexto)
}



// ----- Nuvem (Google Drive) -----

func (p *Ponte) ObterInfoNuvemJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.ObterInfoNuvem())
}


func (p *Ponte) ConectarNuvemJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	info, err := p.core.ConectarNuvem()
	if err != nil {
		return "", err
	}
	return serializarJson(info)
}


func (p *Ponte) ResolverConflitoNuvemJson(escolha string) (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	info, err := p.core.ResolverConflitoNuvem(escolha)
	if err != nil {
		return "", err
	}
	return serializarJson(info)
}


func (p *Ponte) SincronizarNuvemJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	info, err := p.core.SincronizarNuvem()
	if err != nil {
		return "", err
	}
	return serializarJson(info)
}


func (p *Ponte) DesconectarNuvemJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	info, err := p.core.DesconectarNuvem()
	if err != nil {
		return "", err
	}
	return serializarJson(info)
}



// ----- Armazenamento e Notas de Versão -----

func (p *Ponte) ObterUsoArmazenamentoJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	return serializarJson(p.core.ObterUsoArmazenamentoBasico())
}


func (p *Ponte) LimparArmazenamento(chave string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	return p.core.LimparArmazenamentoBasico(chave)
}


func (p *Ponte) ObterNotasVersaoNaoVistasJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	notas, err := p.core.ObterNotasVersaoNaoVistas()
	if err != nil {
		return "", err
	}
	return serializarJson(notas)
}


func (p *Ponte) MarcarNotasVersaoVistasJson(idsJson string) error {
	if err := p.garantirAtiva(); err != nil {
		return err
	}
	var ids []string
	if err := json.Unmarshal([]byte(idsJson), &ids); err != nil {
		return fmt.Errorf("ids JSON inválidos: %w", err)
	}
	return p.core.MarcarNotasVersaoVistas(ids)
}


func (p *Ponte) ObterNotasVersaoJson() (string, error) {
	if err := p.garantirAtiva(); err != nil {
		return "", err
	}
	notas, err := p.core.ObterNotasVersao()
	if err != nil {
		return "", err
	}
	return serializarJson(notas)
}



// ----- Helpers Internos -----

func (p *Ponte) garantirAtiva() error {
	if p == nil || p.core == nil {
		return fmt.Errorf("ponte Android não inicializada")
	}
	return nil
}


func serializarJson(valor any) (string, error) {
	dados, err := json.Marshal(valor)
	if err != nil {
		return "", err
	}
	return string(dados), nil
}
