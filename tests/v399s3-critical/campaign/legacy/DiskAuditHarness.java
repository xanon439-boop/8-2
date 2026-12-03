package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class DiskAuditHarness {
    static byte[] utf8(String text) { return text.getBytes(StandardCharsets.UTF_8); }
    static void check(boolean pass, String section) {
        if (!pass) throw new AssertionError(section);
    }
    public static void main(String[] args) throws Exception {
        Path root = Files.createDirectory(Path.of(args[0]));
        Path index = root.resolve("Age_of_Civilizations");
        Path slot = Files.createDirectory(root.resolve("a"));
        Path one = slot.resolve("a_1");
        Path two = slot.resolve("a_2");
        Files.writeString(index, "a;");
        Files.writeString(one, "baseline one");
        Files.writeString(two, "baseline two");

        SaveDisk399s interrupted = new SaveDisk399s(root.toFile());
        interrupted.put(one.toFile(), "a", utf8("new one"), false);
        new SaveDisk399s(root.toFile()).recover();
        check(!interrupted.journal.exists() && Files.readString(one).equals("baseline one"), "pre-ready rollback");
        System.out.println("pre-ready staging retired, live save intact");

        interrupted = new SaveDisk399s(root.toFile());
        interrupted.put(one.toFile(), "a", utf8("new one"), false);
        interrupted.put(two.toFile(), "a", utf8("new two"), false);
        interrupted.prepare("a");
        Path stagedOne = interrupted.stage.toPath().resolve("a/a_1");
        Path stagedTwo = interrupted.stage.toPath().resolve("a/a_2");
        SaveDisk399s.replace(stagedOne.toFile(), one.toFile());
        new SaveDisk399s(root.toFile()).recover();
        check(!interrupted.journal.exists() && Files.readString(one).equals("new one") && Files.readString(two).equals("new two"), "ready resume");
        System.out.println("ready journal resumed after first shard was already published");

        interrupted = new SaveDisk399s(root.toFile());
        interrupted.put(one.toFile(), "a", utf8("third one"), false);
        interrupted.put(two.toFile(), "a", utf8("third two"), false);
        interrupted.prepare("a");
        stagedOne = interrupted.stage.toPath().resolve("a/a_1");
        stagedTwo = interrupted.stage.toPath().resolve("a/a_2");
        SaveDisk399s.replace(stagedOne.toFile(), one.toFile());
        Files.writeString(stagedTwo, "wrong two");
        try {
            new SaveDisk399s(root.toFile()).recover();
            throw new AssertionError("expected checksum rejection");
        } catch (IOException error) {
            check(error.getMessage().contains("checksum mismatch"), "checksum diagnostic");
            check(interrupted.ready.exists() && Files.readString(one).equals("third one")
                && Files.readString(two).equals("new two"), "blocked mixed live set");
            System.out.println("corrupt ready journal left active and blocks recovery, after some live files had been published");
        }
        Files.writeString(stagedTwo, "third two");
        new SaveDisk399s(root.toFile()).recover();

        DeleteDisk399s delete = DeleteDisk399s.prepare(root.toFile(), "a", "a;");
        delete.detach();
        DeleteDisk399s.recover(root.toFile(), Files.readString(index));
        check(Files.isDirectory(slot) && !delete.job.exists() && Files.readString(index).equals("a;"), "delete abort restoration");
        System.out.println("delete restored detached slot when interrupted before index replacement");

        delete = DeleteDisk399s.prepare(root.toFile(), "a", "a;");
        delete.detach();
        delete.publishIndex();
        DeleteDisk399s.recover(root.toFile(), Files.readString(index));
        check(!Files.exists(slot) && !delete.job.exists() && Files.readString(index).isEmpty(), "delete forward cleanup");
        System.out.println("delete retired detached slot when interrupted after index replacement");
    }
}
