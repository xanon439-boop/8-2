package age.of.civilizations2.jakowski.lukasz;

import java.util.List;
import java.util.Set;

/** 和 NavalHome300.Undo 的航程快照一起保存，生命周期只到本回合撤销或下一次下令。 */
final class FormationUndo9b {
    private final NavalRules.SavedState owner;
    private final NavalFormations.Formation formation;
    private final int id, job, pendingJob, routeWait, routeTurn;
    private final int[] areas, pendingAreas;
    private final boolean pending, stand;
    private final String issue;

    FormationUndo9b(NavalRules.SavedState state, NavalRules.Fleet fleet) {
        owner = state;
        id = fleet.navalFormation;
        formation = NavalFormations.find(state, id);
        job = formation == null ? 0 : formation.job;
        areas = formation == null || formation.areas == null ? null : formation.areas.clone();
        pending = fleet.formationTaskPending;
        pendingJob = fleet.pendingFormationJob;
        pendingAreas = fleet.pendingFormationAreas == null ? null : fleet.pendingFormationAreas.clone();
        routeWait = fleet.pendingRouteWait;
        routeTurn = fleet.pendingRouteWaitTurn;
        issue = fleet.formationTaskIssue;
        stand = SeaBattle.status(fleet).stand;
    }

    // 同回合读档可复用 CFG.game，必须以本次任务所属的海军状态和在役舰队为准。
    static boolean valid(int civ, List<NavalHome300.Undo> batch) {
        synchronized (NavalRules.class) {
            NavalRules.SavedState state = (NavalRules.SavedState)NavalRules.STATES.get(civ);
            if (state != batch.get(0).formation9b.owner) return false;
            Set<NavalRules.Fleet> live = NavalFormations.live(state);
            for (NavalHome300.Undo command : batch) {
                if (!live.contains(command.fleet) || !command.formation9b.matches(state, command.fleet)) return false;
            }
            return true;
        }
    }

    private boolean matches(NavalRules.SavedState state, NavalRules.Fleet fleet) {
        return state == owner && fleet.navalFormation == id && NavalFormations.find(state, id) == formation;
    }

    boolean restore(NavalRules.SavedState state, NavalRules.Fleet fleet) {
        // 当回合另有拆编时不能把旧编队命令写回新编队。
        if (!matches(state, fleet)) return false;
        if (formation != null) {
            formation.job = job;
            formation.areas = areas;
        }
        fleet.formationTaskPending = pending;
        fleet.pendingFormationJob = pendingJob;
        fleet.pendingFormationAreas = pendingAreas;
        fleet.pendingRouteWait = routeWait;
        fleet.pendingRouteWaitTurn = routeTurn;
        fleet.formationTaskIssue = issue;
        SeaBattle.status(fleet).stand = stand;
        return true;
    }
}
