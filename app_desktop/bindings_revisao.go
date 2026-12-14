package main

import (
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/nucleo/revisao/jornada"
)

// ----- Revisão Geral e por Modo -----

func (a *App) ObterDadosEscritaHanzi(caractere string) (string, error) {
	return a.Nucleo.ObterDadosEscritaHanzi(caractere)
}


func (a *App) ObterQuestoesRevisao(modo string, quantidade int) ([]revisao.QuestaoRevisao, error) {
	return a.Nucleo.ObterQuestoesRevisao(modo, quantidade)
}


func (a *App) ObterPrimeiraQuestaoRevisao(modo string) (revisao.QuestaoRevisao, error) {
	return a.Nucleo.ObterPrimeiraQuestaoRevisao(modo)
}


func (a *App) ObterQuestoesRevisaoComPrimeira(modo string, quantidade int, primeira revisao.QuestaoRevisao) ([]revisao.QuestaoRevisao, error) {
	return a.Nucleo.ObterQuestoesRevisaoComPrimeira(modo, quantidade, primeira)
}


func (a *App) DecomporTextoRevisao(texto string) []revisao.PalavraRevisao {
	return a.Nucleo.DecomporTextoRevisao(texto)
}


func (a *App) ObterFocoRevisao() ([]revisao.ItemFocoRevisao, error) {
	return a.Nucleo.ObterFocoRevisao()
}


func (a *App) AdicionarHanziFoco(texto string) error {
	return a.Nucleo.AdicionarHanziFoco(texto)
}


func (a *App) RemoverHanziFoco(texto string) error {
	return a.Nucleo.RemoverHanziFoco(texto)
}


func (a *App) ObterProgressoRevisaoPalavras(palavras []string) (revisao.ProgressoRevisaoPalavras, error) {
	return a.Nucleo.ObterProgressoRevisaoPalavras(palavras)
}



// ----- Jornada de Revisão -----

func (a *App) ObterArvoreJornada() (jornada.Arvore, error) {
	return a.Nucleo.ObterArvoreJornada()
}


func (a *App) ObterProgressoJornada() (map[string]int, error) {
	return progresso.ObterProgressoJornada()
}


func (a *App) ObterQuestoesJornada(nivelId string, revIndex int) ([]revisao.QuestaoRevisao, error) {
	return a.Nucleo.ObterQuestoesJornada(nivelId, revIndex)
}


func (a *App) ObterPrimeiraQuestaoJornada(nivelId string, revIndex int) (revisao.QuestaoRevisao, error) {
	return a.Nucleo.ObterPrimeiraQuestaoJornada(nivelId, revIndex)
}


func (a *App) ObterQuestoesJornadaComPrimeira(nivelId string, revIndex int, primeira revisao.QuestaoRevisao) ([]revisao.QuestaoRevisao, error) {
	return a.Nucleo.ObterQuestoesJornadaComPrimeira(nivelId, revIndex, primeira)
}


func (a *App) RegistrarRevisaoJornadaConcluida(nivelId string, revIndex int) error {
	return a.Nucleo.RegistrarRevisaoJornadaConcluida(nivelId, revIndex)
}
