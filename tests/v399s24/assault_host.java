import java.io.InputStream;
import java.nio.file.*;
import java.util.jar.JarFile;
import jdk.internal.org.objectweb.asm.*;

/** JDK 17 only. Emit temporary, count-only class overrides without writing to either JAR. */
final class AssaultHost {
    private static final String PKG = "age/of/civilizations2/jakowski/lukasz/";

    private static void count(JarFile jar, Path root, String owner, final int first,
                              final String... methods) throws Exception {
        String path = PKG + owner + ".class";
        ClassReader reader;
        try (InputStream in = jar.getInputStream(jar.getJarEntry(path))) {
            reader = new ClassReader(in);
        }
        ClassWriter writer = new ClassWriter(reader, 0);
        final int[] hits = new int[methods.length];
        reader.accept(new ClassVisitor(Opcodes.ASM8, writer) {
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                MethodVisitor mv = super.visitMethod(access, name, desc, sig, ex);
                for (int i = 0; i < methods.length; i++) {
                    if (!methods[i].equals(name + desc)) continue;
                    hits[i]++;
                    final int slot = first + i;
                    return new MethodVisitor(Opcodes.ASM8, mv) {
                        public void visitCode() {
                            super.visitCode();
                            super.visitIntInsn(Opcodes.BIPUSH, slot);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, PKG + "AssaultProbe", "hit", "(I)V", false);
                        }
                    };
                }
                return mv;
            }
        }, 0);
        for (int i = 0; i < hits.length; i++)
            if (hits[i] != 1) throw new AssertionError(path + " " + methods[i]);
        Path out = root.resolve(path);
        Files.createDirectories(out.getParent());
        Files.write(out, writer.toByteArray());
    }

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0])) {
            Path root = Paths.get(args[1]);
            count(jar, root, "DivisionAi", 0, "queuedForces(II)Ljava/util/List;", "budget(I)D", "pendingFuel(I)D");
            count(jar, root, "DivisionRuntime$World", 3, "<init>(I)V");
            count(jar, root, "Command375", 4, "marchCost(L" + PKG + "DivisionModel$Division;I)D");
            count(jar, root, "CombatWidth", 5, "potentialWidth(III)I");
        }
    }
}
