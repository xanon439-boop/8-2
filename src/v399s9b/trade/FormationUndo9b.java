package age.of.civilizations2.jakowski.lukasz;

/** 和 NavalHome300.Undo 的航程快照一起保存，生命周期只到本回合撤销或下一次下令。 */
final class FormationUndo9b {
    private final NavalFormations.Formation formation;
    private final int id, job, pendingJob, routeWait, routeTurn;
    private final int[] areas, pendingAreas;
    private final boolean pending, stand;
    private final String issue;

    FormationUndo9b(NavalRules.SavedState state, NavalRules.Fleet fleet) {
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

    boolean restore(NavalRules.SavedState state, NavalRules.Fleet fleet) {
        // 当回合另有拆编时不能把旧编队命令写回新编队。
        if (fleet.navalFormation != id || NavalFormations.find(state, id) != formation) return false;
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
