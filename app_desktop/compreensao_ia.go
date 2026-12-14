package main

import "hanzitracker/nucleo/progresso"

// ----- Geração de Perguntas de Compreensão com IA -----

func (a *App) GerarPerguntasCompreensaoComIA(quantidade int) (int, error) {
	return a.Nucleo.GerarPerguntasCompreensaoComIA(quantidade)
}


func (a *App) ObterPerguntasCompreensaoIA() ([]progresso.PerguntaCompreensaoUsuario, error) {
	return a.Nucleo.ObterPerguntasCompreensaoIA()
}


func (a *App) DescartarPerguntaCompreensaoIA(contexto string) (bool, error) {
	return a.Nucleo.DescartarPerguntaCompreensaoIA(contexto)
}
