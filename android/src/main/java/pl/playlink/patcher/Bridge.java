package pl.playlink.patcher;

import java.io.*;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.builder.*;
import org.jf.dexlib2.builder.instruction.*;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.rewriter.*;
import org.jf.dexlib2.writer.io.FileDataStore;
import org.jf.dexlib2.writer.pool.DexPool;

final class Bridge {
    private static final String METHOD = "Ljava/lang/reflect/Method;";
    private static final String ARRAY = "[Ljava/lang/Object;";
    private static final String FIX = "Lcom/mkfix/Fix;";

    static boolean patch(File input, File output) throws IOException {
        DexFile dex = DexFileFactory.loadDexFile(input, null);
        boolean found = false;
        for (ClassDef c : dex.getClasses()) {
            if (c.getType().startsWith("Lcom/mkfix/"))
                throw new IOException(Lang.t("APK already patched","APK już poprawiony"));
            if (c.getType().equals("Lbitter/jnibridge/JNIBridge$a;")) found = true;
        }
        if (!found) return false;
        boolean[] applied = {false};
        DexRewriter rewriter = new DexRewriter(new RewriterModule() {
            @Override public Rewriter<Method> getMethodRewriter(Rewriters all) {
                return new MethodRewriter(all) {
                    @Override public Method rewrite(Method m) {
                        if (!m.getDefiningClass().equals("Lbitter/jnibridge/JNIBridge$a;") ||
                            !m.getName().equals("invoke") ||
                            !m.getParameterTypes().equals(Arrays.asList("Ljava/lang/Object;", METHOD, ARRAY)))
                            return m;
                        MutableMethodImplementation body = new MutableMethodImplementation(m.getImplementation());
                        int args = body.getRegisterCount()-1, method = args-1;
                        if (args < 4 || args > 15) throw new IllegalArgumentException(Lang.t("Invalid JNI registers","Rejestry JNI"));
                        Label original = body.newLabelForIndex(0);
                        body.addInstruction(0, new BuilderInstruction35c(Opcode.INVOKE_STATIC,
                            2, method,args,0,0,0,new ImmutableMethodReference(FIX,"fixMethod",Arrays.asList(METHOD,ARRAY),METHOD)));
                        body.addInstruction(1,new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT,0));
                        body.addInstruction(2,new BuilderInstruction22t(Opcode.IF_EQ,0,method,original));
                        body.addInstruction(3,new BuilderInstruction35c(Opcode.INVOKE_STATIC,
                            1,args,0,0,0,0,new ImmutableMethodReference(FIX,"fixArgs",Collections.singletonList(ARRAY),ARRAY)));
                        body.addInstruction(4,new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT,args));
                        body.addInstruction(5,new BuilderInstruction12x(Opcode.MOVE_OBJECT,method,0));
                        applied[0]=true;
                        return new RewrittenMethod(m) {
                            @Override public MethodImplementation getImplementation() { return body; }
                        };
                    }
                };
            }
        });
        FileDataStore data = new FileDataStore(output);
        try { DexPool.writeTo(data,rewriter.getDexFileRewriter().rewrite(dex)); }
        finally { data.close(); }
        if (!applied[0]) throw new IOException(Lang.t("Unknown JNIBridge version","Nieznana wersja JNIBridge"));
        return true;
    }
}
