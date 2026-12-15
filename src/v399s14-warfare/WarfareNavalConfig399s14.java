package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

public final class WarfareNavalConfig399s14 {
    private WarfareNavalConfig399s14() {}

    private static final String PATH = "UI/v399s14_warfare/warfare_naval_config.json";
    private static boolean loaded;
    private static int retryDelay;

    public static boolean landEnabled;
    public static float terrainWidthMultiplier;
    public static float attackerOrgDamageMultiplier;
    public static boolean aiLargeTemplateEnabled;
    public static int aiTargetWidth;
    public static int aiTargetWidthMin;
    public static int aiTargetWidthMax;
    public static float aiWidthScoreBonus;
    public static boolean dynamicArmorRatioEnabled;
    public static float armorRatio1936;
    public static float armorRatio1938;
    public static float armorRatio1940;
    public static float armorRatio1942;
    public static float armorRatioMax;
    public static int armorMinMilFactories;
    public static int armorMajorMilFactories;
    public static boolean navalEnabled;
    public static boolean fixWartimeSortie;
    public static boolean fleetLandingCoordination;
    public static boolean pauseStallWhileFleetEnroute;
    public static float navalDamageMultiplier;
    public static float navalHitRateMultiplier;
    public static boolean navalFocusDamagedShips;
    public static float navalEngagementAggression;
    public static boolean navalClearReports;
    public static boolean mapAndSupplyEnabled;
    public static boolean railOnlyInSupplyMode;
    public static int supplyRefreshIntervalTurns;

    static {
        apply(null);
    }

    public static void ensureLoaded() {
        if (loaded || Gdx.files == null) return;
        if (retryDelay > 0) {
            retryDelay--;
            return;
        }
        reload();
    }

    // Explicit reload bypasses the delay and resets omitted keys to defaults.
    public static void reload() {
        retryDelay = 0;
        loaded = false;
        if (Gdx.files == null) {
            apply(null);
            return;
        }
        JsonValue root = read(true);
        if (root == null) root = read(false);
        apply(root);
        loaded = retryDelay == 0;
    }

    private static JsonValue read(boolean local) {
        String json;
        try {
            FileHandle file = local ? Gdx.files.local(PATH) : Gdx.files.internal(PATH);
            if (!file.exists()) return null;
            json = file.readString("UTF-8");
        } catch (SerializationException malformed) {
            return null;
        } catch (RuntimeException transientFailure) {
            // Retry the local override even if the packaged file succeeds.
            retryDelay = 60;
            return null;
        }
        try {
            JsonValue root = new JsonReader().parse(json);
            return root != null && root.isObject() ? root : null;
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    private static JsonValue get(JsonValue parent, String key) {
        return parent != null && parent.isObject() ? parent.get(key) : null;
    }

    private static boolean flag(JsonValue parent, String key, boolean fallback) {
        JsonValue value = get(parent, key);
        return value != null && value.isBoolean() ? value.asBoolean() : fallback;
    }

    private static float number(JsonValue parent, String key, float fallback, float min, float max) {
        JsonValue value = get(parent, key);
        if (value == null || !value.isNumber()) return fallback;
        float n = value.asFloat();
        if (Float.isNaN(n) || Float.isInfinite(n)) return fallback;
        return Math.max(min, Math.min(max, n));
    }

    private static int number(JsonValue parent, String key, int fallback, int min, int max) {
        JsonValue value = get(parent, key);
        if (value == null || !value.isNumber()) return fallback;
        double n = value.asDouble();
        if (Double.isNaN(n) || Double.isInfinite(n) || n != Math.rint(n)) return fallback;
        return (int) Math.max(min, Math.min(max, n));
    }

    private static void apply(JsonValue root) {
        JsonValue version = get(root, "schema_version");
        if (root != null && (version == null || !version.isLong() || version.asLong() != 1L)) {
            root = null;
        }
        JsonValue land = get(root, "land_warfare");
        landEnabled = flag(land, "enabled", true);
        terrainWidthMultiplier = number(land, "terrain_width_multiplier", 3.0f, 0.5f, 6.0f);
        attackerOrgDamageMultiplier = number(land, "attacker_org_damage_multiplier", 1.65f, 0.1f, 10f);
        aiLargeTemplateEnabled = flag(land, "ai_large_template_enabled", true);
        aiTargetWidth = number(land, "ai_target_width", 30, 1, 120);
        aiTargetWidthMin = number(land, "ai_target_width_min", 24, 1, 120);
        aiTargetWidthMax = number(land, "ai_target_width_max", 36, 1, 120);
        aiWidthScoreBonus = number(land, "ai_width_score_bonus", 3.5f, 0f, 20f);
        dynamicArmorRatioEnabled = flag(land, "dynamic_armor_ratio_enabled", true);
        armorRatio1936 = number(land, "armor_ratio_1936", 0.04f, 0f, 1f);
        armorRatio1938 = number(land, "armor_ratio_1938", 0.09f, 0f, 1f);
        armorRatio1940 = number(land, "armor_ratio_1940", 0.16f, 0f, 1f);
        armorRatio1942 = number(land, "armor_ratio_1942", 0.24f, 0f, 1f);
        armorRatioMax = number(land, "armor_ratio_max", 0.30f, 0f, 1f);
        armorMinMilFactories = number(land, "armor_min_mil_factories", 6, 0, 10000);
        armorMajorMilFactories = number(land, "armor_major_mil_factories", 25, 0, 10000);
        aiTargetWidthMax = Math.max(aiTargetWidthMin, aiTargetWidthMax);
        aiTargetWidth = Math.max(aiTargetWidthMin, Math.min(aiTargetWidthMax, aiTargetWidth));
        armorRatio1942 = Math.min(armorRatio1942, armorRatioMax);
        armorRatio1940 = Math.min(armorRatio1940, armorRatio1942);
        armorRatio1938 = Math.min(armorRatio1938, armorRatio1940);
        armorRatio1936 = Math.min(armorRatio1936, armorRatio1938);
        armorMajorMilFactories = Math.max(armorMinMilFactories, armorMajorMilFactories);

        JsonValue naval = get(root, "naval_warfare");
        navalEnabled = flag(naval, "enabled", true);
        fixWartimeSortie = flag(naval, "fix_wartime_sortie", true);
        fleetLandingCoordination = flag(naval, "fleet_landing_coordination", true);
        pauseStallWhileFleetEnroute = flag(naval, "pause_stall_while_fleet_enroute", true);
        navalDamageMultiplier = number(naval, "naval_damage_multiplier", 2.25f, 0.1f, 10f);
        navalHitRateMultiplier = number(naval, "naval_hit_rate_multiplier", 1.65f, 0.1f, 10f);
        navalFocusDamagedShips = flag(naval, "naval_focus_damaged_ships", true);
        navalEngagementAggression = number(naval, "naval_engagement_aggression", 1.45f, 0.1f, 10f);
        navalClearReports = flag(naval, "naval_clear_reports", true);

        JsonValue mapAndSupply = get(root, "map_and_supply");
        mapAndSupplyEnabled = flag(mapAndSupply, "enabled", true);
        railOnlyInSupplyMode = flag(mapAndSupply, "rail_only_in_supply_mode", true);
        supplyRefreshIntervalTurns = number(mapAndSupply, "supply_refresh_interval_turns", 5, 1, 30);
    }
}