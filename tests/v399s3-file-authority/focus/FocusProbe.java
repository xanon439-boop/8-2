package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class FocusProbe {
    private static final String EMPTY = "{\"trees\":{}}";
    private static final String LEGACY_SCOPE = "AoC2_Frontline/focuses.json";

    private static final class HostFiles implements Files {
        private final Path root;

        HostFiles(Path root) {
            this.root = root;
        }

        @Override
        public FileHandle getFileHandle(String path, FileType type) {
            return new Handle(root, path, type);
        }

        @Override public FileHandle classpath(String path) { return getFileHandle(path, FileType.Classpath); }
        @Override public FileHandle internal(String path) { return getFileHandle(path, FileType.Internal); }
        @Override public FileHandle external(String path) { return getFileHandle(path, FileType.External); }
        @Override public FileHandle absolute(String path) { return getFileHandle(path, FileType.Absolute); }
        @Override public FileHandle local(String path) { return getFileHandle(path, FileType.Local); }
        @Override public String getExternalStoragePath() { return root.toString(); }
        @Override public boolean isExternalStorageAvailable() { return true; }
        @Override public String getLocalStoragePath() { return root.toString(); }
        @Override public boolean isLocalStorageAvailable() { return true; }
    }

    private static final class Handle extends FileHandle {
        private final Path root;

        Handle(Path root, String path, Files.FileType type) {
            super(path, type);
            this.root = root;
        }

        @Override public File file() { return root.resolve(type().name()).resolve(path()).toFile(); }
        @Override public boolean exists() { return file().exists(); }

        @Override
        public String readString(String charset) {
            try {
                return java.nio.file.Files.readString(file().toPath());
            } catch (IOException failure) {
                throw new IllegalStateException(failure);
            }
        }

        @Override
        public FileHandle parent() {
            return new Handle(root, Path.of(path()).getParent().toString(), type());
        }

        @Override
        public FileHandle child(String name) {
            return new Handle(root, Path.of(path()).resolve(name).toString(), type());
        }
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void write(FileHandle handle, String contents) throws IOException {
        Path path = handle.file().toPath();
        java.nio.file.Files.createDirectories(path.getParent());
        java.nio.file.Files.writeString(path, contents);
    }

    private static String scenario(String tag) {
        return "map/Earth/scenarios/" + tag + "/" + tag + "_FOCUSES.json";
    }

    private static String content(String tag) {
        return "map/Earth/scenarios/" + tag + "/" + tag + "_CONTENT.json";
    }

    private static String focus(String tree, String id, String title) {
        return "{\"trees\":{\"" + tree + "\":[{\"id\":\"" + id + "\",\"name\":\"" + title
                + "\",\"krDays\":7,\"image\":\"scenario/a.png#1\"}]}}";
    }

    private static List<FocusTrees.Node> nodes(String tree) {
        FocusTrees.ensureLoaded();
        return FocusTrees.TREES.getOrDefault(tree, List.of());
    }

    private static FocusTrees.Node node(String tree, String id) {
        return FocusTrees.findNode(nodes(tree), id);
    }

    private static void select(int scenarioId) {
        CFG.game.scenarioId = scenarioId;
        FocusTrees.ensureLoaded();
    }

    private static void checkWarning(String path, String reason) {
        check(FocusTrees.TREES.isEmpty(), "invalid scenario keeps an empty runtime tree");
        String warning = FocusSource399s.warning;
        check(warning != null && warning.contains(path) && warning.contains(reason),
                "warning includes the selected path and reason: " + warning);
    }

    private static void verifyEditor(FileHandle file) throws Exception {
        String original = "{\"trees\":{\"ger\":[{\"id\":\"root\",\"name\":\"开始\"},"
                + "{\"id\":\"edited\",\"name\":\"改动\",\"prereq\":[\"root\"]}]}}";
        write(file, original);
        FocusTrees.reload();
        check(original.equals(Stats398eFocus.editableText()), "editor resolves selected file");
        Method save = Stats398eFocus.class.getDeclaredMethod("lambda$4", Stats398e.Session.class,
                String.class, String.class, String.class, String.class, String.class, String.class, int.class);
        save.invoke(null, new Stats398e.Session(), "德国", "ger", "改动", "edited", original, "root", 1);
        check(node("ger", "edited").prereq.isEmpty(), "editor saves and reloads selected file");
        check(!original.equals(file.readString("UTF-8")), "selected file contains the editor change");
    }

    private static void verifyLegacySave() throws Exception {
        String savedId = "gen_rule_democratic";
        var old = new IndustryRules.Country();
        old.persistedActiveFocus = savedId;
        old.persistedFocusProgress = 2;
        old.persistedCompletedFocuses = List.of("gen_council");
        old.focusRewardId = "in-progress/" + savedId;
        ByteArrayOutputStream save = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(save)) {
            output.writeObject(old);
        }
        CFG.game.civ.civGameData = new Save_Civ_GameData();
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(save.toByteArray()))) {
            CFG.game.civ.civGameData.industry = (IndustryRules.Country) input.readObject();
        }
        FocusTrees.resetSession();
        var resumed = FocusTrees.state(1);
        check(savedId.equals(resumed.activeId) && resumed.progress == 2 && resumed.completed.contains("gen_council"),
                "serialized legacy country restores active focus and completed history");
        List<FocusTrees.Node> resume = Focus321.generic(1, nodes("any"));
        var saved = FocusTrees.findNode(resume, savedId);
        check(saved != null && saved.pp == 35 && saved.statEffects.contains("rate.research add 4"),
                "active legacy reward reads the compatibility list");

        FileHandle local = Gdx.files.local("frontline/focuses.json");
        FileHandle external = Gdx.files.external(LEGACY_SCOPE);
        String defaults = Gdx.files.internal("frontline/focuses.json").readString("UTF-8");
        write(local, defaults.replace("\"pp\": 35,", "\"pp\": 135,"));
        FocusTrees.reload();
        saved = FocusTrees.findNode(Focus321.generic(1, nodes("any")), savedId);
        check(saved.pp == 135, "local author changes the active legacy reward");

        write(external, defaults.replace("\"pp\": 35,", "\"pp\": 235,"));
        FocusTrees.reload();
        saved = FocusTrees.findNode(Focus321.generic(1, nodes("any")), savedId);
        check(saved.pp == 235, "external compatibility definitions take priority over the local file");
        write(external, "{\"trees\":{},\"legacyFocuses\":[{\"id\":\"dup\",\"name\":\"一\"},{\"id\":\"dup\",\"name\":\"二\"}]}");
        FocusTrees.reload();
        check(FocusSource399s.warning != null && FocusSource399s.warning.contains("legacyFocuses")
                && ScenarioFocusAuthority.legacyNodes().get(savedId).pp == 235,
                "invalid compatibility definition reports the field and keeps the previous valid source");

        write(external, "{\"trees\":{\"any\":[{\"id\":\"kr_generic_army_effort\",\"name\":\"测试\"}],"
                + "\"__v147_generic\":[{\"id\":\"gen_rule_democratic\",\"name\":\"旧树\"}]},\"legacyFocuses\":[]}");
        FocusTrees.reload();
        check(FocusSource399s.warning == null && ScenarioFocusAuthority.legacyNodes().isEmpty(),
                "an explicit empty compatibility list is authoritative");
        check(FocusTrees.findNode(Focus321.generic(1, nodes("any")), savedId) == null
                && savedId.equals(resumed.activeId), "clearing definitions keeps save state without reviving cards");
        java.nio.file.Files.delete(external.file().toPath());
        java.nio.file.Files.delete(local.file().toPath());
        FocusTrees.reload();
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Gdx.files = new HostFiles(root);
        CFG.game = new Game();
        CFG.map = new AoCMap();
        CFG.game.scenarios.lScenarios_TagsList.addAll(List.of("kaissreich", "kaissreich", "b", "plain", "renamed"));
        CFG.game.scenarios.isInternal.addAll(List.of(true, false, false, true, false));
        FileHandle stock = Gdx.files.internal(scenario("kaissreich"));
        Path stockData = Path.of(args[1]);
        String manifest = java.nio.file.Files.readString(stockData.resolveSibling("kaissreich_CONTENT.json"));
        write(stock, java.nio.file.Files.readString(stockData));
        write(Gdx.files.internal(content("kaissreich")), manifest);
        write(Gdx.files.local(content("kaissreich")), manifest);
        write(Gdx.files.internal("frontline/focuses.json"), java.nio.file.Files.readString(Path.of(args[2])));
        write(Gdx.files.external(LEGACY_SCOPE), focus("any", "external", "共有"));
        write(Gdx.files.local("frontline/focuses.json"), focus("any", "sharedLocal", "本地共有"));

        select(-1);
        check(!ScenarioFocusAuthority.authoritative() && FocusSource399s.warning == null,
                "unselected scenario lifecycle is not a missing file error");
        select(0);
        Map<String, Integer> countries = Map.of("aus", 127, "cangv", 104, "eng", 86, "fra", 120, "ger", 440,
                "jap", 157, "jap_subject", 83, "rus1", 450, "usa", 189);
        countries.forEach((tag, count) -> check(nodes(tag).size() == count, tag + " full stock tree"));
        check(nodes("any").size() == 39 && node("any", "external") == null, "stock generic without globals");
        check(ScenarioFocusAuthority.editableFile() == null, "packaged scenario opened read-only");
        check(node("ger", "GER_von_schleicher_cabinet").name.contains("内阁"), "stock inline localization");
        write(Gdx.files.internal("frontline/focus392/atlas00.png"), "shared");
        check(ScenarioFocusAuthority.imageFile("frontline/focuses/atlas00.png").path()
                .equals("frontline/focus392/atlas00.png"), "shipped atlas path resolves");
        SpriteBatch batch = new SpriteBatch();
        check(FocusIcons399n.draw(batch, "focus392/atlas00.png#17", 0, 0, 32), "shared stock atlas draws");
        check(batch.cellX == 64 && batch.cellY == 128, "shared stock atlas cell coordinates");

        FileHandle local = Gdx.files.local(scenario("kaissreich"));
        write(local, focus("ger", "edited", "本地甲"));
        write(Gdx.files.local("map/Earth/scenarios/kaissreich/a.png"), "local");
        select(1);
        check(nodes("ger").size() == 1 && node("ger", "edited").name.equals("本地甲"), "same tag local selected");
        check(Author398h.spec("focus.done.edited").label.endsWith("本地甲"), "focus event text uses scene A");
        check(Stats398eFocus.source().equals(local.readString("UTF-8")), "audit reads the same scene file");
        FocusIcons399n icon = FocusIcons399n.parse(node("ger", "edited").image);
        check(icon.cell == 1 && icon.path.equals("frontline/focuses/scenario/a.png"), "atlas cell and path parse");
        check(ScenarioFocusAuthority.imageFile("frontline/focuses/scenario/a.png").type() == Files.FileType.Local,
                "custom atlas is resolved under the selected source");
        check(ScenarioFocusAuthority.imageFile("frontline/focuses/scenario/a.png").exists(), "local art found");
        check(FocusIcons399n.draw(batch, "scenario/a.png#1", 0, 0, 32), "selected local texture draws");
        Texture sceneATexture = batch.texture;
        check(sceneATexture.source.type() == Files.FileType.Local
                && sceneATexture.filter == Texture.TextureFilter.Linear, "selected texture keeps the built-in filter");
        check(FocusClock391.displayTurns(node("ger", "edited")) == 3, "7-day focus uses three-day turns");

        FileHandle b = Gdx.files.local(scenario("b"));
        write(b, focus("ger", "edited", "本地乙"));
        select(2);
        check(node("ger", "edited").name.equals("本地乙"), "switch scene with same focus ID");
        check(Author398h.spec("focus.done.edited").label.endsWith("本地乙"), "focus event text uses scene B");
        check(!ScenarioFocusAuthority.imageFile("frontline/focuses/scenario/a.png").exists(),
                "image from scene A never resolves in scene B");
        check(!FocusIcons399n.draw(batch, "scenario/a.png#1", 0, 0, 32) && sceneATexture.disposed,
                "image cache never reuses scene A texture in scene B");
        select(1);
        verifyEditor(local);
        FocusTrees.state(1).completed.add("edited");
        write(local, EMPTY);
        ScenarioFocusAuthority.invalidate();
        FocusTrees.ensureLoaded();
        check(FocusTrees.TREES.isEmpty() && FocusSource399s.warning == null, "legal empty document survives reload");
        check(node("ger", "edited") == null && ScenarioFocusAuthority.legacyNodes().isEmpty(), "deletion stays removed");
        check(FocusTrees.state(1).completed.contains("edited"), "saved completion remains after file edit");
        check(Author398h.spec("focus.done.edited").label.endsWith("edited"), "old event data does not repopulate names");
        write(local, "{\"trees\":{\"jap_subject\":[],\"jap\":[{\"id\":\"jap_other\",\"name\":\"其他\"}]}}");
        FocusTrees.reload();
        check(FocusClock391.select(1, "jap").isEmpty(), "empty Japanese subject tree takes precedence");
        Method previousTree = FocusClock391.class.getDeclaredMethod("previousTree", String.class, String.class);
        previousTree.setAccessible(true);
        check(previousTree.invoke(null, "jap_subject", "jap_other") == null, "sibling focus tree cannot restore a card");
        write(local, "{\"trees\":{\"ger\":false}}");
        FocusTrees.reload();
        checkWarning(scenario("kaissreich"), "国家国策树应为列表");
        java.nio.file.Files.delete(local.file().toPath());
        FocusTrees.reload();
        checkWarning(scenario("kaissreich"), "缺少");
        check(FocusSource399s.warning.contains(content("kaissreich"))
                && FocusSource399s.warning.contains("focuses"), "missing focus identifies the required declaration");
        FileHandle localDeclaration = Gdx.files.local(content("kaissreich"));
        write(localDeclaration, "{\"focuses\":");
        FocusTrees.reload();
        checkWarning(content("kaissreich"), "JSON 读取或格式错误");
        write(local, EMPTY);
        write(localDeclaration, "[]");
        FocusTrees.reload();
        checkWarning(content("kaissreich"), "根节点必须为对象");
        write(localDeclaration, "{\"focuses\":\"true\"}");
        FocusTrees.reload();
        checkWarning(content("kaissreich"), "focuses 字段必须为布尔值");
        write(localDeclaration, manifest);
        FocusTrees.reload();
        check(FocusTrees.TREES.isEmpty() && FocusSource399s.warning == null, "repaired declaration permits an empty tree");
        java.nio.file.Files.delete(local.file().toPath());
        java.nio.file.Files.delete(localDeclaration.file().toPath());
        FocusTrees.reload();
        check(node("any", "external") != null, "APK declaration does not opt in same-tag local scenario");
        String renamedManifest = content("renamed").replace("Earth/", "OtherMap/");
        String renamedFocus = scenario("renamed").replace("Earth/", "OtherMap/");
        CFG.map.path = "OtherMap/";
        write(Gdx.files.local(renamedManifest), manifest);
        FileHandle renamed = Gdx.files.local(renamedFocus);
        write(renamed, focus("ger", "renamed", "新名称"));
        select(4);
        check(node("ger", "renamed") != null, "renamed scenario on another map uses its configured tree");
        java.nio.file.Files.delete(renamed.file().toPath());
        FocusTrees.reload();
        checkWarning(renamedFocus, "缺少");
        CFG.map.path = "Earth/";
        write(Gdx.files.local(content("plain")), manifest);
        select(3);
        check(node("any", "external") != null, "ordinary old scenarios keep the shared generic loader");
        java.nio.file.Files.delete(Gdx.files.external(LEGACY_SCOPE).file().toPath());
        FocusTrees.reload();
        check(node("any", "sharedLocal") != null, "explicit local shared data is respected");
        java.nio.file.Files.delete(Gdx.files.local("frontline/focuses.json").file().toPath());
        FocusTrees.reload();
        check(nodes("any").size() == 39 && nodes("ger").isEmpty()
                && nodes("__v146_generic").size() == 24 && nodes("__v147_generic").size() == 46,
                "installed shared defaults are generic plus both old save trees");
        check(ScenarioFocusAuthority.legacyNodes().size() == 50, "all shared archival definitions available from file");
        verifyLegacySave();
        select(0);
        check(nodes("ger").size() == 440, "packaged KR reloads independently");
        check(ScenarioFocusAuthority.legacyNodes().size() == 46
                && !ScenarioFocusAuthority.legacyNodes().containsKey("gen_rule_democratic"),
                "declared scenario uses its own compatible tree and does not read shared archival cards");
        System.out.println("PASS selected focus data, editor save, stock trees, clock, and scoped atlas");
    }
}
