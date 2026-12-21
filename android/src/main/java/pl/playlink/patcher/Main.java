package pl.playlink.patcher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class Main extends Activity {
    private static final ExecutorService queue=Executors.newSingleThreadExecutor();
    private LinearLayout panel;
    private static final ExecutorService scans=Executors.newSingleThreadExecutor();
    private volatile int generation;
    @Override protected void onDestroy(){generation++;super.onDestroy();}
    private Button english, polish;
    private int dp(int size){return Math.round(size*getResources().getDisplayMetrics().density);}
    private Button languageButton(String name,boolean usePolish){
        Button b=new Button(this);
        b.setText(name);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setMinHeight(dp(48));
        b.setOnClickListener(v->chooseLanguage(usePolish));
        return b;
    }
    private void chooseLanguage(boolean usePolish){
        if(busy)return;
        Lang.polish=usePolish;
        prefs.edit().putBoolean("polish",usePolish).apply();
        message="";
        draw();
    }
    private void highlight(Button b,boolean selected){
        b.setSelected(selected);
        b.setEnabled(!busy);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(selected?0xff194bb0:0xffe6eefb));
        b.setTextColor(selected?0xffffffff:0xff16386a);
    }
    private SharedPreferences prefs;
    private boolean busy;
    private String message="";
    private File export;
    private File latest(){ return new File(getFilesDir(),prefs.getString("latest","none")); }
    private void label(String s,int size){
        TextView t=new TextView(this);
        t.setText(s); t.setTextSize(size); t.setPadding(0,20,0,20);
        panel.addView(t);
    }
    private Button button(String text,Runnable action){
        Button b=new Button(this);
        b.setAllCaps(false); b.setText(text);
        b.setOnClickListener(v->action.run());
        panel.addView(b);
        return b;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("jobs",MODE_PRIVATE);
        Lang.polish=prefs.getBoolean("polish",false);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        TextView heading=new TextView(this);
        heading.setText("PlayLink Patcher   0.3");
        heading.setTextSize(22);
        heading.setPadding(dp(16),dp(10),dp(16),0);
        root.addView(heading);
        TextView title=new TextView(this);
        title.setText("Language / Język");
        title.setPadding(dp(16),dp(6),dp(16),0);
        root.addView(title);
        LinearLayout languages=new LinearLayout(this);
        languages.setPadding(dp(10),0,dp(10),dp(4));
        english=languageButton("English",false);
        polish=languageButton("Polski",true);
        languages.addView(english,new LinearLayout.LayoutParams(0,-2,1));
        languages.addView(polish,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(languages);
        ScrollView scroll=new ScrollView(this);
        panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12),dp(6),dp(12),dp(24));
        scroll.addView(panel);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        if(!prefs.contains("polish")){
            new AlertDialog.Builder(this)
                .setTitle("Language / Język")
                .setItems(new String[]{"English","Polski"},(dialog,index)->chooseLanguage(index==1))
                .show();
        }
        if(state!=null && state.containsKey("export")) export=new File(state.getString("export"));
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        if(export!=null)b.putString("export",export.getPath());
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener observer=(p,key)->{
        if("installResult".equals(key) && !isDestroyed())draw();
    };
    @Override protected void onResume(){
        super.onResume();
        prefs.registerOnSharedPreferenceChangeListener(observer);
        draw();
    }
    @Override protected void onPause(){
        prefs.unregisterOnSharedPreferenceChangeListener(observer);
        super.onPause();
    }
    void draw(){
        final int screen=++generation;
        panel.removeAllViews();
        highlight(english,!Lang.polish);
        highlight(polish,Lang.polish);
        String result=prefs.getString("installResult","");
        if(!result.isEmpty()){
            label(Lang.t("Installation details","Szczegóły instalacji"),18);
            TextView detail=new TextView(this);
            detail.setText(result);
            detail.setTextIsSelectable(true);
            panel.addView(detail);
            button(Lang.t("Copy details","Kopiuj szczegóły"),()->getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("PlayLink",result)));
            button(Lang.t("Dismiss","Zamknij"),()->prefs.edit().remove("installResult").apply());
        }else if(!message.isEmpty())label(message,16);
        if(busy)return;
        button(Lang.t("Choose an APK file","Wybierz plik APK"),()->startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),1));
        label(Lang.t("Choose a single APK from your phone. For split APKs, select the installed game below.",
            "Wskaż jeden plik APK z pamięci telefonu. Jeśli gra składa się z kilku plików APK, wybierz ją z listy zainstalowanych gier."),14);
        if(latest().isDirectory()){
            label(Lang.t("Last patch","Ostatnia poprawka"),20);
            label(prefs.getString("summary",""),16);
            button(Lang.t("Install patched version","Zainstaluj poprawioną wersję"),()->install(false));
            button(Lang.t("Install original","Zainstaluj oryginał"),()->install(true));
            button(Lang.t("Save patched APK","Zapisz poprawkę"),()->chooseExport(false));
            button(Lang.t("Save original","Zapisz oryginał"),()->chooseExport(true));
        }
        label(Lang.t("Installed games","Zainstalowane gry"),20);
        PackageManager pm=getPackageManager();
        int count=0;
        for(String id:Engine.games)try{
            PackageInfo p=pm.getPackageInfo(id,0);
            ApplicationInfo a=p.applicationInfo;
            String title=a.loadLabel(pm).toString();
            if("com.playstation.hiddenagenda".equals(id) || "com.flavourworks.ericapairing".equals(id)){
                button(title+" • "+Lang.t("No patch needed","Nie wymaga poprawki"),()->
                    new AlertDialog.Builder(this).setTitle(title)
                        .setMessage(Lang.t("This game does not need a patch.","Ta gra nie wymaga poprawki."))
                        .setPositiveButton("OK",null).show());
            }else{
                ArrayList<File> files=new ArrayList<>();
                files.add(new File(a.sourceDir));
                if(a.splitSourceDirs!=null)for(String path:a.splitSourceDirs)files.add(new File(path));
                String name=title+" • "+p.versionName;
                Button game=button(name+"\n"+Lang.t("Checking…","Sprawdzanie…"),()->{});
                game.setEnabled(false);
                scans.execute(()->{
                    if(screen!=generation)return;
                    PatchState status=PatchState.check(files,a.targetSdkVersion);
                    runOnUiThread(()->{
                        if(screen!=generation || isDestroyed())return;
                        game.setText(name+"\n"+status.label());
                        game.setEnabled(true);
                        game.setOnClickListener(v->{
                            if(status==PatchState.PATCHED || status==PatchState.ONLY32){
                                String detail=status==PatchState.PATCHED
                                    ?Lang.t("A known patch was detected. No new copy was created.",
                                        "Wykryto ślady poprawki. Nie utworzono kolejnej kopii.")
                                    :Lang.t("This game requires 32-bit support.","Gra wymaga obsługi aplikacji 32-bitowych.");
                                new AlertDialog.Builder(this).setTitle(title).setMessage(detail).setPositiveButton("OK",null).show();
                            }else prepare(files,null);
                        });
                    });
                });
            }
            count++;
        }catch(PackageManager.NameNotFoundException ignored){}
        if(count==0)label(Lang.t("No supported games found.","Nie wykryto obsługiwanych gier."),16);
        label(Lang.t("Offline processing. Only the last set is kept. Export it before patching another game. APK backups do not include game data.","Przetwarzanie offline. Zachowujemy tylko ostatni zestaw. Zapisz kopię przed kolejną poprawką. Kopia APK nie zawiera danych gry."),14);
    }

    interface Task { String run() throws Exception; }
    void work(Task task){
        prefs.edit().remove("installResult").apply();
        busy=true; message=Lang.t("Processing…","Przetwarzanie…"); draw();
        queue.execute(()->{
            try{ message=task.run(); }
            catch(Exception | LinkageError e){ message=Lang.t("Error: ","Błąd: ")+e; }
            runOnUiThread(()->{ busy=false; if(!isDestroyed())draw(); });
        });
    }
    void prepare(List<File> input,Uri uri){
        new AlertDialog.Builder(this).setTitle(Lang.t("Prepare patch?","Przygotować poprawkę?"))
            .setMessage(Lang.t("A successful patch replaces your previous set. The installed game will stay unchanged.","Po sukcesie poprzedni zestaw zostanie zastąpiony. Zainstalowana gra pozostanie bez zmian."))
            .setNegativeButton(Lang.t("Cancel","Anuluj"),null).setPositiveButton(Lang.t("Patch","Popraw"), (dialog,which)->work(()->{
                File dir=new File(getFilesDir(),UUID.randomUUID().toString());
                if(!dir.mkdir())throw new IOException(Lang.t("Cannot create working directory","Brak katalogu roboczego"));
                File old=latest();
                try{
                    int n=uri!=null?1:input.size();
                    File[] source=new File[n];
                    for(int i=0;i<n;i++){
                        source[i]=new File(dir,"original"+i+".apk");
                        Engine.save(uri!=null?getContentResolver().openInputStream(uri):new FileInputStream(input.get(i)),source[i]);
                    }
                    String summary=Engine.run(this,source,dir);
                    if(!prefs.edit().putString("latest",dir.getName()).putString("summary",summary).putInt("count",n).commit())
                        throw new IOException(Lang.t("Could not save result","Nie zapisano wyniku"));
                    clearJob(old);
                    return Lang.t("Signature verified. Save the original before installation.","Podpis zweryfikowany. Przed instalacją zapisz oryginał.");
                }finally{ if(!latest().equals(dir))clearJob(dir); }
            })).show();
    }
    void clearJob(File dir){
        File[] files=dir.listFiles();
        if(files!=null){for(File file:files)file.delete();dir.delete();}
    }
    File part(boolean original,int i){return new File(latest(),(original?"original":"")+i+".apk");}
    void chooseExport(boolean original){
        int n=prefs.getInt("count",1);
        String[] parts=new String[n];
        for(int i=0;i<n;i++)parts[i]=part(original,i).getName();
        new AlertDialog.Builder(this).setTitle(Lang.t("Save each APK in the set","Zapisz każdy APK zestawu")).setItems(parts,(d,i)->{
            export=part(original,i);
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.android.package-archive")
                .putExtra(Intent.EXTRA_TITLE,prefs.getString("summary","").split("\n")[0]+"-"+parts[i]),2);
        }).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null)return;
        Uri uri=data.getData();
        if(request==1)prepare(null,uri);
        if(request==2)work(()->{
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                Engine.copy(new FileInputStream(export),out);
            }
            return Lang.t("APK saved","Zapisano APK");
        });
    }
    static boolean conflict(SigningInfo old,SigningInfo update){
        if(old==null || update==null)return false;
        Signature[] a=old.getApkContentsSigners(),b=update.getApkContentsSigners();
        if(a==null || b==null || a.length!=1 || b.length!=1 || a[0].equals(b[0]))return false;
        Signature[] history=update.getSigningCertificateHistory();
        if(history!=null && Arrays.asList(history).contains(a[0]))return false;
        Signature[] previous=old.getSigningCertificateHistory();
        return previous==null || !Arrays.asList(previous).contains(b[0]);
    }
    void install(boolean original){
        if(!getPackageManager().canRequestPackageInstalls()){
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));
            return;
        }
        new AlertDialog.Builder(this).setTitle(Lang.t("Install game","Instalacja gry"))
            .setMessage(Lang.t("Android rejects updates with a different signature. Uninstalling the game deletes its data. Check permissions such as microphone access after installation.","Przy innym podpisie Android odrzuci aktualizację. Ręczne odinstalowanie gry usuwa jej dane. Po instalacji sprawdź uprawnienia gry, np. mikrofon."))
            .setNegativeButton(Lang.t("Cancel","Anuluj"),null).setPositiveButton(Lang.t("Continue","Kontynuuj"),(d,w)->work(()->{
                PackageManager pm=getPackageManager();
                PackageInfo apk=pm.getPackageArchiveInfo(part(original,0).getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
                String gamePackage=prefs.getString("summary","").split("\n")[0];
                if(apk!=null){
                    gamePackage=apk.packageName;
                    try{
                        PackageInfo current=pm.getPackageInfo(gamePackage,PackageManager.GET_SIGNING_CERTIFICATES);
                        if(conflict(current.signingInfo,apk.signingInfo)){
                            String result=gamePackage+"\n"+Lang.t(
                                "Different signing certificates. Android cannot update this game with the selected APK. Use a matching signed APK or back up your game data before uninstalling. APK copies do not include saves.",
                                "Podpisy aplikacji są różne. Android nie zaktualizuje gry tym plikiem APK. Użyj APK z pasującym podpisem lub zabezpiecz dane przed odinstalowaniem gry. Kopia APK nie zawiera zapisów gry.");
                            prefs.edit().putString("installResult",result).apply();
                            return "";
                        }
                    }catch(PackageManager.NameNotFoundException absent){ /* New installation. */ }
                }
                PackageInstaller pi=getPackageManager().getPackageInstaller();
                int id=pi.createSession(new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL));
                try(PackageInstaller.Session session=pi.openSession(id)){
                    for(int i=0;i<prefs.getInt("count",1);i++){
                        File file=part(original,i);
                        try(OutputStream out=session.openWrite(file.getName(),0,file.length())){
                            Engine.copy(new FileInputStream(file),out);
                            session.fsync(out);
                        }
                    }
                    PendingIntent callback=PendingIntent.getBroadcast(this,id,new Intent(this,InstallResult.class).putExtra("gamePackage",gamePackage),
                        PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
                    session.commit(callback.getIntentSender());
                }catch(Exception e){pi.abandonSession(id);throw e;}
                return Lang.t("Sent to the Android installer.","Przekazano do instalatora Androida.");
            })).show();
    }
}
