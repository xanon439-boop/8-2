package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.zip.ZipFile;
import static age.of.civilizations2.jakowski.lukasz.RuntimeFiles.*;

final class ReviewFocusProbe {
    private static void remove(String tree, String id, String prerequisite, Path canonical) throws Exception {
        String original = new String(Files.readAllBytes(canonical), java.nio.charset.StandardCharsets.UTF_8);
        Class<?> sessionType = Class.forName("age.of.civilizations2.jakowski.lukasz.Stats398e$Session");
        var constructor = sessionType.getDeclaredConstructor();
        constructor.setAccessible(true);
        Class<?> review = Class.forName("age.of.civilizations2.jakowski.lukasz.Stats398eFocus");
        var confirm = review.getDeclaredMethod("lambda$4", sessionType, String.class, String.class, String.class,
                String.class, String.class, String.class, int.class);
        confirm.setAccessible(true);
        confirm.invoke(null, constructor.newInstance(), "", tree, "", id, original, prerequisite, 1);
        byte[] updated = Files.readAllBytes(canonical);
        var parsed = new com.badlogic.gdx.utils.JsonReader().parse(new String(updated, java.nio.charset.StandardCharsets.UTF_8));
        var nodes = parsed.get("trees").get(tree);
        for (var node = nodes.child; node != null; node = node.next) {
            if (!id.equals(node.getString("id"))) continue;
            var prereq = node.get("prereq");
            if (prereq != null) for (var item = prereq.child; item != null; item = item.next)
                expect(!prerequisite.equals(item.asString()), "native confirmation did not remove the prerequisite");
            return;
        }
        throw new AssertionError("native tree lost the chosen node");
    }

    private static void export(Path file) throws Exception {
        try (var out = Files.newOutputStream(file)) {
            expect(ScenarioStudioExport.write(Gdx.files.local(DIR + TAG), DIR, TAG, out) == 0, "assets missing");
        }
    }

    private static byte[] member(ZipFile zip, String path) throws IOException {
        try (var stream = zip.getInputStream(zip.getEntry(path))) {
            var contents = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = stream.read(buffer)) != -1) contents.write(buffer, 0, count);
            return contents.toByteArray();
        }
    }

    private static void rejectExport(Path output) throws Exception {
        try {
            export(output);
            throw new AssertionError("export unexpectedly accepted divergent focus files");
        } catch (IOException expected) {
            expect(expected.getMessage().contains("focuses.json") && expected.getMessage().contains("内容不同"), expected.toString());
            System.out.println("Confirmed game export conflict: " + expected.getMessage());
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]), local = root.resolve("local");
        prepare(local, root.resolve("internal"));
        select(TAG);
        CFG.updateRender(false);
        Path scenario = local.resolve(DIR + TAG);
        Path canonical = scenario.resolve(TAG + "_FOCUSES.json"), mirror = scenario.resolve("focuses.json");
        expect(Arrays.equals(Files.readAllBytes(canonical), Files.readAllBytes(mirror)), "mirror fixture mismatched");
        export(root.resolve("before.zip"));
        remove("any", "kr_generic_equipment_effort", "kr_generic_army_effort", canonical);
        if (args[1].equals("baseline")) {
            expect(!Arrays.equals(Files.readAllBytes(canonical), Files.readAllBytes(mirror)), "unfixed write unexpectedly synchronized");
            rejectExport(root.resolve("after.zip"));
            System.out.println("REPRO actual Stats398eFocus confirmation updates canonical alone");
            return;
        }
        expect(Arrays.equals(Files.readAllBytes(canonical), Files.readAllBytes(mirror)), "native confirmation did not synchronize");
        remove("any", "kr_generic_motorization_effort", "kr_generic_army_effort", canonical);
        byte[] twice = Files.readAllBytes(canonical);
        expect(Arrays.equals(twice, Files.readAllBytes(mirror)), "second native confirmation left a stale mirror");
        export(root.resolve("after.zip"));
        String prefix = "assets/" + DIR + TAG + "/";
        try (ZipFile zip = new ZipFile(root.resolve("after.zip").toFile())) {
            expect(Arrays.equals(twice, member(zip, prefix + canonical.getFileName()))
                    && Arrays.equals(twice, member(zip, prefix + "focuses.json")), "complete export lost the confirmed bytes");
        }
        select(TAG);
        FocusTrees.reload();
        expect(new String(twice, java.nio.charset.StandardCharsets.UTF_8).equals(FocusSource399s.activeText),
                "reopening did not reload latest canonical focus bytes");
        System.out.println("PASS two native confirmations, full export, and active re-read of both changes");

        byte[] independent = "{\"trees\":{}}\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(mirror, independent);
        remove("any", "kr_generic_doctrine_effort", "kr_generic_army_effort", canonical);
        expect(Arrays.equals(independent, Files.readAllBytes(mirror)), "native confirmation overwrote an independent author file");
        rejectExport(root.resolve("independent.zip"));
        System.out.println("PASS independent mirror-name author file preserved");
    }
}
