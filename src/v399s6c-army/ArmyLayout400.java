package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：军队调拨面板（ArmyDesk400，不是命令台 ArmyDesk）的布局。只做整数运算，不碰游戏对象，绘制和命中用同一份结果。
 * Params / Hot 沿用 DipLayout400 的数据类；全部可点区域不小于 48 dp，相邻目标净距不小于 8 dp，并避开左右系统手势边缘和安全区。
 *
 * 结构：顶栏（标题、统计、关闭）／左栏（集团军群与集团军条目，可滚动；底部固定“未编师”“新建集团军”两行）／
 * 右栏（概况与行动条同占一行、师行表、底部操作条）／底部提示条（最多两行）。
 * 行动条和操作条里的按钮按文字宽度自左向右排，放不下就折到下一行；师行高度不一：放不进列里的文字移到该行下方的详情区。
 */
final class ArmyLayout400 {
    static final int HOT_CLOSE = DipLayout400.HOT_CLOSE;
    /** 左栏条目：arg 为 snap.entries 序号；ARG_POOL / ARG_NEW 是固定行。 */
    static final int HOT_ENTRY = DipLayout400.HOT_COUNTRY;
    static final int HOT_ACT = 20;
    static final int HOT_OP = 21;
    /** 右栏的行：arg 为行序号。 */
    static final int HOT_ROW = 22;

    static final int ARG_POOL = -2;
    static final int ARG_NEW = -3;

    /** 师行 / 将领行 / 说明行的版面条目：{行号, 行顶 y（未上屏为 -1）, 行高, 详情区高度}。 */
    static final int R_INDEX = 0;
    static final int R_Y = 1;
    static final int R_H = 2;
    static final int R_EXTRA = 3;

    private ArmyLayout400() {}

    static final class Layout {
        int dp8;
        int dp48;
        int x0;
        int y0;
        int x1;
        int y1;
        int headerH;
        int titleX;
        int titleW;
        int statsX;
        int statsW;
        int noticeX;
        int noticeY;
        int noticeW;
        int noticeH;
        int bodyY;
        int bodyH;
        // 左栏
        int leftX;
        int leftW;
        int listY;
        int listH;
        int listRowH;
        int listStep;
        int visibleEntries;
        int entryFirst;
        int fixedY;
        // 右栏
        int rightX;
        int rightW;
        int infoX;
        int infoW;
        int infoY;
        int infoH;
        int actY;
        int actH;
        int actRows;
        int btnH;
        int headY;
        int headH;
        int rowsY;
        int rowsH;
        int rowH;
        int visibleRows;
        int rowFirst;
        int opsY;
        int opsH;
        int opRows;
        int boxW;
        int th;
        int pad;
        final List<DipLayout400.Hot> hots = new ArrayList<DipLayout400.Hot>();
        final List<int[]> rowText = new ArrayList<int[]>();

        DipLayout400.Hot hit(int x, int y) {
            for (int i = hots.size() - 1; i >= 0; i--) {
                DipLayout400.Hot h = hots.get(i);
                if (h.contains(x, y)) return h;
            }
            return null;
        }

        boolean inEntries(int x, int y) {
            return x >= leftX && x < leftX + leftW && y >= listY && y < listY + listH;
        }

        boolean inRows(int x, int y) {
            return x >= rightX && x < rightX + rightW && y >= rowsY && y < rowsY + rowsH;
        }
    }

    // ------------------------------------------------------------------ 逐行版面（师行高度不一）

    static int[] entry(Layout l, int index) {
        for (int[] r : l.rowText) if (r[R_INDEX] == index) return r;
        return null;
    }

    static int rowTop(Layout l, int index) {
        int[] r = entry(l, index);
        return r == null ? -1 : r[R_Y];
    }

    static int rowHeight(Layout l, int index) {
        int[] r = entry(l, index);
        return r == null || r[R_H] <= 0 ? l.rowH : r[R_H];
    }

    /** 从 first 行起自上而下排进师行表：每行高度是 rowH 加详情区高度，行间距 8 dp，放不下就停。返回上屏的行数。 */
    static int stack(Layout l, int first, int count) {
        int y = l.rowsY;
        int bottom = l.rowsY + l.rowsH;
        int shown = 0;
        for (int i = first; i < count; i++) {
            int[] r = entry(l, i);
            int h = l.rowH + (r == null ? 0 : r[R_EXTRA]);
            if (shown > 0 && y + h > bottom) break;
            if (r != null) {
                r[R_Y] = y;
                r[R_H] = h;
            }
            y += h + l.dp8;
            shown++;
        }
        return shown;
    }

    /** 最靠前、且它到末行都能排进师行表的行号：滚动的上限。 */
    static int maxFirst(Layout l, int count) {
        int used = 0;
        int first = count;
        for (int i = count - 1; i >= 0; i--) {
            int[] r = entry(l, i);
            int h = l.rowH + (r == null ? 0 : r[R_EXTRA]);
            int need = used + (used > 0 ? l.dp8 : 0) + h;
            if (need > l.rowsH && first < count) break;
            used = need;
            first = i;
        }
        return Math.max(0, Math.min(first, count - 1));
    }

    // ------------------------------------------------------------------ 按钮条

    /** 按钮宽度（px）：文字宽度加内边距，不小于 88 dp，不超过整行。confirmWidth 是确认态文字的宽度（取较大者，确认前后不变宽）。 */
    static int buttonWidth(float density, int pad, int textWidth, int confirmWidth, int avail) {
        int w = Math.max(DipLayout400.dp(density, DipLayout400.TEXT_BUTTON_DP), Math.max(textWidth, confirmWidth) + pad * 4);
        return Math.max(1, Math.min(w, avail));
    }

    /** 把一串按钮自左向右排进 [x, x+avail)，放不下折行；返回用了几行。 */
    static int flow(Layout l, int id, int[] widths, int x, int y, int avail, int h) {
        if (widths.length == 0) return 0;
        int cx = x;
        int cy = y;
        int rows = 1;
        for (int i = 0; i < widths.length; i++) {
            int w = Math.min(widths[i], avail);
            if (cx > x && cx + w > x + avail) {
                cx = x;
                cy += h + l.dp8;
                rows++;
            }
            if (l != null) l.hots.add(new DipLayout400.Hot(id, i, 0, cx, cy, w, h));
            cx += w + l.dp8;
        }
        return rows;
    }

    /** 数一数这串按钮在给定宽度里要排几行（不登记点击区）。 */
    static int rowsFor(int[] widths, int avail, int gap) {
        if (widths.length == 0) return 0;
        int cx = 0;
        int rows = 1;
        for (int i = 0; i < widths.length; i++) {
            int w = Math.min(widths[i], avail);
            if (cx > 0 && cx + w > avail) {
                cx = 0;
                rows++;
            }
            cx += w + gap;
        }
        return rows;
    }

    /**
     * 面板在当前尺寸下可用：右栏够宽、左栏至少 2 个条目、师行表至少 2 行、提示条够宽。actW / opW 是要核对的那个视图里行动条与操作条的按钮宽度
     * （调用方对池、集团军、将领三个视图的最坏按钮组合各查一次）；按钮排不进一行时折行，师行表随之变矮。
     */
    static boolean usable(DipLayout400.Params p, int[] actW, int[] opW) {
        DipLayout400.Params probe = p.copy();
        probe.countryCount = 99;
        probe.rowCount = 99;
        probe.countryScroll = 0;
        probe.rowScroll = 0;
        Layout l = compute(probe, actW, opW, 0, 1);
        int m = DipLayout400.dp(p.density, 8);
        return l.rightW >= DipLayout400.dp(p.density, DipLayout400.RIGHT_MIN_DP) && l.visibleRows >= 2
                && l.visibleEntries >= 2 && l.leftW >= DipLayout400.dp(p.density, 96)
                && l.noticeW >= DipLayout400.dp(p.density, 200)
                && l.noticeH >= DipLayout400.NOTICE_LINES * (l.th + l.pad) && m > 0;
    }

    static Layout compute(DipLayout400.Params p, int[] actW, int[] opW) {
        return compute(p, actW, opW, 0, 0);
    }

    /** minAct / minOp 为估算用的最少行数（usable 里按最坏情况预留，真正排版传 0）。 */
    static Layout compute(DipLayout400.Params p, int[] actW, int[] opW, int minAct, int minOp) {
        Layout r = new Layout();
        int m = DipLayout400.dp(p.density, 8);
        int touch = DipLayout400.dp(p.density, 48);
        int edge = DipLayout400.dp(p.density, 16);
        int th = Math.max(8, p.textHeight);
        int pad = Math.max(2, p.padding);
        r.dp8 = m;
        r.dp48 = touch;
        r.th = th;
        r.pad = pad;
        r.x0 = Math.max(0, p.left) + edge;
        r.x1 = p.width - Math.max(0, p.right) - edge;
        r.y0 = Math.max(0, p.top) + m / 2;
        r.y1 = p.height - Math.max(0, p.bottom) - m / 2;

        // 顶栏：标题、统计、关闭
        r.headerH = Math.max(touch, th + pad * 2);
        int closeX = r.x1 - touch;
        r.hots.add(new DipLayout400.Hot(HOT_CLOSE, 0, 0, closeX, r.y0, touch, r.headerH));
        int headArea = closeX - m - r.x0;
        r.titleX = r.x0;
        r.titleW = Math.max(0, headArea * 42 / 100);
        r.statsX = r.titleX + r.titleW + m;
        r.statsW = Math.max(0, closeX - m - r.statsX);

        // 底部提示条：最多两行
        int footH = th * 2 + pad * 3;
        r.noticeX = r.x0;
        r.noticeW = Math.max(0, r.x1 - r.x0);
        r.noticeH = footH;
        r.noticeY = r.y1 - footH;

        r.bodyY = r.y0 + r.headerH + m;
        r.bodyH = Math.max(0, r.noticeY - m - r.bodyY);

        // 左栏：可滚动的条目 + 底部两个固定行
        int total = r.x1 - r.x0;
        r.leftX = r.x0;
        r.leftW = Math.max(touch * 2, Math.min(total * 28 / 100, DipLayout400.dp(p.density, 220)));
        r.rightX = r.leftX + r.leftW + m;
        r.rightW = Math.max(0, r.x1 - r.rightX);
        r.listRowH = Math.max(touch, th * 2 + pad * 3);
        r.listStep = r.listRowH + m;
        int fixedH = r.listRowH * 2 + m;
        r.fixedY = r.bodyY + r.bodyH - fixedH;
        r.listY = r.bodyY;
        r.listH = Math.max(0, r.fixedY - m - r.bodyY);
        r.visibleEntries = r.listH <= 0 ? 0 : Math.max(0, (r.listH + m) / r.listStep);
        int first = Math.max(0, Math.min(p.countryScroll, Math.max(0, p.countryCount - r.visibleEntries)));
        r.entryFirst = first;
        for (int k = 0; k < r.visibleEntries && first + k < p.countryCount; k++) {
            r.hots.add(new DipLayout400.Hot(HOT_ENTRY, first + k, 0, r.leftX, r.listY + k * r.listStep, r.leftW, r.listRowH));
        }
        if (r.fixedY >= r.bodyY) {
            r.hots.add(new DipLayout400.Hot(HOT_ENTRY, ARG_POOL, 0, r.leftX, r.fixedY, r.leftW, r.listRowH));
            r.hots.add(new DipLayout400.Hot(HOT_ENTRY, ARG_NEW, 0, r.leftX, r.fixedY + r.listStep, r.leftW, r.listRowH));
        }

        // 右栏：概况与行动条、师行表、操作条
        r.btnH = Math.max(touch, th * 2 + pad * 3);
        r.infoX = r.rightX;
        r.infoW = r.rightW;
        r.infoY = r.bodyY;
        r.infoH = th + pad * 2;
        r.actY = r.bodyY;
        int actTotal = 0;
        for (int w : actW) actTotal += Math.min(w, r.rightW) + m;
        actTotal = Math.max(0, actTotal - m);
        // 行动按钮排得进一行、且给概况文字留出至少 35% 的宽度时，概况与行动条同占一行（省一整行高度）；否则概况在上、行动条在下。
        boolean band = actW.length == 0 ? minAct > 0 : actTotal <= r.rightW * 65 / 100;
        int y;
        if (band) {
            r.actRows = actW.length == 0 && minAct == 0 ? 0 : 1;
            r.btnH = Math.max(touch, th * 2 + pad * 3);
            r.actH = r.actRows * r.btnH;
            int startX = actW.length == 0 ? r.rightX + r.rightW : r.rightX + r.rightW - actTotal;
            r.infoW = Math.max(1, startX - m - r.rightX);
            r.infoY = r.bodyY + (r.actH - r.infoH) / 2;
            if (r.actRows == 0) r.infoW = r.rightW;
            flow(r, HOT_ACT, actW, startX, r.actY, actTotal + 1, r.btnH);
            y = r.bodyY + Math.max(r.actH, r.infoH) + m;
        } else {
            r.btnH = Math.max(touch, th * 2 + pad * 3);
            y = r.infoY + r.infoH + m;
            r.actY = y;
            r.actRows = Math.max(minAct, Math.min(rowsFor(actW, r.rightW, m), 3));
            r.actH = r.actRows == 0 ? 0 : r.actRows * r.btnH + (r.actRows - 1) * m;
            flow(r, HOT_ACT, actW, r.rightX, r.actY, r.rightW, r.btnH);
            if (r.actRows > 0) y += r.actH + m;
        }
        r.headY = y;
        // 不再单列“列标题”：师行里每一栏都带自己的字（兵力 / 组织 / 装备 / 进攻 / 防御），省一行高度给师行。
        r.headH = 0;
        r.rowsY = r.headY;
        r.opRows = Math.max(minOp, Math.min(rowsFor(opW, r.rightW, m), 3));
        r.opsH = r.opRows == 0 ? 0 : r.opRows * r.btnH + (r.opRows - 1) * m;
        r.opsY = r.bodyY + r.bodyH - r.opsH;
        flow(r, HOT_OP, opW, r.rightX, r.opsY, r.rightW, r.btnH);
        r.rowsH = Math.max(0, r.opsY - (r.opRows > 0 ? m : 0) - r.rowsY);
        r.rowH = Math.max(touch, th * 2 + pad * 3);
        r.visibleRows = r.rowsH <= 0 ? 0 : Math.max(0, (r.rowsH + m) / (r.rowH + m));
        r.boxW = Math.max(th, DipLayout400.dp(p.density, 20));
        r.rowFirst = Math.max(0, Math.min(p.rowScroll, Math.max(0, p.rowCount - r.visibleRows)));
        return r;
    }
}
