package age.of.civilizations2.jakowski.lukasz;

/** Called on a short map tap, before FieldTouch.clear resets the selection. */
final class BlankTap399s25 {
    private BlankTap399s25() {}

    static boolean eligible() {
        return FieldTouch.desk != null && FieldTouch.desk == ArmyDesk.panel
                && FieldTouch.editor == null && FieldTouch.sea == null
                && !FieldTouch.armyTarget && !FieldTouch.pinch && !FieldTouch.swallowed
                && !SeaAreas.targeting && ArmyAllocation.pending == null
                && BattleDesk397p.picking == null && FrontStatus.move == null
                && LineDrag.source == null && Army378.commandView()
                && DragGate.ready() && Army378.inputReady();
    }

    // FieldTouch consumes this event, so run the remaining map hit handlers
    // once, in Map_TouchManager.actionUp_setActiveProvinceID order. Editing,
    // resource mode and sea targeting have already been excluded.
    static boolean handled(int x, int y) {
        if (MapPinch385.suppressMapTap() || CFG.map.getMapScale().getScaleMode()
                || !Tilt381.tap()) return true;
        if (!OccMap340.active() && NavalPressureMap.hit(x, y)) return true;
        float scale = CFG.map.getMapScale().getCurrentScale();
        int mx = (int) (x / scale);
        int my = (int) (y / scale);
        if (Desk348.tap(CFG.game, mx, my)) {
            DivisionTouch.handledMapTap = true;
            return true;
        }
        DivisionTouch.mapTapStart();
        if (HubSupply.tap(x, y) || FleetOverlay.tap(mx, my)) {
            DivisionTouch.handledMapTap = true;
            return true;
        }
        return SeaMap.tap(x, y, mx, my) || FrontRoster.tap(x, y)
                || DivisionTouch.pickMapPoint(mx, my);
    }
}
