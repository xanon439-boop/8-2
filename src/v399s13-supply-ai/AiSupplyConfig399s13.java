package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

public final class AiSupplyConfig399s13 {
    private AiSupplyConfig399s13() {}

    private static final String PATH = "UI/v399s13_supply_ai/ai_supply_config.json";
    private static boolean loaded;
    private static int retryDelay;

    public static boolean enabled;
    public static boolean frontlineEnabled;
    public static boolean evacuateEnabled;
    public static boolean assaultEnabled;
    public static boolean recruitEnabled;
    public static boolean retreatEnabled;
    public static int frontlineMinDivs;
    public static int frontlineImportantMinDivs;
    public static float frontlineCapacityMult;
    public static float evacuateTriggerRatio;
    public static float evacuateShortageTrigger;
    public static float evacuateTargetMaxRatio;
    public static float evacuateMinImprovement;
    public static int evacuateMaxPerProvince;
    public static int evacuateMaxPerCountry;
    public static float assaultHardWidthMult;
    public static float assaultSoftSupplyRatio;
    public static float assaultHardSupplyRatio;
    public static float assaultSupplyPenaltyWeight;
    public static int recruitMaxCandidates;
    public static float recruitTargetRatio;
    public static int defaultDivisionTroops;
    public static float retreatMinWeight;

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
        JsonValue supplyAi = get(root, "supply_ai");
        enabled = flag(supplyAi, "enabled", true);
        frontlineEnabled = flag(supplyAi, "frontline_enabled", true);
        evacuateEnabled = flag(supplyAi, "evacuate_enabled", true);
        assaultEnabled = flag(supplyAi, "assault_enabled", true);
        recruitEnabled = flag(supplyAi, "recruit_enabled", true);
        retreatEnabled = flag(supplyAi, "retreat_enabled", true);
        frontlineMinDivs = number(supplyAi, "frontline_min_divs", 1, 1, 100);
        frontlineImportantMinDivs = number(supplyAi, "frontline_important_min_divs", 2, 1, 100);
        frontlineCapacityMult = number(supplyAi, "frontline_capacity_mult", 1.10f, 0f, 5f);
        evacuateTriggerRatio = number(supplyAi, "evacuate_trigger_ratio", 1.35f, 1f, 5f);
        evacuateShortageTrigger = number(supplyAi, "evacuate_shortage_trigger", 0.28f, 0f, 1f);
        evacuateTargetMaxRatio = number(supplyAi, "evacuate_target_max_ratio", 0.95f, 0f, 5f);
        evacuateMinImprovement = number(supplyAi, "evacuate_min_improvement", 0.18f, 0f, 5f);
        evacuateMaxPerProvince = number(supplyAi, "evacuate_max_per_province", 3, 0, 100);
        evacuateMaxPerCountry = number(supplyAi, "evacuate_max_per_country", 12, 0, 1000);
        assaultHardWidthMult = number(supplyAi, "assault_hard_width_mult", 1.85f, 1f, 5f);
        assaultSoftSupplyRatio = number(supplyAi, "assault_soft_supply_ratio", 1.15f, 0f, 5f);
        assaultHardSupplyRatio = number(supplyAi, "assault_hard_supply_ratio", 1.65f, 1f, 5f);
        assaultSupplyPenaltyWeight = number(supplyAi, "assault_supply_penalty_weight", 1.60f, 0f, 5f);
        recruitMaxCandidates = number(supplyAi, "recruit_max_candidates", 24, 1, 1000);
        recruitTargetRatio = number(supplyAi, "recruit_target_ratio", 0.90f, 0f, 5f);
        defaultDivisionTroops = number(supplyAi, "default_division_troops", 10000, 1, 1000000);
        retreatMinWeight = number(supplyAi, "retreat_min_weight", 0.05f, 0.001f, 1f);
        frontlineImportantMinDivs = Math.max(frontlineMinDivs, frontlineImportantMinDivs);
        assaultHardSupplyRatio = Math.max(assaultSoftSupplyRatio, assaultHardSupplyRatio);
        evacuateTargetMaxRatio = Math.min(evacuateTargetMaxRatio, Math.max(0.50f, evacuateTriggerRatio - 0.05f));
    }
}