package main

import (
	"hanzitracker/nucleo"
	"hanzitracker/nucleo/dicionario"
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/revisao"
)

// Aliases dos DTOs do núcleo (mantêm o contrato Wails/TypeScript intacto).
type InformacaoExpansao = nucleo.InformacaoExpansao
type RecomendacaoBaralho = nucleo.RecomendacaoBaralho



// ----- Bindings de Dicionário e Texto -----

func (a *App) LookupWord(word string) []dicionario.EntradaDicionario {
	return a.Nucleo.BuscarPalavra(word)
}


func (a *App) BuscarNoDicionarioGeral(termo string) []FlashcardCard {
	return a.Nucleo.BuscarNoDicionarioGeral(termo)
}


func (a *App) BuscarPorPinyin(pinyin string) []string {
	return a.Nucleo.BuscarPorPinyin(pinyin)
}


func (a *App) AvaliarTipoHanzi(hanzi string) string {
	return a.Nucleo.AvaliarTipoHanzi(hanzi)
}


func (a *App) ObterInformacaoExpansao(palavra string) InformacaoExpansao {
	return a.Nucleo.ObterInformacaoExpansao(palavra)
}


func (a *App) DecomposeCharacter(char string) *dicionario.DecomposicaoHanzi {
	return a.Nucleo.DecomporCaractere(char)
}


func (a *App) BuscarCaracteresCompostosPor(char string) []string {
	return a.Nucleo.BuscarCaracteresCompostosPor(char)
}


func (a *App) CaractereCompleto(abrev string) string {
	return a.Nucleo.CaractereCompleto(abrev)
}


func (a *App) ObterTotalHanzisDicionario() int {
	return a.Nucleo.ObterTotalHanzisDicionario()
}


func (a *App) ConverterTexto(texto, tipo string) string {
	return a.Nucleo.ConverterTexto(texto, tipo)
}


func (a *App) SegmentarTexto(texto string) []string {
	return a.Nucleo.SegmentarTexto(texto)
}


func contemHanzi(s string) bool {
	return nucleo.ContemHanzi(s)
}



// ----- Bindings de Vocabulário e Progresso -----

func (a *App) AddVocab(hanzi, pinyin, significado, status string) error {
	return a.Nucleo.AdicionarVocab(hanzi, status)
}


func (a *App) RemoveVocab(hanzi string) error {
	return a.Nucleo.RemoverVocab(hanzi)
}


func (a *App) GetVocab() ([]progresso.Vocab, error) {
	return a.Nucleo.ObterVocab()
}


func (a *App) MarcarVistoSilencioso(hanzi string) {
	a.Nucleo.MarcarVistoSilencioso(hanzi)
}


func (a *App) ObterSugestoesEstudoOcr() ([]progresso.Vocab, error) {
	return a.Nucleo.ObterSugestoesEstudoOcr()
}


func (a *App) OcultarSugestoesEstudoOcr(hanzis []string) error {
	return a.Nucleo.OcultarSugestoesEstudoOcr(hanzis)
}


func (a *App) RegistrarRespostaRevisao(hanzi, pinyin, significado, categoria string, acertou bool) error {
	return a.Nucleo.RegistrarRespostaRevisao(hanzi, categoria, acertou)
}


func (a *App) RegistrarRespostaFrase(palavras []revisao.PalavraRevisao, categorias []string, acertou bool) error {
	return a.Nucleo.RegistrarRespostaFrase(palavras, categorias, acertou)
}


func (a *App) ObterEstatisticasPalavra(hanzi string) (map[string]int, error) {
	return a.Nucleo.ObterEstatisticasPalavra(hanzi)
}


func (a *App) ObterSugestoesAprendidoLote(palavras []string, modos []string) ([]progresso.Vocab, error) {
	return a.Nucleo.ObterSugestoesAprendidoLote(palavras, modos)
}



// ----- Recomendações do Baralho -----

func (a *App) ObterRecomendacoesBaralho(forcarNovo bool) ([]RecomendacaoBaralho, error) {
	return a.Nucleo.ObterRecomendacoesBaralho(forcarNovo)
}


func (a *App) VirarCartaBaralho(hanzi string, revelada bool) error {
	return a.Nucleo.VirarCartaBaralho(hanzi, revelada)
}


func (a *App) enriquecerRecomendacao(c *RecomendacaoBaralho) {
	if a.Nucleo == nil {
		(&nucleo.Nucleo{}).EnriquecerRecomendacao(c)
		return
	}
	a.Nucleo.EnriquecerRecomendacao(c)
}
