package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class BookmarkTest {
    private static final int OLD_COUNT = 4397;
    private static final int FULL_COUNT = 6596;
    private static final String SCENARIO = "kaissreich/kaissreich";

    record World(List<String> tags, List<Integer> owners) {}

    private static class SelectedOwners extends FileHandle {
        SelectedOwners(Path path) {
            super(path.toFile(), Files.FileType.Internal);
        }

        @Override
        public String path() {
            return "map/Earth/scenarios/kaissreich/kaissreich_PD";
        }
    }

    static byte[] read(ZipFile zip, String member) throws IOException {
        try (InputStream input = zip.getInputStream(zip.getEntry(member))) {
            return input.readAllBytes();
        }
    }

    static Object deserialize(byte[] data) throws Exception {
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(data))) {
            return stream.readObject();
        }
    }

    @SuppressWarnings("unchecked")
    static World loadInputs(Scenario_GameData definition, byte[] ownersData) throws Exception {
        List<String> tags = new ArrayList<>();
        tags.add("Neutral");
        for (int i = 0; i < definition.getCivSize(); i++) {
            tags.add(definition.getCivTag(i));
        }
        Scenario_GameData_Province2 provinceData =
                (Scenario_GameData_Province2) deserialize(ownersData);
        return new World(tags, provinceData.getProvinceOwners());
    }

    @SuppressWarnings("unchecked")
    static void writeShortFixture(byte[] fullData, Path shortPath) throws Exception {
        Object data = deserialize(fullData);
        var field = data.getClass().getDeclaredField("lProvinceOwners");
        field.setAccessible(true);
        var owners = (List<Integer>) field.get(data);
        field.set(data, new ArrayList<>(owners.subList(0, OLD_COUNT)));
        try (ObjectOutputStream stream =
                new ObjectOutputStream(java.nio.file.Files.newOutputStream(shortPath))) {
            stream.writeObject(data);
        }
    }

    static List<Civilization> apply(World world) {
        var civs = new ArrayList<Civilization>();
        for (int id = 0; id < world.tags().size(); id++) {
            civs.add(new Civilization(id, world.tags().get(id)));
        }
        for (int province = 0; province < world.owners().size(); province++) {
            int owner = world.owners().get(province);
            if (owner > 0) {
                civs.get(owner).addProvince_Just(province);
            }
        }
        return civs;
    }

    static String capture(int civ, int number) {
        Pick368.cache(civ);
        Kr373.capture(CFG.game.getCiv(civ));
        String expected = "领土：" + number + " 省";
        var result =
                Kr373.rows.stream().filter(row -> row.startsWith("领土：")).findFirst().orElseThrow();
        if (!result.startsWith(expected + " · ")) {
            throw new AssertionError("expected " + expected + " got " + result);
        }
        System.out.println(
                CFG.game.scenarioId
                        + " "
                        + CFG.game.getCiv(civ).tag
                        + " "
                        + result
                        + " / "
                        + Pick368.cacheRows[2]);
        return result;
    }

    static void same(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        boolean candidate = args[0].equals("candidate");
        Path workspace = Path.of(args[2]);
        Path shortPath = workspace.resolve("short_PD");
        Scenario_GameData main;
        byte[] fullData;
        try (ZipFile zip = new ZipFile(args[1])) {
            main = (Scenario_GameData) deserialize(read(zip, SCENARIO));
            fullData = read(zip, SCENARIO + "_PD");
        }
        writeShortFixture(fullData, shortPath);
        World shortWorld = loadInputs(main, java.nio.file.Files.readAllBytes(shortPath));
        World fullWorld = loadInputs(main, fullData);
        same(shortWorld.owners().size() == OLD_COUNT, "short owner count");
        same(fullWorld.owners().size() == FULL_COUNT, "full owner count");
        same(
                shortWorld.owners().equals(fullWorld.owners().subList(0, OLD_COUNT)),
                "short owner prefix");
        int yunnan = shortWorld.tags().indexOf("YUN_家");
        int france = shortWorld.tags().indexOf("FRA_工");
        same(yunnan == 74 && france == 79, "expected donor roster");
        Gdx.files =
                (Files)
                        java.lang.reflect.Proxy.newProxyInstance(
                                Files.class.getClassLoader(),
                                new Class<?>[] {Files.class},
                                (object, method, argv) ->
                                        new FileHandle(
                                                workspace
                                                        .resolve("absent-bookmark.json")
                                                        .toFile()));
        CFG.game = new Game();
        CFG.game.civs = apply(shortWorld);
        CFG.game.scenarioId = 1;
        Pick368.load();
        same(Pick368.scenarioLoaded == 1, "initial actual load");
        capture(yunnan, 17);
        String[] first = Pick368.cacheRows;
        capture(yunnan, 17);
        same(first == Pick368.cacheRows, "same scenario and civ must hit cache");
        CFG.game.civs = apply(fullWorld);
        capture(yunnan, 17);
        same(
                Pick368.cacheRows == first && CFG.game.getCiv(yunnan).getNumOfProvinces() == 28,
                "negative control: same key preserves stale 17 although native count is already"
                    + " 28");
        System.out.println("PASS negative control: same-country live count 28, cached display 17");
        CFG.game.civs = apply(shortWorld);
        capture(france, 64);
        same(first != Pick368.cacheRows, "switch country must invalidate cache");

        CFG.game.civs = apply(fullWorld);
        capture(yunnan, 28);
        capture(france, 114);
        capture(yunnan, 28);
        System.out.println(
                "PASS switch country forced reread of replaced native civilization data");
        String[] full = Pick368.cacheRows;

        CFG.game.civs = apply(shortWorld);
        CFG.game.scenarioId = 2;
        Pick368.load();
        same(
                Pick368.scenarioLoaded == 2 && Pick368.cacheCiv == -1,
                "actual load resets cache for changed scenario");
        capture(yunnan, 17);
        same(
                full != Pick368.cacheRows,
                "same country in another scenario must not use prior cache");
        capture(france, 64);

        CFG.game.civs = apply(fullWorld);
        CFG.game.scenarioId = 1;
        Pick368.load();
        capture(france, 114);
        capture(yunnan, 28);
        System.out.println("PASS same-country cache refresh after scenario change and switch back");

        if (candidate) {
            CFG.game.civs = apply(shortWorld);
            CFG.game.scenarioId = 4;
            Pick368.load();
            capture(yunnan, 17);
            String[] before = Pick368.cacheRows;
            int scenarioBefore = Pick368.scenarioLoaded;
            FileHandle file = new SelectedOwners(shortPath);
            var readOwners =
                    Class.forName("age.of.civilizations2.jakowski.lukasz.KrScenarioOwners")
                            .getDeclaredMethod(
                                    "readOwners", FileHandle.class, Scenario_GameData.class);
            readOwners.setAccessible(true);
            @SuppressWarnings("unchecked")
            var migrated = (List<Integer>) readOwners.invoke(null, file, main);
            same(
                    Pick368.cacheCiv == -1 && Pick368.cacheRows == before,
                    "actual helper invalidated cache key only");
            same(migrated.size() == FULL_COUNT, "actual helper returned full table");
            same(
                    migrated.subList(OLD_COUNT, FULL_COUNT)
                            .equals(fullWorld.owners().subList(OLD_COUNT, FULL_COUNT)),
                    "actual candidate owns every new province as in the attachment");
            CFG.game.civs = apply(new World(fullWorld.tags(), migrated));
            capture(yunnan, 28);
            same(
                    Pick368.scenarioLoaded == scenarioBefore && Pick368.cacheRows != before,
                    "same selected country and same scenario refresh on next actual cache/overview"
                        + " methods");
            capture(france, 114);
            System.out.println(
                    "PASS candidate migration, cache invalidation, and same-country repaint");
        }
    }
}
