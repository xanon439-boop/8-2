import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public final class Weave {
    private static final String PACKAGE = "age/of/civilizations2/jakowski/lukasz/";
    private static final Map<String, List<String>> METHODS = Map.of(
        "Pick368", List.of("load", "people"),
        "Stats398e", List.of("custom"),
        "KrOpeningPopulation", List.of("enabled"),
        "PartyScenario", List.of("opening", "apply"),
        "NavalRules", List.of("state")
    );

    private static ClassNode read(byte[] bytes) {
        ClassNode tree = new ClassNode();
        new ClassReader(bytes).accept(tree, ClassReader.SKIP_FRAMES);
        return tree;
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[1]);
        try (ZipFile archive = new ZipFile(args[0])) {
            for (var entry : METHODS.entrySet()) {
                String name = PACKAGE + entry.getKey() + ".class";
                Path dst = root.resolve(name);
                ClassNode production;
                try (var in = archive.getInputStream(archive.getEntry(name))) {
                    production = read(in.readAllBytes());
                }
                ClassNode fixture = read(Files.readAllBytes(dst));
                for (String symbol : entry.getValue()) {
                    var stub = fixture.methods.stream().filter(m -> m.name.equals(symbol)).findFirst().orElseThrow();
                    var actual = production.methods.stream()
                        .filter(m -> m.name.equals(symbol) && m.desc.equals(stub.desc)).findFirst().orElseThrow();
                    fixture.methods.remove(stub);
                    fixture.methods.add(actual);
                }
                var writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
                fixture.accept(writer);
                Files.write(dst, writer.toByteArray());
            }
        }
    }
}
