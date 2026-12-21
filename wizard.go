package main

import (
	"encoding/json"
	"encoding/base64"
	"os/exec"
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"time"
)

func sendEvent(kind string, values ...string) {
	for i,v := range values { values[i]=base64.StdEncoding.EncodeToString([]byte(v)) }
	fmt.Println(kind+"\t"+strings.Join(values,"\t"))
}

func wizard() error {
	exe, err := os.Executable()
	if err != nil { return err }
	tools, err := findTools(filepath.Dir(exe))
	if err != nil { return err }
	dir := os.Getenv("PLAYLINK_INPUT")
	entries, err := os.ReadDir(dir)
	if err != nil { return err }
	packs := loadPacks()
	var plans []*apkPlan
	for _, e := range entries {
		if e.IsDir() || !strings.EqualFold(filepath.Ext(e.Name()), ".apk") { continue }
		p := analyzeAPK(filepath.Join(dir, e.Name()), packs)
		id := ""
		details := p.Note
		if p.Status == stNeedsPatch {
			id = fmt.Sprint(len(plans))
			plans = append(plans, p)
			details = strings.Join(p.fixList(), " • ")
			if p.Note != "" { details += " • " + p.Note }
		}
		sendEvent("item", id, p.Title, e.Name(), details)
	}
	sendEvent("ready", fmt.Sprint(len(plans)))
	if len(plans) == 0 { return nil }
	var ids []int
	if err := json.NewDecoder(os.Stdin).Decode(&ids); err != nil || len(ids)==0 { return nil }
	seen := map[int]bool{}
	for _, id := range ids {
		if id<0 || id>=len(plans) || seen[id] { return fmt.Errorf("invalid selection") }
		seen[id]=true
	}
	out := filepath.Join(dir, "Patched-"+time.Now().Format("20060102-150405.000"))
	if err := os.Mkdir(out,0755); err != nil { return err }
	sendEvent("output",out)
	log, err := os.Create(filepath.Join(out,"patch.log"))
	if err != nil { return err }
	defer log.Close()
	tmp, err := os.MkdirTemp("","playlink-")
	if err != nil { return err }
	defer os.RemoveAll(tmp)
	ok := 0
	for i,id := range ids {
		p := plans[id]
		work := filepath.Join(tmp,fmt.Sprint(i))
		fmt.Fprintln(log,p.Path)
		stage := 0
		result, notes, err := patchAPK(tools,p,work,log,func(action string) {
			sendEvent("progress",p.Title,action,fmt.Sprint((i*4+stage)*100/(4*len(ids))))
			stage++
		})
		if err == nil { err = moveFile(result,filepath.Join(out,filepath.Base(p.Path))) }
		os.RemoveAll(work)
		if err != nil {
			fmt.Fprintln(log,err)
			sendEvent("result",p.Title,"Failed: "+firstLine(err))
		} else {
			ok++
			sendEvent("result",p.Title,strings.Join(append([]string{"Patched"},notes...)," • "))
		}
	}
	sendEvent("done",fmt.Sprint(ok),fmt.Sprint(len(ids)-ok))
	return nil
}

func launchWizard() error {
	exe, err := os.Executable()
	if err != nil { return err }
	root := filepath.Dir(exe)
	java := "java"
	if isWindows { java="javaw.exe" }
	args:=[]string{"-cp",filepath.Join(root,"tools","wizard.jar"),"Wizard",exe}
	if len(os.Args)>1 {
		path,err:=filepath.Abs(os.Args[1])
		if err==nil {args=append(args,path)}
	}
	cmd:=exec.Command(filepath.Join(root,"runtime","bin",java),args...)
	cmd.Dir=root
	return cmd.Run()
}
