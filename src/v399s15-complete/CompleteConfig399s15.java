package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;

public final class CompleteConfig399s15 {
    private CompleteConfig399s15() {}

    private static final String PATH = "UI/v399s15_complete/hoi4_complete_config.json";
    private static final String THEME_PATH = "UI/v399s15_complete/ui_theme_config.json";
    public static boolean ledgerEnhancedUi;
    public static boolean navalBadgeBrassFrame;
    public static final Color gunmetalSteel = new Color();
    public static final Color deepSteel = new Color();
    public static final Color matteBrass = new Color();
    public static final Color paleGold = new Color();
    public static final Color ivoryText = new Color();
    public static final Color victoryGreen = new Color();
    public static final Color alertRed = new Color();
    public static final Color controlAmber = new Color();
    public static final Color patrolIceBlue = new Color();
    private static boolean loaded;
    private static int retryDelay;

    public static boolean navalOverhaulEnabled;
    public static boolean shoreBombardmentEnabled;
    public static float shoreBombardmentMult;
    public static float shoreBombardmentCap;
    public static boolean subRaidingEnabled;
    public static float subRaidingMaxSupplyCut;
    public static float escortAswRecoveryWeight;
    public static boolean navalUiBadgesEnabled;
    public static boolean aiForceAndProdEnabled;
    public static boolean infArtyTemplateEnabled;
    public static boolean armorTemplateEnabled;
    public static int infArtyMinMilFactories;
    public static int armorTemplateMinMilFactories;
    public static boolean prodLinkageEnabled;
    public static float prodRifleReserveFloor;
    public static int prodMaxShiftPerTurn;

    static int productionShiftBudget(int milFactories) {
        int dynamic = (int) Math.max(1L, Math.min(5L, (milFactories * 3L + 99L) / 100L));
        return Math.max(prodMaxShiftPerTurn, dynamic);
    }

    public static boolean turnPerfEnabled;
    public static boolean fastGarrisonBfs;
    public static int peaceIdleGarrisonInterval;
    public static boolean turnFrontCacheEnabled;
    public static boolean enabled;
    public static boolean commanderTraitsEnabled;
    public static int traitUnlockBattles;
    public static float traitMaxTotalBonus;
    public static boolean warLedgerEnabled;
    public static int warLedgerMaxLogs;

    static {
        apply(null);
        applyTheme(null);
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
            applyTheme(null);
            return;
        }
        JsonValue root = read(PATH, true);
        if (root == null) root = read(PATH, false);
        apply(root);
        JsonValue theme = read(THEME_PATH, true);
        if (theme == null) theme = read(THEME_PATH, false);
        applyTheme(theme);
        loaded = retryDelay == 0;
    }

    private static void applyTheme(JsonValue theme) {
        ledgerEnhancedUi = flag(theme, "ledger_enhanced_ui", true);
        navalBadgeBrassFrame = flag(theme, "naval_badge_brass_frame", true);
        setColor(gunmetalSteel, theme, "gunmetal_steel", 0x131B24FF);
        setColor(deepSteel, theme, "deep_steel", 0x0D141CFF);
        setColor(matteBrass, theme, "matte_brass", 0xC8A860FF);
        setColor(paleGold, theme, "pale_gold", 0xE8C97AFF);
        setColor(ivoryText, theme, "ivory_text", 0xF3EAD2FF);
        setColor(victoryGreen, theme, "victory_green", 0x38C172FF);
        setColor(alertRed, theme, "alert_red", 0xD9483BFF);
        setColor(controlAmber, theme, "control_amber", 0xE5AC49FF);
        setColor(patrolIceBlue, theme, "patrol_ice_blue", 0x88D6EFFF);
    }

    private static void setColor(Color target, JsonValue theme, String key, int fallback) {
        JsonValue value = get(theme, key);
        int rgba = fallback;
        if (value != null && value.isString()) {
            String hex = value.asString();
            if (hex != null && (hex.length() == 7 || hex.length() == 9) && hex.charAt(0) == '#') {
                long parsed = 0;
                for (int i = 1; i < hex.length(); i++) {
                    int digit = Character.digit(hex.charAt(i), 16);
                    if (digit < 0) {
                        parsed = -1;
                        break;
                    }
                    parsed = (parsed << 4) | digit;
                }
                if (parsed != -1) rgba = hex.length() == 7 ? ((int) parsed << 8) | 255 : (int) parsed;
            }
        }
        target.set((rgba >>> 24) / 255f, ((rgba >>> 16) & 255) / 255f,
                ((rgba >>> 8) & 255) / 255f, (rgba & 255) / 255f);
    }

    private static JsonValue read(String path, boolean local) {
        String json;
        try {
            FileHandle file = local ? Gdx.files.local(path) : Gdx.files.internal(path);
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
            JsonValue version = get(root, "schema_version");
            if (THEME_PATH.equals(path) && version == null && root != null && root.isObject()) return root;
            return version != null && version.isLong() && version.asLong() == 1L ? root : null;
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
        JsonValue navalOverhaul = get(root, "naval_overhaul");
        navalOverhaulEnabled = flag(navalOverhaul, "enabled", true);
        shoreBombardmentEnabled = flag(navalOverhaul, "shore_bombardment_enabled", true);
        shoreBombardmentMult = number(navalOverhaul, "shore_bombardment_mult", 1.80f, 0.1f, 10f);
        shoreBombardmentCap = number(navalOverhaul, "shore_bombardment_cap", 0.25f, 0f, 1f);
        subRaidingEnabled = flag(navalOverhaul, "sub_raiding_enabled", true);
        subRaidingMaxSupplyCut = number(navalOverhaul, "sub_raiding_max_supply_cut", 0.50f, 0f, 1f);
        escortAswRecoveryWeight = number(navalOverhaul, "escort_asw_recovery_weight", 0.85f, 0f, 1f);
        navalUiBadgesEnabled = flag(navalOverhaul, "naval_ui_badges_enabled", true);

        JsonValue aiForceAndProd = get(root, "ai_force_and_prod");
        aiForceAndProdEnabled = flag(aiForceAndProd, "enabled", true);
        infArtyTemplateEnabled = flag(aiForceAndProd, "inf_arty_template_enabled", true);
        armorTemplateEnabled = flag(aiForceAndProd, "armor_template_enabled", true);
        infArtyMinMilFactories = number(aiForceAndProd, "inf_arty_min_mil_factories", 10, 0, 10000);
        armorTemplateMinMilFactories = number(aiForceAndProd, "armor_template_min_mil_factories", 18, 0, 10000);
        armorTemplateMinMilFactories = Math.max(infArtyMinMilFactories, armorTemplateMinMilFactories);
        prodLinkageEnabled = flag(aiForceAndProd, "prod_linkage_enabled", true);
        prodRifleReserveFloor = number(aiForceAndProd, "prod_rifle_reserve_floor", 0.35f, 0f, 1f);
        prodMaxShiftPerTurn = number(aiForceAndProd, "prod_max_shift_per_turn", 1, 1, 10000);

        JsonValue turnPerf = get(root, "turn_perf");
        turnPerfEnabled = flag(turnPerf, "enabled", true);
        fastGarrisonBfs = flag(turnPerf, "fast_garrison_bfs", true);
        peaceIdleGarrisonInterval = number(turnPerf, "peace_idle_garrison_interval", 3, 1, 30);
        turnFrontCacheEnabled = flag(turnPerf, "turn_front_cache_enabled", true);

        JsonValue commandersAndLedger = get(root, "commanders_and_ledger");
        enabled = flag(commandersAndLedger, "enabled", true);
        commanderTraitsEnabled = flag(commandersAndLedger, "commander_traits_enabled", true);
        traitUnlockBattles = number(commandersAndLedger, "trait_unlock_battles", 8, 1, 10000);
        traitMaxTotalBonus = number(commandersAndLedger, "trait_max_total_bonus", 0.06f, 0f, 1f);
        warLedgerEnabled = flag(commandersAndLedger, "war_ledger_enabled", true);
        warLedgerMaxLogs = number(commandersAndLedger, "war_ledger_max_logs", 24, 1, 1000);
    }
}
