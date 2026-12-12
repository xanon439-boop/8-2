package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.Set;

/** 改编与调动的权限不同。代管已抵达的师可以调动，但不转移兵员和装备的所有权。 */
final class ArmyRules399s9c {
    static boolean own(DivisionModel.Division d) {
        return d.volunteerFrom340 <= 0 && d.volunteerTransit343 <= 0;
    }

    // RefitTransfer 持有国家锁。开局免计员额随编制缩减，不返还事件人力。
    static void release(DivisionModel.Division d, DivisionModel.Resources world,
                        IndustryRules.Country country, int removed) {
        Integer allowance = country == null || country.openingFree321 == null
                ? null : (Integer)country.openingFree321.get(d.id);
        if (allowance == null) {
            world.manpower(-removed);
            return;
        }
        Civilization civ = ((DivisionRuntime.World)world).civ();
        ManpowerSupport.available(civ);
        int free = Math.max(0, Math.min(allowance, d.men) - (d.men - removed));
        if (removed > free) world.manpower(free - removed);
        Save_Civ_GameData data = civ.civGameData;
        data.mpCommitted = Math.max(0L, data.mpCommitted - free);
    }

    // 成功提交新编制后按新上限清算免计和预付；不在装备预检阶段改变额度。
    static void settle(DivisionModel.Division d, DivisionModel.Resources world, IndustryRules.Country country) {
        if (country != null && country.openingFree321 != null
                && (country.openingFree321.containsKey(d.id)
                || country.openingPrepaid321 != null && country.openingPrepaid321.containsKey(d.id))) {
            Manpower321.updateAllowance(country, d, d.id);
            ManpowerSupport.available(((DivisionRuntime.World)world).civ());
        }
    }

    // 旧档能证明已聘用的将领来自在任集团军和战线，不从其他战局或静态缓存推测。
    static Set<String> restoreHires(DivisionModel.State state, Set<String> hired) {
        if (hired == null) hired = new HashSet<>();
        if (state.armySlots != null) {
            for (Object value : state.armySlots.values()) {
                if (value instanceof String && !((String)value).isEmpty()) hired.add((String)value);
            }
        }
        for (BattlePlans.Plan plan : state.battlePlans) {
            if (plan != null && plan.generalId != null && !plan.generalId.isEmpty()) hired.add(plan.generalId);
        }
        return hired;
    }

    // 本线内部调动及同军内换线不跨军。跨军转出遵从集团军指派的计划锁。
    static boolean locked(LineTransfer menu, BattlePlans.Plan source) {
        return Assignments.locked(source) || Marshal389Ui.managed(source)
                || source != menu.target && source.armySlot != menu.target.armySlot && source.enabled;
    }
}
