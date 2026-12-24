package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Coordinates first-wave AI assignments without changing the army used by later plans. */
public final class AiFront399s19 {
    private AiFront399s19() {}

    public static Set<Long> prepareAttack(int civId, List<DivisionModel$Division> army) {
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.landEnabled || !ArmyStrategy.ai(civId)
                || AiWarfareConfig399s11.isHumanCiv(civId) || !CFG.game.getCiv(civId).isAtWar()) {
            Ai318.prepare(civId, army);
            AiLandEnhancer399s11.attack(civId, army);
            return AiGarrisons.assign(civId, army);
        }

        Set<Long> assigned = AiGarrisons.assign(civId, army);
        Set<Long> guard = assigned == null ? new HashSet<Long>() : new HashSet<Long>(assigned);
        // Keep the s11 evacuation pass ahead of all new reservations.
        if (AiWarfareConfig399s11.evacuateBeforeAssault && !army.isEmpty()) {
            BattlePlans.evacuateAiEncircled(civId, army, guard);
        }

        DivisionModel$State state = DivisionRuntime.state(civId);
        // A successful evacuation may be marked in guard before movement is visible.
        Set<Long> ordered = new HashSet<Long>(guard);
        if (assigned != null) ordered.removeAll(assigned);
        collectOrders(state, ordered);
        List<Long> temporary = holdFlanks(civId, army, guard, ordered);
        guard.addAll(ordered);
        guard.addAll(temporary);
        AllyRelief399s19.send(civId, army, guard, temporary);

        List<DivisionModel$Division> attackers = new ArrayList<DivisionModel$Division>(army.size());
        for (DivisionModel$Division d : army) {
            if (stationary(d) && !guard.contains(d.id)) attackers.add(d);
        }
        // Even an empty wave must update Ai318.current for this country.
        Ai318.prepare(civId, attackers);
        AiAssault288.attack(civId, attackers);

        // Release first-wave holds at home and abroad before FrontlineAi.withdraw.
        for (Long id : temporary) guard.remove(id);
        collectOrders(state, guard);
        return guard;
    }

    private static void collectOrders(DivisionModel$State state, Set<Long> ids) {
        for (Object item : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order != null && order.divisions != null) ids.addAll(order.divisions);
        }
    }

    private static boolean stationary(DivisionModel$Division d) {
        return d != null && d.men > 0 && !d.moving && d.retreatPort == 0
                && d.rail398t == null && d.marchTarget == 0L && !Land397l.pending(d);
    }

    private static List<Long> holdFlanks(int civId, List<DivisionModel$Division> army,
                                         Set<Long> guard, Set<Long> ordered) {
        HashMap<Integer, DivisionModel$Division> defenders = new HashMap<Integer, DivisionModel$Division>();
        for (DivisionModel$Division d : army) {
            if (!stationary(d) || ordered.contains(d.id)) continue;
            DivisionModel$Division current = defenders.get(d.province);
            // A stationary garrison already covers its province. Otherwise retain the
            // most entrenched division and leave the rest available for the assault.
            if (current == null || (!guard.contains(current.id)
                    && (guard.contains(d.id) || d.entrenchment > current.entrenchment))) {
                defenders.put(d.province, d);
            }
        }
        List<Long> flanks = new ArrayList<Long>();
        for (DivisionModel$Division d : defenders.values()) {
            if (!guard.contains(d.id) && exposed(civId, d.province)) flanks.add(d.id);
        }
        return flanks;
    }

    private static boolean exposed(int civId, int id) {
        if (!BattlePlans.own(civId, id)) return false;
        Province p = FrontlineRules.province(id);
        int first = -1;
        boolean multiple = false;
        boolean threatened = false;
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int next = p.getNeighboringProvinces(i);
            if (next == first || !BattlePlans.enemy(civId, next, -1)) continue;
            if (first < 0) first = next;
            else multiple = true;
            Province enemy = FrontlineRules.province(next);
            if (enemy.getArmyCivID(enemy.getCivID()) > 0) threatened = true;
            if (multiple && threatened) return true;
        }
        return false;
    }
}
