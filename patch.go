package main

import (
	"archive/zip"
	"bytes"
	"errors"
	"fmt"
	"io"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strings"
)

type toolset struct {
	Java    string
	Apktool string
	Signer  string
}

func findTools(exeDir string) (*toolset, error) {
	t := &toolset{
		Apktool: filepath.Join(exeDir, "tools", "apktool.jar"),
		Signer:  filepath.Join(exeDir, "tools", "uber-apk-signer.jar"),
	}
	for _, f := range []string{t.Apktool, t.Signer} {
		if _, err := os.Stat(f); err != nil {
			return nil, fmt.Errorf("brak pliku %s — rozpakuj całą paczkę, nie tylko .exe", f)
		}
	}
	javaName := "java"
	if isWindows {
		javaName = "java.exe"
	}
	bundled := filepath.Join(exeDir, "runtime", "bin", javaName)
	if _, err := os.Stat(bundled); err == nil {
		t.Java = bundled
	} else if p, err := exec.LookPath("java"); err == nil {
		t.Java = p
	} else {
		return nil, errors.New("nie znaleziono Javy (folder runtime\\ z paczki albo java w PATH)")
	}
	return t, nil
}

// run executes java with args, appending all output to the log.
func (t *toolset) run(log io.Writer, args ...string) error {
	cmd := exec.Command(t.Java, args...)
	var buf bytes.Buffer
	cmd.Stdout = &buf
	cmd.Stderr = &buf
	hideWindow(cmd)
	err := cmd.Run()
	fmt.Fprintf(log, "$ java %s\n%s\n", strings.Join(args, " "), buf.String())
	if err != nil {
		tail := buf.String()
		if len(tail) > 1500 {
			tail = "…" + tail[len(tail)-1500:]
		}
		return fmt.Errorf("%v\n%s", err, tail)
	}
	return nil
}

var (
	reInvoke = regexp.MustCompile(`(\.method public final invoke\(Ljava/lang/Object;Ljava/lang/reflect/Method;\[Ljava/lang/Object;\)Ljava/lang/Object;\r?\n\s+\.locals (\d+)\r?\n)`)
	reApp    = regexp.MustCompile(`<application\b`)
	reTarget = regexp.MustCompile(`targetSdkVersion: '?\d+'?`)
	reAct    = regexp.MustCompile(`(?s)<activity\b.*?</activity>`)
	reName   = regexp.MustCompile(`android:name="([^"]+)"`)
	reCreate = regexp.MustCompile(`(?s)\.method (?:public|protected) onCreate\(Landroid/os/Bundle;\)V.*?\.end method`)
	reSuper  = regexp.MustCompile(`\n(\s+)invoke-super(?:/range)? \{p0(?:, p1| \.\. p1)\}, L[^;]+;->onCreate\(Landroid/os/Bundle;\)V\r?\n`)
)

const jniHook = `
    invoke-static {p2, p3}, Lcom/mkfix/Fix;->fixMethod(Ljava/lang/reflect/Method;[Ljava/lang/Object;)Ljava/lang/reflect/Method;
    move-result-object v0
    if-eq v0, p2, :mkfix_same
    invoke-static {p3}, Lcom/mkfix/Fix;->fixArgs([Ljava/lang/Object;)[Ljava/lang/Object;
    move-result-object p3
    move-object p2, v0
    :mkfix_same
`

func smaliDirs(dec string) []string {
	m, _ := filepath.Glob(filepath.Join(dec, "smali*"))
	return m
}

func findSmali(dec, class string) string {
	rel := filepath.FromSlash(strings.ReplaceAll(class, ".", "/") + ".smali")
	for _, d := range smaliDirs(dec) {
		p := filepath.Join(d, rel)
		if _, err := os.Stat(p); err == nil {
			return p
		}
	}
	return ""
}

func writeAsset(dst string, data []byte) error {
	if err := os.MkdirAll(filepath.Dir(dst), 0o755); err != nil {
		return err
	}
	return os.WriteFile(dst, data, 0o644)
}

func applyJNIFix(dec string) error {
	p := findSmali(dec, "bitter.jnibridge.JNIBridge$a")
	if p == "" {
		return errors.New("nie znaleziono JNIBridge$a.smali")
	}
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	m := reInvoke.FindSubmatchIndex(b)
	if m == nil {
		return errors.New("nieznana wersja JNIBridge (brak metody invoke)")
	}
	if string(b[m[4]:m[5]]) == "0" {
		return errors.New("JNIBridge.invoke bez rejestrów lokalnych")
	}
	out := append(append(append([]byte(nil), b[:m[1]]...), jniHook...), b[m[1]:]...)
	if err := os.WriteFile(p, out, 0o644); err != nil {
		return err
	}
	return writeAsset(filepath.Join(filepath.Dir(p), "..", "..", "com", "mkfix", "Fix.smali"), mustAsset("assets/smali/Fix.smali"))
}

func patchManifestFlags(dec string) error {
	p := filepath.Join(dec, "AndroidManifest.xml")
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	s := string(b)
	s = strings.ReplaceAll(s, `android:extractNativeLibs="false"`, `android:extractNativeLibs="true"`)
	add := ""
	if !strings.Contains(s, "android:allowNativeHeapPointerTagging") {
		add += ` android:allowNativeHeapPointerTagging="false"`
	}
	if !strings.Contains(s, "android:extractNativeLibs") {
		add += ` android:extractNativeLibs="true"`
	}
	if add != "" {
		loc := reApp.FindStringIndex(s)
		if loc == nil {
			return errors.New("brak <application> w manifeście")
		}
		s = s[:loc[1]] + add + s[loc[1]:]
	}
	return os.WriteFile(p, []byte(s), 0o644)
}

func applyAllocFix(dec string) error {
	p := filepath.Join(dec, "lib", "arm64-v8a", "libunity.so")
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	nb, err := patchLibUnity(b)
	if err != nil {
		return err
	}
	if err := os.WriteFile(p, nb, 0o644); err != nil {
		return err
	}
	return writeAsset(filepath.Join(dec, "lib", "arm64-v8a", "libmkal.so"), mustAsset("assets/libmkal.so"))
}

func launcherActivity(manifest, pkg string) string {
	for _, a := range reAct.FindAllString(manifest, -1) {
		if !strings.Contains(a, "android.intent.category.LAUNCHER") || strings.Contains(a, "companionutil") {
			continue
		}
		m := reName.FindStringSubmatch(a)
		if m == nil {
			continue
		}
		n := m[1]
		if strings.HasPrefix(n, ".") {
			n = pkg + n
		} else if !strings.Contains(n, ".") {
			n = pkg + "." + n
		}
		return n
	}
	return ""
}

// applyTargetBump raises targetSdk to 24 and asks for runtime permissions at start.
// Returns a warning (non-fatal) if the permission request could not be injected.
func applyTargetBump(dec, pkg string) (string, error) {
	yml := filepath.Join(dec, "apktool.yml")
	b, err := os.ReadFile(yml)
	if err != nil {
		return "", err
	}
	if !reTarget.Match(b) {
		return "", errors.New("brak targetSdkVersion w apktool.yml")
	}
	if err := os.WriteFile(yml, reTarget.ReplaceAll(b, []byte("targetSdkVersion: '24'")), 0o644); err != nil {
		return "", err
	}
	mb, err := os.ReadFile(filepath.Join(dec, "AndroidManifest.xml"))
	if err != nil {
		return "", err
	}
	act := launcherActivity(string(mb), pkg)
	sp := findSmali(dec, act)
	if sp == "" {
		return "uprawnienia (np. mikrofon) trzeba będzie włączyć ręcznie w ustawieniach aplikacji", nil
	}
	sb, err := os.ReadFile(sp)
	if err != nil {
		return "", err
	}
	loc := reCreate.FindIndex(sb)
	if loc == nil {
		return "uprawnienia (np. mikrofon) trzeba będzie włączyć ręcznie w ustawieniach aplikacji", nil
	}
	body := sb[loc[0]:loc[1]]
	sm := reSuper.FindIndex(body)
	if sm == nil {
		return "uprawnienia (np. mikrofon) trzeba będzie włączyć ręcznie w ustawieniach aplikacji", nil
	}
	call := []byte("\n    invoke-static/range {p0 .. p0}, Lcom/mkfix/Perm;->ask(Landroid/app/Activity;)V\n\n")
	ins := loc[0] + sm[1]
	out := append(append(append([]byte(nil), sb[:ins]...), call...), sb[ins:]...)
	if err := os.WriteFile(sp, out, 0o644); err != nil {
		return "", err
	}
	return "", writeAsset(filepath.Join(smaliDirs(dec)[0], "com", "mkfix", "Perm.smali"), mustAsset("assets/smali/Perm.smali"))
}

func applyTranslation(dec string, t *translationPack) error {
	p := filepath.Join(dec, filepath.FromSlash(t.Asset))
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	nb, err := t.apply(b)
	if err != nil {
		return err
	}
	return os.WriteFile(p, nb, 0o644)
}

// patchAPK runs the full pipeline and returns the path of the signed APK and warnings.
func patchAPK(t *toolset, p *apkPlan, work string, log io.Writer, step func(string)) (string, []string, error) {
	var warns []string
	dec := filepath.Join(work, "dec")
	fw := filepath.Join(work, "fw")
	step("rozpakowywanie")
	if err := t.run(log, "-jar", t.Apktool, "d", "-f", "-o", dec, "-p", fw, p.Path); err != nil {
		return "", nil, fmt.Errorf("apktool d: %w", err)
	}
	step("łatanie")
	if p.FixJNI {
		if err := applyJNIFix(dec); err != nil {
			return "", nil, fmt.Errorf("poprawka PlayLink: %w", err)
		}
	}
	if p.FixAlloc {
		if err := applyAllocFix(dec); err != nil {
			return "", nil, fmt.Errorf("poprawka alokatora: %w", err)
		}
	}
	if p.FixJNI || p.FixAlloc {
		if err := patchManifestFlags(dec); err != nil {
			return "", nil, fmt.Errorf("manifest: %w", err)
		}
	}
	if p.BumpTarget {
		w, err := applyTargetBump(dec, p.Info.Package)
		if err != nil {
			return "", nil, fmt.Errorf("targetSdk: %w", err)
		}
		if w != "" {
			warns = append(warns, w)
		}
	}
	if p.Translate != nil {
		if err := applyTranslation(dec, p.Translate); err != nil {
			return "", nil, fmt.Errorf("tłumaczenie: %w", err)
		}
	}
	step("składanie")
	unsigned := filepath.Join(work, "unsigned.apk")
	if err := t.run(log, "-jar", t.Apktool, "b", dec, "-o", unsigned, "-p", fw); err != nil {
		return "", nil, fmt.Errorf("apktool b: %w", err)
	}
	step("podpisywanie")
	sdir := filepath.Join(work, "signed")
	if err := t.run(log, "-jar", t.Signer, "-a", unsigned, "-o", sdir); err != nil {
		return "", nil, fmt.Errorf("podpisywanie: %w", err)
	}
	m, _ := filepath.Glob(filepath.Join(sdir, "*.apk"))
	if len(m) != 1 {
		return "", nil, errors.New("podpisywanie nie utworzyło pliku APK")
	}
	// Sanity check: the result must be a readable APK with the same package.
	z, err := zip.OpenReader(m[0])
	if err != nil {
		return "", nil, fmt.Errorf("wynikowy APK jest uszkodzony: %w", err)
	}
	defer z.Close()
	for _, f := range z.File {
		if f.Name == "AndroidManifest.xml" {
			b, err := readZipFile(f)
			if err != nil {
				return "", nil, err
			}
			mi, err := parseManifest(b)
			if err != nil || mi.Package != p.Info.Package {
				return "", nil, errors.New("wynikowy APK ma niepoprawny manifest")
			}
		}
	}
	return m[0], warns, nil
}

func moveFile(src, dst string) error {
	if err := os.Rename(src, dst); err == nil {
		return nil
	}
	in, err := os.Open(src)
	if err != nil {
		return err
	}
	defer in.Close()
	out, err := os.Create(dst + ".part")
	if err != nil {
		return err
	}
	if _, err := io.Copy(out, in); err != nil {
		out.Close()
		os.Remove(dst + ".part")
		return err
	}
	if err := out.Close(); err != nil {
		return err
	}
	in.Close()
	if err := os.Rename(dst+".part", dst); err != nil {
		return err
	}
	return os.Remove(src)
}
