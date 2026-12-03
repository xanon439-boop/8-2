import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.analysis.AnalyzedInstruction;
import com.android.tools.smali.dexlib2.analysis.ClassPath;
import com.android.tools.smali.dexlib2.analysis.DexClassProvider;
import com.android.tools.smali.dexlib2.analysis.MethodAnalyzer;
import com.android.tools.smali.dexlib2.analysis.RegisterType;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;
import java.io.File;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CivilizationPathRegisters {
    private static final String PACKAGE = "Lage/of/civilizations2/jakowski/lukasz/";
    private static final String STRING = "Ljava/lang/String;";
    private static final String BUILDER = "Ljava/lang/StringBuilder;";
    private static final int SEPARATOR = 10;

    private static Method loadCivilizations(Iterable<? extends ClassDef> classes) {
        List<String> arguments = List.of("Z", PACKAGE + "ScenarioMapFiles$FillData;");
        for (ClassDef owner : classes) {
            if (!owner.getType().equals(PACKAGE + "Game_Scenarios;")) continue;
            for (Method method : owner.getMethods()) {
                if (method.getName().equals("loadCivilizations") && method.getParameterTypes().equals(arguments)) {
                    return method;
                }
            }
        }
        throw new AssertionError("loadCivilizations(Z, FillData) not found");
    }

    private static boolean appendsSeparator(Instruction instruction) {
        return instruction.getOpcode() == Opcode.INVOKE_VIRTUAL
                && instruction instanceof FiveRegisterInstruction registers
                && registers.getRegisterCount() == 2 && registers.getRegisterD() == SEPARATOR
                && instruction instanceof ReferenceInstruction reference
                && reference.getReference() instanceof MethodReference method
                && method.getDefiningClass().equals(BUILDER) && method.getName().equals("append")
                && method.getParameterTypes().equals(List.of(STRING));
    }

    private static boolean loadsSlash(Instruction instruction) {
        return (instruction.getOpcode() == Opcode.CONST_STRING || instruction.getOpcode() == Opcode.CONST_STRING_JUMBO)
                && instruction instanceof ReferenceInstruction reference
                && reference.getReference() instanceof StringReference string
                && string.getString().equals("/");
    }

    private static void verifyDefinitions(MethodAnalyzer analyzer, AnalyzedInstruction append) {
        int appendAddress = analyzer.getInstructionAddress(append);
        RegisterType type = append.getPreInstructionRegisterType(SEPARATOR);
        if (type.category != RegisterType.REFERENCE || !type.type.getType().equals(STRING)) {
            throw new AssertionError(String.format("append at 0x%x: v%d is %s, expected String",
                    appendAddress, SEPARATOR, type));
        }

        // Follow dexlib2's control-flow graph back from the invoke. Stop at each reaching write.
        var pending = new ArrayDeque<>(append.getPredecessors());
        Set<AnalyzedInstruction> seen = new HashSet<>();
        boolean defined = false;
        while (!pending.isEmpty()) {
            AnalyzedInstruction predecessor = pending.removeFirst();
            if (!seen.add(predecessor)) continue;
            if (predecessor.getInstructionIndex() < 0) {
                throw new AssertionError(String.format("append at 0x%x is reachable before v%d is set",
                        appendAddress, SEPARATOR));
            }
            if (predecessor.setsRegister(SEPARATOR)) {
                if (!loadsSlash(predecessor.getInstruction())) {
                    throw new AssertionError(String.format("append at 0x%x reads v%d written by %s at 0x%x",
                            appendAddress, SEPARATOR, predecessor.getInstruction().getOpcode(),
                            analyzer.getInstructionAddress(predecessor)));
                }
                defined = true;
            } else {
                pending.addAll(predecessor.getPredecessors());
            }
        }
        if (!defined) throw new AssertionError(String.format("No preceding slash definition for append at 0x%x", appendAddress));
        System.out.printf("PASS civil data append at 0x%x receives v%d = \"/\" on every incoming path%n",
                appendAddress, SEPARATOR);
    }

    public static void main(String[] args) throws Exception {
        var dex = DexFileFactory.loadDexFile(new File(args[0]), null);
        var classPath = new ClassPath(new DexClassProvider(dex));
        var analyzer = new MethodAnalyzer(classPath, loadCivilizations(dex.getClasses()), null, false);
        if (analyzer.getAnalysisException() != null) throw analyzer.getAnalysisException();
        var appends = analyzer.getAnalyzedInstructions().stream()
                .filter(instruction -> appendsSeparator(instruction.getInstruction())).toList();
        if (appends.size() != 3) throw new AssertionError("Expected three civil-data separator reads, found " + appends.size());
        for (AnalyzedInstruction append : appends) verifyDefinitions(analyzer, append);
    }
}
