package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.Path;
import java.util.*;

public final class IdentityRegression {
    static final List<String> messages = new ArrayList<>();
    static final String KR = "kaissreich";
    private static Path fixture;
    private static Method opening;
    static boolean fileAuthority;

    static boolean hasFileAuthority() {
        try {
            Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioMapFiles", false,
                    IdentityRegression.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException oldRuntime) {
            return false;
        }
    }

    static Path eventFile(String source, String map, String tag) {
        return fixture.resolve(source).resolve("map").resolve(map).resolve("scenarios")
                .resolve(tag).resolve("events").resolve(tag + "_E");
    }

    static void events(String source, String tag, String recipe) throws Exception {
        Path file = eventFile(source, "Earth/", tag);
        java.nio.file.Files.createDirectories(file.getParent());
        var stored = new Events_GameData();
        if (recipe != null) {
            stored.krContent398j = """
                    {"guardResearchProjects":{"%s":{"name":"%s"}}}
                    """.formatted(recipe, recipe);
        }
        write(file, stored);
    }

    @SuppressWarnings("unchecked")
    static java.util.Map<String, java.util.Map<String, Object>> selectedGuardTable(String key) {
        var id = CFG.game.campaignIdentity399s;
        if (id == null || id.tag == null || id.tag.isEmpty()) return java.util.Map.of();
        String source;
        if (id.source == CampaignIdentity399s.INTERNAL) source = "internal";
        else if (id.source == CampaignIdentity399s.LOCAL) source = "local";
        else return java.util.Map.of();
        Path file = eventFile(source, id.map, id.tag);
        if (!java.nio.file.Files.isRegularFile(file)) return java.util.Map.of();
        try {
            var content = ((Events_GameData) read(file)).krContent398j;
            if (content == null) return java.util.Map.of();
            var tables = (java.util.Map<?, ?>) PolicyFixes.parse(content);
            return (java.util.Map<String, java.util.Map<String, Object>>) tables.get(key);
        } catch (Exception error) {
            throw new AssertionError(file.toString(), error);
        }
    }

    static void expectGuard(String name) {
        if (!fileAuthority) return;
        require(ResearchSettlement.projects.size() == 1, "one guard recipe from current fragment");
        var project = (java.util.Map<?, ?>) ResearchSettlement.projects.get(0);
        require(name.equals(project.get("name")), "guard fragment supplied " + project.get("name") + " want " + name);
    }

    static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    static void wire(Path files) throws Exception {
        fixture = files;
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (proxy, method, args) -> new FileHandle(fixture.resolve(method.getName()).resolve((String) args[0]).toFile()));
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(), new Class<?>[]{Application.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("log")) messages.add((String) args[1]);
                    return null;
                });
        opening = PartyElections.class.getDeclaredMethod("openingDate", Game.class, int.class);
        opening.setAccessible(true);
    }

    static int electionOpening(Game game, int fallback) {
        try {
            return (int) opening.invoke(null, game, fallback);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    static void scenarioFile(String source, String tag, int date) throws Exception {
        Path base = fixture.resolve(source).resolve("map/Earth/scenarios").resolve(tag).resolve(tag);
        java.nio.file.Files.createDirectories(base.getParent());
        java.nio.file.Files.writeString(base, "fixture");
        java.nio.file.Files.writeString(Path.of(base + "_INFO.json"), """
                {"Data_Scenario_Info":[{"Name":"fixture","Author":"fixture","Wiki":"",
                "Year":%d,"Month":%d,"Day":%d}]}
                """.formatted(date / 10000, date / 100 % 100, date % 100));
    }

    static void verify(boolean official, String tag, int row, int dateAtReload) {
        require(CFG.game.getScenarioID() == row, "native row, expected " + row);
        require(CFG.game.getGameScenarios().sActiveScenarioTag.equals(tag), "actual active tag, expected " + tag);
        require((!ResearchSettlement.projects.isEmpty()) == official, "actual GuardResearch project selection");
        require(ResearchSettlement.openingAtReload == dateAtReload,
                "actual PartyElections opening, expected " + dateAtReload + ", got " + ResearchSettlement.openingAtReload);
    }

    static void buff(Path relative, String name) throws IOException {
        Path file = fixture.resolve(relative);
        java.nio.file.Files.createDirectories(file.getParent());
        var value = new ProvinceBuffs_GameData();
        var buff = new ProvinceBuff_GameData();
        buff.sName = name;
        value.lBuffs.add(buff);
        write(file, value);
    }

    static void expectBuff(String name) {
        require(PBManager.gameData.lBuffs.size() == (name == null ? 0 : 1),
                "wrong scenario buff count");
        if (name != null) require(PBManager.gameData.lBuffs.get(0).sName.equals(name), "wrong _PB source");
    }

    static void writeOld(Path dir) throws IOException {
        var legacy = new Save_GameData();
        legacy.sActiveScenarioTag = "ordinary";
        var modern = new Save_GameData_1();
        modern.sActiveScenarioTag = KR;
        write(dir.resolve("unpatched-old-format"), legacy);
        write(dir.resolve("unpatched-modern-format"), modern);
    }

    static void write(Path path, Object value) throws IOException {
        try (var out = new ObjectOutputStream(java.nio.file.Files.newOutputStream(path))) {
            out.writeObject(value);
        }
    }

    static Object read(Path path) throws Exception {
        try (var in = new ObjectInputStream(java.nio.file.Files.newInputStream(path))) {
            return in.readObject();
        }
    }

    static void baseline(Path dir) throws Exception {
        wire(dir);
        writeOld(dir);
        CFG.game = new Game();
        CFG.game.setScenarioID(0);
        CFG.game.observeLegacy((Save_GameData) read(dir.resolve("unpatched-old-format")));
        verify(true, KR, 0, 19360102);
        CFG.game.setScenarioID(1);
        CFG.game.observeModern((Save_GameData_1) read(dir.resolve("unpatched-modern-format")));
        verify(false, "ordinary", 1, 14441111);
        System.out.println("BASELINE: both real loader slices reload research and read election metadata with the previous identity");
    }

    static void candidate(Path dir) throws Exception {
        wire(dir);
        fileAuthority = hasFileAuthority();
        scenarioFile("internal", "ordinary", 14441111);
        scenarioFile("internal", KR, 19360101);
        scenarioFile("local", KR, 19360102);
        scenarioFile("local", "local-only", 17500708);
        if (fileAuthority) {
            events("internal", "ordinary", null);
            events("internal", KR, "bundled-recipe");
            events("local", KR, "override-recipe");
            events("local", "local-only", "renamed-recipe");
        }
        buff(Path.of("internal/map/Earth/scenarios/kaissreich/kaissreich_PB"), "bundled");
        buff(Path.of("local/map/Earth/scenarios/kaissreich/kaissreich_PB"), "override");
        buff(Path.of("local/map/Earth/scenarios/local-only/local-only_PB"), "editor");

        // Genuine old serialized classes from an unpatched DEX.
        var legacy = (Save_GameData) read(dir.resolve("unpatched-old-format"));
        var modern = (Save_GameData_1) read(dir.resolve("unpatched-modern-format"));
        require(legacy.scenarioMap399s == null && modern.scenarioMap399s == null,
                "old streams deserialize with nullable new fields");
        require(ObjectStreamClass.lookup(legacy.getClass()).getSerialVersionUID() == 0
                && ObjectStreamClass.lookup(modern.getClass()).getSerialVersionUID() == 0, "existing UIDs");
        CFG.game = new Game();
        CFG.game.setScenarioID(0);
        CFG.game.observeLegacy(legacy);
        verify(false, "ordinary", 1, 14441111);
        require(CFG.game.campaignIdentity399s.source == CampaignIdentity399s.INTERNAL, "infer only installed internal");
        require(!Pick368.loaded && Pick368.cacheCiv == -1, "picker cache invalidation");
        CFG.game.observeModern(modern);
        verify(!fileAuthority, KR, 0, 19600101);
        require(CFG.game.campaignIdentity399s.source == CampaignIdentity399s.UNKNOWN,
                "old save without source remains ambiguous for same-tag files");
        require(messages.stream().anyMatch(item -> item.contains("无法唯一确定")), "ambiguity surfaced");
        PBSaveData.restore();
        expectBuff(null);
        System.out.println("PASS: both baseline serialized formats, switching KR ↔ ordinary, and legacy same-tag ambiguity");

        modern.scenarioMap399s = "Earth/";
        modern.scenarioSource399s = CampaignIdentity399s.INTERNAL;
        modern.scenarioOpening399s = 0;
        CFG.game.observeModern(modern);
        verify(true, KR, 0, 19360101);
        expectGuard("bundled-recipe");
        require(CFG.game.campaignIdentity399s.source == CampaignIdentity399s.INTERNAL
                && !CFG.game.getGameScenarios().getScenarioIsInternal(0), "override never rewrites catalog");
        PBManager.bEditorActive = true;
        PBSaveData.restore();
        expectBuff("bundled");
        PBManager.bEditorActive = true;
        PBManager.sPinnedEditorTag = "local-only";
        PBManager.ensureLoaded();
        expectBuff("editor");
        SaveManager.saveTag = "with-buff";
        buff(Path.of("local/saves/games/Earth/with-buff/with-buff_PB"), "saved runtime");
        PBSaveData.restore();
        expectBuff("saved runtime");
        SaveManager.saveTag = null;
        modern.scenarioSource399s = CampaignIdentity399s.LOCAL;
        modern.scenarioOpening399s = 19360103;
        CFG.game.observeModern(modern);
        verify(true, KR, 0, 19360103);
        expectGuard("override-recipe");
        PBSaveData.restore();
        expectBuff("override");
        System.out.println("PASS: actual saved province buffs use their original source; own snapshot and explicit editor still win");

        var roundTrip = new Save_GameData_1();
        CampaignIdentity399s.capture(roundTrip);
        write(dir.resolve("patched-modern-format"), roundTrip);
        CFG.game = new Game();
        CFG.game.observeModern((Save_GameData_1) read(dir.resolve("patched-modern-format")));
        verify(true, KR, 0, 19360103);
        expectGuard("override-recipe");
        require(CFG.game.campaignIdentity399s.source == CampaignIdentity399s.LOCAL, "cold load restores saved local source");
        var legacyRoundTrip = new Save_GameData();
        CampaignIdentity399s.capture(legacyRoundTrip);
        write(dir.resolve("patched-legacy-format"), legacyRoundTrip);
        CFG.game = new Game();
        CFG.game.observeLegacy((Save_GameData) read(dir.resolve("patched-legacy-format")));
        verify(true, KR, 0, 19360103);
        expectGuard("override-recipe");
        require(CFG.game.campaignIdentity399s.source == CampaignIdentity399s.LOCAL, "old save model retains local source");
        System.out.println("PASS: hidden internal vs local with same tag, saved opening snapshot and both cold round trips");

        modern.sActiveScenarioTag = "deleted-scene";
        modern.scenarioOpening399s = 16250201;
        CFG.game.observeModern(modern);
        verify(false, "deleted-scene", -1, 16250201);
        modern.sActiveScenarioTag = null;
        CFG.game.observeModern(modern);
        verify(false, "", -1, 19600101);
        PBSaveData.restore();
        PBManager.ensureLoaded();
        expectBuff(null);
        require(messages.stream().anyMatch(item -> item.contains("缺少存档剧本"))
                && messages.stream().anyMatch(item -> item.contains("未记录可用")), "missing entries surfaced");

        CFG.game.setScenarioID(2);
        CampaignIdentity399s.recordStart(CFG.game);
        require(CampaignIdentity399s.tag(CFG.game).equals("local-only")
                && CampaignIdentity399s.openingDate(CFG.game) == 17500708, "ordinary selection and opening");
        if (fileAuthority) {
            ResearchSettlement.reloadCatalog();
            expectGuard("renamed-recipe");
            System.out.println("PASS: guard research follows installed event fragments across ordinary, renamed, internal and local selections");
        }
        modern.scenarioMap399s = "Wrong/";
        int reloads = ResearchSettlement.reloadCount;
        try {
            CFG.game.observeModern(modern);
            throw new AssertionError("wrong map should be rejected");
        } catch (Throwable failure) {
            if (!(failure instanceof IOException)) throw failure;
        }
        require(CFG.game.getScenarioID() == 2 && ResearchSettlement.reloadCount == reloads,
                "wrong map does not mutate selection or reload research");
        System.out.println("PASS: missing tag, missing installed scenario, new selection, and map mismatch");
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("baseline")) baseline(Path.of(args[1]));
        else candidate(Path.of(args[1]));
    }
}
