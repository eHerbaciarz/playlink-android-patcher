package pl.playlink.patcher;

import java.io.*;
import java.util.Collections;
import com.android.apksig.*;

final class Signing {
    static void sign(File unsigned, File result, ApkSigner.SignerConfig signer) throws Exception {
        new ApkSigner.Builder(Collections.singletonList(signer)).setInputApk(unsigned).setOutputApk(result)
            .setMinSdkVersion(28).setV1SigningEnabled(false).setV2SigningEnabled(true)
            .setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign();
        ApkVerifier.Result verified = new ApkVerifier.Builder(result).setMinCheckedPlatformVersion(28).build().verify();
        if (!verified.isVerified()) throw new IOException(Lang.t("APK signature: ","Podpis APK: ")+verified.getErrors());
    }
}
