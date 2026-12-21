package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@SuppressWarnings({"rawtypes", "unchecked"})
public final class Hoi4ArmyQuick517 {
    public static final int ARMY_LIMIT = 24;
    private static long pendingClearSlot, pendingClearNs;

    public static boolean isClearArmed(long slot) {
        return slot > 0 && slot == pendingClearSlot
                && System.nanoTime() - pendingClearNs < 2500000000L;
    }

    public static void resetClearArm() {
        pendingClearSlot = pendingClearNs = 0L;
    }
    private Hoi4ArmyQuick517() {}

    public static int currentCiv() {
        return CFG.game == null ? 0 : FrontRoster.country();
    }

    public static DivisionModel$State currentState() {
        int civ = currentCiv();
        return civ > 0 ? DivisionRuntime.state(civ) : null;
    }

    public static boolean bindArmyDesk(DivisionModel$State s) {
        if (s == null || CFG.game == null) return false;
        int civ = currentCiv();
        if (civ <= 0) return false;
        ArmyDesk.game = CFG.game;
        ArmyDesk.c = civ;
        ArmyDesk.s = s;
        ArmyDesk.turn = Game_Calendar.TURN_ID;
        ArmySlots.sync(s);
        return true;
    }

    private static boolean editableFront(BattlePlans$Plan p, long slot) {
        return p != null && p.armySlot == slot && p.front != null
                && LandPlanTouch273.landFront(p) && p.marshalGroup389 == 0 && !Assignments.locked(p);
    }

    public static boolean isLockedLanding(DivisionModel$Division d) {
        return d != null && (d.ferryCoast > 0 || d.retreatLanding > 0L
                || d.staged180 > 0L || d.stagingRoute180 > 0L);
    }

    private static long member(DivisionModel$State s, long id) {
        Object value = s.armyMembers.get(id);
        return value instanceof Long ? (Long) value : 0L;
    }

    private static boolean valid(DivisionModel$State s, long slot) {
        return s != null && slot > 0 && s.armySlots.containsKey(slot);
    }

    private static int count(DivisionModel$State s, long slot) {
        int n = 0;
        if (s != null) for (Object obj : s.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) obj;
            if (d != null && d.men > 0 && member(s, d.id) == slot
                    && (slot > 0 || !isLockedLanding(d))) n++;
        }
        return n;
    }

    public static int getArmyUnitCount(long slot) {
        return slot > 0 ? count(currentState(), slot) : 0;
    }

    public static int getUnassignedCount() {
        return count(currentState(), 0);
    }

    public static BattlePlans$Plan findPrimaryPlan(DivisionModel$State s, long slot) {
        BattlePlans$Plan best = null;
        if (s == null || slot <= 0 || s.battlePlans == null) return null;
        for (Object obj : s.battlePlans) {
            BattlePlans$Plan p = (BattlePlans$Plan) obj;
            if (!editableFront(p, slot)) continue;
            if (best == null || priority(p) > priority(best)
                    || (priority(p) == priority(best) && p.id > best.id)) best = p;
        }
        return best;
    }

    private static int priority(BattlePlans$Plan p) {
        return (p.front != null && !p.front.isEmpty() ? 2 : 0) + (p.enabled ? 1 : 0);
    }

    public static boolean hasActivePlan(long slot) {
        return findPrimaryPlan(currentState(), slot) != null;
    }

    public static boolean isPlanExecuting(long slot) {
        BattlePlans$Plan p = findPrimaryPlan(currentState(), slot);
        return p != null && p.enabled;
    }

    public static int getPlanStance(long slot) {
        BattlePlans$Plan p = findPrimaryPlan(currentState(), slot);
        return p == null ? 0 : p.stance;
    }

    public static int nextStance(int cur) {
        return cur == 0 ? 1 : (cur == 1 ? 2 : 0);
    }

    public static int capJoinCount(int existingCount, int candidateCount, int limit) {
        if (limit <= 0 || candidateCount <= 0 || existingCount >= limit) return 0;
        return Math.min(candidateCount, limit - Math.max(0, existingCount));
    }

    private static double distance(Province p, double x, double y) {
        double width = CFG.map.getMapBG().getWidth();
        double dx = Math.abs(p.getCenterX() - x), dy = p.getCenterY() - y;
        if (width > 0) {
            dx %= width;
            dx = Math.min(dx, width - dx);
        }
        return dx * dx + dy * dy;
    }

    private static void click() {
        Hoi4Sound515.tryPlay(CFG.soundsManager, SoundsManager.SOUND_CLICK, 1f);
    }

    private static int join(DivisionModel$State s, long slot, boolean selected) {
        int room = capJoinCount(slot == 0 ? 0 : count(s, slot), s.divisions.size(), ARMY_LIMIT);
        if (room == 0) return 0;
        Set<Long> candidates = new HashSet<Long>();
        for (Object item : ArmyDesk.available(s)) {
            if (item instanceof DivisionModel$Division) candidates.add(((DivisionModel$Division) item).id);
            else if (item instanceof Long) candidates.add((Long) item);
        }
        if (selected) candidates.retainAll(FieldTouch.units);
        double scale = CFG.map.getMapScale().getCurrentScale();
        double x = CFG.GAME_WIDTH / (2d * scale) - CFG.map.getMapCoordinates().getPosX();
        double y = CFG.GAME_HEIGHT / (2d * scale) - CFG.map.getMapCoordinates().getPosY();
        long[] ids = new long[room];
        double[] distances = new double[room];
        int n = 0;
        // Keep only the nearest candidates, preserving ties in division order.
        for (Object obj : s.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) obj;
            if (d == null || d.men <= 0 || !candidates.remove(d.id) || isLockedLanding(d)
                    || member(s, d.id) != 0 || d.province <= 0 || d.province >= CFG.game.getProvincesSize()) continue;
            double dist = distance(CFG.game.getProvince(d.province), x, y);
            if (n == room && dist >= distances[n - 1]) continue;
            int i = Math.min(n, room - 1);
            while (i > 0 && distances[i - 1] > dist) {
                distances[i] = distances[i - 1];
                ids[i] = ids[i - 1];
                i--;
            }
            distances[i] = dist;
            ids[i] = d.id;
            if (n < room) n++;
        }
        if (n == 0) return 0;
        boolean create = slot == 0;
        if (create) slot = ArmySlots.add(s);
        if (slot <= 0) return 0;
        for (int i = 0; i < n; i++) s.armyMembers.put(ids[i], slot);
        if (create) {
            resetClearArm();
            ArmyDesk.pickArmy(slot);
        }
        ArmySlots.changed(s);
        Unassigned391.dirty();
        Hoi4Hud.invalidateAlerts();
        return n;
    }

    public static boolean quickCreateFromDock() {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s)) return false;
        boolean selected = FieldTouch.units != null && !FieldTouch.units.isEmpty();
        if (join(s, 0L, selected) == 0) return false;
        click();
        return true;
    }

    public static int quickFillArmy(long slot) {
        DivisionModel$State s = currentState();
        return bindArmyDesk(s) && valid(s, slot) ? join(s, slot, false) : 0;
    }

    public static boolean buildQuickBorderFront(long slot, int tappedProv) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || !valid(s, slot) || tappedProv <= 0 || tappedProv >= CFG.game.getProvincesSize()) return false;
        int civ = currentCiv(), foe = ArmySlots.owner(tappedProv), start = 0;
        if (foe == civ) {
            for (Object obj : ArmySlots.neighbors(tappedProv)) {
                foe = ArmySlots.owner((Integer) obj);
                if (foe > 0 && foe != civ && ArmySlots.border(civ, foe, tappedProv)) {
                    start = tappedProv;
                    break;
                }
            }
        } else if (foe > 0) {
            Province tap = CFG.game.getProvince(tappedProv);
            double best = Double.MAX_VALUE;
            for (int i = 1, end = CFG.game.getProvincesSize(); i < end; i++) {
                if (ArmySlots.owner(i) != civ || !ArmySlots.border(civ, foe, i)) continue;
                double dist = distance(CFG.game.getProvince(i), tap.getCenterX(), tap.getCenterY());
                if (dist < best) { start = i; best = dist; }
            }
        }
        if (start == 0) return false;
        List front = LandPlanTouch273.borderFrom(s, civ, foe, start);
        if (front == null || front.isEmpty()) return false;
        Set<BattlePlans$Plan> old = java.util.Collections.newSetFromMap(
                new java.util.IdentityHashMap<BattlePlans$Plan, Boolean>());
        old.addAll(s.battlePlans);
        ArmyDesk.clearMode();
        ArmyDesk.pickArmy(slot);
        ArmyDesk.slot = slot;
        ArmyDesk.mode = 1;
        ArmyDesk.foe = foe;
        ArmyDesk.draft.clear();
        ArmyDesk.draft.addAll(front);
        ArmyDesk.draftTurn = Game_Calendar.TURN_ID;
        ArmyDesk.commit();
        BattlePlans$Plan added = null;
        for (Object obj : s.battlePlans) {
            BattlePlans$Plan p = (BattlePlans$Plan) obj;
            if (old.contains(p) || !editableFront(p, slot) || p.enemy != foe) continue;
            if (p == ArmyDesk.line) {
                added = p;
                break;
            }
            if (added == null) added = p;
        }
        if (added == null) return false;
        ArmyDesk.autoAssign(s, added);
        ArmySlots.followFront(civ, added, s);
        click();
        return true;
    }

    public static boolean beginQuickAttack(long slot) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s)) return false;
        BattlePlans$Plan p = findPrimaryPlan(s, slot);
        if (p == null) return false;
        ArmyDesk.select(slot, p);
        ArmyDesk.start(2);
        return ArmyDesk.mode == 2 && ArmyDesk.line == p;
    }

    public static boolean commitQuickAttack() {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || ArmyDesk.mode != 2 || ArmyDesk.line == null
                || ArmyDesk.draftTurn != Game_Calendar.TURN_ID
                || ArmyDesk.draft == null || ArmyDesk.draft.isEmpty()) return false;
        BattlePlans$Plan p = ArmyDesk.line;
        if (!editableFront(p, ArmyDesk.slot) || !s.battlePlans.contains(p) || p.goals == null) return false;
        ArrayList expected = new ArrayList(ArmyDesk.draft);
        ArmyDesk.commit();
        if (ArmyDesk.mode != 0 || p.goals == null || !p.goals.containsAll(expected)) return false;
        click();
        return true;
    }

    public static void toggleExecute(long slot) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s)) return;
        BattlePlans$Plan p = findPrimaryPlan(s, slot);
        if (p != null) ArmyDesk.execute(!p.enabled, p);
    }

    public static void cycleStance(long slot) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s)) return;
        BattlePlans$Plan primary = findPrimaryPlan(s, slot);
        if (primary == null) return;
        int stance = nextStance(primary.stance);
        for (Object obj : s.battlePlans) {
            BattlePlans$Plan p = (BattlePlans$Plan) obj;
            if (editableFront(p, slot)) p.stance = stance;
        }
        ArmySlots.changed(s);
    }

    public static void clearArmyOrders(long slot) {
        DivisionModel$State s = currentState();
        BattlePlans$Plan p = bindArmyDesk(s) ? findPrimaryPlan(s, slot) : null;
        if (p == null) {
            resetClearArm();
            return;
        }
        if (ArmyDesk.panel != null) {
            resetClearArm();
            ArmyDesk.select(slot, p);
            ArmyDesk.remove();
            return;
        }
        if (!isClearArmed(slot)) {
            pendingClearSlot = slot;
            pendingClearNs = System.nanoTime();
            return;
        }
        resetClearArm();
        PlanOrders.cancelPlan(s, p);
        p.enabled = false;
        p.launched = false;
        if (p.goals != null) p.goals.clear();
        if (s.battlePlans.remove(p) && p.units != null) p.units.clear();
        ArmyDesk.undoTurn = 0;
        ArmyDesk.undoState = null;
        if (ArmyDesk.undoArmies != null) ArmyDesk.undoArmies.clear();
        if (ArmyDesk.undoSources != null) ArmyDesk.undoSources.clear();
        ArmyDesk.select(slot, null);
        ArmySlots.changed(s);
        Hoi4Hud.invalidateAlerts();
        Unassigned391.dirty();
    }

    private static void selectUnits(long slot, int prov) {
        DivisionModel$State s = currentState();
        if (s == null) return;
        FieldTouch.civ = currentCiv();
        FieldTouch.units.clear();
        for (Object obj : s.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) obj;
            if (d != null && d.men > 0 && (slot > 0 ? member(s, d.id) == slot : d.province == prov))
                FieldTouch.units.add(d.id);
        }
        FieldTouch.refreshSelection();
    }

    public static void selectArmyUnits(long slot) {
        if (slot > 0) selectUnits(slot, 0);
    }

    public static long findArmySlotOfCounter(int boxIdx) {
        int[] boxes = FrontRoster.unitBoxes;
        if (boxes == null || boxIdx < 0 || boxIdx % 6 != 0 || boxIdx > boxes.length - 6
                || boxIdx > FrontRoster.unitCount - 6 || FieldTouch.groupTypes == null
                || boxIdx / 6 >= FieldTouch.groupTypes.length
                || boxes[boxIdx + 5] != currentCiv()) return 0L;
        int prov = boxes[boxIdx + 4];
        DivisionModel$State s = currentState();
        long slot = 0L;
        if (s != null && prov > 0) for (Object obj : s.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) obj;
            if (d == null || d.men <= 0 || d.province != prov || !FieldTouch.matches(boxIdx, d)) continue;
            long next = member(s, d.id);
            if (next <= 0L || (slot != 0L && slot != next)) return 0L;
            slot = next;
        }
        return slot;
    }

    public static long findArmySlotOfProvince(int prov) {
        DivisionModel$State s = currentState();
        if (s != null && prov > 0) for (Object obj : s.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) obj;
            if (d != null && d.men > 0 && d.province == prov && member(s, d.id) > 0) return member(s, d.id);
        }
        return 0L;
    }

    public static void selectProvinceUnits(int prov) {
        if (prov > 0) selectUnits(0, prov);
    }

    public static void openLegacyArmyDesk(long slot) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || !valid(s, slot)) return;
        if (ArmyDesk.panel == null) {
            BattlePlans.openFromProvinceAction();
            if (ArmyDesk.panel != null) FieldTouch.armySlot(slot);
            return;
        }
        ArmyDesk.pickArmy(slot);
        ArmyDesk.more();
    }
}
