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
 *  · 画线等进行中的模式仍用原来的操作条（保存 / 取消等），不受影响。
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

    /** 选中集团军、没在画线时，命令改由卡片上方的小按钮承担。 */
    static boolean owns() {
        try {
            return ArmyDesk.panel != null && ArmyDesk.active() && ArmyDesk.mode == 0 && !ArmyDesk.idle
                    && !ArmyDesk.roster && ArmyDesk.slot != 0 && ArmyDesk.split == null && !ArmyDesk.drawing();
        } catch (RuntimeException ex) {
            return false;
        }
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
        if (sel < 0 || !owns()) return;
        try {
            int p = pad();
            int total = Math.min(bx.length, ArmyDesk.slotcount());
            if (total <= 0) return;
            bh = rowH();
            // 卡片上方先是集团军群标签行，命令按钮在它上面
            by = cy[sel] - rowH() - p - bh - p;
            int sum = 0;
            for (int i = 0; i < total; i++) {
                bw[i] = Math.max(bh, CFG.frontTextWidth(label(i)) + p * 4);
                sum += bw[i] + p;
            }
            sum -= p;
            int lo = Math.max(0, AoCGame.LEFT) + p;
            int hi = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p;
            int x = cx[sel];
            if (x + sum > hi) x = hi - sum;
            if (x < lo) x = lo;
            for (int i = 0; i < total; i++) {
                bx[i] = x;
                x += bw[i] + p;
            }
            bn = total;
            for (int i = 0; i < bn; i++) {
                IndustryUi$StockCard.rect(b, bx[i], by, bw[i], bh, EDGE);
                IndustryUi$StockCard.rect(b, bx[i] + 1, by + 1, bw[i] - 2, bh - 2, i == pressed ? BTN_ON : BTN);
                UiLayout.text(b, label(i), bx[i], by + (bh - CFG.TEXT_HEIGHT) / 2, bw[i], CFG.TEXT_HEIGHT, TEXT, true);
            }
        } catch (RuntimeException ex) {
            bn = 0;
        }
    }

    private static String label(int i) {
        String s = ArmyDesk.slotlabel(i);
        if (s == null) return "";
        if (s.equals("返回地图")) return "返回";
        if (s.equals("解散集团军")) return "解散";
        return s;
    }

    private static int hit(int x, int y) {
        if (bn <= 0 || !owns() || y < by || y >= by + bh) return -1;
        for (int i = 0; i < bn; i++) if (x >= bx[i] && x < bx[i] + bw[i]) return i;
        return -1;
    }

    static boolean down(int x, int y, int ptr) {
        pressed = ptr == 0 ? hit(x, y) : -1;
        if (pressed >= 0) {
            pressDelegated = false;
            return true;
        }
        pressDelegated = true;
        return Command376.down(x, y, ptr);
    }

    static boolean move(int x, int y, int ptr) {
        if (!pressDelegated && pressed >= 0) return true;
        return Command376.move(x, y, ptr);
    }

    static boolean up(int x, int y, int ptr) {
        if (!pressDelegated) {
            int was = pressed;
            pressed = -1;
            pressDelegated = true;
            if (was >= 0) {
                if (hit(x, y) == was) {
                    try {
                        ArmyDesk.slottap(was);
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
