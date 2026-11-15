package main

import (
	"archive/zip"
	"bytes"
	"fmt"
	"io"
	"path/filepath"
	"sort"
	"strings"
)

type status int

const (
	stNeedsPatch status = iota
	stNoChanges
	stAlreadyPatched
	stOnly32bit
	stError
)

type apkPlan struct {
	Path   string
	Info   *manifestInfo
	Title  string
	Status status
	Note   string

	FixAlloc   bool
	FixJNI     bool
	BumpTarget bool
	Translate  *translationPack
}

var knownTitles = map[string]string{
	"com.playstation.knowledge":          "Wiedza to potęga (Knowledge is Power)",
	"com.playstation.kipdecades":         "Wiedza to potęga: Dekady",
	"com.playstation.iwyk":               "That's You!",
	"com.playstation.frantics":           "Frantics",
	"com.napnokgames.chimparty":          "Chimparty",
	"com.melbot.melbitsworldplaylinkps4": "Melbits World",
	"com.thumbfood.wordhunters":          "Wordhunters (Łowcy słów)",
	"com.superpunkgames.justdealwithit":  "Just Deal With It!",
	"com.sony.singstar":                  "SingStar Mic",
	"com.flavourworks.ericapairing":      "Erica",
	"com.playstation.hiddenagenda":       "Hidden Agenda",
	"com.imaginati.potawar":              "Planet of the Apes: Last Frontier",
}

func readZipFile(f *zip.File) ([]byte, error) {
	rc, err := f.Open()
	if err != nil {
		return nil, err
	}
	defer rc.Close()
	return io.ReadAll(rc)
}

func analyzeAPK(path string, packs []*translationPack) *apkPlan {
	p := &apkPlan{Path: path, Title: filepath.Base(path)}
	z, err := zip.OpenReader(path)
	if err != nil {
		p.Status, p.Note = stError, "to nie jest poprawny plik APK ("+err.Error()+")"
		return p
	}
	defer z.Close()

	files := map[string]*zip.File{}
	abis := map[string]bool{}
	for _, f := range z.File {
		files[f.Name] = f
		if strings.HasPrefix(f.Name, "lib/") && strings.HasSuffix(f.Name, ".so") {
			parts := strings.Split(f.Name, "/")
			if len(parts) == 3 {
				abis[parts[1]] = true
			}
		}
	}
	mf, ok := files["AndroidManifest.xml"]
	if !ok {
		p.Status, p.Note = stError, "brak AndroidManifest.xml (może to plik XAPK/split?)"
		return p
	}
	mb, err := readZipFile(mf)
	if err == nil {
		p.Info, err = parseManifest(mb)
	}
	if err != nil {
		p.Status, p.Note = stError, "nie udało się odczytać manifestu: "+err.Error()
		return p
	}
	if t, ok := knownTitles[p.Info.Package]; ok {
		p.Title = t
	}

	if _, ok := files["lib/arm64-v8a/libmkal.so"]; ok {
		p.Status, p.Note = stAlreadyPatched, "już poprawiona"
		return p
	}

	// Dex scan: Unity JNIBridge proxy present? Already patched?
	for name, f := range files {
		if !(strings.HasPrefix(name, "classes") && strings.HasSuffix(name, ".dex") && !strings.Contains(name, "/")) {
			continue
		}
		b, err := readZipFile(f)
		if err != nil {
			continue
		}
		if bytes.Contains(b, []byte("Lcom/mkfix/")) {
			p.Status, p.Note = stAlreadyPatched, "już poprawiona"
			return p
		}
		if bytes.Contains(b, []byte("Lbitter/jnibridge/JNIBridge$a;")) {
			p.FixJNI = true
		}
	}

	has64 := abis["arm64-v8a"] || abis["x86_64"]
	if len(abis) > 0 && !has64 {
		list := make([]string, 0, len(abis))
		for a := range abis {
			list = append(list, a)
		}
		sort.Strings(list)
		p.Status = stOnly32bit
		p.Note = "tylko biblioteki 32-bit (" + strings.Join(list, ", ") + ") — nie da się tego naprawić łatką; zadziała na urządzeniach z obsługą 32-bit"
		return p
	}

	if f, ok := files["lib/arm64-v8a/libunity.so"]; ok {
		if b, err := readZipFile(f); err == nil && unityAllocBugPresent(b) {
			if err := libUnityPatchable(b); err == nil {
				p.FixAlloc = true
			} else {
				p.Note = "uwaga: libunity.so ma błąd alokatora, ale ma nietypową budowę (" + err.Error() + ")"
			}
		}
	}
	if p.Info.TargetSdk >= 0 && p.Info.TargetSdk < 24 {
		p.BumpTarget = true
	}
	for _, t := range packs {
		if t.Package != p.Info.Package {
			continue
		}
		if f, ok := files[t.Asset]; ok {
			if b, err := readZipFile(f); err == nil && t.matches(b) {
				p.Translate = t
			}
		}
	}

	if p.FixAlloc || p.FixJNI || p.BumpTarget || p.Translate != nil {
		p.Status = stNeedsPatch
	} else {
		p.Status = stNoChanges
		if p.Note == "" {
			p.Note = "nie wymaga poprawek"
		}
	}
	return p
}

func (p *apkPlan) fixList() []string {
	var l []string
	if p.FixJNI {
		l = append(l, "crash przy łączeniu z PlayLink na Androidzie 16")
	}
	if p.FixAlloc {
		l = append(l, "crash alokatora pamięci Unity („16GB of memory”)")
	}
	if p.BumpTarget {
		l = append(l, fmt.Sprintf("blokada instalacji (targetSdk %d → 24) + prośba o uprawnienia", p.Info.TargetSdk))
	}
	if p.Translate != nil {
		l = append(l, fmt.Sprintf("brakujące polskie teksty (%d)", len(p.Translate.Terms)))
	}
	return l
}
