package nucleo

import (
	"fmt"
	"strings"

	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/dicionario"
	"hanzitracker/nucleo/dicionario/frases/taxonomia"
	"hanzitracker/nucleo/gemini"
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/traducao"
)

// ----- Constantes de Geração com IA -----

const (
	QUANTIDADE_PADRAO_FRASES_IA = 10
	QUANTIDADE_MAXIMA_FRASES_IA = 40
	MAXIMO_ALVOS_FRASES_IA      = 12
	ATRIBUICAO_FRASE_IA         = "Gerada por IA (Gemini)"

	QUANTIDADE_PADRAO_COMPREENSAO_IA = 5
	QUANTIDADE_MAXIMA_COMPREENSAO_IA = 30
	MAXIMO_ALVOS_COMPREENSAO_IA      = 12
	ATRIBUICAO_COMPREENSAO_IA        = "Gerado por IA (Gemini)"
)



// ----- Cotas e Tradução de Linhas -----

func (n *Nucleo) ObterCotaTraducao() InfoCotaTraducao {
	usados, total, pct, anoMes := traducao.InfoCotaParaUI()
	return InfoCotaTraducao{
		CaracteresUsados: usados,
		CotaTotal:        total,
		Percentual:       pct,
		AnoMes:           anoMes,
	}
}


func (n *Nucleo) ObterCotaGemini() InfoCotaGemini {
	usados, data := gemini.InfoCotaParaUI()
	return InfoCotaGemini{
		RequisicoesUsadas: usados,
		Data:              data,
	}
}


// TraduzirLinhasPendentes preenche in place a Traducao das linhas com hanzi que ainda não a têm,
// usando dicionário, cache SQLite e Google Translate em lote.
func (n *Nucleo) TraduzirLinhasPendentes(linhas []LinhaTraduzida) {
	cfg := n.ObterConfig()
	var pendentes []int

	for i := range linhas {
		l := &linhas[i]
		if !ContemHanzi(l.Texto) || l.Traducao != "" {
			continue
		}

		if n.EhHanziOuPalavraNoDicionario(l.Texto) {
			_, significados, _ := n.Dicionario.Leitura(strings.TrimSpace(l.Texto))
			if len(significados) > 0 {
				l.Traducao = significados[0]
				continue
			}
		}

		if cfg.TraducaoUsarCache {
			if cached, achou, err := progresso.BuscarTraducaoCache(l.Texto); err == nil && achou {
				l.Traducao = cached
				continue
			}
		}
		pendentes = append(pendentes, i)
	}

	if len(pendentes) == 0 {
		return
	}
	if cfg.TraducaoPausarPorCota && traducao.CotaExcedida(cfg.TraducaoLimiteCotaPercent) {
		return
	}

	textos := make([]string, len(pendentes))
	totalCaracteres := 0
	for j, idx := range pendentes {
		textos[j] = linhas[idx].Texto
		totalCaracteres += len([]rune(linhas[idx].Texto))
	}

	idiomaAlvo := cfg.IdiomaTraducao
	if idiomaAlvo == "" {
		idiomaAlvo = "pt"
	}

	traducoes, err := traducao.TraduzirLote(cfg.TraducaoApiKey, textos, idiomaAlvo)
	if err != nil {
		fmt.Printf("Aviso: tradução em lote falhou: %v\n", err)
		return
	}
	_ = traducao.RegistrarUso(totalCaracteres)

	for j, idx := range pendentes {
		if traducoes[j] == "" {
			continue
		}
		linhas[idx].Traducao = traducoes[j]
		if cfg.TraducaoUsarCache && !n.EhHanziOuPalavraNoDicionario(linhas[idx].Texto) {
			_ = progresso.SalvarTraducaoCache(linhas[idx].Texto, traducoes[j])
		}
	}
}


// ResumirTelaComGemini gera o resumo da tela/imagem usando a API do Gemini e contabiliza a cota.
func (n *Nucleo) ResumirTelaComGemini(linhas []LinhaTraduzida, imagemPng []byte) (string, error) {
	cfg := n.ObterConfig()
	if cfg.GeminiApiKey == "" {
		return "", fmt.Errorf("configure a chave de API do Gemini antes de resumir")
	}
	if cfg.GeminiPausarPorCota && gemini.CotaExcedida(cfg.GeminiLimiteRequisicoesDia) {
		return "", fmt.Errorf("cota diária do Gemini atingida — aumente o limite nas configurações ou aguarde amanhã")
	}

	var textos []string
	for _, l := range linhas {
		if ContemHanzi(l.Texto) {
			textos = append(textos, l.Texto)
		}
	}
	if len(textos) == 0 {
		return "", fmt.Errorf("nenhum texto em chinês encontrado para resumir")
	}

	var imgEnvio []byte
	if cfg.GeminiEnviarImagem && len(imagemPng) > 0 {
		imgEnvio = imagemPng
	}

	resumo, err := gemini.ResumirTela(cfg.GeminiApiKey, cfg.GeminiModelo, textos, imgEnvio)
	if err != nil {
		return "", err
	}
	_ = gemini.RegistrarRequisicao()
	return resumo, nil
}


// TraduzirLinhasComGemini preenche Traducao nas linhas com hanzi via dicionário, cache ou Gemini.
func (n *Nucleo) TraduzirLinhasComGemini(linhas []LinhaTraduzida) ([]LinhaTraduzida, error) {
	cfg := n.ObterConfig()
	copia := make([]LinhaTraduzida, len(linhas))
	copy(copia, linhas)

	var textosPendentes []string
	pendentesMap := make(map[int]int)

	for i := range copia {
		l := &copia[i]
		if !ContemHanzi(l.Texto) {
			continue
		}

		if n.EhHanziOuPalavraNoDicionario(l.Texto) {
			_, significados, _ := n.Dicionario.Leitura(strings.TrimSpace(l.Texto))
			if len(significados) > 0 {
				l.Traducao = significados[0]
				continue
			}
		}

		if cfg.TraducaoUsarCache {
			if cached, achou, err := progresso.BuscarTraducaoCache(l.Texto); err == nil && achou {
				l.Traducao = cached
				continue
			}
		}

		textosPendentes = append(textosPendentes, l.Texto)
		pendentesMap[len(textosPendentes)] = i
	}

	if len(textosPendentes) == 0 {
		return copia, nil
	}
	if cfg.GeminiPausarPorCota && gemini.CotaExcedida(cfg.GeminiLimiteRequisicoesDia) {
		return copia, fmt.Errorf("cota diária do Gemini atingida")
	}

	mapaTraducoes, err := gemini.TraduzirLinhas(cfg.GeminiApiKey, cfg.GeminiModelo, textosPendentes)
	if err != nil {
		return copia, err
	}
	_ = gemini.RegistrarRequisicao()

	for numL, trad := range mapaTraducoes {
		idxLinha, ok := pendentesMap[numL]
		if !ok {
			continue
		}
		l := &copia[idxLinha]
		l.Traducao = trad
		if cfg.TraducaoUsarCache && !n.EhHanziOuPalavraNoDicionario(l.Texto) {
			_ = progresso.SalvarTraducaoCache(l.Texto, trad)
		}
	}
	return copia, nil
}



// ----- Geração de Frases com IA -----

func (n *Nucleo) GerarFrasesComIA(quantidade int) (int, error) {
	cfg := n.ObterConfig()
	if err := validarProntidaoGemini(cfg); err != nil {
		return 0, err
	}

	quantidade = limitarQuantidade(quantidade, QUANTIDADE_PADRAO_FRASES_IA, QUANTIDADE_MAXIMA_FRASES_IA)
	alvos, err := n.coletarAlvosIa(MAXIMO_ALVOS_FRASES_IA, "antes de gerar frases")
	if err != nil {
		return 0, err
	}

	tipoHanzi := normalizarTipoHanziIa(cfg.TipoHanziExibicao)
	frasesGeradas, err := gemini.GerarFrasesRevisao(
		cfg.GeminiApiKey,
		cfg.GeminiModelo,
		alvos,
		quantidade,
		cfg.RevisaoFiltroTema,
		cfg.RevisaoFiltroDificuldade,
		cfg.RevisaoIaVibe,
		tipoHanzi,
	)
	if err != nil {
		return 0, err
	}
	_ = gemini.RegistrarRequisicao()

	ineditasCount := 0
	for _, f := range frasesGeradas {
		if f.Frase == "" || f.Traducao == "" {
			continue
		}

		temaFinal := resolverTemaIa(cfg.RevisaoFiltroTema, f.Tema)
		dificuldadeFinal := resolverDificuldadeIa(cfg.RevisaoFiltroDificuldade, f.Dificuldade)

		inedita, err := progresso.AddFraseUsuario(f.Frase, f.Traducao, ATRIBUICAO_FRASE_IA, temaFinal, dificuldadeFinal)
		if err != nil {
			return 0, err
		}
		if inedita && n.Frases != nil {
			n.Frases.AdicionarFrase(dicionario.Frase{
				Chines:      f.Frase,
				Ingles:      f.Traducao,
				Atribuicao:  ATRIBUICAO_FRASE_IA,
				Tema:        temaFinal,
				Dificuldade: dificuldadeFinal,
			})
			ineditasCount++
		}
	}
	return ineditasCount, nil
}


func (n *Nucleo) ObterFrasesIA() ([]progresso.FraseUsuario, error) {
	return progresso.GetFrasesUsuario()
}


func (n *Nucleo) DescartarFraseIA(chines string) (bool, error) {
	if chines == "" {
		return false, nil
	}

	removido, err := progresso.RemoverFraseUsuario(chines)
	if err != nil {
		return false, err
	}
	if n.Frases != nil {
		n.Frases.RemoverFrase(chines)
	}
	return removido, nil
}



// ----- Geração de Perguntas de Compreensão com IA -----

func (n *Nucleo) GerarPerguntasCompreensaoComIA(quantidade int) (int, error) {
	cfg := n.ObterConfig()
	if err := validarProntidaoGemini(cfg); err != nil {
		return 0, err
	}

	quantidade = limitarQuantidade(quantidade, QUANTIDADE_PADRAO_COMPREENSAO_IA, QUANTIDADE_MAXIMA_COMPREENSAO_IA)
	alvos, err := n.coletarAlvosIa(MAXIMO_ALVOS_COMPREENSAO_IA, "antes de gerar perguntas")
	if err != nil {
		return 0, err
	}

	tipoHanzi := normalizarTipoHanziIa(cfg.TipoHanziExibicao)
	perguntasGeradas, err := gemini.GerarPerguntasCompreensao(
		cfg.GeminiApiKey,
		cfg.GeminiModelo,
		alvos,
		quantidade,
		cfg.RevisaoFiltroTema,
		cfg.RevisaoFiltroDificuldade,
		cfg.RevisaoIaVibe,
		tipoHanzi,
	)
	if err != nil {
		return 0, err
	}
	_ = gemini.RegistrarRequisicao()

	ineditasCount := 0
	for _, p := range perguntasGeradas {
		if p.Contexto == "" || p.Pergunta == "" || len(p.Opcoes) != 4 {
			continue
		}

		temaFinal := resolverTemaIa(cfg.RevisaoFiltroTema, p.Tema)
		dificuldadeFinal := resolverDificuldadeIa(cfg.RevisaoFiltroDificuldade, p.Dificuldade)

		inedita, err := progresso.AddPerguntaCompreensao(
			p.Contexto,
			p.Pergunta,
			p.Opcoes,
			p.IndiceRespostaCorreta,
			p.PerguntaTraduzida,
			p.ContextoTraduzido,
			temaFinal,
			dificuldadeFinal,
			ATRIBUICAO_COMPREENSAO_IA,
			tipoHanzi,
		)
		if err != nil {
			return 0, err
		}
		if inedita && n.Compreensao != nil {
			n.Compreensao.AdicionarPergunta(dicionario.PerguntaCompreensao{
				Contexto:              p.Contexto,
				Pergunta:              p.Pergunta,
				Opcoes:                p.Opcoes,
				IndiceRespostaCorreta: p.IndiceRespostaCorreta,
				PerguntaTraduzida:     p.PerguntaTraduzida,
				ContextoTraduzido:     p.ContextoTraduzido,
				Tema:                  temaFinal,
				Dificuldade:           dificuldadeFinal,
				Atribuicao:            ATRIBUICAO_COMPREENSAO_IA,
				Script:                tipoHanzi,
			})
			ineditasCount++
		}
	}
	return ineditasCount, nil
}


func (n *Nucleo) ObterPerguntasCompreensaoIA() ([]progresso.PerguntaCompreensaoUsuario, error) {
	return progresso.GetPerguntasCompreensao()
}


func (n *Nucleo) DescartarPerguntaCompreensaoIA(contexto string) (bool, error) {
	if contexto == "" {
		return false, nil
	}

	removido, err := progresso.RemoverPerguntaCompreensao(contexto)
	if err != nil {
		return false, err
	}
	if n.Compreensao != nil {
		n.Compreensao.RemoverPergunta(contexto)
	}
	return removido, nil
}



// ----- Helpers Internos de IA -----

func validarProntidaoGemini(cfg config.Config) error {
	if cfg.GeminiApiKey == "" {
		return fmt.Errorf("configure a chave de API do Gemini na aba Motores antes de gerar exercícios")
	}
	if cfg.GeminiPausarPorCota && gemini.CotaExcedida(cfg.GeminiLimiteRequisicoesDia) {
		return fmt.Errorf("a cota diária de requisições do Gemini foi atingida")
	}
	return nil
}


func limitarQuantidade(quantidade, padrao, maximo int) int {
	if quantidade <= 0 {
		return padrao
	}
	if quantidade > maximo {
		return maximo
	}
	return quantidade
}


func normalizarTipoHanziIa(tipo string) string {
	if tipo == "tradicional" {
		return "tradicional"
	}
	return "simplificado"
}


func resolverTemaIa(filtro, sugerido string) string {
	if filtro != "" {
		return filtro
	}
	if taxonomia.TemaValido(sugerido) {
		return sugerido
	}
	return taxonomia.TEMA_OUTROS
}


func resolverDificuldadeIa(filtro, sugerida string) string {
	if filtro != "" {
		return filtro
	}
	if taxonomia.DificuldadeValida(sugerida) {
		return sugerida
	}
	return "中级"
}


func (n *Nucleo) coletarAlvosIa(maximo int, contextoErro string) ([]gemini.AlvoRevisaoIa, error) {
	palavrasAlvo, err := progresso.ObterFoco()
	if err != nil {
		return nil, err
	}

	if len(palavrasAlvo) == 0 {
		vocabs, errVocab := progresso.GetAllVocab()
		if errVocab != nil {
			return nil, errVocab
		}
		for _, v := range vocabs {
			if v.Status == dicionario.StatusEstudo {
				palavrasAlvo = append(palavrasAlvo, v.Hanzi)
			}
		}
	}

	var alvos []gemini.AlvoRevisaoIa
	for _, p := range palavrasAlvo {
		if len(alvos) >= maximo {
			break
		}
		if n.Dicionario == nil {
			continue
		}
		pinyin, significados, _ := n.Dicionario.Leitura(p)
		if pinyin == "" || len(significados) == 0 {
			continue
		}
		alvos = append(alvos, gemini.AlvoRevisaoIa{
			Hanzi:     p,
			Pinyin:    pinyin,
			Definicao: strings.Join(significados, "; "),
		})
	}

	if len(alvos) == 0 {
		return nil, fmt.Errorf("é preciso ter palavras no grupo de foco ou marcadas como 'em estudo' %s", contextoErro)
	}
	return alvos, nil
}
