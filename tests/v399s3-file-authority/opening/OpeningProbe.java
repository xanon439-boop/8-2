package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.Map;

public final class OpeningProbe {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void write(Path root, String relative, String text) throws Exception {
        Path file = root.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
        Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
    }

    private static String scenarioFile(String tag, String suffix) {
        return "map/" + CFG.map.path + "scenarios/" + tag + "/" + tag + suffix;
    }

    private static void commander(Path root, String id) throws Exception {
        write(root, scenarioFile("kaissreich", "_COMMANDERS.json"),
            "{\"countries\": {\"GER\": [[\"" + id + "\",\"Name\",\"G\",1,1,1,1,1]]}}");
    }

    private static void assertCommander(String id) {
        Command375.inject();
        check(Command375.CMDS.size() == 1 && Command375.CMDS.containsKey("kr_" + id), "commander " + id);
    }

    private static void sources(Path local, Path internal) throws Exception {
        String bookmark = scenarioFile("kaissreich", "_BOOKMARK.json");
        write(internal, bookmark, "{\"marker\": \"built in\"}");
        write(local, bookmark, "{\"marker\": \"player local\"}");
        commander(internal, "inside");
        commander(local, "outside");

        CFG.game.scenarios.isInternal.set(0, true);
        Pick368.load();
        check(Pick368.cfg.getString("marker").equals("built in"), "built-in bookmark");
        assertCommander("inside");

        CFG.game.scenarios.isInternal.set(0, false);
        Pick368.load();
        check(Pick368.cfg.getString("marker").equals("player local"), "local bookmark");
        assertCommander("outside");

        write(local, bookmark, "{\"marker\": \"rewritten bookmark in same location\"}");
        commander(local, "rewritten");
        Pick368.load();
        check(Pick368.cfg.getString("marker").startsWith("rewritten"), "rewritten bookmark");
        assertCommander("rewritten");

        Files.delete(local.resolve(bookmark));
        Files.delete(local.resolve(scenarioFile("kaissreich", "_COMMANDERS.json")));
        Pick368.load();
        check(Pick368.cfg == null, "missing local bookmark");
        Command375.inject();
        check(Command375.CMDS.isEmpty(), "missing local commanders");

        CFG.game.scenarios.isInternal.set(0, true);
        CFG.map.path = "AnotherMap/";
        write(internal, scenarioFile("kaissreich", "_BOOKMARK.json"), "{\"marker\": \"another map\"}");
        commander(internal, "another");
        Pick368.load();
        check(Pick368.cfg.getString("marker").equals("another map"), "map path changed");
        assertCommander("another");
    }

    private static void selectionLifecycle() {
        CFG.map.activeMapID = -1;
        Pick368.load();
        check(Pick368.cfg == null, "no active map is a normal lifecycle state");
        CFG.map.activeMapID = 0;
        CFG.game.scenarios.lScenarios_TagsList.clear();
        CFG.game.scenarios.isInternal.clear();
        Pick368.load();
        check(Pick368.cfg == null, "no available scenario is a normal lifecycle state");
        CFG.game.scenarios.lScenarios_TagsList.add("kaissreich");
        try {
            Pick368.load();
            throw new AssertionError("inconsistent scenario rows were accepted");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("来源表不同步"), "scenario invariant diagnosed");
        }
        CFG.game.scenarios.isInternal.add(true);
    }

    private static void politicsAndPopulation() {
        Civilization country = CFG.game.getCiv(1);
        ScenarioSetup.Data data = new ScenarioSetup.Data();
        country.civGameData.scenarioInitialSetup = data;
        data.population398e = 3_100_000;
        check(Stats398e.custom(country) == 3_100_000, "country population field");
        Pick368.populationPreview = KrOpeningPopulation.enabled(CFG.game);
        check(Pick368.people(country).equals("3.1M"), "country selector uses same field");
        CFG.SANDBOX_MODE = true;
        Pick368.populationPreview = KrOpeningPopulation.enabled(CFG.game);
        check(Pick368.people(country).equals("2K"), "sandbox keeps base population");
        CFG.SANDBOX_MODE = false;
        data.population398e = 0;
        Pick368.populationPreview = KrOpeningPopulation.enabled(CFG.game);
        check(Pick368.people(country).equals("2K"), "blank field keeps base population");

        String[] previous = {"civic_alliance", "labor_front", "national_bloc", "independent_union"};
        int[] shares = {610, 50, 170, 170};
        PartyPolitics.State playerState = new PartyPolitics.State(previous, shares);
        playerState.incumbent = previous[0];
        data.partyOpening185 = playerState;
        PartyScenario.apply(data, country);
        PartyPolitics.State result = country.civGameData.partyPolitics184;
        check(result != playerState, "scenario state copied");
        check(result.incumbent.equals(previous[0]) && Arrays.equals(result.parties, previous)
            && Arrays.equals(result.shares, shares), "prior shares authored by player remain effective");
        PartyScenario.apply(null, country);
        check(country.civGameData.partyPolitics184 == result, "absent opening does not replace active state");
    }

    private static void resetNavyConfig() throws Exception {
        var loaded = Navy320.class.getDeclaredField("loaded");
        var rows = Navy320.class.getDeclaredField("COUNTRIES");
        loaded.setAccessible(true);
        rows.setAccessible(true);
        loaded.setBoolean(null, false);
        ((Map<?, ?>) rows.get(null)).clear();
        NavalRules.STATES.remove(3);
        IndustryRules.country(3).persistedNaval = null;
    }

    private static String navyConfig(int dockyards) {
        return "{\"countries\": {\"GER\": {\"dockyards\":9,\"ships\":[20,4,3,1]},"
            + "\"OTHER\": {\"dockyards\":" + dockyards + ",\"ships\":[5,4,3,2]}}}";
    }

    private static void assertInvalidNavy(Path badFile, String message) throws Exception {
        resetNavyConfig();
        var captured = new ByteArrayOutputStream();
        PrintStream previous = System.err;
        try (var diagnostic = new PrintStream(captured, true, StandardCharsets.UTF_8)) {
            System.setErr(diagnostic);
            NavalRules.SavedState fallback = NavalRules.state(3);
            check(fallback.dockyards == 3 && fallback.reserve[0] == 6,
                "bad authoritative file keeps port defaults without using another source");
        } finally {
            System.setErr(previous);
        }
        String diagnostic = captured.toString(StandardCharsets.UTF_8);
        check(diagnostic.contains(badFile.toString()) && diagnostic.contains(message), "bad source is diagnosed");
    }

    private static void navies(Path external, Path local, Path internal) throws Exception {
        String externalName = "AoC2_Frontline/opening_navy.json";
        String catalogName = "frontline/opening_navy.json";
        write(external, externalName, navyConfig(2));
        write(local, catalogName, navyConfig(4));
        write(internal, catalogName, navyConfig(8));

        NavalRules.SavedState explicit = new NavalRules.SavedState();
        IndustryRules.country(1).persistedNaval = explicit;
        check(NavalRules.state(1) == explicit && explicit.dockyards == 0 && explicit.reserve[0] == 0,
            "explicit zero opening beats configured navy");
        NavalRules.SavedState generated = NavalRules.state(2);
        check(generated.dockyards == 3 && generated.lines[0] == 1 && generated.lines[3] == 2
            && generated.reserve[0] == 6 && generated.reserve[3] == 3, "unconfigured KR country keeps port defaults");
        NavalRules.SavedState configured = NavalRules.state(3);
        check(configured.dockyards == 2 && Arrays.equals(configured.reserve, new int[]{5,4,3,2}),
            "external opening navy has priority");
        configured.reserve[0] = 42;
        check(NavalRules.state(3).reserve[0] == 42, "live naval state remains authoritative");

        write(external, externalName, "not a JSON object");
        assertInvalidNavy(external.resolve(externalName), "配置无法读取");
        Files.delete(external.resolve(externalName));
        resetNavyConfig();
        check(NavalRules.state(3).dockyards == 4, "desktop local config beats the built-in navy");
        write(local, catalogName, "{\"countries\":{\"OTHER\":{\"dockyards\":4,\"ships\":[5]}}}");
        assertInvalidNavy(local.resolve(catalogName), "OTHER 的 ships");
        Files.delete(local.resolve(catalogName));
        resetNavyConfig();
        check(NavalRules.state(3).dockyards == 8, "built-in opening navy fills the missing editable sources");
        check(NavalRules.state(1) == explicit && explicit.dockyards == 0, "opening reloads do not replace existing naval data");
    }

    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]), local = work.resolve("local"), internal = work.resolve("internal"),
            external = work.resolve("external");
        Path catalog = Path.of(args[1]);
        Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(
            OpeningProbe.class.getClassLoader(), new Class<?>[]{com.badlogic.gdx.Files.class}, (proxy, method, a) -> {
                String path = (String) a[0];
                if (method.getName().equals("internal") && path.equals("frontline/parties.json")) {
                    return new FileHandle(catalog.toFile());
                }
                Path root = switch (method.getName()) {
                    case "local" -> local;
                    case "internal" -> internal;
                    case "external" -> external;
                    default -> throw new UnsupportedOperationException(method.getName());
                };
                return new FileHandle(root.resolve(path).toFile());
            }
        );
        CFG.game = new Game();
        CFG.map = new AoCMap();
        sources(local, internal);
        selectionLifecycle();
        politicsAndPopulation();
        navies(external, local, internal);
        System.out.println("PASS opening files, bookmark refresh, commander refresh, population, previous parties, navy");
    }
}
