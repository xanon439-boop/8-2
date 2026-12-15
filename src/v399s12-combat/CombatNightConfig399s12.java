package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

public final class CombatNightConfig399s12 {
    private CombatNightConfig399s12() {}

    private static final String PATH = "UI/v399s12_combat/combat_night_config.json";
    private static boolean loaded;
    private static int retryDelay;

    public static boolean combatEnabled;
    public static float supplyOverloadWeight;
    public static float supplyOverloadMaxPenalty;
    public static float oosBasePenalty;
    public static float oosPerTurnPenalty;
    public static float oosMaxPenalty;
    public static float oosMinShortageFloor;
    public static float combinedSupplyMaxLoss;
    public static float overwidthGraceRatio;
    public static float overwidthSlope;
    public static float overwidthFloor;
    public static float stabilityShockFloor;
    public static boolean reserveReinforceEnabled;
    public static int reserveMaxPerDayNormal;
    public static int reserveMaxPerDayOverloaded;
    public static float reserveOverloadThreshold;
    public static float reserveMinStabilityRatio;
    public static boolean aiRecruitEnabled;
    public static int aiRecruitPeaceCap;
    public static int aiRecruitWarCap;
    public static int aiRecruitEmergencyCap;
    public static int aiRecruitEmergencyMinDivs;
    public static float aiRecruitPauseEquipRatio;
    public static int aiRecruitMinDivsBeforePause;
    public static boolean nightEnabled;
    public static float shadowAlpha;
    public static float moonR;
    public static float moonG;
    public static float moonB;
    public static float vignetteAlpha;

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
        return (int) number(parent, key, (float) fallback, min, max);
    }

    private static void apply(JsonValue root) {
        JsonValue combat = get(root, "combat");
        combatEnabled = flag(combat, "enabled", true);
        supplyOverloadWeight = number(combat, "supply_overload_weight", 0.55f, 0f, 3f);
        supplyOverloadMaxPenalty = number(combat, "supply_overload_max_penalty", 0.55f, 0f, 1f);
        oosBasePenalty = number(combat, "oos_base_penalty", 0.12f, 0f, 1f);
        oosPerTurnPenalty = number(combat, "oos_per_turn_penalty", 0.08f, 0f, 1f);
        oosMaxPenalty = number(combat, "oos_max_penalty", 0.72f, 0f, 1f);
        oosMinShortageFloor = number(combat, "oos_min_shortage_floor", 0.35f, 0f, 1f);
        combinedSupplyMaxLoss = number(combat, "combined_supply_max_loss", 0.85f, 0f, 0.99f);
        overwidthGraceRatio = number(combat, "overwidth_grace_ratio", 1.20f, 1f, 5f);
        overwidthSlope = number(combat, "overwidth_slope", 0.35f, 0f, 5f);
        overwidthFloor = number(combat, "overwidth_floor", 0.65f, 0.25f, 1f);
        stabilityShockFloor = number(combat, "stability_shock_floor", 0.40f, 0.10f, 0.90f);
        reserveReinforceEnabled = flag(combat, "reserve_reinforce_enabled", true);
        reserveMaxPerDayNormal = number(combat, "reserve_max_per_day_normal", 3, 0, 100);
        reserveMaxPerDayOverloaded = number(combat, "reserve_max_per_day_overloaded", 1, 0, 100);
        reserveOverloadThreshold = number(combat, "reserve_overload_threshold", 0.18f, 0f, 1f);
        reserveMinStabilityRatio = number(combat, "reserve_min_stability_ratio", 0.25f, 0f, 1f);
        aiRecruitEnabled = flag(combat, "ai_recruit_enabled", true);
        aiRecruitPeaceCap = number(combat, "ai_recruit_peace_cap", 2, 0, 100);
        aiRecruitWarCap = number(combat, "ai_recruit_war_cap", 6, 0, 100);
        aiRecruitEmergencyCap = number(combat, "ai_recruit_emergency_cap", 12, 0, 100);
        aiRecruitEmergencyMinDivs = number(combat, "ai_recruit_emergency_min_divs", 10, 0, 1000);
        aiRecruitPauseEquipRatio = number(combat, "ai_recruit_pause_equip_ratio", 0.85f, 0f, 1f);
        aiRecruitMinDivsBeforePause = number(combat, "ai_recruit_min_divs_before_pause", 12, 0, 1000);
        JsonValue night = get(root, "night_visual");
        nightEnabled = flag(night, "enabled", true);
        shadowAlpha = number(night, get(night, "tint_alpha") != null ? "tint_alpha" : "shadow_alpha", 0.27f, 0f, 0.50f);
        moonR = number(night, get(night, "tint_r") != null ? "tint_r" : "moon_r", 0.025f, 0f, 0.15f);
        moonG = number(night, get(night, "tint_g") != null ? "tint_g" : "moon_g", 0.036f, 0f, 0.15f);
        moonB = number(night, get(night, "tint_b") != null ? "tint_b" : "moon_b", 0.095f, 0f, 0.15f);
        vignetteAlpha = number(night, "vignette_alpha", 0.04f, 0f, 0.25f);
    }
}
