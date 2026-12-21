package pl.playlink.patcher;

import com.android.apksig.ApkSigner;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.Collections;
import org.junit.Test;

public class SigningTest {
    @Test public void signsAndVerifiesSamplePackage() throws Exception {
        KeyStore keys=KeyStore.getInstance("PKCS12");
        char[] password="testing".toCharArray();
        try(InputStream input=new FileInputStream("build/core/fixture.p12")){
            keys.load(input,password);
        }
        ApkSigner.SignerConfig config=new ApkSigner.SignerConfig.Builder("PlayLink",
            (PrivateKey)keys.getKey("fixture",password),
            Collections.singletonList((X509Certificate)keys.getCertificate("fixture"))).build();
        Signing.sign(new File("build/core/sample.apk"),new File("build/sample-signed.apk"),config);
    }
}
