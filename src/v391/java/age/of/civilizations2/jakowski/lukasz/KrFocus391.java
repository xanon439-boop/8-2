package age.of.civilizations2.jakowski.lukasz;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 国别国策复用原生开工、AI、完工收据和存档。这里只解释转换出的执行条件。 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class KrFocus391 {
    private KrFocus391() {}
    private static final String[] KEYS = {"ger", "fra", "eng", "can", "aus", "rus", "usa", "jap", "jap_subject"};
    private static final Map<List, Index> indexes = new IdentityHashMap<>();

    static final class Index {
        final Map<String, FocusTrees$Node> byId = new HashMap<>();
        final Map<String, Set<String>> excluded = new HashMap<>();
        final Set<String> invalid = new HashSet<>();

        Index(List<FocusTrees$Node> nodes) {
            for (FocusTrees$Node n : nodes) byId.put(n.id, n);
            for (FocusTrees$Node n : nodes) for (Object other : n.mutuallyExclusive) {
                if (!(other instanceof String) || n.id.equals(other) || !byId.containsKey(other)) {
                    invalid.add(n.id);
                } else {
                    pair(n.id, (String) other);
                    pair((String) other, n.id);
                }
            }
        }

        private void pair(String a, String b) {
            Set<String> neighbors = excluded.get(a);
            if (neighbors == null) {
                neighbors = new HashSet<>();
                excluded.put(a, neighbors);
            }
            neighbors.add(b);
        }
        FocusTrees$Node find(String id) { return byId.get(id); }
        boolean invalid(FocusTrees$Node n) { return invalid.contains(n.id); }
        boolean conflict(Set completed, FocusTrees$Node n) {
            Set<String> banned = excluded.get(n.id);
            return invalid(n) || (banned != null && !Collections.disjoint(banned, completed));
        }
    }

    static synchronized Index index(List nodes) { return indexes.get(nodes); }

    static synchronized void register(List nodes) {
        if (!nodes.isEmpty() && ((FocusTrees$Node) nodes.get(0)).krDays391 >= 0)
            indexes.put(nodes, new Index(nodes));
    }

    static synchronized void supplement(Map trees) {
        indexes.clear();
        boolean complete = true;
        for (String key : KEYS) if (!trees.containsKey(key)) { complete = false; break; }
        if (complete) return;
        // 旧版会把默认配置写进外部目录，其优先级高于 APK。仅补外部配置中缺失的国家键。
        String source = FocusTrees.readGdxFile("internal", "frontline/focuses.json");
        if (source == null || source.isEmpty()) return;
        Object parsed = FocusTrees.parseConfig(source);
        if (!(parsed instanceof Map)) return;
        Object bundled = ((Map) parsed).get("trees");
        if (!(bundled instanceof Map)) return;
        for (String key : KEYS)
            if (!trees.containsKey(key) && ((Map) bundled).get(key) instanceof List)
                trees.put(key, ((Map) bundled).get(key));
    }

    static void read(FocusTrees$Node node, Map values) {
        Object expr = values.get("krGate"), label = values.get("krGateText");
        node.krGate391 = expr instanceof List ? (List) expr : null;
        node.krGateText391 = label instanceof String ? (String) label : null;
    }

    static void describe(FocusTrees$Node node, List lines) {
        if (node.krGateText391 != null) lines.add("执行条件：" + node.krGateText391);
    }

    static boolean allowed(int civ, FocusTrees$Node node) {
        if (node == null) return false;
        if (node.krGate391 == null) return true;
        if (CFG.game == null || !FrontlineRules.valid(civ)) return false;
        return eval(civ, node.id, node.krGate391, 0);
    }

    private static String base(String tag) {
        if (tag == null) return "";
        int split = tag.indexOf('_');
        String id = (split < 0 ? tag : tag.substring(0, split)).toUpperCase(Locale.ROOT);
        if ("RUS1".equals(id)) return "RUS";
        if ("CANGV".equals(id)) return "CAN";
        return id;
    }

    private static int foreign(String tag) {
        Game g = CFG.game;
        for (int i = 1, end = g.getCivsSize(); i < end; i++) {
            Civilization c = g.getCiv(i);
            if (c != null && c.getNumOfProvinces() > 0 && tag.equals(base(c.getCivTag()))) return i;
        }
        return -1;
    }

    private static String ideology(int civ) {
        FocusTrees$CountryState state = FocusTrees.state(civ);
        Civilization country = CFG.game.getCiv(civ);
        String tag = base(country.getCivTag());
        if ("ENG".equals(tag)) {
            if (state.completed.contains("ENG_home_rule")) return "激";
            if (state.completed.contains("ENG_status_quo")) return "工";
            if (state.completed.contains("ENG_political_commissars")) return "极";
        } else if ("AUS".equals(tag)) {
            if (state.completed.contains("AUS_sdap_industrial_workers_council")) return "社";
            if (state.completed.contains("AUS_cs_national_austerity_council")) return "保";
        }
        PartyGovernment$Platform party = PartyGovernment.ruling(country);
        String suffix = party == null ? null : party.suffix;
        if (suffix != null && suffix.length() == 1 && "极工激社自贸保威家国".contains(suffix)) return suffix;
        String raw = country.getCivTag();
        int split = raw == null ? -1 : raw.lastIndexOf('_');
        return split >= 0 && split + 1 < raw.length() ? raw.substring(split + 1) : "";
    }

    private static boolean compare(double a, Object op, double b) {
        if (">".equals(op)) return a > b;
        if (">=".equals(op)) return a >= b;
        if ("<".equals(op)) return a < b;
        if ("<=".equals(op)) return a <= b;
        if ("!=".equals(op)) return a != b;
        return ("=".equals(op) || "==".equals(op)) && a == b;
    }

    private static boolean eval(int civ, String id, Object expr, int depth) {
        if (!(expr instanceof List) || depth > 32) return false;
        List parts = (List) expr;
        if (parts.size() < 2 || !(parts.get(0) instanceof String)) return false;
        String op = (String) parts.get(0);
        Object arg = parts.get(1);
        switch (op) {
            case "always": return Boolean.TRUE.equals(arg);
            case "all":
                for (int i = 1; i < parts.size(); i++) if (!eval(civ, id, parts.get(i), depth + 1)) return false;
                return true;
            case "any":
                for (int i = 1; i < parts.size(); i++) if (eval(civ, id, parts.get(i), depth + 1)) return true;
                return false;
            case "not": return !eval(civ, id, arg, depth + 1);
            case "done": case "route": return FocusTrees.state(civ).completed.contains(arg);
            case "notRoute": return !FocusTrees.state(civ).completed.contains(arg);
            case "war": return Boolean.valueOf(CFG.game.getCiv(civ).isAtWar()).equals(arg);
            case "subject": return Boolean.valueOf(CFG.game.getCiv(civ).isVassal()).equals(arg);
            case "date":
                return parts.size() == 3 && parts.get(2) instanceof Number
                        && compare(Game_Calendar.currentYear * 10000L + Game_Calendar.currentMonth * 100L + Game_Calendar.currentDay,
                                   arg, ((Number) parts.get(2)).doubleValue());
            case "stat":
                return parts.size() == 4 && arg instanceof String && parts.get(3) instanceof Number
                        && compare(EventData.read((String) arg, civ), parts.get(2), ((Number) parts.get(3)).doubleValue());
            case "exists": return arg instanceof String && foreign((String) arg) > 0;
            case "ideology":
                String suffix = ideology(civ);
                return !suffix.isEmpty() && arg instanceof String && ((String) arg).contains(suffix);
            case "warWith": case "foreignDone": case "foreignWar":
                int target = arg instanceof String ? foreign((String) arg) : -1;
                if (target <= 0) return false;
                if ("warWith".equals(op)) return CFG.game.getCivsAtWar(civ, target);
                if (parts.size() != 3) return false;
                return "foreignDone".equals(op) ? FocusTrees.state(target).completed.contains(parts.get(2))
                        : Boolean.valueOf(CFG.game.getCiv(target).isAtWar()).equals(parts.get(2));
            default: return false;
        }
    }
}
