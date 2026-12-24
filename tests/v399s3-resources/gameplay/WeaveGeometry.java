import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.HashSet;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public final class WeaveGeometry implements Opcodes {
    private static final String BASE = "age/of/civilizations2/jakowski/lukasz/";
    private static final String FIXTURE = BASE + "FixtureGeometry";
    private static final String ENTRY = BASE + "ResourceDeposits.class";

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0]); InputStream stream = jar.getInputStream(jar.getJarEntry(ENTRY))) {
            ClassReader reader = new ClassReader(stream);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            Set<String> woven = new HashSet<>();
            reader.accept(new ClassVisitor(ASM9, writer) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] exceptions) {
                    MethodVisitor delegate = super.visitMethod(access, name, desc, sig, exceptions);
                    if (!name.equals("computeStableGeometry") && !name.equals("depositShape")) return delegate;
                    String arguments = "(L" + BASE + "Game;" + (name.equals("depositShape") ? "I" : "") + ")";
                    if (!desc.equals(arguments + "Ljava/lang/String;") || !woven.add(name)) throw new AssertionError(name + desc);
                    return new MethodVisitor(ASM9, delegate) {
                        @Override
                        public void visitCode() {
                            super.visitCode();
                            Label actual = new Label();
                            super.visitMethodInsn(INVOKESTATIC, FIXTURE, "installed", "()Z", false);
                            super.visitJumpInsn(IFEQ, actual);
                            if (name.equals("depositShape")) {
                                super.visitVarInsn(ILOAD, 1);
                                super.visitMethodInsn(INVOKESTATIC, FIXTURE, "province", "(I)Ljava/lang/String;", false);
                            } else {
                                super.visitMethodInsn(INVOKESTATIC, FIXTURE, "wholeMap", "()Ljava/lang/String;", false);
                            }
                            super.visitInsn(ARETURN);
                            super.visitLabel(actual);
                            super.visitFrame(F_SAME, 0, null, 0, null);
                        }
                    };
                }
            }, 0);
            if (woven.size() != 2) throw new AssertionError("Expected two geometry producers " + woven);
            Path output = Path.of(args[1]).resolve(ENTRY);
            Files.createDirectories(output.getParent());
            Files.write(output, writer.toByteArray());
        }
    }
}
