package pl.playlink.patcher;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

enum PatchState {
    PATCHED("Patch detected","Wykryto poprawkę"),
    AVAILABLE("Patch available","Dostępna poprawka"),
    ONLY32("32-bit only","Tylko 32 bity"),
    UNKNOWN("Status unknown","Nie ustalono statusu");

    final String en,pl;
    PatchState(String en,String pl){this.en=en;this.pl=pl;}
    String label(){return Lang.t(en,pl);}

    // Bound memory use even for large Unity libraries. Keep overlap for markers across buffers.
    private static int markers(ZipFile zip,ZipEntry e,String old,String fix) throws IOException {
        int overlap=Math.max(old.length(),fix.length())-1, kept=0, flags=0;
        byte[] buffer=new byte[65536+overlap];
        try(InputStream in=zip.getInputStream(e)){
            int n;
            while((n=in.read(buffer,kept,65536))>0){
                int size=kept+n;
                String part=new String(buffer,0,size,StandardCharsets.ISO_8859_1);
                if(part.contains(fix))return 2;
                if(part.contains(old))flags=1;
                kept=Math.min(overlap,size);
                System.arraycopy(buffer,size-kept,buffer,0,kept);
            }
        }
        return flags;
    }
    static PatchState check(List<File> files,int sdk){
        boolean needs=sdk>0 && sdk<24, nativeCode=false, arm64=false;
        if(files.isEmpty())return UNKNOWN;
        try{
            for(File file:files)try(ZipFile z=new ZipFile(file)){
                if(z.getEntry(Engine.MARK)!=null || z.getEntry(Engine.ALLOC)!=null)return PATCHED;
                Enumeration<? extends ZipEntry> it=z.entries();
                while(it.hasMoreElements()){
                    ZipEntry e=it.nextElement();
                    String name=e.getName();
                    if(name.startsWith("lib/") && name.endsWith(".so")){
                        nativeCode=true;
                        if(name.startsWith("lib/arm64-v8a/") || name.startsWith("lib/x86_64/"))arm64=true;
                    }
                    int bits=0;
                    if(name.matches("classes[0-9]*\\.dex"))
                        bits=markers(z,e,"Lbitter/jnibridge/JNIBridge$a;","Lcom/mkfix/");
                    else if(name.equals(Engine.UNITY))
                        bits=markers(z,e,"Using memoryadresses from more that 16GB of memory","libmkal.so");
                    if(bits==2)return PATCHED;
                    needs|=bits==1;
                }
            }
        }catch(IOException|RuntimeException e){return UNKNOWN;}
        if(nativeCode && !arm64)return ONLY32;
        return needs?AVAILABLE:UNKNOWN;
    }
}
