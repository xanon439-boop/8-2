package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v379：照 HOI4 简化陆军操作。
 *  · 编入集团军：地图上框选（或点兵牌选中）师之后，底部每张集团军卡片上出现“点此编入”，
 *    直接点卡片就把所选师编进这个集团军，不用先进操作台再找按钮。
 *  · 分兵：选兵栏旁边多一个“分半”（HOI4 的拆分），每个省的所选师只留一半，另一半取消选择，
 *    再点目的地就只调动这一半；可以连续点。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army379 {
    private Army379() {}

    static final Color HILITE = new Color(0.95f, 0.78f, 0.30f, 1f);
    static final Color BAND = new Color(0.10f, 0.09f, 0.05f, 0.82f);
    static final Color FULL = new Color(0.80f, 0.30f, 0.22f, 1f);

    private static final int MAX = 64;
    // 本帧正在画的卡片（cur）和上一帧画完、供点击判断的卡片（ids/rx/ry/rh）
    private static final long[] curId = new long[MAX], ids = new long[MAX];
    private static final int[] cx = new int[MAX], cy = new int[MAX], chh = new int[MAX];
    private static final int[] rx = new int[MAX], ry = new int[MAX], rh = new int[MAX];
    private static int n, hn, frame, barFrame = -10;
    private static int rw;

    // 分半按钮
    private static int sx, sy, sw, sh;
    private static boolean splitShown;

    // 当前手势
    private static int mode; // 0 无 1 卡片 2 分半
    private static long pressId;
    private static int pressX, pressY;

    private static int pad() {
        return Math.max(3, CFG.PADDING);
    }

    private static int slop() {
        return Math.max(3, Math.max(CFG.PADDING * 2, CFG.TEXT_HEIGHT / 2));
    }

    /** 地图底栏只在没打开操作台时可用作编入目标。 */
    private static boolean assigning() {
        try {
            return ArmyDesk.panel == null && !FieldTouch.units.isEmpty() && FieldTouch.context()
                    && FrontRoster.country() == FieldTouch.civ;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static DivisionModel$State state() {
        try {
            int c = FrontRoster.country();
            return c > 0 && DivisionRuntime.active(c) ? DivisionRuntime.state(c) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** FormationDockUi 画地图底栏卡片时调用（经 Army378.card）。 */
    static void card(SpriteBatch b, long id, int x, int y, int h) {
        if (n < MAX) {
            curId[n] = id;
            cx[n] = x;
            cy[n] = y;
            chh[n] = h;
            n++;
        }
        rw = Math.max(1, FormationDockUi.cardWidth());
        if (!assigning()) return;
        try {
            DivisionModel$State st = state();
            if (st == null) return;
            int have = Command375.armyDivisions(st, id), mine = 0;
            for (Object o : FieldTouch.units) {
                Object a = st.armyMembers == null ? null : st.armyMembers.get(o);
                if (a instanceof Long && (Long) a == id) mine++;
            }
            int want = FieldTouch.units.size() - mine;
            boolean fits = want > 0 && have + want <= Command375.ARMY_LIMIT;
            Color c = fits ? HILITE : FULL;
            int t = Math.max(2, pad() / 2);
            IndustryUi$StockCard.rect(b, x, y, rw, t, c);
            IndustryUi$StockCard.rect(b, x, y + h - t, rw, t, c);
            IndustryUi$StockCard.rect(b, x, y, t, h, c);
            IndustryUi$StockCard.rect(b, x + rw - t, y, t, h, c);
            int bh = CFG.TEXT_HEIGHT + pad() * 2;
            IndustryUi$StockCard.rect(b, x + t, y + t, rw - 2 * t, bh, BAND);
            String s = want <= 0 ? "已在本军" : fits ? "点此编入 " + want + " 师" : "名额不足 " + have + "/" + Command375.ARMY_LIMIT;
            UiLayout.text(b, s, x + t, y + t + pad(), rw - 2 * t, CFG.TEXT_HEIGHT, c, true);
        } catch (RuntimeException ignored) {}
    }

    static void barSeen() {
        barFrame = frame;
    }

    /** 每帧（Army378.draw 之后）。 */
    static void draw(SpriteBatch b) {
        frame++;
        hn = n;
        System.arraycopy(curId, 0, ids, 0, n);
        System.arraycopy(cx, 0, rx, 0, n);
        System.arraycopy(cy, 0, ry, 0, n);
        System.arraycopy(chh, 0, rh, 0, n);
        n = 0;
        splitShown = false;
        try {
            if (barFrame < frame - 2 || FieldTouch.units.size() < 2 || FieldTouch.barWidth <= 0) return;
            int p = pad();
            String s = "分半";
            sh = FieldTouch.barHeight;
            sw = Math.max(sh, CFG.frontTextWidth(s) + p * 4);
            sy = FieldTouch.barTop;
            sx = FieldTouch.barLeft + FieldTouch.barWidth + p;
            int hi = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p;
            if (sx + sw > hi) sx = FieldTouch.barLeft - p - sw;
            if (sx < Math.max(0, AoCGame.LEFT)) return;
            IndustryUi$StockCard.rect(b, sx, sy, sw, sh, Army378.EDGE);
            IndustryUi$StockCard.rect(b, sx + 1, sy + 1, sw - 2, sh - 2, mode == 2 ? Army378.BTN_ON : Army378.BTN);
            UiLayout.text(b, s, sx, sy + (sh - CFG.TEXT_HEIGHT) / 2, sw, CFG.TEXT_HEIGHT, Army378.TEXT, true);
            splitShown = true;
        } catch (RuntimeException ignored) {
            splitShown = false;
        } finally {
            b.setColor(Color.WHITE);
        }
    }

    private static int cardAt(int x, int y) {
        for (int i = 0; i < hn; i++)
            if (x >= rx[i] && x < rx[i] + rw && y >= ry[i] && y < ry[i] + rh[i]) return i;
        return -1;
    }

    static boolean down(int x, int y, int ptr) {
        mode = 0;
        if (ptr != 0) return false;
        if (splitShown && x >= sx && x < sx + sw && y >= sy && y < sy + sh) {
            mode = 2;
        } else if (assigning()) {
            int i = cardAt(x, y);
            if (i < 0) return false;
            mode = 1;
            pressId = ids[i];
        } else {
            return false;
        }
        pressX = x;
        pressY = y;
        return true;
    }

    static boolean move(int x, int y, int ptr) {
        if (mode == 0) return false;
        if (Math.abs(x - pressX) > slop() || Math.abs(y - pressY) > slop()) mode = -1;
        return true;
    }

    static boolean up(int x, int y, int ptr) {
        int was = mode;
        mode = 0;
        if (was == 0) return false;
        if (was < 0 || ptr != 0) return true;
        try {
            if (was == 2) {
                if (x >= sx && x < sx + sw && y >= sy && y < sy + sh) split();
            } else if (was == 1) {
                int i = cardAt(x, y);
                if (i >= 0 && ids[i] == pressId && assigning()) {
                    if (Army378Ops.assignFromMap(pressId) > 0) FieldTouch.refreshSelection();
                }
            }
        } catch (RuntimeException ex) {
            FieldTouch.note("操作失败，请重新选择");
        }
        return true;
    }

    /** 每个省的所选师只留一半（向上取整），其余取消选择。 */
    static void split() {
        DivisionModel$State st = state();
        if (st == null) return;
        Map<Integer, List<Long>> byProvince = new LinkedHashMap<Integer, List<Long>>();
        for (Object o : new ArrayList(FieldTouch.units)) {
            if (!(o instanceof Long)) continue;
            DivisionModel$Division d = DivisionModel.find(st, (Long) o);
            if (d == null) continue;
            List<Long> l = byProvince.get(d.province);
            if (l == null) {
                l = new ArrayList<Long>();
                byProvince.put(d.province, l);
            }
            l.add((Long) o);
        }
        int before = FieldTouch.units.size(), dropped = 0;
        for (List<Long> l : byProvince.values()) {
            int keep = (l.size() + 1) / 2;
            for (int i = keep; i < l.size(); i++) {
                FieldTouch.units.remove(l.get(i));
                dropped++;
            }
        }
        if (dropped == 0) {
            FieldTouch.note("每个省只剩一个师，不能再分");
            return;
        }
        FieldTouch.refreshSelection();
        FieldTouch.note("已分半：选中 " + (before - dropped) + " 师，点目的地只调动这些师");
    }
}
