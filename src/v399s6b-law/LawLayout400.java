package age.of.civilizations2.jakowski.lukasz;

/**
 * v400：法律与政党面板的布局。只做整数运算，不碰游戏对象，绘制和命中用同一份结果。
 * 点击区域、行列结构与外交面板共用 DipLayout400 的 Hot / Params / Layout 数据类，
 * 可点区域通常不小于 48 dp，受表格裁剪的按钮至少露出 24 dp；相邻目标净距不小于 8 dp。
 *
 * 结构：顶栏（标题、政治点、关闭）／左栏三行类别（贸易法、占领法、本国政党决议）／
 * 右栏（概况条、列标题、选项表）／底部提示条（最多两行）。左栏没有排序和筛选。
 */
final class LawLayout400 {
    private static final int[] DRAWER = new int[4];
    static final int HOT_CLOSE = DipLayout400.HOT_CLOSE;
    /** 左栏的类别行：arg 为类别序号。 */
    static final int HOT_CATEGORY = DipLayout400.HOT_COUNTRY;
    /** 选项表里的按钮：arg 为行序号，arg2 为该行按钮序号。 */
    static final int HOT_BUTTON = DipLayout400.HOT_BUTTON;

    private LawLayout400() {}

    /** 三个类别都要放得下，可滚动的选项表至少显示一行。 */
    static boolean usable(DipLayout400.Params p) {
        DipLayout400.Params probe = p.copy();
        probe.countryCount = Law400.CATEGORIES;
        probe.rowCount = 99;
        probe.countryScroll = 0;
        probe.rowScroll = 0;
        DipLayout400.Layout l = compute(probe);
        int m = DipLayout400.dp(p.density, 8);
        return l.rightW >= Math.min(DipLayout400.dp(p.density, 220), (l.x1 - l.x0) / 2) && l.visibleRows >= 1
                && l.visibleCountries >= Law400.CATEGORIES && l.leftW >= DipLayout400.dp(p.density, 96)
                && l.noticeW >= DipLayout400.dp(p.density, 200)
                && l.noticeH >= DipLayout400.NOTICE_LINES * (l.th + l.pad) && m > 0;
    }

    // ------------------------------------------------------------------ 选项表的逐行版面（行高不一）

    /** rowText 的条目：{数据行号, 文字区右界, 行顶 y（未上屏为 -1）, 行高, 下方详情区高度}。 */
    static final int R_INDEX = 0;
    static final int R_RIGHT = 1;
    static final int R_Y = 2;
    static final int R_H = 3;
    static final int R_EXTRA = 4;

    static int[] entry(DipLayout400.Layout l, int index) {
        for (int[] r : l.rowText) if (r[R_INDEX] == index) return r;
        return null;
    }

    /** 数据行 index 的行顶 y；没有上屏返回 -1。 */
    static int rowTop(DipLayout400.Layout l, int index) {
        int[] r = entry(l, index);
        return r == null ? -1 : r[R_Y];
    }

    /** 数据行 index 的整行高度（上方 48 dp 区加下方详情区）；没有登记返回基础行高。 */
    static int rowHeight(DipLayout400.Layout l, int index) {
        int[] r = entry(l, index);
        return r == null || r[R_H] <= 0 ? l.rowH : r[R_H];
    }

    /** 按钮占用后的文字区右界：按钮右对齐、间距 8 dp，没有按钮的行让到右栏右缘。 */
    static int textRightOf(DipLayout400.Layout l, int[] widths) {
        int right = l.rightX + l.rightW;
        int left = right;
        for (int i = widths.length - 1; i >= 0; i--) {
            left = right - widths[i];
            right = left - l.dp8;
        }
        return widths.length == 0 ? l.rightX + l.rightW : left - l.dp8;
    }

    /** 在行顶 y 放一行的按钮（只占上方 48 dp 区，详情区不是点击目标）。 */
    static void placeButtons(DipLayout400.Layout l, int index, int y, int[] widths) {
        if (l.rowsH <= 0 || y < l.rowsY) return;
        int[] row = entry(l, index);
        if (row == null || row[R_Y] != y) return;
        int tableBottom = l.rowsY + l.rowsH;
        int visH = Math.min(Math.min(l.rowH, row[R_H]), tableBottom - y);
        if (visH <= 0 || visH < Math.min(l.rowH, Touch399s6b.dp(24))) return;
        int right = l.rightX + l.rightW;
        for (int i = widths.length - 1; i >= 0; i--) {
            int left = right - widths[i];
            l.hots.add(new DipLayout400.Hot(HOT_BUTTON, index, i, left, y, widths[i], visH));
            right = left - l.dp8;
        }
    }

    /**
     * 从 first 行起把选项行自上而下排进选项表：每行高度是 rowH 加详情区高度，行间距 8 dp，放不下就停。
     * 返回上屏的行数（表格有高度且有数据时至少 1 行），并把行顶与行高写进 rowText 条目。
     */
    static int stack(DipLayout400.Layout l, int first, int count) {
        if (l.rowsH <= 0) return 0;
        int y = l.rowsY;
        int bottom = l.rowsY + l.rowsH;
        int shown = 0;
        for (int i = first; i < count; i++) {
            int[] r = entry(l, i);
            int h = l.rowH + (r == null ? 0 : r[R_EXTRA]);
            if (shown == 0) h = Math.min(h, bottom - y);
            else if (y + h > bottom) break;
            if (r != null) {
                r[R_Y] = y;
                r[R_H] = h;
            }
            y += h + l.dp8;
            shown++;
        }
        return shown;
    }

    /** 从最后一行往前数，最靠前、且它到末行都能排进选项表的行号：滚动的上限。 */
    static int maxFirst(DipLayout400.Layout l, int count) {
        if (l.rowsH <= 0) return 0;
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

    static DipLayout400.Layout compute(DipLayout400.Params p) {
        DipLayout400.Layout r = new DipLayout400.Layout();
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

        // 顶栏：标题、政治点、关闭
        r.headerH = Math.max(touch, th + pad * 2);
        int closeX = r.x1 - touch;
        r.hots.add(new DipLayout400.Hot(HOT_CLOSE, 0, 0, closeX, r.y0, touch, r.headerH));
        int headArea = closeX - m - r.x0;
        r.titleX = r.x0;
        r.titleW = Math.max(0, headArea * 50 / 100);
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

        // 左栏：类别行（每行两行字：名称、当前值），行高就是 48 dp 触控下限
        int total = r.x1 - r.x0;
        r.leftX = r.x0;
        r.leftW = Math.max(touch * 2, Math.min(total * 28 / 100, DipLayout400.dp(p.density, 220)));
        r.rightX = r.leftX + r.leftW + m;
        r.rightW = Math.max(0, r.x1 - r.rightX);
        r.chipY = r.bodyY;
        r.chipH = 0;
        r.listX = r.leftX;
        r.listW = r.leftW;
        r.listY = r.bodyY;
        r.listH = Math.max(0, r.bodyH);
        r.listRowH = Math.max(touch, th * 2 + pad * 3);
        r.listStep = r.listRowH + m;
        r.visibleCountries = r.listH <= 0 ? 0 : Math.max(0, (r.listH + m) / r.listStep);
        r.flagW = 0;
        int first = Math.max(0, Math.min(p.countryScroll, Math.max(0, p.countryCount - r.visibleCountries)));
        r.countryFirst = first;
        for (int k = 0; k < r.visibleCountries && first + k < p.countryCount; k++) {
            r.hots.add(new DipLayout400.Hot(HOT_CATEGORY, first + k, 0, r.listX, r.listY + k * r.listStep, r.listW,
                    r.listRowH));
        }

        // 右栏：概况条、列标题、选项表
        r.infoY = r.bodyY;
        r.infoH = th + pad * 2;
        r.headY = r.infoY + r.infoH + m;
        r.headH = th + pad;
        r.rowsY = r.headY + r.headH + m;
        r.rowsH = Math.max(0, r.bodyY + r.bodyH - r.rowsY);
        r.rowH = Math.max(touch, th * 2 + pad * 3);
        r.rowStep = r.rowH + m;
        r.visibleRows = r.rowsH <= 0 ? 0 : Math.max(0, (r.rowsH + m) / r.rowStep);
        int firstRow = r.rowsH <= 0 ? 0 : Math.max(0, Math.min(p.rowScroll, Math.max(0, p.rowCount - r.visibleRows)));
        r.rowFirst = firstRow;
        return r;
    }
}
