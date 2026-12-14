package main

import (
	"strings"
	"time"

	"hanzitracker/nucleo"
	"hanzitracker/nucleo/gemini"
	"hanzitracker/app_desktop/overlay"
)

// InfoCotaGemini é o DTO exposto ao frontend com o estado de cota de requisições do Gemini.
type InfoCotaGemini = nucleo.InfoCotaGemini

// GetCotaGemini retorna o estado atual da cota do Gemini para exibição no frontend.
func (a *App) GetCotaGemini() InfoCotaGemini {
	return a.Nucleo.ObterCotaGemini()
}

// mostrarResumoGemini exibe um pop-up de resumo da tela gerado pelo Gemini.
func (a *App) mostrarResumoGemini(linhas []LinhaTraduzida, monX, monY, monW, monH int) bool {
	var textos []string
	for _, l := range linhas {
		if contemHanzi(l.Texto) {
			textos = append(textos, l.Texto)
		}
	}

	if len(textos) == 0 {
		return false
	}

	titulo := "Resumo da Tela (Gemini)"
	canto := a.Config.GeminiCantoResumo

	if a.Config.GeminiPausarPorCota && gemini.CotaExcedida(a.Config.GeminiLimiteRequisicoesDia) {
		overlay.MostrarResumo(titulo, "Cota diária do Gemini atingida — aumente o limite nas configurações ou aguarde amanhã.", canto, monX, monY, monW, monH, -1)
		return true
	}

	var imagemPng []byte
	if a.Config.GeminiEnviarImagem {
		a.mu.RLock()
		if len(a.lastImagemPng) > 0 {
			imagemPng = append([]byte(nil), a.lastImagemPng...)
		}
		a.mu.RUnlock()
	}

	// Inicia rotina para enviar e aguardar resposta
	go func() {
		resumoChan := make(chan string, 1)
		errChan := make(chan error, 1)

		go func() {
			resumo, err := gemini.ResumirTela(a.Config.GeminiApiKey, a.Config.GeminiModelo, textos, imagemPng)
			if err != nil {
				errChan <- err
			} else {
				resumoChan <- resumo
			}
		}()

		dots := 1
		direction := 1
		ticker := time.NewTicker(500 * time.Millisecond)
		defer ticker.Stop()

		// Estado inicial
		overlay.MostrarResumo(titulo, "Enviando imagem e textos para o Gemini...", canto, monX, monY, monW, monH, 0)

		for {
			select {
			case err := <-errChan:
				overlay.MostrarResumo(titulo, "Erro ao consultar o Gemini: "+err.Error(), canto, monX, monY, monW, monH, -1)
				return
			case res := <-resumoChan:
				_ = gemini.RegistrarRequisicao()
				overlay.MostrarResumo(titulo, res, canto, monX, monY, monW, monH, -1)
				return
			case <-ticker.C:
				dots += direction
				if dots == 4 {
					dots = 2
					direction = -1
				} else if dots == 0 {
					dots = 2
					direction = 1
				}
				overlay.MostrarResumo(titulo, "Esperando o Gemini responder"+strings.Repeat(".", dots), canto, monX, monY, monW, monH, 0)
			}
		}
	}()

	return true
}

// mostrarPopupsLinhaGemini exibe traduções por linha usando a API do Gemini.
func (a *App) mostrarPopupsLinhaGemini(linhas []LinhaTraduzida, offX, offY, sw, sh int) bool {
	traduzidas, err := a.Nucleo.TraduzirLinhasComGemini(linhas)
	if err != nil {
		// Erros de rede/cota não impedem exibir eventuais linhas já resolvidas via dicionário ou cache.
		_ = err
	}

	var itens []overlay.ItemPopup
	for _, l := range traduzidas {
		if !contemHanzi(l.Texto) || l.Traducao == "" || len(l.Caixa) != 4 {
			continue
		}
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

	if len(itens) == 0 {
		return false
	}

	overlay.MostrarTodos(itens, sw, sh)
	return true
}
