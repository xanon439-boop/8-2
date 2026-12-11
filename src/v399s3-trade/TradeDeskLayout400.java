package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：钢4式贸易整屏面板的布局。只做整数运算，不碰游戏对象，绘制、命中和滚动共用同一份结果。
 * 全部交互目标不小于 48 dp，卖家行间距为 2 dp，并避开左右系统手势边缘和安全区。
 */
final class TradeDeskLayout400 {
    static final int HOT_TAB = 1;
    static final int HOT_CLOSE = 2;
    static final int HOT_SORT_INFLUENCE = 3;
    static final int HOT_SORT_VOLUME = 4;
    static final int HOT_PLUS = 5;
    static final int HOT_MINUS = 6;
    static final int HOT_AUTO = 7;
    static final int HOT_AUTO_RESOURCE = 8;
    static final int HOT_BUDGET_MINUS = 9;
    static final int HOT_BUDGET_PLUS = 10;
    static final int HOT_BUDGET_SLIDER = 11;
    static final int HOT_LAW = 12;
    static final int HOT_FOOT = 13;
    static final int HOT_COMPACT_PAGE = 14;
    static final int HOT_COMPACT_SORT = 15;
    static final int HOT_COMPACT_FIGURE = 16;
    static final int COMPACT_RESOURCE_PAGES = 5;
    static final int FIGURE_VALUES = 9;

    static final int TABS = 7;
    static final int LAW_TAB = 6;
    static final int LAWS = 4;
    /** 通知区至少这么宽（dp），窄屏放不下时 usable() 拒绝面板。 */
    static final int NOTICE_MIN_DP = 200;
    /** 通知区最多两行。 */
    static final int NOTICE_LINES = 2;

    private TradeDeskLayout400() {}

    /** 一个可点击区域；arg 是标签、法案、数据行或底部按钮的序号。 */
    static final class Hot {
        final int id;
        final int arg;
        final int x;
        final int y;
        final int w;
        final int h;

        Hot(int id, int arg, int x, int y, int w, int h) {
            this.id = id;
            this.arg = arg;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean contains(int px, int py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    static final class Params {
        int width;
        int height;
        int left;
        int right;
        int top;
        int bottom;
        float density = 1f;
        int textHeight = 24;
        int padding = 4;
        int tab;
        boolean compact;
        int subpage;
        int rowCount;
        int scroll;

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Params)) return false;
            Params p = (Params) o;
            return width == p.width && height == p.height && left == p.left && right == p.right && top == p.top
                    && bottom == p.bottom && density == p.density && textHeight == p.textHeight
                    && padding == p.padding && tab == p.tab && rowCount == p.rowCount && scroll == p.scroll
                    && compact == p.compact && subpage == p.subpage;
        }

        @Override
        public int hashCode() {
            return ((((width * 31 + height) * 31 + tab) * 31 + rowCount) * 31 + scroll) * 31 + subpage;
        }

        /** 屏幕相关的全部参数是否相同（尺寸、密度、安全区、字高），与标签、行数、滚动无关。 */
        boolean sameScreen(Params p) {
            return p != null && width == p.width && height == p.height && left == p.left && right == p.right
                    && top == p.top && bottom == p.bottom && density == p.density && textHeight == p.textHeight
                    && padding == p.padding;
        }

        Params copy() {
            Params p = new Params();
            p.width = width;
            p.height = height;
            p.left = left;
            p.right = right;
            p.top = top;
            p.bottom = bottom;
            p.density = density;
            p.textHeight = textHeight;
            p.padding = padding;
            p.tab = tab;
            p.compact = compact;
            p.subpage = subpage;
            p.rowCount = rowCount;
            p.scroll = scroll;
            return p;
        }
    }

    static final class Layout {
        boolean compact;
        int dp2;
        int dp8;
        int dp48;
        // 可用内容区
        int x0;
        int y0;
        int x1;
        int y1;
        int headerH;
        int bodyY;
        int bodyH;
        int footY;
        int footH;
        // 底部通知区（最多两行）和“更多”按钮
        int noticeX;
        int noticeY;
        int noticeW;
        int noticeH;
        // 表格
        int tableX;
        int tableY;
        int tableW;
        int tableH;
        int tableHeadH;
        int listY;
        int listH;
        int rowH;
        int rowStep;
        int visibleRows;
        int firstRow;
        int nameX;
        int nameW;
        int influenceX;
        int influenceW;
        int volumeX;
        int volumeW;
        int lotsX;
        int lotsW;
        int minusX;
        int plusX;
        int flagW;
        int rowW;
        // 滚动条：轨道、滑块和扩大后的拖动热区（不进 hots，由 scrollbarHit 单独判断）
        int sbX;
        int sbY;
        int sbW;
        int sbTouchX;
        int sbH;
        int thumbY;
        int thumbH;
        // 概况卡
        int cardX;
        int cardY;
        int cardW;
        int cardH;
        int statsY;
        int statsH;
        int figureRows;

        int budgetLabelY;
        int sliderX;
        int sliderY;
        int sliderW;
        int sliderH;
        // 贸易法页
        int lawInfoY;
        int lawInfoH;
        final List<Hot> hots = new ArrayList<Hot>();

        int figurePages() {
            return figureRows > 0 ? (FIGURE_VALUES + figureRows - 1) / figureRows : 1;
        }

        Hot hit(int x, int y) {
            for (int i = hots.size() - 1; i >= 0; i--) {
                Hot h = hots.get(i);
                if (h.contains(x, y)) return h;
            }
            return null;
        }

        /** 滚动条可拖动：行数超过可见行数时，轨道及左侧半个间距内都算热区。 */
        boolean scrollbarHit(int x, int y) {
            return thumbH > 0 && x >= sbTouchX && x < sbX + sbW && y >= sbY && y < sbY + sbH;
        }

        int sliderKnobW() {
            return Math.min(sliderW, Math.max(dp8, dp48 / 4));
        }

        int sliderCenter(int pos, int steps) {
            int knob = sliderKnobW();
            return sliderX + knob / 2 + (int) Math.round((sliderW - knob) * (double) pos / steps);
        }

        int sliderPosition(int x, int steps) {
            int knob = sliderKnobW();
            int span = sliderW - knob;
            if (span <= 0) return 0;
            long relative = (long) x - sliderX - knob / 2;
            return (int) Math.max(0, Math.min(steps, Math.round(relative * (double) steps / span)));
        }

        /** 把滑块中心拖到 y 时对应的首行。 */
        int rowAtScroll(int y, int total) {
            int maxFirst = Math.max(0, total - visibleRows);
            int travel = sbH - thumbH;
            if (maxFirst <= 0 || travel <= 0) return 0;
            long rel = (long) (y - sbY - thumbH / 2) * maxFirst;
            int row = (int) Math.round((double) rel / travel);
            return Math.max(0, Math.min(maxFirst, row));
        }

        boolean inList(int x, int y) {
            return x >= tableX && x < tableX + tableW && y >= listY && y < listY + listH;
        }
    }

    static int dp(float density, int value) {
        return Math.round(value * Math.max(1f, density));
    }

    /**
     * 面板在当前尺寸下可用：七个标签放得下；卖家表至少有两行、概况卡的控件放得下；
     * 通知区够宽；贸易法页的四张卡片不压到底栏、互不重叠。
     */
    static boolean usable(Params p) {
        int m = dp(p.density, 8);
        int touch = dp(p.density, 48);
        int edge = dp(p.density, 16);
        int w = p.width - Math.max(0, p.left) - Math.max(0, p.right) - edge * 2;
        int h = p.height - Math.max(0, p.top) - Math.max(0, p.bottom) - m * 2;
        if (w < touch * (TABS + 1) + m * TABS || h < touch * 5 + m * 4) return false;
        Params probe = p.copy();
        probe.compact = false;
        probe.tab = 0;
        probe.rowCount = 99;
        probe.scroll = 0;
        Layout l = compute(probe);
        int th = Math.max(8, p.textHeight);
        int pad = Math.max(2, p.padding);
        if (l.visibleRows < 2 || l.statsH < (FIGURE_VALUES / 2 + 1) * (th + pad) + th) return false;
        if (l.nameW - l.flagW - 2 * pad < th * 4 || l.sliderW <= l.sliderKnobW()) return false;
        if (l.noticeW < dp(p.density, NOTICE_MIN_DP) || l.noticeH < NOTICE_LINES * (th + pad)) return false;
        probe.tab = LAW_TAB;
        return lawFits(compute(probe));
    }

    /** 法案页：每张卡不小于 48 dp、不越过主区下沿（即不盖底栏）、两两不重叠。 */
    private static boolean lawFits(Layout l) {
        int bottom = l.bodyY + l.bodyH;
        int count = 0;
        for (int i = 0; i < l.hots.size(); i++) {
            Hot a = l.hots.get(i);
            if (a.id != HOT_LAW) continue;
            count++;
            if (a.h < l.dp48 || a.w < l.dp48 || a.y < l.bodyY || a.y + a.h > bottom || a.x < l.x0 || a.x + a.w > l.x1) {
                return false;
            }
            for (int j = i + 1; j < l.hots.size(); j++) {
                Hot b = l.hots.get(j);
                if (b.id != HOT_LAW) continue;
                if (a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h) return false;
            }
        }
        return count == LAWS;
    }

    static Layout compute(Params p) {
        if (p.compact) return compact(p);
        Layout r = new Layout();
        int m = dp(p.density, 8);
        int touch = dp(p.density, 48);
        int edge = dp(p.density, 16);
        int th = Math.max(8, p.textHeight);
        int pad = Math.max(2, p.padding);
        r.dp2 = dp(p.density, 2);
        r.dp8 = m;
        r.dp48 = touch;
        r.x0 = Math.max(0, p.left) + edge;
        r.x1 = p.width - Math.max(0, p.right) - edge;
        r.y0 = Math.max(0, p.top) + m;
        r.y1 = p.height - Math.max(0, p.bottom) - m;
        int width = r.x1 - r.x0;

        // 顶部：七个标签 + 关闭
        r.headerH = Math.max(touch, th * 2 + pad * 3);
        int closeX = r.x1 - touch;
        r.hots.add(new Hot(HOT_CLOSE, 0, closeX, r.y0, touch, r.headerH));
        int tabArea = closeX - m - r.x0;
        int tabW = Math.max(1, (tabArea - m * (TABS - 1)) / TABS);
        for (int i = 0; i < TABS; i++) {
            r.hots.add(new Hot(HOT_TAB, i, r.x0 + i * (tabW + m), r.y0, tabW, r.headerH));
        }

        // 底部：“更多”按钮 + 通知区（最多两行）
        r.footH = Math.max(touch, th * 2 + pad * 3);
        r.footY = r.y1 - r.footH;
        int moreW = Math.max(touch, dp(p.density, 96));
        r.hots.add(new Hot(HOT_FOOT, 0, r.x0, r.footY, moreW, r.footH));
        r.noticeX = r.x0 + moreW + m;
        r.noticeW = Math.max(0, r.x1 - r.noticeX);
        r.noticeY = r.footY;
        r.noticeH = r.footH;

        r.bodyY = r.y0 + r.headerH + m;
        r.bodyH = Math.max(0, r.footY - m - r.bodyY);
        if (p.tab == LAW_TAB) {
            lawPage(r, p, width, th, pad);
        } else {
            resourcePage(r, p, width, th, pad);
        }
        return r;
    }

    /** 窄窗按资源和功能分页，每页保留真实业务控件。 */
    private static Layout compact(Params p) {
        Layout r = new Layout();
        r.compact = true;
        int fullTouch = dp(p.density, 48);
        int minTouch = dp(p.density, 36);
        int margin = dp(p.density, 4);
        int safeLeft = Math.max(0, p.left);
        int safeTop = Math.max(0, p.top);
        int safeWidth = Math.max(0, p.width - safeLeft - Math.max(0, p.right));
        int safeHeight = Math.max(0, p.height - safeTop - Math.max(0, p.bottom));
        int insetX = Math.min(margin, Math.max(0, (safeWidth - minTouch * 4) / 2));
        int insetY = Math.min(margin, Math.max(0, (safeHeight - minTouch * 3) / 2));
        r.x0 = safeLeft + insetX;
        r.x1 = safeLeft + safeWidth - insetX;
        r.y0 = safeTop + insetY;
        r.y1 = safeTop + safeHeight - insetY;
        int w = r.x1 - r.x0;
        int h = r.y1 - r.y0;
        int gap = Math.min(margin, Math.min(w / 20, h / 16));
        if (w >= minTouch * 4) gap = Math.min(gap, (w - minTouch * 4) / 3);
        if (h >= minTouch * 3) gap = Math.min(gap, (h - minTouch * 3) / 2);
        int chromeSpace = h - gap * 2;
        int chrome = Math.min(fullTouch, Math.max(chromeSpace / 3, (chromeSpace - minTouch) / 2));
        int edge = Math.min(fullTouch, (w - gap * 3) / 4);
        r.dp2 = dp(p.density, 2);
        r.dp8 = dp(p.density, 8);
        r.dp48 = fullTouch;
        r.headerH = chrome;
        r.footH = chrome;
        r.footY = r.y1 - chrome;
        int prev = (p.tab + TABS - 1) % TABS;
        int next = (p.tab + 1) % TABS;
        r.hots.add(new Hot(HOT_TAB, prev, r.x0, r.y0, edge, chrome));
        r.hots.add(new Hot(HOT_COMPACT_PAGE, 0, r.x0 + edge + gap, r.y0, w - edge * 3 - gap * 3, chrome));
        r.hots.add(new Hot(HOT_TAB, next, r.x1 - edge * 2 - gap, r.y0, edge, chrome));
        r.hots.add(new Hot(HOT_CLOSE, 0, r.x1 - edge, r.y0, edge, chrome));
        r.bodyY = r.y0 + chrome + gap;
        r.bodyH = Math.max(0, r.footY - gap - r.bodyY);
        int more = Math.min(w, Math.max(edge, Math.min(dp(p.density, 80), w / 3)));
        r.hots.add(new Hot(HOT_FOOT, 0, r.x0, r.footY, more, chrome));
        r.noticeX = r.x0 + more + gap;
        r.noticeY = r.footY;
        r.noticeW = Math.max(0, r.x1 - r.noticeX);
        r.noticeH = chrome;
        if (p.tab == LAW_TAB) {
            r.hots.add(new Hot(HOT_LAW, p.subpage, r.x0, r.bodyY, w, r.bodyH));
        } else if (p.subpage == 0 || p.subpage == 4) {
            compactSellers(r, p, w, gap, fullTouch, p.subpage == 0);
        } else if (p.subpage == 1) {
            int third = (w - gap * 2) / 3;
            int button = Math.min(fullTouch, r.bodyH);
            r.hots.add(new Hot(HOT_AUTO, 0, r.x0, r.bodyY, third, button));
            r.hots.add(new Hot(HOT_AUTO_RESOURCE, 0, r.x0 + third + gap, r.bodyY, third, button));
            r.hots.add(new Hot(HOT_COMPACT_SORT, 0, r.x0 + 2 * (third + gap), r.bodyY,
                    w - 2 * (third + gap), button));
        } else if (p.subpage == 2) {
            int button = Math.min(fullTouch, r.bodyH);
            int side = Math.min(fullTouch, (w - gap * 2) / 3);
            int y = r.bodyY + r.bodyH - button;
            r.cardX = r.x0;
            r.cardW = w;
            r.budgetLabelY = r.bodyY;
            r.sliderX = r.x0 + side + gap;
            r.sliderY = y;
            r.sliderW = w - 2 * (side + gap);
            r.sliderH = button;
            r.hots.add(new Hot(HOT_BUDGET_MINUS, 0, r.x0, y, side, button));
            r.hots.add(new Hot(HOT_BUDGET_SLIDER, 0, r.sliderX, y, r.sliderW, button));
            r.hots.add(new Hot(HOT_BUDGET_PLUS, 0, r.x1 - side, y, side, button));
        } else {
            int line = Math.max(8, p.textHeight) + Math.max(2, p.padding);
            r.figureRows = Math.max(1, r.bodyH / line);
            r.hots.add(new Hot(HOT_COMPACT_FIGURE, 0, r.x0, r.bodyY, w, r.bodyH));
        }
        return r;
    }

    private static void compactSellers(Layout r, Params p, int width, int gap, int touch, boolean orders) {
        int minTouch = dp(p.density, 36);
        int heading = r.bodyH >= minTouch * 2 ? Math.min(touch, r.bodyH - minTouch) : 0;
        r.tableX = r.x0;
        r.tableY = r.bodyY;
        r.tableW = width;
        r.tableH = r.bodyH;
        r.tableHeadH = heading;
        if (heading > 0) r.hots.add(new Hot(HOT_COMPACT_SORT, 0, r.x0, r.bodyY, width, heading));
        r.listY = r.tableY + heading;
        r.listH = Math.max(0, r.tableH - heading);
        r.rowH = Math.min(touch, r.listH);
        r.rowStep = Math.max(1, r.rowH + gap);
        r.visibleRows = r.rowH == 0 ? 0 : (r.listH + gap) / r.rowStep;
        r.firstRow = Math.max(0, Math.min(p.scroll, p.rowCount - r.visibleRows));
        int scrollbarHitWidth = Math.min(width, dp(p.density, 24));
        r.sbW = Math.min(dp(p.density, 8), scrollbarHitWidth);
        r.sbH = r.listH;
        r.sbY = r.listY;
        r.sbX = r.x1 - r.sbW;
        r.sbTouchX = r.x1 - scrollbarHitWidth;
        if (p.rowCount > r.visibleRows && r.visibleRows > 0) {
            r.thumbH = Math.min(r.sbH, Math.max(dp(p.density, 24), r.sbH * r.visibleRows / p.rowCount));
            r.thumbY = r.sbY + (r.sbH - r.thumbH) * r.firstRow / (p.rowCount - r.visibleRows);
        }
        int right = r.thumbH > 0 ? r.sbTouchX : r.x1;
        int actionWidth = right - r.x0;
        int actionGap = Math.min(gap, Math.max(0, actionWidth - minTouch * 2));
        int preferredButton = Math.max(minTouch, (width - gap * 3) / 4);
        int button = Math.min(Math.min(touch, preferredButton), (actionWidth - actionGap) / 2);
        r.plusX = right - button;
        r.minusX = r.plusX - actionGap - button;
        r.nameX = r.x0 + gap;
        r.nameW = Math.max(0, (orders ? r.minusX : right) - gap - r.nameX);
        r.rowW = right - r.x0;
        int shown = Math.min(r.visibleRows, Math.max(0, p.rowCount - r.firstRow));
        for (int i = 0; orders && i < shown; i++) {
            int y = r.listY + i * r.rowStep;
            r.hots.add(new Hot(HOT_MINUS, r.firstRow + i, r.minusX, y, button, r.rowH));
            r.hots.add(new Hot(HOT_PLUS, r.firstRow + i, r.plusX, y, button, r.rowH));
        }
    }

    private static void lawPage(Layout r, Params p, int width, int th, int pad) {
        int m = r.dp8;
        int touch = r.dp48;
        r.lawInfoY = r.bodyY;
        r.lawInfoH = (th + pad) * 2;
        int cardsY = r.lawInfoY + r.lawInfoH + m;
        int cardsH = Math.max(0, r.bodyY + r.bodyH - cardsY);
        int cols = width >= dp(p.density, 560) ? LAWS : 2;
        int rows = (LAWS + cols - 1) / cols;
        int cw = (width - m * (cols - 1)) / cols;
        int ch = Math.max(touch, (cardsH - m * (rows - 1)) / rows);
        for (int i = 0; i < LAWS; i++) {
            int col = i % cols;
            int row = i / cols;
            r.hots.add(new Hot(HOT_LAW, i, r.x0 + col * (cw + m), cardsY + row * (ch + m), cw, ch));
        }
    }

    private static void resourcePage(Layout r, Params p, int width, int th, int pad) {
        int m = r.dp8;
        int touch = r.dp48;
        int minimumTable = touch * 4 + dp(p.density, 28) + touch + m * 7
                + Math.max(th, dp(p.density, 24)) + 2 * pad + th * 4;
        int cardLimit = width - minimumTable - m;
        int cardWidth = Math.min(cardLimit, Math.min(dp(p.density, 280), Math.round(width * 0.36f)));
        boolean wide = cardWidth >= dp(p.density, 190);
        int controls = touch * 2 + m + th + pad;
        int rowGap = dp(p.density, 2);
        r.tableHeadH = Math.max(touch, th * 2 + pad * 2);
        r.rowH = Math.max(touch, th * 2 + pad + dp(p.density, 6));
        r.rowStep = r.rowH + rowGap;
        if (wide) {
            r.cardW = cardWidth;
            r.cardX = r.x1 - r.cardW;
            r.cardY = r.bodyY;
            r.cardH = r.bodyH;
            r.tableX = r.x0;
            r.tableY = r.bodyY;
            r.tableW = r.cardX - m - r.x0;
            r.tableH = r.bodyH;
        } else {
            // 九项数字需要 5 行加末行文字高度，再加概况卡内的 3 处 4 dp 间隙。
            int want = controls + (th + pad) * 5 + th + dp(p.density, 4) * 3;
            r.cardW = width;
            r.cardX = r.x0;
            // 表格先保证表头加两行，其余给概况卡；高度不够时 usable() 会拒绝这种屏幕。
            int tableMin = r.tableHeadH + m + r.rowH + r.rowStep;
            r.cardH = Math.max(controls + m * 2, Math.min(want, r.bodyH - tableMin - m));
            r.cardY = r.bodyY + r.bodyH - r.cardH;
            r.tableX = r.x0;
            r.tableY = r.bodyY;
            r.tableW = width;
            r.tableH = Math.max(0, r.cardY - m - r.bodyY);
        }

        // 表格列：国旗+国名 | 影响力 | 可出口 | 已订 | − | +
        r.listY = r.tableY + r.tableHeadH + m;
        r.listH = Math.max(0, r.tableY + r.tableH - r.listY);
        r.visibleRows = Math.max(0, (r.listH + rowGap) / r.rowStep);
        int maxFirst = Math.max(0, p.rowCount - r.visibleRows);
        r.firstRow = Math.max(0, Math.min(p.scroll, maxFirst));
        r.sbW = dp(p.density, 12);
        r.sbX = r.tableX + r.tableW - r.sbW;
        r.sbTouchX = r.tableX + r.tableW - touch;
        r.sbY = r.listY;
        r.sbH = r.listH;
        r.rowW = Math.max(0, r.sbTouchX - m / 2 - r.tableX);
        if (p.rowCount > r.visibleRows && r.visibleRows > 0 && r.sbH > 0) {
            r.thumbH = Math.min(r.sbH, Math.max(dp(p.density, 32), r.sbH * r.visibleRows / p.rowCount));
            int maxScroll = p.rowCount - r.visibleRows;
            r.thumbY = r.sbY + (r.sbH - r.thumbH) * r.firstRow / maxScroll;
        }
        r.plusX = r.sbTouchX - m - touch;
        r.minusX = r.plusX - m - touch;
        r.lotsW = dp(p.density, 28);
        r.lotsX = r.minusX - m - r.lotsW;
        r.volumeW = touch;
        r.volumeX = r.lotsX - m - r.volumeW;
        r.influenceW = touch;
        r.influenceX = r.volumeX - m - r.influenceW;
        r.nameX = r.tableX + m;
        r.nameW = Math.max(0, r.influenceX - m - r.nameX);
        r.flagW = Math.max(th, dp(p.density, 24));
        int sortY = r.tableY + (r.tableHeadH - touch) / 2;
        r.hots.add(new Hot(HOT_SORT_INFLUENCE, 0, r.influenceX, sortY, r.influenceW, touch));
        r.hots.add(new Hot(HOT_SORT_VOLUME, 0, r.volumeX, sortY, r.volumeW, touch));
        int shown = Math.min(r.visibleRows, Math.max(0, p.rowCount - r.firstRow));
        for (int i = 0; i < shown; i++) {
            int y = r.listY + i * r.rowStep + (r.rowH - touch) / 2;
            r.hots.add(new Hot(HOT_MINUS, r.firstRow + i, r.minusX, y, touch, touch));
            r.hots.add(new Hot(HOT_PLUS, r.firstRow + i, r.plusX, y, touch, touch));
        }

        // 概况卡：控件贴底，其余留给数据
        int cx = r.cardX + m;
        int cw = r.cardW - m * 2;
        int cardGap = dp(p.density, 4);
        int autoY = r.cardY + r.cardH - cardGap - touch;
        int half = (cw - m) / 2;
        r.hots.add(new Hot(HOT_AUTO, 0, cx, autoY, half, touch));
        r.hots.add(new Hot(HOT_AUTO_RESOURCE, 0, cx + half + m, autoY, cw - half - m, touch));
        int budgetY = autoY - m - touch;
        r.hots.add(new Hot(HOT_BUDGET_MINUS, 0, cx, budgetY, touch, touch));
        r.hots.add(new Hot(HOT_BUDGET_PLUS, 0, cx + cw - touch, budgetY, touch, touch));
        r.sliderX = cx + touch + m;
        r.sliderW = Math.max(0, cw - (touch + m) * 2);
        r.sliderY = budgetY;
        r.sliderH = touch;
        r.hots.add(new Hot(HOT_BUDGET_SLIDER, 0, r.sliderX, r.sliderY, r.sliderW, r.sliderH));
        r.budgetLabelY = budgetY - th - pad;
        r.statsY = r.cardY + cardGap;
        r.statsH = Math.max(0, r.budgetLabelY - cardGap - r.statsY);
    }
}
