import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

public final class Weave implements Opcodes {
    private static final String PACKAGE = "age/of/civilizations2/jakowski/lukasz/";
    private static final String PLAN = "L" + PACKAGE + "BattlePlans$Plan;";
    private static final String STATE = "L" + PACKAGE + "DivisionModel$State;";

    private static MethodNode detachBody(ClassNode type, String name, String signature) {
        MethodNode method =
                type.methods.stream()
                        .filter(m -> m.name.equals(name) && m.desc.equals(signature))
                        .findFirst()
                        .orElseThrow();
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        return method;
    }

    private static void interceptOrder(ClassNode type, String name, String signature) {
        MethodNode method = detachBody(type, name, signature);
        method.instructions.add(new VarInsnNode(ALOAD, 1));
        method.instructions.add(new LdcInsnNode(name));
        if (name.equals("execute")) method.instructions.add(new VarInsnNode(ILOAD, 2));
        else method.instructions.add(new InsnNode(ICONST_0));
        method.instructions.add(
                new MethodInsnNode(
                        INVOKESTATIC,
                        PACKAGE + "FrontRegression",
                        "order",
                        "(Ljava/lang/Object;Ljava/lang/String;Z)V",
                        false));
        method.instructions.add(new InsnNode(RETURN));
    }

    public static void main(String[] args) throws Exception {
        try (var jar = new ZipFile(args[0])) {
            for (String type : new String[] {"DivisionRuntime", "PlanOrders"}) {
                String member = PACKAGE + type + ".class";
                ClassNode node = new ClassNode();
                try (var stream = jar.getInputStream(jar.getEntry(member))) {
                    new ClassReader(stream).accept(node, 0);
                }
                if (type.equals("DivisionRuntime")) {
                    MethodNode method = detachBody(node, "state", "(I)" + STATE);
                    method.instructions.add(new InsnNode(ACONST_NULL));
                    method.instructions.add(new InsnNode(ARETURN));
                } else {
                    interceptOrder(node, "execute", "(I" + PLAN + "Z)V");
                    for (String operation : new String[] {"reinforce", "gather", "defend"}) {
                        interceptOrder(node, operation, "(I" + PLAN + STATE + ")V");
                    }
                }
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                Files.write(Path.of(args[1]).resolve(member), writer.toByteArray());
            }
        }
    }
}
