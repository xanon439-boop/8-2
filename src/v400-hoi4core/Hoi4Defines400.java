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
    public static final double COMBAT_OVER_WIDTH_PENALTY_MAX = -0.33;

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
}
