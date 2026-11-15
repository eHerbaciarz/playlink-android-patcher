// PlayLink Patcher — fixes old Sony PlayLink (and similar Unity) Android apps
// so they install and run on Android 15/16.
package main

import (
	"bufio"
	"embed"
	"fmt"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"time"
)

const version = "1.0"

//go:embed assets translations
var embedded embed.FS

func mustAsset(name string) []byte {
	b, err := embedded.ReadFile(name)
	if err != nil {
		panic(err)
	}
	return b
}

var in = bufio.NewReader(os.Stdin)

func ask(prompt string) string {
	fmt.Print(prompt)
	s, _ := in.ReadString('\n')
	return strings.TrimSpace(s)
}

func pause() {
	if isWindows {
		ask("\nNaciśnij Enter, aby zamknąć…")
	}
}

func exitErr(format string, a ...any) {
	fmt.Printf("\nBŁĄD: "+format+"\n", a...)
	pause()
	os.Exit(1)
}

func loadPacks() []*translationPack {
	var packs []*translationPack
	ents, _ := embedded.ReadDir("translations")
	for _, e := range ents {
		if t, err := loadTranslationPack(mustAsset("translations/" + e.Name())); err == nil {
			packs = append(packs, t)
		}
	}
	return packs
}

func chooseFolder(exeDir string) string {
	if len(os.Args) > 1 {
		p := os.Args[1]
		if st, err := os.Stat(p); err == nil {
			if !st.IsDir() {
				p = filepath.Dir(p)
			}
			return p
		}
	}
	if p := pickFolderGUI(); p != "" {
		return p
	}
	s := ask("Podaj ścieżkę do folderu z plikami APK (Enter = folder programu): ")
	s = strings.Trim(s, `"'`)
	if s == "" {
		return exeDir
	}
	return s
}

func main() {
	setupConsole()
	fmt.Printf("PlayLink Patcher %s — poprawki starych gier PlayLink dla Androida 15/16\n", version)
	fmt.Println(strings.Repeat("─", 72))

	exe, _ := os.Executable()
	exeDir := filepath.Dir(exe)
	tools, err := findTools(exeDir)
	if err != nil {
		exitErr("%v", err)
	}

	folder := chooseFolder(exeDir)
	abs, _ := filepath.Abs(folder)
	fmt.Printf("Folder: %s\n\n", abs)
	ents, err := os.ReadDir(abs)
	if err != nil {
		exitErr("nie można otworzyć folderu: %v", err)
	}
	var apks []string
	for _, e := range ents {
		if !e.IsDir() && strings.EqualFold(filepath.Ext(e.Name()), ".apk") {
			apks = append(apks, filepath.Join(abs, e.Name()))
		}
	}
	sort.Strings(apks)
	if len(apks) == 0 {
		exitErr("w tym folderze nie ma plików .apk")
	}

	packs := loadPacks()
	fmt.Printf("Analizuję %d plików APK…\n\n", len(apks))
	var todo []*apkPlan
	for i, a := range apks {
		p := analyzeAPK(a, packs)
		fmt.Printf("[%d] %s\n    %s\n", i+1, p.Title, filepath.Base(a))
		switch p.Status {
		case stNeedsPatch:
			for _, f := range p.fixList() {
				fmt.Printf("    → do poprawienia: %s\n", f)
			}
			if p.Note != "" {
				fmt.Printf("    ! %s\n", p.Note)
			}
			todo = append(todo, p)
		case stNoChanges:
			fmt.Printf("    ✓ %s\n", p.Note)
		case stAlreadyPatched:
			fmt.Printf("    ✓ %s, pomijam\n", p.Note)
		case stOnly32bit:
			fmt.Printf("    ✗ %s\n", p.Note)
		case stError:
			fmt.Printf("    ✗ %s\n", p.Note)
		}
		fmt.Println()
	}
	if len(todo) == 0 {
		fmt.Println("Nie ma nic do poprawienia.")
		pause()
		return
	}

	backup := filepath.Join(abs, "oryginalne_apk")
	fmt.Println(strings.Repeat("─", 72))
	fmt.Printf("Do poprawienia: %d %s.\n", len(todo), plural(len(todo), "plik", "pliki", "plików"))
	fmt.Println("Poprawione wersje NADPISZĄ pliki pod tymi samymi nazwami.")
	fmt.Printf("Oryginały zostaną przeniesione do podfolderu: %s\n", backup)
	if a := strings.ToLower(ask("Kontynuować? [T/N]: ")); a != "t" && a != "tak" && a != "y" && a != "yes" {
		fmt.Println("Przerwano, nic nie zostało zmienione.")
		pause()
		return
	}

	logPath := filepath.Join(abs, "playlink_patcher_log.txt")
	logf, err := os.Create(logPath)
	if err != nil {
		exitErr("nie można utworzyć logu: %v", err)
	}
	defer logf.Close()
	fmt.Fprintf(logf, "PlayLink Patcher %s, %s\njava: %s\n\n", version, time.Now().Format(time.RFC3339), tools.Java)

	if err := os.MkdirAll(backup, 0o755); err != nil {
		exitErr("nie można utworzyć folderu kopii: %v", err)
	}
	tmpRoot, err := os.MkdirTemp("", "playlinkpatcher")
	if err != nil {
		exitErr("nie można utworzyć folderu tymczasowego: %v", err)
	}
	defer os.RemoveAll(tmpRoot)

	ok, failed := 0, 0
	for i, p := range todo {
		start := time.Now()
		fmt.Printf("\n[%d/%d] %s\n", i+1, len(todo), p.Title)
		fmt.Fprintf(logf, "===== %s (%s)\n", p.Title, p.Path)
		work := filepath.Join(tmpRoot, fmt.Sprintf("%02d", i))
		signed, warns, err := patchAPK(tools, p, work, logf, func(s string) { fmt.Printf("    … %s\n", s) })
		if err == nil {
			bk := filepath.Join(backup, filepath.Base(p.Path))
			if _, e := os.Stat(bk); e == nil {
				bk = filepath.Join(backup, strings.TrimSuffix(filepath.Base(p.Path), ".apk")+time.Now().Format("_20060102_150405")+".apk")
			}
			if err = moveFile(p.Path, bk); err == nil {
				if err = moveFile(signed, p.Path); err != nil {
					_ = moveFile(bk, p.Path) // put the original back
				}
			}
		}
		os.RemoveAll(work)
		if err != nil {
			failed++
			fmt.Printf("    ✗ BŁĄD: %v\n", firstLine(err))
			fmt.Fprintf(logf, "ERROR: %v\n\n", err)
			continue
		}
		ok++
		for _, w := range warns {
			fmt.Printf("    ! %s\n", w)
		}
		fmt.Printf("    ✓ gotowe (%s)\n", time.Since(start).Round(time.Second))
		fmt.Fprintf(logf, "OK\n\n")
	}

	fmt.Println("\n" + strings.Repeat("─", 72))
	fmt.Printf("Poprawiono: %d, błędy: %d.\n", ok, failed)
	if failed > 0 {
		fmt.Printf("Szczegóły błędów: %s\n", logPath)
	}
	if ok > 0 {
		fmt.Println(`
Instalacja:
 • Jeśli na telefonie jest oryginalna wersja gry, najpierw ją odinstaluj
   (poprawione APK mają inny podpis). Wersje z tego programu można później
   instalować na siebie bez odinstalowywania.
 • Google Play Protect może pokazać „Zablokowano niebezpieczną aplikację” —
   to tylko ostrzeżenie o starym targetSdk; wybierz „Zainstaluj mimo to”.`)
	}
	pause()
}

func firstLine(err error) string {
	s := err.Error()
	if i := strings.IndexByte(s, '\n'); i >= 0 {
		return s[:i]
	}
	return s
}

func plural(n int, one, few, many string) string {
	if n == 1 {
		return one
	}
	if n%10 >= 2 && n%10 <= 4 && (n%100 < 12 || n%100 > 14) {
		return few
	}
	return many
}
