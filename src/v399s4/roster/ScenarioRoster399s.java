package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class ScenarioRoster399s {
    private static final int EQUIPMENT_TYPES = 5;
    private static final String NAVY = "_NAVY.json";
    private static final String ECONOMY = "_ECONOMY.json";

    private static ScenarioOpeningFiles navySource;
    private static ScenarioOpeningFiles economySource;
    private static JsonValue navyData;
    private static JsonValue economyData;

    private ScenarioRoster399s() {}

    private static synchronized JsonValue document(String suffix) {
        Game game = CFG.game;
        int row = game == null ? -1 : game.getScenarioID();
        boolean navy = NAVY.equals(suffix);
        ScenarioOpeningFiles source = navy ? navySource : economySource;
        if (source != null && source.matches(game, row)) return navy ? navyData : economyData;
        ScenarioOpeningFiles file = new ScenarioOpeningFiles(game, row, suffix, true);
        JsonValue data = file.read();
        if (data != null && !data.isObject()) throw new IllegalArgumentException(suffix + " 必须为 JSON 对象");
        if (navy) {
            navyData = data;
            navySource = file;
        } else {
            economyData = data;
            economySource = file;
        }
        return data;
    }

    static JsonValue navy(int civ) {
        JsonValue data = document(NAVY);
        if (data == null) return null;
        JsonValue rows = data.get("countries");
        if (rows == null) return null;
        if (!rows.isObject()) throw new IllegalArgumentException("countries 必须为 JSON 对象");
        String tag = CFG.game.getCiv(civ).getCivTag();
        if (tag == null) return null;
        tag = tag.toUpperCase(Locale.ROOT);
        JsonValue country = rows.get(tag);
        int suffix = tag.indexOf('_');
        if (country == null && suffix > 0) country = rows.get(tag.substring(0, suffix));
        return country;
    }

    static void openingNavy(int civ, NavalRules$SavedState state) {
        JsonValue data = document(NAVY);
        if (data == null) return;
        if (navy(civ) != null) {
            Navy320.opening(civ, state);
            return;
        }
        JsonValue coastal = data.get("coastal");
        if (coastal == null) return;
        int ports = NavalRules.countPorts(civ);
        if (ports <= 0) return;
        state.dockyards = perPort(coastal, "dockyards", ports, 60);
        if (state.dockyards > 0) {
            state.lines[0] = Math.max(1, state.dockyards / 2);
            state.lines[3] = state.dockyards - state.lines[0];
        }
        state.reserve[0] = perPort(coastal, "destroyers", ports, 200);
        state.reserve[3] = perPort(coastal, "submarines", ports, 200);
    }

    private static int perPort(JsonValue config, String name, int ports, int limit) {
        JsonValue rule = config.get(name);
        if (rule == null) return 0;
        long total = (long) ports * integer(rule, "perPort", 0, limit);
        return (int) Math.min(total, integer(rule, "max", 0, limit));
    }

    static void markOpening(IndustryRules$Country country, boolean missingIndustry) {
        country.scenarioRoster399s4 = true;
        boolean unassigned = country.sites != null && !country.sites.isEmpty() && Works398o.unspecified(country);
        country.opening398o = (missingIndustry || unassigned) && industryRecipe() != null;
    }

    private static JsonValue industryRecipe() {
        JsonValue data = document(ECONOMY);
        JsonValue recipe = data == null ? null : data.get("industry");
        if (recipe == null || recipe.isNull()) return null;
        if (!recipe.isObject()) throw new IllegalArgumentException("industry 必须为 JSON 对象");
        return recipe.size == 0 ? null : recipe;
    }

    static void openingIndustry(int civ) {
        JsonValue recipe = industryRecipe();
        if (recipe == null) return;

        int troopsPerStep = integer(recipe, "troopsPerStep", 1, Integer.MAX_VALUE);
        int minSteps = integer(recipe, "minimumSteps", 0, 1000);
        int maxSteps = integer(recipe, "maximumSteps", minSteps, 1000);
        int factoriesPerStep = integer(recipe, "factoriesPerStep", 0, 1000);
        int extraFactories = integer(recipe, "extraFactories", 0, 1000);
        int civilianFirst = integer(recipe, "civilianFirst", 0, 1000);
        int civilianInterval = integer(recipe, "civilianInterval", 0, 1000);
        int capitalCap = integer(recipe, "capitalCap", 0, 1000);
        int regionalCap = integer(recipe, "regionalCap", 0, 1000);
        double efficiency = recipe.getDouble("factoryEfficiency");
        double fuelPerSoldier = recipe.getDouble("fuelPerSoldier");
        if (!(efficiency >= 0 && efficiency <= 1 && fuelPerSoldier >= 0 && fuelPerSoldier <= 1)) {
            throw new IllegalArgumentException("开局工厂效率或每名士兵燃油无效");
        }

        Game game = CFG.game;
        Civilization country = game.getCiv(civ);
        List<IndustryRules$Site> sites = new ArrayList<IndustryRules$Site>();
        for (Object value : IndustryRules.INDEX.values()) {
            IndustryRules$Site site = (IndustryRules$Site) value;
            if (game.getProvince(site.province).getCivID() == civ) sites.add(site);
        }
        if (sites.isEmpty()) return;
        Collections.sort(sites, Comparator.comparingInt(site -> site.province));
        for (int i = 0; i < sites.size(); i++) {
            if (sites.get(i).province == country.getCapitalProvinceID()) {
                Collections.swap(sites, 0, i);
                break;
            }
        }

        long soldiers = Math.max(0, ManpowerSupport.deployed(country));
        long steps = Math.max(minSteps, Math.min(maxSteps, soldiers / troopsPerStep
                + (soldiers % troopsPerStep == 0 ? 0 : 1)));
        long total = steps * factoriesPerStep + extraFactories;
        int siteIndex = 0;
        for (int i = 0; i < total && siteIndex < sites.size(); i++) {
            IndustryRules$Site site = sites.get(siteIndex);
            while (site.factories.size() >= Math.min(site.slots, siteIndex == 0 ? capitalCap : regionalCap)) {
                if (++siteIndex >= sites.size()) break;
                site = sites.get(siteIndex);
            }
            if (siteIndex >= sites.size()) break;
            boolean military = i >= civilianFirst && (civilianInterval == 0 || (i - civilianFirst) % civilianInterval != 0);
            IndustryRules$Factory factory = new IndustryRules$Factory(military);
            factory.efficiency = efficiency;
            site.factories.add(factory);
        }
        IndustryRules$Country industry = IndustryRules.country(civ);
        industry.stock = Math.max(industry.stock, soldiers * fuelPerSoldier);
    }

    static double equipmentTarget(int equipment) {
        JsonValue data = document(ECONOMY);
        if (data == null) return 0;
        JsonValue values = data.get("equipmentTargets");
        if (values == null) return 0;
        if (!values.isArray() || values.size != 0 && values.size != EQUIPMENT_TYPES) {
            throw new IllegalArgumentException("equipmentTargets 必须为空或填写五项");
        }
        if (values.size == 0) return 0;
        double amount = values.getDouble(equipment);
        if (!(amount >= 0 && amount <= 1e12)) throw new IllegalArgumentException("装备库存目标无效");
        return amount;
    }

    static String aiRefitTemplate() {
        JsonValue data = document(ECONOMY);
        return data == null ? null : data.getString("aiRefitTemplate", null);
    }

    static boolean isAiTemplate(String name) {
        JsonValue data = document(ECONOMY);
        JsonValue templates = data == null ? null : data.get("aiTemplates");
        if (templates == null) return false;
        for (JsonValue entry = templates.child; entry != null; entry = entry.next) {
            if (name.equals(entry.getString("name"))) return true;
        }
        return false;
    }

    static void prepareAi(int civ, DivisionModel$State state) {
        if (!IndustryRules.country(civ).scenarioRoster399s4) return;
        JsonValue data = document(ECONOMY);
        if (data == null) return;
        JsonValue templates = data.get("aiTemplates");
        if (templates == null) return;
        if (!templates.isArray()) throw new IllegalArgumentException("aiTemplates 必须为数组");
        DivisionModel$Template shape = new DivisionModel$Template();
        for (JsonValue template = templates.child; template != null; template = template.next) {
            JsonValue counts = template.get("counts");
            if (counts == null || !counts.isArray() || counts.size != EQUIPMENT_TYPES) {
                throw new IllegalArgumentException("AI 师编制每种营的数量必须填写五项");
            }
            int[] composition = new int[EQUIPMENT_TYPES];
            long total = 0;
            for (int i = 0; i < composition.length; i++) {
                int count = counts.getInt(i);
                if (count < 0) throw new IllegalArgumentException("AI 师编制营数无效");
                composition[i] = count;
                total += count;
            }
            if (total > shape.line.length) throw new IllegalArgumentException("AI 师编制营数无效");
            JsonValue supports = template.get("support");
            if (supports != null && !supports.isArray()) throw new IllegalArgumentException("AI 师支援连须为数组");
            int[] supportTypes = supports == null ? new int[0] : supports.asIntArray();
            for (int type : supportTypes) {
                if (type < 0 || type >= shape.support.length) throw new IllegalArgumentException("AI 师支援连无效");
            }
            int size = state.templates.size();
            DivisionAi.add(state, template.getString("name"), composition);
            if (state.templates.size() > size) {
                DivisionModel$Template added = (DivisionModel$Template) state.templates.get(size);
                for (int type : supportTypes) Ai310.add(added, type);
            }
        }
    }

    private static int integer(JsonValue value, String name, int min, int max) {
        int number = value.getInt(name);
        if (number < min || number > max) throw new IllegalArgumentException("开局配置数值无效：" + name);
        return number;
    }
}
