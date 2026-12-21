//go:build windows

package main

import (
	"bufio"
	_ "embed"
	"fmt"
	"os/exec"
	"strings"
	"syscall"
	"time"
	"unsafe"
)

const isWindows = true

func setupConsole() {
	k := syscall.NewLazyDLL("kernel32.dll")
	k.NewProc("SetConsoleOutputCP").Call(65001)
	k.NewProc("SetConsoleCP").Call(65001)
}

func hideWindow(cmd *exec.Cmd) {
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000} // CREATE_NO_WINDOW
}

//go:embed folder_windows.ps1
var folderScript string

func pickFolderGUI() string {
	fmt.Println("Opening the folder picker... If it fails, paste the path here when prompted.")
	cmd := exec.Command("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-Command", folderScript)
	// Hide only the extra console. SW_HIDE can also hide the first dialog.
	cmd.SysProcAttr = &syscall.SysProcAttr{CreationFlags: 0x08000000}
	out, err := cmd.StdoutPipe()
	if err != nil {
		return ""
	}
	if err = cmd.Start(); err != nil {
		fmt.Println("Cannot open folder picker:", err)
		return ""
	}
	reader := bufio.NewReader(out)
	ready := make(chan bool, 1)
	go func() {
		line, err := reader.ReadString('\n')
		ready <- err == nil && strings.TrimSpace(line) == "READY"
	}()
	timer := time.NewTimer(12 * time.Second)
	defer timer.Stop()
	select {
	case ok := <-ready:
		if ok {
			line, _ := reader.ReadString('\n')
			if cmd.Wait() == nil {
				return strings.TrimSpace(line)
			}
			return ""
		}
	case <-timer.C:
	}
	_ = cmd.Process.Kill()
	_ = cmd.Wait()
	fmt.Println("Folder picker unavailable. Use the console instead.")
	return ""
}

func launchError(err error) {
	title,_:=syscall.UTF16PtrFromString("PlayLink Patcher")
	msg,_:=syscall.UTF16PtrFromString("Cannot open the wizard. Extract the entire ZIP including runtime and tools.\n"+err.Error())
	syscall.NewLazyDLL("user32.dll").NewProc("MessageBoxW").Call(0,uintptr(unsafe.Pointer(msg)),uintptr(unsafe.Pointer(title)),16)
}
