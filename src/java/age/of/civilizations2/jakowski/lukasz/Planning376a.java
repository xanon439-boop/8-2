package age.of.civilizations2.jakowski.lukasz;

/** 登陆计划的每回合进度保留四位小数；完成、撤销和重划均使用同一份进度。 */
final class Planning376a {
    private static final int SCALE = 10000;

    private Planning376a() {}

    static int advance(int civ, BattlePlans$Plan plan, int required, int carry) {
        double speed = 0;
        try {
            String id = plan.generalId;
            if (plan.armySlot > 0 && DivisionRuntime.active(civ)) {
                DivisionModel$State st = DivisionRuntime.state(civ);
                Long slot = Long.valueOf(plan.armySlot);
                if (st.armySlots != null && st.armySlots.containsKey(slot)) {
                    Object assigned = st.armySlots.get(slot);
                    id = assigned instanceof String ? (String) assigned : null;
                }
            }
            Generals$General g = id == null || id.isEmpty() ? null : Gen378.general(civ, id);
            if (g != null && !Double.isNaN(g.planningSpeed) && !Double.isInfinite(g.planningSpeed))
                speed = Math.max(-0.3, Math.min(Gen378.managed(civ, id) ? 0.8 : 0.6, g.planningSpeed));
        } catch (RuntimeException ignored) {
            // 无法读取旧档的指挥官时仍按原速准备。
        }
        int work = SCALE + (int) Math.round(SCALE * speed);
        if (carry >= 0 && carry < SCALE) work += carry;
        plan.prepared = (int) Math.min(required, (long) Math.max(0, plan.prepared) + work / SCALE);
        return plan.prepared >= required ? 0 : work % SCALE;
    }

    static Long snapshot(BattlePlans$Plan plan, int carry) {
        return Long.valueOf(((long) plan.prepared << 32) | (carry & 0xffffffffL));
    }

    static int restore(BattlePlans$Plan plan, Long saved) {
        long word = saved.longValue();
        plan.prepared = (int) (word >> 32);
        return (int) word;
    }
}
