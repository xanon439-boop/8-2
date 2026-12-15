package age.of.civilizations2.jakowski.lukasz;

/** Read-only helpers for the front-line popup. Only called on open and selection. */
final class PlanReadout399s19 {
    private PlanReadout399s19() {}

    private static boolean ordinary(BattlePlans$Plan plan) {
        return plan != null && plan.marshalGroup389 == 0 && !plan.marine && !plan.fallback
                && plan.front != null && !plan.front.isEmpty();
    }

    static boolean rosterFirst(BattlePlans$Plan plan) {
        return ordinary(plan) && plan.units != null && plan.units.isEmpty();
    }

    static boolean canAppend(BattlePlans$Plan plan) {
        return ordinary(plan) && plan.goals != null && !plan.goals.isEmpty();
    }

    static String title(BattlePlans$Plan plan, DivisionModel$State state, String status) {
        if (plan == null) return "前线";
        Object number = state == null || state.armyNumbers == null ? null
                : state.armyNumbers.get(Long.valueOf(plan.armySlot));
        StringBuilder text = new StringBuilder(64);
        if (number instanceof Number) text.append("第").append(number).append("集团军 · ");
        text.append("前线 #").append(plan.id).append('\n');
        int units = plan.units == null ? 0 : plan.units.size();
        text.append(units).append(" 师 · ");
        if (rosterFirst(plan) && !plan.enabled) {
            text.append("待分配部队");
        } else {
            if (status == null || status.isEmpty()) status = plan.enabled ? "执行中" : "待命";
            status = status.replace('\n', ' ').replace('\r', ' ');
            if (status.codePointCount(0, status.length()) > 16) {
                status = status.substring(0, status.offsetByCodePoints(0, 15)) + "…";
            }
            text.append(status);
        }
        if (canAppend(plan)) {
            int ready = Math.max(0, Math.min(30, plan.ready398t));
            int later = plan.stages == null ? 0 : plan.stages.size();
            text.append("\n准备加成 ").append(ready).append("% / 30% · 后续 ").append(later).append(" 阶段");
        }
        return text.toString();
    }
}
