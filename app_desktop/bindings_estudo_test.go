package main

import (
	"testing"

	"hanzitracker/nucleo"
)

func TestEnriquecerRecomendacao(t *testing.T) {
	app := &App{Nucleo: &nucleo.Nucleo{}}
	rec := &RecomendacaoBaralho{
		Hanzi: "我",
	}
	app.enriquecerRecomendacao(rec)

	if rec.NivelHSK != 1 {
		t.Errorf("esperava NivelHSK 1 para '我', veio %d", rec.NivelHSK)
	}
}


func TestHistoricoRecomendacoesLimite(t *testing.T) {
	core := &nucleo.Nucleo{}

	itens := make([]string, 0, 35)
	for i := 0; i < 35; i++ {
		itens = append(itens, string(rune('A'+i)))
	}
	historico := core.LimitarHistoricoRecomendacoesParaTeste(itens)

	if len(historico) != 30 {
		t.Errorf("esperava histórico limitado em 30 itens, veio %d", len(historico))
	}
	if historico[0] != "F" {
		t.Errorf("esperava que o primeiro item fosse 'F' após corte, veio %s", historico[0])
	}
}


func TestRecomendacaoEstruturaCampos(t *testing.T) {
	rec := RecomendacaoBaralho{
		Hanzi:          "电脑",
		Pinyin:         "diàn nǎo",
		Significado:    "computador",
		Motivo:         "Palavra essencial do HSK 1",
		Revelada:       false,
		NivelHSK:       1,
		PosicaoRanking: 150,
	}

	if rec.NivelHSK != 1 || rec.PosicaoRanking != 150 {
		t.Errorf("campos NivelHSK ou PosicaoRanking inconsistentes: %+v", rec)
	}
}
