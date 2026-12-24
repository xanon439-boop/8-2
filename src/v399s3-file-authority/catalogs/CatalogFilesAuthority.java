package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class CatalogFilesAuthority {
    private static Files researchFiles;
    private static AdmiralCatalog$Catalog lastAdmirals;
    private static final Set<Research$Project> legacyProjects =
            Collections.newSetFromMap(new WeakHashMap<Research$Project, Boolean>());

    private CatalogFilesAuthority() {}

    static FileHandle source(Files files, String name) {
        FileHandle external = files.external("AoC2_Frontline/" + name);
        if (external.exists()) return external;
        FileHandle local = files.local("frontline/" + name);
        if (local.exists()) return local;
        return files.internal("frontline/" + name);
    }

    static void report(String name, FileHandle source, RuntimeException error) {
        String where = source == null ? name : source.type() + " " + source.path();
        String message = "配置无法读取 · " + where + " · " + error.getMessage();
        report(message);
    }

    static void report(String message) {
        System.err.println(message);
        PBEditSafety.toast(message);
    }

    static JsonValue rule(Files files, String name) {
        FileHandle selected = source(files, name);
        try {
            if (!selected.exists()) throw invalid("找不到正式配置文件");
            JsonValue value = new JsonReader().parse(selected.readString("UTF-8"));
            if (value == null || !value.isObject()) throw invalid("预期为 JSON 对象");
            return value;
        } catch (RuntimeException error) {
            throw new IllegalArgumentException(selected.type() + " " + selected.path() + " · " + error.getMessage(), error);
        }
    }

    static String auditText(String name) {
        FileHandle selected = source(Gdx.files, name);
        try {
            if (!selected.exists()) throw invalid("找不到正式配置文件");
            String text = selected.readString("UTF-8");
            object(PolicyFixes.parse(text));
            return text;
        } catch (RuntimeException error) {
            throw invalid(selected.type() + " " + selected.path() + " · " + error.getMessage());
        }
    }

    static String advisorAuditFailure(RuntimeException error) {
        return "顾问配置 · " + error.getMessage();
    }

    private interface Installer {
        void install(String text);
    }

    private static boolean load(String name, Installer install) {
        Files files = Gdx.files;
        if (files == null) return false;
        FileHandle selected = null;
        try {
            selected = source(files, name);
            if (!selected.exists()) throw new IllegalArgumentException("找不到正式配置文件");
            install.install(selected.readString("UTF-8"));
        } catch (RuntimeException error) {
            report(name, selected, error);
        }
        return true;
    }

    static synchronized void generals() {
        if (!Generals.loaded) Generals.loaded = load("generals.json", Generals::loadFromJson);
    }

    static int armyLimit() {
        Generals.ensureLoaded();
        return Generals.maxDivisions;
    }

    static String armyLimitText() {
        return "/" + armyLimit();
    }

    static String armyLimitDivisions() {
        return armyLimitText() + " 个师";
    }

    static String groupHeading() {
        return "集团军群 · 每个最多 5 个集团军，集团军满编 " + armyLimit() + " 个师";
    }

    static String commandHelp() {
        int limit = armyLimit();
        long zero = (6L * limit + 4) / 5;
        return "在集团军卡片中任命将领。" + limit + " 师满额，超编后将领加成线性下降，" + zero + " 师起为零";
    }

    static synchronized void advisors() {
        if (!Advisors.loaded) Advisors.loaded = load("advisors.json", Advisors::loadFromJson);
    }

    static synchronized void research() {
        Files files = Gdx.files;
        if (files == null || files == researchFiles) return;
        researchFiles = files;
        load("research.json", Research::parse);
    }

    static synchronized void resetResearch() {
        researchFiles = null;
    }

    static List<?> researchProjects(String text) {
        Map<?, ?> root = object(PolicyFixes.parse(text));
        return list(root, "projects");
    }

    static boolean openResearch() {
        Research.load();
        if (!Research.branches.isEmpty()) return true;
        report("科研目录不可用，请检查 research.json");
        return false;
    }

    static String researchBranch(Research$State state) {
        if (Research.branches.isEmpty()) return "";
        if (!Research.branches.containsKey(state.branch)) {
            state.branch = (String) Research.branches.keySet().iterator().next();
        }
        return state.branch;
    }

    static synchronized AdmiralCatalog$Catalog admirals() {
        AdmiralCatalog$Catalog[] result = new AdmiralCatalog$Catalog[1];
        load("admirals.json", text -> {
            List<?> records = list(object(PolicyFixes.parse(text)), "admirals");
            AdmiralCatalog$Catalog roster = AdmiralCatalog.parse(text);
            result[0] = roster;
            if (!roster.issues.isEmpty()) throw new IllegalArgumentException(roster.issues.toString());
            if (!records.isEmpty() && roster.data.isEmpty()) throw new IllegalArgumentException("无有效海军将领");
        });
        AdmiralCatalog$Catalog roster = result[0];
        if (roster != null && !roster.issues.isEmpty()) {
            roster.data.clear();
            if (lastAdmirals != null) roster.data.putAll(lastAdmirals.data);
            return roster;
        }
        if (roster != null) lastAdmirals = roster;
        return lastAdmirals != null ? lastAdmirals : new AdmiralCatalog$Catalog();
    }

    static String experience() {
        String[] result = new String[1];
        load("generals.json", text -> {
            object(PolicyFixes.parse(text));
            result[0] = text;
        });
        return result[0];
    }

    static synchronized void loadGenerals(String text) {
        Map<?, ?> root = object(PolicyFixes.parse(text));
        int divisions = integer(root, "maxDivisions", 24, 1, Integer.MAX_VALUE);
        Map<String, Generals$General> roster = new LinkedHashMap<>();
        for (Object item : list(root, "generals")) {
            Map<?, ?> base = object(item);
            Map<?, ?> row = CampaignCatalog.person(base, true);
            Generals$General officer = new Generals$General();
            officer.id = required(row, "id");
            officer.name = required(row, "name");
            officer.country = country(row);
            officer.attack = number(row, "attack", 0);
            officer.defense = number(row, "defense", 0);
            officer.supplyUse = number(row, "supplyUse", 0);
            Map<?, ?> modifiers = base.containsKey("modifiers") ? object(base.get("modifiers")) : base;
            officer.planningSpeed = number(modifiers, "planningSpeed", number(base, "planningSpeed", 0));
            officer.costPP = cost(row);
            officer.portrait = string(row, "portrait");
            officer.trait = string(row, "trait");
            if (roster.put(officer.id, officer) != null) throw invalid("重复将领 " + officer.id);
        }
        Generals.CATALOG.clear();
        Generals.CATALOG.addAll(roster.values());
        Generals.BY_ID.clear();
        Generals.BY_ID.putAll(roster);
        Generals.maxDivisions = divisions;
        Generals.loaded = true;
    }

    static synchronized void loadAdvisors(String text) {
        Map<?, ?> root = object(PolicyFixes.parse(text));
        int slots = integer(root, "maxSlots", 3, 1, 6);
        Map<String, Advisors$Advisor> roster = new LinkedHashMap<>();
        for (Object item : list(root, "advisors")) {
            Map<?, ?> base = object(item);
            if (base.containsKey("modifiers")) object(base.get("modifiers"));
            Map<?, ?> row = CampaignCatalog.person(base, false);
            Advisors$Advisor advisor = new Advisors$Advisor();
            advisor.id = required(row, "id");
            advisor.name = required(row, "name");
            advisor.country = country(row);
            advisor.costPP = cost(row);
            advisor.role = string(row, "role");
            advisor.image = string(row, "image");
            advisor.ppGain = number(row, "ppGain", 0);
            advisor.warSupport = number(row, "warSupport", 0);
            advisor.factorySpeed = number(row, "factorySpeed", 0);
            advisor.militaryOutput = number(row, "militaryOutput", 0);
            advisor.attack = number(row, "attack", 0);
            advisor.defense = number(row, "defense", 0);
            if (roster.put(advisor.id, advisor) != null) throw invalid("重复顾问 " + advisor.id);
        }
        Advisors.CATALOG.clear();
        Advisors.CATALOG.addAll(roster.values());
        Advisors.BY_ID.clear();
        Advisors.BY_ID.putAll(roster);
        Advisors.maxSlots = slots;
        Advisors.loaded = true;
    }

    static void preservePausedResearch(Research$State state) {
        if (state == null || state.suspended == null) return;
        Iterator<?> paused = state.suspended.iterator();
        while (paused.hasNext()) {
            String id = (String) paused.next();
            if (id == null || id.isEmpty() || Research.catalog.containsKey(id)) continue;
            if (state.unavailableResearch == null) state.unavailableResearch = new LinkedHashSet<>();
            state.unavailableResearch.add(id);
            paused.remove();
        }
    }

    static synchronized void legacy(Research$State state) {
        if (state == null) return;
        if (missingLegacy(state.done) || missingLegacy(state.suspended) || missingLegacy(state.unavailableResearch)
                || (state.progress != null && missingLegacy(state.progress.keySet()))) {
            Research321.legacy();
            return;
        }
        if (state.running == null) return;
        for (String id : state.running) {
            if (missingLegacy(id)) {
                Research321.legacy();
                return;
            }
        }
    }

    private static boolean missingLegacy(Iterable<?> ids) {
        if (ids == null) return false;
        for (Object id : ids) {
            if (missingLegacy(id)) return true;
        }
        return false;
    }

    private static boolean missingLegacy(Object id) {
        return ("plot".equals(id) || "escorts".equals(id) || "liaison".equals(id))
                && !Research.catalog.containsKey(id);
    }

    static synchronized void markLegacy(Research$Project project) {
        legacyProjects.add(project);
    }

    static synchronized boolean hidden(Research$Project project) {
        return legacyProjects.contains(project);
    }

    static boolean editableResearch(String id) {
        Research$Project project = (Research$Project) Research.catalog.get(id);
        return project != null && !hidden(project);
    }

    static boolean reactorUnlocked(Research$State state) {
        for (Object id : state.done) {
            Research$Project project = (Research$Project) Research.catalog.get(id);
            if (project != null && "reactor".equals(Research.effects[project.kind])) return true;
            if ("reactor_engineering".equals(id) && (state.reactorAppliedAlias != null
                    || (project == null && state.reactorCatalogMigrated))) return true;
        }
        return false;
    }

    private static Map<?, ?> object(Object value) {
        if (!(value instanceof Map)) throw invalid("预期为 JSON 对象");
        return (Map<?, ?>) value;
    }

    private static List<?> list(Map<?, ?> row, String key) {
        Object value = row.get(key);
        if (!(value instanceof List)) throw invalid(key + " 必须是数组");
        return (List<?>) value;
    }

    private static String string(Map<?, ?> row, String key) {
        Object value = row.get(key);
        if (value == null && !row.containsKey(key)) return "";
        if (!(value instanceof String)) throw invalid(key + " 必须是文本");
        return ((String) value).trim();
    }

    private static String required(Map<?, ?> row, String key) {
        String value = string(row, key);
        if (value.isEmpty()) throw invalid(key + " 不能为空");
        return value;
    }

    private static String country(Map<?, ?> row) {
        String value = string(row, "country");
        return value.isEmpty() ? "any" : value.toLowerCase(Locale.ROOT);
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    private static int integer(Map<?, ?> row, String key, int absent, int min, int max) {
        double value = number(row, key, absent);
        if (value < min || value > max || value != Math.floor(value)) throw invalid(key + " 超出允许整数范围");
        return (int) value;
    }

    private static int cost(Map<?, ?> row) {
        double value = number(row, "costPP", 0);
        if (value < 0 || value > Integer.MAX_VALUE) throw invalid("costPP 超出允许范围");
        return (int) Math.round(value);
    }

    private static double number(Map<?, ?> row, String key, double absent) {
        if (!row.containsKey(key)) return absent;
        Object value = row.get(key);
        if (!(value instanceof Number)) throw invalid(key + " 必须是数字");
        double number = ((Number) value).doubleValue();
        if (Double.isNaN(number) || Double.isInfinite(number)) throw invalid(key + " 必须是有限数值");
        return number;
    }
}
