package nucleo

import (
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/nucleo/revisao/jornada"
)

// ----- Revisão Geral e por Modo -----

func (n *Nucleo) ObterDadosEscritaHanzi(caractere string) (string, error) {
	return n.Revisao.ObterDadosEscritaHanzi(caractere)
}


func (n *Nucleo) ObterQuestoesRevisao(modo string, quantidade int) ([]revisao.QuestaoRevisao, error) {
	return n.Revisao.ObterQuestoesRevisao(modo, quantidade)
}


func (n *Nucleo) ObterPrimeiraQuestaoRevisao(modo string) (revisao.QuestaoRevisao, error) {
	q, err := n.Revisao.ObterPrimeiraQuestaoRevisao(modo)
	if err != nil || q == nil {
		return revisao.QuestaoRevisao{}, err
	}
	return *q, nil
}


func (n *Nucleo) ObterQuestoesRevisaoComPrimeira(modo string, quantidade int, primeira revisao.QuestaoRevisao) ([]revisao.QuestaoRevisao, error) {
	return n.Revisao.ObterQuestoesRevisaoComPrimeira(modo, quantidade, primeira)
}


func (n *Nucleo) DecomporTextoRevisao(texto string) []revisao.PalavraRevisao {
	return n.Revisao.DecomporTextoRevisao(texto)
}


func (n *Nucleo) ObterFocoRevisao() ([]revisao.ItemFocoRevisao, error) {
	return n.Revisao.ObterFocoRevisao()
}


func (n *Nucleo) AdicionarHanziFoco(texto string) error {
	return n.Revisao.AdicionarHanziFoco(texto)
}


func (n *Nucleo) RemoverHanziFoco(texto string) error {
	return n.Revisao.RemoverHanziFoco(texto)
}


func (n *Nucleo) ObterProgressoRevisaoPalavras(palavras []string) (revisao.ProgressoRevisaoPalavras, error) {
	return n.Revisao.ProgressoPalavras(palavras)
}



// ----- Jornada de Revisão -----

func (n *Nucleo) ObterArvoreJornada() (jornada.Arvore, error) {
	arvore, err := jornada.ObterArvore()
	if err != nil {
		return jornada.Arvore{}, err
	}

	ramos := make([]jornada.Ramo, len(arvore.Ramos))
	for iRamo, ramo := range arvore.Ramos {
		niveis := make([]jornada.Nivel, len(ramo.Niveis))
		for iNivel, nivel := range ramo.Niveis {
			nivel.Revisoes = n.Revisao.RevisoesEfetivas(nivel)
			niveis[iNivel] = nivel
		}
		ramo.Niveis = niveis
		ramos[iRamo] = ramo
	}
	arvore.Ramos = ramos
	return arvore, nil
}


func (n *Nucleo) ObterProgressoJornada() (map[string]int, error) {
	return progresso.ObterProgressoJornada()
}


func (n *Nucleo) ObterQuestoesJornada(nivelId string, revIndex int) ([]revisao.QuestaoRevisao, error) {
	return n.Revisao.ObterQuestoesJornada(nivelId, revIndex)
}


func (n *Nucleo) ObterPrimeiraQuestaoJornada(nivelId string, revIndex int) (revisao.QuestaoRevisao, error) {
	q, err := n.Revisao.ObterPrimeiraQuestaoJornada(nivelId, revIndex)
	if err != nil || q == nil {
		return revisao.QuestaoRevisao{}, err
	}
	return *q, nil
}


func (n *Nucleo) ObterQuestoesJornadaComPrimeira(nivelId string, revIndex int, primeira revisao.QuestaoRevisao) ([]revisao.QuestaoRevisao, error) {
	return n.Revisao.ObterQuestoesJornadaComPrimeira(nivelId, revIndex, primeira)
}


func (n *Nucleo) RegistrarRevisaoJornadaConcluida(nivelId string, revIndex int) error {
	return progresso.RegistrarRevisaoJornada(nivelId, revIndex)
}
