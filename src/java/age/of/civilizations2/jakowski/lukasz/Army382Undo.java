package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** 地图编入只撤销本次成功调动的师团。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army382Undo {
    private Army382Undo() {}

    private static final long UNDO_NS = 8000000000L;
    private static volatile Undo last;

    private static final class Move {
        final DivisionModel$Division div;
        final Long source;
        volatile boolean changed;

        Move(DivisionModel$Division div, long source) {
            this.div = div;
            this.source = source == 0 ? null : Long.valueOf(source);
        }
    }

    private static final class PlanMember {
        final Object relief, blocked;
        final boolean hadRelief, hadBlocked, paused;

        PlanMember(BattlePlans$Plan p, Long id) {
            hadRelief = p.relief != null && p.relief.containsKey(id);
            hadBlocked = p.blockedReasons != null && p.blockedReasons.containsKey(id);
            relief = p.relief == null ? null : p.relief.get(id);
            blocked = p.blockedReasons == null ? null : p.blockedReasons.get(id);
            paused = p.pausedUnits != null && p.pausedUnits.contains(id);
        }
    }

    private static final class PlanDelta {
        final long armySlot;
        final boolean marine, endedLanding;
        final List<Long> before;
        final int preparedBefore, carryBefore;
        final String statusBefore;
        final Map<Long, PlanMember> removed = new LinkedHashMap<Long, PlanMember>();
        List<Long> after, afterUnits;
        Map reliefAfter, blockedAfter;
        Set pausedAfter;
        int preparedAfter, carryAfter, lastTurnAfter;
        boolean holdAfter;
        String statusAfter;

        PlanDelta(BattlePlans$Plan p, Map<Long, Move> moves) {
            armySlot = p.armySlot;
            marine = p.marine;
            endedLanding = Army378Ops.endedLanding(p);
            before = new ArrayList<Long>(p.units);
            preparedBefore = p.prepared;
            carryBefore = p.planningCarry376;
            statusBefore = p.status;
            for (Long id : before) {
                Move move = moves.get(id);
                if (move != null && move.source != null && armySlot == move.source)
                    removed.put(id, new PlanMember(p, id));
            }
        }

        boolean captureAfter(BattlePlans$Plan p, Set<Long> moved) {
            if (p.armySlot != armySlot || p.units == null) return false;
            removed.keySet().retainAll(moved);
            for (Object id : p.units) removed.remove(id);
            if (removed.isEmpty()) return false;
            after = p.units;
            afterUnits = new ArrayList<Long>(after);
            reliefAfter = p.relief;
            blockedAfter = p.blockedReasons;
            pausedAfter = p.pausedUnits;
            preparedAfter = p.prepared;
            carryAfter = p.planningCarry376;
            statusAfter = p.status;
            lastTurnAfter = p.lastTurn;
            holdAfter = p.holdUntilWar;
            return true;
        }

        void restore(BattlePlans$Plan p, Set<Long> back, Set<Long> assigned) {
            if (p.armySlot != armySlot || p.marine != marine || p.units == null || p.enabled || p.launched) return;
            boolean sameExecution = p.lastTurn == lastTurnAfter && p.holdUntilWar == holdAfter
                    && Objects.equals(p.status, statusAfter);
            boolean sameRoster = p.units == after && p.units.equals(afterUnits);
            Set<Long> add = new HashSet<Long>();
            for (Long id : removed.keySet()) {
                if (back.contains(id) && assigned.add(id)) add.add(id);
            }
            if (add.isEmpty()) return;
            List<Long> merged = merge(p.units, add);
            p.units = new CopyOnWriteArrayList<Long>(merged);
            if (sameExecution) {
                for (Long id : add) {
                    PlanMember member = removed.get(id);
                    if (member.hadRelief && p.relief != null && p.relief == reliefAfter
                            && !p.relief.containsKey(id)) p.relief.put(id, member.relief);
                    if (member.hadBlocked && p.blockedReasons != null && p.blockedReasons == blockedAfter
                            && !p.blockedReasons.containsKey(id)) p.blockedReasons.put(id, member.blocked);
                    if (member.paused && p.pausedUnits != null && p.pausedUnits == pausedAfter) p.pausedUnits.add(id);
                }
            }
            if (!sameExecution || !sameRoster || p.prepared != preparedAfter || p.planningCarry376 != carryAfter) return;
            if (!Objects.equals(statusBefore, statusAfter)) p.status = statusBefore;
            // 已完成的登陆沿用普通同步的清理结果。
            if (!endedLanding && (preparedBefore != preparedAfter || carryBefore != carryAfter)
                    && merged.size() == before.size() && new HashSet<Long>(merged).containsAll(before)) {
                p.prepared = preparedBefore;
                p.planningCarry376 = carryBefore;
            }
        }

        private List<Long> merge(List<Long> units, Set<Long> add) {
            // 只插入本次移出的师。现有成员即使换过顺序，也保留现在的相对位置。
            Set<Long> current = new HashSet<Long>(units);
            Map<Long, List<Long>> insertBefore = new HashMap<Long, List<Long>>();
            List<Long> tail = new ArrayList<Long>();
            Long lastAnchor = null;
            for (Long id : before) {
                if (current.contains(id)) {
                    if (!tail.isEmpty()) {
                        insertBefore.put(id, tail);
                        tail = new ArrayList<Long>();
                    }
                    lastAnchor = id;
                } else if (add.contains(id)) {
                    tail.add(id);
                }
            }
            List<Long> merged = new ArrayList<Long>(units.size() + add.size());
            for (Long id : units) {
                List<Long> insert = insertBefore.remove(id);
                if (insert != null) merged.addAll(insert);
                merged.add(id);
                if (id.equals(lastAnchor)) {
                    merged.addAll(tail);
                    lastAnchor = null;
                    tail.clear();
                }
            }
            merged.addAll(tail);
            return merged;
        }
    }

    private static final class Undo {
        final Game game;
        final int civ, turn;
        final DivisionModel$State st;
        final Long target;
        final Map<Long, Move> moves = new LinkedHashMap<Long, Move>();
        final Map<BattlePlans$Plan, PlanDelta> plans = new IdentityHashMap<BattlePlans$Plan, PlanDelta>();
        Map members;
        long at;

        Undo(Army378Ops$Selection s, long target) {
            game = s.game;
            civ = s.civ;
            turn = s.turn;
            st = s.st;
            this.target = target;
        }

        void captureBefore(Army378Ops$Selection s) {
            for (Object o : s.units) {
                Army378Ops$Unit unit = (Army378Ops$Unit) o;
                if (unit.source != target && unit.unchanged(st))
                    moves.put(unit.id, new Move(unit.div, unit.source));
            }
            if (moves.isEmpty()) return;
            for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                if (p.units == null) continue;
                if (p.enabled || (p.launched && !Army378Ops.endedLanding(p))) {
                    for (Object id : p.units) moves.remove(id);
                } else if (p.armySlot != target && st.armySlots.containsKey(p.armySlot)) {
                    for (Object id : p.units) {
                        Move move = moves.get(id);
                        if (move == null || move.source == null || p.armySlot != move.source) continue;
                        plans.put(p, new PlanDelta(p, moves));
                        break;
                    }
                }
            }
        }

        void captureAfter() {
            members = st.armyMembers;
            for (Iterator<Long> i = moves.keySet().iterator(); i.hasNext();) {
                if (!target.equals(members.get(i.next()))) i.remove();
            }
            for (Iterator<Map.Entry<BattlePlans$Plan, PlanDelta>> i = plans.entrySet().iterator(); i.hasNext();) {
                Map.Entry<BattlePlans$Plan, PlanDelta> e = i.next();
                if (!e.getValue().captureAfter(e.getKey(), moves.keySet())) i.remove();
            }
            at = System.nanoTime();
        }

        boolean live() {
            return System.nanoTime() - at < UNDO_NS && game == CFG.game && turn == Game_Calendar.TURN_ID
                    && civ == FrontRoster.country() && st == Army379.state() && st.armyMembers == members
                    && st.armySlots != null && st.armySlots.containsKey(target);
        }

        int restore() {
            if (st.battlePlans == null) return 0;
            Set<Long> back = new HashSet<Long>();
            for (Map.Entry<Long, Move> e : moves.entrySet()) {
                Long id = e.getKey();
                Move move = e.getValue();
                if (!move.changed && target.equals(members.get(id)) && move.div.men > 0
                        && DivisionModel.find(st, id) == move.div
                        && (move.source == null || st.armySlots.containsKey(move.source))) back.add(id);
            }
            if (back.isEmpty()) return 0;
            Set<Long> assigned = new HashSet<Long>();
            for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                if (p.units == null) continue;
                for (Object id : p.units) {
                    if (!back.contains(id)) continue;
                    // 师后来已分给另一个集团军的计划，保留后来的分配与命令。
                    Long source = moves.get(id).source;
                    if (source == null || p.armySlot != source) back.remove(id);
                    else assigned.add((Long) id);
                }
            }
            if (back.isEmpty()) return 0;
            Set<Long> slots = new HashSet<Long>();
            slots.add(target);
            for (Long id : back) {
                Long source = moves.get(id).source;
                if (source == null) members.remove(id);
                else {
                    members.put(id, source);
                    slots.add(source);
                }
            }
            // ArmySlots.sync 会从计划给所有师回写归属，这里只刷新本次受影响的计数。
            for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                PlanDelta delta = plans.get(p);
                if (delta != null) delta.restore(p, back, assigned);
                if (slots.contains(p.armySlot)) p.armyCount = Command375.armyDivisions(st, p.armySlot);
            }
            if (ArmyDesk.s == st) ArmyDesk.dirty = true;
            Hoi4Hud.invalidateAlerts();
            return back.size();
        }
    }

    static int assign(Army378Ops$Selection s, long target) {
        synchronized (PhaseSettlement.class) {
            if (s == null || target <= 0 || !s.current() || s.st == null || s.st.armyMembers == null
                    || s.st.armySlots == null || s.st.battlePlans == null)
                return Army378Ops.assignFromMap(s, target);
            Undo u = new Undo(s, target);
            u.captureBefore(s);
            int count = Army378Ops.assignFromMap(s, target);
            if (count > 0) {
                synchronized (s.st.armyMembers) {
                    u.captureAfter();
                    last = u.moves.isEmpty() ? null : u;
                }
            }
            return count;
        }
    }

    static boolean live() {
        return token() != null;
    }

    static Object token() {
        if (last == null) return null;
        synchronized (PhaseSettlement.class) {
            if (last != null && !last.live()) last = null;
            return last;
        }
    }

    static void undo() {
        undo(token());
    }

    static void undo(Object token) {
        if (token == null) return;
        synchronized (PhaseSettlement.class) {
            Undo u = last;
            if (u != token) return;
            synchronized (u.members) {
                last = null;
                if (!u.live()) return;
                int back = u.restore();
                FieldTouch.note(back > 0 ? "已撤销编入，" + back + " 个师回到原来的集团军（行军命令需重新下达）"
                        : "部队已变化，无法撤销");
            }
        }
    }

    // 名册锁内的写入回调不能再取结算锁。
    static void memberChanged(Map members, Object id) {
        Undo u = last;
        if (u == null || u.members != members) return;
        Move move = u.moves.get(id);
        if (move != null) move.changed = true;
    }

    static void membersCleared(Map members) {
        Undo u = last;
        if (u == null || u.members != members) return;
        for (Move move : u.moves.values()) move.changed = true;
    }
}
