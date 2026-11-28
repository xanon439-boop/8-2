package age.of.civilizations2.jakowski.lukasz;

/** 标准编制以内保留全部指挥加成，超编 0% 至 20% 之间线性衰减。 */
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

    /** 拆成多条战线的集团军使用同一名册，旧档独立战线使用自身师数。 */
    static int count(DivisionModel$State state, Long slot, BattlePlans$Plan plan) {
        if (state != null && slot != null && state.armyMembers != null)
            return CommandStrength376a.count(state, slot.longValue());
        if (plan != null) return ArmySlots.size(plan);
        return state != null && state.divisions != null ? state.divisions.size() : 0;
    }

    static double planWeight(int civ, BattlePlans$Plan plan) {
        if (plan.armySlot > 0 && DivisionRuntime.active(civ))
            return efficiency(count(DivisionRuntime.state(civ), Long.valueOf(plan.armySlot), plan));
        return efficiency(ArmySlots.size(plan));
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
}
