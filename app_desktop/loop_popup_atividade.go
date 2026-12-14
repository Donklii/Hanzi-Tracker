package main

import (
	"context"
	"fmt"
	"math/rand/v2"
	"time"

	wailsRuntime "github.com/wailsapp/wails/v2/pkg/runtime"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/app_desktop/tela"
)

// IniciarLoopPopupAtividade inicia a goroutine responsável por disparar periodicamente
// atividades rápidas em intervalos aleatórios, respeitando se há jogos ou tela cheia.
func (a *App) IniciarLoopPopupAtividade(ctx context.Context) {
	a.popupAtividadeCancel = make(chan struct{})

	go func() {
		for {
			intervalo := a.calcularProximoIntervaloPopup()

			select {
			case <-ctx.Done():
				return
			case <-a.popupAtividadeCancel:
				return
			case <-time.After(intervalo):
			}

			// Se a opção estiver desligada nas configurações, aguarda novo ciclo
			if !a.Config.PopupAtividadeAtivo {
				continue
			}

			// Respeitar jogos ou aplicações em tela cheia (se habilitado)
			if a.Config.PopupAtividadeRespeitarJogos && tela.EmJogoOuTelaCheia() {
				fmt.Println("[Pop-up Atividade] Adiado: jogo ou aplicação em tela cheia detectada.")
				select {
				case <-ctx.Done():
					return
				case <-a.popupAtividadeCancel:
					return
				case <-time.After(2 * time.Minute):
				}
				continue
			}

			// Dispara o pop-up de atividade
			a.DispararPopupAtividade()
		}
	}()
}

// calcularProximoIntervaloPopup calcula um tempo aleatório entre o min e max configurados.
func (a *App) calcularProximoIntervaloPopup() time.Duration {
	minMinutos := a.Config.PopupAtividadeIntervaloMin
	maxMinutos := a.Config.PopupAtividadeIntervaloMax

	if minMinutos <= 0 {
		minMinutos = 15
	}
	if maxMinutos <= 0 || maxMinutos < minMinutos {
		maxMinutos = minMinutos + 20
	}

	delta := maxMinutos - minMinutos
	minutosSorteados := minMinutos
	if delta > 0 {
		minutosSorteados += rand.IntN(delta + 1)
	}

	return time.Duration(minutosSorteados) * time.Minute
}

// DispararPopupAtividade gera uma questão e a exibe no pop-up de atividade rápida.
// Pode ser invocado tanto pelo timer automático quanto manualmente pelo menu da bandeja.
func (a *App) DispararPopupAtividade() {
	if a.revisao == nil {
		return
	}

	questao, err := a.obterQuestaoPopupAtividade()
	if err != nil {
		fmt.Printf("[Pop-up Atividade] Falha ao obter questão: %v\n", err)
		return
	}

	a.popupAtividadeMutex.Lock()
	defer a.popupAtividadeMutex.Unlock()

	// Determina se a janela principal estava minimizada/oculta
	isMinimizada := wailsRuntime.WindowIsMinimised(a.ctx)

	// Se a janela estava oculta na bandeja ou minimizada, entra no modo pop-up compacto flutuante
	if isMinimizada || !a.janelaVisivel {
		a.popupAtividadeJanelaModoCompacto.Store(true)

		w, h := wailsRuntime.WindowGetSize(a.ctx)
		if w > 500 && h > 600 {
			a.larguraJanelaAnterior = w
			a.alturaJanelaAnterior = h
			x, y := wailsRuntime.WindowGetPosition(a.ctx)
			a.posXJanelaAnterior = x
			a.posYJanelaAnterior = y
		}

		larguraPopup := 440
		alturaPopup := 540

		// Posiciona no canto inferior direito do monitor alvo
		monitores := tela.ListarMonitores()
		alvoX, alvoY := 0, 0
		alvoW, alvoH := 1920, 1080
		if len(monitores) > 0 {
			m := monitores[0]
			for _, mon := range monitores {
				if mon.ID == a.Config.MonitorAlvo {
					m = mon
					break
				}
			}
			alvoX = m.X
			alvoY = m.Y
			alvoW = m.Largura
			alvoH = m.Altura
		}

		posX := alvoX + alvoW - larguraPopup - 24
		posY := alvoY + alvoH - alturaPopup - 56

		wailsRuntime.WindowSetSize(a.ctx, larguraPopup, alturaPopup)
		wailsRuntime.WindowSetPosition(a.ctx, posX, posY)
		wailsRuntime.WindowSetAlwaysOnTop(a.ctx, true)
		wailsRuntime.WindowShow(a.ctx)
		wailsRuntime.WindowUnminimise(a.ctx)
	}

	wailsRuntime.EventsEmit(a.ctx, "abrir_popup_atividade", questao)
}

func (a *App) obterQuestaoPopupAtividade() (revisao.QuestaoRevisao, error) {
	modo := a.Config.PopupAtividadeModo
	if modo == "" {
		modo = "significado"
	}

	q, err := a.revisao.ObterPrimeiraQuestaoRevisao(modo)
	if err == nil && q != nil && len(q.Opcoes) > 0 {
		return *q, nil
	}

	// Se não veio com opções ou falhou, tenta o modo significado
	q, err = a.revisao.ObterPrimeiraQuestaoRevisao("significado")
	if err == nil && q != nil && len(q.Opcoes) > 0 {
		return *q, nil
	}

	if q != nil {
		return *q, nil
	}

	return revisao.QuestaoRevisao{}, fmt.Errorf("nenhuma questão pôde ser gerada")
}

// FecharPopupAtividade fecha o pop-up de atividade. Se expandirApp for true,
// restaura a janela para o tamanho normal e abre o app.
func (a *App) FecharPopupAtividade(expandirApp bool) {
	if expandirApp {
		a.RestaurarJanelaPrincipal()
		return
	}

	if a.popupAtividadeJanelaModoCompacto.Load() {
		a.popupAtividadeJanelaModoCompacto.Store(false)
		wailsRuntime.WindowHide(a.ctx)
		wailsRuntime.WindowSetAlwaysOnTop(a.ctx, false)

		largura := a.larguraJanelaAnterior
		altura := a.alturaJanelaAnterior
		if largura < 800 || altura < 600 {
			largura = 1200
			altura = 768
		}
		wailsRuntime.WindowSetSize(a.ctx, largura, altura)
		if a.posXJanelaAnterior > 0 && a.posYJanelaAnterior > 0 {
			wailsRuntime.WindowSetPosition(a.ctx, a.posXJanelaAnterior, a.posYJanelaAnterior)
		} else {
			wailsRuntime.WindowCenter(a.ctx)
		}
		a.janelaVisivel = false
	} else {
		wailsRuntime.EventsEmit(a.ctx, "fechar_popup_atividade_ui")
	}
}

// MinimizarParaBandeja esconde a janela principal do aplicativo e mantém o ícone na bandeja.
func (a *App) MinimizarParaBandeja() {
	a.janelaVisivel = false
	wailsRuntime.WindowHide(a.ctx)
}

// EncerrarAplicativo encerra o aplicativo completamente.
func (a *App) EncerrarAplicativo() {
	a.forcarEncerramento.Store(true)
	wailsRuntime.Quit(a.ctx)
}

// SalvarAcaoAoFechar persiste a preferência de ação ao fechar.
func (a *App) SalvarAcaoAoFechar(acao string) error {
	a.Config.AcaoAoFechar = acao
	return a.SaveConfig(a.Config)
}

// RestaurarJanelaPrincipal restaura a exibição normal da janela do aplicativo.
func (a *App) RestaurarJanelaPrincipal() {
	a.popupAtividadeJanelaModoCompacto.Store(false)
	a.janelaVisivel = true

	largura := a.larguraJanelaAnterior
	altura := a.alturaJanelaAnterior
	if largura < 800 || altura < 600 {
		largura = 1200
		altura = 768
	}
	wailsRuntime.WindowSetSize(a.ctx, largura, altura)
	wailsRuntime.WindowSetAlwaysOnTop(a.ctx, false)
	wailsRuntime.WindowShow(a.ctx)
	wailsRuntime.WindowUnminimise(a.ctx)
	wailsRuntime.EventsEmit(a.ctx, "janela_restaurada")
}
