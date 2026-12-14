package bandeja

// AcoesBandeja define os callbacks acionados pelas interações com o ícone da bandeja.
type AcoesBandeja struct {
	AoAbrir     func()
	AoAtividade func()
	AoEncerrar  func()
}

// Gerenciador define as operações de controle do ícone na bandeja do sistema.
type Gerenciador interface {
	Iniciar(acoes AcoesBandeja) error
	Visivel() bool
	Encerrar()
}

// NovoGerenciador instancia o gerenciador de bandeja adequado para o sistema operacional atual.
func NovoGerenciador() Gerenciador {
	return novoGerenciadorPlataforma()
}
