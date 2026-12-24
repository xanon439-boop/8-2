package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CreatorCatalog399s {
    private static ScenarioOpeningFiles source;
    private static JsonValue data;
    private static Map<String,String> focusMap = Collections.emptyMap();
    private static String[] checkpoints = new String[0];
    private static final String EMPTY = "";

    private CreatorCatalog399s() {}

    private static JsonValue section(String name) {
        Game game = CFG.game;
        int row = game == null ? -1 : game.getScenarioID();
        if (source == null || !source.matches(game, row)) {
            ScenarioOpeningFiles next = new ScenarioOpeningFiles(game, row, "_COMPAT.json", true);
            JsonValue document = next.read();
            if (document != null && !document.isObject()) throw new IllegalArgumentException("剧本兼容配置须为对象");
            Map<String,String> mapping = new LinkedHashMap<>();
            List<String> milestones = new ArrayList<>();
            if (document != null) {
                JsonValue list = document.get("focusMigrations");
                if (list != null) for (JsonValue entry = list.child; entry != null; entry = entry.next)
                    mapping.put(entry.name, entry.asString());
                list = document.get("milestones");
                if (list != null) for (JsonValue entry = list.child; entry != null; entry = entry.next) {
                    milestones.add(entry.name);
                    milestones.add(entry.asString());
                }
            }
            data = document;
            focusMap = mapping;
            checkpoints = milestones.toArray(new String[milestones.size()]);
            source = next;
        }
        return data == null ? null : data.get(name);
    }

    static String option(String key) {
        JsonValue item = section(key);
        return item == null ? EMPTY : item.asString();
    }
    static String marker() { return option("migrationAnchor"); }
    static Map<String,String> migrations() { section("focusMigrations"); return focusMap; }
    static String[] milestones() { section("milestones"); return checkpoints; }
    static String prefix() { return option("migrationPrefix"); }
    static String legacyTree() { return option("legacyTree"); }

    static String menuTitle() {
        Game game = CFG.game;
        if (game == null || game.getGameScenarios() == null) return EMPTY;
        int row = game.getScenarioID();
        Game_Scenarios rows = game.getGameScenarios();
        return row < 0 || row >= rows.lScenarios_TagsList.size() ? EMPTY : rows.getScenarioName(row);
    }

    static String icon(String key) {
        JsonValue rules = section("iconNames");
        if (rules != null) {
            String lower = key.toLowerCase(Locale.ROOT);
            for (JsonValue pattern = rules.child; pattern != null; pattern = pattern.next)
                if (lower.contains(pattern.name)) return pattern.asString();
        }
        return option("defaultIcon");
    }

    static void defaults(DivisionModel$State state) {
        state.ensureLists();
        if (!state.templates.isEmpty()) return;
        JsonValue templates = section("startingTemplates");
        if (templates == null) return;
        for (JsonValue item = templates.child; item != null; item = item.next) {
            DivisionModel$Template template = new DivisionModel$Template();
            template.name = item.getString("name");
            JsonValue cells = item.get("line");
            if (cells == null || !cells.isArray() || cells.size > template.line.length)
                throw new IllegalArgumentException("初始师模板的营格数无效");
            int pos = 0;
            for (JsonValue cell = cells.child; cell != null; cell = cell.next) template.line[pos++] = cell.asInt();
            ArmyDesign398s.groupNew(template);
            template.id = state.next();
            state.templates.add(template);
        }
    }

    static int planning(int daysPerTurn, int[] months, boolean entire) {
        JsonValue expected = section("planningEnd");
        if (expected == null) return entire ? 1 : 0;
        int date = entire ? ScenarioOpeningFiles.openingDate(CFG.game)
                : PartyElections.date(Game_Calendar.currentYear, Game_Calendar.currentMonth, Game_Calendar.currentDay);
        if (date == 0) return entire ? 1 : 0;
        int year = Math.floorDiv(date, 10000), monthDay = Math.floorMod(date, 10000);
        int month = monthDay / 100, day = monthDay % 100;
        long left = PlanMath292.dayIndex(expected.getInt("year"), expected.getInt("month"), expected.getInt("day"), months)
                - PlanMath292.dayIndex(year, month, day, months);
        int step = Math.max(1, daysPerTurn);
        return Math.max(entire ? 1 : 0, (int)Math.min(10000L, (Math.max(0L,left) + step - 1) / step));
    }

    static boolean legacyAuto(String id, Map<?,?> row) {
        JsonValue rules = section("legacyResearchFingerprints");
        JsonValue match = rules == null ? null : rules.get(id);
        if (match == null || match.size != row.size()) return false;
        for (JsonValue field = match.child; field != null; field = field.next) {
            Object value = row.get(field.name);
            if (field.isNumber()) {
                if (!(value instanceof Number) || field.asDouble() != ((Number)value).doubleValue()) return false;
            } else if (!field.asString().equals(value)) return false;
        }
        return true;
    }

    static void research() {
        JsonValue list = section("retiredResearch");
        if (list != null) for (JsonValue item = list.child; item != null; item = item.next) {
            String id = item.getString("id");
            if (Research.catalog.containsKey(id)) continue;
            Research$Project project = new Research$Project();
            project.n = new FocusTrees$Node();
            project.n.id = id;
            project.n.name = item.getString("name");
            project.n.turns = item.getInt("turns");
            project.work = project.n.turns;
            project.year = item.getInt("year");
            project.yearLabel = String.valueOf(project.year);
            project.bonus = item.getDouble("bonus");
            project.group = item.getString("group");
            project.groupId = item.getString("groupId");
            project.kind = item.getInt("kind");
            Research.catalog.put(id, project);
            CatalogFilesAuthority.markLegacy(project);
        }
        for (Object branch : Research.branches.values()) {
            Iterator<?> it = ((List<?>)branch).iterator();
            while (it.hasNext()) {
                FocusTrees$Node node = (FocusTrees$Node)it.next();
                if (CatalogFilesAuthority.hidden((Research$Project)Research.catalog.get(node.id))) it.remove();
            }
        }
    }

    static void recoverNaval(int civ) {
        if (!FrontlineRules.valid(civ)) return;
        IndustryRules$Country country = IndustryRules.country(civ);
        if (FocusRewards.reviewedNaval(country)) return;
        JsonValue records = section("navalRewards");
        if (records != null) {
            FocusTrees$CountryState state = FocusTrees.state(civ);
            List tree = FocusTrees.treeFor(civ);
            for (JsonValue row = records.child; row != null; row = row.next) {
                String id = row.getString("focus");
                if (!state.completed.contains(id) || !FocusRewards.matchingEffect(tree, id, row.getString("legacyEffect"))) continue;
                String stat = row.getString("stat");
                if ("navalWidth".equals(stat)) {
                    if (NavalWidth.read(civ) == row.getDouble("before")) NavalWidth.write(civ, row.getDouble("after"));
                } else if ("commandSpirit".equals(stat)) NavalWidth.commandSpirit(civ, row.getDouble("after"));
                else throw new IllegalArgumentException("未知海军迁移字段 " + stat);
            }
        }
        FocusRewards.reviewedNaval(country, true);
    }
}
