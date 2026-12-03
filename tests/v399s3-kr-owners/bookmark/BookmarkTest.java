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

    static boolean fileOpening() {
        try {
            Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioOpeningFiles");
            return true;
        } catch (ClassNotFoundException historical) {
            return false;
        }
    }

    static boolean testSelectedAuthority(Path workspace, Path shortPath, Scenario_GameData main,
                                         byte[] fullData, World world, int yunnan, int france) throws Exception {
        Class<?> files;
        try {
            files = Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioMapFiles");
        } catch (ClassNotFoundException historical) {
            return false;
        }
        var load = files.getDeclaredMethod("loadSelected", Game.class, Game_Scenarios.class);
        load.setAccessible(true);
        Path mainPath = workspace.resolve("selected-main");
        Path ownersPath = workspace.resolve("selected_PD");
        Path bookmarkPath = workspace.resolve("selected_BOOKMARK.json");
        boolean fileOpening = fileOpening();
        if (fileOpening) {
            openingSetup(main, yunnan).population398e = 7_100_000;
            java.nio.file.Files.writeString(bookmarkPath, "{\"marker\":\"selected fixture\"}");
        }
        try (ObjectOutputStream stream = new ObjectOutputStream(java.nio.file.Files.newOutputStream(mainPath))) {
            stream.writeObject(main);
        }
        java.nio.file.Files.write(ownersPath, fullData);
        Path[] chosen = {shortPath};
        Gdx.files = (Files) java.lang.reflect.Proxy.newProxyInstance(Files.class.getClassLoader(),
                new Class<?>[] {Files.class}, (proxy, method, args) -> {
                    String path = (String) args[0];
                    Path file = path.endsWith("_PD") ? chosen[0] : path.endsWith("_BOOKMARK.json") ? bookmarkPath : mainPath;
                    return new FileHandle(file.toFile());
                });
        same(load.invoke(null, CFG.game, CFG.game.scenarios) == null, "short table should fail before applying owners");
        chosen[0] = ownersPath;
        var loaded = load.invoke(null, CFG.game, CFG.game.scenarios);
        same(loaded != null, "selected complete file should validate");
        var owners = loaded.getClass().getDeclaredField("owners");
        owners.setAccessible(true);
        @SuppressWarnings("unchecked")
        var exact = (List<Integer>) owners.get(loaded);
        same(exact.equals(world.owners()), "selected file should be used verbatim");
        CFG.game.civs = apply(new World(world.tags(), exact));
        Civilization country = CFG.game.getCiv(yunnan);
        if (fileOpening) {
            var definition = loaded.getClass().getDeclaredField("main");
            definition.setAccessible(true);
            country.civGameData.scenarioInitialSetup = openingSetup((Scenario_GameData) definition.get(loaded), yunnan);
            Pick368.load();
            same(Pick368.cfg != null && Pick368.cfg.getString("marker").equals("selected fixture"),
                    "selected bookmark file did not reach the picker");
            same(Pick368.populationPreview && Pick368.people(country).equals("7.1M"),
                    "picker ignored the population from the selected serialized scenario");
        }
        capture(yunnan, 28);
        if (fileOpening) same(Kr373.rows.stream().anyMatch(row -> row.contains("人口 7.1M")),
                "country overview ignored the population from the selected serialized scenario");
        capture(france, 114);
        return true;
    }

    static ScenarioSetup.Data openingSetup(Scenario_GameData main, int civ) throws Exception {
        var opening = Scenario_GameData.class.getDeclaredField("initialCountrySetup");
        opening.setAccessible(true);
        return (ScenarioSetup.Data) ((List<?>) opening.get(main)).get(civ - 1);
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
        if (fileOpening()) {
            same(Pick368.people(CFG.game.getCiv(yunnan)).equals("0"),
                    "blank scenario population should keep the native total");
        } else {
            same(Pick368.people(CFG.game.getCiv(yunnan)).equals("19.0M"),
                    "historical picker should use the archived population table");
        }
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
            if (testSelectedAuthority(workspace, shortPath, main, fullData, fullWorld, yunnan, france)) {
                same(Pick368.scenarioLoaded == scenarioBefore && Pick368.cacheRows != before,
                        "same country and scenario refreshed after validating the selected complete file");
                return;
            }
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
