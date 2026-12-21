//go:build windows

package main

import (
	_ "embed"
	"os/exec"
	"strings"
	"syscall"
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
	cmd := exec.Command("powershell.exe", "-NoProfile", "-STA", "-Command", folderScript)
	hideWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return ""
	}
	return strings.TrimSpace(string(out))
}
