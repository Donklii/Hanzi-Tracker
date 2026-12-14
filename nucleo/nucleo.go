package nucleo

import (
	"context"
	"fmt"
	"os"
	"sync"

	"hanzitracker/nucleo/armazenamento"
	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/dicionario"
	"hanzitracker/nucleo/nuvem"
	"hanzitracker/nucleo/progresso"
	"hanzitracker/nucleo/revisao"
	"hanzitracker/nucleo/segmentacao"
)

// ----- Tipos e Opções de Inicialização -----

type OpcoesInicializacao struct {
	PastaDados             string
	CanalAtualizacaoPadrao string
	AbrirNavegador         func(url string)
	AoRecarregarConfig     func(config.Config)
}

type Nucleo struct {
	Config      config.Config
	Dicionario  *dicionario.GerenciadorDicionario
	Frases      *dicionario.GerenciadorFrases
	Compreensao *dicionario.GerenciadorCompreensao
	Revisao     *revisao.GerenciadorRevisao
	Nuvem       *nuvem.Gerenciador

	mu                          sync.RWMutex
	fingerprintsCropsUltimoScan map[string]map[uint64]bool
	historicoRecomendacoes      []string
	historicoRecomendacoesMutex sync.Mutex
	aoRecarregarConfig          func(config.Config)
}



// ----- Ciclo de Vida -----

// Novo inicializa todos os subsistemas compartilhados do núcleo (configuração, dicionário,
// segmentação Jieba, banco SQLite, migrações, frases, revisão e opcionalmente nuvem).
func Novo(opcoes OpcoesInicializacao) (*Nucleo, error) {
	if opcoes.PastaDados != "" {
		armazenamento.DefinirPastaDados(opcoes.PastaDados)
	}

	cfg, err := config.LoadConfig()
	if err != nil {
		fmt.Printf("Erro ao carregar config, usando default: %v\n", err)
		cfg = config.DefaultConfig()
	}

	if cfg.CanalAtualizacao == "" && opcoes.CanalAtualizacaoPadrao != "" {
		cfg.CanalAtualizacao = opcoes.CanalAtualizacaoPadrao
	}

	gerenciadorDicionario, err := dicionario.NovoGerenciadorDicionario(cfg.IdiomaTraducao)
	if err != nil {
		fmt.Printf("Aviso: %v\n", err)
	}

	if errJieba := segmentacao.InitJieba(); errJieba != nil {
		fmt.Printf("Aviso: Falha ao carregar dicionário Jieba: %v\n", errJieba)
	}

	if errDb := progresso.InitDB(); errDb != nil {
		return nil, fmt.Errorf("falha ao inicializar banco de dados SQLite: %w", errDb)
	}

	if corrigidas, invalidas := corrigirVocabularioCorrompido(gerenciadorDicionario); corrigidas > 0 || len(invalidas) > 0 {
		fmt.Printf("Migração de vocabulário (么/幺): %d corrigida(s); %d inválida(s) preservada(s): %v\n",
			corrigidas, len(invalidas), invalidas)
	}

	frases := dicionario.NovoGerenciadorFrases(cfg.IdiomaTraducao)
	frases.RegistrarFonteExtra(carregarFrasesUsuario)

	compreensao := dicionario.NovoGerenciadorCompreensao()
	compreensao.RegistrarFonteExtra(carregarPerguntasCompreensaoUsuario)

	n := &Nucleo{
		Config:             cfg,
		Dicionario:         gerenciadorDicionario,
		Frases:             frases,
		Compreensao:        compreensao,
		aoRecarregarConfig: opcoes.AoRecarregarConfig,
	}
	n.Revisao = revisao.NovoGerenciadorRevisao(n.Dicionario, n.Frases, n.ObterConfig)
	n.Revisao.DefinirGerenciadorCompreensao(n.Compreensao)

	if opcoes.AbrirNavegador != nil {
		n.IniciarNuvem(context.Background(), opcoes.AbrirNavegador)
	}
	return n, nil
}


// Encerrar limpa recursos efêmeros de sessão e dá uma última chance à sincronização na nuvem.
func (n *Nucleo) Encerrar() {
	if n == nil {
		return
	}
	_ = progresso.LimparImagensSessao()
	n.EncerrarNuvem()
	_ = progresso.FecharDB()
}



// ----- Configuração -----

func (n *Nucleo) ObterConfig() config.Config {
	n.mu.RLock()
	defer n.mu.RUnlock()
	return n.Config
}


// RecarregarIdioma recarrega dicionário, acervo de frases e gerenciador de revisão para o idioma escolhido.
func (n *Nucleo) RecarregarIdioma(idioma string) {
	if !dicionario.IdiomaValido(idioma) {
		return
	}

	novoDic, err := dicionario.NovoGerenciadorDicionario(idioma)
	novasFrases := dicionario.NovoGerenciadorFrases(idioma)
	novasFrases.RegistrarFonteExtra(carregarFrasesUsuario)

	n.mu.Lock()
	n.Config.IdiomaTraducao = idioma
	if err == nil && novoDic != nil {
		n.Dicionario = novoDic
	}
	n.Frases = novasFrases
	var temTts, temStt func() bool
	if n.Revisao != nil {
		// Preserva callbacks de áudio da plataforma, caso registrados.
		temTts, temStt = n.Revisao.CapacidadesAudio()
	}
	n.Revisao = revisao.NovoGerenciadorRevisao(n.Dicionario, n.Frases, n.ObterConfig)
	n.Revisao.DefinirGerenciadorCompreensao(n.Compreensao)
	if temTts != nil || temStt != nil {
		n.Revisao.DefinirCapacidadesAudio(temTts, temStt)
	}
	n.mu.Unlock()
}


func (n *Nucleo) SalvarConfig(novaConfig config.Config) error {
	n.mu.Lock()
	n.Config = novaConfig
	n.mu.Unlock()
	return config.SaveConfig(novaConfig)
}


// SubstituirBancoLocal fecha o SQLite, substitui progresso.db pelo arquivo vindo da nuvem e reabre.
func (n *Nucleo) SubstituirBancoLocal(origem string) error {
	if err := progresso.FecharDB(); err != nil {
		return err
	}

	errTroca := os.Rename(origem, armazenamento.CaminhoBanco())
	if err := progresso.InitDB(); err != nil {
		return fmt.Errorf("falha ao reabrir o banco após a troca: %w", err)
	}
	return errTroca
}


// SubstituirConfiguracoesLocais substitui configuracoes.json e recarrega as preferências em memória.
func (n *Nucleo) SubstituirConfiguracoesLocais(origem string) error {
	destino, err := config.GetConfigPath()
	if err != nil {
		return err
	}
	if err := os.Rename(origem, destino); err != nil {
		return err
	}

	novas, err := config.LoadConfig()
	if err != nil {
		return fmt.Errorf("configurações trocadas, mas falhou ao recarregá-las: %w", err)
	}

	n.mu.Lock()
	n.Config = novas
	callback := n.aoRecarregarConfig
	n.mu.Unlock()

	if callback != nil {
		callback(novas)
	}
	return nil
}



// ----- Fontes Extras do Banco -----

func carregarFrasesUsuario() ([]dicionario.Frase, error) {
	salvas, err := progresso.GetFrasesUsuario()
	if err != nil {
		return nil, err
	}

	frases := make([]dicionario.Frase, 0, len(salvas))
	for _, f := range salvas {
		frases = append(frases, dicionario.Frase{
			Chines:      f.Chines,
			Ingles:      f.Ingles,
			Atribuicao:  f.Atribuicao,
			Tema:        f.Tema,
			Dificuldade: f.Dificuldade,
		})
	}
	return frases, nil
}


func carregarPerguntasCompreensaoUsuario() ([]dicionario.PerguntaCompreensao, error) {
	salvas, err := progresso.GetPerguntasCompreensao()
	if err != nil {
		return nil, err
	}

	perguntas := make([]dicionario.PerguntaCompreensao, 0, len(salvas))
	for _, p := range salvas {
		perguntas = append(perguntas, dicionario.PerguntaCompreensao{
			Contexto:              p.Contexto,
			Pergunta:              p.Pergunta,
			Opcoes:                p.Opcoes,
			IndiceRespostaCorreta: p.IndiceRespostaCorreta,
			PerguntaTraduzida:     p.PerguntaTraduzida,
			ContextoTraduzido:     p.ContextoTraduzido,
			Tema:                  p.Tema,
			Dificuldade:           p.Dificuldade,
			Atribuicao:            p.Atribuicao,
			Script:                p.Script,
		})
	}
	return perguntas, nil
}
