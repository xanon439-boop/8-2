package age.of.civilizations2.jakowski.lukasz;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** 消息栏与地图使用同一份未编组野战师筛选。 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class Unassigned391 {
    private Unassigned391() {}
    private static final String TITLE = "未编入集团军的师";

    static Set<Long> roster(int civ) {
        Set<Long> result = new LinkedHashSet<>();
        if (civ <= 0 || !DivisionRuntime.active(civ)) return result;
        DivisionModel$State state = DivisionRuntime.state(civ);
        if (state == null || state.divisions == null) return result;
        Game game = CFG.game;
        for (Object item : state.divisions) {
            if (!(item instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d.id <= 0 || d.men <= 0 || d.province < 0 || d.province >= game.getProvincesSize()
                    || d.volunteerTransit343 > 0 || (d.volunteerFrom340 > 0 && d.volunteerFrom340 != civ)) continue;
            Object slot = state.armyMembers == null ? null : state.armyMembers.get(d.id);
            if (slot instanceof Long && ((Long) slot) > 0 && state.armySlots != null && state.armySlots.containsKey(slot)) continue;
            Province p = game.getProvince(d.province);
            if (p != null && !p.getSeaProvince() && p.getWasteland() < 0) result.add(d.id);
        }
        return result;
    }

    static void add(Map items, final int civ) {
        if (!Alert352.orders() || CFG.SPECTATOR_MODE) return;
        int count = roster(civ).size();
        if (count == 0) return;
        final Game origin = CFG.game;
        final int turn = Game_Calendar.TURN_ID;
        final DivisionModel$State saved = DivisionRuntime.state(civ);
        Alert352$Item row = new Alert352$Item(TITLE, Images.diplo_army, Images.messages_r);
        row.count = count;
        row.lines.add("点击选中全部 " + count + " 个未编组的现役师");
        row.action = new Runnable() { public void run() { select(origin, saved, turn, civ); } };
        items.put(TITLE, row);
    }

    static void select(Game origin, DivisionModel$State saved, int turn, int civ) {
        synchronized (PhaseSettlement.class) {
            if (origin == null || origin != CFG.game || turn != Game_Calendar.TURN_ID || CFG.SPECTATOR_MODE
                    || FrontRoster.country() != civ || !Alert352.orders() || DivisionRuntime.state(civ) != saved) return;
            Set<Long> ids = roster(civ);
            dirty();
            if (ids.isEmpty()) { FieldTouch.note("本国现役师均已编入集团军"); return; }
            if (SeaAreas.active()) { FieldTouch.note("请先完成或取消正在编辑的海区"); return; }
            if (SeaMap.controlsMap()) SeaMap.current.leave();
            if (Vol343.active()) Vol343.exit();
            if (ArmyDesk.panel != null) SlotStrip.leave();
            FieldTouch.cancel();
            FieldTouch.clear();
            FieldTouch.remember();
            FieldTouch.units.addAll(ids);
            FieldTouch.refreshSelection();
            CFG.setRender_3(true);
            FieldTouch.note("已选中 " + FieldTouch.units.size() + " 个未编入集团军的师");
        }
    }

    static void dirty() { Alert352.sampled = 0; }
}
