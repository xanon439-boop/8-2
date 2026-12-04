package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class GlobalInstallProbe {
    static final String CIV = "game/civilizations_editor/civ/civ_NM";
    static final String CIV_INDEX = "game/civilizations_editor/Age_of_Civilizations";
    static final String FLAG = "game/flags/civ.png";
    static final String LEADER = "game/leaders/civ";
    static final String CITY = "map/Earth/data/cities/123";
    static final String MANIFEST = "studio-global-install.json";
    static final String WORK = ".studio-global-install";
    static final String IGNORED = "map/Earth/scenarios/custom/custom";

    static void check(boolean value, String failure) {
        if (!value) throw new AssertionError(failure);
    }

    static String sha(String value) throws Exception {
        byte[] result = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(64);
        for (byte part : result) {
            hex.append(Character.forDigit((part & 255) >>> 4, 16)).append(Character.forDigit(part & 15, 16));
        }
        return hex.toString();
    }

    static void write(Path root, String name, String value) throws Exception {
        Path file = root.resolve(name);
        java.nio.file.Files.createDirectories(file.getParent());
        java.nio.file.Files.write(file, value.getBytes(StandardCharsets.UTF_8));
    }

    static String read(Path root, String name) throws IOException {
        return new String(java.nio.file.Files.readAllBytes(root.resolve(name)), StandardCharsets.UTF_8);
    }

    static boolean has(Path root, String name) {
        return java.nio.file.Files.exists(root.resolve(name));
    }

    static final class RootHandle extends FileHandle {
        final File actual;
        RootHandle(String path, Files.FileType type, Path root) {
            super(path, type);
            actual = root.resolve(path).toFile();
        }
        @Override public File file() { return actual; }
        @Override public long length() { return actual.length(); }
        @Override public boolean exists() { return actual.exists(); }
        @Override public boolean isDirectory() { return actual.isDirectory(); }
        @Override public java.io.InputStream read() {
            try { return new FileInputStream(actual); }
            catch (IOException failure) { throw new RuntimeException(failure); }
        }
    }

    static Files mount(Path internal, Path local) {
        return (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (instance, method, args) -> {
                    boolean bundled = method.getName().equals("internal");
                    if (!bundled && !method.getName().equals("local")) throw new AssertionError(method);
                    return new RootHandle((String)args[0], bundled ? Files.FileType.Internal : Files.FileType.Local,
                            bundled ? internal : local);
                });
    }

    static void extract(Path zip, Path root) throws Exception {
        try (ZipFile source = new ZipFile(zip.toFile())) {
            for (Enumeration<? extends ZipEntry> entries = source.entries(); entries.hasMoreElements();) {
                ZipEntry item = entries.nextElement();
                if (item.isDirectory() || !item.getName().startsWith("assets/")) continue;
                Path file = root.resolve(item.getName().substring(7));
                if (!file.normalize().startsWith(root)) throw new IOException("fixture path escaped: " + file);
                java.nio.file.Files.createDirectories(file.getParent());
                try (java.io.InputStream data = source.getInputStream(item)) { java.nio.file.Files.copy(data, file); }
            }
        }
    }

    static void verifyPackage(Path internal, Path local) throws Exception {
        write(local, CIV, "initial civ");
        write(local, CITY, "initial city");
        write(local, IGNORED, "original scenario");
        check(GlobalStudioInstall.install(mount(internal, local)), "no APK manifest recognized");
        check(read(local, CIV).equals("current civ"), "older accepted APK hash not updated");
        check(!has(local, CITY), "tombstone kept prior city");
        check(!has(local, FLAG) && !has(local, LEADER), "fallback assets unnecessarily copied to local");
        check(read(internal, FLAG).equals("current flag") && read(internal, LEADER).equals("new leader"),
                "browser fixture not based on second full APK");
        check(read(local, IGNORED).equals("original scenario"), "scenario file modified");
        check(!has(local, WORK + "/pending"), "journal left after success");
        long mtime = java.nio.file.Files.getLastModifiedTime(local.resolve(CIV)).toMillis();
        check(GlobalStudioInstall.install(mount(internal, local)), "repeat install failed");
        check(java.nio.file.Files.getLastModifiedTime(local.resolve(CIV)).toMillis() == mtime,
                "repeat install rewrote unchanged local file");
        System.out.println("PASS real browser manifest: older SHA, tombstone, internal assets, scenario preservation, idempotence");
    }

    static void conflict(Path internal, Path local) throws Exception {
        write(local, CIV, "manual civ");
        write(local, CIV_INDEX, "local-civ;");
        write(local, CITY, "initial city");
        try {
            GlobalStudioInstall.install(mount(internal, local));
            throw new AssertionError("accepted unrelated local revision");
        } catch (IOException expected) {
            check(expected.getMessage().contains("本地已有自行修改的版本"), "unexpected error: " + expected);
        }
        check(read(local, CIV).equals("manual civ") && read(local, CITY).equals("initial city"), "partial changes on conflict");
        check(read(local, CIV_INDEX).equals("local-civ;"), "civilization index changed despite tag conflict");
        check(!has(local, WORK + "/pending"), "conflict left journal");
        System.out.println("PASS local user conflict detected before touching other changed rows");
    }

    static void recover(Path internal, Path local) throws Exception {
        String pending = WORK + "/pending/";
        write(local, pending + "0.old", "initial civ");
        write(local, pending + "0.next", "current civ");
        String journal = "{\"version\":1,\"files\":[{\"path\":\"" + CIV + "\",\"before\":\"" +
                sha("initial civ") + "\",\"after\":\"" + sha("current civ") + "\"}]}";
        write(local, pending + "journal.json", journal);
        check(GlobalStudioInstall.install(mount(internal, local)), "recovery failed");
        check(read(local, CIV).equals("current civ") && !has(local, WORK + "/pending"), "backup/next recovery did not finish");
        System.out.println("PASS interrupted filesystem state resumes and completes on restart");
    }

    static void missing(Path internal, Path local) throws Exception {
        check(GlobalStudioInstall.install(mount(internal, local)), "manifest on fresh install");
        check(read(local, CIV).equals("current civ"), "Android local-only custom civilization not materialized");
    }

    static void mergeCivilizations(Path internal, Path local) throws Exception {
        String privateCiv = "game/civilizations_editor/1544372214811aiomucxo/1544372214811aiomucxo";
        write(local, privateCiv, "native civilization data");
        write(local, CIV_INDEX, "1544372214811aiomucxo;1545230833259lgloyyzg;");
        check(GlobalStudioInstall.install(mount(internal, local)), "merged package install failed");
        String merged = "1544372214811aiomucxo;1545230833259lgloyyzg;civ;";
        check(read(local, CIV_INDEX).equals(merged), "native civilization index entries lost or reordered");
        check(read(local, privateCiv).equals("native civilization data") && read(local, CIV).equals("current civ"),
                "unrelated civilization changed or added civilization missing");
        check(GlobalStudioInstall.install(mount(internal, local)) && read(local, CIV_INDEX).equals(merged),
                "repeated install duplicated the civilization index");
        System.out.println("PASS new civilization registered once without replacing a divergent native civilization index");
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]), internal = root.resolve("internal");
        extract(Paths.get(args[1]), internal);
        verifyPackage(internal, root.resolve("valid"));
        conflict(internal, root.resolve("conflict"));
        recover(internal, root.resolve("recover"));
        missing(internal, root.resolve("fresh"));
        mergeCivilizations(internal, root.resolve("merge"));
        check(!GlobalStudioInstall.install(mount(root.resolve("stock"), root.resolve("stock-local"))),
                "unmodified APK activated resources");
        check(!has(root.resolve("stock-local"), WORK), "unmodified APK touched files");
        check(!GlobalStudioInstall.allowed(IGNORED) && !GlobalStudioInstall.allowed("game/leaders/../secret"),
                "out-of-scope paths allowed");
        System.out.println("PASS manifest-absent no-op and native physical path allowlist");
    }
}
