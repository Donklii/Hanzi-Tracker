//go:build windows

package tela

import (
	"syscall"
	"unsafe"

	"github.com/lxn/win"
)

var (
	shell32DLL                       = syscall.NewLazyDLL("shell32.dll")
	user32DLL                        = syscall.NewLazyDLL("user32.dll")
	procSHQueryUserNotificationState = shell32DLL.NewProc("SHQueryUserNotificationState")
	procGetMonitorInfoW              = user32DLL.NewProc("GetMonitorInfoW")
	procMonitorFromWindow            = user32DLL.NewProc("MonitorFromWindow")
)

type QUERY_USER_NOTIFICATION_STATE int32

const (
	QUNS_NOT_PRESENT             QUERY_USER_NOTIFICATION_STATE = 1
	QUNS_BUSY                    QUERY_USER_NOTIFICATION_STATE = 2
	QUNS_RUNNING_D3D_FULL_SCREEN QUERY_USER_NOTIFICATION_STATE = 3
	QUNS_PRESENTATION_MODE       QUERY_USER_NOTIFICATION_STATE = 4
	QUNS_ACCEPTS_NOTIFICATIONS   QUERY_USER_NOTIFICATION_STATE = 5
	QUNS_QUIET_TIME              QUERY_USER_NOTIFICATION_STATE = 6
	QUNS_APP                     QUERY_USER_NOTIFICATION_STATE = 7
)

const (
	monitorDefaultToNearest = 2
)

type monitorInfo struct {
	CbSize    uint32
	RcMonitor win.RECT
	RcWork    win.RECT
	DwFlags   uint32
}

func utf16Ptr(s string) *uint16 {
	p, _ := syscall.UTF16PtrFromString(s)
	return p
}

// EmJogoOuTelaCheia verifica se o sistema está ocupado com um jogo (Direct3D fullscreen)
// ou com alguma aplicação em modo tela cheia / apresentação.
func EmJogoOuTelaCheia() bool {
	// 1. Verificação oficial da Shell do Windows (SHQueryUserNotificationState)
	var state QUERY_USER_NOTIFICATION_STATE
	r, _, _ := procSHQueryUserNotificationState.Call(uintptr(unsafe.Pointer(&state)))
	if r == 0 { // S_OK
		if state == QUNS_BUSY || state == QUNS_RUNNING_D3D_FULL_SCREEN || state == QUNS_PRESENTATION_MODE {
			return true
		}
	}

	// 2. Verificação da janela em primeiro plano (para jogos em borderless windowed e vídeos fullscreen)
	hwnd := win.GetForegroundWindow()
	if hwnd == 0 {
		return false
	}

	// Ignora desktop e barra de tarefas do Windows
	hDesktop := win.GetDesktopWindow()
	hShellTray := win.FindWindow(utf16Ptr("Shell_TrayWnd"), nil)
	if hwnd == hDesktop || hwnd == hShellTray {
		return false
	}

	// Obtém o retângulo da janela em primeiro plano
	var rc win.RECT
	if !win.GetWindowRect(hwnd, &rc) {
		return false
	}

	// Se a janela estiver minimizada, não conta como tela cheia
	if win.IsIconic(hwnd) {
		return false
	}

	// Obtém o monitor da janela
	hMon, _, _ := procMonitorFromWindow.Call(uintptr(hwnd), monitorDefaultToNearest)
	if hMon == 0 {
		return false
	}

	var mi monitorInfo
	mi.CbSize = uint32(unsafe.Sizeof(mi))
	ret, _, _ := procGetMonitorInfoW.Call(hMon, uintptr(unsafe.Pointer(&mi)))
	if ret == 0 {
		return false
	}

	// Se a janela cobre todo o monitor (ou mais)
	if rc.Left <= mi.RcMonitor.Left && rc.Top <= mi.RcMonitor.Top &&
		rc.Right >= mi.RcMonitor.Right && rc.Bottom >= mi.RcMonitor.Bottom {
		return true
	}

	return false
}
