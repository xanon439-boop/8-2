package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * v292：金钱移除后，人口与经济不再由“商品”“投资”预算决定，改按剧本固定的增速增长。
 * 增速写在 assets/frontline/growth_rules.json，可按国家标签单独设置；文件缺失或写错时用默认值。
 * 配置值是“高于本国政体最低要求的部分”：原生公式在达到最低要求后按“基础增速 + 超出部分”计算（人口再乘时代增长率），
 * 所以同一个配置值在任何政体下都是同样的正增长，不会因为政体最低要求高而变成负增长。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class GrowthRules292 {
    private GrowthRules292() {}

    static final String PATH = "frontline/growth_rules.json";
    static final float DEFAULT_POPULATION = 0.05f;
    static final float DEFAULT_ECONOMY = 0.05f;

    /**
     * v306：施工速度改为“相对钢铁雄心4”的倍数（growth_rules.json 的 constructionSpeed，默认 1.0）。
     * 内部倍率 0.5 时 1 名民工 1 回合（6 天）= 钢铁雄心4 的 30 点施工量，
     * 民用工厂 360 = 10800、军用工厂 240 = 7200、船坞 213 ≈ 6400。
     */
    static final double HOI4_SCALE = 0.5;
    static final double DEFAULT_BUILD_RATE = HOI4_SCALE;
    private static double buildRate = DEFAULT_BUILD_RATE;
    /** v300：玩家新造舰船自动编入母港舰队。 */
    private static boolean autoDeploy = true;
    /** v312：各省本地补给倍率（相对世界平均）。 */
    private static double supplyLocal = 1.0;
    /** v319：电脑陆军的进攻门槛、主攻方向数量与改编开关。 */
    private static double aiMain = 1.0;
    private static double aiSecondary = 1.6;
    private static double aiPocket = 0.7;
    private static double aiPoorSupply = 2.0;
    private static int aiDivisionsPerAxis = 10;
    private static int aiMaxAxes = 5;
    private static boolean aiRefit = true;
    /** v320：打开统计页时导出各国人口，默认关闭。 */
    private static boolean exportPopulation;
    /** v321：驱逐、巡洋、主力舰、潜艇造价。 */
    private static double[] navalCosts = {800, 1900, 5300, 530};
    private static volatile boolean loaded;
    private static float population = DEFAULT_POPULATION;
    private static float economy = DEFAULT_ECONOMY;
    private static final Map<String, float[]> countries = new HashMap<String, float[]>();

    static float clamp(float v, float fallback) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return fallback;
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (Gdx.files == null) return;
            FileHandle f = Gdx.files.internal(PATH);
            if (!f.exists()) return;
            JsonValue root = new JsonReader().parse(f.readString("UTF-8"));
            if (root == null || !root.isObject()) return;
            population = clamp(root.getFloat("population", DEFAULT_POPULATION), DEFAULT_POPULATION);
            economy = clamp(root.getFloat("economy", DEFAULT_ECONOMY), DEFAULT_ECONOMY);
            double r = root.getDouble("constructionSpeed", 1.0);
            buildRate = (Double.isNaN(r) || Double.isInfinite(r)) ? DEFAULT_BUILD_RATE
                    : HOI4_SCALE * Math.max(0.1, Math.min(10.0, r));
            autoDeploy = root.getBoolean("autoDeployShips", true);
            double sl = root.getDouble("supplyLocal", 1.0);
            supplyLocal = (Double.isNaN(sl) || Double.isInfinite(sl)) ? 1.0 : Math.max(0.0, Math.min(10.0, sl));
            JsonValue list = root.get("countries");
            if (list != null && list.isObject()) {
                for (JsonValue c = list.child(); c != null; c = c.next()) {
                    if (c.name() == null || !c.isObject()) continue;
                    float p = clamp(c.getFloat("population", population), population);
                    float e = clamp(c.getFloat("economy", economy), economy);
                    // v306：可选的本国施工速度（constructionSpeed，相对钢铁雄心4），未写时为 NaN（沿用全局值）
                    float cr = Float.NaN;
                    if (c.has("constructionSpeed")) {
                        double v = c.getDouble("constructionSpeed", 1.0);
                        if (!Double.isNaN(v) && !Double.isInfinite(v)) cr = (float) (HOI4_SCALE * Math.max(0.1, Math.min(10.0, v)));
                    }
                    countries.put(c.name().trim().toUpperCase(), new float[] {p, e, cr});
                }
            }
            readLandAi(root);
            readPopulationExport(root);
            readNavalCost(root);
        } catch (RuntimeException ex) {
            resetAi();
            navalCosts = new double[] {800, 1900, 5300, 530};
            exportPopulation = false;
            population = DEFAULT_POPULATION;
            economy = DEFAULT_ECONOMY;
            buildRate = DEFAULT_BUILD_RATE;
            autoDeploy = true;
            countries.clear();
            try {
                SystemEvents.log("无法读取 " + PATH + "，已使用默认增速。" + ex.getMessage());
            } catch (RuntimeException ignored) {
                // 忽略
            }
        }
    }

    private static float[] forCiv(Civilization civ) {
        if (!loaded) load();
        if (civ == null) return null;
        String tag;
        try {
            tag = civ.getCivTag();
        } catch (RuntimeException ex) {
            return null;
        }
        if (tag == null) return null;
        return countries.get(tag.trim().toUpperCase());
    }

    private static Ideology ideology(Civilization civ) {
        try {
            if (civ == null || CFG.ideologiesManager == null) return null;
            return CFG.ideologiesManager.getIdeology(civ.getIdeologyID());
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 代替原“商品”开支比例：本国政体最低要求 + 配置的人口增速。 */
    static float population(Civilization civ) {
        float[] v = forCiv(civ);
        float add = v != null ? v[0] : population;
        Ideology i = ideology(civ);
        float min = i == null ? 0.0f : i.MIN_GOODS;
        return Math.max(0.0f, Math.min(1.0f, min + add));
    }

    /** 代替原“投资”开支比例：本国政体最低要求 + 配置的经济增速。 */
    static float economy(Civilization civ) {
        float[] v = forCiv(civ);
        float add = v != null ? v[1] : economy;
        Ideology i = ideology(civ);
        float min = i == null ? 0.0f : i.MIN_INVESTMENTS;
        return Math.max(0.0f, Math.min(1.0f, min + add));
    }

    /** 代替 ConstructionCalendar.industrialRate 里写死的 4。 */
    static double factoryBuildRate() {
        if (!loaded) load();
        return buildRate;
    }

    static double supplyLocal() {
        if (!loaded) load();
        return supplyLocal;
    }

    /** v300：玩家新造舰船是否自动编入母港舰队（growth_rules.json 的 autoDeployShips，默认开启）。 */
    static boolean autoDeployShips() {
        if (!loaded) load();
        return autoDeploy;
    }

    /** v306：某国的内部施工倍率；countries 里写了 constructionSpeed 就用它，否则用全局值。 */
    static double factoryBuildRate(int civ) {
        if (!loaded) load();
        try {
            if (!countries.isEmpty() && CFG.game != null) {
                float[] v = forCiv(CFG.game.getCiv(civ));
                if (v != null && v.length > 2 && !Float.isNaN(v[2])) return v[2];
            }
        } catch (RuntimeException ex) {
            // 用全局值
        }
        return buildRate;
    }

    private static void resetAi() {
        aiMain = 1.0;
        aiSecondary = 1.6;
        aiPocket = 0.7;
        aiPoorSupply = 2.0;
        aiDivisionsPerAxis = 10;
        aiMaxAxes = 5;
        aiRefit = true;
    }

    private static double ratio(double v, double def) {
        return (Double.isNaN(v) || Double.isInfinite(v)) ? def : Math.max(0.1, Math.min(6.0, v));
    }

    /** 新增配置逐项容错，不影响上面已经读取的增速、施工、补给、海军与国家设置。 */
    private static void readLandAi(JsonValue root) {
        resetAi();
        try {
            JsonValue ai = root.get("landAi");
            if (ai == null || !ai.isObject()) return;
            List<String> bad = new ArrayList<String>();
            try {
                aiMain = ratio(ai.getDouble("mainRatio", 1.0), 1.0);
            } catch (RuntimeException ex) {
                bad.add("mainRatio");
            }
            try {
                aiSecondary = ratio(ai.getDouble("secondaryRatio", 1.6), 1.6);
            } catch (RuntimeException ex) {
                bad.add("secondaryRatio");
            }
            try {
                aiPocket = ratio(ai.getDouble("pocketRatio", 0.7), 0.7);
            } catch (RuntimeException ex) {
                bad.add("pocketRatio");
            }
            try {
                aiPoorSupply = ratio(ai.getDouble("poorSupplyRatio", 2.0), 2.0);
            } catch (RuntimeException ex) {
                bad.add("poorSupplyRatio");
            }
            try {
                JsonValue v = ai.get("divisionsPerAxis");
                if (v != null && v.isBoolean()) throw new IllegalArgumentException("divisionsPerAxis");
                aiDivisionsPerAxis = Math.max(1, Math.min(100, ai.getInt("divisionsPerAxis", 10)));
            } catch (RuntimeException ex) {
                bad.add("divisionsPerAxis");
            }
            try {
                JsonValue v = ai.get("maxAxes");
                if (v != null && v.isBoolean()) throw new IllegalArgumentException("maxAxes");
                aiMaxAxes = Math.max(1, Math.min(20, ai.getInt("maxAxes", 5)));
            } catch (RuntimeException ex) {
                bad.add("maxAxes");
            }
            try {
                aiRefit = ai.getBoolean("refit", true);
            } catch (RuntimeException ex) {
                bad.add("refit");
            }
            if (!bad.isEmpty()) {
                try {
                    SystemEvents.log("growth_rules.json 的 landAi 中 " + String.join("、", bad) + " 写法有误，已用默认值");
                } catch (RuntimeException ignored) {
                    // 忽略
                }
            }
        } catch (RuntimeException ignored) {
            // 新增配置读取失败不影响已有配置
        }
    }

    static double aiMain() {
        load();
        return aiMain;
    }

    static double aiSecondary() {
        load();
        return aiSecondary;
    }

    static double aiPocket() {
        load();
        return aiPocket;
    }

    static double aiPoorSupply() {
        load();
        return aiPoorSupply;
    }

    static int aiDivisionsPerAxis() {
        load();
        return aiDivisionsPerAxis;
    }

    static int aiMaxAxes() {
        load();
        return aiMaxAxes;
    }

    static boolean aiRefit() {
        load();
        return aiRefit;
    }

    private static void readPopulationExport(JsonValue root) {
        exportPopulation = false;
        try {
            JsonValue value = root.get("exportPopulation");
            if (value != null && !value.isNull() && !value.isBoolean()) throw new IllegalArgumentException("exportPopulation");
            exportPopulation = root.getBoolean("exportPopulation", false);
        } catch (RuntimeException ex) {
            try {
                SystemEvents.log("growth_rules.json 的 exportPopulation 写法有误，已用默认值 false");
            } catch (RuntimeException ignored) {
                // 忽略
            }
        }
    }

    static boolean exportPopulation() {
        load();
        return exportPopulation;
    }
    /** 新配置整组容错，不重置已有配置。 */
    private static void readNavalCost(JsonValue root) {
        navalCosts = new double[] {800, 1900, 5300, 530};
        try {
            JsonValue a = root.get("navalCost");
            if (a == null) return;
            if (!a.isArray() || a.size != 4) throw new IllegalArgumentException("需要四项数值");
            double[] values = new double[4];
            for (int k = 0; k < 4; k++) {
                JsonValue item = a.get(k);
                if (item == null || !item.isNumber()) throw new IllegalArgumentException("需要数值");
                double v = item.asDouble();
                if (Double.isNaN(v) || Double.isInfinite(v)) throw new IllegalArgumentException("需要有限数值");
                values[k] = Math.max(10.0, Math.min(50000.0, v));
            }
            navalCosts = values;
        } catch (RuntimeException ex) {
            try { SystemEvents.log("growth_rules.json 的 navalCost 写法有误，已用默认值"); }
            catch (RuntimeException ignored) { /* 忽略 */ }
        }
    }

    static double navalCost(int k) {
        load();
        return navalCosts[k];
    }
}
