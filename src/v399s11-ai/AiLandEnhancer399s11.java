package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AiLandEnhancer399s11 {
    private AiLandEnhancer399s11() {}

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    public static int attack(int civId, List army) {
        AiWarfareConfig399s11.ensureLoaded();
        if (AiWarfareConfig399s11.landEnabled && AiWarfareConfig399s11.evacuateBeforeAssault
                && army != null && !army.isEmpty() && !AiWarfareConfig399s11.isHumanCiv(civId)) {
            try {
                Set garrisons = AiGarrisons.assign(civId, army);
                HashSet<Long> guard = garrisons != null ? new HashSet<Long>(garrisons) : new HashSet<Long>();
                BattlePlans.evacuateAiEncircled(civId, army, guard);
            } catch (RuntimeException ignored) {
                // Continue with the regular assault.
            }
        }
        return AiAssault288.attack(civId, army);
    }

    public static double adjustTargetScore(int targetId, double baseScore, double defense) {
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.landEnabled || !finite(baseScore)) return baseScore;
        Province p = FrontlineRules.province(targetId);
        if (p == null) return baseScore;

        double score = baseScore;
        int defender = p.getCivID();
        long guards = sideTroops(p, defender);
        // The target constructor can normalize invalid defense to zero.
        boolean defended = guards > 0 || !finite(defense) || defense < 0.0 || defense > 1e-6;
        if (!defended) score += AiWarfareConfig399s11.emptyProvinceBonus;
        int supply = Math.max(0, p.getLevelOfSupply());
        if (supply > 0) score += AiWarfareConfig399s11.supplyHubBonus * Math.min(3, supply);
        int port = Math.max(0, p.getLevelOfPort());
        if (port > 0) score += AiWarfareConfig399s11.portHubBonus * Math.min(2, port);
        if (p.getIsCapital()) score += AiWarfareConfig399s11.landCapitalBonus;
        int fort = Math.max(0, p.getLevelOfFort());
        if (fort > 0 && defended) {
            score -= AiWarfareConfig399s11.highFortPenaltyPerLevel * Math.min(8, fort);
        }
        if (guards > 0 && CFG.game != null) {
            if (port == 0 && Hoi4LandBattle500.isProvinceEncircled(targetId, defender)) {
                score += 14.0;
            }
            if (finite(defense) && defense > 1e-6) {
                double ratio = adjacentForce(p, defender) / (double) guards;
                if (ratio >= 2.0) score += 6.0;
                else if (ratio >= 1.5) score += 3.0;
            }
        }
        if (AiWarfareConfig399s11.sealPocketBonus > 0.0 && CFG.game != null) {
            score += bestSeal(p, targetId);
        }
        return finite(score) ? score : baseScore;
    }

    private static boolean sameSide(int a, int b) {
        return a == b || (CFG.game != null && a > 0 && b > 0 && CFG.game.isAlly(a, b));
    }

    private static boolean friendlyLand(Province p, int civId) {
        return p != null && !p.getSeaProvince() && p.getWasteland() < 0
                && sameSide(civId, p.getCivID());
    }

    private static long sideTroops(Province p, int side) {
        if (side <= 0) return 0L;
        long troops = 0L;
        for (int a = 0; a < p.getArmySize(); a++) {
            if (sameSide(side, p.getCivID(a))) troops += Math.max(0, p.getArmy(a));
        }
        return troops;
    }

    // Ai318.prepare sets the country for this assault before target scoring.
    private static double adjacentForce(Province target, int defender) {
        int attacker = Ai318.current;
        if (attacker <= 0 || attacker >= CFG.game.getCivsSize() || defender <= 0
                || sameSide(attacker, defender) || !CFG.game.getCivsAtWar(attacker, defender)) return 0L;
        double strongest = 0.0;
        for (int i = 0; i < target.getNeighboringProvincesSize(); i++) {
            int from = target.getNeighboringProvinces(i);
            Province nb = FrontlineRules.province(from);
            if (!friendlyLand(nb, attacker)) continue;
            double troops = 0.0;
            for (int a = 0; a < nb.getArmySize(); a++) {
                int civ = nb.getCivID(a);
                if (sameSide(attacker, civ) && !sameSide(defender, civ)
                        && CFG.game.getCivsAtWar(civ, defender) && nb.getArmy(a) > 0) {
                    troops += nb.getArmy(a) * averageOrganization(civ, from);
                }
            }
            strongest = Math.max(strongest, troops);
        }
        return strongest;
    }

    private static double averageOrganization(int civ, int from) {
        DivisionModel$State state = DivisionRuntime.state(civ);
        if (state == null || state.divisions == null) return 0.0;
        double sum = 0.0;
        double totalMen = 0.0;
        for (Object row : DivisionModel.at(state, from)) {
            DivisionModel$Division d = (DivisionModel$Division) row;
            if (d == null || d.template == null || d.men <= 0) continue;
            double cap = Organization399s28.capacity(d);
            if (cap > 0.0 && finite(d.stability)) {
                sum += d.men * Math.max(0.0, Math.min(1.0, d.stability / cap));
            }
            totalMen += d.men;
        }
        return totalMen == 0.0 ? 0.0 : sum / totalMen;
    }

    private static double bestSeal(Province target, int targetId) {
        int enemyCiv = target.getCivID();
        if (enemyCiv <= 0) return 0.0;
        double bonus = AiWarfareConfig399s11.sealPocketBonus;
        if (bonus == 1.6f) bonus = 2.5;
        double best = 0.0;
        for (int i = 0; i < target.getNeighboringProvincesSize(); i++) {
            Province nb = FrontlineRules.province(target.getNeighboringProvinces(i));
            if (!friendlyLand(nb, enemyCiv) || sideTroops(nb, enemyCiv) == 0L) continue;
            int exits = 0;
            for (int j = 0; j < nb.getNeighboringProvincesSize(); j++) {
                int id = nb.getNeighboringProvinces(j);
                if (id == targetId) continue;
                if (friendlyLand(FrontlineRules.province(id), enemyCiv) && ++exits == 2) break;
            }
            if (exits == 0) return bonus;
            if (exits == 1) best = bonus * 0.5;
        }
        return best;
    }

    public static double bookedPenalty(double booked, double potentialWidth) {
        AiWarfareConfig399s11.ensureLoaded();
        double denom = Math.max(1.0, finite(potentialWidth) ? potentialWidth : 1.0);
        if (!finite(booked) || booked <= 0.0) return 0.0;
        double ratio = booked / denom;
        if (!AiWarfareConfig399s11.landEnabled) return ratio;
        double grace = AiWarfareConfig399s11.concentrationGraceRatio;
        double factor = AiWarfareConfig399s11.concentrationGraceFactor;
        if (ratio <= grace) return ratio * factor;
        return grace * factor + (ratio - grace);
    }

    public static double singleExitMultiplier(int civId, DivisionModel$Division div,
                                              int exitProvId, double defaultMult) {
        if (!finite(defaultMult)) return defaultMult;
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.landEnabled || AiWarfareConfig399s11.isHumanCiv(civId)) {
            return defaultMult;
        }
        if (defaultMult <= 1.6 || (div != null && !Organization399s28.attack(div, 30.0))) {
            return AiWarfareConfig399s11.singleExitWornMultiplier;
        }
        Province exitProv = FrontlineRules.province(exitProvId);
        double exitThreat = 0.0;
        if (exitProv != null) {
            try {
                exitThreat = AiEmergencyRetreat.threat(civId, exitProv);
            } catch (RuntimeException ignored) {
                // Fall back to the base multiplier.
            }
        }
        if (finite(exitThreat) && exitThreat > 1e-6) {
            return AiWarfareConfig399s11.singleExitDeterioratingMultiplier;
        }
        return AiWarfareConfig399s11.singleExitBaseMultiplier;
    }
}
