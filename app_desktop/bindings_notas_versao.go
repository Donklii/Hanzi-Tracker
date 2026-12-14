package main

import "hanzitracker/nucleo/notasversao"

// ----- Métodos Exportados de Notas de Versão (Bindings do Wails) -----

func (a *App) ObterNotasVersaoNaoVistas() ([]notasversao.Nota, error) {
	return a.Nucleo.ObterNotasVersaoNaoVistas()
}


func (a *App) MarcarNotasVersaoVistas(ids []string) error {
	return a.Nucleo.MarcarNotasVersaoVistas(ids)
}


func (a *App) ObterNotasVersao() ([]notasversao.Nota, error) {
	return a.Nucleo.ObterNotasVersao()
}
