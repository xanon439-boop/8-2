package age.of.civilizations2.jakowski.lukasz;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassVisitor;
import jdk.internal.org.objectweb.asm.ClassWriter;
import jdk.internal.org.objectweb.asm.MethodVisitor;
import jdk.internal.org.objectweb.asm.Opcodes;

public final class PreviewBridge {
    private static final String PREFIX = "age/of/civilizations2/jakowski/lukasz/";

    private PreviewBridge() {}

    public static void premain(String arguments, Instrumentation instrumentation) {
        instrumentation.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String name, Class<?> previous,
                                    ProtectionDomain domain, byte[] original) {
                if (!name.equals(PREFIX + "CampaignTrade")) return null;

                var reader = new ClassReader(original);
                var writer = new ClassWriter(reader, 0);
                reader.accept(new ClassVisitor(Opcodes.ASM8, writer) {
                    @Override
                    public MethodVisitor visitMethod(int access, String method, String descriptor,
                                                     String signature, String[] exceptions) {
                        var visitor = super.visitMethod(access, method, descriptor, signature, exceptions);
                        if (!method.equals("preview") || !descriptor.equals(
                                "(L" + PREFIX + "Game;I)L" + PREFIX + "CampaignTrade$Market;")) return visitor;
                        return new MethodVisitor(Opcodes.ASM8, visitor) {
                            @Override
                            public void visitCode() {
                                super.visitCode();
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, PREFIX + "TradeUIProbe",
                                        "seedPreviewIfInvalidated", "()V", false);
                            }
                        };
                    }
                }, 0);
                return writer.toByteArray();
            }
        });
    }
}
