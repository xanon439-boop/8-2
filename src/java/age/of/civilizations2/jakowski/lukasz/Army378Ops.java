package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** v378：集团军详情面板里的师进出（HOI4 里在集团军之间拖师）。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army378Ops {
    private Army378Ops() {}

    /** 把师编入 target（0 = 移出集团军，转为空闲）。正在执行的计划里的师跳过。返回实际调动数。 */
    static int move(DivisionModel$State st, Collection<Long> ids, long target) {
        if (st == null || ids == null || ids.isEmpty() || st.armyMembers == null) return 0;
        Set<Long> want = new LinkedHashSet<Long>();
        for (Long id : ids) if (id != null && DivisionModel.find(st, id) != null) want.add(id);
        Set<Long> blocked = new LinkedHashSet<Long>();
        if (st.battlePlans != null) {
            for (Object o : new ArrayList(st.battlePlans)) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan pl = (BattlePlans$Plan) o;
                if (pl.units == null || java.util.Collections.disjoint(pl.units, want)) continue;
                if (target != 0 && pl.armySlot == target) continue;
                if (Assignments.locked(pl)) {
                    for (Object u : pl.units) if (want.contains(u)) blocked.add((Long) u);
                    continue;
                }
                List rest = new ArrayList(pl.units);
                rest.removeAll(want);
                Assignments.set(st, pl, rest);
            }
        }
        want.removeAll(blocked);
        for (Long id : want) {
            if (target == 0) st.armyMembers.remove(id);
            else st.armyMembers.put(id, target);
        }
        ArmySlots.changed(st);
        try {
            ArmyDesk.refresh();
        } catch (RuntimeException ignored) {}
        String msg = target == 0 ? "已移出 " + want.size() + " 个师" : "已编入 " + Command375.armyName(st, target) + " " + want.size() + " 个师";
        if (!blocked.isEmpty()) msg += "，" + blocked.size() + " 个师在执行中的计划里，先暂停该计划";
        if (target != 0 && Command375.armyDivisions(st, target) > Command375.ARMY_LIMIT) msg += " · 已超编";
        FieldTouch.note(msg);
        return want.size();
    }

    /** 点详情面板里的师：移出，或调往别的集团军。 */
    static void divisionMenu(final DivisionModel$State st, final long slot, final DivisionModel$Division d) {
        final List<String> labels = new ArrayList<String>();
        final List<Long> targets = new ArrayList<Long>();
        labels.add("移出集团军（转为空闲）");
        targets.add(0L);
        for (Long a : Command375.armies(st)) {
            if (a == null || a == slot) continue;
            labels.add("调往 " + Command375.armyName(st, a) + " · " + Command375.armyDivisions(st, a) + "/" + Command375.ARMY_LIMIT);
            targets.add(a);
        }
        String dn = d.name == null || d.name.isEmpty() ? "师 #" + d.id : d.name;
        final List<Long> one = new ArrayList<Long>();
        one.add(d.id);
        OrderMenu.show(dn, labels, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= targets.size()) return;
                try {
                    move(st, one, targets.get(i));
                } catch (RuntimeException ex) {
                    FieldTouch.note("调动失败");
                }
            }
        }, null);
    }

    /** 当前框选的师（本国的）。 */
    static List<Long> selected(DivisionModel$State st) {
        List<Long> out = new ArrayList<Long>();
        try {
            for (Object o : FieldTouch.units) if (o instanceof Long && DivisionModel.find(st, (Long) o) != null) out.add((Long) o);
        } catch (RuntimeException ignored) {}
        return out;
    }
}
