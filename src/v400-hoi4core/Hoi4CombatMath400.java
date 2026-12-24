package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.Hoi4Defines400.*;

public final class Hoi4CombatMath400 {
    private static boolean finite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    private Hoi4CombatMath400() {}

    private static double finiteNonNeg(double v) {
        return finite(v) && v > 0.0 ? v : 0.0;
    }

    private static double finiteClamp(double v, double lo, double hi) {
        return finite(v) ? Math.max(lo, Math.min(hi, v)) : lo;
    }

    public static double effectiveHits(double attack, double defenseOrBreakthrough) {
        double atk = finiteNonNeg(attack);
        double covered = Math.min(atk, finiteNonNeg(defenseOrBreakthrough));
        return covered * ((100.0 - BASE_CHANCE_TO_AVOID_HIT) / 100.0)
                + (atk - covered) * ((100.0 - CHANCE_TO_AVOID_HIT_AT_NO_DEF) / 100.0);
    }

    public static double hourlyOrgDamage(double hits, boolean attackerUnpierced,
                                         boolean defenderUnpierced) {
        return finiteNonNeg(hits) * LAND_COMBAT_ORG_DAMAGE_MODIFIER
                * (attackerUnpierced ? ARMOR_UNPIERCED_ORG_MULT : 1.0)
                * (defenderUnpierced ? ARMOR_UNPIERCED_TAKEN_MULT : 1.0);
    }

    public static double hourlyStrDamage(double hits, boolean defenderUnpierced) {
        return finiteNonNeg(hits) * LAND_COMBAT_STR_DAMAGE_MODIFIER
                * (defenderUnpierced ? ARMOR_UNPIERCED_TAKEN_MULT : 1.0);
    }

    // Entrenchment is in points, planning and excess width are fractions.
    public static double combatModifier(double entrenchment, double planning,
                                        boolean encircled, boolean river, boolean amphibious,
                                        double overWidthRatio, double supplyRatio) {
        double width = Math.max(COMBAT_OVER_WIDTH_PENALTY_MAX,
                finiteNonNeg(overWidthRatio) * COMBAT_OVER_WIDTH_PENALTY);
        double modifier = 1.0 + finiteNonNeg(entrenchment) * DIG_IN_FACTOR + finiteNonNeg(planning) + width
                + (encircled ? ENCIRCLED_PENALTY : 0.0)
                + (river ? RIVER_CROSSING_PENALTY : 0.0)
                + (amphibious ? AMPHIBIOUS_LANDING_PENALTY : 0.0);
        double supply = finiteClamp(supplyRatio, 0.0, 1.0);
        return finiteClamp(modifier * supply, 0.10, 3.0);
    }

    // Signed change for one hour. Combat takes precedence over movement.
    public static double hourlyOrgRecovery(double maxOrg, double currentOrg, double supplyRatio,
                                           boolean frontlineThreatened, boolean moving,
                                           boolean inCombat) {
        if (inCombat) return 0.0;
        if (moving) return Math.max(-finiteNonNeg(currentOrg), HOURLY_ORG_MOVEMENT_IMPACT);
        double supply = finiteClamp(supplyRatio, 0.0, 1.0);
        double morale = 1.0 + (1.0 - supply) * OUT_OF_SUPPLY_MORALE;
        double rate = frontlineThreatened ? ORG_RECOVERY_FRONTLINE_MULT : ORG_RECOVERY_REAR_MULT;
        return Math.min(Math.max(0.0, finiteNonNeg(maxOrg) - finiteNonNeg(currentOrg)),
                ORG_RECOVERY_BASE_HOURLY * rate * supply * morale);
    }

    public static double hoursPerSecond(int speed) {
        return SPEED_HOURS_PER_SEC[Math.max(1, Math.min(5, speed)) - 1];
    }

    // Towns, plains and unknown tags share the plains profile.
    public static double terrainBaseWidth(String tag) {
        if ("森林".equals(tag)) return WIDTH_FOREST;
        if ("丛林".equals(tag)) return WIDTH_JUNGLE;
        if ("丘陵".equals(tag)) return WIDTH_HILLS;
        if ("山地".equals(tag)) return WIDTH_MOUNTAIN;
        if ("citi".equals(tag)) return WIDTH_URBAN;
        if ("沙漠".equals(tag)) return WIDTH_DESERT;
        if ("沼泽".equals(tag)) return WIDTH_MARSH;
        if ("港口".equals(tag)) return WIDTH_PORT;
        if ("河流".equals(tag)) return WIDTH_RIVER;
        if ("荒芜之地".equals(tag)) return WIDTH_WASTELAND;
        return WIDTH_PLAINS;
    }

    public static double terrainAttackMult(String tag) {
        if ("森林".equals(tag)) return ATTACK_FOREST;
        if ("丛林".equals(tag)) return ATTACK_JUNGLE;
        if ("丘陵".equals(tag)) return ATTACK_HILLS;
        if ("山地".equals(tag)) return ATTACK_MOUNTAIN;
        if ("citi".equals(tag)) return ATTACK_URBAN;
        if ("沙漠".equals(tag)) return ATTACK_DESERT;
        if ("沼泽".equals(tag)) return ATTACK_MARSH;
        if ("港口".equals(tag)) return ATTACK_PORT;
        if ("河流".equals(tag)) return ATTACK_RIVER;
        if ("荒芜之地".equals(tag)) return ATTACK_WASTELAND;
        return ATTACK_PLAINS;
    }

    public static double terrainDefenseMult(String tag) {
        if ("森林".equals(tag)) return DEFENSE_FOREST;
        if ("丛林".equals(tag)) return DEFENSE_JUNGLE;
        if ("丘陵".equals(tag)) return DEFENSE_HILLS;
        if ("山地".equals(tag)) return DEFENSE_MOUNTAIN;
        if ("citi".equals(tag)) return DEFENSE_URBAN;
        if ("沙漠".equals(tag)) return DEFENSE_DESERT;
        if ("沼泽".equals(tag)) return DEFENSE_MARSH;
        if ("港口".equals(tag)) return DEFENSE_PORT;
        if ("河流".equals(tag)) return DEFENSE_RIVER;
        if ("荒芜之地".equals(tag)) return DEFENSE_WASTELAND;
        return DEFENSE_PLAINS;
    }

    public static double effectiveCombatWidth(double baseTerrainWidth, int attackDirections) {
        int extra = Math.max(1, Math.min(6, attackDirections)) - 1;
        double width = finiteNonNeg(baseTerrainWidth) * (1.0 + FLANK_WIDTH_STEP * extra);
        return finite(width) ? width : Double.MAX_VALUE;
    }

    public static double overwidthMultiplier(double usedWidth, double combatWidth) {
        double width = finiteNonNeg(combatWidth);
        if (width == 0.0) return 1.0;
        double excess = finiteNonNeg(usedWidth) / width - 1.0;
        return 1.0 - Math.min(MAX_OVERWIDTH_PENALTY, Math.max(0.0, excess));
    }

    public static double fortAttackMultiplier(int fortLevel, int attackDirections) {
        int extra = Math.min(MAX_FLANK_FORT_REDUCTION, Math.max(1, attackDirections) - 1);
        int level = Math.max(0, Math.max(0, fortLevel) - extra);
        return 1.0 - Math.min(MAX_FORT_PENALTY, level * FORT_PENALTY_PER_LEVEL);
    }

    public static double riverAttackMultiplier(boolean minorRiver, boolean majorRiver) {
        if (majorRiver) return 1.0 - RIVER_MAJOR_PENALTY;
        return minorRiver ? 1.0 - RIVER_MINOR_PENALTY : 1.0;
    }

    public static double hourlyArmorOrgMultiplier(double attackerArmor, double defenderPiercing,
                                                   double defenderArmor, double attackerPiercing) {
        double pressure = finiteNonNeg(attackerArmor) > finiteNonNeg(defenderPiercing)
                ? ARMOR_ORG_PRESSURE_HOI4 : 1.0;
        return pressure * hourlyArmorStrMultiplier(defenderArmor, attackerPiercing);
    }

    public static double hourlyArmorStrMultiplier(double defenderArmor, double attackerPiercing) {
        return finiteNonNeg(defenderArmor) > finiteNonNeg(attackerPiercing)
                ? ARMOR_UNPIERCED_TAKEN_MULT : 1.0;
    }

    private static double supplyMultiplier(double supplyRatio) {
        return finiteClamp(supplyRatio, MIN_SUPPLY_MULT, 1.0);
    }

    public static double computeTotalAttackMod(String terrainTag, int fortLevel, int attackDirs,
                                                boolean minorRiver, boolean majorRiver, boolean isNight,
                                                boolean encircled, double planningBonus,
                                                double supplyRatio, double usedWidth) {
        double width = effectiveCombatWidth(terrainBaseWidth(terrainTag), attackDirs);
        double mod = terrainAttackMult(terrainTag)
                * fortAttackMultiplier(fortLevel, attackDirs)
                * riverAttackMultiplier(minorRiver, majorRiver)
                * (isNight ? NIGHT_ATTACK_MULT : 1.0)
                * (encircled ? ENCIRCLEMENT_MULT : 1.0)
                * (1.0 + finiteClamp(planningBonus, 0.0, MAX_PLANNING_BONUS))
                * supplyMultiplier(supplyRatio) * overwidthMultiplier(usedWidth, width);
        return finiteClamp(mod, MIN_TOTAL_MOD, MAX_TOTAL_MOD);
    }

    public static double computeTotalDefenseMod(String terrainTag, boolean encircled,
                                                 double entrenchmentPoints, double supplyRatio,
                                                 double usedWidth, double baseWidth) {
        double width = finiteNonNeg(baseWidth);
        if (width == 0.0) width = terrainBaseWidth(terrainTag);
        double points = finiteClamp(entrenchmentPoints, 0.0, MAX_ENTRENCH_POINTS);
        double mod = terrainDefenseMult(terrainTag) * (encircled ? ENCIRCLEMENT_MULT : 1.0)
                * (1.0 + points * ENTRENCH_PER_POINT)
                * supplyMultiplier(supplyRatio) * overwidthMultiplier(usedWidth, width);
        return finiteClamp(mod, MIN_TOTAL_MOD, MAX_TOTAL_MOD);
    }

    public static double hourlyReinforceChance(double baseRate, double radioBonus, double supplyRatio) {
        double supply = supplyMultiplier(supplyRatio);
        double rate = finiteNonNeg(baseRate) * supply + finiteNonNeg(radioBonus) * supply;
        return Math.min(MAX_REINFORCE_RATE_HOURLY, rate);
    }

    public static double clampHourlyStrLoss(double rawLoss, double currentStr, double maxStr) {
        return Math.min(finiteNonNeg(rawLoss), Math.min(finiteNonNeg(currentStr),
                finiteNonNeg(maxStr) * MAX_HOURLY_STR_LOSS_RATIO));
    }

    public static double clampHourlyOrgLoss(double rawLoss, double currentOrg, double orgCap) {
        return Math.min(finiteNonNeg(rawLoss), Math.min(finiteNonNeg(currentOrg),
                finiteNonNeg(orgCap) * MAX_HOURLY_ORG_LOSS_RATIO));
    }
}
