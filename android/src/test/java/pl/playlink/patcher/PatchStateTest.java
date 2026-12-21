package pl.playlink.patcher;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class PatchStateTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();
    File apk(String name,String value)throws Exception{
        File file=temp.newFile();
        try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(file))){
            zip.putNextEntry(new ZipEntry(name));
            zip.write(new byte[65533]);
            zip.write(value.getBytes("UTF-8"));
        }
        return file;
    }
    @Test public void detectWithoutChangingInput()throws Exception{
        File base=apk("classes.dex","Lbitter/jnibridge/JNIBridge$a;");
        long bytes=base.length();
        assertEquals(PatchState.AVAILABLE,PatchState.check(Arrays.asList(base),26));
        assertEquals(PatchState.PATCHED,PatchState.check(Arrays.asList(base,apk(Engine.ALLOC,"")),26));
        assertEquals(PatchState.PATCHED,PatchState.check(Arrays.asList(apk("classes2.dex","Lcom/mkfix/Fix;")),24));
        assertEquals(PatchState.PATCHED,PatchState.check(Arrays.asList(apk(Engine.MARK,"")),24));
        assertEquals(PatchState.ONLY32,PatchState.check(Arrays.asList(apk("lib/armeabi-v7a/a.so","")),21));
        assertEquals(PatchState.UNKNOWN,PatchState.check(Arrays.asList(temp.newFile()),24));
        assertEquals(bytes,base.length());
    }
}
