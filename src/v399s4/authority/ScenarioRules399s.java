package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonValue;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.List;

final class ScenarioRules399s {
    private static ScenarioOpeningFiles source;
    private static JsonValue document;
    private static Map<?, ?> rules = Collections.emptyMap();
    private static final String IDEOLOGY = "focusIdeology/";

    private ScenarioRules399s() {}

    private static synchronized Map<?, ?> rules() {
        Game game = CFG.game;
        if (game == null) return Collections.emptyMap();
        int scenario = game.getScenarioID();
        if (source != null && source.matches(game, scenario)) return rules;
        ScenarioOpeningFiles next = new ScenarioOpeningFiles(game, scenario, "_RULES.json", true);
        JsonValue root;
        try {
            root = next.read();
            if (root != null && !root.isObject()) throw new IllegalArgumentException("根节点必须为对象");
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException("所选剧本 _RULES.json 无法读取 · " + failure.getMessage(), failure);
        }
        rules = root == null ? Collections.emptyMap() : (Map<?, ?>) FocusSource399s.value(root);
        document = root;
        source = next;
        return rules;
    }

    static synchronized void invalidate() {
        source = null;
    }

    static synchronized Object scope() {
        rules();
        return CFG.game == null ? null : source;
    }

    static synchronized JsonValue catalog(String key) {
        rules();
        if (CFG.game == null || document == null) return null;
        JsonValue declarations = document.get("catalogs");
        if (declarations == null) return null;
        if (!declarations.isObject()) throw new IllegalArgumentException("剧本 catalogs 必须为对象");
        return declarations.get(key);
    }

    static Map<?, ?> table(String key) {
        Object value = rules().get(key);
        if (value != null && !(value instanceof Map))
            throw new IllegalArgumentException("剧本 " + key + " 必须为对象");
        return map(value);
    }

    static Map<?, ?> map(Object value) {
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    static List<?> list(Object value) {
        return value instanceof List ? (List<?>) value : Collections.emptyList();
    }

    static int integer(Object value, int fallback) {
        return value instanceof Number ? ((Number) value).intValue() : fallback;
    }

    static String key(String tag) {
        return tag == null ? "" : tag.toUpperCase(Locale.ROOT);
    }

    private static String stripIdeology(String tag) {
        int split = tag.lastIndexOf('_');
        if (split <= 0 || split + 1 == tag.length()) return tag;
        String suffix = tag.substring(split + 1);
        for (Object authored : list(rules().get("ideologySuffixes"))) {
            if (authored instanceof String && suffix.equals(key((String) authored))) return tag.substring(0, split);
        }
        Ideologies_Manager manager = CFG.ideologiesManager;
        if (manager != null) {
            for (int i = 0; i < manager.getIdeologiesSize(); i++) {
                Ideology ideology = manager.getIdeology(i);
                String extra = ideology == null ? "" : key(ideology.getExtraTag());
                if (extra.startsWith("_")) extra = extra.substring(1);
                if (suffix.equals(extra)) return tag.substring(0, split);
            }
        }
        return tag;
    }

    static String base(String tag) {
        String exact = key(tag);
        String base = stripIdeology(exact);
        Map<?, ?> aliases = table("canonicalTags");
        Object value = aliases.containsKey(exact) ? aliases.get(exact) : aliases.get(base);
        return value instanceof String ? key((String) value) : base;
    }

    static int foreign(String tag) {
        String requested = key(tag);
        if (requested.isEmpty() || CFG.game == null) return -1;
        int exact = find(requested, false);
        if (exact > 0) return exact;
        int alias = extraCountry(requested);
        return alias > 0 ? alias : find(base(requested), true);
    }

    private static int find(String tag, boolean canonical) {
        Game game = CFG.game;
        for (int i = 1; i < game.getCivsSize(); i++) {
            Civilization civ = game.getCiv(i);
            if (civ == null || civ.getNumOfProvinces() <= 0) continue;
            String raw = key(civ.getCivTag());
            if (tag.equals(canonical ? base(raw) : raw)) return i;
        }
        return -1;
    }

    static int musicCountry(String tag) {
        if (CFG.game == null || tag == null) return -1;
        String exact = key(tag);
        int match = find(exact, false);
        if (match > 0) return match;
        String wanted = base(exact);
        for (int i = 1; i < CFG.game.getCivsSize(); i++) {
            Civilization civ = CFG.game.getCiv(i);
            if (civ == null || civ.getNumOfProvinces() <= 0 || !wanted.equals(base(civ.getCivTag()))) continue;
            if (match > 0) return -1;
            match = i;
        }
        return match > 0 ? match : extraCountry(tag);
    }

    static int extraCountry(String tag) {
        if (CFG.game == null) return -1;
        for (Object candidate : list(table("countryAliases").get(key(tag)))) {
            Map<?, ?> entry = map(candidate);
            Object name = entry.get("tag");
            if (!(name instanceof String)) continue;
            String target = key((String) name);
            int civ = find(target, false);
            if (civ <= 0) civ = find(base(target), true);
            if (civ <= 0) continue;
            Object condition = entry.get("when");
            if (condition != null && !Kr398g.test(civ, "", condition)) continue;
            Object names = entry.get("nameContains");
            if (names != null) {
                String actual = key(CFG.game.getCiv(civ).getCivName());
                boolean matched = false;
                for (Object part : list(names)) {
                    if (part instanceof String && actual.contains(key((String) part))) matched = true;
                }
                if (!matched) continue;
            }
            if (Boolean.TRUE.equals(entry.get("factionLeader"))) civ = Checks398n.factionLeader(civ);
            if (civ > 0) return civ;
        }
        return -1;
    }

    static String tree(int civ, String suppliedTag) {
        String tag = key(CivilConflictIdentity281.focusTag(civ, suppliedTag));
        Object configured = table("focusTrees").get(tag);
        if (configured == null) configured = table("focusTrees").get(base(tag));
        for (Object candidate : list(configured)) {
            Map<?, ?> binding = map(candidate);
            Object subject = binding.get("subject");
            if (subject != null && !subject.equals(CFG.game.getCiv(civ).isVassal())) continue;
            Object tree = binding.get("tree");
            if (tree instanceof String && FocusTrees.TREES.containsKey(tree)) return (String) tree;
        }
        String named = tag.toLowerCase(Locale.ROOT);
        if (FocusTrees.TREES.containsKey(named)) return named;
        named = stripIdeology(tag).toLowerCase(Locale.ROOT);
        return FocusTrees.TREES.containsKey(named) ? named : null;
    }

    static List<?> previousTrees(String tree) {
        return list(table("previousFocusTrees").get(tree));
    }

    static void setIdeology(int civ, String ideology) {
        Kr398g$State state = Kr398g.state(civ);
        java.util.Iterator<?> keys = state.values.keySet().iterator();
        while (keys.hasNext()) {
            if (((String) keys.next()).startsWith(IDEOLOGY)) keys.remove();
        }
        if (!ideology.isEmpty()) state.values.put(IDEOLOGY + ideology, 1d);
    }

    static String ideology(int civ, String realIdeology) {
        if (CFG.game == null) return realIdeology;
        Kr398g$State state = Kr398g.field(IndustryRules.country(civ));
        if (state != null) {
            for (Object key : state.values.keySet()) {
                String id = (String) key;
                if (id.startsWith(IDEOLOGY)) return id.substring(IDEOLOGY.length());
            }
        }
        Civilization country = CFG.game.getCiv(civ);
        String tag = base(country.getCivTag());
        for (Object candidate : list(table("ideology").get(tag))) {
            Map<?, ?> conversion = map(candidate);
            Object node = conversion.get("focus");
            Object ideology = conversion.get("value");
            if (ideology instanceof String && FocusTrees.state(civ).completed.contains(node))
                return (String) ideology;
        }
        return realIdeology;
    }

    static boolean contextualEvent(String event) {
        return Boolean.TRUE.equals(table("eventContexts").get(event));
    }

    static String region(String name) {
        Object value = table("regions").get(name);
        return value instanceof String ? (String) value : null;
    }

    static int startDay() {
        int date = ScenarioOpeningFiles.openingDate(CFG.game);
        if (date == 0) return Kr398g.today();
        int monthDay = Math.floorMod(date, 10000);
        return Kr398g.day(Math.floorDiv(date, 10000), monthDay / 100, monthDay % 100);
    }

    static int calendarOrigin() {
        Object value = rules().get("calendarOrigin");
        if (value == null) return startDay();
        List<?> date = list(value);
        if (date.size() != 3 || !(date.get(0) instanceof Number)
                || !(date.get(1) instanceof Number) || !(date.get(2) instanceof Number))
            throw new IllegalArgumentException("剧本 calendarOrigin 必须为 [年, 月, 日]");
        return Kr398g.day(integer(date.get(0), 0), integer(date.get(1), 1), integer(date.get(2), 1));
    }

    static long aiSeed() {
        Object value = rules().get("aiSeed");
        return value instanceof Number ? ((Number) value).longValue() : startDay();
    }
}
