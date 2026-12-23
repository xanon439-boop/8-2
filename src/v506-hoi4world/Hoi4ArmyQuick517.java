package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@SuppressWarnings({"rawtypes", "unchecked"})
public final class Hoi4ArmyQuick517 {
    public static final int ARMY_LIMIT = 24;
    private static final String CLEAR_PROMPT = "再点确认删除当前计划";
    private static long pendingClearSlot, pendingClearNs, pendingClearPlanId;
    private static DivisionModel$State pendingClearState;
    private static BattlePlans$Plan pendingClearPlan;
    private static String feedbackText;
    private static long feedbackUntilNs;
    private static boolean successFeedback;

    public static void setFeedback(String msg) {
        // The province selection gesture in Hoi4MobileCmd517 uses this legacy entry point.
        successFeedback = msg != null && msg.startsWith("已全选本省 ");
        feedbackText = msg;
        feedbackUntilNs = msg == null ? 0L : System.nanoTime() + 2500000000L;
    }

    static void setSuccessFeedback(String msg) {
        setFeedback(msg);
        successFeedback = msg != null;
    }

    public static void clearSuccessFeedback() {
        if (successFeedback) clearFeedback();
    }

    public static String getFeedbackText() {
        if (feedbackText != null && System.nanoTime() - feedbackUntilNs >= 0L) clearFeedback();
        return feedbackText;
    }

    public static void clearFeedback() {
        successFeedback = false;
        feedbackText = null;
        feedbackUntilNs = 0L;
    }

    public static boolean isClearArmed(long slot) {
        if (pendingClearPlan == null) return false;
        if (slot > 0 && slot == pendingClearSlot && System.nanoTime() - pendingClearNs < 2500000000L
                && currentState() == pendingClearState && pendingClearPlan.id == pendingClearPlanId
                && findPrimaryPlan(pendingClearState, slot) == pendingClearPlan) return true;
        resetClearArm();
        return false;
    }

    public static void resetClearArm() {
        pendingClearSlot = pendingClearNs = pendingClearPlanId = 0L;
        pendingClearState = null;
        pendingClearPlan = null;
        if (CLEAR_PROMPT.equals(feedbackText)) clearFeedback();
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
        if (s == null || s.divisions == null || s.battlePlans == null || CFG.game == null) return false;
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
        if (s == null || s.armyMembers == null) return 0L;
        Object value = s.armyMembers.get(id);
        return value instanceof Long ? (Long) value : 0L;
    }

    private static boolean valid(DivisionModel$State s, long slot) {
        return s != null && slot > 0 && s.armySlots != null && s.armySlots.containsKey(slot);
    }

    private static int count(DivisionModel$State s, long slot) {
        int n = 0;
        if (s != null && s.divisions != null && s.armyMembers != null) for (Object obj : s.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) obj;
            if (d != null && d.men > 0 && member(s, d.id) == slot) n++;
        }
        return n;
    }

    public static int getArmyUnitCount(long slot) {
        return slot > 0 ? count(currentState(), slot) : 0;
    }

    public static int getUnassignedCount() {
        DivisionModel$State s = currentState();
        if (s == null || s.divisions == null || s.armyMembers == null || s.battlePlans == null) return 0;
        Set<Long> candidates = availableIds(s);
        int n = 0;
        for (Object obj : s.divisions) {
            if (canJoin(s, (DivisionModel$Division) obj, candidates)) n++;
        }
        return n;
    }

    public static BattlePlans$Plan findPrimaryPlan(DivisionModel$State s, long slot) {
        BattlePlans$Plan best = null;
        if (s == null || slot <= 0 || s.battlePlans == null) return null;
        for (int i = 0; i < s.battlePlans.size(); i++) {
            BattlePlans$Plan p = (BattlePlans$Plan) s.battlePlans.get(i);
            if (!editableFront(p, slot)) continue;
            if (p == ArmyDesk.line && !p.front.isEmpty()) return p;
            if (best == null || priority(p) > priority(best)
                    || (priority(p) == priority(best) && p.id > best.id)) best = p;
        }
        return best;
    }

    private static int priority(BattlePlans$Plan p) {
        int rank = p.front == null || p.front.isEmpty() ? 0 : hasAttackGoals(p) ? 8 : 4;
        return rank + (p.enabled ? 1 : 0);
    }

    public static boolean hasActivePlan(long slot) {
        return findPrimaryPlan(currentState(), slot) != null;
    }

    // New rosters can have divisions before the first ArmySlots.sync initializes membership.
    private static DivisionModel$State existingState(int civ) {
        return FrontlineRules.valid(civ) ? CFG.game.getCiv(civ).civGameData.divisionState : null;
    }

    public static boolean hasFrontline(long slot) {
        BattlePlans$Plan p = findPrimaryPlan(existingState(currentCiv()), slot);
        return p != null && p.front != null && !p.front.isEmpty();
    }

    private static boolean hasAttackGoals(BattlePlans$Plan p) {
        return p != null && !p.marine && !p.fallback && p.goals != null && !p.goals.isEmpty();
    }

    public static boolean hasAttackGoals(long slot) {
        return hasAttackGoals(findPrimaryPlan(existingState(currentCiv()), slot));
    }

    public static int countFrontlineReadyUnits(long slot) {
        DivisionModel$State s = existingState(currentCiv());
        BattlePlans$Plan p = findPrimaryPlan(s, slot);
        if (p == null || p.front == null || p.front.isEmpty() || s.divisions == null || s.armyMembers == null) return 0;
        int ready = 0;
        for (int i = 0; i < s.divisions.size(); i++) {
            DivisionModel$Division d = (DivisionModel$Division) s.divisions.get(i);
            if (d != null && d.men > 0 && d.province > 0 && member(s, d.id) == slot
                    && p.front.contains(d.province)) ready++;
        }
        return ready;
    }

    public static boolean isPlanExecuting(long slot) {
        BattlePlans$Plan p = findPrimaryPlan(existingState(currentCiv()), slot);
        return p != null && p.enabled;
    }

    public static boolean isExecuting(long slotId) {
        return isPlanExecuting(slotId);
    }

    private static boolean canToggleExecute(BattlePlans$Plan p) {
        return p != null && (p.enabled || hasAttackGoals(p));
    }

    public static boolean canToggleExecute(long slotId) {
        return canToggleExecute(findPrimaryPlan(existingState(currentCiv()), slotId));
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

    static void playReject() {
        Hoi4Sound515.tryPlay(CFG.soundsManager, SoundsManager.SOUND_CLICK3, .55f);
    }

    private static void click() {
        Hoi4Sound515.tryPlay(CFG.soundsManager, SoundsManager.SOUND_CLICK, 1f);
    }

    private static Set<Long> availableIds(DivisionModel$State s) {
        Set<Long> candidates = new HashSet<Long>();
        for (Object item : ArmyDesk.available(s)) {
            if (item instanceof DivisionModel$Division) candidates.add(((DivisionModel$Division) item).id);
            else if (item instanceof Long) candidates.add((Long) item);
        }
        return candidates;
    }

    private static boolean canJoin(DivisionModel$State s, DivisionModel$Division d, Set<Long> candidates) {
        return d != null && d.men > 0 && !isLockedLanding(d) && member(s, d.id) == 0
                && d.province > 0 && d.province < CFG.game.getProvincesSize() && candidates.remove(d.id);
    }

    private static int join(DivisionModel$State s, long slot, boolean selected) {
        if (s == null || s.divisions == null || s.armyMembers == null || s.battlePlans == null) {
            setFeedback("集团军数据不可用，无法编入");
            return 0;
        }
        int existing = slot == 0 ? 0 : count(s, slot);
        int room = capJoinCount(existing, s.divisions.size(), ARMY_LIMIT);
        if (room == 0) {
            setFeedback(existing >= ARMY_LIMIT ? "集团军已满编" : "暂无可编入的空闲师");
            return 0;
        }
        Set<Long> candidates = availableIds(s);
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
            if (!canJoin(s, d, candidates)) continue;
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
        if (selected && slot > 0 && n != FieldTouch.units.size()) {
            setFeedback("所选师无法全部编入，未调整编制");
            return 0;
        }
        if (n == 0) {
            setFeedback("暂无可编入的空闲师");
            return 0;
        }
        boolean create = slot == 0;
        if (create) slot = ArmySlots.add(s);
        if (slot <= 0) {
            setFeedback("无法创建集团军");
            return 0;
        }
        for (int i = 0; i < n; i++) s.armyMembers.put(ids[i], slot);
        if (create) {
            resetClearArm();
            ArmyDesk.pickArmy(slot);
        }
        ArmySlots.changed(s);
        Unassigned391.dirty();
        Hoi4Hud.invalidateAlerts();
        setSuccessFeedback("已编入 " + n + " 师");
        return n;
    }

    // Match ArmyDesk.available for a single selected ID without building the full candidate set.
    private static boolean assigned(DivisionModel$State s, Long id) {
        if (s == null || s.battlePlans == null) return true;
        if (s.armyMembers != null && s.armyMembers.containsKey(id)) return true;
        if (s.orders != null) for (int i = 0; i < s.orders.size(); i++) {
            DivisionModel$Order order = (DivisionModel$Order) s.orders.get(i);
            if (order != null && order.divisions != null && order.divisions.contains(id)) return true;
        }
        for (int i = 0; i < s.battlePlans.size(); i++) {
            BattlePlans$Plan plan = (BattlePlans$Plan) s.battlePlans.get(i);
            if (plan != null && plan.units != null && plan.units.contains(id)) return true;
        }
        return false;
    }

    private static final int OTHER_ARMY = -1, UNAVAILABLE = -2;

    // Zero preserves normal switching. A positive count represents a wholly loose selection.
    private static int looseSelectionCount(DivisionModel$State s, long slot, int civ) {
        if (civ <= 0 || FieldTouch.civ != civ || FieldTouch.units == null || FieldTouch.units.isEmpty()
                || !valid(s, slot) || s.divisions == null || s.battlePlans == null) return 0;
        int own = 0, loose = 0;
        for (int i = 0; i < s.divisions.size(); i++) {
            DivisionModel$Division d = (DivisionModel$Division) s.divisions.get(i);
            if (d == null || d.men <= 0) continue;
            Long id = Long.valueOf(d.id);
            if (!FieldTouch.units.contains(id)) continue;
            long army = member(s, d.id);
            if (army == slot) own++;
            else if (army != 0) return OTHER_ARMY;
            else if (!d.moving && !isLockedLanding(d) && d.province > 0
                    && d.province < CFG.game.getProvincesSize() && Army378Ops.fieldUnit(d, civ, civ)
                    && !assigned(s, id)) loose++;
        }
        if (own == FieldTouch.units.size()) return 0;
        return loose == FieldTouch.units.size() ? loose : UNAVAILABLE;
    }

    public static boolean hasLooseSelectionForAssign(long slotId) {
        int civ = currentCiv();
        return looseSelectionCount(existingState(civ), slotId, civ) > 0;
    }

    public static boolean assignSelectedToArmy(long slotId) {
        int civ = currentCiv();
        DivisionModel$State s = existingState(civ);
        int selected = looseSelectionCount(s, slotId, civ);
        if (selected == 0) return false;
        if (selected < 0) {
            setFeedback(selected == OTHER_ARMY ? "含其他集团军的师，请取消选择或到陆军面板调拨" : "请只选择己方空闲散兵");
            playReject();
            return true;
        }
        int room = Math.max(0, ARMY_LIMIT - count(s, slotId));
        if (selected > room) {
            setFeedback("集团军仅余 " + room + " 个名额，无法编入所选 " + selected + " 师");
            playReject();
            return true;
        }
        if (!bindArmyDesk(s) || !valid(s, slotId) || s.armyMembers == null) {
            setFeedback("无法编入该集团军");
            playReject();
            return true;
        }
        int added = join(s, slotId, true);
        if (added > 0) {
            resetClearArm();
            FieldTouch.refreshSelection();
            setSuccessFeedback("已将 " + added + " 师并入所选集团军");
            Hoi4Sound515.tryPlay(CFG.soundsManager, SoundsManager.SOUND_MOVE_ARMY, 1f);
        } else playReject();
        return true;
    }

    public static boolean canCreateArmyFromSelection() {
        int civ = currentCiv();
        if (civ <= 0 || FieldTouch.civ != civ || FieldTouch.units == null || FieldTouch.units.isEmpty()) return false;
        DivisionModel$State s = existingState(civ);
        if (s == null || s.divisions == null || s.battlePlans == null) return false;
        for (int i = 0; i < s.divisions.size(); i++) {
            DivisionModel$Division d = (DivisionModel$Division) s.divisions.get(i);
            if (d == null || d.moving || isLockedLanding(d) || d.province <= 0
                    || d.province >= CFG.game.getProvincesSize()) continue;
            Long id = Long.valueOf(d.id);
            if (FieldTouch.units.contains(id) && Army378Ops.fieldUnit(d, civ, civ) && !assigned(s, id)) return true;
        }
        return false;
    }

    public static boolean quickCreateFromSelection() {
        if (!canCreateArmyFromSelection()) {
            setFeedback("请选择可编入的己方空闲师");
            return false;
        }
        return createArmy(true);
    }

    public static boolean quickCreateFromDock() {
        if (FieldTouch.units != null && !FieldTouch.units.isEmpty()) return quickCreateFromSelection();
        return createArmy(false);
    }

    private static boolean createArmy(boolean selected) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s)) {
            setFeedback("无法创建集团军");
            return false;
        }
        if (join(s, 0L, selected) == 0) return false;
        clearRailDeployIfActive();
        click();
        return true;
    }

    public static int quickFillArmy(long slot) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || !valid(s, slot)) {
            setFeedback("请先选择集团军");
            return 0;
        }
        int added = join(s, slot, false);
        if (added > 0) {
            BattlePlans$Plan p = findPrimaryPlan(s, slot);
            if (p != null) {
                int beforeUnits = p.units == null ? 0 : p.units.size();
                ArmyDesk.autoAssign(s, p);
                ArmySlots.followFront(ArmyDesk.c, p, s);
                int afterUnits = p.units == null ? 0 : p.units.size();
                ArmySlots.changed(s);
                if (afterUnits > beforeUnits) setSuccessFeedback("已补入 " + added + " 师并派往防线");
                else setSuccessFeedback("已补入 " + added + " 师（已归入该集团军）");
            }
        }
        return added;
    }

    public static boolean buildQuickBorderFront(long slot, int tappedProv) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || !valid(s, slot)) {
            setFeedback("请先选择集团军");
            return false;
        }
        if (tappedProv <= 0 || tappedProv >= CFG.game.getProvincesSize()) {
            setFeedback("该国无陆地接壤，无法建陆地前线");
            return false;
        }
        int civ = currentCiv(), foe = ArmySlots.owner(tappedProv), start = 0;
        if (foe == civ) {
            for (Object obj : ArmySlots.neighbors(tappedProv)) {
                int neighbor = ArmySlots.owner((Integer) obj);
                if (neighbor <= 0 || neighbor == civ || !ArmySlots.border(tappedProv, civ, neighbor)) continue;
                boolean enemy = CFG.game.getCivsAtWar(civ, neighbor);
                if (!enemy && (start != 0 || CFG.game.isAlly(civ, neighbor)
                        || CFG.game.getMilitaryAccess(civ, neighbor) > 0
                        || CFG.game.getMilitaryAccess(neighbor, civ) > 0)) continue;
                foe = neighbor;
                start = tappedProv;
                if (enemy) break;
            }
        } else if (foe > 0) {
            Province tap = CFG.game.getProvince(tappedProv);
            double best = Double.MAX_VALUE;
            for (int i = 1, end = CFG.game.getProvincesSize(); i < end; i++) {
                if (ArmySlots.owner(i) != civ || !ArmySlots.border(i, civ, foe)) continue;
                double dist = distance(CFG.game.getProvince(i), tap.getCenterX(), tap.getCenterY());
                if (dist < best) { start = i; best = dist; }
            }
        }
        if (start == 0) {
            setFeedback("该国无陆地接壤，无法建陆地前线");
            return false;
        }
        List front = LandPlanTouch273.borderFrom(s, civ, foe, start);
        if (front == null || front.isEmpty()) {
            setFeedback("该段无可用前线，请点其他边境段");
            return false;
        }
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
        if (s.battlePlans != null) for (Object obj : s.battlePlans) {
            BattlePlans$Plan p = (BattlePlans$Plan) obj;
            if (!editableFront(p, slot) || p.enemy != foe || p.front.isEmpty()) continue;
            if (old.contains(p)) {
                if (ArmyDesk.mode != 0 || !p.front.contains(start)) continue;
                if (p == ArmyDesk.line) {
                    added = p;
                    break;
                }
                if (added == null && p.front.size() == front.size()
                        && p.front.containsAll(front)) added = p;
                continue;
            }
            if (p == ArmyDesk.line) {
                added = p;
                break;
            }
            if (added == null || old.contains(added)) added = p;
        }
        if (added == null) {
            if (ArmyDesk.mode == 1) ArmyDesk.clearMode();
            setFeedback("该段无可用前线，请点其他边境段");
            return false;
        }
        ArmyDesk.autoAssign(s, added);
        ArmySlots.followFront(civ, added, s);
        if (ArmyDesk.line != added || ArmyDesk.slot != slot) ArmyDesk.select(slot, added);
        ArmySlots.changed(s);
        Hoi4Hud.invalidateAlerts();
        if (count(s, slot) == 0) setSuccessFeedback("前线已建立（请点补满编入部队）");
        else if (added.units != null && !added.units.isEmpty()) setSuccessFeedback("已沿边境建线并派兵填线");
        else setSuccessFeedback("前线已建立，暂无可派遣的部队");
        click();
        return true;
    }

    public static boolean canStartQuickAttack(long slot) {
        DivisionModel$State s = currentState();
        if (bindArmyDesk(s) && findPrimaryPlan(s, slot) != null) return true;
        setFeedback("请先点「前线」沿边境布防");
        return false;
    }

    public static boolean beginQuickAttack(long slot) {
        DivisionModel$State s = currentState();
        BattlePlans$Plan p = bindArmyDesk(s) ? findPrimaryPlan(s, slot) : null;
        if (p == null) {
            setFeedback("请先点「前线」沿边境布防");
            return false;
        }
        ArmyDesk.select(slot, p);
        ArmyDesk.start(2);
        if (ArmyDesk.mode != 2 || ArmyDesk.line != p) {
            setFeedback("无法开始绘制进攻线");
            return false;
        }
        return true;
    }

    private static boolean rejectAttack() {
        if (ArmyDesk.mode == 2) ArmyDesk.clearMode();
        setFeedback("请划入目标敌国领土");
        return false;
    }

    static final int END_OK=0, END_FALLBACK=1, END_INVALID=3, END_GAP=4;

    static int attackEndState(int end) {
        if (ArmyDesk.mode!=2 || ArmyDesk.game==null || ArmyDesk.line==null
                || ArmyDesk.draftTurn!=Game_Calendar.TURN_ID || ArmyDesk.draft==null
                || ArmyDesk.draft.isEmpty()) return END_INVALID;
        int enemy=ArmyDesk.foe>0 ? ArmyDesk.foe : ArmyDesk.line.enemy;
        int limit=CFG.game.getProvincesSize();
        if (enemy<=0 || enemy==ArmyDesk.c || (ArmyDesk.line.enemy>0 && ArmyDesk.line.enemy!=enemy))
            return END_INVALID;
        boolean included=false;
        int last=0;
        for (int i=0;i<ArmyDesk.draft.size();i++) {
            Object item=ArmyDesk.draft.get(i);
            if (!(item instanceof Integer)) return END_INVALID;
            last=(Integer)item;
            if (last<=0 || last>=limit || ArmySlots.owner(last)!=enemy) return END_INVALID;
            if (last==end) included=true;
        }
        if (end<=0 || end>=limit || ArmySlots.owner(end)!=enemy) return END_FALLBACK;
        return included || BattlePlans.adjacent(last,end) ? END_OK : END_GAP;
    }

    public static boolean commitQuickAttack() {
        return commitQuickAttack(-1);
    }

    public static boolean commitQuickAttack(int endProv) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || ArmyDesk.mode != 2 || ArmyDesk.line == null) return rejectAttack();
        if (ArmyDesk.draftTurn != Game_Calendar.TURN_ID) {
            ArmyDesk.clearMode();
            setFeedback("时间已推进，请重新划进攻线");
            return false;
        }
        if (ArmyDesk.draft == null) return rejectAttack();
        BattlePlans$Plan p = ArmyDesk.line;
        if (!editableFront(p, ArmyDesk.slot) || s.battlePlans == null
                || !s.battlePlans.contains(p) || p.goals == null) return rejectAttack();
        int enemy = ArmyDesk.foe > 0 ? ArmyDesk.foe : p.enemy;
        int status = attackEndState(endProv);
        if (status == END_GAP) {
            ArmyDesk.clearMode();
            setFeedback("划动过快断开，请沿敌境连续划动");
            return false;
        }
        if (status == END_INVALID) return rejectAttack();
        if (status == END_FALLBACK) endProv = (Integer) ArmyDesk.draft.get(ArmyDesk.draft.size() - 1);
        ArrayList<Integer> expected = new ArrayList<Integer>();
        for (Object item : ArmyDesk.draft) {
            Integer id = (Integer) item;
            if (!expected.contains(id)) expected.add(id);
        }
        if (!expected.contains(endProv)) expected.add(endProv);
        ArmyDesk.foe = enemy;
        ArmyDesk.draft.clear();
        ArmyDesk.draft.addAll(expected);
        ArmyDesk.commit();
        if (ArmyDesk.mode != 0 || p.enemy != enemy || !expected.equals(p.goals)) {
            ArmyDesk.clearMode();
            setFeedback("进攻线保存失败，请沿有效敌境重划");
            return false;
        }
        setSuccessFeedback("进攻线已保存，点 ▶执行 发动");
        click();
        return true;
    }

    public static void toggleExecute(long slot) {
        tryToggleExecute(slot);
    }

    static boolean tryToggleExecute(long slot) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || !valid(s, slot)) {
            setFeedback("集团军已失效，请重新选择");
            return false;
        }
        BattlePlans$Plan p = findPrimaryPlan(s, slot);
        if (p == null) {
            setFeedback("作战计划已不存在，请先画前线");
            return false;
        }
        ArmyDesk.select(slot, p);
        boolean wasEnabled = p.enabled;
        if (!canToggleExecute(p)) {
            setFeedback("无进攻目标，无法执行");
            return false;
        }
        ArmyDesk.execute(!wasEnabled, p);
        if (!s.battlePlans.contains(p)) setFeedback("作战计划已不存在");
        else if (p.enabled != wasEnabled) {
            setSuccessFeedback(p.enabled ? "作战计划已启动" : "作战计划已暂停");
            return true;
        }
        else if (!wasEnabled && (p.units == null || p.units.isEmpty())) setFeedback("请先为前线编入部队");
        else setFeedback(wasEnabled ? "作战计划未能暂停" : "作战计划未能启动");
        return false;
    }

    // The plan stores balanced as 0 and cautious as 1. The direct UI uses the reverse.
    private static int swapStance(int stance) {
        return stance == 0 ? 1 : stance == 1 ? 0 : 2;
    }

    public static int getStance(long slotId) {
        return swapStance(getPlanStance(slotId));
    }

    public static void setStance(long slotId, int stance) {
        trySetStance(slotId, stance);
    }

    static boolean trySetStance(long slotId, int stance) {
        if (stance < 0 || stance > 2) {
            setFeedback("姿态无效，切换失败");
            return false;
        }
        return applyStance(slotId, swapStance(stance));
    }

    public static void cycleStance(long slot) {
        applyStance(slot, -1);
    }

    private static boolean applyStance(long slot, int stance) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || !valid(s, slot)) {
            setFeedback("集团军已失效，请重新选择");
            return false;
        }
        BattlePlans$Plan primary = findPrimaryPlan(s, slot);
        if (primary == null) {
            setFeedback("无作战计划，无法调姿态");
            return false;
        }
        if (stance < 0) stance = nextStance(primary.stance);
        primary.stance = stance;
        ArmySlots.changed(s);
        if (!s.battlePlans.contains(primary) || primary.stance != stance) {
            setFeedback("姿态切换失败，请重新选择计划");
            return false;
        }
        setSuccessFeedback(stance == 1 ? "姿态：谨慎" : stance == 2 ? "姿态：激进" : "姿态：均衡");
        return true;
    }

    public static boolean clearAttackLineOnly(long slot) {
        int civ = currentCiv();
        DivisionModel$State s = existingState(civ);
        if (!valid(s, slot) || s.divisions == null) {
            setFeedback("集团军已失效，请重新选择");
            return false;
        }
        BattlePlans$Plan p = findPrimaryPlan(s, slot);
        if (!hasAttackGoals(p)) {
            setFeedback(p == null ? "无作战计划，无法删除" : "没有可删除的进攻线");
            return false;
        }
        resetClearArm();
        p.enabled = false;
        p.holdUntilWar = false;
        p.launched = false;
        p.goals.clear();
        PlanOrders.cancelPlan(s, p);
        PlanOrders.defend(civ, p, s);
        ArmySlots.changed(s);
        Hoi4Hud.invalidateAlerts();
        Unassigned391.dirty();
        setSuccessFeedback("已清除进攻线，部队保留前线驻守");
        return true;
    }

    public static void clearArmyOrders(long slot) {
        tryClearArmyOrders(slot);
    }

    static boolean tryClearArmyOrders(long slot) {
        DivisionModel$State s = currentState();
        if (!bindArmyDesk(s) || !valid(s, slot)) {
            resetClearArm();
            setFeedback("集团军已失效，请重新选择");
            return false;
        }
        BattlePlans$Plan p = findPrimaryPlan(s, slot);
        if (p == null) {
            resetClearArm();
            setFeedback("无作战计划，无法删除");
            return false;
        }
        if (ArmyDesk.panel != null) {
            resetClearArm();
            ArmyDesk.select(slot, p);
            ArmyDesk.remove();
            return !s.battlePlans.contains(p);
        }
        if (!isClearArmed(slot)) {
            pendingClearState = s;
            pendingClearPlan = p;
            pendingClearPlanId = p.id;
            pendingClearSlot = slot;
            pendingClearNs = System.nanoTime();
            setFeedback(CLEAR_PROMPT);
            return false;
        }
        resetClearArm();
        if (s.battlePlans == null || !s.battlePlans.remove(p)) {
            setFeedback("当前计划删除失败");
            return false;
        }
        PlanOrders.cancelPlan(s, p);
        p.enabled = false;
        p.launched = false;
        if (p.goals != null) p.goals.clear();
        if (p.units != null) p.units.clear();
        ArmyDesk.undoTurn = 0;
        ArmyDesk.undoState = null;
        if (ArmyDesk.undoArmies != null) ArmyDesk.undoArmies.clear();
        if (ArmyDesk.undoSources != null) ArmyDesk.undoSources.clear();
        ArmyDesk.select(slot, null);
        ArmySlots.changed(s);
        Hoi4Hud.invalidateAlerts();
        Unassigned391.dirty();
        setSuccessFeedback("已删除当前计划");
        return true;
    }

    public static int computeSplitKeepCount(int total) {
        return total < 2 ? Math.max(0, total) : total / 2;
    }

    public static int splitSelectionHalf() {
        if (FieldTouch.units == null || FieldTouch.units.size() < 2) {
            setFeedback("至少选中 2 个师才能对半拆兵");
            return 0;
        }
        DivisionModel$State s = currentState();
        Set<Long> selected = new HashSet<Long>();
        if (s != null && s.divisions != null && FieldTouch.civ == currentCiv()) {
            for (Object obj : s.divisions) {
                DivisionModel$Division d = (DivisionModel$Division) obj;
                if (d != null && d.men > 0 && FieldTouch.units.contains(d.id)) selected.add(d.id);
            }
        }
        int total = selected.size();
        if (total < 2) {
            setFeedback("至少选中 2 个师才能对半拆兵");
            return 0;
        }
        int keep = computeSplitKeepCount(total);
        clearRailDeployIfActive();
        int kept = 0;
        java.util.Iterator it = FieldTouch.units.iterator();
        while (it.hasNext()) {
            Object id = it.next();
            if (kept < keep && selected.remove(id)) kept++;
            else it.remove();
        }
        int stopped = 0;
        for (Object obj : s.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) obj;
            if (d != null && selected.remove(d.id) && stopManualMarch(s, d)) stopped++;
        }
        FieldTouch.refreshSelection();
        setSuccessFeedback("保留 " + keep + " 师，脱选 " + (total - keep) + " 师（其中 " + stopped + " 师停止行军）");
        return keep;
    }

    private static boolean stopManualMarch(DivisionModel$State s, DivisionModel$Division d) {
        if (isLockedLanding(d) || d.retreatRoute162 > 0 || s.orders == null) return false;
        boolean marching = d.moving || d.marchTarget != 0L;
        boolean removed = false;
        for (int i = s.orders.size() - 1; i >= 0; i--) {
            DivisionModel$Order order = (DivisionModel$Order) s.orders.get(i);
            if (order == null || order.divisions == null || !order.divisions.contains(d.id)) continue;
            if (order.combatSuspended || order.battleDays397k > 0 || PlanOrders.origin(order, d.id) != 0L) return false;
        }
        for (int i = s.orders.size() - 1; i >= 0; i--) {
            DivisionModel$Order order = (DivisionModel$Order) s.orders.get(i);
            if (order != null && order.divisions != null && order.divisions.contains(d.id)) {
                PlanOrders.remove(s, d.id, order);
                removed = true;
            }
        }
        if (!removed && s.battlePlans != null) for (Object obj : s.battlePlans) {
            BattlePlans$Plan p = (BattlePlans$Plan) obj;
            if (p != null && p.units != null && p.units.contains(d.id)) return false;
        }
        if (d.moving || d.marchTarget != 0L) {
            LandMarch.target(d, 0L);
            d.moving = false;
        }
        return (removed || marching) && !d.moving && d.marchTarget == 0L;
    }

    public static boolean startFallbackLine(long slot) {
        DivisionModel$State s = currentState();
        if (slot <= 0 || s == null || s.divisions == null || getArmyUnitCount(slot) <= 0 || !valid(s, slot)) {
            if (ArmyDesk.mode == 3 || ArmyDesk.panel != null) ArmyDesk.clearMode();
            setFeedback(valid(s, slot) ? "请先为集团军编入部队" : "集团军已失效，请重新选择");
            return false;
        }
        try {
            clearRailDeployIfActive();
            openLegacyArmyDesk(slot);
            if (ArmyDesk.panel == null || ArmyDesk.slot != slot) {
                ArmyDesk.clearMode();
                setFeedback("无法打开所选集团军面板");
                return false;
            }
            ArmyDesk.start(3);
            if (ArmyDesk.mode != 3 || ArmyDesk.panel == null || ArmyDesk.slot != slot) {
                ArmyDesk.clearMode();
                setFeedback("无法启动后备线绘制");
                return false;
            }
        } catch (RuntimeException failure) {
            ArmyDesk.clearMode();
            setFeedback("后备线初始化失败，请重新选择集团军");
            return false;
        }
        String hint = "后备线：在己方领土划出防守阵地线";
        setSuccessFeedback(hint);
        if (CFG.toast != null) CFG.toast.setInView(hint);
        return true;
    }

    public static boolean isRailDeployActive() {
        return FieldTouch.armyTarget && Rail398t.mapRail();
    }

    public static void clearRailDeployIfActive() {
        if (isRailDeployActive()) FieldTouch.armyTarget = false;
        Rail398t.forget();
    }

    static boolean selectionBelongsTo(long slot) {
        if (FieldTouch.civ != currentCiv() || FieldTouch.units == null || FieldTouch.units.isEmpty()) return false;
        DivisionModel$State s = currentState();
        for (Object id : FieldTouch.units) {
            if (!(id instanceof Long) || member(s, (Long) id) != slot) return false;
        }
        return true;
    }

    public static boolean toggleRailDeploy(long slot) {
        if (isRailDeployActive() && (slot <= 0 || selectionBelongsTo(slot))) {
            Rail398t.forget();
            FieldTouch.armyTarget = false;
            setSuccessFeedback("已关闭铁路战略部署");
            return false;
        }
        if (slot > 0) {
            if (getArmyUnitCount(slot) <= 0) {
                setFeedback("请先为集团军编入部队");
                return false;
            }
            if (!trySelectArmyUnits(slot)) return false;
        }
        if (FieldTouch.units == null || FieldTouch.units.isEmpty()) {
            setFeedback("请先选中有兵部队再开启铁路部署");
            return false;
        }
        Rail398t.forget();
        Rail398t.modeButton(13);
        if (!isRailDeployActive()) {
            Rail398t.forget();
            FieldTouch.armyTarget = false;
            setFeedback("铁路部署未开启，请重新选择部队");
            return false;
        }
        clearSuccessFeedback();
        return true;
    }

    private static void selectUnits(long slot, int prov) {
        clearRailDeployIfActive();
        if (FieldTouch.units == null) return;
        DivisionModel$State s = currentState();
        if (s == null || s.divisions == null || (slot > 0 && s.armyMembers == null)) return;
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
        trySelectArmyUnits(slot);
    }

    static boolean trySelectArmyUnits(long slot) {
        DivisionModel$State s = currentState();
        if (!valid(s, slot)) {
            setFeedback("集团军已失效，请重新选择");
            return false;
        }
        int expected = count(s, slot);
        selectUnits(slot, 0);
        if (expected == 0 || FieldTouch.units == null || FieldTouch.units.size() != expected || !selectionBelongsTo(slot)) {
            setFeedback(expected == 0 ? "集团军没有可选的师" : "全选失败，请重新选择集团军");
            return false;
        }
        setSuccessFeedback("已全选集团军 " + expected + " 师");
        return true;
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
        if (s != null && s.divisions != null && s.armyMembers != null && prov > 0) for (Object obj : s.divisions) {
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
        if (s != null && s.divisions != null && s.armyMembers != null && prov > 0) for (Object obj : s.divisions) {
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
        if (!bindArmyDesk(s) || !valid(s, slot)) {
            setFeedback("请先选择集团军");
            return;
        }
        if (ArmyDesk.panel == null) {
            BattlePlans.openFromProvinceAction();
            s = currentState();
            if (ArmyDesk.panel == null || !bindArmyDesk(s) || !valid(s, slot)) {
                setFeedback("无法打开集团军高级面板");
                return;
            }
            FieldTouch.armySlot(slot);
            if (ArmyDesk.slot != slot) ArmyDesk.pickArmy(slot);
            return;
        }
        ArmyDesk.pickArmy(slot);
        ArmyDesk.more();
    }
}
