package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.ZipFile;
import static age.of.civilizations2.jakowski.lukasz.RuntimeFiles.*;

final class NativeFocusMirrorProbe {
    private static byte[] bytes(ZipFile zip, String member) throws IOException {
        try (InputStream in = zip.getInputStream(zip.getEntry(member))) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        Path local = root.resolve("local");
        prepare(local, root.resolve("internal"));
        select(TAG);
        Path path = local.resolve(DIR + TAG);
        String canonical = TAG + "_FOCUSES.json";
        byte[] original = Files.readAllBytes(path.resolve(canonical));
        expect(Files.isSameFile(path, Gdx.files.local(DIR + TAG).file().toPath()), "incorrect local mount");
        expect(Arrays.equals(original, Files.readAllBytes(path.resolve("focuses.json"))),
                "published native backup focus aliases differ");
        try (var zip = Files.newOutputStream(root.resolve("before-native.zip"))) {
            int missing = ScenarioStudioExport.write(Gdx.files.local(DIR + TAG), DIR, TAG, zip);
            System.out.println("BEFORE export accepted; missing image count=" + missing);
        }
        expect(apply(root.resolve("next-normal-update.zip"), TAG, false).equals(TAG), "normal workbench update failed");
        var current = Files.readAllBytes(path.resolve(canonical));
        var mirror = Files.readAllBytes(path.resolve("focuses.json"));
        expect(!Arrays.equals(original, current) && Arrays.equals(current, mirror), "recognized mirror was not updated with canonical focus");
        try (var zip = Files.newOutputStream(root.resolve("after-native.zip"))) {
            expect(ScenarioStudioExport.write(Gdx.files.local(DIR + TAG), DIR, TAG, zip) == 0, "focus images were lost");
        }
        try (var zip = new ZipFile(root.resolve("after-native.zip").toFile())) {
            String source = "assets/" + DIR + TAG + "/";
            byte[] packed = bytes(zip, source + canonical);
            byte[] compatible = bytes(zip, source + "focuses.json");
            expect(Arrays.equals(packed, compatible) && Arrays.equals(packed, current), "exported files do not match the new focus");
        }
        System.out.println("PASS native restore → accepted delta → complete export with equal focus mirrors");

        byte[] author = "{\"authorSidecar\":true}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(path.resolve("focuses.json"), author);
        Files.write(path.resolve(canonical), original);
        expect(apply(root.resolve("next-normal-update.zip"), TAG, false).equals(TAG), "author sidecar blocked import");
        expect(Arrays.equals(author, Files.readAllBytes(path.resolve("focuses.json"))),
                "unrelated author file was lost during import");
        try (var zip = Files.newOutputStream(root.resolve("independent-native.zip"))) {
            ScenarioStudioExport.write(Gdx.files.local(DIR + TAG), DIR, TAG, zip);
            throw new AssertionError("genuine compatibility conflict was not detected");
        } catch (IOException failure) {
            expect(failure.getMessage().contains("focuses.json") && failure.getMessage().contains("内容不同"), failure.toString());
            System.out.println("PASS distinct author sidecar preserved and remains an explicit conflict");
        }
    }
}
