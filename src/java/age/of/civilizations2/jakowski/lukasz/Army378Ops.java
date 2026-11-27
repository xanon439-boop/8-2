package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** 集团军详情中的师团调动。选择来源与回合绑定，确认前重新核对。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army378Ops {
    private Army378Ops() {}

    static final class Selection {
        final Game game = CFG.game;
        final int turn = Game_Calendar.TURN_ID;
        final int civ;
        final DivisionModel$State st;
        final List<Unit> units = new ArrayList<Unit>();
        DivisionUi$Panel panel;
        long slot;

        Selection(int civ, DivisionModel$State st) {
            this.civ = civ;
            this.st = st;
        }

        boolean current() {
            return game != null && game == CFG.game && turn == Game_Calendar.TURN_ID
                    && civ > 0 && civ == FrontRoster.country() && stateOf(civ) == st;
        }

        boolean onCard(DivisionModel$State state, long id) {
            return state == st && id != 0 && id == slot && panel != null && panel == ArmyDesk.panel
                    && id == ArmyDesk.slot && ArmyDesk.s == st && ArmyDesk.c == civ
                    && current() && st.armySlots != null && st.armySlots.containsKey(id);
        }
    }

    private static final class Unit {
        final DivisionModel$Division div;
        final Long id;
        final long source;

        Unit(DivisionModel$State st, DivisionModel$Division div) {
            this.div = div;
            this.id = div.id;
            this.source = armyOf(st, id);
        }

        boolean unchanged(DivisionModel$State st) {
            return div.men > 0 && armyOf(st, id) == source
                    && DivisionModel.find(st, id) == div
                    && (source == 0 || st.armySlots.containsKey(source));
        }
    }

    private static Selection saved;
    /** v379：地图上框选后直接点底栏集团军卡片编入（不经过操作台）。 */
    static final long MAP = -1L;

    static int assignFromMap(long target) {
        Selection s = fromMap();
        if (s == null) {
            FieldTouch.note("没有可编入的师");
            return 0;
        }
        s.slot = MAP;
        return commit(s, target);
    }

    // 读取现存状态，避免在绘制或已失效菜单中调用 state() 新建部队数据。
    private static DivisionModel$State stateOf(int civ) {
        try {
            Civilization c = CFG.game.getCiv(civ);
            return c == null || c.civGameData == null ? null : c.civGameData.divisionState;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static long armyOf(DivisionModel$State st, Long id) {
        Object a = st.armyMembers.get(id);
        return a instanceof Long ? ((Long) a).longValue() : 0L;
    }

    /** 地图点卡前取框选名单。原版随后会把 FieldTouch.units 换成目标集团军的成员。 */
    static Selection fromMap() {
        try {
            int c = FrontRoster.country();
            if (c <= 0 || FieldTouch.units.isEmpty() || CFG.game != FieldTouch.game
                    || FieldTouch.civ != c || FieldTouch.turn != Game_Calendar.TURN_ID
                    || !FieldTouch.context()) return null;
            DivisionModel$State st = stateOf(c);
            if (st == null || st.armyMembers == null || st.armySlots == null) return null;
            Selection s = new Selection(c, st);
            for (Object o : FieldTouch.units) {
                if (!(o instanceof Long)) continue;
                DivisionModel$Division d = DivisionModel.find(st, (Long) o);
                if (d != null && d.men > 0) s.units.add(new Unit(st, d));
            }
            return s.units.isEmpty() ? null : s;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static Selection fromDesk() {
        Selection s = saved;
        return s != null && s.onCard(ArmyDesk.s, ArmyDesk.slot) ? s : null;
    }

    static void bind(Selection s, long slot) {
        saved = null;
        if (s == null || !s.current() || ArmyDesk.s != s.st || ArmyDesk.c != s.civ
                || ArmyDesk.panel == null || slot != ArmyDesk.slot || slot == 0
                || !s.st.armySlots.containsKey(slot)) return;
        s.slot = slot;
        s.panel = ArmyDesk.panel;
        saved = s;
    }

    static void boxed() {
        if (ArmyDesk.panel != null) bind(fromMap(), ArmyDesk.slot);
    }

    static void clear() {
        saved = null;
    }

    static int selectedCount(DivisionModel$State st, long slot) {
        Selection s = saved;
        if (s == null) return 0;
        if (!s.onCard(st, slot)) {
            clear();
            return 0;
        }
        int count = 0;
        for (int i = 0; i < s.units.size(); i++) {
            Unit u = s.units.get(i);
            if (u.source != slot && u.div.men > 0 && armyOf(st, u.id) == u.source) count++;
        }
        return count;
    }

    static int moveSelected(DivisionModel$State st, long slot) {
        Selection s = saved;
        if (s == null || !s.onCard(st, slot)) {
            clear();
            return 0;
        }
        return commit(s, slot);
    }

    // 旧分配面板和详情面板共用：执行中的陆军计划或仍锁定的登陆计划。
    static Set<Long> transferLocks(DivisionModel$State st) {
        Set<Long> locked = new LinkedHashSet<Long>();
        if (st.battlePlans == null) return locked;
        for (Object o : st.battlePlans) {
            if (!(o instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan p = (BattlePlans$Plan) o;
            if (p.units != null && (p.enabled || Assignments.locked(p))) locked.addAll(p.units);
        }
        return locked;
    }

    private static int commit(Selection s, long target) {
        if (!s.current()) {
            FieldTouch.note("国家或回合已变化，请重新选择");
            return 0;
        }
        // 回合结算使用相同的锁。先校验整批，再改名册及由旧计划签发的命令。
        synchronized (PhaseSettlement.class) {
            DivisionModel$State st = s.st;
            if ((s.slot != MAP && !s.onCard(st, s.slot)) || st.armyMembers == null || st.battlePlans == null
                    || st.orders == null || (target != 0 && !st.armySlots.containsKey(target))) {
                FieldTouch.note("部队或集团军已变化，请重新选择");
                return 0;
            }
            Set<Long> want = new LinkedHashSet<Long>();
            for (Unit u : s.units) {
                if (u.source != target && u.unchanged(st)) want.add(u.id);
            }
            if (want.isEmpty()) {
                FieldTouch.note("没有可调动的师");
                return 0;
            }
            int requested = want.size();
            want.removeAll(transferLocks(st));
            int blocked = requested - want.size();
            if (want.isEmpty()) {
                FieldTouch.note("所选师正在执行计划，请先暂停计划");
                return 0;
            }
            if (target != 0 && want.size() > Command375.ARMY_LIMIT
                    - Command375.armyDivisions(st, target)) {
                FieldTouch.note("所选师数超过集团军剩余名额，请减少选择");
                return 0;
            }
            for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                if ((target != 0 && p.armySlot == target) || p.units == null
                        || Collections.disjoint(p.units, want)) continue;
                List<Long> rest = new ArrayList<Long>(p.units);
                rest.removeAll(want);
                p.units = new CopyOnWriteArrayList<Long>(rest);
                if (p.relief != null) p.relief.keySet().removeAll(want);
                if (p.blockedReasons != null) p.blockedReasons.keySet().removeAll(want);
                if (p.pausedUnits != null) p.pausedUnits.removeAll(want);
                if (rest.isEmpty()) {
                    p.prepared = p.planningCarry376 = 0;
                    p.enabled = false;
                    p.status = "未分配师团";
                }
            }
            for (Long id : want) {
                if (target == 0) st.armyMembers.remove(id);
                else st.armyMembers.put(id, target);
            }
            PlanOrders.cancelTransferred(st, want);
            ArmySlots.changed(st);
            Hoi4Hud.invalidateAlerts();
            String msg = target == 0 ? "已移出 " + want.size() + " 个师"
                    : "已编入 " + Command375.armyName(st, target) + " " + want.size() + " 个师";
            if (blocked > 0) msg += "，" + blocked + " 个师正在执行计划";
            FieldTouch.note(msg);
            return want.size();
        }
    }

    static void divisionMenu(final DivisionModel$State st, final long slot, final DivisionModel$Division d) {
        int c = FrontRoster.country();
        if (c <= 0 || st == null || d == null || d.men <= 0 || st.armyMembers == null) return;
        final Selection s = new Selection(c, st);
        s.slot = slot;
        s.panel = ArmyDesk.panel;
        if (!s.onCard(st, slot) || armyOf(st, d.id) != slot || DivisionModel.find(st, d.id) != d) return;
        s.units.add(new Unit(st, d));
        List<String> labels = new ArrayList<String>();
        final List<Long> targets = new ArrayList<Long>();
        labels.add("移出集团军（转为空闲）");
        targets.add(0L);
        for (Object a0 : Command375.armies(st)) {
            if (!(a0 instanceof Long)) continue;
            long a = (Long) a0;
            if (a == slot) continue;
            labels.add("调往 " + Command375.armyName(st, a) + " · " + Command375.armyDivisions(st, a) + "/" + Command375.ARMY_LIMIT);
            targets.add(a);
        }
        String dn = d.name == null || d.name.isEmpty() ? "师 #" + d.id : d.name;
        OrderMenu.show(dn, labels, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i >= 0 && i < targets.size()) commit(s, targets.get(i));
            }
        }, null);
    }
}
