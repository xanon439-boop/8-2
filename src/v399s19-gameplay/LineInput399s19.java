package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Commands for the existing desk. The only persistent plan and draft are the game's. */
final class LineInput399s19 implements OrderMenu$Pick {
    // Bit order is also display order. Army378 inserts Details and skips the
    // disband slot immediately before Back, so Back must stay last in the strip.
    private static final int FRONT = 1, ATTACK = 2, STAGE = 4, CONTROL = 8, PLAN = 16,
            UNDO = 32, SWITCH = 64, REDRAW = 128, GENERAL = 256, MORE = 512, BACK = 1024;
    private static final int EDIT = 2048, STANCE = 4096, ARMY = 8192, OTHER = 16384,
            DELETE = 32768;

    private static boolean land(BattlePlans$Plan p) {
        return p != null && p.armySlot == ArmyDesk.slot && !p.marine && !p.fallback
                && p.marshalGroup389 == 0 && p.front != null && p.goals != null && p.units != null;
    }

    private static boolean member(BattlePlans$Plan p) {
        return p != null && p.armySlot == ArmyDesk.slot && ArmyDesk.s != null
                && ArmyDesk.s.battlePlans != null && ArmyDesk.s.battlePlans.contains(p);
    }

    private static boolean currentDesk() {
        return ArmyDesk.game != null && ArmyDesk.game == CFG.game && ArmyDesk.panel != null
                && ArmyDesk.turn == Game_Calendar.TURN_ID && ArmyDesk.slot > 0
                && ArmyDesk.s != null && ArmyDesk.s.battlePlans != null && ArmyDesk.s.armySlots != null
                && ArmyDesk.s.armySlots.containsKey(Long.valueOf(ArmyDesk.slot))
                && ArmyDesk.c > 0 && ArmyDesk.c == FrontRoster.country()
                && DivisionRuntime.state(ArmyDesk.c) == ArmyDesk.s;
    }

    private static boolean undoTransfer(BattlePlans$Plan p) {
        return ArmyDesk.undoState == ArmyDesk.s && ArmyDesk.undoTurn == Game_Calendar.TURN_ID
                && ArmyDesk.undoDest == p && ArmyDesk.picks.isEmpty() && !p.enabled;
    }

    private static int strip() {
        int mask = FRONT | MORE | BACK;
        BattlePlans$Plan p = ArmyDesk.line;
        if (land(p) && member(p)) {
            if (p.front.isEmpty()) return mask | REDRAW | SWITCH;
            mask |= ATTACK | PLAN | CONTROL;
            if (!p.goals.isEmpty()) mask |= STAGE;
            if (LineDesk397u.undoShown() || undoTransfer(p)) mask |= UNDO;
            return mask;
        }
        // ArmyDesk.pickArmy deliberately selects no plan. Leave multi-line
        // targeting to start(2) and chooseLine(false), never guess from list order.
        mask |= GENERAL;
        if (ArmyDesk.s == null || ArmyDesk.s.battlePlans == null) return mask;
        List<?> plans = ArmyDesk.s.battlePlans;
        for (int i = 0; i < plans.size(); i++) {
            BattlePlans$Plan other = (BattlePlans$Plan) plans.get(i);
            if (other == null || other.armySlot != ArmyDesk.slot) continue;
            mask |= SWITCH;
            if (p == null && land(other) && !other.front.isEmpty()) return mask | ATTACK;
        }
        return mask;
    }

    private static int key(int mask, int index) {
        if (index < 0) return 0;
        while (mask != 0 && index-- > 0) mask &= mask - 1;
        return Integer.lowestOneBit(mask);
    }

    static int count() { return Integer.bitCount(strip()); }

    static String label(int index) {
        int action = key(strip(), index);
        BattlePlans$Plan p = ArmyDesk.line;
        switch (action) {
            case FRONT: return "画前线";
            case ATTACK: return p != null && !p.goals.isEmpty() ? "改进攻线" : "画进攻线";
            case STAGE: return "追加阶段";
            case CONTROL:
                if (p.enabled) return "暂停本线";
                return p.goals.isEmpty() || p.units.isEmpty() ? "配兵" : "执行本线";
            case PLAN: return "本线计划";
            case UNDO:
                if (LineDesk397u.undoShown()) return "撤销绘制";
                return ArmyDesk.createdByTransfer ? "撤销建线" : "撤销调兵";
            case SWITCH: return "选战线";
            case REDRAW: return "重画本线";
            case GENERAL: return "将领";
            case MORE: return "调整";
            case BACK: return "返回地图";
            default: return "";
        }
    }

    static boolean primary(int index) {
        int mask = strip();
        int action = key(mask, index);
        if ((mask & PLAN) != 0) {
            BattlePlans$Plan p = ArmyDesk.line;
            return action == (!p.enabled && !p.units.isEmpty() && p.goals.isEmpty() ? ATTACK : CONTROL);
        }
        return action == ((mask & REDRAW) != 0 ? REDRAW : (mask & SWITCH) != 0 ? SWITCH : FRONT);
    }

    private static void plan(BattlePlans$Plan p) {
        if (!LandPlanTouch273.openFront(p, FieldTouch.units)) ArmyDesk.note("战线已变化，请重新选择");
    }

    // Both toolbars must open an ArmySlotMenu child so the temporary menu
    // view change leaves the desk alive. frontRoster edits the supplied set.
    @SuppressWarnings("unchecked")
    static void roster(BattlePlans$Plan p) {
        if (ArmyDesk.mode != 0 || p != ArmyDesk.line || !land(p) || !member(p)
                || p.front.isEmpty() || p.enabled || !currentDesk()) return;
        FieldTouch.frontRoster(p, new LinkedHashSet<Long>(p.units));
    }

    static void tap(int index) {
        int action = key(strip(), index);
        if (action == BACK) {
            SlotStrip.leave();
            return;
        }
        if (action == 0 || !currentDesk() || ArmyDesk.mode != 0 || ArmyDesk.idle) return;
        BattlePlans$Plan p = ArmyDesk.line;
        if (p != null && !member(p)) {
            ArmyDesk.select(ArmyDesk.slot, null);
            ArmyDesk.note("战线已变化，请重新选择");
            return;
        }
        ArmyAllocation.cancel();
        switch (action) {
            case FRONT: SlotStrip.newFront(); break;
            case ATTACK: ArmyDesk.start(2); break;
            case STAGE: ArmyDesk.start(4); break;
            case CONTROL:
                // The same conditions as LandPlanTouch273.canExecute, scoped
                // to the pressed ordinary plan. Never pass null (whole army).
                if (!land(p) || p != ArmyDesk.line || p.front.isEmpty()) return;
                if (p.enabled) ArmyDesk.execute(false, p);
                else if (p.goals.isEmpty() || p.units.isEmpty()) roster(p);
                else ArmyDesk.execute(true, p);
                break;
            case PLAN: plan(p); break;
            case UNDO:
                if (LineDesk397u.undoShown()) LineDesk397u.restore();
                else if (undoTransfer(p)) ArmyDesk.confirmUndo();
                break;
            case SWITCH: ArmyDesk.chooseLine(false); break;
            case REDRAW: ArmyDesk.start(5); break;
            case GENERAL: ArmyDesk.generals(); break;
            case MORE: new LineInput399s19(p).show(); break;
            default: return;
        }
        CFG.setRender_3(true);
    }

    // Allocated only when opening the adjustment menu. ArmyDesk.menu also
    // checks game, state, country, slot and turn before dispatching a choice.
    private final BattlePlans$Plan target;
    private final int options;
    private final int armyStatus;

    private LineInput399s19(BattlePlans$Plan p) {
        target = p;
        armyStatus = LandPlanTouch273.armyStatus(ArmyDesk.s, ArmyDesk.slot);
        int mask = GENERAL | OTHER;
        if ((strip() & SWITCH) != 0 || p != null) mask |= SWITCH;
        if (land(p)) {
            if (!p.front.isEmpty()) {
                mask |= EDIT;
                if (!p.goals.isEmpty()) mask |= STANCE;
            } else mask |= REDRAW;
            mask |= DELETE;
        }
        if (armyStatus != 0) mask |= ARMY;
        options = mask;
    }

    private void show() {
        List<String> items = new ArrayList<String>();
        if ((options & SWITCH) != 0) items.add("切换战线");
        if ((options & REDRAW) != 0) items.add("重画丢失的前线");
        items.add(ArmyDesk.general(ArmyDesk.slot) == null ? "任命将领" : "更换将领");
        if ((options & EDIT) != 0) items.add("调整前线端点或重画闭合线");
        if ((options & STANCE) != 0) items.add("本线进攻倾向");
        if ((options & ARMY) != 0) items.add(LandPlanTouch273.armyLabel());
        items.add("后撤、登陆与其他命令");
        if ((options & DELETE) != 0) items.add("删除本线");
        ArmyDesk.menu((options & DELETE) != 0 ? "调整前线 #" + target.id : "调整集团军", items, this);
    }

    public void choose(int index) {
        if (!currentDesk() || ArmyDesk.mode != 0 || ArmyDesk.line != target
                || target != null && !member(target)) return;
        int action = key(options, index);
        switch (action) {
            case SWITCH: ArmyDesk.chooseLine(false); break;
            case GENERAL: ArmyDesk.generals(); break;
            case OTHER: ArmyDesk.more(); break;
            case ARMY:
                if (armyStatus == LandPlanTouch273.armyStatus(ArmyDesk.s, ArmyDesk.slot))
                    LandPlanTouch273.armyCommand();
                break;
            default:
                if (!land(target)) return;
                if (action == DELETE) ArmyDesk.remove(); // native locked check and confirmation
                else if (action == STANCE && !target.goals.isEmpty()) SlotStrip.stance(target);
                else if (action == EDIT && !target.front.isEmpty()
                        || action == REDRAW && target.front.isEmpty()) ArmyDesk.start(5);
                else return;
        }
        CFG.setRender_3(true);
    }

    // The fallback toolbar and the map use ArmyDesk.held, not the floating
    // bar's pointer tracker. Keep only a press stamp, no references to a game.
    private static long pressedSlot, pressedPlan;
    private static int pressedMode, pressedButton, pressedCount;
    private static String pressedLabel;

    static void beginGesture(int x) {
        pressedSlot = ArmyDesk.slot;
        pressedPlan = ArmyDesk.line == null ? -1 : ArmyDesk.line.id;
        pressedMode = ArmyDesk.mode;
        pressedCount = ArmyDesk.held == 1 ? ArmyDesk.buttons() : 0;
        pressedButton = x < 0 || x >= ArmyDesk.w() ? -1 : x * pressedCount / ArmyDesk.w();
        pressedLabel = pressedCount > 0 && pressedButton >= 0 ? ArmyDesk.action(pressedButton) : null;
    }

    static boolean validGesture() {
        if (ArmyDesk.held != -2 && ArmyDesk.held != 1) return true;
        if (pressedSlot != ArmyDesk.slot || pressedMode != ArmyDesk.mode
                || pressedPlan != (ArmyDesk.line == null ? -1 : ArmyDesk.line.id)) return false;
        if (ArmyDesk.held == -2) return ArmyDesk.draftTurn == Game_Calendar.TURN_ID;
        return pressedLabel != null && pressedCount == ArmyDesk.buttons()
                && ArmyDesk.w() > 0 && pressedButton == ArmyDesk.downX * pressedCount / ArmyDesk.w()
                && pressedLabel.equals(ArmyDesk.action(pressedButton));
    }

    static String cancelLabel() {
        BattlePlans$Plan p = ArmyDesk.line;
        return ArmyDesk.mode == 2 && land(p) && !p.enabled && p.goals.isEmpty()
                ? "只留前线" : "取消";
    }

    // Fixed labels fit the existing measured rows and never allocate on drag.
    static String hint() {
        int mode = ArmyDesk.mode;
        BattlePlans$Plan p = ArmyDesk.line;
        if (mode == 0) {
            if (ArmyDesk.idle || ArmyDesk.roster || !land(p)) return null;
            if (!member(p)) return "战线已变化 · 请重新选择";
            if (p.front.isEmpty()) return "前线已失效 · 可重画";
            if (p.units.isEmpty()) return p.enabled ? "本线缺兵 · 请先暂停" : "尚无部队 · 点配兵";
            if (p.enabled) return p.holdUntilWar ? "已启动 · 等待开战" : "执行中 · 可暂停";
            return p.goals.isEmpty() ? "守备中 · 可画进攻线" : "目标待命 · 点执行本线";
        }
        if (ArmyDesk.pan) return "移图中 · 点继续划线";
        switch (mode) {
            case 1: return ArmyDesk.explicitSelection ? "沿边境拖画 · 松手接画目标" : "沿边境拖画或点选整段";
            case 2:
                if (p != null && p.enabled) return "改线后选择继续执行或暂停";
                return p != null && p.goals.isEmpty() ? "拖画敌境目标 · 松手保存待命" : "拖端点改目标 · 松手保存";
            case 3: return "在本国陆地拖画后撤线";
            case 4: return "拖画下一阶段 · 点完成保存";
            case 5: return ArmyDesk.redrawing ? "重画前线 · 点完成保存" : "从原端点拖动 · 点完成保存";
            case 7: return "点选出发前线";
            default: return null;
        }
    }

    /** Called only for a changed drag accepted by SlotStrip.finishStroke. */
    static void commitStroke() {
        BattlePlans$Plan old = ArmyDesk.line;
        // Marshal389Ui.begin selects a null plan without explicitSelection.
        // SlotStrip.newFront sets it. Leave special editors entirely native.
        if (ArmyDesk.mode == 1 && !ArmyDesk.explicitSelection
                || old != null && (old.marine || old.fallback || old.marshalGroup389 != 0)) {
            ArmyDesk.commit();
            return;
        }
        if (ArmyDesk.draftTurn != Game_Calendar.TURN_ID || !currentDesk()) {
            ArmyDesk.clearMode();
            ArmyDesk.note("命令已过期，请重新画线");
            return;
        }
        DivisionModel$State state = ArmyDesk.s;
        Game game = ArmyDesk.game;
        DivisionUi$Panel panel = ArmyDesk.panel;
        long slot = ArmyDesk.slot;
        int turn = ArmyDesk.turn;
        int count = state.battlePlans.size();
        boolean front = ArmyDesk.mode == 1 && old == null;
        boolean firstGoal = ArmyDesk.mode == 2 && land(old) && !old.enabled && old.goals.isEmpty();
        if (ArmyDesk.mode == 2 && (!land(old) || !member(old) || old.front.isEmpty() || old.enabled)) {
            ArmyDesk.note("请先确认当前战线");
            return;
        }

        // commit() runs all native validation, including the marshal path. Do
        // not start another stroke until commit398v and Edit.finish both return.
        ArmyDesk.commit();
        BattlePlans$Plan p = ArmyDesk.line;
        if (ArmyDesk.mode != 0 || ArmyDesk.s != state || ArmyDesk.game != game
                || ArmyDesk.panel != panel || ArmyDesk.slot != slot || ArmyDesk.turn != turn
                || !currentDesk() || !land(p) || !member(p) || p.front.isEmpty() || p.enabled) return;
        if (front && state.battlePlans.size() == count + 1 && state.battlePlans.get(count) == p
                && ArmyDesk.undoDest == p && ArmyDesk.createdByTransfer && p.goals.isEmpty()) {
            ArmyDesk.start(2);
            if (ArmyDesk.mode == 2) {
                ArmyDesk.note(p.units.isEmpty() ? "前线已存 · 可画目标，仍需配兵" : "前线已存 · 可画目标或只留前线");
                CFG.setRender_3(true);
            }
        } else if (firstGoal && p == old && !p.goals.isEmpty() && state.battlePlans.size() == count) {
            plan(p);
            CFG.setRender_3(true);
        }
    }
}
