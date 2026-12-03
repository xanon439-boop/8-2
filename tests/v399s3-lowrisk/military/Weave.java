import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

public class Weave implements Opcodes {
    private static final String PREFIX = "age/of/civilizations2/jakowski/lukasz/";
    private static final String FIXTURE = PREFIX + "MilitaryRegression";

    private static void redirect(ClassNode type, String name, String signature, String fixture) {
        MethodNode method = type.methods.stream()
            .filter(candidate -> candidate.name.equals(name) && candidate.desc.equals(signature))
            .findFirst().orElseThrow();
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        int slot = (method.access & ACC_STATIC) == 0 ? 1 : 0;
        for (Type argument : Type.getArgumentTypes(signature)) {
            method.instructions.add(new VarInsnNode(argument.getOpcode(ILOAD), slot));
            slot += argument.getSize();
        }
        method.instructions.add(new MethodInsnNode(INVOKESTATIC, FIXTURE, fixture, signature, false));
        method.instructions.add(new InsnNode(Type.getReturnType(signature).getOpcode(IRETURN)));
    }

    private static void verifyEntry(ZipFile jar, String owner, String entry, String callee, String target,
                                    int expectedCount) throws Exception {
        var node = new ClassNode();
        try (var stream = jar.getInputStream(jar.getEntry(PREFIX + owner + ".class"))) {
            new ClassReader(stream).accept(node, 0);
        }
        int count = 0;
        for (var method : node.methods) {
            if (!method.name.equals(entry)) continue;
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.owner.equals(PREFIX + callee)
                    && call.name.equals(target)) count++;
            }
        }
        if (count != expectedCount) throw new AssertionError(owner + " " + entry + " → " + target + " count " + count);
    }

    public static void main(String[] args) throws Exception {
        try (var jar = new ZipFile(args[0])) {
            verifyEntry(jar, "BattleAssessment", "side", "NavalRules", "shoreBombardment", 1);
            verifyEntry(jar, "DivisionCombat", "turnlogBody_strength", "NavalRules", "shoreBombardment", 1);
            verifyEntry(jar, "DivisionCombat", "turnlogBody_resolve", "NavalRules", "shoreBombardment", 1);
            verifyEntry(jar, "DivisionCombat", "turnlogBody_resolve", "MobileReserve", "checkRoutes", 1);
            for (String name : new String[]{"FrontlineRules", "NavalRules", "SeaMap", "PhaseClock", "DivisionRuntime",
                    "DivisionRuntime$World", "DivisionBalance", "MobileReserve", "TurnRecovery",
                    "TurnTiming", "CountryControl", "PBEditSafety"}) {
                String member = PREFIX + name + ".class";
                var node = new ClassNode();
                try (var stream = jar.getInputStream(jar.getEntry(member))) {
                    new ClassReader(stream).accept(node, 0);
                }
                switch (name) {
                    case "FrontlineRules" -> redirect(node, "province", "(I)L" + PREFIX + "Province;", "province");
                    case "NavalRules" -> {
                        redirect(node, "state", "(I)L" + PREFIX + "NavalRules$SavedState;", "navy");
                        redirect(node, "supremacy", "(II)D", "supremacy");
                        redirect(node, "zoneOf", "(I)I", "zoneOf");
                    }
                    case "SeaMap" -> redirect(node, "tap", "(IIII)Z", "unexpectedTouch");
                    case "PhaseClock" -> redirect(node, "turn", "()I", "turn");
                    case "DivisionRuntime" -> redirect(node, "state", "(I)L" + PREFIX + "DivisionModel$State;", "state");
                    case "DivisionRuntime$World" -> redirect(node, "moveAllowed", "(II)Z", "moveAllowed");
                    case "DivisionBalance" -> redirect(node, "roughness", "(I)D", "roughness");
                    case "MobileReserve" -> redirect(node, "own", "(II)Z", "own");
                    case "TurnRecovery" -> redirect(node, "beforeCombatWrite", "()V", "beforeCombatWrite");
                    case "TurnTiming" -> {
                        redirect(node, "profileIn", "(I)V", "ignore");
                        redirect(node, "profileOut", "(I)V", "ignore");
                    }
                    case "CountryControl" -> redirect(node, "player", "(I)I", "player");
                    case "PBEditSafety" -> redirect(node, "toast", "(Ljava/lang/String;)V", "toast");
                    default -> throw new AssertionError(name);
                }
                var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                Files.write(Path.of(args[1]).resolve(member), writer.toByteArray());
            }
        }
    }
}
