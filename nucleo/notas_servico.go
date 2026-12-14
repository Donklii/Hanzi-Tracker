package nucleo

import (
	"fmt"
	"strings"

	"hanzitracker/nucleo/armazenamento"
	"hanzitracker/nucleo/notasversao"
	"hanzitracker/nucleo/progresso"
)

// ----- DTOs de Armazenamento -----

type ItemArmazenamento struct {
	Chave     string `json:"chave"`
	Rotulo    string `json:"rotulo"`
	Descricao string `json:"descricao"`
	Caminho   string `json:"caminho"`
	Bytes     int64  `json:"bytes"`
	Limpavel  bool   `json:"limpavel"`
	Perigoso  bool   `json:"perigoso"`
}



// ----- Notas de Versão -----

func (n *Nucleo) ObterNotasVersaoNaoVistas() ([]notasversao.Nota, error) {
	return notasversao.NaoVistas(n.ObterConfig().IdiomaTraducao)
}


func (n *Nucleo) MarcarNotasVersaoVistas(ids []string) error {
	return notasversao.MarcarVistas(ids)
}


func (n *Nucleo) ObterNotasVersao() ([]notasversao.Nota, error) {
	return notasversao.CarregarNotas(n.ObterConfig().IdiomaTraducao)
}



// ----- Armazenamento Compartilhado (sem dependência de SO desktop) -----

func (n *Nucleo) ObterUsoArmazenamentoBasico() []ItemArmazenamento {
	var itens []ItemArmazenamento

	if tamanhoCacheTraducao, _, _ := progresso.TamanhoCacheTraducao(); tamanhoCacheTraducao > 0 {
		itens = append(itens, ItemArmazenamento{
			Chave:     "cache_traducao",
			Rotulo:    "Cache de Tradução",
			Descricao: "Textos traduzidos para não gastar cota em repetições.",
			Caminho:   armazenamento.CaminhoBanco() + " (Tabela interna)",
			Bytes:     tamanhoCacheTraducao,
			Limpavel:  true,
		})
	}

	if tamanhoCacheTts, _, _ := progresso.TamanhoCacheTts(); tamanhoCacheTts > 0 {
		itens = append(itens, ItemArmazenamento{
			Chave:     "cache_tts",
			Rotulo:    "Cache de Áudio (Voz)",
			Descricao: "Falas já sintetizadas, para repetições saírem instantâneas e sem custo de CPU.",
			Caminho:   armazenamento.PastaCacheAudio(),
			Bytes:     tamanhoCacheTts,
			Limpavel:  true,
		})
	}

	itens = append(itens,
		ItemArmazenamento{
			Chave:     "logs",
			Rotulo:    "Logs de erro",
			Descricao: "Arquivos de log gerados quando algo falha.",
			Caminho:   armazenamento.PastaDados(),
			Bytes:     armazenamento.TamanhoLogs(),
			Limpavel:  true,
		},
		ItemArmazenamento{
			Chave:     "banco",
			Rotulo:    "Banco de vocabulário",
			Descricao: "Suas palavras vistas, em estudo e aprendidas. Apagar zera o progresso!",
			Caminho:   armazenamento.CaminhoBanco(),
			Bytes:     armazenamento.TamanhoCaminho(armazenamento.CaminhoBanco()),
			Limpavel:  true,
			Perigoso:  true,
		},
	)
	return itens
}


func (n *Nucleo) LimparArmazenamentoBasico(chave string) error {
	switch chave {
	case "logs":
		return armazenamento.LimparLogs()
	case "cache_traducao":
		return progresso.LimparCacheTraducao()
	case "cache_tts":
		return progresso.LimparCacheTts()
	case "banco":
		return progresso.LimparVocabulario()
	default:
		return fmt.Errorf("categoria de armazenamento desconhecida: %s", chave)
	}
}


func (n *Nucleo) LimparTodoArmazenamentoBasico() error {
	var erros []string
	for _, chave := range []string{"logs", "cache_traducao", "cache_tts", "banco"} {
		if err := n.LimparArmazenamentoBasico(chave); err != nil {
			erros = append(erros, fmt.Sprintf("%s: %v", chave, err))
		}
	}
	if len(erros) > 0 {
		return fmt.Errorf("alguns itens não puderam ser apagados — %s", strings.Join(erros, "; "))
	}
	return nil
}
