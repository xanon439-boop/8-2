package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * v387：陆军操作收尾（基于 GPT Earth6596e）。
 *  1. 点卡片编入后，底部集团军栏旁出现“撤销编入”（8 秒），点一下把这次编入的师放回原集团军、原计划。
 *  6. 打开某个集团军时，地图上属于它的兵牌加金框高亮，一眼看出兵在哪。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army382 {
    private Army382() {}

    static final Color GOLD = new Color(0.98f, 0.80f, 0.30f, 1f);
    private static final long UNDO_MS = 8000L;

    // ------------------------------------------------------------ 1：撤销编入

    private static final class PlanSnap {
        List units;
        Map relief, blocked;
        Set paused;
        int prepared, carry;
        boolean enabled;
        String status;

        PlanSnap(BattlePlans$Plan p) {
            units = p.units == null ? null : new ArrayList(p.units);
            relief = p.relief == null ? null : new HashMap(p.relief);
            blocked = p.blockedReasons == null ? null : new HashMap(p.blockedReasons);
            paused = p.pausedUnits == null ? null : new HashSet(p.pausedUnits);
            prepared = p.prepared;
            carry = p.planningCarry376;
            enabled = p.enabled;
            status = p.status;
        }
    }

    private static final class Undo {
        Object game;
        int turn;
        DivisionModel$State st;
        long target, at;
        int count;
        final Map<Object, Object> before = new HashMap<Object, Object>(); // 师 → 原集团军（null 为空闲）
        final Map<Object, Object> after = new HashMap<Object, Object>();
        final IdentityHashMap<BattlePlans$Plan, PlanSnap> plansBefore = new IdentityHashMap<BattlePlans$Plan, PlanSnap>();
        final IdentityHashMap<BattlePlans$Plan, List> plansAfter = new IdentityHashMap<BattlePlans$Plan, List>();
    }

    private static Undo last;
    private static int bx, by, bw, bh;
    private static boolean shown, pressed;

    /** 替代 Army379.submit 里的 Army378Ops.assignFromMap：编入前后各拍一张快照，供撤销。 */
    static int assign(Army378Ops$Selection s, long target) {
        DivisionModel$State st = Army379.state();
        Map<Object, Object> members = new HashMap<Object, Object>();
        IdentityHashMap<BattlePlans$Plan, PlanSnap> plans = new IdentityHashMap<BattlePlans$Plan, PlanSnap>();
        try {
            if (st != null && st.armyMembers != null) members.putAll(st.armyMembers);
            if (st != null && st.battlePlans != null)
                for (Object o : st.battlePlans) if (o instanceof BattlePlans$Plan) plans.put((BattlePlans$Plan) o, new PlanSnap((BattlePlans$Plan) o));
        } catch (RuntimeException ignored) {
            st = null;
        }
        int n = Army378Ops.assignFromMap(s, target);
        if (n <= 0 || st == null || st.armyMembers == null) return n;
        try {
            Undo u = new Undo();
            u.game = CFG.game;
            u.turn = Game_Calendar.TURN_ID;
            u.st = st;
            u.target = target;
            u.count = n;
            u.at = System.currentTimeMillis();
            Set keys = new HashSet(members.keySet());
            keys.addAll(st.armyMembers.keySet());
            for (Object k : keys) {
                Object was = members.get(k), now = st.armyMembers.get(k);
                if (was == null ? now != null : !was.equals(now)) {
                    u.before.put(k, was);
                    u.after.put(k, now);
                }
            }
            if (st.battlePlans != null) for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                PlanSnap b = plans.get(p);
                List nowUnits = p.units == null ? null : new ArrayList(p.units);
                if (b != null && (b.units == null ? nowUnits != null : !b.units.equals(nowUnits))) {
                    u.plansBefore.put(p, b);
                    u.plansAfter.put(p, nowUnits);
                }
            }
            last = u.before.isEmpty() ? null : u;
            int over = Command375.armyDivisions(st, target) - Command375.ARMY_LIMIT;
            if (over > 0) FieldTouch.note("已编入 " + Command375.armyName(st, target) + " " + n + " 个师 · 超编 " + over + " 个，将领加成削减");
        } catch (RuntimeException ignored) {
            last = null;
        }
        return n;
    }

    private static boolean undoLive() {
        Undo u = last;
        if (u == null) return false;
        if (System.currentTimeMillis() - u.at > UNDO_MS || u.game != CFG.game || u.turn != Game_Calendar.TURN_ID
                || u.st != Army379.state()) {
            last = null;
            return false;
        }
        return true;
    }

    static void undo() {
        Undo u = last;
        last = null;
        if (u == null || u.st == null || u.st.armyMembers == null) return;
        int back = 0;
        synchronized (PhaseSettlement.class) {
            for (Map.Entry<Object, Object> e : u.before.entrySet()) {
                Object now = u.st.armyMembers.get(e.getKey());
                Object expect = u.after.get(e.getKey());
                if (expect == null ? now != null : !expect.equals(now)) continue; // 之后又被动过，不碰
                if (e.getValue() == null) u.st.armyMembers.remove(e.getKey());
                else u.st.armyMembers.put(e.getKey(), e.getValue());
                back++;
            }
            for (Map.Entry<BattlePlans$Plan, PlanSnap> e : u.plansBefore.entrySet()) {
                BattlePlans$Plan p = e.getKey();
                PlanSnap b = e.getValue();
                List nowUnits = p.units == null ? null : new ArrayList(p.units);
                List expect = u.plansAfter.get(p);
                if (expect == null ? nowUnits != null : !expect.equals(nowUnits)) continue;
                p.units = b.units == null ? null : new CopyOnWriteArrayList(b.units);
                if (p.relief != null && b.relief != null) { p.relief.clear(); p.relief.putAll(b.relief); }
                if (p.blockedReasons != null && b.blocked != null) { p.blockedReasons.clear(); p.blockedReasons.putAll(b.blocked); }
                if (p.pausedUnits != null && b.paused != null) { p.pausedUnits.clear(); p.pausedUnits.addAll(b.paused); }
                p.prepared = b.prepared;
                p.planningCarry376 = b.carry;
                p.enabled = b.enabled;
                p.status = b.status;
            }
            ArmySlots.changed(u.st);
        }
        try {
            Hoi4Hud.invalidateAlerts();
        } catch (RuntimeException ignored) {}
        FieldTouch.note(back > 0 ? "已撤销编入，" + back + " 个师回到原来的集团军（行军命令需重新下达）" : "部队已变化，无法撤销");
    }

    // ------------------------------------------------------------ 绘制（AoCGame 在 Army379.draw 之后调用）

    static void draw(SpriteBatch b) {
        shown = false;
        try {
            highlight(b);
            if (!undoLive() || Army379.stripTop <= 0) return;
            int p = Math.max(3, CFG.PADDING);
            String s = "撤销编入";
            bh = Math.max(CFG.TEXT_HEIGHT + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
            bw = CFG.frontTextWidth(s) + p * 4;
            by = Army379.stripTop;
            bx = Army379.stripRight + p;
            int hi = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p;
            if (bx + bw > hi) bx = Army379.stripLeft - p - bw;
            if (bx < Math.max(0, AoCGame.LEFT)) return;
            IndustryUi$StockCard.rect(b, bx, by, bw, bh, GOLD);
            IndustryUi$StockCard.rect(b, bx + 1, by + 1, bw - 2, bh - 2, pressed ? Army378.BTN_ON : Army378.BTN);
            UiLayout.text(b, s, bx, by + (bh - CFG.TEXT_HEIGHT) / 2, bw, CFG.TEXT_HEIGHT, GOLD, true);
            shown = true;
        } catch (RuntimeException ignored) {
            shown = false;
        } finally {
            b.setColor(Color.WHITE);
        }
    }

    private static boolean inside(int x, int y) {
        return shown && x >= bx && x < bx + bw && y >= by && y < by + bh;
    }

    static boolean down(int x, int y, int ptr) {
        if (ptr == 0 && inside(x, y)) {
            pressed = true;
            return true;
        }
        pressed = false;
        return Army378.down(x, y, ptr);
    }

    static boolean move(int x, int y, int ptr) {
        if (pressed) return true;
        return Army378.move(x, y, ptr);
    }

    static boolean up(int x, int y, int ptr) {
        if (pressed) {
            pressed = false;
            if (ptr == 0 && inside(x, y)) {
                try {
                    undo();
                } catch (RuntimeException ex) {
                    FieldTouch.note("撤销失败");
                }
            }
            return true;
        }
        return Army378.up(x, y, ptr);
    }

    // ------------------------------------------------------------ 6：选中集团军的兵牌高亮

    private static void highlight(SpriteBatch b) {
        if (ArmyDesk.panel == null || ArmyDesk.slot == 0 || Tilt381.drawnK > 0.002f) return;
        DivisionModel$State st = ArmyDesk.s;
        if (st == null || st.armyMembers == null || st.divisions == null) return;
        Set<Integer> provinces = new HashSet<Integer>();
        Long slot = ArmyDesk.slot;
        for (Object o : st.divisions) {
            if (!(o instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d.men > 0 && slot.equals(st.armyMembers.get(d.id))) provinces.add(d.province);
        }
        if (provinces.isEmpty()) return;
        int[] box = FrontRoster.unitBoxes;
        int n = Math.min(FrontRoster.unitCount, box == null ? 0 : box.length);
        int civ = ArmyDesk.c;
        int t = Math.max(2, CFG.PADDING / 2);
        for (int i = 0; i + 5 < n; i += 6) {
            if (box[i + 5] != civ || !provinces.contains(box[i + 4])) continue;
            int x = box[i] - t, y = box[i + 1] - t, w = box[i + 2] + 2 * t, h = box[i + 3] + 2 * t;
            IndustryUi$StockCard.rect(b, x, y, w, t, GOLD);
            IndustryUi$StockCard.rect(b, x, y + h - t, w, t, GOLD);
            IndustryUi$StockCard.rect(b, x, y, t, h, GOLD);
            IndustryUi$StockCard.rect(b, x + w - t, y, t, h, GOLD);
        }
    }
}
