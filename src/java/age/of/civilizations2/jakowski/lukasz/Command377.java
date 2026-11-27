package age.of.civilizations2.jakowski.lukasz;

import java.util.WeakHashMap;

/**
 * v377b：照 HOI4，开局底部就有一个空集团军框（空将领头像、0/24），师不自动编进去，由玩家自己加、自己任命将领。
 *
 * 触发：玩家国家进入地图、本国还从未建过集团军（armySlots 为空且 lastArmyNumber == 0）时，建一次。
 * 已有集团军的旧存档不动；建过之后不再重复建。
 */
final class Command377 {
    private Command377() {}

    private static final WeakHashMap<DivisionModel$State, Boolean> DONE = new WeakHashMap<DivisionModel$State, Boolean>();

    /** 每帧在集团军栏绘制前调用，开销只是一次哈希查找。 */
    static void tick() {
        try {
            if (CFG.game == null || CFG.menuManager == null || !CFG.menuManager.getInGameView()) return;
            Civilization c = CFG.game.getCurrentCiv();
            if (c == null) return;
            int civ = c.getCivID();
            if (civ <= 0 || !DivisionRuntime.active(civ)) return;
            DivisionModel$State st = DivisionRuntime.state(civ);
            if (st == null) return;
            try {
                Gen378.tick(civ, st);
            } catch (RuntimeException ignored) {}
            if (DONE.containsKey(st)) return;
            DONE.put(st, Boolean.TRUE);
            if (st.armySlots == null) ArmySlots.sync(st);
            if (st.armySlots == null || !st.armySlots.isEmpty() || st.lastArmyNumber > 0) return;
            ArmySlots.add(st);
            ArmySlots.changed(st);
            try {
                ArmyDesk.refresh();
            } catch (RuntimeException ignored) {}
        } catch (RuntimeException ex) {
            // 建不成不影响游戏，玩家仍可手动建集团军。
        }
    }
}
