package main

import (
	"encoding/json"
	"testing"

	"hanzitracker/nucleo/dicionario"
	"hanzitracker/app_desktop/stt"
)

// TestEscolhaInstaladorIdiomaEspanhol garante que o payload gerado pelo instalador NSIS
// para a opção de espanhol ("es") é decodificado corretamente e aceito como idioma válido.
func TestEscolhaInstaladorIdiomaEspanhol(t *testing.T) {
	conteudoJson := `{"motorOcr":"RapidOCR","motorTts":"","motorStt":"WebSpeech","idiomaTraducao":"es"}`

	var escolha escolhaInstalador
	if err := json.Unmarshal([]byte(conteudoJson), &escolha); err != nil {
		t.Fatalf("falha ao deserializar JSON do instalador: %v", err)
	}

	if escolha.IdiomaTraducao != "es" {
		t.Errorf("esperado idiomaTraducao 'es', obtido %q", escolha.IdiomaTraducao)
	}

	if !dicionario.IdiomaValido(escolha.IdiomaTraducao) {
		t.Errorf("idioma %q deveria ser considerado válido pelo dicionário", escolha.IdiomaTraducao)
	}

	if escolha.MotorStt != "WebSpeech" {
		t.Errorf("esperado motorStt 'WebSpeech', obtido %q", escolha.MotorStt)
	}
}

// TestEscolhaInstaladorIdiomasSuportados verifica que todos os idiomas oferecidos no instalador
// (pt-BR, en, es) são suportados pela aplicação.
func TestEscolhaInstaladorIdiomasSuportados(t *testing.T) {
	idiomasInstalador := []string{"pt-BR", "en", "es"}

	for _, idioma := range idiomasInstalador {
		if !dicionario.IdiomaValido(idioma) {
			t.Errorf("idioma %q esperado pelo instalador não é válido", idioma)
		}
	}
}

// TestEscolhaInstaladorMotoresStt verifica que as opções de STT do instalador (WebSpeech e sidecars)
// são opções reconhecidas pela aplicação.
func TestEscolhaInstaladorMotoresStt(t *testing.T) {
	opcoesStt := []string{"WebSpeech", "Paraformer-ZH", "Zipformer-ZH-Streaming"}

	for _, opcao := range opcoesStt {
		if opcao == "WebSpeech" {
			continue // WebSpeech é nativo da webview/navegador
		}
		if _, ok := stt.ObterMotorSttBaixavel(opcao); !ok {
			t.Errorf("motor de STT %q do instalador não encontrado no catálogo", opcao)
		}
	}
}
