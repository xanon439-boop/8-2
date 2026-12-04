package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.GlobalInstallProbe.*;
import static age.of.civilizations2.jakowski.lukasz.RuntimeRegression.game;
import static age.of.civilizations2.jakowski.lukasz.RuntimeRegression.rows;

import com.badlogic.gdx.Gdx;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;

public final class ExtraRegression {
    private static final String SCENARIOS = "map/Earth/scenarios/";
    private static final String ART = "map/backgrounds/";
    private static final String MANIFEST = ART + "AoC2_HD.assets.tsv";
    private static final String HEADER = "path\tbytes\tcrc32\n";

    private static void research(Path bundled, Path local, Path fixtures) throws Exception {
        Gdx.files = mount(bundled, local);
        Game game = game(0, 1);
        rows(game.getGameScenarios(), Arrays.asList("kaissreich", "empty", "other", "blank"),
                Arrays.asList(true, true, false, false));
        String official = SCENARIOS + "kaissreich/kaissreich";
        for (String suffix : Arrays.asList("_RESEARCH.json", "_COMPAT.json")) {
            Path target = bundled.resolve(official + suffix);
            java.nio.file.Files.createDirectories(target.getParent());
            java.nio.file.Files.copy(fixtures.resolve("kaissreich" + suffix), target, StandardCopyOption.REPLACE_EXISTING);
        }
        write(bundled, "frontline/research.json", project("global_old", 25, "reactor"));
        write(bundled, SCENARIOS + "empty/empty_RESEARCH.json", "{\"projects\":[]}");
        write(local, SCENARIOS + "other/other_RESEARCH.json", project("author_new", 25, "reactor")
                .replace("{\"projects\"", "{\"legacyResearchPrerequisites\":{\"successor\":\"previous\"},"
                        + "\"legacyReactorProjects\":[\"old_reactor\"],\"projects\""));
        write(local, SCENARIOS + "other/other_COMPAT.json",
                "{\"retiredResearch\":[{\"id\":\"author_retired\",\"name\":\"Retired\",\"turns\":10,"
                        + "\"year\":500,\"bonus\":0,\"kind\":0,\"group\":\"old\",\"groupId\":\"old\"}]}");

        game.setScenarioID(0);
        Research.load();
        check(Research.catalog.size() == 72 && Research.catalog.containsKey("reactor_engineering"),
                "original authored research list did not load");
        Research.State old = new Research.State();
        old.done.add("escorts");
        CatalogFilesAuthority.legacy(old);
        check(Research.catalog.containsKey("escorts") && CatalogFilesAuthority.hidden(Research.catalog.get("escorts")),
                "legacy project did not use the scenario compatibility file");
        Research.State historicReactor = new Research.State();
        historicReactor.done.add("reactor_engineering");
        historicReactor.reactorCatalogMigrated = true;
        check(CatalogFilesAuthority.reactorUnlocked(historicReactor), "original reactor unlock lost");

        game.setScenarioID(1);
        Research.load();
        check(Research.catalog.isEmpty() && Research.branches.isEmpty(), "empty authored list acquired projects");
        check(!CatalogFilesAuthority.reactorUnlocked(historicReactor), "unrelated scenario acquired legacy reactor");
        CatalogFilesAuthority.legacy(old);
        check(Research.catalog.isEmpty(), "official hidden projects leaked into another scenario");

        game.setScenarioID(2);
        Research.load();
        check(Research.catalog.size() == 1 && Research.catalog.containsKey("author_new"), "local research source ignored");
        Research.State renamed = new Research.State();
        Research.State departed = new Research.State();
        departed.done.add("old_reactor");
        check(!CatalogFilesAuthority.reactorUnlocked(departed), "legacy declaration skipped the migration state check");
        departed.reactorCatalogMigrated = true;
        check(CatalogFilesAuthority.reactorUnlocked(departed), "author-declared legacy reactor did not migrate");
        renamed.done.add("author_new");
        check(CatalogFilesAuthority.reactorUnlocked(renamed), "author-named reactor effect did not unlock");
        check(Math.abs(Research.bonus(renamed, Arrays.asList(Research.effects).indexOf("reactor")) - 0.25) < 0.0001,
                "author effect did not apply");
        renamed.done.add("author_retired");
        CatalogFilesAuthority.legacy(renamed);
        check(Research.catalog.containsKey("author_retired") && CatalogFilesAuthority.hidden(Research.catalog.get("author_retired")),
                "arbitrary retired project ID could not migrate");
        check(migratedPrerequisites("successor").equals(Collections.singletonList("previous")),
                "author-declared prerequisite did not migrate");
        check(migratedPrerequisites("marines_2").isEmpty(), "an undeclared historic prerequisite was assigned");

        game.setScenarioID(3);
        Research.load();
        check(Research.catalog.isEmpty() && Research.branches.isEmpty(), "missing local catalog reused earlier projects");
        check(Research.bonus(renamed, Arrays.asList(Research.effects).indexOf("reactor")) == 0,
                "previous scenario bonus survived a catalog replacement");
        check(migratedPrerequisites("successor").isEmpty(), "legacy prerequisite map leaked to empty scenario");
        game.setScenarioID(2);
        write(local, SCENARIOS + "other/other_RESEARCH.json", project("fresh_id", 1, "science"));
        Research.load();
        check(Research.catalog.size() == 1 && Research.catalog.containsKey("fresh_id"),
                "renaming and deleting local projects did not invalidate research cache");
        System.out.println("PASS authored research scopes, renamed effects, hidden legacy projects and explicit or missing empty trees");
    }

    private static List<?> migratedPrerequisites(String id) throws Exception {
        Map<String, Object> project = new HashMap<>();
        project.put("id", id);
        Set<String> ids = new HashSet<>(Arrays.asList(id, "previous", "marines_1"));
        Class<?> runtime = Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioResearch399s");
        Method migration = runtime.getDeclaredMethod("migratePrerequisites", List.class, List.class, Set.class, Map.class);
        migration.setAccessible(true);
        migration.invoke(null, Collections.emptyList(), Collections.singletonList(project), ids, Collections.emptyMap());
        return project.containsKey("prereq") ? (List<?>) project.get("prereq") : Collections.emptyList();
    }

    private static String project(String id, int bonus, String effect) {
        return "{\"projects\":[{\"id\":\"" + id + "\",\"name\":\"Author Project\",\"category\":\"Author\","
                + "\"categoryId\":\"new_era\",\"year\":500,\"turns\":10,\"col\":0,\"row\":62,\"bonus\":" + bonus
                + ",\"effect\":\"" + effect + "\",\"prereq\":[]}]}";
    }

    private static String asset(String name, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        CRC32 crc = new CRC32();
        crc.update(bytes);
        return name + "\t" + bytes.length + "\t" + String.format("%08x", crc.getValue()) + "\n";
    }

    private static void map(Path bundled, Path local) throws Exception {
        String tile = "AuthorTerrain/example.jpg";
        write(bundled, MANIFEST, HEADER + asset(tile, "author texture bytes"));
        write(bundled, ART + tile, "author texture bytes");
        check(MapSet385.check(mount(bundled, local)) == null, "matching author HD assets were refused");
        write(bundled, ART + tile, "altered custom bytes");
        check(tile.equals(MapSet385.check(mount(bundled, local))), "changed HD asset was accepted");
        write(bundled, MANIFEST, HEADER + asset("../outside.jpg", "data"));
        check("AoC2_HD.assets.tsv".equals(MapSet385.check(mount(bundled, local))), "invalid manifest path accepted");
        System.out.println("PASS authored HD table accepts matching assets and rejects changed or invalid assets");
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        Path fixtures = Paths.get(args[1]);
        Path bundled = root.resolve("bundled");
        Path local = root.resolve("local");
        research(bundled, local, fixtures);
        map(bundled, local);
    }
}
