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
    private void button(String text,Runnable action){
        Button b=new Button(this);
        b.setAllCaps(false); b.setText(text);
        b.setOnClickListener(v->action.run());
        panel.addView(b);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("jobs",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);
        panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(48,120,48,120);
        scroll.addView(panel); setContentView(scroll);
        if(state!=null && state.containsKey("export")) export=new File(state.getString("export"));
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        if(export!=null)b.putString("export",export.getPath());
    }
    @Override protected void onResume(){ super.onResume(); draw(); }
    void draw(){
        panel.removeAllViews();
        label("PlayLink Patcher",28);
        if(!message.isEmpty())label(message,16);
        if(busy)return;
        button("Wybierz uniwersalny APK",()->startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),1));
        if(latest().isDirectory()){
            label("Ostatnia poprawka",20);
            label(prefs.getString("summary",""),16);
            button("Zainstaluj poprawioną wersję",()->install(false));
            button("Zainstaluj oryginał",()->install(true));
            button("Zapisz poprawkę",()->chooseExport(false));
            button("Zapisz oryginał",()->chooseExport(true));
        }
        label("Zainstalowane gry",20);
        PackageManager pm=getPackageManager();
        int count=0;
        for(String id:Engine.games)try{
            PackageInfo p=pm.getPackageInfo(id,0);
            ApplicationInfo a=p.applicationInfo;
            ArrayList<File> files=new ArrayList<>();
            files.add(new File(a.sourceDir));
            if(a.splitSourceDirs!=null)for(String path:a.splitSourceDirs)files.add(new File(path));
            button(a.loadLabel(pm)+" • "+p.versionName+"  ("+files.size()+" APK)",()->prepare(files,null));
            count++;
        }catch(PackageManager.NameNotFoundException ignored){}
        if(count==0)label("Nie wykryto obsługiwanych gier.",16);
        label("Przetwarzanie offline. Zachowujemy tylko ostatni zestaw. Zapisz kopię przed kolejną poprawką. Kopia APK nie zawiera danych gry.",14);
    }

    interface Task { String run() throws Exception; }
    void work(Task task){
        busy=true; message="Przetwarzanie…"; draw();
        queue.execute(()->{
            try{ message=task.run(); }
            catch(Exception | LinkageError e){ message="Błąd: "+e; }
            runOnUiThread(()->{ busy=false; if(!isDestroyed())draw(); });
        });
    }
    void prepare(List<File> input,Uri uri){
        new AlertDialog.Builder(this).setTitle("Przygotować poprawkę?")
            .setMessage("Po sukcesie poprzedni zestaw zostanie zastąpiony. Zainstalowana gra pozostanie bez zmian.")
            .setNegativeButton("Anuluj",null).setPositiveButton("Popraw", (dialog,which)->work(()->{
                File dir=new File(getFilesDir(),UUID.randomUUID().toString());
                if(!dir.mkdir())throw new IOException("Brak katalogu roboczego");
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
                        throw new IOException("Nie zapisano wyniku");
                    clearJob(old);
                    return "Podpis zweryfikowany. Przed instalacją zapisz oryginał.";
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
        new AlertDialog.Builder(this).setTitle("Zapisz każdy APK zestawu").setItems(parts,(d,i)->{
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
            return "Zapisano APK";
        });
    }
    void install(boolean original){
        if(!getPackageManager().canRequestPackageInstalls()){
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));
            return;
        }
        new AlertDialog.Builder(this).setTitle("Instalacja gry")
            .setMessage("Przy innym podpisie Android odrzuci aktualizację. Ręczne odinstalowanie gry usuwa jej dane. Po instalacji sprawdź uprawnienia gry, np. mikrofon.")
            .setNegativeButton("Anuluj",null).setPositiveButton("Kontynuuj",(d,w)->work(()->{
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
                    PendingIntent callback=PendingIntent.getBroadcast(this,id,new Intent(this,InstallResult.class),
                        PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
                    session.commit(callback.getIntentSender());
                }catch(Exception e){pi.abandonSession(id);throw e;}
                return "Przekazano do instalatora Androida.";
            })).show();
    }
}
