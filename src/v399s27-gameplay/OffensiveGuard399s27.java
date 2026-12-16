package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Short-lived memory for new AI attacks. Never modifies a division or a live order. */
public final class OffensiveGuard399s27 {
    private static final Map<Long, OffensiveGuard399s27> recent = new HashMap<>();
    private static final Map<Long, OffensiveGuard399s27> pending = new HashMap<>();
    private static int lastTurn;
    private final int turn, owner;

    private OffensiveGuard399s27(int owner) {
        this.turn = Game_Calendar.TURN_ID;
        this.owner = owner;
    }

    private static long key(int civ, int to) {
        return ((long) civ << 32) | (to & 0xffffffffL);
    }

    private static boolean enabled() {
        AiWarfareConfig399s11.ensureLoaded();
        WarfareNavalConfig399s14.ensureLoaded();
        if (AiWarfareConfig399s11.landEnabled && WarfareNavalConfig399s14.landEnabled) return true;
        reset();
        return false;
    }

    private static boolean ai(int civ) {
        return DivisionAi.enabled(civ) && !AiWarfareConfig399s11.isHumanCiv(civ)
                && CFG.game.getCiv(civ).isAtWar();
    }

    private static boolean land(int civ, int from, int to) {
        return from != to && BattlePlans.land(from) && BattlePlans.adjacent(from, to)
                && BattlePlans.openLandEdge399q(civ, from, to);
    }

    // Called only for a defended, unsuccessful battle after ALL holds have ended.
    // Daily history includes earlier participants even when the final front emptied.
    // A force still fit to fight indicates a different stop (e.g. the stock limit).
    public static void repulsed(List<DivisionCombat$Force> attackers) {
        pending.clear();
        if (!enabled() || ArmyTransit.onMission()) return;
        Iterator<?> history = Daily398t.attackHistory(attackers);
        while (history.hasNext()) {
            DivisionCombat$Force f = (DivisionCombat$Force) history.next();
            DivisionModel$Order order = f.order398u;
            if (order == null || order.planSource > 0 || order.combatSuspended) continue;
            long id = key(f.c, order.to);
            if (f.d.men > 0 && f.d.stability > 0.0) {
                // A null entry vetoes the entire country's loss, independent of iteration order.
                pending.put(id, null);
            } else if (!pending.containsKey(id) && ai(f.c) && land(f.c, order.from, order.to)
                    && BattlePlans.enemy(f.c, order.to, -1)) {
                Province target = FrontlineRules.province(order.to);
                if (FrontlineRules.enemyAt(target, f.c))
                    pending.put(id, new OffensiveGuard399s27(target.getCivID()));
            }
        }
    }

    // TurnRecovery can restore and retry a battle. Publish only after finishStats succeeds.
    public static void commit() {
        if (pending.isEmpty()) return;
        expire();
        for (Map.Entry<Long, OffensiveGuard399s27> entry : pending.entrySet()) {
            if (entry.getValue() != null) recent.put(entry.getKey(), entry.getValue());
        }
        pending.clear();
    }

    public static void discard() {
        pending.clear();
    }

    public static void reset() {
        discard();
        recent.clear();
    }

    // Combat precedes new orders in the same TURN_ID. Skip that pass and the next.
    private static void expire() {
        int now = Game_Calendar.TURN_ID;
        if (now == lastTurn) return;
        lastTurn = now;
        Iterator<OffensiveGuard399s27> it = recent.values().iterator();
        while (it.hasNext()) {
            long age = (long) now - it.next().turn;
            if (age < 0 || age >= 2) it.remove();
        }
    }

    public static boolean blocked(int civ, int to) {
        if (recent.isEmpty() || !enabled() || ArmyTransit.onMission()) return false;
        expire();
        long id = key(civ, to);
        OffensiveGuard399s27 loss = recent.get(id);
        if (loss == null) return false;
        if (ai(civ) && BattlePlans.enemy(civ, to, -1)) {
            Province target = FrontlineRules.province(to);
            if (target.getCivID() == loss.owner && FrontlineRules.enemyAt(target, civ)) return true;
        }
        recent.remove(id);
        return false;
    }

    // Same gate as ArmyStock. A temporary AI follow-up plan has id zero.
    // Never estimate an isolated leg of a coordinated attack here.
    public static void guard(DivisionModel$State state, List<DivisionModel$Division> units,
                             int from, int to, DivisionModel$Resources resources) {
        if (recent.isEmpty() || !(resources instanceof DivisionRuntime$World)) return;
        BattlePlans$Plan plan = PlanOrders.issuing398u();
        if (plan != null && (plan.id > 0 || plan.marine || plan.aiLanding || plan.fallback)) return;
        int civ = ((DivisionRuntime$World) resources).c;
        if (blocked(civ, to) && land(civ, from, to))
            throw new IllegalArgumentException("进攻受挫，部队正在重整");
    }
}
