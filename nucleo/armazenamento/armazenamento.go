// Package armazenamento reúne os caminhos de dados do app e as funções puras de medição/limpeza
// de disco, compartilhadas entre o app desktop e o aplicativo Android.
package armazenamento

import (
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"sync"
)

var (
	pastaDadosMu        sync.RWMutex
	pastaDadosCustom    string
)

// ----- Caminhos -----

// DefinirPastaDados define um diretório base customizado para os dados do app (ex.: filesDir no
// Android). String vazia restaura o diretório padrão do sistema operacional.
func DefinirPastaDados(dir string) {
	pastaDadosMu.Lock()
	pastaDadosCustom = strings.TrimSpace(dir)
	pastaDadosMu.Unlock()
}

func PastaDados() string {
	pastaDadosMu.RLock()
	custom := pastaDadosCustom
	pastaDadosMu.RUnlock()
	if custom != "" {
		return custom
	}

	appData, err := os.UserConfigDir()
	if err != nil {
		return ""
	}
	return filepath.Join(appData, "HanziTracker")
}

// GarantirPastaDados devolve o caminho da pasta de dados garantindo que ela exista em disco.
func GarantirPastaDados() (string, error) {
	dir := PastaDados()
	if dir == "" {
		return "", fmt.Errorf("não foi possível resolver a pasta de dados do aplicativo")
	}
	if err := os.MkdirAll(dir, 0755); err != nil {
		return "", err
	}
	return dir, nil
}

func CaminhoBanco() string {
	return filepath.Join(PastaDados(), "progresso.db")
}


func PastaCacheAudio() string {
	return filepath.Join(PastaDados(), "cache_audio")
}

// ----- Medição -----

// TamanhoCaminho soma o tamanho de um arquivo ou de todos os arquivos de uma pasta (recursivo).
func TamanhoCaminho(caminho string) int64 {
	if caminho == "" {
		return 0
	}
	info, err := os.Stat(caminho)
	if err != nil {
		return 0
	}
	if !info.IsDir() {
		return info.Size()
	}

	var total int64
	filepath.Walk(caminho, func(_ string, fi os.FileInfo, err error) error {
		if err == nil && fi != nil && !fi.IsDir() {
			total += fi.Size()
		}
		return nil
	})
	return total
}

// TamanhoLogs soma o tamanho dos arquivos .log na pasta de dados.
func TamanhoLogs() int64 {
	var total int64
	entradas, err := os.ReadDir(PastaDados())
	if err != nil {
		return 0
	}
	for _, e := range entradas {
		if e.IsDir() || !strings.HasSuffix(strings.ToLower(e.Name()), ".log") {
			continue
		}
		if info, err := e.Info(); err == nil {
			total += info.Size()
		}
	}
	return total
}

// ----- Limpeza -----

// LimparLogs remove apenas os arquivos .log da pasta de dados.
func LimparLogs() error {
	entradas, err := os.ReadDir(PastaDados())
	if err != nil {
		if os.IsNotExist(err) {
			return nil
		}
		return err
	}
	for _, e := range entradas {
		if e.IsDir() || !strings.HasSuffix(strings.ToLower(e.Name()), ".log") {
			continue
		}
		if err := os.Remove(filepath.Join(PastaDados(), e.Name())); err != nil {
			return err
		}
	}
	return nil
}
