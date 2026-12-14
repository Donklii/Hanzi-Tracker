//go:build !windows

package bandeja

type gerenciadorOutros struct{}

func novoGerenciadorPlataforma() Gerenciador {
	return &gerenciadorOutros{}
}

func (g *gerenciadorOutros) Iniciar(acoes AcoesBandeja) error {
	return nil
}

func (g *gerenciadorOutros) Visivel() bool {
	return false
}

func (g *gerenciadorOutros) Encerrar() {}
