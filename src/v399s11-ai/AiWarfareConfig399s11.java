package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

public final class AiWarfareConfig399s11 {
    private AiWarfareConfig399s11() {}

    private static final String PATH = "UI/v399s11_ai/ai_warfare_config.json";
    private static boolean loaded;
    private static int retryDelay;

    public static boolean navalEnabled;
    public static boolean allowUncontestedSeaLanding;
    public static boolean uncontestedSeaForAiOnly;
    public static float minLandingControl;
    public static float singleDivOdds;
    public static float multiDivOdds;
    public static int emptyBeachBonus;
    public static int portWeight;
    public static int supplyWeight;
    public static int navalCapitalBonus;
    public static int neighborBonus;
    public static int distancePenalty;
    public static int defensePenalty;
    public static int fortPenalty;
    public static int baseMaxPlans;
    public static int extraMaxPlans;
    public static int transportsPerExtraPlan;
    public static float landingEscortScoreBonus;
    public static int maxEscortSortiesPerTurn;

    public static boolean landEnabled;
    public static boolean evacuateBeforeAssault;
    public static float emptyProvinceBonus;
    public static float supplyHubBonus;
    public static float portHubBonus;
    public static float landCapitalBonus;
    public static float sealPocketBonus;
    public static float highFortPenaltyPerLevel;
    public static float concentrationGraceRatio;
    public static float concentrationGraceFactor;
    public static float singleExitBaseMultiplier;
    public static float singleExitDeterioratingMultiplier;
    public static float singleExitWornMultiplier;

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
        JsonValue naval = get(root, "naval");
        navalEnabled = flag(naval, "enabled", true);
        allowUncontestedSeaLanding = flag(naval, "allow_uncontested_sea_landing", true);
        uncontestedSeaForAiOnly = flag(naval, "uncontested_sea_for_ai_only", true);
        minLandingControl = number(naval, "min_landing_control", 0.45f, 0.10f, 0.90f);
        singleDivOdds = number(naval, "single_div_odds", 2.2f, 0.5f, 20f);
        multiDivOdds = number(naval, "multi_div_odds", 1.45f, 0.5f, 20f);
        emptyBeachBonus = number(naval, "empty_beach_bonus", 280, 0, 10000);
        portWeight = number(naval, "port_weight", 260, 0, 10000);
        supplyWeight = number(naval, "supply_weight", 240, 0, 10000);
        navalCapitalBonus = number(naval, "capital_bonus", 480, 0, 10000);
        neighborBonus = number(naval, "neighbor_bonus", 40, 0, 10000);
        distancePenalty = number(naval, "distance_penalty", 12, 0, 10000);
        defensePenalty = number(naval, "defense_penalty", 220, 0, 10000);
        fortPenalty = number(naval, "fort_penalty", 80, 0, 10000);
        baseMaxPlans = number(naval, "base_max_plans", 3, 1, 32);
        extraMaxPlans = number(naval, "extra_max_plans", 4, 0, 32);
        transportsPerExtraPlan = number(naval, "transports_per_extra_plan", 40, 1, 10000);
        landingEscortScoreBonus = number(naval, "landing_escort_score_bonus", 6.5f, 0f, 100f);
        maxEscortSortiesPerTurn = number(naval, "max_escort_sorties_per_turn", 2, 1, 6);

        JsonValue land = get(root, "land");
        landEnabled = flag(land, "enabled", true);
        evacuateBeforeAssault = flag(land, "evacuate_before_assault", true);
        emptyProvinceBonus = number(land, "empty_province_bonus", 1.8f, 0f, 100f);
        supplyHubBonus = number(land, "supply_hub_bonus", 0.7f, 0f, 100f);
        portHubBonus = number(land, "port_hub_bonus", 0.45f, 0f, 100f);
        landCapitalBonus = number(land, "capital_bonus", 2.2f, 0f, 100f);
        sealPocketBonus = number(land, "seal_pocket_bonus", 1.6f, 0f, 100f);
        highFortPenaltyPerLevel = number(land, "high_fort_penalty_per_level", 0.55f, 0f, 100f);
        concentrationGraceRatio = number(land, "concentration_grace_ratio", 0.65f, 0f, 1f);
        concentrationGraceFactor = number(land, "concentration_grace_factor", 0.15f, 0f, 1f);
        singleExitBaseMultiplier = number(land, "single_exit_base_multiplier", 2.05f, 0.5f, 20f);
        singleExitDeterioratingMultiplier = number(land, "single_exit_deteriorating_multiplier", 1.55f, 0.5f, 20f);
        singleExitWornMultiplier = number(land, "single_exit_worn_multiplier", 1.35f, 0.5f, 20f);
    }

    public static boolean isHumanCiv(int civId) {
        return CFG.game != null && civId > 0 && civId < CFG.game.getCivsSize()
                && CFG.game.getCiv(civId) != null && CFG.game.getCiv(civId).getControlledByPlayer();
    }

    public static boolean allowUncontestedSea(int civId) {
        ensureLoaded();
        return navalEnabled && allowUncontestedSeaLanding
                && (!uncontestedSeaForAiOnly || !isHumanCiv(civId));
    }
}