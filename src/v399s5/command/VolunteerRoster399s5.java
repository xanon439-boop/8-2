package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.Set;

final class VolunteerRoster399s5 {
    private VolunteerRoster399s5() {}

    static void restore(Game game) {
        for (int country = 1; country < game.getCivsSize(); country++) {
            Civilization civilization = game.getCiv(country);
            if (civilization != null && civilization.civGameData != null) {
                restore(civilization.civGameData.divisionState, country);
            }
        }
    }

    private static void restore(DivisionModel$State state, int country) {
        if (state == null || state.divisions == null) return;

        Set<Long> outsideCommand = new HashSet<>();
        for (Object value : state.divisions) {
            if (!(value instanceof DivisionModel$Division)) continue;
            DivisionModel$Division division = (DivisionModel$Division) value;
            if (division.men > 0 && !Army378Ops.fieldUnit(division, country, country)) {
                outsideCommand.add(division.id);
            }
        }
        if (outsideCommand.isEmpty()) return;

        if (state.armyMembers != null) {
            for (Long id : outsideCommand) state.armyMembers.remove(id);
        }
        if (state.battlePlans != null) {
            for (Object value : state.battlePlans) {
                if (!(value instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan plan = (BattlePlans$Plan) value;
                if (plan.units != null) plan.units.removeAll(outsideCommand);
            }
        }
        if (state.orders != null) PlanOrders.cancelTransferred(state, outsideCommand);
    }
}
