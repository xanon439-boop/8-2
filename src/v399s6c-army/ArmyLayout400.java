package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：军队调拨面板（ArmyDesk400，不是命令台 ArmyDesk）的布局。只做整数运算，不碰游戏对象，绘制和命中用同一份结果。
 * Params / Hot 沿用 DipLayout400 的数据类；紧凑按钮条缩小间距，为师列表保留两行。
 *
 * 结构：顶栏（标题、统计、行动按钮、关闭）／左栏（集团军群与集团军条目，可滚动；底部固定“未编师”“新建集团军”两行）／
 * 右栏（师行表、底部操作条）／底部提示条（最多两行，空闲时显示所选集团军的概况）。
 * 顶栏左侧是上下两行（标题、统计），右侧是行动按钮（右对齐）和关闭；统计里“政治点”排在最前，空间不够时先去掉后面的段落，
 * usable 要求左侧至少放得下“政治点”那一段，行动按钮放不下时整排都不登记点击区（面板随即因不可用而关闭）。
 * 操作条的按钮自左向右排，放不下就折行；师行高度不一：放不进列里的文字移到该行下方的详情区。
 */
final class ArmyLayout400 {
    private static final int[] DRAWER = new int[4];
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
        /** 顶栏左侧（标题与统计上下两行）至少要有的宽度。 */
        int headMin;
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
        boolean headFits;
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
            if (y + h > bottom) {
                if (shown > 0 || l.rowsH < l.rowH) break;
                h = l.rowsH;
            }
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

    /** 第 index 行向下滚过去要走的像素：行高（含详情区）加行间距。 */
    static int span(Layout l, int index) {
        int[] r = entry(l, index);
        return l.rowH + (r == null ? 0 : r[R_EXTRA]) + l.dp8;
    }

    /**
     * 拖动滚动：从第 base 行出发，把手指移动的像素 dy（向上拖为正）按每一行的实际高度（含详情区）累计换算成行序号，
     * 不再用统一的行高估算；结果在 [0, count - 1] 内，调用方再按 maxFirst 收口。
     */
    static int scrollBy(Layout l, int count, int base, int dy) {
        int index = Math.max(0, Math.min(base, count - 1));
        int rest = dy;
        while (rest > 0 && index < count - 1) {
            int h = span(l, index);
            if (rest < h) break;
            rest -= h;
            index++;
        }
        while (rest < 0 && index > 0) {
            int h = span(l, index - 1);
            if (-rest < h) break;
            rest += h;
            index--;
        }
        return index;
    }

    // ------------------------------------------------------------------ 按钮条

    /** 按钮宽度（px）：文字宽度加内边距，不小于 72 dp，不超过整行。confirmWidth 是确认态文字的宽度（取较大者，确认前后不变宽）。 */
    static int buttonWidth(float density, int pad, int textWidth, int confirmWidth, int avail) {
        int w = Math.max(DipLayout400.dp(density, 72), Math.max(textWidth, confirmWidth) + pad * 4);
        return Math.max(1, Math.min(w, avail));
    }

    /** 把一串按钮自左向右排进 [x, x+avail)，放不下折行；返回用了几行。 */
    static int flow(Layout l, int id, int[] widths, int x, int y, int avail, int h) {
        return flow(l, id, widths, x, y, avail, h, Integer.MAX_VALUE);
    }

    private static int flow(Layout l, int id, int[] widths, int x, int y, int avail, int h, int maxRows) {
        if (widths.length == 0 || maxRows == 0) return 0;
        int cx = x;
        int cy = y;
        int rows = 1;
        for (int i = 0; i < widths.length; i++) {
            int w = Math.min(widths[i], avail);
            if (cx > x && cx + w > x + avail) {
                if (rows == maxRows) break;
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

    private static void compactBar(Layout l, int id, int count, int cols, int x, int y,
                                   int width, int height, int gap) {
        int w = (width - gap * (cols - 1)) / cols;
        for (int i = 0; i < count; i++) {
            l.hots.add(new DipLayout400.Hot(id, i, 0, x + i % cols * (w + gap),
                    y + i / cols * (height + gap), w, height));
        }
    }

    /**
     * 左栏至少一个可滚动条目和两个固定条目，右栏至少一行师。
     * actW / opW 是要核对的那个视图里行动条与操作条的按钮宽度（调用方对池、集团军、将领三个视图的最坏按钮组合各查一次）；
     * headMin 是顶栏左侧必须放得下的宽度（标题与“政治点 X”两者中较宽的那个）；按钮排不进一行时折行，师行表随之变矮。
     */
    static boolean usable(DipLayout400.Params p, int[] actW, int[] opW, int headMin) {
        DipLayout400.Params probe = p.copy();
        probe.countryCount = 99;
        probe.rowCount = 99;
        probe.countryScroll = 0;
        probe.rowScroll = 0;
        Layout l = compute(probe, actW, opW, 1, headMin);
        int m = DipLayout400.dp(p.density, 8);
        return l.rightW >= Math.min(DipLayout400.dp(p.density, 220), (l.x1 - l.x0) / 2) && l.visibleRows >= 1 && l.headFits
                && l.visibleEntries >= 1 && l.leftW >= Math.min(DipLayout400.dp(p.density, 110), (l.x1 - l.x0) / 4)
                && l.noticeW >= DipLayout400.dp(p.density, 200)
                && l.noticeH >= DipLayout400.NOTICE_LINES * (l.th + l.pad) && m > 0;
    }

    static Layout compute(DipLayout400.Params p, int[] actW, int[] opW) {
        return compute(p, actW, opW, 0, 0);
    }

    /**
     * minOp 为估算用的操作条最少行数；headMin 为顶栏左侧至少要有的宽度（0 表示不要求）。
     * 顶栏：左侧是标题与统计上下两行（宽度一致，从 titleX 到行动按钮之前），行动按钮右对齐、紧靠关闭按钮；
     * actX 不会小于 statsX，也不会出安全区：放不下时 headFits 为假，且不登记行动按钮的点击区。
     */
    static Layout compute(DipLayout400.Params p, int[] actW, int[] opW, int minOp, int headMin) {
        Layout r = new Layout();
        int m = DipLayout400.dp(p.density, 8);
        int touch = DipLayout400.dp(p.density, 48);
        int th = Math.max(8, p.textHeight);
        int pad = Math.max(2, p.padding);
        r.dp8 = m;
        r.dp48 = touch;
        r.th = th;
        r.pad = pad;
        Hoi4Drawer500.computeFromHud(p.width, p.height, p.left, p.top, p.right, p.bottom, p.density, DRAWER);
        r.x0 = DRAWER[0];
        r.y0 = DRAWER[1];
        r.x1 = r.x0 + DRAWER[2];
        r.y1 = r.y0 + DRAWER[3];

        // 顶栏：左侧标题与统计（两行）、行动按钮（目标、全选、任命、解散，右对齐）、关闭；按钮放顶栏是为了把整个右栏的高度留给师行
        r.headerH = Math.max(touch, th * 2 + pad * 3);
        int closeX = r.x1 - touch;
        r.hots.add(new DipLayout400.Hot(HOT_CLOSE, 0, 0, closeX, r.y0, touch, r.headerH));
        r.titleX = r.x0;
        r.statsX = r.titleX;
        r.headMin = Math.max(DipLayout400.dp(p.density, 72), headMin);
        int actTotal = 0;
        for (int w : actW) actTotal += w + m;
        actTotal = Math.max(0, actTotal - m);
        int limitX = closeX - m;
        int actX = actW.length == 0 ? limitX : limitX - actTotal;
        int headRight = actW.length == 0 ? limitX : actX - m;
        r.titleW = Math.max(0, headRight - r.titleX);
        r.statsW = r.titleW;
        r.headFits = r.titleW >= r.headMin && actX >= r.statsX && actX + actTotal <= limitX && actX >= r.x0;
        int actionHeight = 0;
        int compactGap = Math.max(1, m / 2);
        int minW = DipLayout400.dp(p.density, 56);
        int compactH = Math.max(DipLayout400.dp(p.density, 36),
                Math.min(DipLayout400.dp(p.density, 44), (r.y1 - r.y0) / 8));
        int gridH = Math.min(compactH, (DipLayout400.dp(p.density, 84) - compactGap) / 2);
        int footH = th * 2 + pad * 3;
        int minListH = 3 * (th * 2 + pad) + 2 * m;
        int gridBodyH = r.y1 - r.y0 - Math.max(r.headerH, gridH * 2 + compactGap) - footH - 2 * m;
        if (gridBodyH < minListH) gridH = Math.min(gridH, DipLayout400.dp(p.density, 34));
        int actionRoom = limitX - r.x0 - r.headMin - compactGap;
        if (r.headFits) {
            flow(r, HOT_ACT, actW, actX, r.y0, actTotal, r.headerH);
        } else if (actW.length > 0 && actionRoom >= minW * actW.length + compactGap * (actW.length - 1)) {
            r.titleW = r.statsW = r.headMin;
            compactBar(r, HOT_ACT, actW.length, actW.length, limitX - actionRoom, r.y0,
                    actionRoom, r.headerH, compactGap);
            r.headFits = true;
        } else if (actW.length == 4 && actionRoom >= minW * 2 + compactGap) {
            r.titleW = r.statsW = r.headMin;
            compactBar(r, HOT_ACT, 4, 2, limitX - actionRoom, r.y0, actionRoom, gridH, compactGap);
            actionHeight = Math.max(0, gridH * 2 + compactGap - r.headerH);
            r.headFits = true;
        } else if (actW.length > 0 && limitX - r.x0 >= r.headMin) {
            r.titleW = r.statsW = limitX - r.x0;
            compactBar(r, HOT_ACT, actW.length, actW.length, r.x0, r.y0 + r.headerH + compactGap,
                    r.x1 - r.x0, compactH, compactGap);
            actionHeight = compactH + compactGap;
            r.headFits = true;
        }

        // 底部提示条：最多两行
        r.noticeX = r.x0;
        r.noticeW = Math.max(0, r.x1 - r.x0);
        r.noticeH = footH;
        r.noticeY = r.y1 - footH;

        r.bodyY = r.y0 + r.headerH + m + actionHeight;
        r.bodyH = Math.max(0, r.noticeY - m - r.bodyY);

        // 左栏：可滚动的条目 + 底部两个固定行
        int total = r.x1 - r.x0;
        r.leftX = r.x0;
        int preferred = Math.max(Math.min(DipLayout400.dp(p.density, 140), total / 3), Math.round(total * 0.28f));
        r.leftW = Math.min(preferred, Math.max(0, total * 35 / 100 - m));
        r.rightX = r.leftX + r.leftW + m;
        r.rightW = Math.max(0, r.x1 - r.rightX);
        boolean tightList = r.bodyH >= DipLayout400.dp(p.density, 96) && r.bodyH < minListH;
        int listGap = tightList ? compactGap : m;
        r.listRowH = Math.min(Math.max(touch, th * 2 + pad * 3), (r.bodyH - 2 * listGap) / 3);
        if (!tightList) r.listRowH = Math.max(th * 2 + pad, r.listRowH);
        r.listStep = r.listRowH + listGap;
        int fixedH = r.listRowH * 2 + listGap;
        r.fixedY = r.bodyY + r.bodyH - fixedH;
        r.listY = r.bodyY;
        r.listH = Math.max(0, r.fixedY - listGap - r.bodyY);
        r.visibleEntries = r.listH <= 0 ? 0 : Math.max(0, (r.listH + listGap) / r.listStep);
        int first = Math.max(0, Math.min(p.countryScroll, Math.max(0, p.countryCount - r.visibleEntries)));
        r.entryFirst = first;
        for (int k = 0; k < r.visibleEntries && first + k < p.countryCount; k++) {
            r.hots.add(new DipLayout400.Hot(HOT_ENTRY, first + k, 0, r.leftX, r.listY + k * r.listStep, r.leftW, r.listRowH));
        }
        if (r.fixedY >= r.bodyY) {
            r.hots.add(new DipLayout400.Hot(HOT_ENTRY, ARG_POOL, 0, r.leftX, r.fixedY, r.leftW, r.listRowH));
            r.hots.add(new DipLayout400.Hot(HOT_ENTRY, ARG_NEW, 0, r.leftX, r.fixedY + r.listStep, r.leftW, r.listRowH));
        }

        // 右栏：师行表、操作条（概况文字在底部提示条空闲时显示）
        r.btnH = Math.max(touch, th * 2 + pad * 3);
        r.headY = r.bodyY;
        r.headH = 0;
        r.rowsY = r.bodyY;
        int opRows = rowsFor(opW, r.rightW, m);
        int cols = opW.length;
        if (cols > 1 && r.rightW < cols * minW + (cols - 1) * compactGap) cols = (cols + 1) / 2;
        boolean compact = opW.length > 0 && (opRows > 1 || r.bodyH < 3 * r.btnH + 2 * m);
        if (compact) {
            opRows = cols < opW.length ? 2 : 1;
            r.btnH = opRows == 2 ? gridH : compactH;
        }
        r.opRows = Math.max(minOp, opRows);
        r.opsH = r.opRows == 0 ? 0 : r.opRows * r.btnH + (r.opRows - 1) * (compact ? compactGap : m);
        r.opsY = r.bodyY + r.bodyH - r.opsH;
        if (compact) compactBar(r, HOT_OP, opW.length, cols, r.rightX, r.opsY, r.rightW, r.btnH, compactGap);
        else flow(r, HOT_OP, opW, r.rightX, r.opsY, r.rightW, r.btnH, r.opRows);
        int rowGap = compact && r.opsY - r.rowsY < th * 2 + pad + m ? compactGap : m;
        r.rowsH = Math.max(0, r.opsY - (r.opRows > 0 ? rowGap : 0) - r.rowsY);
        r.rowH = Math.max(touch, th * 2 + pad * 3);
        r.rowH = Math.max(th * 2 + pad, Math.min(r.rowH, (r.rowsH - m) / 2));
        r.visibleRows = r.rowsH <= 0 ? 0 : Math.max(0, (r.rowsH + m) / (r.rowH + m));
        r.boxW = Math.max(th, DipLayout400.dp(p.density, 20));
        r.rowFirst = Math.max(0, Math.min(p.rowScroll, Math.max(0, p.rowCount - r.visibleRows)));
        return r;
    }
}
