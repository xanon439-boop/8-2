package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Read-only front estimates and hourly combat on detached division snapshots. */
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

    private final List<UnitState> units = new ArrayList<>();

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
                               BattleState state, ArmyStats399s26 stats) {
        List<UnitState> front = attack ? state.attackFront : state.defenseFront;
        List<UnitState> reserve = attack ? state.attackReserve : state.defenseReserve;
        double nominal = 0, men = 0, used = 0;
        for (int i = 0; i < forces.size(); i++) {
            DivisionModel$Division src = ((DivisionCombat$Force) forces.get(i)).d;
            // Equipment synchronization may migrate a legacy inventory.
            DivisionModel$Division d = new DivisionModel$Division();
            d.template = src.template.copy();
            d.men = src.men;
            d.gear = src.gear;
            d.equipment = src.equipment == null ? null : src.equipment.clone();
            d.equipmentMark = src.equipmentMark;
            d.armorScale229 = src.armorScale229;
            d.rifles350 = src.rifles350 == null ? null : src.rifles350.clone();
            stats.read(d);
            UnitState u = new UnitState();
            u.id = src.id;
            u.men = d.men;
            u.fullMen = d.maximum();
            u.org = src.stability;
            u.width = CombatWidth.unit(d);
            u.hp = stats.hp;
            u.soft = stats.soft;
            u.hard = stats.hard;
            u.breakthrough = stats.breakthrough;
            u.defense = stats.defense;
            u.hardness = stats.hardness;
            u.armor = stats.armor;
            u.piercing = stats.piercing;
            units.add(u);
            men += u.men;
            nominal += stats.loaded(attack);
            if (!u.active()) continue;
            if (front.isEmpty() || used + u.width <= state.width) {
                front.add(u);
                used += u.width;
            } else reserve.add(u);
        }
        double environment = nominal > 0 ? perMan * men / nominal : 0;
        for (UnitState u : units) u.environment = environment >= 0 ? environment : 0;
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
        return piercing < armor ? 0.7 : 1.0;
    }

    static double orgDie(double firingArmor, double targetPiercing) {
        return firingArmor > targetPiercing ? 3.0 : 2.5;
    }

    static double orgMultiplier(double armor, double piercing) {
        return orgDie(armor, piercing) / 2.5;
    }

    static final class UnitState {
        long id; // Stable and unique within the side.
        int men, fullMen;
        double width, hp, soft, hard, breakthrough, defense, hardness, armor, piercing;
        double environment = 1.0;
        double org, remainingDefense, casualtyRemainder;
        private double factor, pendingLoss, pendingOrg;

        boolean active() {
            return men > 0 && org > 0.0 && width > 0.0;
        }
    }

    static final class BattleState {
        long battleId;
        int width, settledHours;
        double fraction = 1.0;
        final List<UnitState> attackFront = new ArrayList<>();
        final List<UnitState> defenseFront = new ArrayList<>();
        final List<UnitState> attackReserve = new ArrayList<>();
        final List<UnitState> defenseReserve = new ArrayList<>();
    }

    static final class HourResult {
        final Map<UnitState, Integer> casualties = new LinkedHashMap<>();
        final Map<UnitState, Double> orgLoss = new LinkedHashMap<>();
        final List<UnitState> reinforced = new ArrayList<>();
        final List<UnitState> exited = new ArrayList<>();
    }

    private static double prepare(List<UnitState> front, int width, boolean attack) {
        double used = 0;
        for (UnitState u : front) if (u.active()) used += u.width;
        double scale = used > 0 ? widthFactor(used, width, attack) : 0;
        for (UnitState u : front) {
            u.pendingLoss = u.pendingOrg = 0;
            u.factor = scale * Math.max(0, Math.min(8, u.environment));
            u.remainingDefense = Math.max(0, (attack ? u.breakthrough : u.defense) * u.factor);
        }
        return used;
    }

    // Separate deterministic streams for each side and action.
    private static double roll(long seed, long id, int stream) {
        long z = seed + id * 0x9e3779b97f4a7c15L + stream * 0xd1342543de82ef95L;
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return ((z ^ (z >>> 31)) >>> 11) * 0x1.0p-53;
    }

    private static void fire(List<UnitState> front, List<UnitState> enemies,
                             double enemyWidth, long seed, int stream) {
        if (enemyWidth <= 0) return;
        for (UnitState u : front) {
            if (!u.active()) continue;
            double pick = roll(seed, u.id, stream) * enemyWidth;
            for (UnitState target : enemies) {
                if (!target.active()) continue;
                pick -= target.width;
                if (pick >= 0) continue;
                double shots = Math.max(0, u.factor * (u.soft * (1 - target.hardness)
                        + u.hard * target.hardness));
                double landed = hits(shots, target.remainingDefense)
                        * protection(target.armor, u.piercing);
                target.remainingDefense = Math.max(0, target.remainingDefense - shots);
                target.pendingOrg += landed * orgDie(u.armor, target.piercing)
                        * ORG_PER_PIP * ORG_SCALE;
                target.pendingLoss += landed * HP_PER_HIT * 0.70 * LOSS_SCALE
                        * target.fullMen / Math.max(1, target.hp);
                break;
            }
        }
    }

    private static double commit(List<UnitState> front, HourResult result, double fraction) {
        double used = 0;
        for (int i = front.size() - 1; i >= 0; i--) {
            UnitState u = front.get(i);
            if (u.active()) {
                double loss = u.casualtyRemainder + fraction * Math.min(u.pendingLoss, u.men * 0.10 / HOURS);
                int killed = Math.min(u.men, (int) loss);
                u.casualtyRemainder = loss - killed;
                double drain = Math.min(u.org, fraction * Math.min(MAX_PRESSURE / HOURS, u.pendingOrg));
                u.men -= killed;
                u.org -= drain;
                result.casualties.put(u, killed);
                result.orgLoss.put(u, drain);
            }
            if (u.active()) used += u.width;
            else result.exited.add(front.remove(i));
        }
        return used;
    }

    private static void reinforce(List<UnitState> front, List<UnitState> reserve,
                                  double space, double command, double supply,
                                  long seed, int stream, boolean hadFront, HourResult result) {
        double p = Math.max(0, Math.min(0.20, 0.04 * (1 + 1.5 * command)
                * (0.25 + 0.75 * supply)));
        for (int i = 0; i < reserve.size(); ) {
            UnitState u = reserve.get(i);
            if (u.active() && u.width <= space && roll(seed, u.id, stream) < p) {
                space -= u.width;
                front.add(reserve.remove(i));
                result.reinforced.add(u);
            } else i++;
        }
        if (!hadFront || !front.isEmpty()) return;
        // One independent rescue roll per cleared side, regardless of reserve size.
        for (int i = 0; i < reserve.size(); i++) {
            UnitState u = reserve.get(i);
            if (!u.active() || u.width > space) continue;
            if (roll(seed, u.id, stream + 2) < 0.30) {
                front.add(reserve.remove(i));
                result.reinforced.add(u);
            }
            break;
        }
    }

    static HourResult stepHour(BattleState state, int turn, int hour, double attackCommand,
                               double defenseCommand, double attackSupply, double defenseSupply) {
        HourResult result = new HourResult();
        long seed = state.battleId * 0x632be59bd9b4e019L ^ ((long) turn << 32) ^ (hour & 0xffffffffL);
        double a = prepare(state.attackFront, state.width, true);
        double d = prepare(state.defenseFront, state.width, false);
        fire(state.attackFront, state.defenseFront, d, seed, 0);
        fire(state.defenseFront, state.attackFront, a, seed, 1);
        double attackUsed = commit(state.attackFront, result, state.fraction);
        double defenseUsed = commit(state.defenseFront, result, state.fraction);
        if (state.fraction < 1) return result;
        reinforce(state.attackFront, state.attackReserve, state.width - attackUsed,
                attackCommand, attackSupply, seed, 2, a > 0, result);
        reinforce(state.defenseFront, state.defenseReserve, state.width - defenseUsed,
                defenseCommand, defenseSupply, seed, 3, d > 0, result);
        state.settledHours++;
        return result;
    }

    private int casualties(List forces) {
        double total = 0;
        for (int i = 0; i < units.size(); i++) {
            UnitState u = units.get(i);
            total += ((DivisionCombat$Force) forces.get(i)).d.men - u.men + u.casualtyRemainder;
        }
        return (int) Math.round(total);
    }

    private double pressure(List forces) {
        double total = 0;
        for (int i = 0; i < units.size(); i++)
            total += ((DivisionCombat$Force) forces.get(i)).d.stability - units.get(i).org;
        return total / units.size();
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
        BattleState state = new BattleState();
        state.width = width;
        state.battleId = target;
        LandExchange399s26 left = new LandExchange399s26(a, true, offense, state, stats);
        // The attacker's crossing modifier is already part of offense.
        double river = RiverCombat397j.defenseMultiplierForAttackers(a, target);
        LandExchange399s26 right = new LandExchange399s26(d, false, defense * river, state, stats);
        // Force carries no command or supply ratio. Use baseline reinforcement.
        int turn = Game_Calendar.TURN_ID;
        for (int h = 0; h < (double) hours && !state.attackFront.isEmpty()
                && !state.defenseFront.isEmpty(); h++) {
            state.fraction = Math.min(1.0, (double) hours - h);
            stepHour(state, turn, h, 0, 0, 1, 1);
        }
        DivisionCombat$CombatEstimate e = new DivisionCombat$CombatEstimate();
        e.aLoss = left.casualties(a);
        e.dLoss = right.casualties(d);
        e.aPressure = left.pressure(a);
        e.dPressure = right.pressure(d);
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
