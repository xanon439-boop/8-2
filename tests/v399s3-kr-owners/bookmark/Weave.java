import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class Weave {
    private static final String PACKAGE = "age/of/civilizations2/jakowski/lukasz/";
    static final Map<String, List<String>> METHODS =
            Map.of(
                    "Civilization", List.of("getNumOfProvinces", "addProvince_Just"),
                    "Pick368", List.of("load", "cache", "people", "factories0", "find", "find1"),
                    "Kr373", List.of("prepareUiRows373"));

    static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_FRAMES);
        return node;
    }

    static byte[] read(ZipFile archive, String name) throws java.io.IOException {
        var entry = archive.getEntry(name);
        if (entry == null) throw new IllegalArgumentException("missing translated class " + name);
        try (var stream = archive.getInputStream(entry)) {
            return stream.readAllBytes();
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[1]);
        try (ZipFile archive = new ZipFile(args[0])) {
            // The transplanted cache method uses this exact nested type.
            String partyState = PACKAGE + "PartyPolitics$State.class";
            Files.write(root.resolve(partyState), read(archive, partyState));
            boolean fileOpening = archive.getEntry(PACKAGE + "ScenarioOpeningFiles.class") != null;
            var methods = new LinkedHashMap<>(METHODS);
            methods.put("KrOpeningPopulation", List.of(fileOpening ? "enabled" : "targetFor"));
            if (fileOpening) methods.put("Stats398e", List.of("custom"));
            for (var item : methods.entrySet()) {
                String name = PACKAGE + item.getKey() + ".class";
                Path target = root.resolve(name);
                ClassNode facade = read(Files.readAllBytes(target));
                ClassNode real = read(read(archive, name));
                if (fileOpening && item.getKey().equals("Pick368")) {
                    FieldNode bookmark = real.fields.stream().filter(field -> field.name.equals("bookmarkFile"))
                            .findFirst().orElseThrow();
                    facade.fields.add(bookmark);
                }
                for (String method : item.getValue()) {
                    MethodNode placeholder =
                            facade.methods.stream()
                                    .filter(m -> m.name.equals(method))
                                    .findFirst()
                                    .orElseThrow();
                    MethodNode original =
                            real.methods.stream()
                                    .filter(
                                            m ->
                                                    m.name.equals(method)
                                                            && m.desc.equals(placeholder.desc))
                                    .findFirst()
                                    .orElseThrow();
                    facade.methods.remove(placeholder);
                    facade.methods.add(original);
                    System.out.println(
                            "DEX method " + item.getKey() + "." + method + original.desc);
                }
                ClassWriter writer =
                        new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
                facade.accept(writer);
                Files.write(target, writer.toByteArray());
            }
        }
    }
}
