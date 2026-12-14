//go:build !windows

package tela

// EmJogoOuTelaCheia é um fallback para plataformas onde a detecção de tela cheia/jogos
// não está implementada via Shell do Windows.
func EmJogoOuTelaCheia() bool {
	return false
}
