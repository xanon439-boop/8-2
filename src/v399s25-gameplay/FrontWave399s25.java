package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One executeCore pass. No persistent assignments, orders or changes to the drawn line. */
final class FrontWave399s25 extends LinkedHashSet<Integer> implements Comparator<Integer> {
    private static final long serialVersionUID = 1L;
    private final int civ;
    private final BattlePlans$Plan plan;
    private final DivisionModel$State state;
    private final Map<Integer, Integer> distance;
    private final Map<Integer, Integer> preferred = new HashMap<Integer, Integer>();
    private final Map<Integer, Long> defense = new HashMap<Integer, Long>();
    private final Set<Integer> queued = new HashSet<Integer>();
    private final Set<Integer> launched = new LinkedHashSet<Integer>();
    private final Map<Integer, Boolean> canSplit = new HashMap<Integer, Boolean>();
    private final Set<Integer> spent = new HashSet<Integer>();
    private final Set<Integer> pins = new HashSet<Integer>();
    private int cursor;

    private FrontWave399s25(int c, BattlePlans$Plan p, Map<Integer, Integer> distances) {
        civ = c;
        plan = p;
        distance = distances;
        state = DivisionRuntime.state(c);
        cursor = state.orders.size();
        for (Object item : state.orders) {
            DivisionModel$Order o = (DivisionModel$Order) item;
            if (!o.combatSuspended && !o.divisions.isEmpty()) queued.add(o.to);
        }
    }

    static Set<Integer> allocate(int civ, Set<Integer> line, Set<Long> roster,
                                 Map<Integer, Integer> posts, Map<Integer, Integer> distance) {
        if (line.size() < 2 || distance.isEmpty() || roster.isEmpty()) return line;
        BattlePlans$Plan p = PlanOrders.issuing398u();
        if (p == null || p.id <= 0 || p.marshalGroup389 != 0 || p.aiLanding || !Front397q.ownsLine(p)
                || !Advance397t.priority(civ, p, false) || ArmyTransit.onMission()) return line;
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.landEnabled) return line;

        FrontWave399s25 wave = new FrontWave399s25(civ, p, distance);
        wave.assign(line, roster, posts);
        if (wave.isEmpty()) return line;
        wave.addAll(line);
        return wave;
    }

    // Rank origins with the same stance and active roster as executeCore. This estimate
    // never authorizes a march. Native selection rechecks width, fuel, relief and odds.
    private void assign(Set<Integer> line, Set<Long> roster, Map<Integer, Integer> posts) {
        Map<Integer, Long> strength = new HashMap<Integer, Long>();
        int stance = Math.max(0, Math.min(2, plan.stance));
        double org = organization(stance);
        double equipment = stance == 1 ? .80 : stance == 2 ? .45 : .60;
        for (Object item : state.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d == null || !roster.contains(d.id) || !line.contains(d.province)) continue;
            if (d.ferryCoast != 0 || d.staged180 != 0 || d.stagingRoute180 != 0 || d.retreatLanding != 0)
                return; // Keep mixed transit groups on the native route.
            if (!BattlePlans.ready(civ, d, false) || !(d.stability >= org) || !AttackReadiness.stable(d, org)
                    || !(d.yellow() >= equipment) || !AttackReadiness.supplied(civ, d)) continue;
            Long old = strength.get(d.province);
            strength.put(d.province, (old == null ? 0L : old) + d.men);
        }
        if (strength.size() < 2) return;

        Map<Integer, List<Integer>> sources = new HashMap<Integer, List<Integer>>();
        Map<Integer, Integer> choices = new HashMap<Integer, Integer>();
        for (int from : line) {
            if (!strength.containsKey(from) || !distance.containsKey(from)) continue;
            Province origin = FrontlineRules.province(from);
            int count = 0;
            for (int i = 0; i < origin.getNeighboringProvincesSize(); i++) {
                int to = origin.getNeighboringProvinces(i);
                if (!BattlePlans.openLandEdge399q(civ, from, to) || !BattlePlans.enemy(civ, to, -1))
                    continue;
                if (!forward(from, to)) {
                    // A possible pin makes this origin more flexible even when
                    // there is just one goal. Only rank() may actually add it.
                    if (distance.get(from).equals(distance.get(to))
                            && BattlePlans.enemy(civ, to, plan.enemy)
                            && FrontlineRules.enemyAt(FrontlineRules.province(to), civ)) count++;
                    continue;
                }
                List<Integer> group = sources.get(to);
                if (group == null) {
                    group = new ArrayList<Integer>();
                    sources.put(to, group);
                    defense.put(to, defenders(to));
                }
                group.add(from);
                count++;
            }
            choices.put(from, count);
        }

        // First cover the weakest opening. Use the origin with fewest alternatives,
        // preferring an origin that can leave a guard, then the stronger detachment.
        List<Integer> targets = new ArrayList<Integer>(sources.keySet());
        Collections.sort(targets, this);
        for (int to : targets) {
            Integer best = null;
            boolean covered = false;
            for (int from : sources.get(to)) {
                if (contains(from)) continue;
                boolean safe = ArmyStrategy.number(posts, from) > 1
                        || AiEncirclement.flanksClear(civ, from, to);
                if (best == null || (safe && !covered) || (safe == covered
                        && (choices.get(from) < choices.get(best)
                        || (choices.get(from).equals(choices.get(best))
                        && strength.get(from) > strength.get(best))))) {
                    best = from;
                    covered = safe;
                }
            }
            if (best != null) {
                add(best);
                preferred.put(best, to);
            }
        }
    }

    private long defenders(int to) {
        Province p = FrontlineRules.province(to);
        long men = 0;
        for (int i = 0; i < p.getCivsSize(); i++) {
            int owner = p.getCivID(i);
            if (FrontlineRules.valid(owner) && CFG.game.getCivsAtWar(civ, owner))
                men += Math.max(0, p.getArmy(i));
        }
        return men;
    }

    public int compare(Integer a, Integer b) {
        if (queued.contains(a) != queued.contains(b)) return queued.contains(a) ? 1 : -1;
        int result = defense.get(a).compareTo(defense.get(b));
        if (result == 0) result = distance.get(a).compareTo(distance.get(b));
        return result != 0 ? result : a.compareTo(b);
    }

    private boolean forward(int from, int to) {
        Integer start = distance.get(from), end = distance.get(to);
        return start != null && end != null && end < start;
    }

    // DivisionModel.order appends. Read only after issue/paired/coordinated and
    // their rollback have returned. Neither old moves nor a pin can start a new flank.
    private void refresh() {
        while (cursor < state.orders.size()) {
            DivisionModel$Order o = (DivisionModel$Order) state.orders.get(cursor++);
            if (o.combatSuspended || o.divisions.isEmpty()) continue;
            queued.add(o.to);
            canSplit.remove(o.to);
            if (o.planSource != plan.id || !contains(o.from) || !BattlePlans.enemy(civ, o.to, -1))
                continue;
            spent.add(o.from);
            if (forward(o.from, o.to) && !pins.contains(o.to)) launched.add(o.to);
        }
    }

    static double organization(int stance) {
        return stance == 1 ? 55 : stance == 2 ? 20 : 35;
    }

    private static double mainOdds(int stance) {
        return stance == 1 ? 1.35 : stance == 2 ? .85 : 1.10;
    }

    // Require the stance ratio in both men and effective strength.
    // Recheck after reinforcements actually join the queue.
    private boolean supported(int main) {
        Boolean ready = canSplit.get(main);
        if (ready == null) {
            long holding = defenders(main);
            ready = holding == 0;
            if (!ready) {
                List<?> forces = DivisionAi.queuedForces(civ, main);
                double margin = mainOdds(plan.stance);
                ready = DivisionCombat.count(forces) / (double) holding >= margin
                        && DivisionAi.organizationRatio(civ, forces, main) >= margin;
            }
            canSplit.put(main, ready);
        }
        return ready;
    }

    private boolean besideAttack(int to) {
        if (launched.isEmpty() || queued.contains(to) || !BattlePlans.enemy(civ, to, plan.enemy)
                || !FrontlineRules.enemyAt(FrontlineRules.province(to), civ)) return false;
        for (int main : launched) {
            if (BattlePlans.enemy(civ, main, plan.enemy) && BattlePlans.adjacent(main, to)
                    && BattlePlans.openLandEdge399q(civ, main, to) && supported(main)) return true;
        }
        return false;
    }

    static void rank(Set<Integer> line, int from, List<Integer> nativeTargets) {
        if (!(line instanceof FrontWave399s25)) return;
        FrontWave399s25 wave = (FrontWave399s25) line;
        wave.refresh();
        if (wave.spent.contains(from)) {
            nativeTargets.clear();
            return;
        }
        wave.rank(from, nativeTargets);
    }

    private void rank(int from, List<Integer> targets) {
        Integer start = distance.get(from);
        if (start == null) return;
        // An equal-distance defended neighbor may pin an adjacent attack.
        // Never expand beyond the current plan distance map or follow an old order.
        if (!launched.isEmpty()) {
            Province origin = FrontlineRules.province(from);
            for (int i = 0; i < origin.getNeighboringProvincesSize(); i++) {
                int to = origin.getNeighboringProvinces(i);
                if (start.equals(distance.get(to)) && BattlePlans.openLandEdge399q(civ, from, to)
                        && besideAttack(to) && !targets.contains(to)) targets.add(to);
            }
        }

        // Preserve native fallback order. A rejected opening is still unclaimed.
        Integer first = preferred.get(from);
        if (first != null && !queued.contains(first) && targets.contains(first)) {
            targets.remove(first);
            targets.add(0, first);
        }
        int insert = 0;
        for (int i = 0; i < targets.size(); i++) {
            Integer target = targets.get(i);
            if (queued.contains(target)) continue;
            if (insert < i) targets.add(insert, targets.remove(i));
            insert++;
        }

        // Reinforce an exposed opening first. Keep other legal objectives as
        // fallbacks if width, readiness or the order checks refuse this route.
        for (int i = 0; i < targets.size(); i++) {
            int to = targets.get(i);
            if (launched.contains(to) && !supported(to)) {
                if (i != 0) targets.add(0, targets.remove(i));
                break;
            }
        }
    }

    static double odds(Set<Integer> line, int target, double normal) {
        if (!(line instanceof FrontWave399s25)) {
            // executeCore calls this only for priority player attacks, including single origins.
            BattlePlans$Plan p = PlanOrders.issuing398u();
            if (p == null || p.id <= 0 || p.marshalGroup389 != 0 || p.aiLanding
                    || !Front397q.ownsLine(p) || ArmyTransit.onMission()) return normal;
            WarfareNavalConfig399s14.ensureLoaded();
            return WarfareNavalConfig399s14.landEnabled ? mainOdds(p.stance) : normal;
        }
        FrontWave399s25 wave = (FrontWave399s25) line;
        if (!wave.besideAttack(target)) return mainOdds(wave.plan.stance);
        wave.pins.add(target);
        return wave.plan.stance == 1 ? 1.05 : wave.plan.stance == 2 ? .70 : .82;
    }

    static int coordinated(int civ, int to, Set<Integer> line, Set<Long> roster,
                           Map<Integer, Integer> posts, double odds) {
        if (line instanceof FrontWave399s25) {
            FrontWave399s25 wave = (FrontWave399s25) line;
            Set<Integer> eligible = new LinkedHashSet<Integer>();
            boolean pin = wave.pins.contains(to);
            Integer end = wave.distance.get(to);
            for (int from : line) {
                if (wave.spent.contains(from) || !BattlePlans.adjacent(from, to)) continue;
                if (wave.forward(from, to) || (pin && end != null && end.equals(wave.distance.get(from))))
                    eligible.add(from);
            }
            if (eligible.size() < 2) return 0;
            line = eligible;
        }
        return BattlePlans.coordinated(civ, to, line, roster, posts, odds);
    }
}
