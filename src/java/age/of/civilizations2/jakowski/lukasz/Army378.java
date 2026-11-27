package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * v378：陆军操作界面照 HOI4 排布。
 *
 *  · 选中集团军后：原来铺满整行的大按钮（任命将领 / 画前线 / 解散集团军 / 返回地图）和“已选 N/N 师”长条去掉，
 *    改成选中卡片正上方的一排小按钮（HOI4 命令栏位置），按钮功能不变。
 *  · 框选师团后的选择栏（已选 N 师 · 名单 / 组建 / 分配师 / 调动 / 清除选择）从左上角移到底部正中，
 *    集团军栏上方，和 HOI4 选兵后在底部操作一致。
 *  · 画线时的操作条（保存 / 取消等）也改成同样的小按钮，提示缩成按钮上方一行。
 *  · 新增“详情”：左侧集团军面板（将领能力、特质、师列表），见 Army378Detail。
 */
final class Army378 {
    private Army378() {}

    static final Color BTN = new Color(0.16f, 0.17f, 0.14f, 0.94f);
    static final Color BTN_ON = new Color(0.34f, 0.29f, 0.15f, 0.97f);
    static final Color EDGE = new Color(0.62f, 0.53f, 0.30f, 0.95f);
    static final Color TEXT = new Color(0.93f, 0.89f, 0.76f, 1f);

    // 本帧集团军栏画出的卡片
    private static final int MAX = 64;
    private static final long[] cs = new long[MAX];
    private static final int[] cx = new int[MAX], cy = new int[MAX];
    private static int n;
    // 上一帧集团军栏的范围（给选择栏定位用）
    static int dockLeft = -1, dockRight = -1, dockTop = -1;

    // 命令按钮
    private static final int[] bx = new int[16], bw = new int[16];
    private static int by, bh, bn;
    private static int pressed = -1;
    private static boolean pressDelegated;

    private static int pad() {
        return Math.max(3, CFG.PADDING);
    }

    static int rowH() {
        int p = pad();
        return Math.max(CFG.TEXT_HEIGHT + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
    }

    /** FormationDockUi.paint 每画一张集团军卡片调用一次。 */
    static void card(SpriteBatch b, long slot, int x, int y, int h) {
        if (n < MAX) {
            cs[n] = slot;
            cx[n] = x;
            cy[n] = y;
            n++;
        }
    }

    /** 集团军操作台打开时，它的整行工具条（选中集团军的命令、画线时的保存/取消）都改由卡片上方的小按钮承担。 */
    static boolean owns() {
        try {
            return ArmyDesk.panel != null && ArmyDesk.active() && ArmyDesk.split == null
                    && !DivisionStackPopup.showing274();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** 只在选中集团军、没在画线时才有“详情”按钮。 */
    static boolean commandView() {
        return ArmyDesk.mode == 0 && !ArmyDesk.idle && ArmyDesk.slot != 0;
    }

    /** ArmyDesk.toolY 的出口：由 HOI4 命令栏接管时把原来的大按钮行移出屏幕（绘制和点击都用这个坐标）。 */
    static int toolY(int y) {
        return owns() && bn > 0 ? -100000 : y;
    }

    /** 每帧在集团军栏之后调用。 */
    static void draw(SpriteBatch b) {
        int count = n;
        n = 0;
        bn = 0;
        if (count == 0) {
            dockLeft = dockRight = dockTop = -1;
            return;
        }
        int cw = Math.max(1, FormationDockUi.cardWidth());
        int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE, top = Integer.MAX_VALUE;
        int sel = -1;
        for (int i = 0; i < count; i++) {
            left = Math.min(left, cx[i]);
            right = Math.max(right, cx[i] + cw);
            top = Math.min(top, cy[i]);
            if (cs[i] == ArmyDesk.slot) sel = i;
        }
        dockLeft = left;
        dockRight = right;
        dockTop = top;
        if (!owns()) {
            detail = 0;
            return;
        }
        if (detail != 0 && (detail != ArmyDesk.slot || !commandView())) detail = 0;
        try {
            int p = pad();
            extra = commandView() ? 1 : 0;
            int total = Math.min(bx.length, ArmyDesk.buttons() + extra);
            if (total <= 0) return;
            bh = rowH();
            // 卡片上方先是集团军群标签行，命令按钮在它上面
            by = top - rowH() - p - bh - p;
            int sum = 0;
            for (int i = 0; i < total; i++) {
                bw[i] = Math.max(bh, CFG.frontTextWidth(label(i)) + p * 4);
                sum += bw[i] + p;
            }
            sum -= p;
            int lo = Math.max(0, AoCGame.LEFT) + p;
            int hi = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p;
            int x = sel >= 0 ? cx[sel] : (left + right) / 2 - sum / 2;
            if (x + sum > hi) x = hi - sum;
            if (x < lo) x = lo;
            for (int i = 0; i < total; i++) {
                bx[i] = x;
                x += bw[i] + p;
            }
            bn = total;
            for (int i = 0; i < bn; i++) {
                IndustryUi$StockCard.rect(b, bx[i], by, bw[i], bh, EDGE);
                IndustryUi$StockCard.rect(b, bx[i] + 1, by + 1, bw[i] - 2, bh - 2, i == pressed || lit(i) ? BTN_ON : BTN);
                UiLayout.text(b, label(i), bx[i], by + (bh - CFG.TEXT_HEIGHT) / 2, bw[i], CFG.TEXT_HEIGHT, TEXT, true);
            }
            // 提示（原来工具条上方的长条）：缩成按钮上方一行小字
            String tip = tip();
            if (tip != null && !tip.isEmpty()) {
                int tw = Math.min(hi - lo, CFG.frontTextWidth(tip) + p * 4);
                int tx = Math.max(lo, Math.min(bx[0], hi - tw));
                int ty = by - bh - p;
                IndustryUi$StockCard.rect(b, tx, ty, tw, bh, SHADE);
                UiLayout.text(b, tip, tx + p * 2, ty + (bh - CFG.TEXT_HEIGHT) / 2, tw - p * 4, CFG.TEXT_HEIGHT, TEXT, false);
            }
            if (detail != 0) Army378Detail.draw(b, detail, by);
        } catch (RuntimeException ex) {
            bn = 0;
        }
    }

    static final Color SHADE = new Color(0f, 0f, 0f, 0.66f);
    private static int extra;
    static long detail;

    private static boolean lit(int i) {
        int k = i - extra;
        if (k < 0) return detail != 0;
        return k == 3 && (ArmyDesk.idle || ArmyDesk.pan) || k == 2 && ArmyDesk.drawing();
    }

    private static String tip() {
        try {
            if (ArmyDesk.mode == 0 && ArmyDesk.roster) return null;
            if (ArmyDesk.mode == 0) return TouchCommand.status();
            return TouchCommand.hint(ArmyDesk.pan ? "拖动地图 · 点继续划线接着画" : ArmyDesk.instruction());
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static void tap(int i) {
        if (i < extra) {
            detail = detail != 0 ? 0 : ArmyDesk.slot;
            return;
        }
        ArmyDesk.actionTap(i - extra);
    }

    private static String label(int i) {
        if (i < extra) return "详情";
        String s = ArmyDesk.action(i - extra);
        if (s == null) return "";
        if (s.equals("返回地图")) return "返回";
        if (s.length() > 6) return s.substring(0, 6);
        if (s.equals("解散集团军")) return "解散";
        if (s.startsWith("撤销 #")) return "撤销";
        return s;
    }

    private static int hit(int x, int y) {
        if (bn <= 0 || !owns() || y < by || y >= by + bh) return -1;
        for (int i = 0; i < bn; i++) if (x >= bx[i] && x < bx[i] + bw[i]) return i;
        return -1;
    }

    static boolean down(int x, int y, int ptr) {
        if (detail != 0 && ptr == 0 && Army378Detail.down(x, y)) {
            pressed = -2;
            pressDelegated = false;
            return true;
        }
        pressed = ptr == 0 ? hit(x, y) : -1;
        if (pressed >= 0) {
            pressDelegated = false;
            return true;
        }
        pressDelegated = true;
        return Command376.down(x, y, ptr);
    }

    static boolean move(int x, int y, int ptr) {
        if (!pressDelegated && pressed == -2) {
            Army378Detail.move(x, y);
            return true;
        }
        if (!pressDelegated && pressed >= 0) return true;
        return Command376.move(x, y, ptr);
    }

    static boolean up(int x, int y, int ptr) {
        if (!pressDelegated) {
            int was = pressed;
            pressed = -1;
            pressDelegated = true;
            if (was == -2) {
                try {
                    Army378Detail.up(x, y);
                } catch (RuntimeException ignored) {}
                return true;
            }
            if (was >= 0) {
                if (hit(x, y) == was) {
                    try {
                        tap(was);
                    } catch (RuntimeException ignored) {}
                }
                return true;
            }
        }
        pressed = -1;
        return Command376.up(x, y, ptr);
    }

    /** FieldTouch.selectionBar 算完位置后调用：把选择栏挪到底部正中、集团军栏上方。 */
    static void placeBar() {
        try {
            if (dockTop < 0 || FieldTouch.barWidth <= 0) return;
            int p = pad();
            int w = FieldTouch.barWidth;
            int lo = Math.max(0, AoCGame.LEFT) + p;
            int hi = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p;
            int x = (dockLeft + dockRight) / 2 - w / 2;
            if (dockRight - dockLeft < w) x = (lo + hi) / 2 - w / 2;
            if (x + w > hi) x = hi - w;
            if (x < lo) x = lo;
            int y = dockTop - rowH() - p - FieldTouch.barHeight - p;
            if (owns()) y -= rowH() + p;
            if (y < CFG.BUTTON_HEIGHT) return;
            FieldTouch.barLeft = x;
            FieldTouch.barTop = y;
        } catch (RuntimeException ignored) {}
    }
}
