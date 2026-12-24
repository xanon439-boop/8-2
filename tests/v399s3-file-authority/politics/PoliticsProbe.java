package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;

public final class PoliticsProbe {
    private static final String PACKAGE = PoliticsProbe.class.getPackageName() + ".";
    private static final String PARTIES = "parties.json";
    private static final String RULES = "political_rules.json";
    private static final Class<?> ACTION = type("PartyDecisions$Action");
    private static final Class<?> STATE = type("PartyPolitics$State");

    private static final class DataFiles implements Files {
        final Map<String, String> external = new HashMap<>();
        final Map<String, String> local = new HashMap<>();
        final Map<String, String> internal = new HashMap<>();
        int bundledReads;

        DataFiles(Path assets) throws Exception {
            for (String name : List.of(PARTIES, RULES)) {
                internal.put("frontline/" + name, java.nio.file.Files.readString(assets.resolve("frontline").resolve(name)));
            }
        }

        @Override
        public FileHandle getFileHandle(String path, FileType type) {
            Map<String, String> contents = switch (type) {
                case Internal -> internal;
                case Local -> local;
                case External -> external;
                default -> Map.of();
            };
            return new FileHandle(path, type) {
                @Override public boolean exists() { return contents.containsKey(path); }
                @Override public long lastModified() { return 0; }
                @Override public long length() { return contents.getOrDefault(path, "").length(); }

                @Override
                public String readString(String charset) {
                    if (type == FileType.Internal) bundledReads++;
                    if (!exists()) throw new IllegalArgumentException(path);
                    return contents.get(path);
                }
            };
        }

        @Override public FileHandle classpath(String path) { return getFileHandle(path, FileType.Classpath); }
        @Override public FileHandle internal(String path) { return getFileHandle(path, FileType.Internal); }
        @Override public FileHandle external(String path) { return getFileHandle(path, FileType.External); }
        @Override public FileHandle absolute(String path) { return getFileHandle(path, FileType.Absolute); }
        @Override public FileHandle local(String path) { return getFileHandle(path, FileType.Local); }
        @Override public String getExternalStoragePath() { return ""; }
        @Override public boolean isExternalStorageAvailable() { return true; }
        @Override public String getLocalStoragePath() { return ""; }
        @Override public boolean isLocalStorageAvailable() { return true; }

        void local(String name, String text) { local.put("frontline/" + name, text); }
        void external(String name, String text) { external.put("AoC2_Frontline/" + name, text); }
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(PACKAGE + name);
        } catch (ClassNotFoundException error) {
            throw new AssertionError(name, error);
        }
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name, Class<?>... types) throws Exception {
        Method method = owner.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    private static <T> T allocate(Class<T> owner) throws Exception {
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        return owner.cast(unsafe.allocateInstance(owner));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void expect(int actual, int wanted, String name) {
        check(actual == wanted, name + " expected " + wanted + ", was " + actual);
    }

    private static Object state(int share) throws Exception {
        var constructor = STATE.getDeclaredConstructor(String[].class, int[].class);
        constructor.setAccessible(true);
        return constructor.newInstance(new String[]{"labor_front", "civic_alliance"}, new int[]{share, 1000 - share});
    }

    private static Civilization civilization() throws Exception {
        Civilization civ = allocate(Civilization.class);
        Save_Civ_GameData data = new Save_Civ_GameData();
        data.sCivTag = "filetest";
        field(Civilization.class, "civGameData").set(civ, data);
        return civ;
    }

    private static Game game(Civilization civ) throws Exception {
        Game game = allocate(Game.class);
        field(Game.class, "lCivs").set(game, List.of(civ, civ));
        CFG.game = game;
        return game;
    }

    private static Ideology ideology() throws Exception {
        Ideology ideology = allocate(Ideology.class);
        ideology.ALLOW_ELECTIONS = true;
        Ideologies_Manager manager = allocate(Ideologies_Manager.class);
        field(Ideologies_Manager.class, "lIdeologies").set(manager, List.of(ideology));
        CFG.ideologiesManager = manager;
        return ideology;
    }

    private static Object action(String name) throws Exception {
        return field(ACTION, name).get(null);
    }

    private static int basePrice(Civilization civ, String name) throws Exception {
        return (Integer) method(ACTION, "basePrice", Civilization.class).invoke(action(name), civ);
    }

    private static int price(Object state, String name) throws Exception {
        return (Integer) method(PartyDecisions.class, "price", int.class, STATE, int.class, ACTION)
                .invoke(null, 1, state, 0, action(name));
    }

    private static String earlyBlocked(Game game, int share) throws Exception {
        return (String) method(PartyElections.class, "earlyBlocked", Game.class, int.class, STATE, int.class)
                .invoke(null, game, 1, state(share), 0);
    }

    private static Map<?, ?> entries() throws Exception {
        Object catalog = method(PartyPolitics.class, "catalog").invoke(null);
        return (Map<?, ?>) field(catalog.getClass(), "entries").get(catalog);
    }

    private static String rules(int threshold, int campaign) {
        return """
                {"defaults":{"earlySupport":%d,"campaignPP":%d},
                 "families":{},"parties":{},"countries":{"filetest":{"opposePP":31}},
                 "advisors":{},"focusParties":{}}
                """.formatted(threshold, campaign);
    }

    private static String parties(String id) {
        return """
                {"parties":[{"id":"%s","slot":"civic","name":"测试政党","color":"#123456"}],
                 "defaults":{"civic":"%s"},"countries":{}}
                """.formatted(id, id);
    }

    private static void expire() throws Exception {
        Class<?> authority = type("PoliticsFilesAuthority");
        for (String name : List.of("RULES", "PARTIES")) {
            Object config = field(authority, name).get(null);
            field(config.getClass(), "checked").setBoolean(config, false);
        }
    }

    private static void priceAndThreshold(boolean baseline, Path assets, Civilization civ) throws Exception {
        Game game = game(civ);
        var files = new DataFiles(assets);
        Gdx.files = files;
        expect(basePrice(civ, "CAMPAIGN"), baseline ? 1500 : 750, "official campaign");
        expect(basePrice(civ, "OPPOSE"), baseline ? 1000 : 500, "official opposition");
        expect(price(state(960), "CAMPAIGN"), baseline ? 750 : 375, "partial support purchase rounded");
        expect(price(state(20), "OPPOSE"), baseline ? 400 : 200, "partial opposition rounded");
        expect(PartyElections.threshold(civ), 800, "official election support");
        check(entries().containsKey("civic_alliance"), "official party file");
        check(PartyPolitics.warnings().isEmpty(), "official party diagnostics");
        check(PartyGovernment.warning().isEmpty(), "official politics diagnostics");

        for (int threshold : List.of(0, 100)) {
            var boundary = new DataFiles(assets);
            boundary.internal.put("frontline/" + RULES, rules(threshold, 28));
            Gdx.files = boundary;
            expect(PartyElections.threshold(civ), baseline ? (threshold == 0 ? 510 : 990) : threshold * 10,
                    "configured threshold " + threshold);
        }
        var boundary = new DataFiles(assets);
        Ideology ideology = ideology();
        boundary.internal.put("frontline/" + RULES, rules(0, 65));
        Gdx.files = boundary;
        check(earlyBlocked(game, 0).contains("支持率还差"), "exactly 0% is blocked");
        check(earlyBlocked(game, 1).contains(baseline ? "支持率还差" : "并列领先规则"),
                "0.1% reaches the independent winner gate only after the fix");
        ideology.ALLOW_ELECTIONS = false;
        check(earlyBlocked(game, 1000).contains("政体禁止"), "government restriction is independent");
        ideology.ALLOW_ELECTIONS = true;
        boundary = new DataFiles(assets);
        boundary.internal.put("frontline/" + RULES, rules(100, 65));
        Gdx.files = boundary;
        String atFull = earlyBlocked(game, 1000);
        check(baseline == (atFull == null || !atFull.contains("支持率还差")), "100% requires a strict excess");
        System.out.println("PASS real decision prices, proportional costs, early election bounds and ideology");
    }

    private static void sources(Path assets, Civilization civ) throws Exception {
        var files = new DataFiles(assets);
        Gdx.files = files;
        files.local(RULES, rules(70, 47));
        files.local(PARTIES, parties("local_party"));
        files.external(RULES, rules(64, 28));
        files.external(PARTIES, parties("outer_party"));
        expect(basePrice(civ, "CAMPAIGN"), 280, "external action price");
        expect(basePrice(civ, "OPPOSE"), 310, "external per-country action price");
        expect(PartyElections.threshold(civ), 640, "external election rule");
        check(entries().keySet().equals(java.util.Set.of("outer_party")), "only configured external party");
        check(files.bundledReads == 0, "no bundled read with valid external overrides");

        files.external(RULES, rules(52, 55).replace("31", "39"));
        files.external(PARTIES, parties("outer_next_"));
        expire();
        expect(basePrice(civ, "OPPOSE"), 390, "derived per-country cache refreshed");
        check(entries().containsKey("outer_next_"), "reloaded same-size unstatable file");

        files.external(RULES, "{ broken");
        files.external(PARTIES, "{ broken");
        expire();
        expect(PartyElections.threshold(civ), 520, "same-source rules retained after edit failure");
        check(entries().containsKey("outer_next_"), "same-source catalog retained after edit failure");
        check(PartyGovernment.warning().contains("External AoC2_Frontline/" + RULES), "rule diagnostic source");
        check(PartyPolitics.warnings().toString().contains("External AoC2_Frontline/" + PARTIES), "party diagnostic source");
        check(files.bundledReads == 0, "no hidden bundled read on malformed override");

        files.external.clear();
        expire();
        expect(basePrice(civ, "CAMPAIGN"), 470, "local following external removal");
        check(entries().containsKey("local_party"), "local roster selected");
        check(PartyGovernment.warning().isEmpty() && PartyPolitics.warnings().isEmpty(), "successful reload clears error");
        files.local.clear();
        expire();
        expect(basePrice(civ, "CAMPAIGN"), 750, "internal following local removal");
        check(entries().containsKey("national_bloc"), "bundled party catalog");

        var broken = new DataFiles(assets);
        broken.external(RULES, "{ broken");
        broken.external(PARTIES, "{\"parties\":[false]}");
        Gdx.files = broken;
        check(PartyGovernment.rules().isEmpty(), "cold broken file leaves no internal rules");
        check(entries().isEmpty(), "cold broken file leaves no fabricated parties");
        Object oldState = state(210);
        check(method(PartyPolitics.class, "sanitize", Civilization.class, STATE).invoke(null, civ, oldState) == oldState,
                "cold broken file keeps an old campaign's party state");
        check(broken.bundledReads == 0, "new provider cannot inherit former sources");
        System.out.println("PASS real file precedence, editable reload, targeted diagnostics and saved party protection");
    }

    public static void main(String[] args) throws Exception {
        boolean baseline = args[0].equals("baseline");
        Path assets = Path.of(args[1]);
        Civilization civ = civilization();
        priceAndThreshold(baseline, assets, civ);
        if (!baseline) sources(assets, civ);
    }
}
