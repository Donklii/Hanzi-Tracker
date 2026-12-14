package main

import (
	"testing"

	"hanzitracker/nucleo"
	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/nucleo/revisao/jornada"
)

func appDeTesteJornada(t *testing.T) *App {
	t.Helper()

	core := &nucleo.Nucleo{Config: config.DefaultConfig()}
	core.Revisao = revisao.NovoGerenciadorRevisao(nil, nil, core.ObterConfig)
	app := &App{
		Nucleo:  core,
		Config:  core.Config,
		revisao: core.Revisao,
	}
	return app
}


func contaRevisoes(arvore jornada.Arvore, tipo string) int {
	total := 0
	for _, ramo := range arvore.Ramos {
		for _, nivel := range ramo.Niveis {
			for _, rev := range nivel.Revisoes {
				if rev == tipo {
					total++
				}
			}
		}
	}
	return total
}


func TestObterArvoreJornadaSubstituiPorMotorSemMutarOhCache(t *testing.T) {
	app := appDeTesteJornada(t)
	app.Nucleo.Config.MotorTtsAtivo = "nenhum"
	app.Nucleo.Config.MotorSttAtivo = "nenhum"

	semMotores, err := app.ObterArvoreJornada()
	if err != nil {
		t.Fatalf("ObterArvoreJornada: %v", err)
	}
	if n := contaRevisoes(semMotores, jornada.RevisaoFonetica); n != 0 {
		t.Errorf("sem TTS, a árvore não deveria ter revisão de fonética; veio %d", n)
	}
	if n := contaRevisoes(semMotores, jornada.RevisaoPronuncia); n != 0 {
		t.Errorf("sem STT, a árvore não deveria ter revisão de pronúncia; veio %d", n)
	}

	app.Nucleo.Config.MotorTtsAtivo = "Kokoro-82M"
	app.Nucleo.Config.MotorSttAtivo = "Paraformer-ZH"

	comMotores, err := app.ObterArvoreJornada()
	if err != nil {
		t.Fatalf("ObterArvoreJornada com motores: %v", err)
	}
	if contaRevisoes(comMotores, jornada.RevisaoFonetica) == 0 {
		t.Error("com TTS ativo, a fonética deveria reaparecer na árvore (o cache foi mutado?)")
	}
	if contaRevisoes(comMotores, jornada.RevisaoPronuncia) == 0 {
		t.Error("com STT ativo, a pronúncia deveria reaparecer na árvore (o cache foi mutado?)")
	}

	for iRamo, ramo := range semMotores.Ramos {
		for iNivel, nivel := range ramo.Niveis {
			outro := comMotores.Ramos[iRamo].Niveis[iNivel]
			if len(nivel.Revisoes) != len(outro.Revisoes) {
				t.Errorf("nível %q mudou de tamanho entre as configurações: %d vs %d",
					nivel.Id, len(nivel.Revisoes), len(outro.Revisoes))
			}
			if nivel.Id == "" {
				t.Errorf("nível sem id no ramo %q — o frontend não teria como registrar o progresso", ramo.Id)
			}
		}
	}
}
