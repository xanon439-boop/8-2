import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.analysis.AnalyzedInstruction;
import com.android.tools.smali.dexlib2.analysis.ClassPath;
import com.android.tools.smali.dexlib2.analysis.DexClassProvider;
import com.android.tools.smali.dexlib2.analysis.MethodAnalyzer;
import com.android.tools.smali.dexlib2.analysis.RegisterType;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.DexFile;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.VariableRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.reference.FieldReference;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.Reference;
import java.io.IOException;
import java.util.Locale;

import static com.android.tools.smali.dexlib2.analysis.RegisterType.*;

/**
 * Usage: java -Xmx2G -cp "classes:jars/*" DexRegisterAudit classes.dex
 *
 * Checks selected zero tests and broad invoke argument categories using only
 * the supplied DEX. This is neither a full ART verifier nor a full classpath
 * check. Field references are counted only. No reference assignability,
 * constructor legality or precise numeric type compatibility is established.
 *
 * total counts methods with code. analyzed counts successful MethodAnalyzer
 * runs. s19 counts invokes with 399s19 in either class descriptor. slots
 * counts arguments including receivers, counting each wide argument once.
 */
public final class DexRegisterAudit {
    private static final String PREFIX = "Lage/of/civilizations2/jakowski/lukasz/";
    private int total, analyzed, invokes, s19, slots, fieldops, findings;

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: DexRegisterAudit classes.dex");
            System.exit(2);
        }
        DexFile dex = DexFileFactory.loadDexFile(args[0], Opcodes.forApi(28));
        DexRegisterAudit audit = new DexRegisterAudit();
        audit.scan(dex);
        System.err.printf(Locale.ROOT,
                "total=%d analyzed=%d invokes=%d s19=%d slots=%d fieldops=%d findings=%d%n",
                audit.total, audit.analyzed, audit.invokes, audit.s19, audit.slots,
                audit.fieldops, audit.findings);
        if (audit.findings != 0 || audit.analyzed != audit.total || audit.total == 0) {
            System.exit(1);
        }
    }

    private void scan(DexFile dex) throws IOException {
        ClassPath path = new ClassPath(new DexClassProvider(dex));
        for (ClassDef type : dex.getClasses()) {
            for (Method method : type.getMethods()) {
                try {
                    if (method.getImplementation() == null) {
                        continue;
                    }
                    total++;
                    MethodAnalyzer analyzer = new MethodAnalyzer(path, method, null, false);
                    if (analyzer.getAnalysisException() != null) {
                        warn(method, "error=" + analyzer.getAnalysisException().getMessage());
                        continue;
                    }
                    analyzed++;
                    for (AnalyzedInstruction step : analyzer.getAnalyzedInstructions()) {
                        if (step.getInstructionIndex() == 0 || step.getPredecessorCount() != 0) {
                            inspect(method, step);
                        }
                    }
                } catch (RuntimeException error) {
                    warn(method, "failure=" + error);
                }
            }
        }
    }

    private void warn(Method method, String detail) {
        findings++;
        System.out.println((method + " " + detail).replace(PREFIX, ""));
    }

    private void inspect(Method method, AnalyzedInstruction step) {
        Instruction instruction = step.getInstruction();
        Opcode opcode = instruction.getOpcode();
        if (opcode == Opcode.IF_EQZ || opcode == Opcode.IF_NEZ) {
            int register = ((OneRegisterInstruction) instruction).getRegisterA();
            RegisterType type = step.getPreInstructionRegisterType(register);
            int category = type.category;
            if (category == FLOAT || category == CONFLICTED || category == UNINIT
                    || category == UNKNOWN || category == LONG_LO || category == LONG_HI
                    || category == DOUBLE_LO || category == DOUBLE_HI) {
                warn(method, "branch=" + opcode + " v" + register + " got=" + type);
            }
        }
        if (!(instruction instanceof ReferenceInstruction)) {
            return;
        }
        Reference reference = ((ReferenceInstruction) instruction).getReference();
        if (reference instanceof FieldReference) {
            fieldops++;
            return;
        }
        if (!(reference instanceof MethodReference)
                || !(instruction instanceof VariableRegisterInstruction)) {
            return;
        }

        MethodReference target = (MethodReference) reference;
        invokes++;
        if (target.getDefiningClass().contains("399s19")
                || method.getDefiningClass().contains("399s19")) {
            s19++;
        }
        int word = 0;
        if (opcode != Opcode.INVOKE_STATIC && opcode != Opcode.INVOKE_STATIC_RANGE) {
            word = checkArgument(method, step, target, word, target.getDefiningClass());
        }
        for (CharSequence parameter : target.getParameterTypes()) {
            word = checkArgument(method, step, target, word, parameter);
        }
        int declared = ((VariableRegisterInstruction) instruction).getRegisterCount();
        if (word != declared) {
            warn(method, "call=" + target + " expectedWords=" + word + " declaredWords=" + declared);
        }
    }

    private int checkArgument(Method method, AnalyzedInstruction step, MethodReference target,
                              int word, CharSequence descriptor) {
        Instruction instruction = step.getInstruction();
        int register = registerAt(instruction, word);
        RegisterType type = step.getPreInstructionRegisterType(register);
        int category = type.category;
        char kind = descriptor.charAt(0);
        boolean wide = kind == 'D' || kind == 'J';
        RegisterType high = null;
        boolean valid;
        if (kind == 'L' || kind == '[') {
            valid = category == NULL || category == UNINIT_REF
                    || category == UNINIT_THIS || category == REFERENCE;
        } else if (wide) {
            int next = registerAt(instruction, word + 1);
            high = step.getPreInstructionRegisterType(next);
            valid = next == register + 1 && ((category == DOUBLE_LO && high.category == DOUBLE_HI)
                    || (category == LONG_LO && high.category == LONG_HI));
        } else {
            // dexlib2 categories NULL through FLOAT cover narrow numeric values.
            valid = category >= NULL && category <= FLOAT;
        }
        if (!valid || category == CONFLICTED || category == UNINIT || category == UNKNOWN) {
            warn(method, "call=" + target + " arg=" + word + " v" + register
                    + " expect=" + descriptor + " got=" + type + (wide ? " high=" + high : ""));
        }
        slots++;
        return word + (wide ? 2 : 1);
    }

    private static int registerAt(Instruction instruction, int word) {
        if (instruction instanceof RegisterRangeInstruction) {
            return ((RegisterRangeInstruction) instruction).getStartRegister() + word;
        }
        FiveRegisterInstruction call = (FiveRegisterInstruction) instruction;
        switch (word) {
            case 0: return call.getRegisterC();
            case 1: return call.getRegisterD();
            case 2: return call.getRegisterE();
            case 3: return call.getRegisterF();
            case 4: return call.getRegisterG();
            default: throw new IllegalArgumentException("Invalid invoke word index " + word);
        }
    }
}
