package nucleo

import (
	"testing"

	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/nucleo/revisao/jornada"
)

func nucleoDeTesteJornada(t *testing.T) *Nucleo {
	t.Helper()

	n := &Nucleo{Config: config.DefaultConfig()}
	n.Revisao = revisao.NovoGerenciadorRevisao(nil, nil, n.ObterConfig)
	return n
}


func contarRevisoes(arvore jornada.Arvore, tipo string) int {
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
	n := nucleoDeTesteJornada(t)
	n.Config.MotorTtsAtivo = "nenhum"
	n.Config.MotorSttAtivo = "nenhum"

	semMotores, err := n.ObterArvoreJornada()
	if err != nil {
		t.Fatalf("ObterArvoreJornada: %v", err)
	}
	if total := contarRevisoes(semMotores, jornada.RevisaoFonetica); total != 0 {
		t.Errorf("sem TTS, a árvore não deveria ter revisão de fonética; veio %d", total)
	}
	if total := contarRevisoes(semMotores, jornada.RevisaoPronuncia); total != 0 {
		t.Errorf("sem STT, a árvore não deveria ter revisão de pronúncia; veio %d", total)
	}

	n.Config.MotorTtsAtivo = "Kokoro-82M"
	n.Config.MotorSttAtivo = "Paraformer-ZH"

	comMotores, err := n.ObterArvoreJornada()
	if err != nil {
		t.Fatalf("ObterArvoreJornada com motores: %v", err)
	}
	if contarRevisoes(comMotores, jornada.RevisaoFonetica) == 0 {
		t.Error("com TTS ativo, a fonética deveria reaparecer na árvore")
	}
	if contarRevisoes(comMotores, jornada.RevisaoPronuncia) == 0 {
		t.Error("com STT ativo, a pronúncia deveria reaparecer na árvore")
	}
}


func TestCapacidadesAudioSobrescrevemConfigNaJornada(t *testing.T) {
	n := nucleoDeTesteJornada(t)
	n.Config.MotorTtsAtivo = "Kokoro-82M"
	n.Config.MotorSttAtivo = "Paraformer-ZH"

	ttsAtivo := false
	sttAtivo := false
	n.Revisao.DefinirCapacidadesAudio(func() bool { return ttsAtivo }, func() bool { return sttAtivo })

	semAudio, err := n.ObterArvoreJornada()
	if err != nil {
		t.Fatalf("ObterArvoreJornada: %v", err)
	}
	if contarRevisoes(semAudio, jornada.RevisaoFonetica) != 0 || contarRevisoes(semAudio, jornada.RevisaoPronuncia) != 0 {
		t.Error("callback false deveria ocultar fonética e pronúncia mesmo com motores desktop no Config")
	}

	ttsAtivo = true
	sttAtivo = true

	comAudio, err := n.ObterArvoreJornada()
	if err != nil {
		t.Fatalf("ObterArvoreJornada com capacidades ativas: %v", err)
	}
	if contarRevisoes(comAudio, jornada.RevisaoFonetica) == 0 || contarRevisoes(comAudio, jornada.RevisaoPronuncia) == 0 {
		t.Error("callback true deveria habilitar fonética e pronúncia sem alterar o Config")
	}
}
