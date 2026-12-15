package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** Player land plans only. BattlePlans.player already gates each plan by lastTurn. */
@SuppressWarnings("unchecked")
final class Advance399s19 {
    private static final int MAX_SCAN = 256;
    private static final int MAX_LINE = 128; // LandFront300.MAX_FRONT
    private static final int RECOVERY = 5; // ArmySlots.nearestFront

    private Advance399s19() {}

    private static boolean ordinary(BattlePlans$Plan p) {
        return p != null && p.armySlot > 0 && p.marshalGroup389 == 0
                && !p.marine && !p.aiLanding && !p.fallback
                && p.front != null && !p.front.isEmpty()
                && p.units != null && !p.units.isEmpty();
    }

    // Auto-gather and a manual transfer both scan the entire relief map. Preserve
    // assignments but wait for a paused division or a stalled march/rail order.
    static boolean skipRelief(int c, BattlePlans$Plan p, DivisionModel$Division d) {
        if (d == null || p == null) return false;
        if (d.marchTarget == 0 && d.rail398t == null
                && (p.pausedUnits == null || !p.pausedUnits.contains(d.id))) return false;
        return ordinary(p) && CountryControl.human(c);
    }

    private static boolean held(int c, BattlePlans$Plan p) {
        if (p.goals.isEmpty()) return false;
        for (Object goal : p.goals) {
            int owner = ArmySlots.owner((Integer) goal);
            if (owner != c && !(owner > 0 && FrontlineRules.valid(owner)
                    && CFG.game.isAlly(c, owner))) return false;
        }
        return true;
    }

    // Mirror executeCore's ceasefire check even when refreshFront would return early.
    private static boolean ceasefire(int c, BattlePlans$Plan p) {
        if (p.holdUntilWar || p.enemy <= 0 || !FrontlineRules.valid(p.enemy)
                || !CountryControl.human(c) || CFG.game.getCivsAtWar(c, p.enemy)) return false;
        for (Object goal : p.goals) {
            int owner = ArmySlots.owner((Integer) goal);
            if (owner > 0 && owner != c && FrontlineRules.valid(owner)
                    && CFG.game.getCivsAtWar(c, owner)) return false;
        }
        return true;
    }

    private static void setLine(BattlePlans$Plan p, Set<Integer> line) {
        if (p.front.size() == line.size() && line.containsAll(p.front)) return;
        p.front.clear();
        p.front.addAll(BattlePlans.orderChain(line));
    }

    private static void guard(int c, BattlePlans$Plan p, DivisionModel$State state) {
        Set<Integer> posts = new LinkedHashSet<Integer>();
        for (Object goal : p.goals) {
            int cell = (Integer) goal;
            if (ArmySlots.owner(cell) == c && !WarDiplomacyRules.isDmzFor(c, cell)) posts.add(cell);
        }
        // If allies hold the entire objective, keep our own existing posts.
        if (posts.isEmpty()) {
            for (Object old : p.front) {
                int cell = (Integer) old;
                if (ArmySlots.owner(cell) == c && !WarDiplomacyRules.isDmzFor(c, cell)) posts.add(cell);
            }
        }
        if (!posts.isEmpty()) {
            setLine(p, posts);
            // A nonempty land plan uses Front397q.cover inside reinforce.
            // PlanOrders.defend is a no-op for these lines.
            PlanOrders.reinforce(c, p, state);
            PlanOrders.gather(c, p, state);
        }
        p.status = "目标已达成 · 守住目标线";
    }

    private static boolean target(int c, BattlePlans$Plan p, int cell) {
        return BattlePlans.objectiveOwner399q(c, p.enemy, ArmySlots.owner(cell))
                && BattlePlans.enemy(c, cell, -1);
    }

    // Expand a live line only two rings, toward a current objective or assigned unit.
    // A completely lost line gets the original five-ring search for nearest contact.
    private static boolean reconnect(int c, BattlePlans$Plan p, Set<Integer> occupied) {
        Set<Integer> goals = new HashSet<Integer>(p.goals);
        boolean hostile = false;
        for (int goal : goals) {
            if (target(c, p, goal) && !WarDiplomacyRules.isDmzFor(c, goal)) {
                hostile = true;
                break;
            }
        }
        if (!hostile) return false;
        Set<Integer> wave = new LinkedHashSet<Integer>(p.front);
        Set<Integer> seen = new HashSet<Integer>(wave);
        Set<Integer> line = new LinkedHashSet<Integer>();
        Set<Integer> nearest = new LinkedHashSet<Integer>();
        Set<Integer> displaced = new HashSet<Integer>();
        for (int depth = 0; depth <= RECOVERY && !wave.isEmpty(); depth++) {
            Set<Integer> next = new LinkedHashSet<Integer>();
            Set<Integer> contacts = new LinkedHashSet<Integer>();
            for (int cell : wave) {
                int owner = ArmySlots.owner(cell);
                if (owner != c && !BattlePlans.objectiveOwner399q(c, p.enemy, owner)
                        && !(depth == 0 && owner > 0 && FrontlineRules.valid(owner)
                        && CFG.game.isAlly(c, owner))) continue;
                if (WarDiplomacyRules.isDmzFor(c, cell)) continue;
                Province province = FrontlineRules.province(cell);
                if (province == null) continue;
                boolean contact = false;
                boolean forward = occupied.contains(cell) || goals.contains(cell) || displaced.contains(cell);
                for (int i = 0; i < province.getNeighboringProvincesSize(); i++) {
                    int n = province.getNeighboringProvinces(i);
                    if (!BattlePlans.openLandEdge399q(c, cell, n)) continue;
                    boolean enemy = target(c, p, n);
                    if (owner == c && enemy) {
                        contact = true;
                        if (goals.contains(n)) forward = true;
                    }
                    if (depth < RECOVERY && seen.size() < MAX_SCAN && !seen.contains(n)
                            && (ArmySlots.owner(n) == c || (owner != c && enemy))) {
                        seen.add(n);
                        next.add(n);
                    }
                }
                if (!contact) {
                    // Preserve native one-step replacement even when another flank survives.
                    if (depth == 0) {
                        for (int i = 0; i < province.getNeighboringProvincesSize(); i++) {
                            int n = province.getNeighboringProvinces(i);
                            if (next.contains(n) && BattlePlans.openLandEdge399q(c, cell, n)) displaced.add(n);
                        }
                    }
                    continue;
                }
                if (depth == 0 || (forward && line.size() < MAX_LINE)) line.add(cell);
                else if (contacts.size() < MAX_LINE) contacts.add(cell);
            }
            if (nearest.isEmpty()) nearest = contacts;
            if (depth >= 2 && (!line.isEmpty() || !nearest.isEmpty())) break;
            wave = next;
        }
        if (line.isEmpty()) line = nearest;
        if (line.isEmpty()) return false;
        setLine(p, line);
        return true;
    }

    /** True consumes the step. All other plans continue down the original branch. */
    static boolean before(int c, BattlePlans$Plan p, DivisionModel$State state) {
        if (!ordinary(p) || !p.enabled || p.goals == null || p.goals.isEmpty()
                || state == null || state.divisions == null) return false;
        if (!Advance397t.priority(c, p, false)) {
            if (ceasefire(c, p)) {
                p.enabled = false;
                p.status = "目标国已停战";
            }
            return false;
        }

        Set<Long> roster = new HashSet<Long>(p.units);
        Set<Integer> occupied = new HashSet<Integer>();
        boolean live = false;
        for (Object entry : state.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) entry;
            if (d == null || d.men <= 0 || d.province < 0 || !roster.contains(d.id)) continue;
            live = true;
            if (p.pausedUnits == null || !p.pausedUnits.contains(d.id)) occupied.add(d.province);
        }
        if (!live) return false;
        p.holdUntilWar = false;
        if (occupied.isEmpty()) return true;

        boolean complete = held(c, p);
        if (complete && p.stages != null && !p.stages.isEmpty()) {
            ArmySlots.advanceStages(c, p);
            complete = held(c, p);
        }
        if (complete) {
            guard(c, p, state);
        } else if (reconnect(c, p, occupied)) {
            // executeCore checks objective distances, order conflicts, readiness and
            // relief, then reinforces once. Never issue extra movement here.
            PlanOrders.execute(c, p, false);
        } else {
            p.status = "前线失联，等待重连";
        }
        return true;
    }
}
