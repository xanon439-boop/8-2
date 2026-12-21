package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.Hoi4Defines400.*;

public final class Hoi4CombatMath400 {
    private Hoi4CombatMath400() {}

    public static double effectiveHits(double attack, double defenseOrBreakthrough) {
        double atk = Math.max(0.0, attack);
        double covered = Math.min(atk, Math.max(0.0, defenseOrBreakthrough));
        return covered * ((100.0 - BASE_CHANCE_TO_AVOID_HIT) / 100.0)
                + (atk - covered) * ((100.0 - CHANCE_TO_AVOID_HIT_AT_NO_DEF) / 100.0);
    }

    public static double hourlyOrgDamage(double hits, boolean attackerUnpierced,
                                         boolean defenderUnpierced) {
        return hits * LAND_COMBAT_ORG_DAMAGE_MODIFIER
                * (attackerUnpierced ? ARMOR_UNPIERCED_ORG_MULT : 1.0)
                * (defenderUnpierced ? ARMOR_UNPIERCED_TAKEN_MULT : 1.0);
    }

    public static double hourlyStrDamage(double hits, boolean defenderUnpierced) {
        return hits * LAND_COMBAT_STR_DAMAGE_MODIFIER
                * (defenderUnpierced ? ARMOR_UNPIERCED_TAKEN_MULT : 1.0);
    }

    // Entrenchment is in points, planning and excess width are fractions.
    public static double combatModifier(double entrenchment, double planning,
                                        boolean encircled, boolean river, boolean amphibious,
                                        double overWidthRatio, double supplyRatio) {
        double width = Math.max(COMBAT_OVER_WIDTH_PENALTY_MAX,
                Math.max(0.0, overWidthRatio) * COMBAT_OVER_WIDTH_PENALTY);
        double modifier = 1.0 + entrenchment * DIG_IN_FACTOR + planning + width
                + (encircled ? ENCIRCLED_PENALTY : 0.0)
                + (river ? RIVER_CROSSING_PENALTY : 0.0)
                + (amphibious ? AMPHIBIOUS_LANDING_PENALTY : 0.0);
        double supply = Math.max(0.0, Math.min(1.0, supplyRatio));
        return Math.max(0.10, Math.min(3.0, modifier * supply));
    }

    // Signed change for one hour. Combat takes precedence over movement.
    public static double hourlyOrgRecovery(double maxOrg, double currentOrg, double supplyRatio,
                                           boolean frontlineThreatened, boolean moving,
                                           boolean inCombat) {
        if (inCombat) return 0.0;
        if (moving) return Math.max(-Math.max(0.0, currentOrg), HOURLY_ORG_MOVEMENT_IMPACT);
        double supply = Math.max(0.0, Math.min(1.0, supplyRatio));
        double morale = 1.0 + (1.0 - supply) * OUT_OF_SUPPLY_MORALE;
        double rate = frontlineThreatened ? ORG_RECOVERY_FRONTLINE_MULT : ORG_RECOVERY_REAR_MULT;
        return Math.min(Math.max(0.0, maxOrg - currentOrg),
                ORG_RECOVERY_BASE_HOURLY * rate * supply * morale);
    }

    public static double hoursPerSecond(int speed) {
        return SPEED_HOURS_PER_SEC[Math.max(1, Math.min(5, speed)) - 1];
    }
}
