package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class CampaignSaveRegression {
    private static final String INDEX = "Age_of_Civilizations";
    private static final String BAD = "first";
    private static final String GOOD = "second";
    private static final String NEW = "third";
    private static final String EXISTING = BAD + ";" + GOOD + ";";
    private static final String GROWN = EXISTING + NEW + ";";
    private static Path testRoot;

    private static void eq(Object expected, Object actual, String what) {
        if (!expected.equals(actual)) throw new AssertionError(what + ": " + expected + " != " + actual);
    }

    private static void yes(boolean condition, String what) {
        if (!condition) throw new AssertionError(what + ". Diagnostics: " + CFG.diagnostics);
    }

    private static void createFile(Path file, String value) throws IOException {
        java.nio.file.Files.createDirectories(file.getParent());
        java.nio.file.Files.writeString(file, value);
    }

    private static String read(Path file) throws IOException {
        return java.nio.file.Files.readString(file);
    }

    private static void missing(Path file) {
        yes(!java.nio.file.Files.exists(file), "deleted " + file.getFileName());
    }

    private static void checkedMove(Path from, Path to) throws IOException {
        java.nio.file.Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static Path workspace(String name) throws IOException {
        CFG.diagnostics.clear();
        PBEditSafety.notices.clear();
        Path local = testRoot.resolve(name);
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (proxy, method, args) -> {
                    if (!method.getName().equals("local")) throw new AssertionError(method);
                    return new FileHandle(local.resolve((String) args[0]).toFile());
                });
        Path root = local.resolve(SaveManager.BASE);
        createFile(root.resolve(INDEX), EXISTING);
        for (String tag : List.of(BAD, GOOD)) {
            Path slot = root.resolve(tag);
            createFile(slot.resolve("part1"), tag + " old part1");
            createFile(slot.resolve("part2"), tag + " old part2");
            createFile(slot.resolve("notes.txt"), tag + " old sidecar");
            createFile(slot.resolve("TS/TURN/" + tag + "_C_1"), tag + " old frame");
            createFile(slot.resolve("TS/TURN/Age_of_Civilizations"), "1");
            java.nio.file.Files.createDirectories(slot.resolve("TS/empty"));
        }
        return root;
    }

    private static SaveDisk399s stage(Path root, String tag, boolean writesIndex, boolean ready) throws IOException {
        SaveDisk399s disk = new SaveDisk399s(root.toFile());
        for (String part : List.of("part1", "part2")) {
            disk.put(root.resolve(tag).resolve(part).toFile(), tag, (tag + " new " + part).getBytes(UTF_8), false);
        }
        if (writesIndex) disk.put(root.resolve(INDEX).toFile(), tag, GROWN.getBytes(UTF_8), false);
        if (ready) disk.prepare(tag);
        return disk;
    }

    private static void assertSet(Path root, String tag, String generation) throws IOException {
        eq(tag + " " + generation + " part1", read(root.resolve(tag + "/part1")), "part1 of " + tag);
        eq(tag + " " + generation + " part2", read(root.resolve(tag + "/part2")), "part2 of " + tag);
        if (!tag.equals(NEW)) {
            eq(tag + " old sidecar", read(root.resolve(tag + "/notes.txt")), "sidecar");
            eq(tag + " old frame", read(root.resolve(tag + "/TS/TURN/" + tag + "_C_1")), "timelapse");
            yes(java.nio.file.Files.isDirectory(root.resolve(tag + "/TS/empty")), "empty timelapse folder");
        }
    }

    private static void recoverSet(Path root, SaveDisk399s disk, String who, String gen, String index) throws IOException {
        new SaveDisk399s(root.toFile()).recover();
        assertSet(root, who, gen);
        assertSet(root, GOOD, "old");
        eq(index, read(root.resolve(INDEX)), "catalogue");
        missing(disk.journal.toPath());
    }

    private static void newFormat() throws IOException {
        Path root = workspace("pre-ready");
        recoverSet(root, stage(root, BAD, false, false), BAD, "old", EXISTING);

        root = workspace("ready");
        recoverSet(root, stage(root, BAD, false, true), BAD, "new", EXISTING);

        root = workspace("old-moved");
        SaveDisk399s disk = stage(root, BAD, false, true);
        checkedMove(root.resolve(BAD), disk.journal.toPath().resolve("previous/" + BAD));
        recoverSet(root, disk, BAD, "new", EXISTING);

        root = workspace("new-moved");
        disk = stage(root, BAD, false, true);
        checkedMove(root.resolve(BAD), disk.journal.toPath().resolve("previous/" + BAD));
        checkedMove(disk.stage.toPath().resolve(BAD), root.resolve(BAD));
        recoverSet(root, disk, BAD, "new", EXISTING);

        root = workspace("new-slot-before-index");
        disk = stage(root, NEW, true, true);
        checkedMove(disk.stage.toPath().resolve(NEW), root.resolve(NEW));
        recoverSet(root, disk, NEW, "new", GROWN);

        root = workspace("new-slot-after-index");
        disk = stage(root, NEW, true, true);
        checkedMove(disk.stage.toPath().resolve(NEW), root.resolve(NEW));
        checkedMove(disk.stage.toPath().resolve(INDEX), root.resolve(INDEX));
        recoverSet(root, disk, NEW, "new", GROWN);

        root = workspace("damaged-new");
        disk = stage(root, BAD, true, true);
        checkedMove(root.resolve(BAD), disk.journal.toPath().resolve("previous/" + BAD));
        checkedMove(disk.stage.toPath().resolve(BAD), root.resolve(BAD));
        checkedMove(disk.stage.toPath().resolve(INDEX), root.resolve(INDEX));
        createFile(root.resolve(BAD + "/part1"), "bad contents");
        recoverSet(root, disk, BAD, "old", EXISTING);
        yes(!CFG.diagnostics.isEmpty(), "corrupt publication diagnosed");

        root = workspace("part-rollback");
        disk = stage(root, BAD, true, true);
        Path journal = disk.journal.toPath();
        checkedMove(root.resolve(BAD), journal.resolve("previous/" + BAD));
        checkedMove(disk.stage.toPath().resolve(BAD), root.resolve(BAD));
        checkedMove(disk.stage.toPath().resolve(INDEX), root.resolve(INDEX));
        createFile(journal.resolve("rollback"), "");
        checkedMove(root.resolve(BAD), journal.resolve("rejected-slot"));
        recoverSet(root, disk, BAD, "old", EXISTING);
        System.out.println("new generations recovered before/after both directory moves and index publication");
    }

    private static SaveDisk399s legacy(Path root, boolean publishesFirst, boolean damage) throws Exception {
        SaveDisk399s disk = stage(root, BAD, false, false);
        try (DataOutputStream out = new DataOutputStream(java.nio.file.Files.newOutputStream(disk.ready.toPath()))) {
            out.writeInt(0x53415631);
            out.writeUTF(BAD);
            out.writeInt(2);
            for (String part : List.of("part1", "part2")) {
                String name = BAD + "/" + part;
                byte[] data = java.nio.file.Files.readAllBytes(disk.stage.toPath().resolve(name));
                out.writeUTF(name);
                out.writeLong(data.length);
                out.write(MessageDigest.getInstance("SHA-256").digest(data));
            }
        }
        if (publishesFirst) checkedMove(disk.stage.toPath().resolve(BAD + "/part1"), root.resolve(BAD + "/part1"));
        if (damage) createFile(disk.stage.toPath().resolve(BAD + "/part2"), "damaged");
        return disk;
    }

    private static void legacyCases() throws Exception {
        Path root = workspace("legacy-partially-published");
        recoverSet(root, legacy(root, true, false), BAD, "new", EXISTING);

        root = workspace("legacy-unpublished-damaged");
        recoverSet(root, legacy(root, false, true), BAD, "old", EXISTING);

        root = workspace("legacy-mixed-damaged");
        SaveDisk399s disk = legacy(root, true, true);
        assertIsolation(root, disk, "legacy mixed damaged slot");
        eq(BAD + " new part1", read(root.resolve(BAD + "/part1")), "mixed original kept for repair");
        eq(BAD + " old part2", read(root.resolve(BAD + "/part2")), "unpublished original kept for repair");
        System.out.println("v1 partially published roll-forward, intact-old rollback and mixed damaged isolation");
    }

    private static Path assertIsolation(Path root, SaveDisk399s disk, String context) throws IOException {
        eq(List.of("", GOOD), Arrays.asList(SaveStore399s.rows()), context + " original index");
        missing(disk.journal.toPath());
        List<String> keys = List.of(SaveStore399s.key(BAD), SaveStore399s.key(GOOD));
        Game_NewGame game = new Game_NewGame();
        yes(!SaveStore399s.load(keys, 0, game), "isolated row cannot load");
        yes(SaveStore399s.load(keys, 1, game), "healthy row can load");
        eq(1, game.index, "real index passed to native load callback");
        eq(GOOD + " old part1", game.payload, "healthy row chosen");
        assertSet(root, GOOD, "old");
        try (var directories = java.nio.file.Files.list(root)) {
            return directories.filter(path -> path.getFileName().toString().contains("isolat")).findFirst().orElseThrow();
        }
    }

    private static void isolateAndUseHealthy() throws Exception {
        Path root = workspace("isolation-healthy-slots");
        SaveDisk399s disk = stage(root, BAD, true, true);
        checkedMove(root.resolve(BAD), disk.journal.toPath().resolve("previous/" + BAD));
        checkedMove(disk.stage.toPath().resolve(BAD), root.resolve(BAD));
        checkedMove(disk.stage.toPath().resolve(INDEX), root.resolve(INDEX));
        createFile(root.resolve(BAD + "/part1"), "bad new part1");
        createFile(disk.journal.toPath().resolve("previous-index"), "bad rollback index");
        // Force isolation before index rollback catches a corrupted previous index.
        createFile(root.resolve(INDEX), EXISTING);
        createFile(disk.journal.toPath().resolve("generation"), "damaged");
        createFile(disk.ready.toPath(), "damaged");
        Path evidence = assertIsolation(root, disk, "v2 damaged manifests after replacing live slot");
        Path blocked = evidence.resolve("blocked");
        createFile(blocked, "damaged isolation manifest");
        eq(List.of("", GOOD), Arrays.asList(SaveStore399s.rows()), "slot isolation with corrupted blocked record");

        SaveManager.saveTag = GOOD;
        SaveManager.gameSaved = false;
        SaveStore399s.save();
        yes(SaveManager.gameSaved, "healthy slot can save again");
        eq("saved part1", read(root.resolve(GOOD + "/part1")), "healthy updated part1");
        eq("saved part2", read(root.resolve(GOOD + "/part2")), "healthy updated part2");
        eq(GOOD + " old frame", read(root.resolve(GOOD + "/TS/TURN/" + GOOD + "_C_1")), "saved timelapse");
        eq(GOOD + " old sidecar", read(root.resolve(GOOD + "/notes.txt")), "saved sidecar");
        eq("new frame 2", read(root.resolve(GOOD + "/TS/TURN/" + GOOD + "_C_2")), "new native-path frame");
        eq("2", read(root.resolve(GOOD + "/TS/TURN/Age_of_Civilizations")), "native timelapse counter");

        List<String> keys = List.of(SaveStore399s.key(BAD), SaveStore399s.key(GOOD));
        eq(1, SaveStore399s.selectDelete(keys, 1), "healthy slot resolves for delete");
        SaveStore399s.delete(1);
        missing(root.resolve(GOOD));
        eq(BAD + ";", read(root.resolve(INDEX)), "only healthy index entry deleted");
        yes(java.nio.file.Files.isDirectory(root.resolve(BAD)), "mixed slot remains untouched");
        System.out.println("corrupt isolation record retains original row index through real rows/load/save/delete");
    }

    private static void damagedFirstPublication(boolean removeManifests) throws Exception {
        Path root = workspace(removeManifests ? "first-save-missing-manifests" : "first-save-corrupt-manifests");
        SaveDisk399s disk = stage(root, NEW, true, true);
        checkedMove(disk.stage.toPath().resolve(NEW), root.resolve(NEW));
        checkedMove(disk.stage.toPath().resolve(INDEX), root.resolve(INDEX));
        createFile(root.resolve(NEW + "/part2"), "cannot be loaded");
        Path generation = disk.journal.toPath().resolve("generation");
        if (removeManifests) {
            java.nio.file.Files.delete(generation);
            java.nio.file.Files.delete(disk.ready.toPath());
        } else {
            createFile(generation, "bad first manifest");
            createFile(disk.ready.toPath(), "bad second manifest");
        }

        List<String> rows = Arrays.asList(SaveStore399s.rows());
        yes(rows.size() >= 2 && rows.get(0).equals(BAD) && rows.get(1).equals(GOOD),
                "healthy rows stay visible in original order");
        yes(!rows.contains(NEW), "unverifiable new slot must remain hidden: " + rows);
        assertSet(root, BAD, "old");
        assertSet(root, GOOD, "old");
        Game_NewGame game = new Game_NewGame();
        List<String> keys = List.of(SaveStore399s.key(GOOD), SaveStore399s.key(NEW));
        yes(SaveStore399s.load(keys, 0, game) && game.index == 1,
                "healthy slot loads from original index after new slot is isolated");
        yes(!SaveStore399s.load(keys, 1, game), "corrupt new slot cannot be loaded");
        eq("cannot be loaded", read(root.resolve(NEW + "/part2")), "unverifiable live data retained");
        System.out.println("first publication hides only its own slot with both manifests "
                + (removeManifests ? "missing" : "corrupt"));
    }

    private static void readOnlyBrowse() throws Exception {
        Path root = workspace("read-only-browse");
        SaveDisk399s disk = stage(root, BAD, false, true);
        Path journal = disk.journal.toPath();
        checkedMove(root.resolve(BAD), journal.resolve("previous/" + BAD));
        checkedMove(disk.stage.toPath().resolve(BAD), root.resolve(BAD));
        createFile(root.resolve(BAD + "/part1"), "corrupt live file");
        yes(java.nio.file.Files.getFileStore(root).supportsFileAttributeView("posix"),
                "requires a POSIX filesystem for the actual denial case");
        var originalPermissions = java.nio.file.Files.getPosixFilePermissions(journal);
        java.nio.file.Files.setPosixFilePermissions(journal, PosixFilePermissions.fromString("r-x------"));
        try {
            yes(!java.nio.file.Files.isWritable(journal), "requires non-root running user");
            eq(List.of("", GOOD), Arrays.asList(SaveStore399s.rows()), "read-only recovery keeps healthy row");
            Game_NewGame game = new Game_NewGame();
            List<String> keys = List.of(SaveStore399s.key(BAD), SaveStore399s.key(GOOD));
            yes(!SaveStore399s.load(keys, 0, game), "pending recovery row cannot load");
            yes(SaveStore399s.load(keys, 1, game) && game.index == 1,
                    "healthy row still loads from raw catalogue while recovery write is blocked");
            eq(GOOD + " old part1", game.payload, "healthy row physical payload");
            yes(java.nio.file.Files.isDirectory(journal), "journal remains for later recovery");
            eq("corrupt live file", read(root.resolve(BAD + "/part1")), "read-only browse did not rewrite slot");
            yes(!CFG.diagnostics.isEmpty(), "actual denied recovery recorded");
        } finally {
            java.nio.file.Files.setPosixFilePermissions(journal, originalPermissions);
        }
        eq(List.of(BAD, GOOD), Arrays.asList(SaveStore399s.rows()), "slot returns after writable recovery");
        assertSet(root, BAD, "old");
        assertSet(root, GOOD, "old");
        missing(journal);
        System.out.println("POSIX write denial preserves healthy reads and later rollback");
    }

    private static void deletion() throws IOException {
        Path root = workspace("delete-rollback");
        DeleteDisk399s delete = DeleteDisk399s.prepare(root.toFile(), BAD, EXISTING);
        delete.detach();
        eq(List.of(BAD, GOOD), Arrays.asList(SaveStore399s.rows()), "rollback keeps catalogue");
        assertSet(root, BAD, "old");
        missing(delete.job.toPath());

        root = workspace("delete-publish");
        delete = DeleteDisk399s.prepare(root.toFile(), BAD, EXISTING);
        delete.detach();
        delete.publishIndex();
        eq(List.of(GOOD), Arrays.asList(SaveStore399s.rows()), "delete publishes catalogue");
        assertSet(root, GOOD, "old");
        missing(root.resolve(BAD));
        missing(delete.job.toPath());
        System.out.println("native delete detached-slot rollback and published-index cleanup");
    }

    public static void main(String[] args) throws Exception {
        testRoot = Path.of(args[0]);
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "v2" -> newFormat();
                case "v1" -> legacyCases();
                case "isolated" -> isolateAndUseHealthy();
                case "delete" -> deletion();
                case "first" -> damagedFirstPublication(false);
                case "first-missing" -> damagedFirstPublication(true);
                case "readonly" -> readOnlyBrowse();
                default -> throw new IllegalArgumentException(args[i]);
            }
        }
    }
}
