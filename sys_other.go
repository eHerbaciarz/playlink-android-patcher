//go:build !windows

package main

import "os/exec"

const isWindows = false

func setupConsole()            {}
func hideWindow(cmd *exec.Cmd) {}
func pickFolderGUI() string    { return "" }
