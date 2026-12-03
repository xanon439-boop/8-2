import java.nio.file.*;
import java.util.Map;
import java.util.zip.ZipFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class Weave {
    private static final String PACKAGE = "age/of/civilizations2/jakowski/lukasz/";
    private static final Map<String, String> METHODS =
        Map.of("DivisionUi$Panel", "saveTemplate", "Designer398s", "lambda$4");

    private static ClassNode read(byte[] data) {
        ClassNode node = new ClassNode();
        new ClassReader(data).accept(node, ClassReader.SKIP_FRAMES);
        return node;
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[1]);
        try (var jar = new ZipFile(args[0])) {
            for (var entry : METHODS.entrySet()) {
                String name = PACKAGE + entry.getKey() + ".class";
                Path target = root.resolve(name);
                ClassNode production;
                try (var stream = jar.getInputStream(jar.getEntry(name))) {
                    production = read(stream.readAllBytes());
                }
                ClassNode fixture = read(Files.readAllBytes(target));
                String method = entry.getValue();
                MethodNode placeholder = fixture.methods.stream().filter(m -> m.name.equals(method)).findFirst().orElseThrow();
                MethodNode actual = production.methods.stream()
                    .filter(m -> m.name.equals(method) && m.desc.equals(placeholder.desc)).findFirst().orElseThrow();
                fixture.methods.remove(placeholder);
                fixture.methods.add(actual);
                var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
                fixture.accept(writer);
                Files.write(target, writer.toByteArray());
            }
        }
    }
}
