package main

import "hanzitracker/nucleo/progresso"

// ----- Geração de Frases com IA -----

func (a *App) GerarFrasesComIA(quantidade int) (int, error) {
	return a.Nucleo.GerarFrasesComIA(quantidade)
}


func (a *App) ObterFrasesIA() ([]progresso.FraseUsuario, error) {
	return a.Nucleo.ObterFrasesIA()
}


func (a *App) DescartarFraseIA(chines string) (bool, error) {
	return a.Nucleo.DescartarFraseIA(chines)
}
