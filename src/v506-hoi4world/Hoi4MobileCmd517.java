package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;
import java.util.List;

@SuppressWarnings("unchecked")
public final class Hoi4MobileCmd517 {
    public static final int MODE_NONE=0, MODE_QUICK_FRONT=1, MODE_QUICK_ATTACK=2, MODE_LONG_BOX=3, MODE_DRAG_ORDER=4;
    private static boolean boxArmed, unitPending, dragUsingExistingSelection, confirmFriendly;
    private static final long BOX_HOLD_MS=260L, FRIENDLY_TAP_MS=320L;
    private static boolean emptyPending, deleteMode;
    private static Map_TouchManager emptyMap;
    private static int waypointPressProv;
    private static long emptySince, deleteSince, armyTapTime, armyTapSlot;
    private static int armyTapCiv, armyTapSession;
    private static final int[] partialFront=new int[64];
    private static int partialCount;
    private static int pendingTarget, pendingCiv, pendingSession;
    private static boolean pendingTapReserved;
    private static long pendingSince, pendingSlot;
    private static Object pendingGame;
    private static DivisionModel$State pendingState;
    private static final java.util.ArrayList<Object> pendingUnits=new java.util.ArrayList<Object>();
    private static int pressBoxIdx=-1, dragStartProv, dragTargetProv, dragKind, dragEtaHours;
    private static final int[] dragChain=new int[16];
    private static int dragChainLen=0;
    private static final int[] drawChainBuf=new int[16];
    private static int dragWarnFort, dragWarnHour=-1;
    private static int lastTapProv, lastTapX, lastTapY, dragCount;
    private static long lastTapNs;
    private static boolean dragWarnNight, dragWarnEncircled;
    private static final StringBuilder dragLabelBuf=new StringBuilder(64);
    private static int pulseProv, confirmFromProv, confirmToProv, frontHintCount;
    private static long confirmTime;
    private static int[] frontHintProvs=new int[256];
    private static final java.util.ArrayList<Object> pressedUnits=new java.util.ArrayList<Object>();
    private static final java.util.ArrayList<Object> savedUnits=new java.util.ArrayList<Object>();
    private static String dragReason;
    private static int mode, sx, sy, x, y, used, px, py;
    private static long modeSlot, pulseTime;
    private static int lastMapX, lastMapY;
    private static int badgeCount=-1;
    private static final StringBuilder badgeText=new StringBuilder(24);
    private static final Color brass=new Color(1f,.84f,.48f,1f);
    private static boolean gestureCancelled;
    private static boolean discardPress, suppressUntilUp, waitAllPointersUp;
    private static Object pressGame;
    private static DivisionModel$State pressState;
    private static int pressCiv, pressSession;
    private static boolean down, dragged, inUp, friendly, quickAttackStarted;
    private static double quickAttackMaxDistSq;
    private static final float[] trail=new float[512];
    private static final Color saved=new Color(1f, 1f, 1f, 1f);
    private static final String FRONT_HINT="点亮起的边境或邻国地块";
    private static Texture white;
    private Hoi4MobileCmd517() {}

    public static boolean hasFrontline(long s) { return Hoi4ArmyQuick517.hasFrontline(s); }
    public static boolean hasAttackGoals(long s) { return Hoi4ArmyQuick517.hasAttackGoals(s); }
    public static int countFrontlineReadyUnits(long s) { return Hoi4ArmyQuick517.countFrontlineReadyUnits(s); }
    public static boolean canCreateArmyFromSelection() { return Hoi4ArmyQuick517.canCreateArmyFromSelection(); }
    public static boolean quickCreateFromSelection() { return Hoi4ArmyQuick517.quickCreateFromSelection(); }
    public static boolean clearAttackLineOnly(long s) { return Hoi4ArmyQuick517.clearAttackLineOnly(s); }
    public static boolean isBoxSelectMode() { return boxArmed || mode==MODE_LONG_BOX; }
    public static void startBoxSelect() {
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        if (ArmyDesk.mode!=0) ArmyDesk.clearMode();
        FieldTouch.tracking=false;
        boxArmed=true;
        play(SoundsManager.SOUND_CLICK2,.75f);
    }
    public static void exitBoxSelect() {
        boolean applied=mode==MODE_LONG_BOX && inUp;
        cancelMode();
        play(SoundsManager.SOUND_CLICK,applied ? .90f : .75f);
    }
    public static void toggleBoxSelect() {
        if (isBoxSelectMode()) exitBoxSelect(); else startBoxSelect();
    }
    public static int getMode() { return mode; }
    public static int getSelectedCount() { return FieldTouch.units.size(); }
    public static long getActiveArmySlot() { return ArmyDesk.slot; }
    public static boolean startFallbackLine(long s) { cancelMode(); return Hoi4ArmyQuick517.startFallbackLine(s); }
    public static boolean isRailDeployActive() { return Hoi4ArmyQuick517.isRailDeployActive(); }
    public static boolean toggleRailDeploy(long s) { cancelMode(); return Hoi4ArmyQuick517.toggleRailDeploy(s); }
    public static int splitSelectionHalf() { return Hoi4ArmyQuick517.splitSelectionHalf(); }
    public static int getArmyUnitCount(long s) { return Hoi4ArmyQuick517.getArmyUnitCount(s); }
    public static int getUnassignedCount() { return Hoi4ArmyQuick517.getUnassignedCount(); }
    public static boolean hasActivePlan(long s) { return Hoi4ArmyQuick517.hasActivePlan(s); }
    public static boolean isPlanExecuting(long s) { return Hoi4ArmyQuick517.isPlanExecuting(s); }
    public static int getPlanStance(long s) { return Hoi4ArmyQuick517.getPlanStance(s); }
    public static void toggleExecute(long s) { Hoi4ArmyQuick517.toggleExecute(s); }
    public static void cycleStance(long s) { Hoi4ArmyQuick517.cycleStance(s); }
    public static int quickFillArmy(long s) { return Hoi4ArmyQuick517.quickFillArmy(s); }
    public static void clearArmyOrders(long s) { Hoi4ArmyQuick517.clearArmyOrders(s); }
    public static void selectArmyUnits(long s) { Hoi4ArmyQuick517.selectArmyUnits(s); }
    public static void openLegacyArmyDesk(long s) { cancelMode(); Hoi4ArmyQuick517.openLegacyArmyDesk(s); }
    public static boolean onCreateFromDock() { return Hoi4ArmyQuick517.quickCreateFromDock(); }
    public static int nextStance(int n) { return Hoi4ArmyQuick517.nextStance(n); }
    public static int capJoinCount(int n,int k,int limit) { return Hoi4ArmyQuick517.capJoinCount(n,k,limit); }
    public static boolean canShowTacticalHud() { return !Vol343.active() && Hoi4ArmyQuick517.currentCiv()>0; }

    public static boolean isTapWithinSlop(int dx,int dy,int slop) {
        return slop>=0 && (double)dx*dx+(double)dy*dy<=(double)slop*slop;
    }
    public static boolean shouldTriggerLongPress(long elapsed,int dx,int dy,int slop) {
        return elapsed>=320 && isTapWithinSlop(dx,dy,slop);
    }
    public static boolean isDoubleTap(long elapsed,int previous,int current) {
        return elapsed>=0 && elapsed<=380 && current>0 && previous==current;
    }
    public static boolean isDoubleTapWithinDist(long lastNs,long nowNs,int lastKey,int curKey,int dx,int dy,int maxDist) {
        long elapsed=nowNs-lastNs;
        return elapsed>=0 && elapsed<=380000000L && isDoubleTap(elapsed/1000000L,lastKey,curKey)
                && isTapWithinSlop(dx,dy,maxDist);
    }
    private static long now() { return System.nanoTime()/1000000L; }
    private static int slop() { return Math.max(10,Math.min(CFG.GAME_WIDTH,CFG.GAME_HEIGHT)/60); }
    private static void play(int sound,float volume) { Hoi4Sound515.tryPlay(CFG.soundsManager,sound,volume); }
    private static void clearPress() {
        down=dragged=unitPending=dragUsingExistingSelection=false;
        emptyPending=false;
        emptyMap=null;
        waypointPressProv=0;
        emptySince=0L;
        partialCount=0;
        pressGame=null;
        pressState=null;
        pressBoxIdx=-1;
        dragStartProv=dragTargetProv=dragKind=dragEtaHours=0;
        dragChainLen=0;
        dragReason=null;
        pressedUnits.clear();
    }
    public static void cancelMode() {
        cancelPendingTap();
        cancelDeleteMode();
        armyTapTime=armyTapSlot=0L;
        armyTapCiv=armyTapSession=0;
        if (mode==MODE_QUICK_FRONT && FRONT_HINT.equals(Hoi4ArmyQuick517.getFeedbackText()))
            Hoi4ArmyQuick517.clearFeedback();
        lastTapProv=0;
        if (ArmyDesk.mode==3 || (quickAttackStarted && ArmyDesk.mode!=0) || (mode==MODE_QUICK_ATTACK && ArmyDesk.mode==2)) {
            ArmyDesk.clearMode();
        }
        quickAttackStarted=false;
        clearPress();
        boxArmed=FieldTouch.boxReady=false;
        mode=used=frontHintCount=0;
        modeSlot=0;
    }
    public static void cancelGesture() {
        cancelPendingTap();
        cardPressed=closePressed=false;
        FieldTouch.tracking=false;
        gestureCancelled=suppressUntilUp=waitAllPointersUp=true;
        if (mode==MODE_QUICK_FRONT && ArmyDesk.mode!=3) clearPress();
        else cancelMode();
    }
    public static void resetAll() {
        if (down) stalePress();
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        gestureCancelled=suppressUntilUp=waitAllPointersUp=true;
        unlockIfReleased();
        resetCombatCard();
        cardPressed=false;
        pulseTime=confirmTime=0L;
        pulseProv=confirmFromProv=confirmToProv=px=py=0;
        confirmFriendly=false;
        friendly=false;
        Hoi4ArmyQuick517.resetClearArm();
    }
    public static void resetSession() {
        pendingTapReserved=false;
        resetAll();
        Arrays.fill(dragChain,0);
        Arrays.fill(drawChainBuf,0);
        Hoi4Waypoint539.resetSession();
    }
    public static boolean isDeleteMode() { return deleteMode; }
    public static void cancelDeleteMode() {
        if (deleteMode && down) clearPress();
        deleteMode=false;
        deleteSince=0L;
    }
    public static boolean toggleDeleteMode() {
        long time=now();
        if (deleteMode) {
            long elapsed=time-deleteSince;
            cancelDeleteMode();
            if (elapsed>=0 && elapsed<=380L) Hoi4ArmyQuick517.clearSelectedArmyPlans();
            return true;
        }
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        if (ArmyDesk.mode!=0) ArmyDesk.clearMode();
        FieldTouch.tracking=false;
        deleteMode=true;
        deleteSince=time;
        return true;
    }
    private static boolean deleteAtPoint() {
        FieldTouch.tracking=false;
        int target=FieldTouch.point();
        if (target>0 && target<CFG.game.getProvincesSize()) Hoi4ArmyQuick517.deletePlanAtProvince(target);
        return true;
    }
    private static boolean anyPointerTouched() {
        return touchedFrom(0);
    }
    private static boolean touchedFrom(int first) {
        if (Gdx.input!=null) {
            for (int i = first, n = Gdx.input.getMaxPointers(); i < n; i++) if (Gdx.input.isTouched(i)) return true;
        }
        return false;
    }
    private static void unlockIfReleased() {
        if (waitAllPointersUp && !anyPointerTouched()) {
            waitAllPointersUp=suppressUntilUp=false;
        }
    }
    private static boolean blocked() {
        if (FieldTouch.pinch || touchedFrom(1) || !canShowTacticalHud() || ResourceMap.active()) return true;
        if (mode!=MODE_QUICK_ATTACK || !quickAttackStarted)
            return !FieldTouch.canBox() || FieldTouch.editing() || !FieldTouch.permitted();
        // Native permitted() rejects every nonzero ArmyDesk mode, including our own stroke.
        return ArmyDesk.mode!=2 || !DivisionTouch.inputReady() || HudInput399s.mapModes(CFG.menuManager)
                || !MapRail.mapPointerEnabled() || SeaMap.specialPicking()
                || (OrderMenu.active!=null && OrderMenu.active.open);
    }
    public static void clearAllSelectionAndMode() {
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        FieldTouch.tracking=false;
        FieldTouch.units.clear();
        FieldTouch.refreshSelection();
        ArmyDesk.slot=0;
        ArmyDesk.panel=null;
    }
    public static void startQuickFront(long slot) {
        int civ=Hoi4ArmyQuick517.currentCiv();
        if (civ<=0 || slot<=0) return;
        DivisionModel$State state=Hoi4ArmyQuick517.currentState();
        if (state==null || state.armySlots==null || !state.armySlots.containsKey(slot)) return;
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        modeSlot=slot; mode=MODE_QUICK_FRONT;
        for (int i=1,n=CFG.game.getProvincesSize();i<n;i++) {
            if (ArmySlots.owner(i)!=civ || SeaMap.sea(i)) continue;
            for (Object obj:ArmySlots.neighbors(i)) {
                int next=(Integer)obj;
                if (next<=0 || next>=n || SeaMap.sea(next)) continue;
                int other=ArmySlots.owner(next);
                if (other>0 && other!=civ && ArmySlots.border(i,civ,other)
                        && (CFG.game.getCivsAtWar(civ,other) || (!CFG.game.isAlly(civ,other)
                        && CFG.game.getMilitaryAccess(civ,other)<=0 && CFG.game.getMilitaryAccess(other,civ)<=0))) {
                    if (frontHintCount==frontHintProvs.length)
                        frontHintProvs=java.util.Arrays.copyOf(frontHintProvs,frontHintCount*2);
                    frontHintProvs[frontHintCount++]=i;
                    break;
                }
            }
        }
        Hoi4ArmyQuick517.setFeedback(FRONT_HINT);
    }
    public static void startQuickAttack(long slot) {
        if (!Hoi4ArmyQuick517.canStartQuickAttack(slot)) {
            Hoi4ArmyQuick517.setFeedback("请先点「前线」沿边境布防");
            return;
        }
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        mode=MODE_QUICK_ATTACK;
        modeSlot=slot;
        used=0;
        quickAttackStarted=false;
    }
    private static boolean hasUnboundUnit(DivisionModel$State state) {
        if (FieldTouch.civ!=Hoi4ArmyQuick517.currentCiv() || FieldTouch.units==null
                || FieldTouch.units.isEmpty() || state==null || state.divisions==null) return false;
        for (int i=0;i<state.divisions.size();i++) {
            DivisionModel$Division d=(DivisionModel$Division)state.divisions.get(i);
            if (d==null || d.men<=0) continue;
            Long key=unitKey(d.id);
            if (!FieldTouch.units.contains(key)) continue;
            Object member=state.armyMembers==null ? null : state.armyMembers.get(key);
            if (!(member instanceof Long) || ((Long)member).longValue()==0) return true;
        }
        return false;
    }
    private static boolean rejectArmyCard() {
        Hoi4ArmyQuick517.playReject();
        return true;
    }
    public static boolean onTapArmyCard(long slot) {
        return onArmyCardTap(slot);
    }
    public static boolean onArmyCardLongPress(long slot) {
        if (slot<=0) return false;
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        return Hoi4ArmyQuick517.transferSelection(slot);
    }
    public static boolean onArmyCardTap(long slot) {
        if (slot<=0) return false;
        long time=now(), elapsed=time-armyTapTime;
        int civ=Hoi4ArmyQuick517.currentCiv(), session=HourlyWarfare399s60.currentSessionId();
        boolean focus=slot==armyTapSlot && slot==ArmyDesk.slot && elapsed>=0 && elapsed<=380L
                && civ==armyTapCiv && session==armyTapSession;
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        cancelMode();
        if (focus) {
            Hoi4ArmyQuick517.focusArmyOnMap(slot);
            return true;
        }
        DivisionModel$State state=Hoi4ArmyQuick517.currentState();
        if ((ArmyDesk.slot<=0 || hasUnboundUnit(state)) && Hoi4ArmyQuick517.assignSelectedToArmy(slot)) {
            if (ArmyDesk.slot==slot) rememberArmyTap(slot,time,civ,session);
            return true;
        }
        if (!Hoi4ArmyQuick517.bindArmyDesk(state)) return rejectArmyCard();
        ArmyDesk.pickArmy(slot);
        if (ArmyDesk.panel!=null) {
            ArmyDesk.end();
            if (!Hoi4ArmyQuick517.bindArmyDesk(state)) return rejectArmyCard();
            ArmyDesk.pickArmy(slot);
        }
        if (ArmyDesk.slot!=slot || ArmyDesk.panel!=null) return rejectArmyCard();
        if (!Hoi4ArmyQuick517.trySelectArmyUnits(slot)) return rejectArmyCard();
        rememberArmyTap(slot,time,civ,session);
        play(SoundsManager.SOUND_CLICK2,.90f);
        return true;
    }
    private static void rememberArmyTap(long slot,long time,int civ,int session) {
        armyTapSlot=slot;
        armyTapTime=time;
        armyTapCiv=civ;
        armyTapSession=session;
    }
    private static void pulse(boolean own) {
        px=x; py=y; friendly=own; pulseTime=now();
    }
    private static void confirmOrder(int from,int target,boolean own) {
        Hoi4Waypoint539.clearDivisions(FieldTouch.units);
        LandMarch.confirm(target);
        pulseProv=confirmToProv=target;
        confirmFromProv=from;
        pulse(own);
        confirmTime=pulseTime;
        confirmFriendly=own;
        play(own ? SoundsManager.SOUND_MOVE_ARMY : SoundsManager.SOUND_WAR,1f);
    }
    private static void cancelPendingTap() {
        pendingTapReserved=false;
        pendingTarget=pendingCiv=pendingSession=0;
        pendingSince=pendingSlot=0L;
        pendingGame=null;
        pendingState=null;
        pendingUnits.clear();
    }
    private static boolean sameSelection() {
        if (CFG.game!=pendingGame || HourlyWarfare399s60.currentSessionId()!=pendingSession
                || Hoi4ArmyQuick517.currentCiv()!=pendingCiv || FieldTouch.civ!=pendingCiv
                || ArmyDesk.slot!=pendingSlot || Hoi4ArmyQuick517.currentState()!=pendingState
                || FieldTouch.units==null || FieldTouch.units.size()!=pendingUnits.size()) return false;
        for (int i=0;i<pendingUnits.size();i++)
            if (!FieldTouch.units.contains(pendingUnits.get(i))) return false;
        return true;
    }
    private static boolean friendlyControl(int civ,int target) {
        int owner=ArmySlots.owner(target);
        return owner==civ || (owner>0 && CFG.game.isAlly(civ,owner));
    }
    private static int marchSource(DivisionModel$State state,int target) {
        for (int i=0;i<state.divisions.size();i++) {
            DivisionModel$Division d=(DivisionModel$Division)state.divisions.get(i);
            if (d!=null && d.men>0 && d.province!=target && FieldTouch.units.contains(unitKey(d.id)))
                return d.province;
        }
        return 0;
    }
    private static void flushPendingTap(long time) {
        if (pendingTarget==0) return;
        if (FieldTouch.pinch || touchedFrom(1) || !sameSelection() || isRailDeployActive()
                || mode!=MODE_NONE || deleteMode || boxArmed || suppressUntilUp || gestureCancelled) {
            cancelPendingTap();
            return;
        }
        if (pendingTapReserved || time-pendingSince<=FRIENDLY_TAP_MS) return;
        int target=pendingTarget, civ=pendingCiv;
        DivisionModel$State state=pendingState;
        cancelPendingTap();
        if (blocked() || state.divisions==null || orderKind(civ,target,false)!=1 || !friendlyControl(civ,target)) return;
        int from=marchSource(state,target);
        if (from>0) confirmOrder(from,target,true);
    }
    public static void flushPendingTapForTest(long nowMs) { flushPendingTap(nowMs); }
    public static boolean onSingleTapOrder() {
        return onSingleTapOrder(now());
    }
    private static boolean onSingleTapOrder(long time) {
        if (FieldTouch.pinch || touchedFrom(1)) { cancelGesture(); return false; }
        if (gestureCancelled || suppressUntilUp || waitAllPointersUp) {
            cancelPendingTap();
            FieldTouch.tracking=false;
            gestureCancelled=false;
            return true;
        }
        if (deleteMode && FieldTouch.button<=0 && !blocked()) return deleteAtPoint();
        if (pendingTarget!=0 && (!sameSelection() || time-pendingSince>FRIENDLY_TAP_MS))
            flushPendingTap(time);
        if (boxArmed || unitPending
                || FieldTouch.button>0 || blocked() || mode!=MODE_NONE || isRailDeployActive()
                || FieldTouch.units==null || FieldTouch.units.isEmpty()) return false;
        if (findHitCounter(Tilt381.screenX,Tilt381.screenY)>=0) return false;
        int civ=Hoi4ArmyQuick517.currentCiv(), target=FieldTouch.point();
        if (civ<=0 || FieldTouch.civ!=civ || target<=0 || target>=CFG.game.getProvincesSize()) return false;
        boolean own=friendlyControl(civ,target);
        if (!own) {
            List<?> stationed=DivisionMap.located(FieldTouch.civ,target);
            if (stationed!=null && !stationed.isEmpty()) return false;
        }
        long elapsed=time-pendingSince;
        boolean rail=own && pendingTarget==target && elapsed>=0 && elapsed<=FRIENDLY_TAP_MS;
        cancelPendingTap();
        int kind=orderKind(civ,target,false);
        if (kind==3) {
            rejectOrder();
            return true;
        }
        DivisionModel$State state=Hoi4ArmyQuick517.currentState();
        if (state==null || state.divisions==null) return false;
        int from=marchSource(state,target);
        if (from<=0) return false;
        x=Tilt381.screenX; y=Tilt381.screenY;
        if (kind==1 && own) {
            if (rail) {
                Hoi4Waypoint539.clearDivisions(FieldTouch.units);
                Hoi4ArmyQuick517.railRedeploySelection(target);
            } else {
                pendingGame=CFG.game;
                pendingState=state;
                pendingCiv=civ;
                pendingSession=HourlyWarfare399s60.currentSessionId();
                pendingSlot=ArmyDesk.slot;
                pendingSince=time;
                pendingTarget=target;
                pendingUnits.addAll(FieldTouch.units);
            }
        } else {
            confirmOrder(from,target,kind==1);
        }
        return true;
    }

    // left, top, right (exclusive), bottom (exclusive), province, civilization.
    // FrontRoster already applies camera movement and zoom. Only tilt may remain.
    private static double left,top,right,bottom;
    private static boolean finite(float v) {
        return !Float.isNaN(v) && !Float.isInfinite(v);
    }
    private static boolean project(int i) {
        int[] boxes=FrontRoster.unitBoxes;
        if (boxes==null || i<0 || i%6!=0 || i>boxes.length-6 || i/6>=FrontRoster.unitCount/6) return false;
        left=boxes[i]; top=boxes[i+1]; right=boxes[i+2]; bottom=boxes[i+3];
        if (right<=left || bottom<=top) return false;
        int bi = i / 6;
        if (UprightCounters.screenBoxes != null && bi >= 0 && bi < UprightCounters.screenBoxes.size()
                && Boolean.TRUE.equals(UprightCounters.screenBoxes.get(bi))) return true;
        float l=(float)left,t=(float)top,r=(float)right,b=(float)bottom;
        float xLT=Tilt381.projectedX(l,t), xRT=Tilt381.projectedX(r,t);
        float xLB=Tilt381.projectedX(l,b), xRB=Tilt381.projectedX(r,b);
        float yT = Tilt381.projectedY(t), yB = Tilt381.projectedY(b);
        if (!finite(xLT) || !finite(xRT) || !finite(xLB) || !finite(xRB)
                || !finite(yT) || !finite(yB)) return false;
        left=Math.min(Math.min(xLT,xRT),Math.min(xLB,xRB));
        right=Math.max(Math.max(xLT,xRT),Math.max(xLB,xRB));
        top=Math.min(yT, yB);
        bottom=Math.max(yT, yB);
        return right>left && bottom>top;
    }
    private static int findHitCounter(int sx,int sy) {
        return findHitCounter(sx,sy,true);
    }
    private static int findHitCounter(int sx,int sy,boolean friendlyOnly) {
        int civ=Hoi4ArmyQuick517.currentCiv();
        int[] boxes=FrontRoster.unitBoxes;
        if (boxes==null) return -1;
        int best=-1;
        double distance=Double.MAX_VALUE;
        for (int i=Math.min(FrontRoster.unitCount,boxes.length)/6*6-6;i>=0;i-=6) {
            if ((friendlyOnly && boxes[i+5]!=civ) || !project(i)) continue;
            if (sx<left || sx>=right || sy<top || sy>=bottom) continue;
            double dx=sx-(left+right)*.5, dy=sy-(top+bottom)*.5, d=dx*dx+dy*dy;
            if (d<distance) { distance=d; best=i/6; }
        }
        return best;
    }
    // One-based chains preserve distinct counters in a single province.
    private static int[] firstCounter=new int[16384], nextCounter=new int[2048];
    private static int[] provinceFlags=new int[16384];
    private static byte[] frameAlertLevel=new byte[16384];
    private static int[] visibleCounters=new int[2048], counterFlags=new int[2048];
    private static double[] screenBounds=new double[2048*4];
    private static int visibleCount;
    private static void resetCounterIndex(int size) {
        int provinces=CFG.game.getProvincesSize();
        if (provinces>firstCounter.length) {
            firstCounter=new int[provinces];
            frameAlertLevel=new byte[provinces];
            provinceFlags=new int[provinces];
        } else Arrays.fill(firstCounter,0);
        if (size/6>nextCounter.length) {
            int capacity=Math.max(size/6,nextCounter.length*2);
            nextCounter=new int[capacity];
            visibleCounters=new int[capacity];
            counterFlags=new int[capacity];
            screenBounds=new double[capacity*4];
        }
    }
    private static void indexCounter(int i,int prov) {
        nextCounter[i/6]=firstCounter[prov];
        firstCounter[prov]=i/6+1;
    }
    private static int cachedL,cachedT,cachedR,cachedB,cachedSize=-1,cachedGeneration,cachedCount;
    public static int getLongBoxCount() { return mode==MODE_LONG_BOX ? box(false) : 0; }
    private static int box(boolean apply) {
        int l=Math.min(sx,x), r=Math.max(sx,x), t=Math.min(sy,y), b=Math.max(sy,y);
        int size=FrontRoster.unitCount;
        if (!apply && cachedGeneration==FrontRoster.generation && cachedSize==size && cachedL==l && cachedR==r && cachedT==t && cachedB==b)
            return cachedCount;
        DivisionModel$State s=Hoi4ArmyQuick517.currentState();
        if (s==null || s.divisions==null) return 0;
        int civ=Hoi4ArmyQuick517.currentCiv(), count=0;
        int[] boxes=FrontRoster.unitBoxes;
        resetCounterIndex(size);
        for (int i=0;i<size;i+=6) {
            int prov=boxes[i+4];
            if (boxes[i+5]!=civ || prov<=0 || prov>=firstCounter.length || !project(i)) continue;
            if (left<=r && right>l && top<=b && bottom>t) indexCounter(i,prov);
        }
        for (int i=0;i<s.divisions.size();i++) {
            DivisionModel$Division d=(DivisionModel$Division)s.divisions.get(i);
            if (d==null || d.men<=0 || d.province<=0 || d.province>=firstCounter.length) continue;
            for (int k=firstCounter[d.province]-1;k>=0;k=nextCounter[k]-1) {
                int boxIdx=k*6;
                if (boxes[boxIdx+4]!=d.province || !FieldTouch.matches(boxIdx,d)) continue;
                if (apply && count==0) {
                    Hoi4ArmyQuick517.clearRailDeployIfActive();
                    FieldTouch.civ=civ;
                    FieldTouch.units.clear();
                }
                count++;
                if (apply) FieldTouch.units.add(d.id);
                break;
            }
        }
        if (apply) { if (count>0) FieldTouch.refreshSelection(); }
        else {
            cachedL=l; cachedR=r; cachedT=t; cachedB=b;
            cachedGeneration=FrontRoster.generation; cachedSize=size; cachedCount=count;
        }
        return count;
    }
    private static DivisionModel$State readPressState() {
        return FrontlineRules.valid(pressCiv) ? CFG.game.getCiv(pressCiv).civGameData.divisionState : null;
    }
    private static boolean stalePress() {
        if (discardPress) return true;
        if (!down || (pressGame==CFG.game && pressSession==HourlyWarfare399s60.currentSessionId()
                && pressCiv==Hoi4ArmyQuick517.currentCiv() && pressState!=null
                && pressState==readPressState())) return false;
        FieldTouch.tracking=false;
        gestureCancelled=discardPress=true;
        cancelMode();
        return true;
    }
    private static void hold() {
        if (stalePress()) return;
        if (!down || suppressUntilUp) return;
        if (FieldTouch.button>0 || blocked()) { resetAll(); return; }
        if (emptyPending) promoteEmptyPress();
    }
    private static void promoteEmptyPress() {
        if (waypointPressProv>0) {
            if (FieldTouch.civ!=pressCiv || FieldTouch.units==null || FieldTouch.units.isEmpty()
                    || isRailDeployActive() || ArmyDesk.mode!=0) clearPress();
            return;
        }
        if (!FieldTouch.units.isEmpty() || isRailDeployActive() || ArmyDesk.mode!=0) {
            clearPress();
            return;
        }
        if (now()-emptySince<BOX_HOLD_MS) {
            if (!isTapWithinSlop(x-sx,y-sy,slop())) clearPress();
            return;
        }
        emptyPending=false;
        mode=MODE_LONG_BOX;
        cachedSize=-1;
        FieldTouch.tracking=FieldTouch.boxReady=false;
        if (emptyMap!=null) emptyMap.setActionMap(true);
        emptyMap=null;
        LineDrag.cancel();
    }
    private static boolean moveWaypointPress(int a,int b) {
        promoteEmptyPress();
        if (!emptyPending || isTapWithinSlop(x-sx,y-sy,slop())) return false;
        // All earlier samples stayed within slop. An early swipe belongs to map panning.
        if (!shouldTriggerLongPress(now()-emptySince,0,0,slop()) || pressState.divisions==null) {
            clearPress();
            return false;
        }
        dragStartProv=marchSource(pressState,waypointPressProv);
        if (dragStartProv<=0) { clearPress(); return false; }
        cancelPendingTap();
        emptyPending=false;
        dragChain[0]=waypointPressProv;
        dragChainLen=1;
        waypointPressProv=0;
        dragged=dragUsingExistingSelection=true;
        FieldTouch.tracking=FieldTouch.boxReady=false;
        if (emptyMap!=null) emptyMap.setActionMap(true);
        emptyMap=null;
        LineDrag.cancel();
        beginDragOrder();
        updateTarget(a,b,false);
        return true;
    }
    private static void sampleFront(int a,int b) {
        if (partialCount>=partialFront.length) return;
        int prov=ArmyDesk.province(a,b);
        if (prov<=0) return;
        for (int i=0;i<partialCount;i++) if (partialFront[i]==prov) return;
        for (int i=0;i<frontHintCount;i++) {
            if (frontHintProvs[i]!=prov) continue;
            partialFront[partialCount++]=prov;
            return;
        }
    }
    private static void sample(int mapX,int mapY) {
        // Screen pixels determine spacing. ArmyDesk takes map coordinates.
        if (used>=2) {
            double dx=x-trail[used-2], dy=y-trail[used-1];
            double dist2=dx*dx+dy*dy;
            if (dist2>24*24) {
                int steps=Math.min(7,(int)Math.ceil(Math.sqrt(dist2)/24.0));
                for (int i=1;i<steps;i++) {
                    int ix=(int)Math.round(lastMapX+((double)mapX-lastMapX)*i/steps);
                    int iy=(int)Math.round(lastMapY+((double)mapY-lastMapY)*i/steps);
                    ArmyDesk.sample(ix,iy);
                }
            }
        }
        ArmyDesk.sample(mapX,mapY);
        lastMapX=mapX; lastMapY=mapY;
        if (used>0 && trail[used-2]==x && trail[used-1]==y) return;
        if (used==trail.length) {
            int write=2;
            for (int read=4;read<used-2;read+=4) {
                trail[write++]=trail[read];
                trail[write++]=trail[read+1];
            }
            trail[write++]=trail[used-2];
            trail[write++]=trail[used-1];
            used=write;
        }
        trail[used++]=x; trail[used++]=y;
    }
    public static boolean onFieldDown(Map_TouchManager map,int a,int b) {
        long downTime=now();
        if (FieldTouch.pinch || touchedFrom(1)) { cancelGesture(); return false; }
        if (ArmyDesk.mode==3 && !down) return false;
        if (suppressUntilUp || FieldTouch.button>0 || blocked()) {
            cancelGesture();
            return false;
        }
        gestureCancelled=false;
        sx=x=Tilt381.screenX; sy=y=Tilt381.screenY;
        discardPress=false;
        pressGame=CFG.game;
        pressSession=HourlyWarfare399s60.currentSessionId();
        pressCiv=Hoi4ArmyQuick517.currentCiv();
        pressState=readPressState();
        down=true; dragged=false;
        if (deleteMode) {
            FieldTouch.tracking=false;
            LineDrag.cancel();
            return true;
        }
        if (mode==MODE_QUICK_FRONT) {
            partialCount=0;
            sampleFront(a,b);
            FieldTouch.tracking=false;
            LineDrag.cancel();
            return true;
        }
        if (mode==MODE_QUICK_ATTACK) {
            if (!Hoi4ArmyQuick517.beginQuickAttack(modeSlot)) { cancelMode(); return true; }
            quickAttackStarted=true;
            quickAttackMaxDistSq=0;
            map.setActionMap(true);
            FieldTouch.tracking=false;
            LineDrag.cancel();
            sample(a,b);
            return true;
        }
        if (boxArmed) {
            mode=MODE_LONG_BOX;
            cachedSize=-1;
        } else {
            boolean empty=FieldTouch.units!=null && FieldTouch.units.isEmpty();
            pressBoxIdx=findHitCounter(x,y,!empty);
            if (pressBoxIdx<0) {
                lastTapProv=0;
                if (FieldTouch.units!=null && pressState!=null && ArmyDesk.mode==0 && !isRailDeployActive()
                        && y>=safeTopY() && !cardPressed && !(cardW>0 && x>=cardX && x<cardX+cardW
                        && y>=cardY && y<cardY+cardH)) {
                    waypointPressProv=0;
                    if (!empty) {
                        if (FieldTouch.civ!=pressCiv || findHitCounter(x,y,false)>=0) { clearPress(); return false; }
                        int prov=ArmyDesk.province(a,b);
                        if (!waypointLand(prov)) { clearPress(); return false; }
                        waypointPressProv=prov;
                    }
                    // Observe only. Native tracking owns the touch until the hold wins.
                    emptyPending=true;
                    emptySince=downTime;
                    long elapsed=downTime-pendingSince;
                    pendingTapReserved=pendingTarget>0 && pendingTarget==waypointPressProv
                            && elapsed>=0 && elapsed<=FRIENDLY_TAP_MS && sameSelection()
                            && friendlyControl(pressCiv,waypointPressProv);
                    emptyMap=map;
                } else clearPress();
                return false;
            }
            if (FrontRoster.unitBoxes[pressBoxIdx*6+5]!=pressCiv) { clearPress(); return false; }
            cancelPendingTap();
            unitPending=true;
            int offset=pressBoxIdx*6;
            dragStartProv=FrontRoster.unitBoxes[offset+4];
            // The roster can be reordered between input events.
            pressedUnits.clear();
            DivisionModel$State state=pressState;
            if (state!=null && state.divisions!=null) for (Object obj:state.divisions) {
                DivisionModel$Division d=(DivisionModel$Division)obj;
                if (d!=null && d.men>0 && d.province==dragStartProv && FieldTouch.matches(offset,d))
                    pressedUnits.add(d.id);
            }
            dragUsingExistingSelection=FieldTouch.civ==pressCiv
                    && !java.util.Collections.disjoint(pressedUnits,FieldTouch.units);
        }
        FieldTouch.tracking=false;
        map.setActionMap(true);
        LineDrag.cancel();
        return true;
    }
    private static void bindPressed(int civ) {
        Hoi4ArmyQuick517.clearRailDeployIfActive();
        FieldTouch.civ=civ;
        FieldTouch.units.clear();
        FieldTouch.units.addAll(pressedUnits);
    }
    private static void rejectOrder() {
        play(SoundsManager.SOUND_CLICK3,.55f);
        Hoi4ArmyQuick517.setFeedback(dragReason);
    }
    private static int orderKind(int civ,int target,boolean usePressed) {
        dragCount=0;
        dragReason="无效目标";
        if (target<=0 || target>=CFG.game.getProvincesSize()) return 3;
        dragReason="海域不可达";
        if (SeaMap.sea(target)) return 3;
        dragReason="未探索";
        if (!FrontlineRules.visible(target)) return 3;
        dragReason="无可用部队";
        if (civ<=0 || (!usePressed && FieldTouch.civ!=civ)) return 3;
        // armyMove reads FieldTouch.units directly. Restore it before committing any order.
        if (usePressed) savedUnits.addAll(FieldTouch.units);
        try {
            if (usePressed) {
                FieldTouch.units.clear();
                FieldTouch.units.addAll(pressedUnits);
            }
            if (FieldTouch.units.isEmpty()) return 3;
            dragReason="无可用路线";
            CampaignOps$ArmyMove move=CampaignOps.armyMove(civ,target);
            if (move==null || move.pass==null || move.pass.isEmpty()) return 3;
            dragCount=move.pass.size();
            return LandMarch.hostile(civ,target) ? 2 : 1;
        } finally {
            if (usePressed) {
                FieldTouch.units.clear();
                FieldTouch.units.addAll(savedUnits);
                savedUnits.clear();
            }
        }
    }
    static int formatDragWarning(StringBuilder out,String eta,int fort,boolean night,boolean encircled) {
        out.setLength(0);
        out.append(eta);
        return appendWarnings(out,fort,night,encircled);
    }
    private static int appendWarnings(StringBuilder out,int fort,boolean night,boolean encircled) {
        int count=0;
        if (fort>0) { out.append(" · 堡").append(fort); count++; }
        if (night) { out.append(" · 夜"); count++; }
        if (encircled) { out.append(" · 敌围"); count++; }
        return count;
    }

    private static boolean waypointLand(int prov) {
        return prov>0 && prov<CFG.game.getProvincesSize() && !SeaMap.sea(prov) && FrontlineRules.visible(prov);
    }
    private static int visitWaypoint(int target) {
        int n=dragChainLen;
        if (n>0 && target==dragChain[n-1]) return target;
        if (waypointLand(target)) {
            if ((n==1 && target==dragStartProv) || (n>=2 && target==dragChain[n-2])) dragChainLen--;
            else if (n<dragChain.length && (n>0 || target!=dragStartProv)) dragChain[dragChainLen++]=target;
        }
        return dragChainLen>0 ? dragChain[dragChainLen-1] : target;
    }
    private static void updateTarget(int a,int b,boolean force) {
        FieldTouch.x=a; FieldTouch.y=b;
        int target=FieldTouch.point();
        if (dragUsingExistingSelection) target=visitWaypoint(target);
        int hour=Clock399s43.hour();
        if (!force && dragKind!=0 && target==dragTargetProv) {
            if (hour!=dragWarnHour) updateWarnings(target,hour);
            return;
        }
        dragTargetProv=target;
        int civ=Hoi4ArmyQuick517.currentCiv();
        if (dragChainLen>=2) {
            // A route via intermediate provinces need not have a valid direct march.
            dragKind=LandMarch.hostile(civ,target) ? 2 : 1;
            dragCount=FieldTouch.units.size();
            updateWarnings(target,hour);
            if (!force) dragEtaHours=Hoi4Waypoint539.estimateChainHours(dragStartProv,dragChain,dragChainLen);
            return;
        }
        dragKind=orderKind(civ,target,!dragUsingExistingSelection);
        updateWarnings(target,hour);
        dragEtaHours=force || dragKind==3 ? 0 : Hoi4HourlyMarch506.estimateDirectMarchHours(
                civ,target,dragUsingExistingSelection ? FieldTouch.units : pressedUnits);
    }
    private static void updateWarnings(int target,int hour) {
        dragWarnHour=hour;
        if (dragKind==2) {
            Province p=CFG.game.getProvince(target);
            dragWarnFort=(int)Math.min(99L,(long)Math.max(0,p.getLevelOfBunker())+Math.max(0,p.getLevelOfFort()));
            dragWarnNight=Hoi4LandBattle500.isProvinceNight(target,hour);
            dragWarnEncircled=Hoi4LandBattle500.isProvinceEncircled(target,p.getCivID());
        } else {
            dragWarnFort=0;
            dragWarnNight=dragWarnEncircled=false;
        }
    }
    private static void beginDragOrder() {
        mode=MODE_DRAG_ORDER;
        unitPending=false;
        lastTapProv=0;
        play(SoundsManager.SOUND_PROVINCE,.45f);
    }
    public static boolean onFieldMove(int a,int b) {
        if (stalePress()) return true;
        if (FieldTouch.pinch || touchedFrom(1)) { cancelGesture(); return false; }
        if (inUp || !down) return false;
        x=Tilt381.screenX; y=Tilt381.screenY;
        if (FieldTouch.button>0 || blocked()) { cancelGesture(); return false; }
        if (emptyPending) {
            if (waypointPressProv>0) return moveWaypointPress(a,b);
            promoteEmptyPress();
            return mode==MODE_LONG_BOX;
        }
        if (mode==MODE_QUICK_ATTACK) {
            double dx=(double)x-sx, dy=(double)y-sy;
            quickAttackMaxDistSq=Math.max(quickAttackMaxDistSq,dx*dx+dy*dy);
            sample(a,b);
            return true;
        }
        if (mode==MODE_LONG_BOX) return true;
        if (!isTapWithinSlop(x-sx,y-sy,slop())) dragged=true;
        if (deleteMode) return !dragged;
        if (mode==MODE_QUICK_FRONT) {
            if (dragged) sampleFront(a,b);
            return true;
        }
        if (unitPending && dragged && (dragUsingExistingSelection
                || !isTapWithinSlop(x-sx,y-sy,strokeThreshold()))) beginDragOrder();
        if (mode==MODE_DRAG_ORDER) updateTarget(a,b,false);
        return unitPending || mode==MODE_DRAG_ORDER;
    }
    private static int strokeThreshold() {
        return Math.max(24,Math.min(CFG.GAME_WIDTH,CFG.GAME_HEIGHT)/36);
    }
    private static void tapCounter() {
        long time=System.nanoTime();
        boolean all=isDoubleTapWithinDist(lastTapNs,time,lastTapProv,dragStartProv,
                x-lastTapX,y-lastTapY,2*slop());
        lastTapProv=all ? 0 : dragStartProv;
        lastTapNs=time;
        lastTapX=x;
        lastTapY=y;
        if (all) {
            pressedUnits.clear();
            for (int i=0;i<pressState.divisions.size();i++) {
                DivisionModel$Division d=(DivisionModel$Division)pressState.divisions.get(i);
                if (d!=null && d.men>0 && d.province==dragStartProv) pressedUnits.add(d.id);
            }
            Hoi4ArmyQuick517.setSuccessFeedback("已全选同省 "+pressedUnits.size()+" 师");
        }
        bindPressed(pressCiv);
        FieldTouch.refreshSelection();
        play(SoundsManager.SOUND_CLICK,.75f);
    }
    public static boolean onFieldUp(int a,int b) {
        boolean reserved=pendingTapReserved;
        pendingTapReserved=false;
        if (stalePress()) { discardPress=false; return true; }
        if (FieldTouch.pinch || touchedFrom(1)) { cancelGesture(); return false; }
        if (suppressUntilUp) {
            unlockIfReleased();
            return false;
        }
        if (inUp) return false;
        if (!down) return false;
        if (FieldTouch.button>0 || blocked()) {
            if (mode==MODE_QUICK_ATTACK) Hoi4ArmyQuick517.setFeedback("地图操作受限，进攻线已取消");
            resetAll();
            return false;
        }
        inUp=true;
        try {
            x=Tilt381.screenX; y=Tilt381.screenY;
            if (emptyPending) {
                promoteEmptyPress();
                if (mode!=MODE_LONG_BOX) {
                    try {
                        if (reserved && emptyPending && isTapWithinSlop(x-sx,y-sy,slop())) {
                            FieldTouch.x=a; FieldTouch.y=b;
                            // A matching second down owns the deadline even if release came later.
                            if (FieldTouch.point()==pendingTarget && onSingleTapOrder(emptySince)) {
                                FieldTouch.tracking=false;
                                return true;
                            }
                        }
                        return false;
                    } finally { clearPress(); }
                }
            }
            down=false;
            if (deleteMode) {
                if (dragged || !isTapWithinSlop(x-sx,y-sy,slop())) return false;
                FieldTouch.x=a; FieldTouch.y=b;
                return deleteAtPoint();
            }
            if (mode==MODE_LONG_BOX) {
                int count=box(true);
                if (count>0) {
                    exitBoxSelect();
                    Hoi4ArmyQuick517.setSuccessFeedback("已框选 "+count+" 师");
                } else {
                    cancelMode();
                    Hoi4ArmyQuick517.playReject();
                    Hoi4ArmyQuick517.setFeedback("未框选到部队，保留原选择");
                }
                return true;
            }
            // Tilt381 supplies screen pixels for slop. a,b are the map target.
            if (unitPending) {
                if (!dragged && isTapWithinSlop(x-sx,y-sy,slop()) && !pressedUnits.isEmpty()) tapCounter();
                else lastTapProv=0;
                clearPress();
                return true;
            }
            if (mode==MODE_DRAG_ORDER) {
                try {
                    if (dragUsingExistingSelection && (FieldTouch.civ!=pressCiv
                            || FieldTouch.units==null || FieldTouch.units.isEmpty())) return true;
                    updateTarget(a,b,true);
                    if (dragUsingExistingSelection && dragChainLen==0) return true;
                    if (dragChainLen>=2) {
                        if (!Hoi4Waypoint539.commitChain(FieldTouch.civ,FieldTouch.units,dragChain,dragChainLen))
                            Hoi4ArmyQuick517.playReject();
                        return true;
                    }
                    if (dragKind==1 || dragKind==2) {
                        if (!dragUsingExistingSelection) {
                            bindPressed(Hoi4ArmyQuick517.currentCiv());
                            FieldTouch.refreshSelection();
                        }
                        confirmOrder(dragStartProv,dragTargetProv,dragKind==1);
                    } else {
                        rejectOrder();
                    }
                    return true;
                } finally { cancelMode(); }
            }
            if (mode==MODE_QUICK_ATTACK) {
                boolean committed=false;
                try {
                    if (!quickAttackStarted || ArmyDesk.mode!=2) {
                        Hoi4ArmyQuick517.setFeedback("绘制模式已结束，请重新划线");
                        return false;
                    }
                    sample(a,b);
                    boolean empty=ArmyDesk.draft==null || ArmyDesk.draft.isEmpty();
                    double dx=(double)x-sx, dy=(double)y-sy;
                    double endDistSq=dx*dx+dy*dy, threshold=strokeThreshold();
                    if (empty && Math.max(endDistSq,quickAttackMaxDistSq)<=threshold*threshold) {
                        Hoi4ArmyQuick517.setFeedback("进攻线太短，请重新划动");
                        return true;
                    }
                    FieldTouch.x=a; FieldTouch.y=b;
                    int endProv=ArmyDesk.province(lastMapX,lastMapY);
                    committed=Hoi4ArmyQuick517.commitQuickAttack(endProv);
                    if (!committed && Hoi4ArmyQuick517.getFeedbackText()==null) {
                        Hoi4ArmyQuick517.setFeedback(empty ? "未划入有效敌省，请划入目标敌国领土"
                                : "进攻线未获接受，请检查前线和敌国目标后重划");
                    }
                    return true;
                } finally {
                    if (committed) cancelMode();
                    else {
                        if (ArmyDesk.mode==2) ArmyDesk.clearMode();
                        quickAttackStarted=false;
                        used=0;
                        clearPress();
                    }
                }
            }
            if (mode==MODE_QUICK_FRONT) {
                FieldTouch.x=a; FieldTouch.y=b;
                boolean partial=dragged || !isTapWithinSlop(x-sx,y-sy,slop());
                if (partial) sampleFront(a,b);
                int target=partial && partialCount>0 ? partialFront[partialCount-1] : FieldTouch.point();
                boolean accepted=partial
                        ? partialCount>0 && Hoi4ArmyQuick517.submitPartialFrontline(partialFront,partialCount)
                        : Hoi4ArmyQuick517.buildQuickBorderFront(modeSlot,target);
                partialCount=0;
                if (accepted) {
                    pulseProv=target;
                    pulse(true); cancelMode();
                }
                FieldTouch.tracking=false;
                return true;
            }
            return false;
        } finally { pressState=null; pressGame=null; inUp=false; }
    }

    public static void invalidateGl() { white=null; resetCombatCard(); }
    private static boolean ready() {
        if (Gdx.app==null || Gdx.gl==null) return false;
        if (white==null || !Gdx.gl.glIsTexture(white.getTextureObjectHandle())) white=createWhite();
        return true;
    }
    private static Texture createWhite() {
        Pixmap pixels = new Pixmap(2, 2, Pixmap$Format.RGBA8888);
        try {
            pixels.setColor(Color.WHITE);
            pixels.fill();
            return new Texture(pixels);
        } finally {
            pixels.dispose();
        }
    }
    private static void line(SpriteBatch b,float a,float c,float d,float e,float thick) {
        // AoCGame's screen camera spans -GAME_HEIGHT..0. Match Image.draw.
        if (Math.max(a,d)<-thick || Math.min(a,d)>CFG.GAME_WIDTH+thick
                || Math.max(c,e)<-thick || Math.min(c,e)>CFG.GAME_HEIGHT+thick) return;
        float dx=d-a, dy=c-e;
        b.draw(white,a,-c-thick/2,0,thick/2,(float)Math.sqrt(dx*dx+dy*dy),
                thick,1,1,(float)Math.toDegrees(Math.atan2(dy,dx)),0,0,2,2,false,false);
    }
    private static void drawArrow(SpriteBatch b,float ax,float ay,float bx,float by,int kind,float alpha,boolean attackTrail) {
        if (alpha<=0 || (attackTrail && used<4)) return;
        int end=attackTrail ? used-2 : 2;
        boolean invalid=kind==3;
        float width=attackTrail ? Math.max(14f,Math.min(20f,CFG.GAME_HEIGHT/54f)) : 8f;
        if (!attackTrail && (Math.max(ax,bx)<-24 || Math.min(ax,bx)>CFG.GAME_WIDTH+24
                || Math.max(ay,by)<-24 || Math.min(ay,by)>CFG.GAME_HEIGHT+24)) return;
        if (attackTrail) {
            bx=trail[end]; by=trail[end+1];
            // Average the final direction over several closely spaced samples.
            for (int i=end-2;i>=0;i-=2) {
                ax=trail[i]; ay=trail[i+1];
                if ((bx-ax)*(bx-ax)+(by-ay)*(by-ay)>=900f) break;
            }
        }
        float dx=bx-ax, dy=by-ay, len=(float)Math.sqrt(dx*dx+dy*dy);
        float ux=len>0 ? dx/len : 0, uy=len>0 ? dy/len : 0;
        float head=Math.min(attackTrail ? width*2.2f : 20f,len*.8f);
        for (int pass=0;pass<2;pass++) {
            float edge=pass==0 ? 2.5f : 0f;
            if (pass==0) b.setColor(.07f,.06f,.06f,.86f*alpha);
            else if (invalid && attackTrail) b.setColor(1f,.22f,.15f,.92f*alpha);
            else if (invalid) b.setColor(.84f,.47f,.45f,.90f*alpha);
            else if (kind==1) b.setColor(.24f,1f,.52f,.92f*alpha);
            else if (kind==2) b.setColor(1f,.2f,.1f,.92f*alpha);
            else b.setColor(1f,.69f,.18f,.77f*alpha);
            float phase=0, thick=width+2*edge;
            float x0=attackTrail ? trail[0] : ax, y0=attackTrail ? trail[1] : ay;
            for (int i=2;i<=end;i+=2) {
                float x1=attackTrail ? trail[i] : bx, y1=attackTrail ? trail[i+1] : by;
                float vx=x1-x0, vy=y1-y0, n=(float)Math.sqrt(vx*vx+vy*vy);
                if (n<=0) continue;
                vx/=n; vy/=n;
                if (invalid) {
                    // Carry dash phase across sample boundaries, even for one-pixel moves.
                    for (float start=-phase;start<n;start+=26f) {
                        float lo=Math.max(0,start), hi=Math.min(n,start+16f);
                        if (hi>lo) line(b,x0+lo*vx,y0+lo*vy,x0+hi*vx,y0+hi*vy,thick);
                    }
                    phase=(phase+n)%26f;
                } else {
                    float trim=i==end ? Math.min(n,head*.48f) : 0;
                    line(b,x0,y0,x1-trim*vx,y1-trim*vy,thick);
                }
                x0=x1; y0=y1;
            }
            if (bx < -48 || by < -48 || bx > CFG.GAME_WIDTH+48 || by > CFG.GAME_HEIGHT+48) continue;
            if (invalid) {
                line(b,bx-11,by-11,bx+11,by+11,5+2*edge);
                line(b,bx-11,by+11,bx+11,by-11,5+2*edge);
            } else if (head>0) {
                for (float k=0;k<=head;k+=2f) {
                    float cx=bx-ux*k, cy=by-uy*k, r=k*.63f+edge;
                    line(b,cx-uy*r,cy+ux*r,cx+uy*r,cy-ux*r,2.3f+edge);
                }
                if (attackTrail) {
                    float baseX=bx-ux*head, baseY=by-uy*head, wing=head*.63f;
                    line(b,bx,by,baseX-uy*wing,baseY+ux*wing,5+2*edge);
                    line(b,bx,by,baseX+uy*wing,baseY-ux*wing,5+2*edge);
                    float u=bx-uy*36, v=by+ux*36;
                    for (int j=1;j<=16;j++) {
                        float t=1-j*.125f, bend=12*(1-t*t);
                        float a=bx+ux*bend-uy*36*t, c=by+uy*bend+ux*36*t;
                        line(b,u,v,a,c,4+edge*2);
                        u=a; v=c;
                    }
                }
            }
        }
    }
    private static int safeTopY() {
        return Math.max(AdaptiveUi.bottom,HudRoot399s43.topHudSafeBottom())+Math.max(4,CFG.PADDING);
    }

    private static void drawBadge(SpriteBatch batch,int rightEdge,int topEdge) {
        int count=getLongBoxCount();
        if (badgeCount!=count) {
            badgeText.setLength(0);
            badgeText.append("已框 ").append(count).append(" 师");
            badgeCount=count;
        }
        int h=Math.max(24,CFG.TEXT_HEIGHT+10), w=h*4;
        int l=Math.max(0,Math.min(rightEdge-w,CFG.GAME_WIDTH-w));
        int t=Math.max(safeTopY(),topEdge>=h+10 ? topEdge-h-10 : Math.min(topEdge+10,CFG.GAME_HEIGHT-h));
        batch.setColor(.81f,.63f,.32f,.98f);
        batch.draw(white,l,-t-h,w,h);
        batch.setColor(.08f,.12f,.14f,.98f);
        batch.draw(white,l+2,-t-h+2,w-4,h-4);
        // label restores both font scales, font ink and batch tint in finally.
        HudClock399s43.label(batch,badgeText,l+3,t+2,w-6,h-4,brass,.94f);
    }
    private static final String[] etaLabels=new String[241];
    private static final StringBuilder frontText=new StringBuilder(24);
    private static int lastReady=-1,lastTotal=-1;
    private static long frontStamp;
    private static float centerX,centerY;
    static {
        etaLabels[0]="—";
        for (int i=1;i<=240;i++) etaLabels[i]="约"+i+"h";
    }

    private static boolean center(int id,float nearX) {
        if (id<=0 || id>=CFG.game.getProvincesSize()) return false;
        Province p=CFG.game.getProvince(id);
        if (p==null) return false;
        double scale=CFG.map.getMapScale().getCurrentScale();
        if (!(scale>0)) return false;
        double u=(double)p.getCenterX()+CFG.map.getMapCoordinates().getPosX();
        double world=CFG.map.getMapBG().getWidth();
        if (world>0) u+=world*Math.rint((nearX/scale-u)/world);
        centerX=(float)(u*scale);
        centerY=(float)(((double)p.getCenterY()+CFG.map.getMapCoordinates().getPosY())*scale);
        return true;
    }

    private static boolean visible(float u,float v,float margin) {
        return u>=-margin && v>=-margin && u<=CFG.GAME_WIDTH+margin && v<=CFG.GAME_HEIGHT+margin;
    }

    private static void diamond(SpriteBatch b,float u,float v,float r) {
        line(b,u-r,v,u,v-r,3); line(b,u,v-r,u+r,v,3);
        line(b,u+r,v,u,v+r,3); line(b,u,v+r,u-r,v,3);
    }

    // Reuse boxed IDs for the game's Long-keyed collections across frames.
    private static final Long[] unitKeys=new Long[16384];
    private static Long unitKey(long id) {
        int mask=unitKeys.length-1, start=(int)id & mask;
        for (int probe=0;probe<8;probe++) {
            int i=(start+probe)&mask;
            Long key=unitKeys[i];
            if (key==null) return unitKeys[i]=Long.valueOf(id);
            if (key.longValue()==id) return key;
        }
        return unitKeys[start]=Long.valueOf(id);
    }

    private static boolean inArmy(DivisionModel$State state,Long key,long slot) {
        if (slot<=0 || state==null || state.divisions==null || state.armyMembers==null) return false;
        Object value=state.armyMembers.get(key);
        return value instanceof Long && ((Long)value).longValue()==slot;
    }

    private static int frontL,frontT,frontR,frontB;
    private static void frontLayer(SpriteBatch b,long ms,long slot,DivisionModel$State state) {
        frontR=0;
        if (mode==MODE_QUICK_FRONT && frontHintCount>0) {
            float wave=.5f+.5f*(float)Math.sin((ms%1600)*Math.PI/800);
            b.setColor(1,.8f,.25f,.48f+.45f*wave);
            for (int i=0;i<frontHintCount;i++)
                if (center(frontHintProvs[i],CFG.GAME_WIDTH*.5f) && visible(centerX,centerY,20))
                    diamond(b,centerX,centerY,11+5*wave);
            if (down && dragged) {
                b.setColor(.24f,1f,.52f,.96f);
                for (int i=0;i<partialCount;i++)
                    if (center(partialFront[i],sx) && visible(centerX,centerY,20))
                        diamond(b,centerX,centerY,18);
            }
        }
        if (slot<=0 || state==null || state.divisions==null || state.armyMembers==null
                || state.battlePlans==null || isBoxSelectMode() || !hasFrontline(slot)) return;
        BattlePlans$Plan plan=Hoi4ArmyQuick517.findPrimaryPlan(state,slot);
        if (plan==null || plan.front==null || plan.front.isEmpty()) return;
        int h=Math.max(24,CFG.TEXT_HEIGHT+10), w=5*h;
        if (!center((Integer)plan.front.get(plan.front.size()/2),CFG.GAME_WIDTH*.5f)
                || !visible(centerX,centerY,w)) return;
        // The legacy counters iterate and box IDs. Refresh only when their inputs change.
        long stamp=slot;
        for (int i=0;i<plan.front.size();i++) stamp=stamp*1000003L+(Integer)plan.front.get(i);
        stamp=stamp*1000003L+plan.front.size();
        for (int i=0;i<state.divisions.size();i++) {
            DivisionModel$Division d=(DivisionModel$Division)state.divisions.get(i);
            if (d!=null && d.men>0 && inArmy(state,unitKey(d.id),slot))
                stamp=stamp*1000003L+d.province+1;
        }
        if (lastReady<0 || stamp!=frontStamp) {
            int ready=countFrontlineReadyUnits(slot), total=getArmyUnitCount(slot);
            if (ready!=lastReady || total!=lastTotal) {
                frontText.setLength(0);
                frontText.append("就绪 ").append(ready).append('/').append(total);
                lastReady=ready; lastTotal=total;
            }
            frontStamp=stamp;
        }
        int pad=Math.max(4,CFG.PADDING), topPad=safeTopY();
        int l=Math.max(pad,Math.min(Math.round(centerX)-w/2,CFG.GAME_WIDTH-w-pad));
        int t=Math.max(topPad,Math.min(Math.round(centerY)-h-16,CFG.GAME_HEIGHT-h-pad));
        frontL=l; frontT=t; frontR=l+w; frontB=t+h;
        cardPanel(b,HudSkin399s43.ARMY_BADGE_BG,l,t,w,h);
        HudClock399s43.label(b,frontText,l,t,w,h,brass,.94f);
    }

    private static void frame(SpriteBatch b,float width) {
        float l=(float)left,t=(float)top,r=(float)right,v=(float)bottom;
        line(b,l,t,r,t,width); line(b,l,v,r,v,width);
        line(b,l,t,l,v,width); line(b,r,t,r,v,width);
    }

    private static void prepareCounters(int civ,DivisionModel$State state,long slot,boolean selected) {
        visibleCount=0;
        int[] boxes=FrontRoster.unitBoxes;
        if (civ<=0 || boxes==null || FrontRoster.unitCount<6) return;
        resetCounterIndex(FrontRoster.unitCount);
        for (int i=0;i<FrontRoster.unitCount;i+=6) {
            int prov=boxes[i+4];
            if (boxes[i+5]!=civ || prov<=0 || prov>=firstCounter.length || !project(i)
                    || right<=0 || bottom<=0 || left>=CFG.GAME_WIDTH || top>=CFG.GAME_HEIGHT) continue;
            indexCounter(i,prov);
            frameAlertLevel[prov]=0;
            provinceFlags[prov]=counterFlags[i/6]=0;
            int p=visibleCount*4;
            screenBounds[p]=left; screenBounds[p+1]=top;
            screenBounds[p+2]=right; screenBounds[p+3]=bottom;
            visibleCounters[visibleCount++]=i;
        }
        if (visibleCount==0 || state==null || state.divisions==null) return;
        for (int j=0;j<state.divisions.size();j++) {
            DivisionModel$Division d=(DivisionModel$Division)state.divisions.get(j);
            if (d==null || d.men<=0 || d.province<=0 || d.province>=firstCounter.length) continue;
            int prov=d.province, head=firstCounter[prov]-1;
            if (head<0) continue;
            Long key=unitKey(d.id);
            int flags=(selected && FieldTouch.units.contains(key) ? 1 : 0)
                    | (inArmy(state,key,slot) ? 2 : 0)
                    | (unitPending && prov==dragStartProv && pressedUnits.contains(key) ? 4 : 0);
            if (flags==0) continue;
            for (int k=head;k>=0;k=nextCounter[k]-1) {
                if (!FieldTouch.matches(k*6,d)) continue;
                provinceFlags[prov]|=flags;
                counterFlags[k]|=flags;
            }
        }
    }
    private static void halos(SpriteBatch b) {
        int minY=HudRoot399s43.topHudSafeBottom();
        int[] boxes=FrontRoster.unitBoxes;
        for (int n=0;n<visibleCount;n++) {
            int i=visibleCounters[n], prov=boxes[i+4], p4=n*4;
            boolean held=unitPending && pressBoxIdx>=0 && boxes[i+4]==dragStartProv;
            boolean pressed=held && pressedUnits.isEmpty() && pressBoxIdx==i/6;
            if (!pressed && provinceFlags[prov]==0) continue;
            int flags=counterFlags[i/6];
            boolean gold=(flags&1)!=0,army=(flags&2)!=0;
            pressed|=held && (flags&4)!=0;
            left=screenBounds[p4]; top=screenBounds[p4+1];
            right=screenBounds[p4+2]; bottom=screenBounds[p4+3];
            // The centered two-pixel stroke extends one pixel above the box.
            if (top-1<minY) continue;
            if (pressed) {
                b.setColor(1,1,.87f,.96f);
                frame(b,2);
            } else if (gold) {
                b.setColor(1,.86f,.34f,.96f);
                frame(b,2);
            }
            if (army) {
                b.setColor(.18f,.87f,.87f,.88f);
                if (gold || pressed) line(b,(float)left,(float)bottom,(float)right,(float)bottom,2);
                else frame(b,2);
            }
        }
    }

    // Keep each segment on the world copy nearest the previous endpoint.
    private static boolean drawChain(SpriteBatch b,int[] chain,int count,float alpha) {
        for (int i=0;i<count;i++) {
            float ax=centerX,ay=centerY;
            if (!center(chain[i],ax)) return false;
            drawArrow(b,ax,ay,centerX,centerY,0,alpha,false);
        }
        return true;
    }
    // Lookup only. Never insert this mutable probe into the Long-keyed selection.
    private static final class SelectionProbe {
        long id;
        public int hashCode() { return (int)(id^(id>>>32)); }
        public boolean equals(Object key) {
            return key==this || (key instanceof Long && ((Long)key).longValue()==id);
        }
    }
    private static final SelectionProbe selectionProbe=new SelectionProbe();
    private static void drawQueuedWaypoints(SpriteBatch b,DivisionModel$State state) {
        if (state==null || state.divisions==null) return;
        int remaining=FieldTouch.units.size();
        for (int i=0;i<state.divisions.size() && remaining>0;i++) {
            DivisionModel$Division d=(DivisionModel$Division)state.divisions.get(i);
            if (d==null || d.men<=0 || d.province<=0) continue;
            selectionProbe.id=d.id;
            if (!FieldTouch.units.contains(selectionProbe)) continue;
            remaining--;
            int count=Hoi4Waypoint539.readDivWaypoints(d.id,drawChainBuf);
            if (count<=0) continue;
            if (!center(d.province,CFG.GAME_WIDTH*.5f)) continue;
            drawChain(b,drawChainBuf,Math.min(count,drawChainBuf.length),.42f);
            return;
        }
    }
    private static void orderArrow(SpriteBatch b,int from,int to,int kind,float alpha,boolean preview) {
        if (!center(from,preview ? sx : CFG.GAME_WIDTH*.5f)) return;
        if (preview && dragChainLen>=2 && !drawChain(b,dragChain,dragChainLen-1,alpha)) return;
        float ax=centerX,ay=centerY,bx=x,by=y;
        if (to>0 && center(to,ax)) { bx=centerX; by=centerY; }
        else if (!preview) return;
        drawArrow(b,ax,ay,bx,by,kind,alpha,false);
        if (!preview) return;
        String label=dragEtaHours>240 ? ">10天" : etaLabels[Math.max(0,dragEtaHours)];
        dragLabelBuf.setLength(0);
        if (kind==1 || kind==2) {
            dragLabelBuf.append(kind==1 ? "移动 " : "进攻 ").append(dragCount).append("师 · ");
            if (dragChainLen>=2 && dragEtaHours>240) dragLabelBuf.append("约").append(dragEtaHours).append('h');
            else dragLabelBuf.append(label);
        } else dragLabelBuf.append(dragReason!=null ? dragReason : "无效目标");
        int warnings=kind==2 ? appendWarnings(dragLabelBuf,dragWarnFort,dragWarnNight,dragWarnEncircled) : 0;
        int h=Math.max(24,CFG.TEXT_HEIGHT+10),w=h*3;
        {
            int units=0;
            for (int i=0;i<dragLabelBuf.length();i++) units+=dragLabelBuf.charAt(i)<128 ? 1 : 2;
            w=Math.min(CFG.GAME_WIDTH,Math.max(w,16+units*(h-8)/2));
        }
        int u=Math.round((ax+bx)*.5f),v=Math.round((ay+by)*.5f);
        if (!visible(u,v,w/2)) return;
        if (Math.abs(ax-bx)<w+28 && Math.abs(ay-by)<h+28) v+=v>h+20 ? -h-16 : h+16;
        int pad=Math.max(4,CFG.PADDING), topPad=safeTopY();
        int safeL=pad+Math.max(0,AoCGame.LEFT), safeR=CFG.GAME_WIDTH-pad-Math.max(0,AoCGame.RIGHT);
        w=Math.min(w,safeR-safeL);
        if (w<=4 || topPad+h>CFG.GAME_HEIGHT-pad) return;
        int l=Math.max(safeL,Math.min(u-w/2,safeR-w));
        int t=Math.max(topPad,Math.min(v-h/2,CFG.GAME_HEIGHT-h-pad));
        if (l<frontR && l+w>frontL && t<frontB && t+h>frontT) {
            int maxT=CFG.GAME_HEIGHT-h-pad;
            t=frontB+pad<=maxT ? frontB+pad : Math.max(topPad,Math.min(maxT,frontT-pad-h));
        }
        if (warnings>0) {
            if (dragWarnEncircled) b.setColor(.15f,.92f,.58f,1f);
            else b.setColor(1f,.68f,.14f,1f);
            b.draw(white,l,-t-h,w,h);
            l+=2; t+=2; w-=4; h-=4;
        }
        b.setColor(.05f,.08f,.1f,.94f);
        b.draw(white,l,-t-h,w,h);
        HudClock399s43.label(b,dragLabelBuf,l,t,w,h,brass,.96f);
    }

    private static void ripple(SpriteBatch b,float f) {
        float u=px,v=py;
        if (pulseProv>0) {
            if (!center(pulseProv,CFG.GAME_WIDTH*.5f)) return;
            u=centerX; v=centerY;
        }
        if (!visible(u,v,76)) return;
        for (int k=0;k<2;k++) {
            float radius=k==0 ? 12+58*f : 5+42*f, a=u+radius,c=v;
            b.setColor(friendly?.16f:1,friendly?1:.4f,friendly?.6f:.1f,(1-f)*(k==0?1:.72f));
            for (int i=1;i<=36;i++) {
                double angle=i*Math.PI/18;
                float nextX=u+radius*(float)Math.cos(angle), nextY=v+radius*(float)Math.sin(angle);
                line(b,a,c,nextX,nextY,3-k); a=nextX; c=nextY;
            }
        }
    }

    private static Object supplyCacheGame;
    private static int supplyCacheSession;
    private static int supplyCacheTurn=-1, supplyCacheHour=-1, supplyCacheCiv=-1;
    private static byte[] supplyCacheLevel=new byte[0];

    static int classifySupplyAlert(int gap,boolean encircled) {
        if (encircled || gap>=50) return 2;
        if (gap>=20) return 1;
        return 0;
    }

    private static int supplyAlert(int prov,int civ) {
        boolean enc=Hoi4LandBattle500.isProvinceEncircled(prov,civ);
        if (enc) return 2;
        if (prov<=0 || prov>=supplyCacheLevel.length) return 0;
        int gap;
        try {
            SupplyNetwork net=SupplyNetwork.published;
            if (CFG.game==null || net==null || SupplyNetwork.publishedGame!=CFG.game
                    || net.nodes==null || prov<=0 || prov>=net.nodes.length
                    || net.coverage==null || net.coverage.length==0) return 0;
            if (supplyCacheLevel[prov]!=0) return supplyCacheLevel[prov]-1;
            gap=Logistics399s36.gap(prov,civ);
        } catch (RuntimeException | LinkageError ignored) {
            return 0;
        }
        int level=classifySupplyAlert(gap,false);
        supplyCacheLevel[prov]=(byte)(level+1);
        return level;
    }

    private static void drawSupplyAlerts(SpriteBatch b,int civ) {
        int[] boxes=FrontRoster.unitBoxes;
        if (boxes==null || FrontRoster.unitCount<6) return;
        if (civ<=0) return;
        int turn=Game_Calendar.TURN_ID, hour=Clock399s43.hour();
        int session=HourlyWarfare399s60.currentSessionId();
        int size=CFG.game.getProvincesSize();
        if (size>supplyCacheLevel.length) supplyCacheLevel=new byte[size];
        if (turn!=supplyCacheTurn || hour!=supplyCacheHour || civ!=supplyCacheCiv
                || session!=supplyCacheSession || supplyCacheGame!=CFG.game) {
            supplyCacheSession=session;
            supplyCacheGame=CFG.game;
            Arrays.fill(supplyCacheLevel,(byte)0);
            supplyCacheTurn=turn;
            supplyCacheHour=hour;
            supplyCacheCiv=civ;
        }
        int pad=Math.max(4,CFG.PADDING), topPad=safeTopY();
        int minX=pad+Math.max(0,AoCGame.LEFT), maxX=CFG.GAME_WIDTH-pad-Math.max(0,AoCGame.RIGHT)-12;
        int maxY=CFG.GAME_HEIGHT-pad-12;
        if (maxX<minX || maxY<topPad) return;
        for (int n=0;n<visibleCount;n++) {
            int i=visibleCounters[n];
            right=screenBounds[n*4+2]; top=screenBounds[n*4+1];
            int prov=boxes[i+4];
            if (prov<=0 || prov>=size || prov>=frameAlertLevel.length) continue;
            // One civ per pass. prepareCounters clears visible entries, zero means uncached.
            int lvl=frameAlertLevel[prov]-1;
            if (lvl<0) {
                lvl=supplyAlert(prov,civ);
                frameAlertLevel[prov]=(byte)(lvl+1);
            }
            if (lvl==0) continue;
            int l=Math.max(minX,Math.min((int)right-9,maxX));
            int t=Math.max(topPad,Math.min((int)top-3,maxY));
            b.setColor(.08f,.05f,.04f,1f);
            b.draw(white,l,-t-12,12,12);
            if (lvl==2) b.setColor(.94f,.1f,.08f,1f);
            else b.setColor(1f,.78f,.12f,1f);
            b.draw(white,l+1,-t-11,10,10);
            if (lvl==2) {
                b.setColor(1f,1f,1f,1f);
                b.draw(white,l+5,-t-7,2,5);
                b.draw(white,l+5,-t-10,2,2);
            }
        }
    }

    public static void drawMapOverlay(SpriteBatch batch) {
        unlockIfReleased();
        hold();
        flushPendingTap(now());
        long ms=now(), age=ms-pulseTime, since=ms-confirmTime, slot=getActiveArmySlot();
        boolean ring=pulseTime>0 && age>=0 && age<650;
        boolean confirmation=confirmTime>0 && since>=0 && since<1400;
        boolean selected=FieldTouch.units!=null && !FieldTouch.units.isEmpty();
        boolean counters=selected || slot>0 || (unitPending && pressBoxIdx>=0);
        boolean idle=!ring && !confirmation && !counters && mode==MODE_NONE;
        if (idle && (FrontRoster.unitBoxes==null || FrontRoster.unitCount<6)) return;
        if (batch==null || CFG.game==null || CFG.map==null || !ready()) return;
        saved.set(batch.getColor());
        try {
            int civ=Hoi4ArmyQuick517.currentCiv();
            if (idle) {
                prepareCounters(civ,null,0,false);
                drawSupplyAlerts(batch,civ);
                return;
            }
            DivisionModel$State state=FrontlineRules.valid(civ) ? CFG.game.getCiv(civ).civGameData.divisionState : null;
            frontLayer(batch,ms,slot,state);
            if (mode==MODE_QUICK_ATTACK && used>=2) {
                if (used==2) {
                    batch.setColor(1,.69f,.18f,.9f);
                    diamond(batch,trail[0],trail[1],9);
                } else {
                    int endState=Hoi4ArmyQuick517.attackEndState(ArmyDesk.province(lastMapX,lastMapY));
                    drawArrow(batch,0,0,0,0,endState>=Hoi4ArmyQuick517.END_INVALID?3:0,1,true);
                    if (endState==Hoi4ArmyQuick517.END_FALLBACK) {
                        int h=Math.max(24,CFG.TEXT_HEIGHT+10), w=6*h;
                        int l=Math.max(0,Math.min(x-w/2,CFG.GAME_WIDTH-w));
                        int t=Math.max(safeTopY(),y>=2*h ? y-2*h : y+h);
                        batch.setColor(.05f,.08f,.1f,.94f);
                        batch.draw(white,l,-t-h,w,h);
                        HudClock399s43.label(batch,"越界，取最后敌省",l,t,w,h,brass,.96f);
                    }
                }
            }
            if (selected && FieldTouch.civ==civ && mode==MODE_NONE && !down && !boxArmed && !deleteMode)
                drawQueuedWaypoints(batch,state);
            prepareCounters(civ,counters ? state : null,slot,selected);
            if (counters && civ>0) halos(batch);
            drawSupplyAlerts(batch,civ);
            if (mode==MODE_LONG_BOX) {
                int l=Math.min(x,sx), r=Math.max(x,sx), t=Math.min(y,sy), b=Math.max(y,sy);
                int minY=safeTopY(), dt=Math.max(t,minY), db=b;
                if (isTapWithinSlop(x-sx,y-sy,slop())) {
                    float radius=Math.min(18,sy-minY), u=sx+radius, v=sy;
                    batch.setColor(.22f,1f,.52f,.72f);
                    for (int i=1;radius>0 && i<=24;i++) {
                        double angle=i*Math.PI/12;
                        float nextX=sx+radius*(float)Math.cos(angle), nextY=sy+radius*(float)Math.sin(angle);
                        line(batch,u,v,nextX,nextY,2);
                        u=nextX; v=nextY;
                    }
                }
                if (db>dt) {
                    batch.setColor(.15f,.9f,.5f,.17f);
                    batch.draw(white,l,-db,r-l,db-dt);
                    batch.setColor(.2f,1,.6f,.95f);
                    if (t>=minY) batch.draw(white,l,-t-1,r-l,t==minY ? 1 : 2);
                    line(batch,l,db,r,db,2);
                    line(batch,l,dt,l,db,2); line(batch,r,dt,r,db,2);
                    batch.setColor(1,.84f,.35f,1);
                    for (int i=0;i<4;i++) {
                        int u=(i&1)==0 ? l : r, v=i<2 ? t : b;
                        if (v-9<minY) continue;
                        line(batch,u-9,v,u+9,v,3); line(batch,u,v-9,u,v+9,3);
                    }
                }
                drawBadge(batch,r,t);
            }
            if (confirmation) {
                float fade=1-since/1400f;
                orderArrow(batch,confirmFromProv,confirmToProv,confirmFriendly?1:2,fade*fade*(3-2*fade),false);
            }
            if (mode==MODE_DRAG_ORDER) {
                int hour=Clock399s43.hour();
                if (hour!=dragWarnHour) updateWarnings(dragTargetProv,hour);
                orderArrow(batch,dragStartProv,dragTargetProv,dragKind,1,true);
            }
            if (ring) ripple(batch,age/650f);
        } finally { batch.setColor(saved); }
    }

    private static final Color cardTint=new Color(1f, 1f, 1f, 1f);
    private static final StringBuilder cardLine=new StringBuilder(96);
    private static int cardProv=-1, cardSession, cardX, cardY, cardW, cardRow, cardClose;
    private static boolean cardHidden, cardPressed, closePressed;

    public static void clearCombatCardBounds() {
        cardW=cardH=0;
        // Invalidate dismissal, but keep ownership of the matching UP.
        closePressed=false;
    }

    private static void resetCombatCard() {
        cardProv=-1;
        clearCombatCardBounds();
        cardHidden=false;
    }

    private static void cardFactor(double value) {
        if (!(value>=0 && value<1000000)) { cardLine.append('—'); return; }
        int n=(int)Math.round(value*100);
        cardLine.append('×').append(n/100).append('.');
        if (n%100<10) cardLine.append('0');
        cardLine.append(n%100);
    }

    private static void cardPanel(SpriteBatch batch,int skin,int left,int top,int w,int h) {
        batch.setColor(1,1,1,1);
        if (HudSkin399s43.draw(batch,skin,left,top,w,h)) return;
        batch.setColor(.48f,.41f,.29f,1);
        batch.draw(white,left,-top-h,w,h);
        batch.setColor(.09f,.12f,.15f,.99f);
        batch.draw(white,left+1,-top-h+1,w-2,h-2);
    }

    private static final int[] cardInts=new int[10];
    private static final double[] cardMults=new double[10];
    private static int cardH;
    private static final int[] cardExtI=new int[48];
    private static final String[] cardExtNames=new String[6];
    private static final StringBuilder battleLine=new StringBuilder(512);
    private static final com.badlogic.gdx.graphics.Color battleGreen=new com.badlogic.gdx.graphics.Color(.22f,.85f,.42f,1f);
    private static final com.badlogic.gdx.graphics.Color battleAmber=new com.badlogic.gdx.graphics.Color(.92f,.72f,.22f,1f);
    private static final com.badlogic.gdx.graphics.Color battleRed=new com.badlogic.gdx.graphics.Color(1f,.39f,.24f,1f);
    private static final com.badlogic.gdx.graphics.Color battleCrimson=new com.badlogic.gdx.graphics.Color(.77f,.12f,.21f,1f);
    private static final com.badlogic.gdx.graphics.Color battleSteel=new com.badlogic.gdx.graphics.Color(.39f,.46f,.51f,1f);
    private static final com.badlogic.gdx.graphics.Color battleTrack=new com.badlogic.gdx.graphics.Color(.045f,.06f,.07f,1f);

    private static int battleBottom(int left,int text,int pad) {
        int bottom=HudLayout399s43.modesY-pad;
        if (left>=HudLayout399s43.modesX) return bottom;
        int armyDockClearance=HudLayout399s43.armyY-Math.max(42,Math.round(CFG.BUTTON_HEIGHT*.68f))
                -Math.max(text+2*pad,CFG.BUTTON_HEIGHT*3/5)-3*pad;
        return Math.min(bottom,armyDockClearance);
    }

    public static void drawCombatModifierCard(SpriteBatch batch) {
        if (HudRoot399s43.drawingTactical) return;
        cardW=cardH=0;
        int prov=CFG.game==null ? -1 : CFG.game.getActiveProvinceID();
        int session=HourlyWarfare399s60.currentSessionId();
        int oldAttack=cardInts[0], oldDefense=cardInts[1];
        boolean found=prov>=0 && Hoi4CombatSnapshot520.readBattle538(prov,Game_Calendar.TURN_ID,
                Clock399s43.hour(),session,cardInts,cardMults,cardExtI,cardExtNames);
        if (oldAttack!=cardInts[0] || oldDefense!=cardInts[1]) closePressed=false;
        if (!found || prov!=cardProv || session!=cardSession) {
            resetCombatCard();
            if (!found) return;
            cardProv=prov;
            cardSession=session;
        }
        if (cardHidden || batch==null || !ready()) { clearCombatCardBounds(); return; }
        int pad=Math.max(4,CFG.PADDING), text=Math.max(12,CFG.TEXT_HEIGHT);
        int right=CFG.GAME_WIDTH-Math.max(0,AoCGame.RIGHT)-pad;
        int safeTop=Math.max(safeTopY(),Math.max(Math.max(HudLayout399s43.clockY+HudLayout399s43.clockH,
                HudLayout399s43.alertsY+HudLayout399s43.alertsH),AdaptiveUi.bottom)+2*pad+Math.max(48,text+2*pad));
        cardY=safeTop;
        int availW=right-Math.max(0,AoCGame.LEFT)-pad;
        int width=Math.min(availW,Math.max(320,text*26));
        int safeBottom=battleBottom(right-width,text,pad);
        cardClose=Math.max(32,text+10);
        int mask=cardExtI[29];
        int bodyH=safeBottom-safeTop-cardClose;
        int fixed=(mask&4)!=0 ? 5 : 4;
        int compactRow=text+Math.max(9,2+(text+2)/6);
        int candidate=Math.min(compactRow,bodyH/(fixed+1));
        int barH=Math.max(2,candidate/7);
        int rows=0;
        // The header bar sits below its label. Paired division bars sit beside theirs.
        if (mask!=0 && availW>=260 && candidate>=text+2+barH && candidate>=2*barH+2) {
            cardRow=candidate;
            rows=Math.min(3,bodyH/cardRow-fixed);
            cardH=cardClose+(fixed+rows)*cardRow;
        } else {
            width=Math.min(Math.max(210,text*14),(right-Math.max(0,AoCGame.LEFT))/2);
            cardRow=Math.min(text+9,(battleBottom(right-width,text,pad)-safeTop-cardClose)/5);
            if (cardRow<Math.max(14,text) || width<144) { clearCombatCardBounds(); return; }
            cardH=cardClose+5*cardRow;
        }
        cardW=width;
        cardX=right-width;
        cardTint.set(batch.getColor());
        try {
            cardPanel(batch,HudSkin399s43.DRAWER_HEADER,cardX,cardY,width,cardClose);
            HudClock399s43.label(batch,rows>0 ? "战役详情" : "战斗修正",cardX,cardY,width-cardClose,cardClose,brass,1f);
            cardPanel(batch,HudSkin399s43.DRAWER_CLOSE,right-cardClose,cardY,cardClose,cardClose);
            if (closePressed) {
                batch.setColor(1f,.58f,.12f,.82f);
                batch.draw(white,right-cardClose+1,-cardY-cardClose+1,cardClose-2,cardClose-2);
                batch.setColor(1f,1f,1f,1f);
            }
            HudClock399s43.label(batch,"×",right-cardClose,cardY,cardClose,cardClose);
            int top=cardY+cardClose;
            cardPanel(batch,HudSkin399s43.DRAWER_CARD,cardX,top,width,cardH-cardClose);
            if (rows>0) {
                drawBattleColumns(batch,top,pad,text,mask,rows);
                return;
            }
            int flags=cardInts[7];
            boolean attack=(flags&16)!=0, defense=(flags&32)!=0;
            for (int row=0;row<5;row++) {
                cardLine.setLength(0);
                if (row==0) {
                    cardLine.append("地形 攻");
                    if (attack) cardFactor(cardMults[0]);
                    else cardLine.append('—');
                    cardLine.append(" 防");
                    if (defense) cardFactor(cardMults[1]);
                    else cardLine.append('—');
                } else if (row==1) {
                    cardLine.append("要塞 ").append(cardInts[5]).append("级  攻");
                    if (attack) cardFactor(cardMults[2]);
                    else cardLine.append('—');
                } else if (row==2) {
                    cardLine.append(cardInts[6]).append("向进攻  ");
                    if ((flags&1)!=0) {
                        cardLine.append("夜战");
                        if (attack) cardFactor(cardMults[3]);
                        else cardLine.append('—');
                    } else cardLine.append("昼战");
                } else if (row==3) {
                    if ((flags&2)!=0) {
                        cardLine.append(attack ? "包围 攻+30%" : "包围 攻—");
                        cardLine.append(defense ? "  防方受困" : "  防—");
                    } else cardLine.append("未包围");
                } else {
                    cardLine.append("输出 攻");
                    if ((flags&4)!=0) cardFactor(cardMults[6]);
                    else cardLine.append('—');
                    cardLine.append(" 防");
                    if ((flags&8)!=0) cardFactor(cardMults[7]);
                    else cardLine.append('—');
                }
                if (cardLine.length()>0) HudClock399s43.label(batch,cardLine,cardX+4,top+row*cardRow,width-8,cardRow);
            }
        } finally { batch.setColor(cardTint); }
    }

    private static int battlePct(int n) {
        return Math.max(0,Math.min(100,n));
    }

    private static void battleRect(SpriteBatch batch,int x,int y,int w,int h,com.badlogic.gdx.graphics.Color color) {
        if (w<=0 || h<=0) return;
        batch.setColor(color);
        batch.draw(white,x,-y-h,w,h);
        batch.setColor(1f,1f,1f,1f);
    }

    private static void battleBar(SpriteBatch batch,int x,int y,int w,int h,int pct,com.badlogic.gdx.graphics.Color color) {
        battleRect(batch,x,y,w,h,battleTrack);
        battleRect(batch,x,y,(battlePct(pct)*w+50)/100,h,color);
    }

    private static void battleName(String name,int limit) {
        if (name==null || name.length()==0) { battleLine.append('—'); return; }
        limit=Math.max(1,Math.min(64,limit));
        for (int i=0;i<name.length();) {
            int cp=name.codePointAt(i);
            i+=Character.charCount(cp);
            if (--limit==0 && i<name.length()) { battleLine.append('…'); break; }
            battleLine.appendCodePoint(cp);
        }
    }

    private static void battleLabel(SpriteBatch batch,int x,int y,int w,int h) {
        if (w>0 && battleLine.length()>0) HudClock399s43.label(batch,battleLine,x,y,w,h);
        battleLine.setLength(0);
    }

    private static void drawBattleColumns(SpriteBatch batch,int top,int pad,int text,int mask,int rows) {
        int mid=cardX+cardW/2, col=cardW/2-2*pad;
        int inner=cardW-2*pad, barH=Math.max(2,cardRow/7);
        boolean tactics=(mask&4)!=0, progress=(mask&1)!=0;
        int body=top+(tactics ? 2 : 1)*cardRow;
        int end=body+(rows+2)*cardRow;
        int split=progress ? (inner*battlePct(cardExtI[0])+50)/100 : 0;
        battleRect(batch,cardX+pad,top+cardRow-barH,split,barH,battleGreen);
        battleRect(batch,cardX+pad+split,top+cardRow-barH,inner-split,barH,progress ? battleCrimson : battleTrack);
        battleRect(batch,mid,body,1,end-body,battleSteel);
        battleLine.setLength(0);
        for (int side=0;side<2;side++) {
            int x=side==0 ? cardX+pad : mid+pad;
            int civ=cardInts[side];
            Civilization country=civ>0 && civ<CFG.game.getCivsSize() ? CFG.game.getCiv(civ) : null;
            String name=country!=null ? country.getCivName() : null;
            if (side==0) {
                battleName(name,col/text-3);
                battleLine.append(' ');
            }
            if (progress) battleLine.append(battlePct(cardExtI[side])).append('%');
            else battleLine.append('—');
            if (side==1) {
                battleLine.append(' ');
                battleName(name,col/text-3);
            }
            battleLabel(batch,x,top,col,cardRow-barH-2);
            if (tactics) {
                boolean countered=cardExtI[14]==side+1;
                int tag=countered ? Math.min(col/2,4*text) : 0;
                battleLine.append(side==0 ? "攻: " : "防: ");
                battleName(Hoi4CombatMath400.tacticName538(cardExtI[12+side]),Math.max(3,(col-tag)/text-2));
                if (side==0) battleLine.append(" (").append(cardExtI[15]).append("h)");
                battleLabel(batch,x,top+cardRow,col-tag,cardRow);
                if (countered) HudClock399s43.label(batch,"已反制!",x+col-tag,top+cardRow,tag,cardRow,battleRed,1f);
            }
            int shield=(mask&8)!=0 ? cardExtI[16+side] : 0;
            int badge=shield==0 ? 0 : Math.min(col/3,3*text);
            battleLine.append("战宽 ");
            if ((mask&2)!=0) battleLine.append(cardExtI[3+side]).append('/').append(cardExtI[5]);
            else battleLine.append('—');
            battleLabel(batch,x,body,col-badge,cardRow);
            if (badge>0) HudClock399s43.label(batch,shield==1 ? "金盾" : "破盾",x+col-badge,body,
                    badge,cardRow,shield==1 ? battleAmber : battleRed,1f);
            int count=(mask&32)!=0 ? Math.min(rows,cardExtI[27+side]) : 0;
            int meter=col/3, gap=Math.max(2,pad/2);
            for (int r=0;r<count;r++) {
                int index=3*side+r, base=30+3*index;
                int y=body+(r+1)*cardRow, by=y+(cardRow-2*barH-2)/2;
                battleName(cardExtNames[index],(col-meter-gap)/text);
                battleLabel(batch,x,y,col-meter-gap,cardRow);
                battleBar(batch,x+col-meter,by,meter,barH,cardExtI[base],battleGreen);
                battleBar(batch,x+col-meter,by+barH+2,meter,barH,cardExtI[base+1],battleAmber);
            }
            if ((mask&2)!=0) battleLine.append("预备 ").append(cardExtI[7+2*side])
                    .append("师 · 增援 ").append(cardExtI[10+side]).append('%');
            else battleLine.append("预备 — · 增援 —");
            battleLabel(batch,x,end-cardRow,col,cardRow);
        }
        battleModifiers(batch,cardX+pad,end,inner,text,mask);
    }

    private static void battleTag(String title,int pct,int limit) {
        if (pct==0 || battleLine.length()>=limit) return;
        int start=battleLine.length();
        if (start>0) battleLine.append("  ");
        battleLine.append(title).append(' ');
        if (pct>0) battleLine.append('+');
        battleLine.append(pct).append('%');
        if (battleLine.length()>limit) battleLine.setLength(start);
    }

    private static void battleModifiers(SpriteBatch batch,int x,int y,int w,int text,int mask) {
        int flags=cardInts[7];
        boolean mods=(mask&16)!=0;
        int finals=((flags&4)!=0 ? 1 : 0)+((flags&8)!=0 ? 1 : 0);
        int tail=Math.min(w/2,finals*5*text);
        int limit=(w-tail)*2/text;
        if (mods) battleTag("渡河",cardExtI[18],limit);
        if ((flags&16)!=0) {
            battleTag("要塞",(int)Math.round((cardMults[2]-1)*100),limit);
            if ((flags&1)!=0) battleTag("夜战",(int)Math.round((cardMults[3]-1)*100),limit);
        }
        if (mods) {
            battleTag("堑壕",cardExtI[23],limit);
            battleTag("计划",cardExtI[24],limit);
            battleTag("攻补给",cardExtI[19],limit);
            battleTag("防补给",cardExtI[20],limit);
            battleTag("攻燃油",cardExtI[21],limit);
            battleTag("防燃油",cardExtI[22],limit);
        }
        if ((flags&2)!=0) battleTag("包围",30,limit);
        if (mods) {
            battleTag("攻超宽",cardExtI[25],limit);
            battleTag("防超宽",cardExtI[26],limit);
        }
        battleLabel(batch,x,y,w-tail,cardRow);
        if ((flags&4)!=0) battleLine.append("攻×").append(Math.round(cardMults[6]*100)).append('%');
        if ((flags&8)!=0) {
            if (battleLine.length()>0) battleLine.append(' ');
            battleLine.append("防×").append(Math.round(cardMults[7]*100)).append('%');
        }
        battleLabel(batch,x+w-tail,y,tail,cardRow);
    }

    public static boolean handleCombatCardTouch(int x,int y,boolean down) {
        boolean inside=cardW>0 && x>=cardX && x<cardX+cardW && y>=cardY && y<cardY+cardH;
        boolean close=inside && x>=cardX+cardW-cardClose && y<cardY+cardClose;
        if (down) {
            if (cardPressed) return true;
            closePressed=close;
            return cardPressed=inside;
        }
        if (!cardPressed) return false;
        cardPressed=false;
        if (closePressed && close) {
            cardHidden=true;
            cardW=0;
            play(SoundsManager.SOUND_CLICK3,1f);
        }
        closePressed=false;
        return true;
    }
}
