package pl.playlink.patcher;

import android.content.Context;
import android.content.pm.*;
import android.security.keystore.*;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;
import com.android.apksig.*;

final class Engine {
    static { System.loadLibrary("core"); }
    static native int transform(String path, int kind);
    static final List<String> games = Arrays.asList(
        "com.playstation.knowledge",
        "com.playstation.kipdecades",
        "com.playstation.iwyk",
        "com.playstation.frantics",
        "com.napnokgames.chimparty",
        "com.melbot.melbitsworldplaylinkps4",
        "com.thumbfood.wordhunters",
        "com.superpunkgames.justdealwithit",
        "com.sony.singstar",
        "com.flavourworks.ericapairing",
        "com.playstation.hiddenagenda",
        "com.imaginati.potawar");
    static final String UNITY = "lib/arm64-v8a/libunity.so";
    static final String ALLOC = "lib/arm64-v8a/libmkal.so";
    static final String WORDS = "assets/bin/Data/1616c5e325e71ef49bfbf99f351b0cb2";
    static final String MARK = "assets/playlink-patcher.version";

    static void copy(InputStream src, OutputStream dest) throws IOException {
        try (InputStream in = src) {
            byte[] buf = new byte[65536];
            int n;
            while ((n=in.read(buf))!=-1) dest.write(buf,0,n);
        }
    }

    static void save(InputStream in, File file) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) { copy(in,out); }
    }

    static ApkSigner.SignerConfig key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        String id = "playlink-v1";
        if (!store.containsAlias(id)) {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
            gen.initialize(new KeyGenParameterSpec.Builder(id,KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                .setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA512)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                .setKeySize(2048).build());
            gen.generateKeyPair();
        }
        return new ApkSigner.SignerConfig.Builder("PlayLink",(PrivateKey)store.getKey(id,null),
            Collections.singletonList((X509Certificate)store.getCertificate(id))).build();
    }

    static String run(Context ctx, File[] sources, File dir) throws Exception {
        PackageManager pm = ctx.getPackageManager();
        PackageInfo info = pm.getPackageArchiveInfo(sources[0].getPath(),0);
        if (info==null || !games.contains(info.packageName)) throw new IOException("Nieobsługiwana gra lub niepełny APK");
        List<String> changes = new ArrayList<>();
        boolean arm=false, nativeCode=false;
        ApkSigner.SignerConfig signer = key();
        for (int i=0;i<sources.length;i++) {
            File tmp = new File(dir,"part"), dex = new File(dir,"changed.dex");
            File unsigned = new File(dir,"unsigned.zip"), result = new File(dir,i+".apk");
            try (ZipFile zip = new ZipFile(sources[i]);
                 ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsigned)))) {
                if (zip.getEntry(MARK)!=null || zip.getEntry(ALLOC)!=null) throw new IOException("Gra już poprawiona");
                boolean helper=false, alloc=false;
                int next=2;
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    String name = e.getName();
                    if (e.isDirectory() || name.matches("(?i)META-INF/([^/]+\\.(SF|RSA|DSA|EC)|MANIFEST.MF)")) continue;
                    if (name.startsWith("lib/") && name.endsWith(".so")) {
                        nativeCode=true;
                        if (name.startsWith("lib/arm64-v8a/")) arm=true;
                    }
                    boolean code = name.matches("classes[0-9]*\\.dex");
                    int kind = name.equals(UNITY)?1:name.equals(WORDS) && info.packageName.equals("com.thumbfood.wordhunters")?2:
                        name.equals("AndroidManifest.xml")?3:0;
                    File replacement = null;
                    if (code || kind!=0) {
                        if (e.getSize()>256L*1024*1024) throw new IOException("Za duży element APK");
                        save(zip.getInputStream(e),tmp);
                        if (code) {
                            if (!name.equals("classes.dex")) next=Math.max(next,Integer.parseInt(name.substring(7,name.length()-4))+1);
                            if (Bridge.patch(tmp,dex)) {
                                helper=true;
                                replacement=dex;
                                changes.add("JNI");
                            }
                        } else {
                            int status=transform(tmp.getPath(),kind);
                            if (status<0) throw new IOException("Nie udało się poprawić "+name);
                            if (status==1) {
                                replacement=tmp;
                                if (kind==1) alloc=true;
                                changes.add(kind==1?"Unity":kind==2?"Wordhunters PL":"manifest");
                            }
                        }
                    }
                    ZipEntry target=new ZipEntry(name);
                    if (replacement==null && e.getMethod()==ZipEntry.STORED) {
                        target.setMethod(ZipEntry.STORED);
                        target.setSize(e.getSize());
                        target.setCrc(e.getCrc());
                    }
                    out.putNextEntry(target);
                    copy(replacement==null?zip.getInputStream(e):new FileInputStream(replacement),out);
                    out.closeEntry();
                }
                if (helper) {
                    out.putNextEntry(new ZipEntry("classes"+next+".dex"));
                    copy(ctx.getAssets().open("helpers.dex"),out);
                }
                if (alloc) {
                    out.putNextEntry(new ZipEntry(ALLOC));
                    copy(ctx.getAssets().open("libmkal.so"),out);
                }
                out.putNextEntry(new ZipEntry(MARK));
                out.write(1);
            }
            new ApkSigner.Builder(Collections.singletonList(signer)).setInputApk(unsigned).setOutputApk(result)
                .setMinSdkVersion(28).setV1SigningEnabled(false).setV2SigningEnabled(true)
                .setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign();
            ApkVerifier.Result verified = new ApkVerifier.Builder(result).setMinCheckedPlatformVersion(28).build().verify();
            if (!verified.isVerified()) throw new IOException("Podpis APK: "+verified.getErrors());
            unsigned.delete();
            tmp.delete();
            dex.delete();
        }
        if (nativeCode && !arm) throw new IOException("Brak bibliotek ARM64. Wybierz komplet zainstalowanych pakietów lub uniwersalny APK.");
        if (changes.isEmpty()) throw new IOException("Nie znaleziono poprawek dla tej wersji");
        PackageInfo after=pm.getPackageArchiveInfo(new File(dir,"0.apk").getPath(),0);
        if (after==null || !info.packageName.equals(after.packageName) || after.applicationInfo.targetSdkVersion<24)
            throw new IOException("Nieobsługiwana wersja manifestu");
        return info.packageName+"\n"+String.join(", ",changes);
    }
}
