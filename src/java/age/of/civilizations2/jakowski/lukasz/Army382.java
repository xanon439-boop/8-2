package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

/** 集团军卡片编入、撤销按钮与地图上的集团军兵牌。 */
@SuppressWarnings("rawtypes")
final class Army382 {
    private Army382() {}

    static final Color GOLD = new Color(0.98f, 0.80f, 0.30f, 1f);
    private static final String UNDO = "撤销编入";
    private static int roomLeft, roomRight, bx, by, bw, bh, downX, downY;
    private static int drawnFrame = -1;
    private static Object shown, pressed;
    private static boolean tracking;

    static int assign(Army378Ops$Selection selection, long target) {
        return Army382Undo.assign(selection, target);
    }

    static void undo() {
        Army382Undo.undo();
    }

    /** commit 校验并过滤锁定的师之后只发一次提示。 */
    static void transferNote(DivisionModel$State st, long target, int moved, int locked) {
        String text = target == 0 ? "已移出 " + moved + " 个师"
                : "已编入 " + Command375.armyName(st, target) + " " + moved + " 个师";
        if (locked > 0) text += "，" + locked + " 个师正在执行计划";
        if (target != 0) {
            int over = Command375.armyDivisions(st, target) - Command375.ARMY_LIMIT;
            if (over > 0) text += " · 超编 " + over + " 个，将领加成削减";
        }
        FieldTouch.note(text);
    }

    /** 在实际编组兵牌时标记，沿用所在省的可见部队与志愿军分组。 */
    static void markCounter(DivisionMap$Group group, DivisionModel$Division division) {
        if (group.armyChosen388 || ArmyDesk.panel == null || ArmyDesk.slot == 0
                || group.country != ArmyDesk.c) return;
        DivisionModel$State st = ArmyDesk.s;
        if (st == null || st.armyMembers == null) return;
        Object slot = st.armyMembers.get(division.id);
        group.armyChosen388 = slot instanceof Long && ((Long) slot).longValue() == ArmyDesk.slot;
    }

    /** x、y、w、h 为当前兵牌（含叠层）的实际绘制矩形，沿用当前地图变换。 */
    static void drawCounterFrame(SpriteBatch b, int x, int y, int w, int h, DivisionMap$Group group) {
        if (!group.armyChosen388 || w <= 0 || h <= 0) return;
        int t = Math.max(2, CFG.PADDING / 2);
        IndustryUi$StockCard.rect(b, x - t, y - t, w + 2 * t, t, GOLD);
        IndustryUi$StockCard.rect(b, x - t, y + h, w + 2 * t, t, GOLD);
        IndustryUi$StockCard.rect(b, x - t, y, t, h, GOLD);
        IndustryUi$StockCard.rect(b, x + w, y, t, h, GOLD);
    }

    private static int pad() {
        return Math.max(3, CFG.PADDING);
    }

    private static int buttonWidth() {
        return CFG.frontTextWidth(UNDO) + pad() * 4;
    }

    /** 在集团军栏已经避开面板、选定的可用区域内，为撤销预留同排位置。 */
    static long reserveRoom(long room, int cardWidth, int cardHeight) {
        roomLeft = (int) (room >> 32);
        int width = (int) room;
        roomRight = roomLeft + width;
        if (!Army382Undo.live()) return room;
        int p = pad(), reserve = buttonWidth() + p;
        int arrow = Math.max(CFG.TEXT_HEIGHT * 2, cardHeight / 3);
        if (width - reserve < cardWidth + 2 * (arrow + p)) return room;
        return ((long) roomLeft << 32) | ((width - reserve) & 0xffffffffL);
    }

    private static boolean surface() {
        return Army379.laid && Army379.cardsFrame == Army379.frame && Army379.layoutFrame == Army379.frame
                && Army379.layoutState == Army379.state() && Army379.inputAvailable(3);
    }

    private static void block(List obstacles, int x, int y, int w, int h, int top) {
        Army378.block(obstacles, x, y, w, h, top, top + bh);
    }

    /** 极窄布局可在上一排放置，避开菜单以及地图上的自绘控件。 */
    private static boolean placeAbove(int top) {
        List obstacles = FormationDockUi.obstaclesExcept378(top, top + bh, false, ArmyDesk.panel);
        if (Outline340.shown) block(obstacles, Outline340.x, Outline340.y, Outline340.w, Outline340.h, top);
        if (Army379.barFrame == Army379.frame)
            block(obstacles, FieldTouch.barLeft, FieldTouch.barTop, FieldTouch.barWidth, FieldTouch.barHeight, top);
        if (Army379.splitShown && Army379.splitFrame == Army379.frame)
            block(obstacles, Army379.sx, Army379.sy, Army379.sw, Army379.sh, top);
        if (Army378.inputReady()) {
            for (int i = 0; i < Army378.bn; i++)
                block(obstacles, Army378.bx[i], Army378.by[i], Army378.bw[i], Army378.bh, top);
            if (Army378.detailVisible())
                block(obstacles, Army378Detail.px, Army378Detail.py, Army378Detail.pw, Army378Detail.ph, top);
        }
        int lo = Math.max(0, AoCGame.LEFT) + pad();
        int hi = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - pad();
        long gap = Command376.gap(lo, hi, top, top + bh, obstacles);
        int x = (int) (gap >> 32), width = (int) gap;
        if (width < bw) return false;
        bx = Math.max(x, Math.min((Army379.stripLeft + Army379.stripRight - bw) / 2, x + width - bw));
        by = top;
        return true;
    }

    private static boolean place() {
        int p = pad();
        bw = buttonWidth();
        bh = Math.max(CFG.TEXT_HEIGHT + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
        by = Army379.stripTop;
        bx = Army379.stripRight + p;
        if (bx + bw <= roomRight) return true;
        bx = Army379.stripLeft - p - bw;
        if (bx >= roomLeft) return true;
        int minY = Math.max(CFG.BUTTON_HEIGHT, AoCGame.TOP);
        for (int y = by - p - bh; y >= minY; y -= bh + p) {
            if (placeAbove(y)) return true;
        }
        return false;
    }

    static void draw(SpriteBatch b) {
        shown = null;
        Object token = Army382Undo.token();
        if (token == null || !surface() || !place()) return;
        try {
            IndustryUi$StockCard.rect(b, bx, by, bw, bh, GOLD);
            IndustryUi$StockCard.rect(b, bx + 1, by + 1, bw - 2, bh - 2, pressed == token ? Army378.BTN_ON : Army378.BTN);
            UiLayout.text(b, UNDO, bx, by + (bh - CFG.TEXT_HEIGHT) / 2, bw, CFG.TEXT_HEIGHT, GOLD, true);
            drawnFrame = Army379.frame;
            shown = token;
        } finally {
            b.setColor(Color.WHITE);
        }
    }

    private static boolean inside(int x, int y) {
        return x >= bx && x < bx + bw && y >= by && y < by + bh;
    }

    private static boolean valid(Object token) {
        return token != null && token == shown && drawnFrame == Army379.frame
                && token == Army382Undo.token() && surface();
    }

    private static boolean tap(int x, int y) {
        int slop = FieldTouch.slop();
        return inside(x, y) && Math.abs(x - downX) <= slop && Math.abs(y - downY) <= slop;
    }

    static boolean down(int x, int y, int ptr) {
        pressed = null;
        if (ptr == 0) {
            tracking = inside(x, y) && valid(shown);
            if (tracking) {
                downX = x;
                downY = y;
                pressed = shown;
                return true;
            }
        }
        return Army378.down(x, y, ptr);
    }

    static boolean move(int x, int y, int ptr) {
        if (tracking && ptr == 0) {
            if (!tap(x, y) || !valid(pressed)) pressed = null;
            return true;
        }
        return Army378.move(x, y, ptr);
    }

    static boolean up(int x, int y, int ptr) {
        if (tracking && ptr == 0) {
            Object token = pressed;
            tracking = false;
            pressed = null;
            if (tap(x, y) && valid(token)) Army382Undo.undo(token);
            return true;
        }
        return Army378.up(x, y, ptr);
    }
}
