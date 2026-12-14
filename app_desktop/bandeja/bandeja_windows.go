//go:build windows

package bandeja

import (
	"fmt"
	"runtime"
	"sync"
	"syscall"
	"unsafe"

	"github.com/lxn/win"
)

const (
	NIM_ADD        = 0x00000000
	NIM_MODIFY     = 0x00000001
	NIM_DELETE     = 0x00000002
	NIM_SETVERSION = 0x00000004

	NIF_MESSAGE = 0x00000001
	NIF_ICON    = 0x00000002
	NIF_TIP     = 0x00000004
	NIF_STATE   = 0x00000008
	NIF_INFO    = 0x00000010
	NIF_GUID    = 0x00000020

	WM_TRAYICON = win.WM_USER + 100

	ID_MENU_ABRIR     = 1001
	ID_MENU_ATIVIDADE = 1002
	ID_MENU_ENCERRAR  = 1003

	MF_STRING    = 0x00000000
	MF_SEPARATOR = 0x00000800
)

var (
	shell32DLL              = syscall.NewLazyDLL("shell32.dll")
	user32DLL               = syscall.NewLazyDLL("user32.dll")
	procShell_NotifyIconW   = shell32DLL.NewProc("Shell_NotifyIconW")
	procAppendMenuW         = user32DLL.NewProc("AppendMenuW")
	procSetMenuDefaultItem  = user32DLL.NewProc("SetMenuDefaultItem")
)

type NOTIFYICONDATAW struct {
	CbSize           uint32
	_                uint32 // Padding para alinhamento de 64-bit do HWnd
	HWnd             win.HWND
	UID              uint32
	UFlags           uint32
	UCallbackMessage uint32
	_                uint32 // Padding para alinhamento de 64-bit do HIcon
	HIcon            win.HICON
	SzTip            [128]uint16
	DwState          uint32
	DwStateMask      uint32
	SzInfo           [256]uint16
	UTimeoutOrVersion uint32
	SzInfoTitle      [64]uint16
	DwInfoFlags      uint32
	GuidItem         syscall.GUID
	HBalloonIcon     win.HICON
}

type gerenciadorWindows struct {
	mu       sync.Mutex
	hwnd     win.HWND
	acoes    AcoesBandeja
	visivel  bool
	iniciado bool
	threadID uint32
	readyCh  chan struct{}
}

func novoGerenciadorPlataforma() Gerenciador {
	return &gerenciadorWindows{
		readyCh: make(chan struct{}),
	}
}

var (
	instanciaGlobalBandeja *gerenciadorWindows
	classeRegistrada       bool
	classeRegistradaMutex  sync.Mutex
)

func utf16Ptr(s string) *uint16 {
	p, _ := syscall.UTF16PtrFromString(s)
	return p
}

func wndProcBandeja(hwnd win.HWND, msg uint32, wParam, lParam uintptr) uintptr {
	if instanciaGlobalBandeja == nil {
		return win.DefWindowProc(hwnd, msg, wParam, lParam)
	}

	switch msg {
	case WM_TRAYICON:
		evt := uint32(lParam)
		switch evt {
		case win.WM_LBUTTONUP, win.WM_LBUTTONDBLCLK:
			instanciaGlobalBandeja.mu.Lock()
			aoAbrir := instanciaGlobalBandeja.acoes.AoAbrir
			instanciaGlobalBandeja.mu.Unlock()
			if aoAbrir != nil {
				go aoAbrir()
			}
			return 0

		case win.WM_RBUTTONUP, win.WM_CONTEXTMENU:
			instanciaGlobalBandeja.exibirMenuContexto(hwnd)
			return 0
		}

	case win.WM_DESTROY:
		instanciaGlobalBandeja.removerIconeBandeja(hwnd)
		win.PostQuitMessage(0)
		return 0
	}

	return win.DefWindowProc(hwnd, msg, wParam, lParam)
}

func (g *gerenciadorWindows) exibirMenuContexto(hwnd win.HWND) {
	hMenu := win.CreatePopupMenu()
	if hMenu == 0 {
		return
	}
	defer win.DestroyMenu(hMenu)

	// Opções do menu
	procAppendMenuW.Call(uintptr(hMenu), uintptr(MF_STRING), uintptr(ID_MENU_ABRIR), uintptr(unsafe.Pointer(utf16Ptr("Abrir Hanzi Tracker"))))
	procAppendMenuW.Call(uintptr(hMenu), uintptr(MF_STRING), uintptr(ID_MENU_ATIVIDADE), uintptr(unsafe.Pointer(utf16Ptr("Praticar Atividade Agora"))))
	procAppendMenuW.Call(uintptr(hMenu), uintptr(MF_SEPARATOR), 0, 0)
	procAppendMenuW.Call(uintptr(hMenu), uintptr(MF_STRING), uintptr(ID_MENU_ENCERRAR), uintptr(unsafe.Pointer(utf16Ptr("Encerrar Hanzi Tracker"))))

	// Destaque em negrito para "Abrir Hanzi Tracker" (ação padrão)
	procSetMenuDefaultItem.Call(uintptr(hMenu), uintptr(ID_MENU_ABRIR), 0)

	var pt win.POINT
	win.GetCursorPos(&pt)
	win.SetForegroundWindow(hwnd)

	cmd := win.TrackPopupMenuEx(hMenu, win.TPM_RETURNCMD|win.TPM_NONOTIFY|win.TPM_RIGHTBUTTON, pt.X, pt.Y, hwnd, nil)
	win.PostMessage(hwnd, win.WM_NULL, 0, 0)

	g.mu.Lock()
	acoes := g.acoes
	g.mu.Unlock()

	switch cmd {
	case ID_MENU_ABRIR:
		if acoes.AoAbrir != nil {
			go acoes.AoAbrir()
		}
	case ID_MENU_ATIVIDADE:
		if acoes.AoAtividade != nil {
			go acoes.AoAtividade()
		}
	case ID_MENU_ENCERRAR:
		if acoes.AoEncerrar != nil {
			go acoes.AoEncerrar()
		}
	}
}

func (g *gerenciadorWindows) Iniciar(acoes AcoesBandeja) error {
	g.mu.Lock()
	if g.iniciado {
		g.acoes = acoes
		g.mu.Unlock()
		return nil
	}
	g.acoes = acoes
	g.iniciado = true
	instanciaGlobalBandeja = g
	g.mu.Unlock()

	go func() {
		runtime.LockOSThread()
		g.threadID = win.GetCurrentThreadId()

		className := "HanziTrackerTrayWnd"
		classeRegistradaMutex.Lock()
		if !classeRegistrada {
			var wc win.WNDCLASSEX
			wc.CbSize = uint32(unsafe.Sizeof(wc))
			wc.LpfnWndProc = syscall.NewCallback(wndProcBandeja)
			wc.HInstance = win.GetModuleHandle(nil)
			wc.LpszClassName = utf16Ptr(className)
			win.RegisterClassEx(&wc)
			classeRegistrada = true
		}
		classeRegistradaMutex.Unlock()

		hwnd := win.CreateWindowEx(
			0,
			utf16Ptr(className),
			utf16Ptr("HanziTrackerTray"),
			0,
			0, 0, 0, 0,
			win.HWND_MESSAGE, 0, win.GetModuleHandle(nil), nil,
		)

		if hwnd == 0 {
			fmt.Println("Erro ao criar janela oculta da bandeja do Windows")
			close(g.readyCh)
			return
		}

		g.mu.Lock()
		g.hwnd = hwnd
		g.mu.Unlock()

		g.adicionarIconeBandeja(hwnd)
		close(g.readyCh)

		var msg win.MSG
		for win.GetMessage(&msg, 0, 0, 0) > 0 {
			win.TranslateMessage(&msg)
			win.DispatchMessage(&msg)
		}
	}()

	<-g.readyCh
	return nil
}

func (g *gerenciadorWindows) adicionarIconeBandeja(hwnd win.HWND) {
	hIcon := win.LoadIcon(win.GetModuleHandle(nil), win.MAKEINTRESOURCE(1))
	if hIcon == 0 {
		hIcon = win.LoadIcon(0, win.MAKEINTRESOURCE(win.IDI_APPLICATION))
	}

	var nid NOTIFYICONDATAW
	nid.CbSize = uint32(unsafe.Sizeof(nid))
	nid.HWnd = hwnd
	nid.UID = 1
	nid.UFlags = NIF_MESSAGE | NIF_ICON | NIF_TIP
	nid.UCallbackMessage = WM_TRAYICON
	nid.HIcon = hIcon

	tip, _ := syscall.UTF16FromString("Hanzi Tracker - Rastreador de Chinês")
	copy(nid.SzTip[:], tip)

	ret, _, _ := procShell_NotifyIconW.Call(uintptr(NIM_ADD), uintptr(unsafe.Pointer(&nid)))
	if ret != 0 {
		g.mu.Lock()
		g.visivel = true
		g.mu.Unlock()
	}
}

func (g *gerenciadorWindows) removerIconeBandeja(hwnd win.HWND) {
	var nid NOTIFYICONDATAW
	nid.CbSize = uint32(unsafe.Sizeof(nid))
	nid.HWnd = hwnd
	nid.UID = 1

	procShell_NotifyIconW.Call(uintptr(NIM_DELETE), uintptr(unsafe.Pointer(&nid)))
	g.mu.Lock()
	g.visivel = false
	g.mu.Unlock()
}

func (g *gerenciadorWindows) Visivel() bool {
	g.mu.Lock()
	defer g.mu.Unlock()
	return g.visivel
}

func (g *gerenciadorWindows) Encerrar() {
	g.mu.Lock()
	hwnd := g.hwnd
	g.mu.Unlock()

	if hwnd != 0 {
		win.PostMessage(hwnd, win.WM_DESTROY, 0, 0)
	}
}
