import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

public final class Weave {
    static final String P = "age/of/civilizations2/jakowski/lukasz/";

    public static void main(String[] args) throws Exception {
        Path output = Path.of(args[1]).resolve(P + "Game.class");
        ClassNode shell = read(Files.readAllBytes(output));
        try (ZipFile source = new ZipFile(args[0])) {
            ClassNode nativeGame = read(source.getInputStream(source.getEntry(P + "Game.class")).readAllBytes());
            for (String method : List.of("setScenarioID", "getScenarioID", "getGameScenarios")) {
                shell.methods.removeIf(item -> item.name.equals(method));
                shell.methods.add(lookup(nativeGame, method));
            }
            spliceLoad(shell, nativeGame, false);
            spliceLoad(shell, nativeGame, true);
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        shell.accept(writer);
        Files.write(output, writer.toByteArray());
    }

    static ClassNode read(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_FRAMES);
        return node;
    }

    static MethodNode lookup(ClassNode owner, String name) {
        return owner.methods.stream().filter(item -> item.name.equals(name)).findFirst().orElseThrow();
    }

    static void spliceLoad(ClassNode shell, ClassNode nativeGame, boolean modern) {
        String model = P + (modern ? "Save_GameData_1" : "Save_GameData");
        String original = modern ? "loadSavedGame_NEW" : "loadSavedGame";
        String wrapper = modern ? "observeModern" : "observeLegacy";
        shell.methods.removeIf(item -> item.name.equals(wrapper));

        var fragment = new MethodNode(Opcodes.ACC_PUBLIC, wrapper, "(L" + model + ";)V", null, null);
        AbstractInsnNode[] instructions = lookup(nativeGame, original).instructions.toArray();
        int savedLocal = -1;
        boolean reachedObserver = false;
        for (int index = 0; index < instructions.length; index++) {
            AbstractInsnNode instruction = instructions[index];
            if (savedLocal < 0) {
                if (instruction instanceof TypeInsnNode type && type.getOpcode() == Opcodes.CHECKCAST
                        && type.desc.equals(model)) {
                    do {
                        instruction = instructions[++index];
                    } while (instruction.getOpcode() < 0);
                    if (!(instruction instanceof VarInsnNode store) || store.getOpcode() != Opcodes.ASTORE) {
                        throw new AssertionError("Unexpected saved data local");
                    }
                    savedLocal = store.var;
                }
                continue;
            }
            if (instruction.getOpcode() < 0) continue;
            if (instruction instanceof VarInsnNode var) {
                if (var.getOpcode() != Opcodes.ALOAD || (var.var != 0 && var.var != savedLocal)) {
                    throw new AssertionError("Unexpected loader local in observed section");
                }
                fragment.visitVarInsn(var.getOpcode(), var.var == 0 ? 0 : 1);
            } else {
                fragment.instructions.add(instruction.clone(null));
            }
            if (instruction instanceof MethodInsnNode call && call.owner.equals(P + "ResearchSettlement")
                    && call.name.equals("reloadCatalog")) {
                reachedObserver = true;
                break;
            }
        }
        if (!reachedObserver) throw new AssertionError("Loader reload checkpoint not found");
        fragment.visitInsn(Opcodes.RETURN);
        shell.methods.add(fragment);
    }
}
