import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

public final class Weave implements Opcodes {
    private static final String PACKAGE = "age/of/civilizations2/jakowski/lukasz/";
    private static final String TEST = PACKAGE + "ScenarioSaveRegression";

    private static void inject(
            ZipFile jar,
            Path output,
            String className,
            String methodName,
            String descriptor,
            String callback,
            String argument)
            throws Exception {
        String member = PACKAGE + className + ".class";
        ClassNode type = new ClassNode();
        try (var stream = jar.getInputStream(jar.getEntry(member))) {
            new ClassReader(stream).accept(type, 0);
        }
        var method =
                type.methods.stream()
                        .filter(
                                item ->
                                        item.name.equals(methodName)
                                                && item.desc.equals(descriptor))
                        .findFirst()
                        .orElseThrow();
        InsnList hook = new InsnList();
        hook.add(new VarInsnNode(ALOAD, 0));
        hook.add(new MethodInsnNode(INVOKESTATIC, TEST, callback, "(" + argument + ")V", false));
        method.instructions.insert(hook);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(writer);
        Files.write(output.resolve(member), writer.toByteArray());
    }

    public static void main(String[] args) throws Exception {
        try (ZipFile jar = new ZipFile(args[0])) {
            Path output = Path.of(args[1]);
            String fileHandle = "Lcom/badlogic/gdx/files/FileHandle;";
            inject(
                    jar,
                    output,
                    "SaveStore399s",
                    "write",
                    "(" + fileHandle + "[BZ)V",
                    "beforeWrite",
                    fileHandle);
            if (args[2].equals("candidate")) {
                inject(
                        jar,
                        output,
                        "DirectorySync399s",
                        "sync",
                        "(Ljava/io/File;)V",
                        "beforeDirectorySync",
                        "Ljava/io/File;");
                String member = PACKAGE + "ScenarioGeneration399s.class";
                ClassNode type = new ClassNode();
                try (var stream = jar.getInputStream(jar.getEntry(member))) {
                    new ClassReader(stream).accept(type, 0);
                }
                var move =
                        type.methods.stream()
                                .filter(
                                        item ->
                                                item.name.equals("move")
                                                        && item.desc.equals(
                                                                "(Ljava/io/File;Ljava/io/File;)V"))
                                .findFirst()
                                .orElseThrow();
                var hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(new VarInsnNode(ALOAD, 1));
                hook.add(new MethodInsnNode(INVOKESTATIC, TEST, "beforeMove", move.desc, false));
                move.instructions.insert(hook);
                var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                type.accept(writer);
                Files.write(output.resolve(member), writer.toByteArray());
            }
        }
    }
}
