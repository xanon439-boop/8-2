import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public final class WeaveReview {
    private static final String REVIEW = "age/of/civilizations2/jakowski/lukasz/ResourceDeposits$LegacyReview.class";

    public static void main(String[] args) throws Exception {
        try (JarFile source = new JarFile(args[0])) {
            ClassReader review = new ClassReader(source.getInputStream(source.getJarEntry(REVIEW)));
            ClassWriter output = new ClassWriter(0);
            int[] count = {0};
            review.accept(new ClassVisitor(Opcodes.ASM9, output) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                        String signature, String[] exceptions) {
                    MethodVisitor target = super.visitMethod(access, name, descriptor, signature, exceptions);
                    if (!name.equals("rows") || !descriptor.equals("(I)V")) return target;
                    ++count[0];
                    target.visitCode();
                    target.visitInsn(Opcodes.RETURN);
                    target.visitMaxs(0, 2);
                    target.visitEnd();
                    return null;
                }
            }, 0);
            if (count[0] != 1) throw new IllegalStateException("Could not find graphical review rows method");
            Path file = Path.of(args[1], REVIEW);
            Files.createDirectories(file.getParent());
            Files.write(file, output.toByteArray());
        }
    }
}
