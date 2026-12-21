//go:build !windows

package main

import (
	"fmt"
	"os"
	"os/exec"
	"strings"
)

const isWindows = false

func setupConsole()            {}
func hideWindow(cmd *exec.Cmd) {}

// pickFolderGUI uses zenity or kdialog when a desktop session is available.
func pickFolderGUI() string {
	if os.Getenv("DISPLAY") == "" && os.Getenv("WAYLAND_DISPLAY") == "" {
		return ""
	}
	title := "Select the folder containing your PlayLink APK files"
	tries := [][]string{
		{"zenity", "--file-selection", "--directory", "--title=" + title},
		{"kdialog", "--getexistingdirectory", ".", "--title", title},
	}
	for _, t := range tries {
		if _, err := exec.LookPath(t[0]); err != nil {
			continue
		}
		out, err := exec.Command(t[0], t[1:]...).Output()
		if err != nil {
			return "" // cancelled
		}
		return strings.TrimSpace(string(out))
	}
	return ""
}

func launchError(err error) { fmt.Fprintln(os.Stderr, err) }
