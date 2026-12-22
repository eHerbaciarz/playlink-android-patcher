import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Wizard extends JFrame {
    static final Color NAVY=new Color(18,34,61), BLUE=new Color(30,85,191),
        MUTED=new Color(72,91,117), PALE=new Color(239,244,251), WHITE=Color.WHITE;
    final String exe;
    final Path settings;
    boolean pl, busy, writing;
    JPanel body, foot, rows;
    JTextField path;
    JLabel caption, status;
    JButton next;
    JProgressBar bar;
    String folder="", output="";
    Process worker;
    final Map<Integer,JCheckBox> choices=new LinkedHashMap<>();
    final List<String[]> items=new ArrayList<>();
    final JComboBox<String> language=new JComboBox<>(new String[]{"English","Polski"});
    String t(String en,String pol){return pl?pol:en;}

    static JPanel panel(LayoutManager lm, Color c){
        JPanel p=new JPanel(lm); p.setBackground(c); return p;
    }
    static JLabel text(String s,int size,Color c){
        JLabel label=new JLabel();
        label.putClientProperty("html.disable",Boolean.TRUE);
        label.setText(s); label.setForeground(c);
        label.setFont(new Font("Dialog",size>=18?Font.BOLD:Font.PLAIN,size));
        return label;
    }
    JButton button(String name,boolean primary,Runnable action){
        JButton b=new JButton(name);
        b.setBackground(primary?BLUE:PALE); b.setForeground(primary?WHITE:NAVY);
        b.setFont(new Font("Dialog",Font.BOLD,14));
        b.setBorder(new EmptyBorder(11,21,11,21)); b.setFocusPainted(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e->action.run()); return b;
    }
    Wizard(String[] args){
        super("PlayLink Patcher");
        exe=args[0];
        settings=Paths.get(exe).resolveSibling("language.txt");
        try { pl=Files.readString(settings).trim().equals("pl"); } catch(IOException ignored){}
        if(args.length>1){
            File f=new File(args[1]); folder=f.isFile()?f.getParent():f.getPath();
        }
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){close();}});
        JPanel header=panel(new BorderLayout(),NAVY);
        header.setBorder(new EmptyBorder(20,30,20,30));
        header.add(text("PlayLink Patcher",23,WHITE),BorderLayout.WEST);
        language.setSelectedIndex(pl?1:0);
        language.setPreferredSize(new Dimension(120,32));
        header.add(language,BorderLayout.EAST); add(header,BorderLayout.NORTH);
        body=panel(new BorderLayout(0,20),WHITE);
        body.setBorder(new EmptyBorder(24,30,20,30)); add(body);
        foot=panel(new FlowLayout(FlowLayout.RIGHT,10,14),WHITE);
        foot.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,PALE),new EmptyBorder(0,0,0,20)));
        add(foot,BorderLayout.SOUTH);
        language.addActionListener(e->{
            pl=language.getSelectedIndex()==1;
            try{ Files.writeString(settings,pl?"pl":"en"); }
            catch(IOException err){notice(t("Language changed for this session only.","Język zmieniono tylko na tę sesję."));}
            folder=path.getText(); home();
        });
        setMinimumSize(new Dimension(690,480));
        setSize(820,556); setLocationRelativeTo(null); home();
    }
    void notice(String s){ JOptionPane.showMessageDialog(this,s,getTitle(),JOptionPane.INFORMATION_MESSAGE); }
    void close(){
        if(writing){ notice(t("Please wait for patching to finish.","Poczekaj na zakończenie pracy.")); return; }
        stopWorker(); dispose();
    }
    void stopWorker(){
        if(worker!=null){
            try{worker.getOutputStream().close();}catch(IOException ignored){}
            if(worker.isAlive())worker.destroy();
            worker=null;
        }
    }
    void page(int step,String title,String hint){
        body.removeAll(); foot.removeAll(); getRootPane().setDefaultButton(null);
        JPanel top=panel(new GridLayout(3,1,0,5),WHITE);
        top.add(text(t("STEP ","KROK ")+step+" / 3      •      Android 15, 16, 17 "+t("(17 untested)","(17 bez testów)"),13,BLUE));
        top.add(text(title,23,NAVY)); top.add(text(hint,14,MUTED));
        body.add(top,BorderLayout.NORTH);
        caption=text(" ",13,MUTED);body.add(caption,BorderLayout.SOUTH);
        language.setEnabled(step==1 && !busy);
    }
    void refresh(){revalidate();repaint();}
    void primary(String label,Runnable run){
        next=button(label,true,run);foot.add(next);getRootPane().setDefaultButton(next); refresh();
    }
    void home(){
        stopWorker(); busy=false; items.clear(); choices.clear();output="";
        page(1,t("Choose your APK folder","Wybierz folder z plikami APK"),
            t("Paste a folder path or browse for your PlayLink backups.","Wklej ścieżkę lub wskaż folder z kopiami gier PlayLink."));
        JPanel form=panel(new BorderLayout(0,15),WHITE);
        JPanel line=panel(new BorderLayout(10,0),WHITE);
        path=new JTextField(folder);path.setFont(new Font("Dialog",0,15));
        path.setBorder(new CompoundBorder(new LineBorder(new Color(168,185,210)),new EmptyBorder(8,10,8,10)));
        line.add(path);line.add(button(t("Browse…","Przeglądaj…"),false,()->{
            JFileChooser chooser=new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setDialogTitle(t("APK folder","Folder APK"));
            if(chooser.showDialog(this,t("Select","Wybierz"))==JFileChooser.APPROVE_OPTION)
                path.setText(chooser.getSelectedFile().getAbsolutePath());
        }),BorderLayout.EAST);
        form.add(line,BorderLayout.NORTH);
        JPanel card=panel(new GridLayout(2,1),PALE);
        card.setBorder(new EmptyBorder(8,18,8,18));
        card.add(text(t("Your originals stay untouched","Oryginały pozostaną bez zmian"),18,NAVY));
        card.add(text(t("Patched copies go into a new subfolder. You choose which games to patch.",
            "Wybierzesz gry do poprawienia. Kopie trafią do nowego podfolderu."),14,MUTED));
        form.add(card);body.add(form);
        caption.setText(t("Portable 1.2.1    •    Offline processing    •    No installation required",
            "Wersja przenośna 1.2.1    •    Praca offline    •    Bez instalacji"));
        foot.add(button(t("Exit","Zamknij"),false,this::close));
        primary(t("Scan folder  →","Skanuj folder  →"),this::scan);
        SwingUtilities.invokeLater(()->path.requestFocusInWindow());
    }
    void scan(){
        String s=path.getText().trim();
        if(s.length()>1 && s.startsWith("\"") && s.endsWith("\""))s=s.substring(1,s.length()-1);
        if(s.isEmpty() || !new File(s).isDirectory()){
            notice(t("Choose an existing folder.","Wybierz istniejący folder."));return;
        }
        folder=new File(s).getAbsolutePath();
        ProcessBuilder pb=new ProcessBuilder(exe,"--wizard");
        pb.environment().put("PLAYLINK_INPUT",folder);
        pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        try{worker=pb.start();}catch(IOException ex){notice(ex.getMessage());return;}
        Process task=worker;
        busy=true;
        page(2,t("Scanning…","Skanowanie…"),folder);
        bar=new JProgressBar();bar.setIndeterminate(true);
        JPanel progress=panel(new BorderLayout(),WHITE);progress.add(bar,BorderLayout.NORTH);body.add(progress);
        foot.add(button(t("Back","Wstecz"),false,this::home)); refresh();
        new Thread(()->{
            try(BufferedReader in=new BufferedReader(new InputStreamReader(task.getInputStream(),UTF_8))){
                String line;
                while((line=in.readLine())!=null){
                    String[] event=line.split("\\t",-1);
                    for(int i=1;i<event.length;i++)event[i]=new String(Base64.getDecoder().decode(event[i]),UTF_8);
                    SwingUtilities.invokeLater(()->{if(worker==task)handle(event);});
                }
            }catch(Exception ignored){}
            SwingUtilities.invokeLater(()->{if(worker==task && busy)fail(t("Processing stopped unexpectedly.","Przetwarzanie przerwane."));});
        },"wizard-events").start();
    }
    void showList(){
        rows=panel(new GridLayout(0,1,0,7),WHITE);
        JPanel holder=panel(new BorderLayout(),WHITE);holder.add(rows,BorderLayout.NORTH);
        JScrollPane pane=new JScrollPane(holder);pane.setBorder(null);
        pane.getVerticalScrollBar().setUnitIncrement(24);body.add(pane);
    }
    void updateCount(){
        long count=choices.values().stream().filter(AbstractButton::isSelected).count();
        next.setEnabled(count>0);
        caption.setText(t("Selected: ","Wybrano: ")+count+" / "+items.size());
    }
    void review(){
        busy=false;
        page(2,t("Review fixes","Sprawdź poprawki"),items.isEmpty()?t("No APK files in this folder.","Brak plików APK w tym folderze."):
            t("Only games with available fixes can be selected.","Możesz zaznaczyć tylko gry z dostępnymi poprawkami."));
        showList();
        for(String[] m:items){
            JCheckBox b=new JCheckBox(m[2]+"    ·    "+m[3]);
            b.putClientProperty("html.disable",Boolean.TRUE);
            b.setBackground(PALE); b.setForeground(NAVY); b.setFont(new Font("Dialog",Font.BOLD,14));
            boolean valid=!m[1].isEmpty();b.setSelected(valid);b.setEnabled(valid);
            if(valid)choices.put(Integer.valueOf(m[1]),b);
            b.addActionListener(e->updateCount());
            JPanel row=panel(new GridLayout(2,1),PALE);row.setBorder(new EmptyBorder(5,9,5,9));
            row.add(b);row.add(text("      "+local(m[4]),13,MUTED));rows.add(row);
        }
        foot.add(button(t("Back","Wstecz"),false,this::home));
        primary(t("Patch selected  →","Zastosuj poprawki  →"),this::patch);
        updateCount();
    }
    void patch(){
        List<Integer> ids=new ArrayList<>();
        choices.forEach((id,b)->{if(b.isSelected())ids.add(id);});
        if(ids.isEmpty())return;
        writing=busy=true;
        page(3,t("Patching games","Poprawianie gier"),t("Keep this window open until the process finishes.","Nie zamykaj okna do zakończenia pracy."));
        showList(); bar=new JProgressBar();bar.setPreferredSize(new Dimension(260,12));
        foot.add(bar); status=text("…",14,NAVY);rows.add(status); refresh();
        try(OutputStream out=worker.getOutputStream()){out.write((ids.toString()+"\n").getBytes(UTF_8));}
        catch(IOException ex){fail(ex.getMessage());}
    }
    void handle(String[] m){
        switch(m[0]){
        case "item": items.add(m);break;
        case "ready":review();break;
        case "output":output=m[1];caption.setText(output);break;
        case "progress":status.setText(m[1]+"   •   "+local(m[2]));bar.setValue(Integer.parseInt(m[3]));break;
        case "result":rows.add(text(m[1]+"   •   "+local(m[2]),14,NAVY));refresh();break;
        case "done":
            writing=busy=false;bar.setValue(100);
            status.setText(t("Patched: ","Poprawiono: ")+m[1]+t("     Failed: ","     Błędy: ")+m[2]);
            finish();break;
        case "error":fail(local(m[1]));break;
        }
    }
    void fail(String msg){
        busy=writing=false;
        if(output.isEmpty()){home();notice(msg);}
        else {status.setText(msg);finish();}
    }
    void finish(){
        List<Component> results=Arrays.asList(rows.getComponents());
        page(3,t("Processing complete","Zakończono pracę"),
            t("Your originals are unchanged. See patch.log for details.","Oryginały pozostały bez zmian. Szczegóły znajdziesz w patch.log."));
        showList();for(Component c:results)rows.add(c);
        caption.setText(output);
        foot.add(button(t("Start over","Od początku"),false,this::home));
        foot.add(button(t("Open folder","Otwórz folder"),false,()->{
            try{Desktop.getDesktop().open(new File(output));}catch(Exception e){notice(output);}
        }));
        primary(t("Finish","Zakończ"),this::close);
    }
    String local(String s){
        if(!pl)return s;
        return s.replace("Invalid APK","Nieprawidłowy APK").replace("Missing AndroidManifest.xml (XAPK or split APK?)","Brak AndroidManifest.xml (XAPK lub split APK?)")
            .replace("Cannot read manifest","Nie można odczytać manifestu").replace("Already patched","Już poprawiono")
            .replace("32-bit libraries only","Tylko biblioteki 32-bitowe").replace("requires a device with 32-bit support","wymaga telefonu z obsługą aplikacji 32-bitowych")
            .replace("Unsupported libunity.so layout for allocator fix","Nieobsługiwany układ libunity.so")
            .replace("No changes needed","Brak potrzebnych poprawek").replace("PlayLink connection crash on Android 16","Błąd połączenia PlayLink na Androidzie 16")
            .replace("Unity memory allocator crash","Błąd alokatora pamięci Unity").replace("Installation block","Blokada instalacji")
            .replace("and permission request","i prośba o uprawnienia").replace("Missing Polish strings","Brakujące polskie teksty")
            .replace("Unpacking","Rozpakowywanie").replace("Patching","Poprawianie").replace("Rebuilding","Przebudowa").replace("Signing","Podpisywanie")
            .replace("Patched","Poprawiono").replace("Failed:","Błąd:").replace("Enable permissions such as microphone access manually in app settings","Nadaj uprawnienia, np. do mikrofonu, w ustawieniach aplikacji");
    }
    public static void main(String[] args){
        UIManager.put("Button.gradient",null);
        SwingUtilities.invokeLater(()->new Wizard(args).setVisible(true));
    }
}
