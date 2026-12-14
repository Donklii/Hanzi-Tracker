package bandeja

import (
	"testing"
	"time"
)

func TestGerenciadorBandeja(t *testing.T) {
	mgr := NovoGerenciador()
	if mgr == nil {
		t.Fatal("NovoGerenciador retornou nil")
	}

	chamouAbrir := false
	err := mgr.Iniciar(AcoesBandeja{
		AoAbrir: func() {
			chamouAbrir = true
		},
	})

	if err != nil {
		t.Fatalf("Erro ao iniciar bandeja: %v", err)
	}

	time.Sleep(100 * time.Millisecond)

	mgr.Encerrar()
	_ = chamouAbrir
}
