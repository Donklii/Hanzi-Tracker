package ponteandroid

import (
	"encoding/json"
	"strings"
	"testing"

	"hanzitracker/nucleo"
	"hanzitracker/nucleo/armazenamento"
	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/revisao/jornada"
)

func TestPonteAndroidCicloCompleto(t *testing.T) {
	dir := t.TempDir()
	t.Cleanup(func() {
		armazenamento.DefinirPastaDados("")
	})

	ponte, err := Iniciar(dir, nil)
	if err != nil {
		t.Fatalf("Iniciar: %v", err)
	}
	t.Cleanup(func() { ponte.Encerrar() })

	// Configuração
	cfgJson, err := ponte.ObterConfigJson()
	if err != nil {
		t.Fatalf("ObterConfigJson: %v", err)
	}
	var cfg config.Config
	if err := json.Unmarshal([]byte(cfgJson), &cfg); err != nil {
		t.Fatalf("Unmarshal config: %v", err)
	}
	cfg.ConfiancaMinimaOcr = 0.4
	cfgEditada, err := json.Marshal(cfg)
	if err != nil {
		t.Fatalf("Marshal config: %v", err)
	}
	if err := ponte.SalvarConfigJson(string(cfgEditada)); err != nil {
		t.Fatalf("SalvarConfigJson: %v", err)
	}

	// Dicionário + Vocabulário
	if total := ponte.ObterTotalHanzisDicionario(); total <= 0 {
		t.Fatalf("esperava total de hanzis > 0, veio %d", total)
	}
	if err := ponte.AdicionarVocab("你好", "estudo"); err != nil {
		t.Fatalf("AdicionarVocab: %v", err)
	}
	vocabJson, err := ponte.ObterVocabJson()
	if err != nil {
		t.Fatalf("ObterVocabJson: %v", err)
	}
	var vocabs []progresso.Vocab
	if err := json.Unmarshal([]byte(vocabJson), &vocabs); err != nil {
		t.Fatalf("Unmarshal vocab: %v", err)
	}
	if len(vocabs) != 1 || vocabs[0].Hanzi != "你好" {
		t.Fatalf("esperava [你好] no vocab, veio %+v", vocabs)
	}

	// Pipeline OCR compartilhado
	ocrInput, _ := json.Marshal([]nucleo.ResultadoOcr{
		{Texto: "我喜欢学习", Confianca: 0.95, Caixa: []float64{10, 20, 210, 60}},
	})
	ocrResJson, err := ponte.ProcessarOcrJson(string(ocrInput))
	if err != nil {
		t.Fatalf("ProcessarOcrJson: %v", err)
	}
	var ocrRes nucleo.ResultadoProcessamentoOcr
	if err := json.Unmarshal([]byte(ocrResJson), &ocrRes); err != nil {
		t.Fatalf("Unmarshal OCR: %v", err)
	}
	if len(ocrRes.Cards) == 0 || len(ocrRes.Linhas) != 1 {
		t.Fatalf("esperava cards e 1 linha do OCR, veio cards=%d linhas=%d", len(ocrRes.Cards), len(ocrRes.Linhas))
	}

	// Revisão + Jornada + Capacidades de Áudio Android
	ponte.DefinirCapacidadesAudio(false, false)
	arvoreSemAudioJson, err := ponte.ObterArvoreJornadaJson()
	if err != nil {
		t.Fatalf("ObterArvoreJornadaJson sem áudio: %v", err)
	}
	var arvoreSemAudio jornada.Arvore
	if err := json.Unmarshal([]byte(arvoreSemAudioJson), &arvoreSemAudio); err != nil {
		t.Fatalf("Unmarshal arvore sem áudio: %v", err)
	}
	if strings.Contains(arvoreSemAudioJson, `"`+jornada.RevisaoFonetica+`"`) ||
		strings.Contains(arvoreSemAudioJson, `"`+jornada.RevisaoPronuncia+`"`) {
		t.Fatal("com TTS=false e STT=false, fonética e pronúncia não devem aparecer na árvore")
	}

	ponte.DefinirCapacidadesAudio(true, true)
	arvoreComAudioJson, err := ponte.ObterArvoreJornadaJson()
	if err != nil {
		t.Fatalf("ObterArvoreJornadaJson com áudio: %v", err)
	}
	if !strings.Contains(arvoreComAudioJson, `"`+jornada.RevisaoFonetica+`"`) ||
		!strings.Contains(arvoreComAudioJson, `"`+jornada.RevisaoPronuncia+`"`) {
		t.Fatal("com TTS=true e STT=true, fonética e pronúncia devem aparecer na árvore")
	}

	questoesJson, err := ponte.ObterQuestoesRevisaoJson("significado", 8)
	if err != nil {
		t.Fatalf("ObterQuestoesRevisaoJson: %v", err)
	}
	if !strings.HasPrefix(questoesJson, "[") {
		t.Fatalf("esperava array JSON de questões, veio: %s", questoesJson)
	}

	// Notas de versão + Armazenamento
	if _, err := ponte.ObterNotasVersaoJson(); err != nil {
		t.Fatalf("ObterNotasVersaoJson: %v", err)
	}
	usoJson, err := ponte.ObterUsoArmazenamentoJson()
	if err != nil {
		t.Fatalf("ObterUsoArmazenamentoJson: %v", err)
	}
	if !strings.Contains(usoJson, `"banco"`) {
		t.Fatalf("esperava categoria banco em uso de armazenamento, veio: %s", usoJson)
	}
}
