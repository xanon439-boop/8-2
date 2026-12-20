package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/** One front's expected exchange. No RNG, persistent state or hourly simulation. */
public final class LandExchange399s26 {
    // HOI4 Wiki, Land battle (damage dealing) and Land units (armor/piercing).
    // Daily398t splits one three-day result and adjusts for changing fronts.
    private static final double HOURS = 72.0;
    private static final double HP_PER_HIT = 1.5 * 0.06;
    private static final double ORG_PER_PIP = 0.053;
    // Local balance for the larger organization pools and existing 0.60/0.45
    // settlement factors. The latter remain in resolve, outside these estimates.
    private static final double ORG_SCALE = 2.5;
    private static final double LOSS_SCALE = 4.0;
    private static final double MAX_PRESSURE = 55.0;

    private double men, fullMen, hp, soft, hard, block, hardness, armor, piercing;
    private int divisions;
    private double pressure;
    private int casualties;

    private static boolean formed(List forces) {
        if (forces == null || forces.isEmpty()) return false;
        for (int i = 0; i < forces.size(); i++) {
            DivisionCombat$Force f = (DivisionCombat$Force) forces.get(i);
            if (f == null || f.d == null || f.d.men <= 0 || f.d.template == null
                    || ArmyStats399s26.legacy(f.d.template)) return false;
        }
        return true;
    }

    public static boolean enabled(List a, List d, int target) {
        return formed(a) && formed(d) && LandBalance399s20.ordinary(a, target);
    }

    // Ai318.prepare caps the strategic comparison at 3. When one post can
    // cover several sectors, favor surplus above that cap to leave room for
    // a pin. The original ratio still governs commitment and detachment.
    public static double mainScore(double ratio, int sectors) {
        return sectors > 1 && ratio > 3.0 ? ratio + 3.0 * (ratio - 3.0) : ratio;
    }

    private LandExchange399s26(List forces, boolean attack, double perMan,
                               int width, ArmyStats399s26 stats) {
        double nominal = 0.0;
        double used = 0.0;
        divisions = forces.size();
        for (int i = 0; i < divisions; i++) {
            DivisionModel$Division d = ((DivisionCombat$Force) forces.get(i)).d;
            stats.read(d);
            double w = CombatWidth.unit(d);
            used += w;
            men += d.men;
            fullMen += d.maximum();
            hp += stats.hp;
            soft += stats.soft;
            hard += stats.hard;
            block += attack ? stats.breakthrough : stats.defense;
            hardness += w * stats.hardness;
            armor += w * stats.armor;
            piercing += w * stats.piercing;
            nominal += stats.loaded(attack);
        }
        if (used > 0.0) {
            hardness /= used;
            armor /= used;
            piercing /= used;
        }
        // Recover the game's existing readiness, terrain, fuel, supply, training,
        // commander and other modifiers without applying loaded power twice.
        double environment = nominal > 0.0 ? perMan * men / nominal : 0.0;
        if (!(environment >= 0.0)) environment = 0.0;
        double factor = Math.min(8.0, environment) * widthFactor(used, width, attack);
        soft *= factor;
        hard *= factor;
        block *= factor;
    }

    // The native width helpers already account for over-width engagement.
    static double widthFactor(double used, int width, boolean attack) {
        double factor = CombatWidth.engagement(used, width);
        return attack ? factor * CombatWidth.attackFactor(used, width) : factor;
    }

    static double hits(double attacks, double defenses) {
        double fire = Math.max(0.0, attacks);
        double blocked = Math.min(fire, Math.max(0.0, defenses));
        return (0.10 * blocked + 0.40 * (fire - blocked)) / 10.0;
    }

    // Incoming damage multiplier, shared with the battle preview.
    static double protection(double armor, double piercing) {
        return piercing < armor ? 0.5 : 1.0;
    }

    static double orgDie(double firingArmor, double targetPiercing) {
        return firingArmor > targetPiercing ? 3.5 : 2.5;
    }

    private void receive(LandExchange399s26 enemy, float hours) {
        double window = hours / HOURS;
        double fire = enemy.soft * (1.0 - hardness) + enemy.hard * hardness;
        double landed = hours * hits(fire, block) * protection(armor, enemy.piercing);
        double die = orgDie(enemy.armor, piercing);
        pressure = Math.min(MAX_PRESSURE * window, landed * die * ORG_PER_PIP * ORG_SCALE / divisions);
        double hpLoss = landed * HP_PER_HIT;
        double loss = hpLoss * 0.70 * LOSS_SCALE * fullMen / Math.max(1.0, hp);
        casualties = (int) Math.min(Math.min(men, Math.floor(men * 0.10 * window)), Math.round(loss));
    }

    public static DivisionCombat$CombatEstimate estimate(List a, List d, int target,
                                                        double offense, double defense, int width) {
        return estimate(a, d, target, offense, defense, width, 72f);
    }

    public static DivisionCombat$CombatEstimate estimate(List a, List d, int target,
                                                        double offense, double defense, int width,
                                                        float hours) {
        if (!(hours >= 0f) || Float.isInfinite(hours) || !enabled(a, d, target)) return null;
        ArmyStats399s26 stats = new ArmyStats399s26();
        LandExchange399s26 left = new LandExchange399s26(a, true, offense, width, stats);
        // The attacker's crossing modifier is already part of offense.
        double river = RiverCombat397j.defenseMultiplierForAttackers(a, target);
        LandExchange399s26 right = new LandExchange399s26(d, false, defense * river, width, stats);
        left.receive(right, hours);
        right.receive(left, hours);
        DivisionCombat$CombatEstimate e = new DivisionCombat$CombatEstimate();
        e.aLoss = left.casualties;
        e.dLoss = right.casualties;
        e.aPressure = left.pressure;
        e.dPressure = right.pressure;
        // Two exhausted, completely unequipped fronts still fatigue in contact.
        if (e.aPressure == 0.0 && e.dPressure == 0.0) e.aPressure = e.dPressure = hours / HOURS;
        return e;
    }

    public static int loss(DivisionModel$Division d, int count, double piercing,
                           double roughness, double screen) {
        // -2 is private to the two daily hit records of an already-resolved
        // exchange. All other callers retain the original armor calculation.
        if (piercing != -2.0) return DivisionModel.battleLoss(d, count, piercing, roughness, screen);
        return DivisionModel.casualty(d, Math.min(count, d.men / 5));
    }
}
