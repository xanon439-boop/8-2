package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.Set;

/** 前线名单和志愿师指挥权交接。师与计划编号都只在原国家内有效。 */
final class Roster399s9d {
    static boolean unavailable(DivisionModel.State state, BattlePlans.Plan target) {
        int c = FrontRoster.country();
        return c <= 0 || c != ArmyDesk.c || CFG.game != ArmyDesk.game
                || Game_Calendar.TURN_ID != ArmyDesk.turn || CFG.game.getCiv(c).civGameData.divisionState != state
                || Assignments.locked(target) || Marshal389Ui.managed(target);
    }

    // 两次构建名单时共用一份锁定集。提交时重算，只拒绝碰到锁定师的变更。
    static Set<Long> locked(DivisionModel.State state, BattlePlans.Plan target) {
        Set<Long> ids = new HashSet<>();
        for (BattlePlans.Plan source : state.battlePlans) {
            if (source != target && (Assignments.locked(source) || source.marshalGroup389 != 0
                    || source.armySlot != target.armySlot && source.enabled)) ids.addAll(source.units);
        }
        int c = ArmyDesk.c;
        for (DivisionModel.Division d : state.divisions) {
            if (!Army378Ops.fieldUnit(d, c, c)) ids.add(d.id);
        }
        return ids;
    }

    // 先解开旧指挥链，随后才切换自主指挥或换国重编号。混编命令保留其余师。
    static void detach(DivisionModel.State state, DivisionModel.Division d) {
        Long id = d.id;
        PlanOrders.remove(state, id, null);
        if (state.armyMembers != null) state.armyMembers.remove(id);
        for (BattlePlans.Plan plan : state.battlePlans) {
            if (!plan.units.remove(id)) continue;
            if (plan.relief != null) plan.relief.remove(id);
            if (plan.blockedReasons != null) plan.blockedReasons.remove(id);
            if (plan.pausedUnits != null) plan.pausedUnits.remove(id);
            if (plan.marine) {
                SupplyRules.invalidateMaritime();
                if (plan.launched && d.retreatPort == 0) {
                    if (ArmyTransit.sea(d.province)) {
                        LandingCombat.beginRetreat(d, plan.front.isEmpty() ? -1 : plan.front.get(0), plan);
                    } else {
                        plan.landingDropped++;
                    }
                }
                if (plan.landingCrossed != null) plan.landingCrossed.remove(id);
                if (plan.landingDetour148 != null) plan.landingDetour148.remove(id);
                if (plan.landingGrace != null) plan.landingGrace.remove(id);
                if (plan.landingPositions != null) plan.landingPositions.remove(id);
                if (plan.landingUnitWait != null) plan.landingUnitWait.remove(id);
            }
            if (plan.units.isEmpty()) {
                plan.enabled = plan.launched = false;
                plan.prepared = plan.planningCarry376 = 0;
                plan.status = LandingPlan.emptyStatus(plan);
                if (plan.marine) LandingTransportUi.clearApproval(plan);
            }
        }
        if (ArmyDesk.undoState == state && ArmyDesk.undoSources.containsKey(id)) ArmyDesk.undoState = null;
        if (ArmyDesk.s == state) {
            ArmyDesk.picks.remove(id);
            ArmyDesk.transfer.remove(id);
            if (ArmyDesk.c == FieldTouch.civ) FieldTouch.units.remove(id);
            ArmyDesk.dirty = true;
        }
        Hoi4Hud.invalidateAlerts();
    }
}
