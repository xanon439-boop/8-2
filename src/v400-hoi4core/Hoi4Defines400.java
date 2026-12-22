package age.of.civilizations2.jakowski.lukasz;

public final class Hoi4Defines400 {
    private Hoi4Defines400() {}

    public static final double BASE_CHANCE_TO_AVOID_HIT = 90.0;
    public static final double CHANCE_TO_AVOID_HIT_AT_NO_DEF = 60.0;
    public static final double LAND_COMBAT_STR_DAMAGE_MODIFIER = 0.06;
    public static final double LAND_COMBAT_ORG_DAMAGE_MODIFIER = 0.053;
    public static final double ARMOR_UNPIERCED_ORG_MULT = 1.5;
    public static final double ARMOR_UNPIERCED_TAKEN_MULT = 0.5;
    public static final double REINFORCE_CHANCE_HOURLY = 0.02;
    public static final double COMBAT_OVER_WIDTH_PENALTY = -1.0;
    public static final double COMBAT_OVER_WIDTH_PENALTY_MAX = -0.45;

    public static final double HOURLY_ORG_MOVEMENT_IMPACT = -0.2;
    public static final double ORG_LOSS_FACTOR_ON_CONQUER = 0.2;
    public static final double DIG_IN_FACTOR = 0.02;
    public static final double PLANNING_GAIN_DAILY = 0.02;
    public static final double PLANNING_DECAY_DAILY = 0.01;
    public static final double SUPPLY_GRACE_HOURS = 72.0;
    public static final double OUT_OF_SUPPLY_ATTRITION = 0.2;
    public static final double OUT_OF_SUPPLY_SPEED = -0.8;
    public static final double OUT_OF_SUPPLY_MORALE = -0.2;
    public static final double COMBAT_MOVEMENT_SPEED = 0.33;

    public static final double BASE_FACTORY_SPEED = 4.0;
    public static final double BASE_FACTORY_SPEED_MIL = 3.5;
    public static final double BASE_FACTORY_SPEED_NAV = 2.0;
    public static final double BASE_STABILITY_WAR_FACTOR = -0.2;
    public static final double BASE_SURRENDER_LIMIT = 0.8;
    public static final double ENCIRCLED_PENALTY = -0.3;
    public static final double RIVER_CROSSING_PENALTY = -0.3;
    public static final double AMPHIBIOUS_LANDING_PENALTY = -0.5;

    public static final double ORG_RECOVERY_REAR_MULT = 4.0;
    public static final double ORG_RECOVERY_FRONTLINE_MULT = 2.0;
    public static final double ORG_RECOVERY_BASE_HOURLY = 0.04;

    public static final double[] SPEED_HOURS_PER_SEC = { 1.0, 2.0, 4.0, 8.0, 20.0 };
    public static final long FRAME_BUDGET_NANOS = 4_000_000L;

    public static final double ARMOR_ORG_PRESSURE_HOI4 = 1.40;
    public static final double FLANK_WIDTH_STEP = 0.35;
    public static final double MAX_OVERWIDTH_PENALTY = -COMBAT_OVER_WIDTH_PENALTY_MAX;
    public static final int MAX_FLANK_FORT_REDUCTION = 3;
    public static final double MIN_PROVINCE_ATTACK_MULT = 0.22;
    public static final double FORT_PENALTY_PER_LEVEL = 0.15;
    public static final double MAX_FORT_PENALTY = 0.75;
    public static final double RIVER_MINOR_PENALTY = 0.30;
    public static final double RIVER_MAJOR_PENALTY = 0.60;
    public static final double NIGHT_ATTACK_MULT = 0.50;
    public static final double ENCIRCLEMENT_MULT = 0.70;
    public static final double MIN_SUPPLY_MULT = 0.25;
    public static final double MIN_TOTAL_MOD = 0.10;
    public static final double MAX_TOTAL_MOD = 3.00;
    public static final double MAX_PLANNING_BONUS = 0.30;
    public static final double ENTRENCH_PER_POINT = 0.02;
    public static final double MAX_ENTRENCH_POINTS = 20.0;
    public static final double BASE_REINFORCE_RATE_HOURLY = 0.02;
    public static final double MAX_REINFORCE_RATE_HOURLY = 0.25;
    public static final double MAX_HOURLY_STR_LOSS_RATIO = 0.05;
    public static final double MAX_HOURLY_ORG_LOSS_RATIO = 0.15;

    // Attack uses 1 + frontlineAttack from scripts/v399s34/terrain.py.
    // That table has no separate defense modifier.
    public static final double WIDTH_PLAINS = 80.0;
    public static final double WIDTH_FOREST = 84.0;
    public static final double WIDTH_JUNGLE = 84.0;
    public static final double WIDTH_HILLS = 80.0;
    public static final double WIDTH_MOUNTAIN = 75.0;
    public static final double WIDTH_URBAN = 96.0;
    public static final double WIDTH_DESERT = 90.0;
    public static final double WIDTH_MARSH = 78.0;
    public static final double WIDTH_PORT = 80.0;
    public static final double WIDTH_RIVER = 80.0;
    public static final double WIDTH_WASTELAND = 75.0;

    public static final double ATTACK_PLAINS = 1.00;
    public static final double ATTACK_FOREST = 0.85;
    public static final double ATTACK_JUNGLE = 0.70;
    public static final double ATTACK_HILLS = 0.75;
    public static final double ATTACK_MOUNTAIN = 0.50;
    public static final double ATTACK_URBAN = 0.70;
    public static final double ATTACK_DESERT = 1.00;
    public static final double ATTACK_MARSH = 0.60;
    public static final double ATTACK_PORT = 0.70;
    public static final double ATTACK_RIVER = 0.70;
    public static final double ATTACK_WASTELAND = 0.50;

    public static final double DEFENSE_PLAINS = 1.00;
    public static final double DEFENSE_FOREST = 1.00;
    public static final double DEFENSE_JUNGLE = 1.00;
    public static final double DEFENSE_HILLS = 1.00;
    public static final double DEFENSE_MOUNTAIN = 1.00;
    public static final double DEFENSE_URBAN = 1.00;
    public static final double DEFENSE_DESERT = 1.00;
    public static final double DEFENSE_MARSH = 1.00;
    public static final double DEFENSE_PORT = 1.00;
    public static final double DEFENSE_RIVER = 1.00;
    public static final double DEFENSE_WASTELAND = 1.00;
}
