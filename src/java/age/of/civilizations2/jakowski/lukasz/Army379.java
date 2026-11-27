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
 *  · 编入集团军：地图上框选（或点兵牌选中）师之后，屏幕底部正中弹出一排集团军卡片（头像、军名、
 *    将领、n/24、“点此编入 N 师”），最后一张是“+ 新建集团军”；点卡片就把所选师编进去。
 *    卡片多了左右翻页。选兵栏挪到卡片上方。
 *  · 这排卡片常驻底部正中（替代原底栏）：没选师时点卡片选中集团军下命令，选了师时点卡片编入。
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
    private static int mode; // 0 无 1 底栏卡片 2 分半 3 弹出卡片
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

    /** 常驻集团军栏：在地图上、没打开集团军操作台时显示。 */
    private static boolean showing() {
        try {
            if (ArmyDesk.panel != null) {
                // 打开集团军操作台后照样用这排卡片（画线时原生也收起卡片，这里一样收起）
                if (!ArmyDesk.active() || ArmyDesk.split != null || ArmyDesk.drawing()
                        || DivisionStackPopup.showing274()) return false;
            } else if (!FormationDockUi.mapAvailable()) return false;
            int c = FrontRoster.country();
            return c > 0 && DivisionRuntime.active(c);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** 原底栏让位给常驻集团军栏（FormationDockUi.placement0 调用）。 */
    static boolean hideDock() {
        return laid && layoutFrame >= frame - 1 && ArmyDesk.panel == null;
    }

    /** 操作台自己的卡片行让位（ArmyDesk.draw 调用）。 */
    static boolean hideDeskCards() {
        return laid && layoutFrame >= frame - 1 && ArmyDesk.panel != null;
    }

    /** Army378.prepareDesk 开头调用：把常驻栏的卡片位置交给命令栏定位（按钮放在选中卡片上方）。 */
    static void publishDesk() {
        if (!hideDeskCards()) return;
        for (int k = 0; k < boxes.size(); k++) {
            int[] r = boxes.get(k);
            Army378.deskCard(null, boxIds.get(k), r[0], r[1], r[3]);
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
        // 选兵栏挪到弹出的集团军卡片上方（Army378.placeBar 接着用 dock* 定位）
        if (layout() && Army378.dockTop < 0) {
            Army378.dockLeft = stripLeft;
            Army378.dockRight = stripRight;
            Army378.dockTop = stripTop;
        }
    }

    // ------------------------------------------------------------ 框选后弹出的集团军卡片（HOI4）

    static final long NEW = Long.MIN_VALUE, PREV = Long.MIN_VALUE + 1, NEXT = Long.MIN_VALUE + 2;
    private static final List<Long> items = new ArrayList<Long>();
    private static final List<int[]> boxes = new ArrayList<int[]>(); // x,y,w,h
    private static final List<Long> boxIds = new ArrayList<Long>();
    private static int layoutFrame = -1, page, stripLeft, stripRight, stripTop, cardW, cardH;
    private static boolean laid;

    private static boolean layout() {
        if (layoutFrame == frame) return laid;
        layoutFrame = frame;
        laid = false;
        boxes.clear();
        boxIds.clear();
        if (!showing()) return false;
        try {
            DivisionModel$State st = state();
            if (st == null) return false;
            int p = pad();
            items.clear();
            items.addAll(Command375.armies(st));
            items.add(NEW);
            cardW = Math.max(CFG.TEXT_HEIGHT * 8, ArmyDesk.cardW());
            cardH = Math.max(ArmyDesk.h(), CFG.TEXT_HEIGHT * 3 + p * 5);
            int bottom = CFG.GAME_HEIGHT - p, top = bottom - cardH;
            int lo = Math.max(0, AoCGame.LEFT) + p, hi = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p;
            long room = Command376.gap(lo, hi, top, bottom,
                    FormationDockUi.obstaclesExcept378(top, bottom, false, ArmyDesk.panel));
            int gx = (int) (room >> 32), gw = (int) room;
            if (gw < cardW) return false;
            int fit = (gw + p) / (cardW + p);
            int arrow = Math.max(CFG.TEXT_HEIGHT * 2, cardH / 3);
            boolean paged = items.size() > fit;
            if (paged) fit = Math.max(1, (gw - 2 * (arrow + p) + p) / (cardW + p));
            int pages = (items.size() + fit - 1) / fit;
            page = Math.max(0, Math.min(page, pages - 1));
            int from = page * fit, to = Math.min(items.size(), from + fit);
            int used = (to - from) * (cardW + p) - p + (paged ? 2 * (arrow + p) : 0);
            int x = CFG.GAME_WIDTH / 2 - used / 2;
            x = Math.max(gx, Math.min(x, gx + gw - used));
            stripLeft = x;
            stripRight = x + used;
            stripTop = top;
            if (paged) {
                boxes.add(new int[] {x, top, arrow, cardH});
                boxIds.add(PREV);
                x += arrow + p;
            }
            for (int i = from; i < to; i++) {
                boxes.add(new int[] {x, top, cardW, cardH});
                boxIds.add(items.get(i));
                x += cardW + p;
            }
            if (paged) {
                boxes.add(new int[] {x, top, arrow, cardH});
                boxIds.add(NEXT);
            }
            laid = true;
        } catch (RuntimeException ex) {
            laid = false;
        }
        return laid;
    }

    private static void strip(SpriteBatch b) {
        if (!layout()) return;
        DivisionModel$State st = state();
        if (st == null) return;
        int p = pad(), th = CFG.TEXT_HEIGHT;
        boolean assign = assigning();
        int sel = assign ? FieldTouch.units.size() : 0;
        for (int k = 0; k < boxes.size(); k++) {
            int[] r = boxes.get(k);
            long id = boxIds.get(k);
            boolean down = mode == 3 && pressId == id;
            boolean chosen = ArmyDesk.panel != null && id == ArmyDesk.slot;
            IndustryUi$StockCard.rect(b, r[0], r[1], r[2], r[3], chosen ? HILITE : Army378.EDGE);
            if (chosen) IndustryUi$StockCard.rect(b, r[0] + 1, r[1] + 1, r[2] - 2, r[3] - 2, HILITE);
            if (chosen) down = true;
            IndustryUi$StockCard.rect(b, r[0] + 1, r[1] + 1, r[2] - 2, r[3] - 2, down ? Army378.BTN_ON : Army378.BTN);
            if (id == PREV || id == NEXT) {
                UiLayout.text(b, id == PREV ? "‹" : "›", r[0], r[1] + (r[3] - th) / 2, r[2], th, Army378.TEXT, true);
                continue;
            }
            if (id == NEW) {
                UiLayout.text(b, "+ 新建集团军", r[0], r[1] + p * 2, r[2], th, HILITE, true);
                UiLayout.text(b, assign ? "用所选 " + sel + " 师组建" : "空集团军", r[0], r[1] + r[3] - th - p * 2, r[2], th, Army378.TEXT, true);
                continue;
            }
            int pw = r[3] * 3 / 4;
            Generals$General g = null;
            try {
                g = ArmyDesk.general(id);
            } catch (RuntimeException ignored) {}
            IndustryUi$StockCard.rect(b, r[0] + p, r[1] + p, pw - p, r[3] - 2 * p, Army378Detail.TRACK);
            if (g != null) {
                try {
                    ArmySlotPortraits.drawPortrait(b, g, r[0] + p, r[1] + p, pw - p, r[3] - 2 * p);
                } catch (RuntimeException ignored) {}
            }
            int tx = r[0] + pw + p, tw = r[0] + r[2] - p - tx;
            int have = Command375.armyDivisions(st, id), mine = 0;
            for (Object o : FieldTouch.units) {
                Object a = st.armyMembers == null ? null : st.armyMembers.get(o);
                if (a instanceof Long && (Long) a == id) mine++;
            }
            int want = sel - mine;
            boolean fits = want > 0 && have + want <= Command375.ARMY_LIMIT;
            UiLayout.text(b, Command375.armyName(st, id), tx, r[1] + p, tw, th, Army378Detail.GOLD, false);
            String gn = g == null ? "将领空缺" : g.name;
            UiLayout.text(b, gn + " · " + have + "/" + Command375.ARMY_LIMIT, tx, r[1] + p * 2 + th, tw, th, Army378.TEXT, false);
            if (assign) {
                String s = want <= 0 ? "已在本军" : fits ? "点此编入 " + want + " 师" : "名额不足";
                UiLayout.text(b, s, tx, r[1] + r[3] - th - p, tw, th, want > 0 && !fits ? FULL : HILITE, false);
            } else {
                String grp = "";
                try {
                    Command375$Group cg = Command375.groupOfArmy(st.command375 instanceof Command375$State ? (Command375$State) st.command375 : null, id);
                    if (cg != null && cg.name != null) grp = cg.name;
                } catch (RuntimeException ignored) {}
                UiLayout.text(b, grp.isEmpty() ? "点击指挥" : grp, tx, r[1] + r[3] - th - p, tw, th, Army378Detail.DIM, false);
            }
        }
    }

    private static int boxAt(int x, int y) {
        if (layoutFrame < frame - 1 || !laid) return -1;
        for (int k = 0; k < boxes.size(); k++) {
            int[] r = boxes.get(k);
            if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) return k;
        }
        return -1;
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
            strip(b);
        } catch (RuntimeException ignored) {}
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
        } else if (boxAt(x, y) >= 0) {
            mode = 3;
            pressId = boxIds.get(boxAt(x, y));
        } else if (hideDeskCards() && y >= ArmyDesk.bottom() - ArmyDesk.h() && y < ArmyDesk.bottom()) {
            mode = -1; // 原卡片行已隐藏，吞掉这里的点击，免得点到看不见的卡片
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
        if (mode == -1) return true;
        if (Math.abs(x - pressX) > slop() || Math.abs(y - pressY) > slop()) mode = -1;
        return true;
    }

    static boolean up(int x, int y, int ptr) {
        int was = mode;
        mode = 0;
        if (was == 0) return false;
        if (was < 0 || ptr != 0) return true;
        try {
            if (was == 3) {
                int k = boxAt(x, y);
                if (k >= 0 && boxIds.get(k) == pressId) {
                    boolean assign = assigning();
                    if (pressId == PREV) page--;
                    else if (pressId == NEXT) page++;
                    else if (pressId == NEW) {
                        if (assign) FieldTouch.createSelectedArmy(FieldTouch.civ);
                        else newEmpty();
                    } else if (assign) {
                        if (Army378Ops.assignFromMap(pressId) > 0) FieldTouch.refreshSelection();
                    } else if (ArmyDesk.panel != null) {
                        FieldTouch.armySlot(pressId);
                    } else {
                        // 同原底栏点卡片：打开集团军操作台并选中这个集团军
                        BattlePlans.openFromProvinceAction();
                        if (ArmyDesk.panel != null) FieldTouch.armySlot(pressId);
                    }
                }
            } else if (was == 2) {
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

    private static void newEmpty() {
        DivisionModel$State st = state();
        if (st == null) return;
        long slot = ArmySlots.add(st);
        ArmySlots.changed(st);
        FieldTouch.note("已新建 " + Command375.armyName(st, slot) + "，框选师后点它的卡片编入");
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
