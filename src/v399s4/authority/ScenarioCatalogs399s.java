package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter$OutputType;

final class ScenarioCatalogs399s {
    private static final String GENERALS = "generals.json";
    private static final String ADVISORS = "advisors.json";
    private static final String ADMIRALS = "admirals.json";
    private static Object generalScope;
    private static Object advisorScope;
    private static Object experienceScope;
    private static Object admiralScope;
    private static AdmiralCatalog$Catalog admirals;
    private static int[] defaults;
    private static int perTurn;
    private static double levelBonus;
    private static double specialist;
    private static double veteran;

    private ScenarioCatalogs399s() {}

    private static String configKey(String name) {
        if ("political_rules.json".equals(name)) return "politicalRules";
        return name.substring(0, name.length() - ".json".length());
    }

    private static JsonValue declaration(String file) {
        JsonValue value = ScenarioRules399s.catalog(configKey(file));
        if (value != null && !value.isBoolean() && !value.isObject())
            throw new IllegalArgumentException("剧本 catalogs." + configKey(file) + " 必须为布尔值或目录对象");
        return value;
    }

    static boolean enabled(String file) {
        JsonValue value = declaration(file);
        return value != null && (value.isObject() || value.asBoolean());
    }

    static FileHandle selected(Files files, String file) {
        JsonValue choice = declaration(file);
        if (choice == null || choice.isBoolean() && !choice.asBoolean()) return null;
        if (choice.isBoolean()) {
            CampaignRules399s snapshot = CampaignIdentity399s.rules(CFG.game);
            if (snapshot != null && (CampaignRules399s.PARTIES.equals(file) || CampaignRules399s.POLITICS.equals(file))) {
                return new InlineCatalog(file, snapshot.shared(file));
            }
            return CatalogFilesAuthority.source(files, file);
        }
        return new InlineCatalog(file, choice.toJson(JsonWriter$OutputType.json));
    }

    static String experience() {
        Files files = Gdx.files;
        if (files == null) return null;
        FileHandle file = null;
        try {
            file = selected(files, GENERALS);
            if (file == null) return null;
            return read(file);
        } catch (RuntimeException failure) {
            CatalogFilesAuthority.report(GENERALS, file, failure);
            return null;
        }
    }

    static synchronized boolean resetExperience() {
        Object scope = ScenarioRules399s.scope();
        if (defaults != null && experienceScope == scope) return false;
        if (defaults == null) {
            defaults = GeneralXp292.LEVELS.clone();
            perTurn = GeneralXp292.PER_TURN;
            levelBonus = GeneralXp292.LEVEL_BONUS;
            specialist = GeneralXp292.SPECIALIST_BONUS;
            veteran = GeneralXp292.VETERAN_BONUS;
        }
        experienceScope = scope;
        GeneralXp292.START_LEVEL.clear();
        GeneralXp292.LEVELS = defaults.clone();
        GeneralXp292.PER_TURN = perTurn;
        GeneralXp292.LEVEL_BONUS = levelBonus;
        GeneralXp292.SPECIALIST_BONUS = specialist;
        GeneralXp292.VETERAN_BONUS = veteran;
        return true;
    }

    static synchronized void generals() {
        Object scope = ScenarioRules399s.scope();
        if (Generals.loaded && scope == generalScope) return;
        boolean changed = scope != generalScope;
        generalScope = scope;
        load(GENERALS, changed, true);
    }

    static synchronized void advisors() {
        Object scope = ScenarioRules399s.scope();
        if (Advisors.loaded && scope == advisorScope) return;
        boolean changed = scope != advisorScope;
        advisorScope = scope;
        load(ADVISORS, changed, false);
    }

    static synchronized AdmiralCatalog$Catalog admirals() {
        Object scope = ScenarioRules399s.scope();
        if (admirals != null && admiralScope == scope) return admirals;
        admiralScope = scope;
        AdmiralCatalog.resetPortraits();
        FileHandle file = null;
        try {
            if (Gdx.files != null) file = selected(Gdx.files, ADMIRALS);
            admirals = file == null ? new AdmiralCatalog$Catalog() : AdmiralCatalog.parse(read(file));
            if (!admirals.issues.isEmpty()) {
                admirals.data.clear();
                CatalogFilesAuthority.report(ADMIRALS, file,
                        new IllegalArgumentException(admirals.issues.toString()));
            }
        } catch (RuntimeException failure) {
            admirals = new AdmiralCatalog$Catalog();
            admirals.issues.add(failure.getMessage());
            CatalogFilesAuthority.report(ADMIRALS, file, failure);
        }
        return admirals;
    }

    static synchronized void resetAdmirals() {
        admirals = null;
    }

    private static void load(String name, boolean changed, boolean general) {
        Files files = Gdx.files;
        FileHandle file = null;
        try {
            if (files != null) file = selected(files, name);
            String text = file == null ? empty(general) : read(file);
            if (general) CatalogFilesAuthority.loadGenerals(text);
            else CatalogFilesAuthority.loadAdvisors(text);
        } catch (RuntimeException failure) {
            if (changed) {
                if (general) CatalogFilesAuthority.loadGenerals(empty(true));
                else CatalogFilesAuthority.loadAdvisors(empty(false));
            }
            CatalogFilesAuthority.report(name, file, failure);
        }
    }

    private static String empty(boolean general) {
        return general ? "{\"generals\":[]}" : "{\"advisors\":[]}";
    }

    private static String read(FileHandle file) {
        if (!file.exists()) throw new IllegalArgumentException("缺少剧本声明的目录文件");
        return file.readString("UTF-8");
    }

    private static final class InlineCatalog extends FileHandle {
        private final String contents;

        InlineCatalog(String file, String contents) {
            super("scenario-catalog/" + file);
            this.contents = contents;
        }

        @Override public boolean exists() { return contents != null; }
        @Override public long length() { return contents == null ? 0 : contents.length(); }
        @Override public long lastModified() { return 0; }
        @Override public String readString(String charset) { return contents; }
    }
}
