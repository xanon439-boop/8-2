package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * v377：开局自动编成（HOI4 开局师团已在集团军里，配好将领，多个集团军再编成集团军群并配元帅）。
 *
 * 触发：玩家国家进入地图、本国还从未建过集团军（armySlots 为空且 lastArmyNumber == 0）时，执行一次。
 * 之后玩家自己解散全部集团军也不会再自动编，旧存档已有集团军的同样不动。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Command377 {
    private Command377() {}

    private static final WeakHashMap<DivisionModel$State, Boolean> DONE = new WeakHashMap<DivisionModel$State, Boolean>();

    private static final class Unit {
        long id;
        int province;
        long x, y;
    }

    /** 每帧在集团军栏绘制前调用，开销只是一次哈希查找。 */
    static void tick() {
        try {
            if (CFG.game == null || CFG.menuManager == null || !CFG.menuManager.getInGameView()) return;
            Civilization c = CFG.game.getCurrentCiv();
            if (c == null) return;
            int civ = c.getCivID();
            if (civ <= 0 || !DivisionRuntime.active(civ)) return;
            DivisionModel$State st = DivisionRuntime.state(civ);
            if (st == null || DONE.containsKey(st)) return;
            if (st.armySlots == null || st.armyMembers == null || st.divisions == null) return;
            // 存档里已经有过集团军：保持玩家自己的编制。
            if (!st.armySlots.isEmpty() || st.lastArmyNumber > 0) { DONE.put(st, Boolean.TRUE); return; }
            // 师团还没生成（开局头几帧）时不记完成，等有师再编。
            if (organize(civ, st)) DONE.put(st, Boolean.TRUE);
        } catch (RuntimeException ex) {
            // 编成失败不影响游戏，玩家仍可手动建集团军。
        }
    }

    static boolean organize(int civ, DivisionModel$State st) {
        Set<Long> planned = new HashSet<Long>();
        if (st.battlePlans != null) for (Object o : st.battlePlans) {
            if (!(o instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan p = (BattlePlans$Plan) o;
            if (p.units != null) for (Object u : p.units) if (u instanceof Long) planned.add((Long) u);
        }
        List<Unit> left = new ArrayList<Unit>();
        for (Object o : st.divisions) {
            if (!(o instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d.province < 0 || planned.contains(d.id) || st.armyMembers.containsKey(d.id)) continue;
            Province p = FrontlineRules.province(d.province);
            if (p == null || p.getSeaProvince()) continue;
            Unit u = new Unit();
            u.id = d.id;
            u.province = d.province;
            u.x = (long) p.getMinX() + p.getCenterX();
            u.y = (long) p.getMinY() + p.getCenterY();
            left.add(u);
        }
        if (left.isEmpty()) return false;

        int lim = Command375.ARMY_LIMIT;
        int armies = (left.size() + lim - 1) / lim;
        int size = (left.size() + armies - 1) / armies;

        // 将领：KR 名单里的将领按技能从高到低；不够时用未当元帅的元帅顶上。
        List<Command375$Cmd> gens = Command375.sorted(Command375.roster(civ, 'G'));
        List<Command375$Cmd> marshals = Command375.sorted(Command375.roster(civ, 'F'));
        int groupsNeeded = armies >= 2 ? (armies + Command375.GROUP_LIMIT - 1) / Command375.GROUP_LIMIT : 0;
        List<Command375$Cmd> spare = new ArrayList<Command375$Cmd>();
        for (int i = groupsNeeded; i < marshals.size(); i++) spare.add(marshals.get(i));
        List<Command375$Cmd> pool = new ArrayList<Command375$Cmd>(gens);
        pool.addAll(spare);
        int nextGen = 0;

        List<Long> slots = new ArrayList<Long>();
        while (!left.isEmpty()) {
            // 种子：离剩余师团重心最远的那个师（先把边缘的编走，集团军按地域成块）。
            long cx = 0, cy = 0;
            for (Unit u : left) { cx += u.x; cy += u.y; }
            cx /= left.size();
            cy /= left.size();
            Unit seed = left.get(0);
            long best = -1;
            for (Unit u : left) {
                long dd = sq(u.x - cx) + sq(u.y - cy);
                if (dd > best) { best = dd; seed = u; }
            }
            final long sx = seed.x, sy = seed.y;
            java.util.Collections.sort(left, new java.util.Comparator<Unit>() {
                public int compare(Unit a, Unit b) {
                    long da = sq(a.x - sx) + sq(a.y - sy), db = sq(b.x - sx) + sq(b.y - sy);
                    return da < db ? -1 : da > db ? 1 : (a.province - b.province);
                }
            });
            int take = Math.min(size, left.size());
            // 同一省的师不拆到两个集团军里（超出部分并入，不超过满编）。
            int edge = left.get(take - 1).province;
            while (take < left.size() && take < lim && left.get(take).province == edge) take++;
            long slot = ArmySlots.add(st);
            for (int i = 0; i < take; i++) st.armyMembers.put(left.get(i).id, slot);
            left.subList(0, take).clear();
            slots.add(slot);
            while (nextGen < pool.size()) {
                Command375$Cmd g = pool.get(nextGen++);
                if (ArmySlots.appoint(civ, st, slot, g.id)) break;
            }
        }
        ArmySlots.changed(st);

        if (groupsNeeded > 0) {
            Command375$State cs = Command375.state(civ);
            if (cs != null) {
                int at = 0;
                for (int k = 0; k < groupsNeeded; k++) {
                    Command375$Group g = new Command375$Group();
                    g.id = cs.next++;
                    g.name = "第 " + (k + 1) + " 集团军群";
                    if (k < marshals.size()) g.marshal = marshals.get(k).id;
                    int per = (slots.size() - at + (groupsNeeded - k) - 1) / (groupsNeeded - k);
                    for (int i = 0; i < per && at < slots.size(); i++) g.armies.add(slots.get(at++));
                    cs.groups.add(g);
                }
            }
        }
        try {
            ArmyDesk.refresh();
        } catch (RuntimeException ignored) {}
        try {
            FieldTouch.note("已按开局部署编成 " + slots.size() + " 个集团军" + (groupsNeeded > 0 ? "、" + groupsNeeded + " 个集团军群" : ""));
        } catch (RuntimeException ignored) {}
        return true;
    }

    private static long sq(long v) {
        return v * v;
    }
}
