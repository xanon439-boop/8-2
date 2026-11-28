package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 标准编制以内保留全部指挥加成，超编 0% 至 20% 之间线性衰减。 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class ArmyLimit389 {
    private ArmyLimit389() {}

    static double efficiency(int count) {
        int limit = Generals.maxDivisions;
        if (count <= limit) return 1.0;
        if (limit <= 0) return 0.0;
        return Math.max(0L, 6L * limit - 5L * count) / (double) limit;
    }

    /** 从无将领时的倍率 1.0 插值，基础战力与基础消耗保持原值。 */
    static double scale(double full, double weight) {
        if (weight <= 0.0) return 1.0;
        if (weight >= 1.0) return full;
        return 1.0 + (full - 1.0) * weight;
    }

    static double adjust(double full, int count) {
        return scale(full, efficiency(count));
    }

    /** 将军、元帅与经验共同产生的倍率只衰减一次。 */
    static CommandStrength376a$Result result(String id, double full, int count) {
        double weight = efficiency(count);
        CommandStrength376a$Result r = new CommandStrength376a$Result(id, scale(full, weight));
        r.fullPower389 = full;
        r.weight389 = weight;
        return r;
    }

    static double withExperience(CommandStrength376a$Result r, double factor) {
        return scale(Math.max(0.5, r.fullPower389 * factor), r.weight389);
    }

    /** 只读名册。估算也可读取尚未转换成带计数映射的旧档。 */
    static int rosterCount(DivisionModel$State state, long slot) {
        Map members = state == null ? null : state.armyMembers;
        if (members == null) return 0;
        if (members instanceof CommandStrength376a$Members)
            return ((CommandStrength376a$Members) members).count(slot);
        int count = 0;
        Long key = slot;
        for (Object value : members.values()) if (key.equals(value)) count++;
        return count;
    }

    private static boolean hasArmy(DivisionModel$State st, long slot) {
        return slot > 0 && st != null && st.armySlots != null && st.armySlots.containsKey(slot);
    }

    static int planCount(DivisionModel$State st, BattlePlans$Plan plan) {
        if (plan == null) return 0;
        if (hasArmy(st, plan.armySlot)) return rosterCount(st, plan.armySlot);
        return plan.units == null ? 0 : plan.units.size();
    }

    static int currentPlanCount(BattlePlans$Plan plan) {
        DivisionModel$State st = Army379.state();
        if (st == null || st.battlePlans == null || !st.battlePlans.contains(plan)) st = null;
        return planCount(st, plan);
    }

    static int count(int civ, DivisionModel$State st, Long slot, BattlePlans$Plan plan) {
        if (slot != null && hasArmy(st, slot)) return rosterCount(st, slot);
        if (plan != null) return planCount(st, plan);
        if (st == null || st.divisions == null || CountryControl.player(civ) >= 0) return 0;
        Set<Long> planned = null;
        if (st.battlePlans != null) for (Object item : st.battlePlans) {
            if (!(item instanceof BattlePlans$Plan)) continue;
            List<Long> units = ((BattlePlans$Plan) item).units;
            if (units == null || units.isEmpty()) continue;
            if (planned == null) planned = new HashSet<Long>();
            planned.addAll(units);
        }
        int count = 0;
        // 此分支只计算加成。达到零加成后无需继续遍历全国预备师。
        for (Object item : st.divisions) {
            if (!(item instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d.men <= 0 || (planned != null && planned.contains(d.id))) continue;
            Object army = st.armyMembers == null ? null : st.armyMembers.get(d.id);
            if (army instanceof Long && hasArmy(st, (Long) army)) continue;
            if (efficiency(++count) <= 0.0) break;
        }
        return count;
    }

    static double planWeight(int civ, BattlePlans$Plan plan) {
        DivisionModel$State st = plan.armySlot > 0 && DivisionRuntime.active(civ) ? DivisionRuntime.state(civ) : null;
        return efficiency(planCount(st, plan));
    }

    static double supply(int civ, DivisionModel$Division unit) {
        if (unit == null) return 1.0;
        BattlePlans$Plan plan = Generals.planFor(civ, unit.id);
        Generals$General general = plan == null ? null : Generals.get(plan.generalId);
        return general == null ? 1.0 : scale(Math.max(0.5, 1.0 + general.supplyUse), planWeight(civ, plan));
    }

    static String bonus(int count) {
        int tenths = (int) Math.round(1000.0 * efficiency(count));
        String percent = tenths % 10 == 0 ? String.valueOf(tenths / 10) : tenths / 10 + "." + tenths % 10;
        return "将领加成保留 " + percent + "%";
    }

    static String status(int count) {
        return count <= Generals.maxDivisions ? ""
                : " · 超编 " + (count - Generals.maxDivisions) + " 个，" + bonus(count);
    }

    static String preview(int current, int incoming, int selected, String stale) {
        String text = current + (long) incoming > Generals.maxDivisions
                ? bonus(current + incoming) + " · 编入 " : "点此编入 ";
        text += incoming + " 师";
        if (selected > incoming) text += " · 锁定 " + (selected - incoming);
        return text + stale;
    }

    /** 旧将领的预测只读已保存经验，初始等级用临时记录计算。 */
    static double[] estimateRecord(int civ, String id) {
        if (id == null || id.isEmpty() || Gen378.managed(civ, id)) return null;
        double[] saved = GeneralXp292.record(civ, id, false);
        if (saved != null) return saved;
        GeneralXp292.load();
        Integer level = (Integer) GeneralXp292.START_LEVEL.get(id);
        if (level == null || level <= 1 || level > GeneralXp292.LEVELS.length) return null;
        double[] seeded = new double[5];
        seeded[0] = GeneralXp292.LEVELS[level - 1];
        Generals$General general = Generals.get(id);
        seeded[general != null && general.defense > general.attack ? 2 : 1] = seeded[0];
        return seeded;
    }

    static void addOverloadAlerts(final int civ, List alerts) {
        if (!DivisionRuntime.active(civ)) return;
        final DivisionModel$State st = DivisionRuntime.state(civ);
        if (st == null) return;
        if (st.armySlots != null) for (Object entry : st.armySlots.keySet()) {
            if (!(entry instanceof Long) || (Long) entry <= 0) continue;
            final long slot = (Long) entry;
            int count = rosterCount(st, slot);
            if (count <= Generals.maxDivisions) continue;
            alerts.add(new Hoi4Hud$AlertItem(Command375.armyName(st, slot) + status(count),
                    IndustryUi$StockCard.DANGER, new Runnable() {
                        public void run() {
                            openArmy(civ, st, slot);
                        }
                    }));
        }
        if (st.battlePlans == null) return;
        for (Object item : st.battlePlans) {
            if (!(item instanceof BattlePlans$Plan)) continue;
            final BattlePlans$Plan plan = (BattlePlans$Plan) item;
            if (hasArmy(st, plan.armySlot) || planCount(st, plan) <= Generals.maxDivisions) continue;
            alerts.add(new Hoi4Hud$AlertItem("独立战线 #" + plan.id + status(planCount(st, plan)),
                    IndustryUi$StockCard.DANGER, new Runnable() {
                        public void run() {
                            if (!current(civ, st) || !st.battlePlans.contains(plan)) return;
                            int province = Hoi4Hud.activeProvinceFor(civ);
                            if (province < 0) return;
                            BattlePlans.selectedPlanId = plan.id;
                            DivisionUi.open(13, civ, province);
                        }
                    }));
        }
    }

    private static boolean current(int civ, DivisionModel$State st) {
        return civ == FrontRoster.country() && st != null && st == Army379.state();
    }

    private static void openArmy(int civ, DivisionModel$State st, long slot) {
        if (!current(civ, st) || !hasArmy(st, slot)) {
            FieldTouch.note("集团军或国家已变化");
            return;
        }
        if (ArmyDesk.panel == null || ArmyDesk.s != st || !ArmyDesk.active()) {
            int province = Hoi4Hud.activeProvinceFor(civ);
            if (province >= 0) ArmyDesk.open(DivisionUi.open(13, civ, province));
        }
        if (ArmyDesk.panel != null && ArmyDesk.s == st) {
            ArmyAllocation.cancel();
            Army378Ops.clear();
            ArmyDesk.clearMode();
            ArmyDesk.select(slot, null);
            CFG.setRender_3(true);
        }
    }

    static void planOverloadRow(final DivisionUi$Panel panel, final BattlePlans$Plan plan) {
        final DivisionModel$State st = panel.data();
        int count = planCount(st, plan);
        if (count <= Generals.maxDivisions) return;
        final int civ = panel.c;
        final long slot = plan.armySlot;
        if (hasArmy(st, slot)) {
            panel.text("全军 " + count + "/" + Generals.maxDivisions + status(count));
            panel.text("从集团军名册移出 " + (count - Generals.maxDivisions) + " 师可恢复加成，预备师也计入编制");
            panel.button("打开集团军名册 ›", new Runnable() {
                public void run() {
                    openArmy(civ, st, slot);
                }
            });
            return;
        }
        panel.text("独立战线 " + count + "/" + Generals.maxDivisions + status(count));
        if (locked(plan)) {
            panel.text("先暂停计划，再精简独立战线");
            return;
        }
        final Game game = CFG.game;
        final int turn = Game_Calendar.TURN_ID;
        panel.button("精简独立战线至 " + Generals.maxDivisions + " 师", new Runnable() {
            public void run() {
                synchronized (PhaseSettlement.class) {
                    if (game != CFG.game || turn != Game_Calendar.TURN_ID || !current(civ, st)
                            || st.battlePlans == null || !st.battlePlans.contains(plan) || hasArmy(st, plan.armySlot)
                            || locked(plan)) {
                        FieldTouch.note("战线或回合已变化，请重新打开");
                        return;
                    }
                    int limit = Generals.maxDivisions;
                    if (plan.units != null && limit > 0 && plan.units.size() > limit) {
                        List<Long> keep = new ArrayList<Long>(plan.units).subList(0, limit);
                        BattlePlans.assign(st, plan, keep);
                        Hoi4Hud.invalidateAlerts();
                    }
                    FieldTouch.note(planCount(st, plan) <= limit ? "独立战线已恢复标准编制" : "无法精简，请先暂停计划");
                    panel.rebuild();
                }
            }
        });
    }

    private static boolean locked(BattlePlans$Plan plan) {
        return plan.enabled || (plan.launched && !Army378Ops.endedLanding(plan));
    }
}
