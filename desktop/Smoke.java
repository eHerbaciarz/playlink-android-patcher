import javax.swing.*;
import java.nio.file.*;

public class Smoke {
    public static void main(String[] args) throws Exception {
        Path dir=Files.createTempDirectory("APK Łódź ");
        Files.writeString(dir.resolve("invalid.apk"),"test");
        SwingUtilities.invokeAndWait(()->{
            Wizard w=new Wizard(args);
            w.setVisible(true);
            if(w.pl)throw new AssertionError();
            w.language.setSelectedIndex(1);
            w.path.setText("\""+dir+"\"");
            w.next.doClick();
            new Timer(250,e->{
                if(w.busy)return;
                boolean ok=w.isShowing() && w.items.size()==1 && w.items.get(0)[1].isEmpty() && !w.next.isEnabled() && w.pl;
                w.close();
                System.exit(ok?0:1);
            }).start();
        });
        Thread.sleep(20000);
        System.exit(2);
    }
}
