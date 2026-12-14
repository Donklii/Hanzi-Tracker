package nucleo

import (
	"context"
	"fmt"
	"time"

	"hanzitracker/nucleo/armazenamento"
	"hanzitracker/nucleo/config"
	"hanzitracker/nucleo/nuvem"
	"hanzitracker/nucleo/progresso"
)

// ----- Sincronização na Nuvem (Google Drive) -----

func (n *Nucleo) IniciarNuvem(ctx context.Context, abrirNavegador func(url string)) {
	if n.Nuvem != nil {
		return
	}

	n.Nuvem = nuvem.NovoGerenciador(nuvem.Dependencias{
		AbrirNavegador:          abrirNavegador,
		CaminhoBanco:            armazenamento.CaminhoBanco,
		ExportarSnapshot:        progresso.ExportarSnapshot,
		SubstituirBanco:         n.SubstituirBancoLocal,
		CaminhoConfiguracoes:    caminhoConfiguracoesLocais,
		SubstituirConfiguracoes: n.SubstituirConfiguracoesLocais,
	})
	go n.Nuvem.LoopSincronizacao(ctx, 5*time.Minute)
}


func (n *Nucleo) EncerrarNuvem() {
	if n.Nuvem == nil {
		return
	}

	feito := make(chan struct{})
	go func() {
		n.Nuvem.SincronizarSeMudou()
		close(feito)
	}()

	select {
	case <-feito:
	case <-time.After(30 * time.Second):
		fmt.Println("Aviso: a sincronização final com o Drive não terminou a tempo — fica para a próxima abertura.")
	}
}


func (n *Nucleo) ObterInfoNuvem() nuvem.Info {
	if n.Nuvem == nil {
		return nuvem.Info{Estado: "desconectado"}
	}
	return n.Nuvem.Info()
}


func (n *Nucleo) ConectarNuvem() (nuvem.Info, error) {
	if n.Nuvem == nil {
		return nuvem.Info{Estado: "desconectado"}, fmt.Errorf("serviço de nuvem não inicializado")
	}
	return n.Nuvem.Conectar()
}


func (n *Nucleo) ResolverConflitoNuvem(escolha string) (nuvem.Info, error) {
	if n.Nuvem == nil {
		return nuvem.Info{Estado: "desconectado"}, fmt.Errorf("serviço de nuvem não inicializado")
	}
	return n.Nuvem.ResolverConflito(escolha)
}


func (n *Nucleo) SincronizarNuvem() (nuvem.Info, error) {
	if n.Nuvem == nil {
		return nuvem.Info{Estado: "desconectado"}, fmt.Errorf("serviço de nuvem não inicializado")
	}
	return n.Nuvem.Sincronizar()
}


func (n *Nucleo) DesconectarNuvem() (nuvem.Info, error) {
	if n.Nuvem == nil {
		return nuvem.Info{Estado: "desconectado"}, fmt.Errorf("serviço de nuvem não inicializado")
	}
	return n.Nuvem.Desconectar()
}


func caminhoConfiguracoesLocais() string {
	caminho, err := config.GetConfigPath()
	if err != nil {
		return ""
	}
	return caminho
}
