package nucleo

import (
	"unicode/utf8"

	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/dicionario"
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/segmentacao"
)

// ----- Contratos do Pipeline de OCR -----

type OpcoesProcessamentoOcr struct {
	GerarCropBase64    func(caixaCard []float64) string
	SalvarCropsNoBanco bool
}

type ResultadoProcessamentoOcr struct {
	Cards           []FlashcardCard
	Linhas          []LinhaTraduzida
	EntradasPorCard []*dicionario.EntradaDicionario
}



// ----- Processamento Compartilhado (Segmentação, Dicionário e Histórico) -----

// ProcessarResultadosOcr recebe as detecções brutas do motor de OCR da plataforma (sidecar Python
// no desktop, ML Kit no Android), filtra por confiança mínima, segmenta em palavras com Jieba +
// dicionário, gera os cards, atualiza "Já Vistas" e visualizações de OCR.
func (n *Nucleo) ProcessarResultadosOcr(resultados []ResultadoOcr, opcoes OpcoesProcessamentoOcr) ResultadoProcessamentoOcr {
	n.mu.Lock()
	cfg := n.Config
	fingerprintsScanAnterior := n.fingerprintsCropsUltimoScan
	n.mu.Unlock()

	var cards []FlashcardCard
	var linhas []LinhaTraduzida
	var entradasPorCard []*dicionario.EntradaDicionario

	var cropsPendentes []string
	var indicesCardsComCrop []int

	rastreadorVisualizacoes := novoRastreadorVisualizacoesOcr(fingerprintsScanAnterior)

	for _, res := range resultados {
		if res.Confianca < cfg.ConfiancaMinimaOcr {
			continue
		}

		linhas = append(linhas, LinhaTraduzida{
			Texto:    res.Texto,
			Traducao: "",
			Caixa:    res.Caixa,
		})

		refinedPalavras := n.segmentarLinhaOcr(res.Texto)
		totalRunes := 0
		for _, p := range refinedPalavras {
			totalRunes += utf8.RuneCountInString(p)
		}
		offsetRunes := 0

		for _, p := range refinedPalavras {
			_, significados, entradaCedict := n.Dicionario.Leitura(p)
			if entradaCedict != nil {
				p = converterCardParaTipoGerado(cfg, p, entradaCedict)
			}

			caixaCard := SubCaixaDaPalavra(res.Caixa, p, totalRunes, offsetRunes)
			offsetRunes += utf8.RuneCountInString(p)

			_, ehAbrev := dicionario.MapaAbrevParaCompleto[p]
			if utf8.RuneCountInString(p) == 1 && (len(significados) == 0 || ehAbrev) {
				continue
			}

			var base64Img string
			if opcoes.GerarCropBase64 != nil {
				base64Img = opcoes.GerarCropBase64(caixaCard)
			}

			card := n.MontarCardDinamico(p, res.Confianca, caixaCard)
			cards = append(cards, card)
			entradasPorCard = append(entradasPorCard, entradaCedict)

			if opcoes.SalvarCropsNoBanco && base64Img != "" {
				cropsPendentes = append(cropsPendentes, base64Img)
				indicesCardsComCrop = append(indicesCardsComCrop, len(cards)-1)
			}

			progresso.RegistrarVisto(p)
			n.RegistrarHanzisIndividuais(p)
			rastreadorVisualizacoes.registrarOcorrencia(p, base64Img)
		}
	}

	if opcoes.SalvarCropsNoBanco && len(cropsPendentes) > 0 {
		if ids, err := progresso.SalvarImagensSessaoLote(cropsPendentes); err == nil {
			for i, indice := range indicesCardsComCrop {
				cards[indice].ImageId = ids[i]
			}
		}
	}

	_ = progresso.RegistrarVisualizacoesOcr(rastreadorVisualizacoes.palavrasComVisualizacaoNova())

	n.mu.Lock()
	n.fingerprintsCropsUltimoScan = rastreadorVisualizacoes.fingerprintsDoScan()
	n.mu.Unlock()

	return ResultadoProcessamentoOcr{
		Cards:           cards,
		Linhas:          linhas,
		EntradasPorCard: entradasPorCard,
	}
}


// SubCaixaDaPalavra reparte a caixa da linha inteira proporcionalmente à quantidade de caracteres
// da palavra, detectando orientação horizontal vs. vertical pelo aspect ratio.
func SubCaixaDaPalavra(caixaLinha []float64, palavra string, totalRunes, offsetRunes int) []float64 {
	if len(caixaLinha) != 4 || totalRunes <= 0 {
		return caixaLinha
	}

	nRunes := utf8.RuneCountInString(palavra)
	x0 := caixaLinha[0]
	y0 := caixaLinha[1]
	largura := caixaLinha[2] - caixaLinha[0]
	altura := caixaLinha[3] - caixaLinha[1]

	fracInicio := float64(offsetRunes) / float64(totalRunes)
	fracFim := float64(offsetRunes+nRunes) / float64(totalRunes)

	if altura > largura {
		return []float64{x0, y0 + altura*fracInicio, caixaLinha[2], y0 + altura*fracFim}
	}
	return []float64{x0 + largura*fracInicio, y0, x0 + largura*fracFim, caixaLinha[3]}
}



// ----- Helpers Internos -----

func (n *Nucleo) segmentarLinhaOcr(texto string) []string {
	palavras := segmentacao.SegmentarTextoChines(texto)
	var refinadas []string
	for _, p := range palavras {
		if n.Dicionario != nil && n.Dicionario.TemEntrada(p) {
			refinadas = append(refinadas, p)
			continue
		}
		if n.Dicionario != nil {
			refinadas = append(refinadas, n.Dicionario.SegmentarPorDicionario(p)...)
		} else {
			refinadas = append(refinadas, p)
		}
	}
	return refinadas
}


func converterCardParaTipoGerado(cfg config.Config, p string, entrada *dicionario.EntradaDicionario) string {
	tipoGerado := cfg.TipoHanziGerado
	if cfg.TipoHanziExibicao != "" && cfg.TipoHanziExibicao != "ambos" {
		tipoGerado = cfg.TipoHanziExibicao
	}

	if tipoGerado == "simplificado" && entrada.Simplificado != "" {
		return entrada.Simplificado
	}
	if tipoGerado == "tradicional" && entrada.Tradicional != "" {
		return entrada.Tradicional
	}
	return p
}
