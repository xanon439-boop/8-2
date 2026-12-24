package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** 一条元帅线保存于集团军群，每个有兵的直属集团军只负责其中一段。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Marshal389 {
    private Marshal389() {}

    static Command375$State commands(DivisionModel$State st) {
        return st != null && st.command375 instanceof Command375$State
                ? (Command375$State) st.command375 : null;
    }

    static boolean appointed(Command375$Group group) {
        return group.id > 0 && group.marshal != null && !group.marshal.isEmpty();
    }

    static Set<Long> armies(DivisionModel$State st, Command375$State commands, Command375$Group group) {
        Set<Long> result = new LinkedHashSet<Long>();
        if (group.armies == null || st.armySlots == null) return result;
        for (Object entry : group.armies) {
            if (!(entry instanceof Long)) continue;
            Long slot = (Long) entry;
            if (slot > 0 && st.armySlots.containsKey(slot)
                    && Command375.groupOfArmy(commands, slot) == group) result.add(slot);
        }
        return result;
    }

    static Map<Long, List<DivisionModel$Division>> roster(DivisionModel$State st, Set<Long> armies) {
        Map<Long, List<DivisionModel$Division>> result = new LinkedHashMap<Long, List<DivisionModel$Division>>();
        for (Long slot : armies) result.put(slot, new ArrayList<DivisionModel$Division>());
        if (st.divisions == null || st.armyMembers == null) return result;
        for (Object o : st.divisions) {
            if (!(o instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d.men <= 0 || d.province < 0 || d.volunteerFrom340 != 0 || d.volunteerTransit343 != 0) continue;
            List<DivisionModel$Division> army = result.get(st.armyMembers.get(d.id));
            if (army != null) army.add(d);
        }
        return result;
    }

    static List<Integer> legalPath(int civ, int enemy, Collection<Integer> provinces, boolean confirm) {
        if (enemy <= 0 || enemy == civ || provinces == null || provinces.isEmpty()) return Collections.emptyList();
        List<Integer> path = new ArrayList<Integer>();
        Set<Integer> seen = new HashSet<Integer>();
        for (Integer id : provinces) {
            if (id == null || !ArmySlots.border(id, civ, enemy)) {
                if (confirm) return Collections.emptyList();
                continue;
            }
            if (seen.contains(id)) continue;
            if (!path.isEmpty()) {
                int last = path.get(path.size() - 1);
                if (!ArmySlots.neighbors(last).contains(id)) {
                    List<Integer> bridge = ArmySlots.section(civ, enemy, last, id, false, seen);
                    if (bridge.isEmpty()) {
                        if (confirm) return Collections.emptyList();
                        // 更新时保留断点两侧。原生驻守与绘制逐省处理，无需跨过断点造一条边。
                    } else {
                        for (int i = 1; i < bridge.size() - 1; i++) {
                            Integer step = bridge.get(i);
                            if (seen.add(step)) path.add(step);
                        }
                    }
                }
            }
            path.add(id);
            seen.add(id);
        }
        return path;
    }

    static void save(Command375$Group group, int enemy, List<Integer> path) {
        group.marshalRoute390 = new ArrayList<Integer>(path);
        saveCurrent(group, enemy, path);
    }

    private static void saveCurrent(Command375$Group group, int enemy, List<Integer> path) {
        ArrayList<Integer> saved = new ArrayList<Integer>(path.size() + 1);
        saved.add(enemy);
        saved.addAll(path);
        group.marshalLine389 = saved;
    }

    private static List<Integer> follow(int civ, DivisionModel$State st, int enemy, List<Integer> path,
                                        List<Integer> route) {
        // 当前边界可逐回合推进，同时重新接纳原防区中已恢复的省份。
        Set<Integer> seeds = new LinkedHashSet<Integer>();
        for (Integer id : route) if (id != null && ArmySlots.border(id, civ, enemy)) seeds.add(id);
        seeds.addAll(path);
        if (seeds.isEmpty()) seeds.addAll(route);
        BattlePlans$Plan probe = new BattlePlans$Plan();
        probe.enemy = enemy;
        probe.front.addAll(seeds);
        ArmySlots.followFront(civ, probe, st);
        return legalPath(civ, enemy, probe.front, false);
    }

    private static final class Segment {
        final long slot;
        final List<Long> units = new ArrayList<Long>();
        final Set<Integer> positions = new LinkedHashSet<Integer>();
        double center;
        List<Integer> front;

        Segment(long slot) {
            this.slot = slot;
        }
    }

    private static List<Segment> split(List<Integer> front, Map<Long, List<DivisionModel$Division>> roster,
                                       Set<Long> reserved) {
        if (front.isEmpty()) return Collections.emptyList();
        List<Segment> segments = new ArrayList<Segment>();
        List<Province> border = new ArrayList<Province>(front.size());
        for (Integer id : front) border.add(FrontlineRules.province(id));
        Map<Integer, Integer> closest = new HashMap<Integer, Integer>();
        for (Map.Entry<Long, List<DivisionModel$Division>> entry : roster.entrySet()) {
            Segment segment = new Segment(entry.getKey());
            int known = 0;
            for (DivisionModel$Division d : entry.getValue()) {
                if (reserved.contains(d.id)) continue;
                segment.units.add(d.id);
                segment.positions.add(d.province);
                Integer at = closest.get(d.province);
                if (at == null) {
                    at = nearest(d.province, border);
                    closest.put(d.province, at);
                }
                if (at >= 0) {
                    segment.center += at;
                    known++;
                }
            }
            if (segment.units.isEmpty()) continue;
            segment.center = known > 0 ? segment.center / known : front.size() / 2.0;
            segments.add(segment);
        }
        if (segments.size() > front.size()) {
            return shortFront(front, border, segments);
        }
        Collections.sort(segments, new Comparator<Segment>() {
            public int compare(Segment a, Segment b) {
                int position = Double.compare(a.center, b.center);
                return position == 0 ? Long.compare(a.slot, b.slot) : position;
            }
        });
        long total = 0;
        for (Segment s : segments) total += s.units.size();
        int start = 0;
        long units = 0;
        for (int i = 0; i < segments.size(); i++) {
            Segment segment = segments.get(i);
            units += segment.units.size();
            int ideal = (int) ((units * front.size() + total / 2) / total);
            int end = Math.max(start + 1, Math.min(ideal, front.size() - (segments.size() - i - 1)));
            segment.front = front.subList(start, end);
            start = end;
        }
        return segments;
    }

    /** 先保住已在本省的集团军，再把剩下各省交给最近的可用军。 */
    private static List<Segment> shortFront(List<Integer> front, List<Province> border, List<Segment> armies) {
        Collections.sort(armies, new Comparator<Segment>() {
            public int compare(Segment a, Segment b) {
                int size = Integer.compare(b.units.size(), a.units.size());
                return size == 0 ? Long.compare(a.slot, b.slot) : size;
            }
        });
        Map<Segment, Integer> held = new LinkedHashMap<Segment, Integer>();
        for (Integer province : front) holdLocal(province, armies, held, new HashSet<Segment>());
        Map<Integer, Segment> local = new HashMap<Integer, Segment>();
        for (Map.Entry<Segment, Integer> entry : held.entrySet()) local.put(entry.getValue(), entry.getKey());
        armies.removeAll(held.keySet());
        List<Segment> assigned = new ArrayList<Segment>();
        for (int i = 0; i < front.size(); i++) {
            int province = front.get(i);
            Segment best = local.get(province);
            if (best == null) {
                long bestDistance = Long.MAX_VALUE;
                for (Segment army : armies) {
                    long nearest = Long.MAX_VALUE;
                    for (Integer id : army.positions)
                        nearest = Math.min(nearest, distance(FrontlineRules.province(id), border.get(i)));
                    if (best == null || nearest < bestDistance) {
                        best = army;
                        bestDistance = nearest;
                    }
                }
                armies.remove(best);
            }
            best.front = Collections.singletonList(province);
            assigned.add(best);
        }
        return assigned;
    }

    private static boolean holdLocal(int province, List<Segment> armies, Map<Segment, Integer> held, Set<Segment> seen) {
        for (Segment army : armies) {
            if (!army.positions.contains(province) || !seen.add(army)) continue;
            Integer old = held.get(army);
            if (old == null || holdLocal(old, armies, held, seen)) {
                held.put(army, province);
                return true;
            }
        }
        return false;
    }

    private static long distance(Province from, Province to) {
        if (from == null || to == null) return Long.MAX_VALUE;
        long x = (long) from.getCenterX_Real() - to.getCenterX_Real();
        long y = (long) from.getCenterY_Real() - to.getCenterY_Real();
        return x * x + y * y;
    }

    private static int nearest(int province, List<Province> border) {
        Province from = FrontlineRules.province(province);
        if (from == null) return -1;
        int at = -1;
        long distance = Long.MAX_VALUE;
        for (int i = 0; i < border.size(); i++) {
            Province to = border.get(i);
            if (to == null) continue;
            long squared = distance(from, to);
            if (squared < distance) {
                at = i;
                distance = squared;
            }
        }
        return at;
    }

    static Set<Long> reserved(DivisionModel$State st, long group) {
        Set<Long> ids = new HashSet<Long>(), ownedOrders = new HashSet<Long>();
        for (Object o : st.battlePlans) {
            if (!(o instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan p = (BattlePlans$Plan) o;
            if (p.marshalGroup389 == group) ownedOrders.add(p.id);
            else if (p.units != null) ids.addAll(p.units);
        }
        if (st.orders != null) for (Object o : st.orders) {
            if (!(o instanceof DivisionModel$Order)) continue;
            DivisionModel$Order order = (DivisionModel$Order) o;
            if (order.divisions == null) continue;
            for (Object unit : order.divisions) {
                if (unit instanceof Long && !ownedOrders.contains(PlanOrders.origin(order, (Long) unit)))
                    ids.add((Long) unit);
            }
        }
        return ids;
    }

    static int apply(int civ, DivisionModel$State st, Command375$State commands, Command375$Group group,
                     int enemy, List<Integer> path, boolean defendNow) {
        Map<Long, List<DivisionModel$Division>> roster = roster(st, armies(st, commands, group));
        List<Segment> segments = split(path, roster, reserved(st, group.id));
        Map<Long, Segment> wanted = new LinkedHashMap<Long, Segment>();
        for (Segment segment : segments) wanted.put(segment.slot, segment);
        List<BattlePlans$Plan> plans = new ArrayList<BattlePlans$Plan>();
        boolean changed = false;
        for (Object o : new ArrayList(st.battlePlans)) {
            if (!(o instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan p = (BattlePlans$Plan) o;
            if (p.marshalGroup389 != group.id) continue;
            Segment segment = wanted.remove(p.armySlot);
            if (segment == null) {
                remove(st, p);
                changed = true;
                continue;
            }
            if (p.enemy != enemy || p.enabled || p.launched || p.marine || p.fallback || !p.goals.isEmpty()) {
                PlanOrders.cancelPlan(st, p);
                populate(st, p, enemy, segment);
                changed = true;
            } else if (!segment.front.equals(p.front) || !sameUnits(segment.units, p.units)) {
                retainOrders(civ, st, p, segment);
                populate(st, p, enemy, segment);
                changed = true;
            }
            plans.add(p);
        }
        for (Segment segment : wanted.values()) {
            BattlePlans$Plan p = new BattlePlans$Plan();
            p.id = st.next();
            p.armySlot = segment.slot;
            p.marshalGroup389 = group.id;
            populate(st, p, enemy, segment);
            st.battlePlans.add(p);
            plans.add(p);
            changed = true;
        }
        if (changed) refresh(st);
        if (defendNow) for (BattlePlans$Plan p : plans) defend(civ, st, p);
        return plans.size();
    }

    private static boolean sameUnits(List<Long> left, List<Long> right) {
        return right != null && left.size() == right.size() && new HashSet<Long>(left).containsAll(right);
    }

    private static void retainOrders(int civ, DivisionModel$State st, BattlePlans$Plan p, Segment segment) {
        if (p.units == null || st.orders == null) return;
        Set<Long> removed = new HashSet<Long>(p.units);
        removed.removeAll(segment.units);
        boolean moved = !segment.front.equals(p.front);
        if (!moved && removed.isEmpty()) return;
        List<DivisionModel$Order> orders = new ArrayList<DivisionModel$Order>();
        Set<Integer> endpoints = new HashSet<Integer>();
        for (Object o : st.orders) {
            if (!(o instanceof DivisionModel$Order)) continue;
            DivisionModel$Order order = (DivisionModel$Order) o;
            if (order.divisions == null) continue;
            for (Object id : order.divisions) {
                if (!(id instanceof Long) || PlanOrders.origin(order, (Long) id) != p.id) continue;
                orders.add(order);
                endpoints.add(order.from);
                endpoints.add(order.to);
                break;
            }
        }
        Map<Integer, Integer> distances = moved && !orders.isEmpty()
                ? FrontRoster.distances(civ, segment.front, endpoints) : Collections.<Integer, Integer>emptyMap();
        boolean overlap = moved && !Collections.disjoint(p.front, segment.front);
        for (DivisionModel$Order order : orders) {
            Integer from = distances.get(order.from), to = distances.get(order.to);
            boolean useful = !moved || order.from != order.to && (segment.front.contains(order.to)
                    || from != null && to != null && to < from
                    || overlap && (ArmyTransit.sea(order.from) || ArmyTransit.sea(order.to)));
            for (Object id : new ArrayList(order.divisions))
                if (id instanceof Long && (!useful || removed.contains(id)) && PlanOrders.origin(order, (Long) id) == p.id)
                    PlanOrders.remove(st, (Long) id, order);
        }
    }

    private static void populate(DivisionModel$State st, BattlePlans$Plan p, int enemy, Segment segment) {
        p.enemy = enemy;
        p.marine = p.fallback = p.enabled = p.launched = p.holdUntilWar = false;
        Object general = st.armySlots.get(segment.slot);
        p.generalId = ArmySlots.name(general instanceof String ? (String) general : null);
        p.armyCount = Command375.armyDivisions(st, segment.slot);
        p.front = new CopyOnWriteArrayList<Integer>(segment.front);
        p.units = new CopyOnWriteArrayList<Long>(segment.units);
        p.goals.clear();
        if (p.stages != null) p.stages.clear();
        p.prepared = p.planningCarry376 = 0;
        if (p.relief != null) p.relief.keySet().retainAll(segment.units);
        if (p.blockedReasons != null) p.blockedReasons.keySet().retainAll(segment.units);
        if (p.pausedUnits != null) p.pausedUnits.retainAll(segment.units);
        p.status = "元帅线 · 分段驻守";
    }

    static void remove(DivisionModel$State st, BattlePlans$Plan p) {
        PlanOrders.cancelPlan(st, p);
        st.battlePlans.remove(p);
        if (ArmyDesk.s == st && ArmyDesk.line == p) {
            ArmyDesk.line = null;
            BattlePlans.selectedPlanId = -1L;
        }
    }

    private static void refresh(DivisionModel$State st) {
        if (ArmyDesk.s == st) ArmyDesk.dirty = true;
        Hoi4Hud.invalidateAlerts();
    }

    static void turn(int civ, DivisionModel$State st) {
        reconcile(civ, st, true);
    }

    static void structureChanged() {
        int civ = FrontRoster.country();
        if (civ > 0) reconcile(civ, Army379.state(), false);
    }

    private static void reconcile(int civ, DivisionModel$State st, boolean followBorder) {
        Command375$State commands = commands(st);
        if (commands == null || st.battlePlans == null) return;
        synchronized (PhaseSettlement.class) {
            synchronized (commands) {
                Map<Long, Command375$Group> active = new LinkedHashMap<Long, Command375$Group>();
                if (commands.groups != null) for (Object entry : commands.groups) {
                    if (!(entry instanceof Command375$Group)) continue;
                    Command375$Group group = (Command375$Group) entry;
                    if (appointed(group) && group.marshalLine389 != null) active.put(group.id, group);
                }
                boolean removed = false;
                for (Object o : new ArrayList(st.battlePlans)) {
                    if (!(o instanceof BattlePlans$Plan)) continue;
                    BattlePlans$Plan p = (BattlePlans$Plan) o;
                    if (p.marshalGroup389 == 0) continue;
                    Command375$Group group = active.get(p.marshalGroup389);
                    if (group == null || !armies(st, commands, group).contains(p.armySlot)) {
                        remove(st, p);
                        removed = true;
                    }
                }
                for (Command375$Group group : active.values()) {
                    List<Integer> saved = group.marshalLine389;
                    if (saved.isEmpty()) continue;
                    int enemy = saved.get(0);
                    List<Integer> path = saved.subList(1, saved.size());
                    if (group.marshalRoute390 == null) group.marshalRoute390 = new ArrayList<Integer>(path);
                    List<Integer> updated = followBorder ? follow(civ, st, enemy, path, group.marshalRoute390) : path;
                    if (!path.equals(updated)) saveCurrent(group, enemy, updated);
                    apply(civ, st, commands, group, enemy, updated, false);
                }
                if (removed) refresh(st);
            }
        }
    }

    static boolean step(int civ, BattlePlans$Plan p) {
        if (p.marshalGroup389 == 0) return false;
        DivisionModel$State st = DivisionRuntime.state(civ);
        if (st != null) defend(civ, st, p);
        return true;
    }

    private static void defend(int civ, DivisionModel$State st, BattlePlans$Plan p) {
        if (p.front.isEmpty() || p.units.isEmpty()) return;
        PlanOrders.reinforce(civ, p, st);
        PlanOrders.gather(civ, p, st);
        PlanOrders.defend(civ, p, st);
    }
}
