package nucleo

import (
	"fmt"
	"math"
	"math/rand"
	"sort"
	"strings"
	"time"
	"unicode"
	"unicode/utf8"

	"hanzitracker/nucleo/dicionario"
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/nucleo/segmentacao"
)

// ----- DTOs Compartilhados -----

type LinhaTraduzida struct {
	Texto    string    `json:"texto"`
	Traducao string    `json:"traducao"`
	Caixa    []float64 `json:"caixa"`
}

type ResultadoOcr struct {
	Texto     string    `json:"texto"`
	Confianca float64   `json:"confianca"`
	Caixa     []float64 `json:"caixa"`
}

type FlashcardCard struct {
	Hanzi          string    `json:"hanzi"`
	Pinyin         string    `json:"pinyin"`
	Significados   []string  `json:"significados"`
	Confianca      float64   `json:"confianca"`
	Caixa          []float64 `json:"caixa"`
	ImageId        int       `json:"imageId,omitempty"`
	TipoHanzi      string    `json:"tipoHanzi"`
	PosicaoRanking int       `json:"posicaoRanking"`
	NivelHSK       int       `json:"nivelHSK,omitempty"`
	Fantasma       bool      `json:"fantasma"`
}

type InformacaoExpansao struct {
	PosicaoRanking int    `json:"posicaoRanking"`
	Alternativa    string `json:"alternativa"`
	TipoHanzi      string `json:"tipoHanzi"`
	NivelHSK       int    `json:"nivelHSK,omitempty"`
}

type RecomendacaoBaralho struct {
	Hanzi          string `json:"hanzi"`
	Pinyin         string `json:"pinyin"`
	Significado    string `json:"significado"`
	Motivo         string `json:"motivo"`
	Revelada       bool   `json:"revelada"`
	NivelHSK       int    `json:"nivelHSK,omitempty"`
	PosicaoRanking int    `json:"posicaoRanking,omitempty"`
}

type InfoCotaTraducao struct {
	CaracteresUsados int     `json:"caracteresUsados"`
	CotaTotal        int     `json:"cotaTotal"`
	Percentual       float64 `json:"percentual"`
	AnoMes           string  `json:"anoMes"`
}

type InfoCotaGemini struct {
	RequisicoesUsadas int    `json:"requisicoesUsadas"`
	Data              string `json:"data"`
}



// ----- Consulta ao Dicionário e Texto -----

func (n *Nucleo) BuscarPalavra(palavra string) []dicionario.EntradaDicionario {
	if n.Dicionario == nil {
		return nil
	}
	return n.Dicionario.BuscarPalavra(palavra)
}


func (n *Nucleo) BuscarNoDicionarioGeral(termo string) []FlashcardCard {
	if n.Dicionario == nil {
		return nil
	}

	consultas := n.Dicionario.BuscaGeral(termo)
	resultados := make([]FlashcardCard, 0, len(consultas))

	for _, c := range consultas {
		posicao := n.posicaoRanking(c.Hanzi)
		resultados = append(resultados, FlashcardCard{
			Hanzi:          c.Hanzi,
			Pinyin:         c.Pinyin,
			Significados:   c.Significados,
			Confianca:      1.0,
			TipoHanzi:      c.TipoHanzi,
			PosicaoRanking: posicao,
			NivelHSK:       c.NivelHSK,
		})
	}
	return resultados
}


func (n *Nucleo) BuscarPorPinyin(pinyin string) []string {
	if n.Dicionario == nil {
		return nil
	}

	const maxSugestoes = 30
	res := n.Dicionario.BuscarPorPinyin(pinyin)
	if len(res) > maxSugestoes {
		return res[:maxSugestoes]
	}
	return res
}


func (n *Nucleo) AvaliarTipoHanzi(hanzi string) string {
	if n.Dicionario == nil {
		return ""
	}
	return n.Dicionario.TipoHanzi(hanzi)
}


func (n *Nucleo) ObterInformacaoExpansao(palavra string) InformacaoExpansao {
	info := InformacaoExpansao{}
	if n.Dicionario != nil && n.Dicionario.Banco != nil {
		info.PosicaoRanking = n.posicaoRanking(palavra)
		info.Alternativa = n.Dicionario.Banco.ObterAlternativa(palavra)
		info.TipoHanzi = n.Dicionario.Banco.AvaliarTipoHanzi(palavra)
	}
	if nivel, ok := dicionario.TabelaHSK30[palavra]; ok {
		info.NivelHSK = nivel
	}
	return info
}


func (n *Nucleo) DecomporCaractere(char string) *dicionario.DecomposicaoHanzi {
	if n.Dicionario == nil {
		return nil
	}
	return n.Dicionario.DecomporHanzi(char)
}


func (n *Nucleo) BuscarCaracteresCompostosPor(char string) []string {
	if n.Dicionario == nil {
		return nil
	}
	return n.Dicionario.CompostosPor(char)
}


func (n *Nucleo) CaractereCompleto(abrev string) string {
	if n.Dicionario == nil {
		return ""
	}
	return n.Dicionario.CaractereCompleto(abrev)
}


func (n *Nucleo) ObterTotalHanzisDicionario() int {
	if n.Dicionario == nil {
		return 0
	}
	return n.Dicionario.TotalHanzis()
}


func (n *Nucleo) ConverterTexto(texto, tipo string) string {
	if n.Dicionario == nil {
		return texto
	}
	return n.Dicionario.ConverterTexto(texto, tipo)
}


func (n *Nucleo) SegmentarTexto(texto string) []string {
	if texto == "" {
		return nil
	}

	var resultado []string
	tokensBrutos := segmentacao.SegmentarTodosTokens(texto)
	for _, t := range tokensBrutos {
		if t.EhChines && n.Dicionario != nil {
			resultado = append(resultado, n.Dicionario.SegmentarPorDicionario(t.Texto)...)
			continue
		}
		resultado = append(resultado, t.Texto)
	}
	return resultado
}



// ----- Vocabulário e Progresso -----

func (n *Nucleo) AdicionarVocab(hanzi, status string) error {
	return progresso.AddOuUpdateVocab(hanzi, status)
}


func (n *Nucleo) RemoverVocab(hanzi string) error {
	return progresso.RemoveVocab(hanzi)
}


func (n *Nucleo) ObterVocab() ([]progresso.Vocab, error) {
	v, err := progresso.GetAllVocab()
	if err != nil {
		return nil, err
	}
	return n.preencherDadosVocab(v), nil
}


func (n *Nucleo) MarcarVistoSilencioso(hanzi string) {
	progresso.RegistrarVisto(hanzi)
	n.RegistrarHanzisIndividuais(hanzi)
}


func (n *Nucleo) RegistrarHanzisIndividuais(palavra string) {
	if utf8.RuneCountInString(palavra) <= 1 {
		return
	}

	for _, r := range palavra {
		if !unicode.Is(unicode.Han, r) {
			continue
		}
		progresso.RegistrarVisto(string(r))
	}
}


func (n *Nucleo) ObterSugestoesEstudoOcr() ([]progresso.Vocab, error) {
	sugestoes, err := progresso.ObterSugestoesEstudoOcr()
	if err != nil {
		return nil, err
	}

	filtrado := n.preencherDadosVocab(sugestoes)
	sort.Slice(filtrado, func(i, j int) bool {
		scoreI := calcularPontuacaoSugestao(filtrado[i].VezesVistaOcr, filtrado[i].PosicaoRanking)
		scoreJ := calcularPontuacaoSugestao(filtrado[j].VezesVistaOcr, filtrado[j].PosicaoRanking)
		if scoreI == scoreJ {
			return filtrado[i].VezesVistaOcr > filtrado[j].VezesVistaOcr
		}
		return scoreI > scoreJ
	})
	return filtrado, nil
}


func (n *Nucleo) OcultarSugestoesEstudoOcr(hanzis []string) error {
	return progresso.OcultarSugestoesEstudoOcr(hanzis)
}


func (n *Nucleo) RegistrarRespostaRevisao(hanzi, categoria string, acertou bool) error {
	return progresso.AtualizarAcertosSequencia(hanzi, categoria, acertou)
}


func (n *Nucleo) RegistrarRespostaFrase(palavras []revisao.PalavraRevisao, categorias []string, acertou bool) error {
	vistos := make(map[string]bool)
	for _, p := range palavras {
		if !p.EhChines || p.Texto == "" || vistos[p.Texto] {
			continue
		}
		vistos[p.Texto] = true
		for _, categoria := range categorias {
			if err := progresso.AtualizarAcertosSequencia(p.Texto, categoria, acertou); err != nil {
				return err
			}
		}
	}
	return nil
}


func (n *Nucleo) ObterEstatisticasPalavra(hanzi string) (map[string]int, error) {
	return progresso.ObterEstatisticasPalavra(hanzi)
}


func (n *Nucleo) ObterSugestoesAprendidoLote(palavras []string, modos []string) ([]progresso.Vocab, error) {
	sugs, err := n.Revisao.SugestoesAprendidoComModos(palavras, modos)
	if err != nil {
		return nil, err
	}

	if n.Dicionario == nil {
		return sugs, nil
	}
	for i := range sugs {
		pinyin, significados, _ := n.Dicionario.Leitura(sugs[i].Hanzi)
		sugs[i].Pinyin = pinyin
		sugs[i].Significado = strings.Join(significados, ", ")
	}
	return sugs, nil
}


func (n *Nucleo) ObterImagemSessao(id int) string {
	base64Img, err := progresso.GetImagemSessao(id)
	if err != nil {
		return ""
	}
	return base64Img
}



// ----- Recomendações do Baralho -----

func (n *Nucleo) ObterRecomendacoesBaralho(forcarNovo bool) ([]RecomendacaoBaralho, error) {
	ultimasHanzisSet := make(map[string]bool)

	if !forcarNovo {
		salvas, dataMaisRecente, err := progresso.ObterRecomendacoesBaralhoBanco()
		if err == nil && len(salvas) == 3 && !dataMaisRecente.IsZero() && time.Since(dataMaisRecente) < 24*time.Hour {
			res := make([]RecomendacaoBaralho, len(salvas))
			for i, item := range salvas {
				res[i] = RecomendacaoBaralho{
					Hanzi:       item.Hanzi,
					Pinyin:      item.Pinyin,
					Significado: item.Significado,
					Motivo:      item.Motivo,
					Revelada:    item.Revelada,
				}
				n.EnriquecerRecomendacao(&res[i])
			}
			return res, nil
		}
	} else {
		if salvas, _, err := progresso.ObterRecomendacoesBaralhoBanco(); err == nil {
			for _, item := range salvas {
				ultimasHanzisSet[item.Hanzi] = true
			}
		}
	}

	n.historicoRecomendacoesMutex.Lock()
	for _, h := range n.historicoRecomendacoes {
		ultimasHanzisSet[h] = true
	}
	n.historicoRecomendacoesMutex.Unlock()

	novas, err := n.gerarNovasRecomendacoesBaralho(ultimasHanzisSet)
	if err != nil {
		return nil, err
	}

	n.historicoRecomendacoesMutex.Lock()
	for _, card := range novas {
		n.historicoRecomendacoes = append(n.historicoRecomendacoes, card.Hanzi)
	}
	if len(n.historicoRecomendacoes) > 30 {
		n.historicoRecomendacoes = n.historicoRecomendacoes[len(n.historicoRecomendacoes)-30:]
	}
	n.historicoRecomendacoesMutex.Unlock()

	return novas, nil
}


func (n *Nucleo) VirarCartaBaralho(hanzi string, revelada bool) error {
	return progresso.AtualizarReveladaBaralhoBanco(hanzi, revelada)
}


func (n *Nucleo) EnriquecerRecomendacao(c *RecomendacaoBaralho) {
	if c == nil || c.Hanzi == "" {
		return
	}
	if lvl, ok := dicionario.TabelaHSK30[c.Hanzi]; ok {
		c.NivelHSK = lvl
	}
	c.PosicaoRanking = n.posicaoRanking(c.Hanzi)
	if c.Significado == "" && n.Dicionario != nil {
		_, sigs, _ := n.Dicionario.Leitura(c.Hanzi)
		if len(sigs) > 0 {
			c.Significado = strings.Join(sigs, ", ")
		}
	}
}



// ----- Helpers Compartilhados -----

func ContemHanzi(s string) bool {
	for _, r := range s {
		if unicode.Is(unicode.Han, r) {
			return true
		}
	}
	return false
}


func (n *Nucleo) EhHanziOuPalavraNoDicionario(texto string) bool {
	texto = strings.TrimSpace(texto)
	if texto == "" || !ContemHanzi(texto) || n.Dicionario == nil {
		return false
	}
	return n.Dicionario.TemEntrada(texto)
}


func (n *Nucleo) MontarCardDinamico(hanzi string, confianca float64, caixa []float64) FlashcardCard {
	var pinyin string
	var significados []string
	var tipoHanzi string
	if n.Dicionario != nil {
		pinyin, significados, _ = n.Dicionario.Leitura(hanzi)
		tipoHanzi = n.Dicionario.TipoHanzi(hanzi)
	}

	return FlashcardCard{
		Hanzi:          hanzi,
		Pinyin:         pinyin,
		Significados:   significados,
		Confianca:      confianca,
		Caixa:          caixa,
		TipoHanzi:      tipoHanzi,
		PosicaoRanking: n.posicaoRanking(hanzi),
	}
}


func (n *Nucleo) LimitarHistoricoRecomendacoesParaTeste(itens []string) []string {
	n.historicoRecomendacoesMutex.Lock()
	defer n.historicoRecomendacoesMutex.Unlock()

	n.historicoRecomendacoes = append(n.historicoRecomendacoes, itens...)
	if len(n.historicoRecomendacoes) > 30 {
		n.historicoRecomendacoes = n.historicoRecomendacoes[len(n.historicoRecomendacoes)-30:]
	}
	copia := make([]string, len(n.historicoRecomendacoes))
	copy(copia, n.historicoRecomendacoes)
	return copia
}


func (n *Nucleo) posicaoRanking(palavra string) int {
	if n.Dicionario == nil || n.Dicionario.Banco == nil {
		return 0
	}
	if freq := n.Dicionario.Banco.ObterFrequencia(palavra); freq != nil {
		return freq.Posicao
	}
	return 0
}


func (n *Nucleo) preencherDadosVocab(lista []progresso.Vocab) []progresso.Vocab {
	var filtrado []progresso.Vocab
	for i := range lista {
		if _, ehAbrev := dicionario.MapaAbrevParaCompleto[lista[i].Hanzi]; ehAbrev {
			continue
		}

		if n.Dicionario != nil {
			pinyin, significados, _ := n.Dicionario.Leitura(lista[i].Hanzi)
			lista[i].Pinyin = pinyin
			lista[i].Significado = strings.Join(significados, ", ")
			lista[i].TipoHanzi = n.Dicionario.TipoHanzi(lista[i].Hanzi)
		}
		lista[i].PosicaoRanking = n.posicaoRanking(lista[i].Hanzi)
		filtrado = append(filtrado, lista[i])
	}
	return filtrado
}


func calcularPontuacaoSugestao(vezesVista int, posicaoRanking int) float64 {
	pos := posicaoRanking
	if pos <= 0 {
		pos = 30000
	}
	fatorRanking := 10000.0 / float64(pos+100)
	return float64(vezesVista) * (1.0 + fatorRanking)
}


func (n *Nucleo) gerarNovasRecomendacoesBaralho(ultimasHanzisSet map[string]bool) ([]RecomendacaoBaralho, error) {
	vocabs, err := progresso.GetAllVocab()
	if err != nil {
		vocabs = nil
	}

	excluidasSet := make(map[string]bool)
	aprendidasSet := make(map[string]bool)
	emEstudoSet := make(map[string]bool)

	for h := range ultimasHanzisSet {
		excluidasSet[h] = true
	}
	for _, v := range vocabs {
		if v.Status == "estudo" || v.Status == "aprendido" {
			excluidasSet[v.Hanzi] = true
		}
		if v.Status == "aprendido" {
			aprendidasSet[v.Hanzi] = true
		}
		if v.Status == "estudo" {
			emEstudoSet[v.Hanzi] = true
		}
	}

	aprendidasExpandidasSet := make(map[string]bool)
	for h := range aprendidasSet {
		aprendidasExpandidasSet[h] = true
		if comp, ok := dicionario.MapaAbrevParaCompleto[h]; ok {
			aprendidasExpandidasSet[comp] = true
		}
		for abrev, comp := range dicionario.MapaAbrevParaCompleto {
			if comp == h || abrev == h {
				aprendidasExpandidasSet[abrev] = true
				aprendidasExpandidasSet[comp] = true
			}
		}
		if n.Dicionario != nil {
			if completo := n.Dicionario.CaractereCompleto(h); completo != "" {
				aprendidasExpandidasSet[completo] = true
			}
		}
	}

	usados := make(map[string]bool)
	var resultado []RecomendacaoBaralho

	adicionarCard := func(hanzi, motivo string) bool {
		if hanzi == "" || usados[hanzi] {
			return false
		}
		usados[hanzi] = true
		pinyin, sigs, _ := n.Dicionario.Leitura(hanzi)
		card := RecomendacaoBaralho{
			Hanzi:       hanzi,
			Pinyin:      pinyin,
			Significado: strings.Join(sigs, ", "),
			Motivo:      motivo,
			Revelada:    false,
		}
		n.EnriquecerRecomendacao(&card)
		resultado = append(resultado, card)
		return true
	}

	topFrequentes := n.Dicionario.TopPalavrasFrequentes(500)
	candPalavras := n.Dicionario.TopPalavrasFrequentes(3000)

	// Slot 1: Progressão HSK
	contagemHskUsuario := make(map[int]int)
	for _, v := range vocabs {
		if v.Status == "aprendido" || v.Status == "estudo" {
			if lvl, ok := dicionario.TabelaHSK30[v.Hanzi]; ok && lvl > 0 {
				contagemHskUsuario[lvl]++
			}
		}
	}

	nivelAlvo := 1
	for lvl := 1; lvl <= 6; lvl++ {
		limiar := 70
		if lvl == 1 {
			limiar = 30
		} else if lvl == 2 {
			limiar = 50
		}
		if contagemHskUsuario[lvl] >= limiar {
			nivelAlvo = lvl + 1
		} else {
			nivelAlvo = lvl
			break
		}
	}
	if nivelAlvo > 7 {
		nivelAlvo = 7
	}

	type candidatoSlot struct {
		palavra string
		pos     int
	}
	var candidatosHsk []candidatoSlot

	tentarNivel := func(lvl int) {
		for word, lvlWord := range dicionario.TabelaHSK30 {
			if lvlWord != lvl || excluidasSet[word] || usados[word] {
				continue
			}
			pos := 999999
			if p := n.posicaoRanking(word); p > 0 {
				pos = p
			}
			candidatosHsk = append(candidatosHsk, candidatoSlot{palavra: word, pos: pos})
		}
	}

	tentarNivel(nivelAlvo)
	if len(candidatosHsk) < 5 && nivelAlvo > 1 {
		tentarNivel(nivelAlvo - 1)
	}
	if len(candidatosHsk) < 5 && nivelAlvo < 7 {
		tentarNivel(nivelAlvo + 1)
	}

	if len(candidatosHsk) > 0 {
		sort.Slice(candidatosHsk, func(i, j int) bool {
			return candidatosHsk[i].pos < candidatosHsk[j].pos
		})
		limitePool := 35
		if len(candidatosHsk) < limitePool {
			limitePool = len(candidatosHsk)
		}
		idxSorteado := int(float64(limitePool) * (1.0 - math.Sqrt(rand.Float64())))
		if idxSorteado >= limitePool {
			idxSorteado = limitePool - 1
		}
		escolhido := candidatosHsk[idxSorteado].palavra
		nivelPalavra := dicionario.TabelaHSK30[escolhido]
		adicionarCard(escolhido, fmt.Sprintf("Palavra essencial do HSK %d (alta frequência)", nivelPalavra))
	}

	// Slot 2: Efeito Lego
	type candidatoComposto struct {
		palavra     string
		componentes []string
		pos         int
	}
	var candidatosCompostos []candidatoComposto

	for _, w := range candPalavras {
		if excluidasSet[w] || usados[w] {
			continue
		}

		runas := []rune(w)
		if len(runas) <= 1 {
			continue
		}

		var comps []string
		todosConhecidos := true
		for _, r := range runas {
			charStr := string(r)
			charCompleto := n.Dicionario.CaractereCompleto(charStr)
			if aprendidasExpandidasSet[charStr] || aprendidasExpandidasSet[charCompleto] {
				comps = append(comps, charStr)
				continue
			}

			dec := n.Dicionario.DecomporHanzi(charStr)
			if dec == nil || dec.Decomposicao == "" {
				todosConhecidos = false
				break
			}

			subConhecida := true
			for _, subR := range dec.Decomposicao {
				if !unicode.Is(unicode.Han, subR) {
					continue
				}
				subStr := string(subR)
				subCompl := n.Dicionario.CaractereCompleto(subStr)
				if !aprendidasExpandidasSet[subStr] && !aprendidasExpandidasSet[subCompl] {
					subConhecida = false
					break
				}
			}
			if !subConhecida {
				todosConhecidos = false
				break
			}
			comps = append(comps, charStr)
		}

		if todosConhecidos && len(comps) > 0 {
			pos := 999999
			if p := n.posicaoRanking(w); p > 0 {
				pos = p
			}
			candidatosCompostos = append(candidatosCompostos, candidatoComposto{
				palavra:     w,
				componentes: comps,
				pos:         pos,
			})
			if len(candidatosCompostos) >= 40 {
				break
			}
		}
	}

	if len(candidatosCompostos) > 0 {
		sort.Slice(candidatosCompostos, func(i, j int) bool {
			return candidatosCompostos[i].pos < candidatosCompostos[j].pos
		})
		limitePool := 20
		if len(candidatosCompostos) < limitePool {
			limitePool = len(candidatosCompostos)
		}
		escolhido := candidatosCompostos[rand.Intn(limitePool)]
		adicionarCard(escolhido.palavra, "Composta por caracteres que você já aprendeu: "+strings.Join(escolhido.componentes, ", "))
	} else {
		fundamentais := []string{
			"人", "口", "日", "月", "木", "水", "火", "土", "金", "山",
			"手", "心", "女", "子", "大", "小", "车", "门", "目", "田",
			"白", "马", "言", "力", "方", "生", "中", "天", "文", "年",
		}
		for _, f := range fundamentais {
			if !excluidasSet[f] && !usados[f] {
				adicionarCard(f, "Caractere fundamental: base estrutural de dezenas de palavras no chinês")
				break
			}
		}
	}

	// Slot 3: Imersão Real (OCR) ou Vocabulário Frequente do Cotidiano
	type candidatoOcr struct {
		palavra string
		vistas  int
	}
	var candidatosOcr []candidatoOcr
	for _, v := range vocabs {
		if v.Status == "visto" && v.VezesVistaOcr > 0 && !excluidasSet[v.Hanzi] && !usados[v.Hanzi] {
			candidatosOcr = append(candidatosOcr, candidatoOcr{palavra: v.Hanzi, vistas: v.VezesVistaOcr})
		}
	}

	if len(candidatosOcr) > 0 {
		sort.Slice(candidatosOcr, func(i, j int) bool {
			return candidatosOcr[i].vistas > candidatosOcr[j].vistas
		})
		limitePool := 12
		if len(candidatosOcr) < limitePool {
			limitePool = len(candidatosOcr)
		}
		escolhido := candidatosOcr[rand.Intn(limitePool)]
		adicionarCard(escolhido.palavra, fmt.Sprintf("Vista %d vezes nos seus escaneamentos", escolhido.vistas))
	} else {
		var candidatosFreq []string
		for _, w := range topFrequentes {
			if !excluidasSet[w] && !usados[w] {
				candidatosFreq = append(candidatosFreq, w)
				if len(candidatosFreq) >= 25 {
					break
				}
			}
		}
		if len(candidatosFreq) > 0 {
			adicionarCard(candidatosFreq[rand.Intn(len(candidatosFreq))], "Vocabulário frequente em conversas e mídias do dia a dia")
		}
	}

	// Garantia de 3 cartas
	if len(resultado) < 3 {
		for _, w := range topFrequentes {
			if !excluidasSet[w] && !usados[w] && adicionarCard(w, "Sugerida pelo baralho de vocabulário") && len(resultado) >= 3 {
				break
			}
		}
	}
	if len(resultado) < 3 {
		for _, w := range topFrequentes {
			if !emEstudoSet[w] && !aprendidasSet[w] && !usados[w] && adicionarCard(w, "Sugerida pelo baralho de vocabulário") && len(resultado) >= 3 {
				break
			}
		}
	}

	var itensBanco []progresso.ItemRecomendacaoBaralho
	for _, item := range resultado {
		itensBanco = append(itensBanco, progresso.ItemRecomendacaoBaralho{
			Hanzi:       item.Hanzi,
			Pinyin:      item.Pinyin,
			Significado: item.Significado,
			Motivo:      item.Motivo,
			Revelada:    item.Revelada,
			DataAdd:     time.Now(),
		})
	}
	_ = progresso.SalvarRecomendacoesBaralhoBanco(itensBanco)

	return resultado, nil
}
