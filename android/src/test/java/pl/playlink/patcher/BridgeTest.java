package pl.playlink.patcher;

import java.io.File;
import org.jf.dexlib2.*;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BridgeTest {
    @Test public void redirectsOnlyChangedCalls() throws Exception {
        File out = new File("build/result.dex");
        assertTrue(Bridge.patch(new File("build/fixture.dex"),out));
        ClassDef def = DexFileFactory.loadDexFile(out,null).getClasses().iterator().next();
        MethodImplementation impl = def.getMethods().iterator().next().getImplementation();
        int pc=0, jump=-1;
        for (Instruction op : impl.getInstructions()) {
            if (op.getOpcode()==Opcode.IF_EQ) jump=pc+((OffsetInstruction)op).getCodeOffset();
            if (op.getOpcode()==Opcode.CONST_4) assertEquals(pc,jump);
            pc+=op.getCodeUnits();
        }
        assertTrue(jump>0);
    }
}
