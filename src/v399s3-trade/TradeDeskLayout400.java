package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：钢4式贸易整屏面板的布局。只做整数运算，不碰游戏对象，绘制、命中和滚动共用同一份结果。
 * 全部交互目标不小于 48 dp，相邻目标净距不小于 8 dp，并避开左右系统手势边缘和安全区。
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

    static final int TABS = 7;
    static final int LAW_TAB = 6;
    static final int LAWS = 4;
    static final int FOOTERS = 4;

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
        int rowCount;
        int scroll;

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Params)) return false;
            Params p = (Params) o;
            return width == p.width && height == p.height && left == p.left && right == p.right && top == p.top
                    && bottom == p.bottom && density == p.density && textHeight == p.textHeight
                    && padding == p.padding && tab == p.tab && rowCount == p.rowCount && scroll == p.scroll;
        }

        @Override
        public int hashCode() {
            return (((width * 31 + height) * 31 + tab) * 31 + rowCount) * 31 + scroll;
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
            p.rowCount = rowCount;
            p.scroll = scroll;
            return p;
        }
    }

    static final class Layout {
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
        // 表格
        int tableX;
        int tableY;
        int tableW;
        int tableH;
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
        // 概况卡
        int cardX;
        int cardY;
        int cardW;
        int cardH;
        int statsY;
        int statsH;
        int budgetLabelY;
        int sliderX;
        int sliderY;
        int sliderW;
        int sliderH;
        // 贸易法页
        int lawInfoY;
        int lawInfoH;
        // 底部提示
        int hintX;
        int hintW;
        final List<Hot> hots = new ArrayList<Hot>();

        Hot hit(int x, int y) {
            for (int i = hots.size() - 1; i >= 0; i--) {
                Hot h = hots.get(i);
                if (h.contains(x, y)) return h;
            }
            return null;
        }

        boolean inList(int x, int y) {
            return x >= tableX && x < tableX + tableW && y >= listY && y < listY + listH;
        }
    }

    static int dp(float density, int value) {
        return Math.round(value * Math.max(1f, density));
    }

    /** 面板在当前尺寸下可用：七个标签放得下，且卖家表至少有两行、概况卡的控件放得下。 */
    static boolean usable(Params p) {
        int m = dp(p.density, 8);
        int touch = dp(p.density, 48);
        int edge = dp(p.density, 16);
        int w = p.width - Math.max(0, p.left) - Math.max(0, p.right) - edge * 2;
        int h = p.height - Math.max(0, p.top) - Math.max(0, p.bottom) - m * 2;
        if (w < touch * (TABS + 1) + m * TABS || h < touch * 5 + m * 4) return false;
        Params probe = p.copy();
        probe.tab = 0;
        probe.rowCount = 99;
        probe.scroll = 0;
        Layout l = compute(probe);
        int th = Math.max(8, p.textHeight);
        int pad = Math.max(2, p.padding);
        return l.visibleRows >= 2 && l.cardH >= touch * 2 + m * 3 + th + pad;
    }

    static Layout compute(Params p) {
        Layout r = new Layout();
        int m = dp(p.density, 8);
        int touch = dp(p.density, 48);
        int edge = dp(p.density, 16);
        int th = Math.max(8, p.textHeight);
        int pad = Math.max(2, p.padding);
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

        // 底部：四个降级入口
        r.footY = r.y1 - touch;
        int footW = Math.max(touch, Math.min(dp(p.density, 96), (width - m * (FOOTERS - 1)) / FOOTERS));
        for (int i = 0; i < FOOTERS; i++) {
            r.hots.add(new Hot(HOT_FOOT, i, r.x0 + i * (footW + m), r.footY, footW, touch));
        }
        r.hintX = r.x0 + FOOTERS * (footW + m);
        r.hintW = Math.max(0, r.x1 - r.hintX);

        r.bodyY = r.y0 + r.headerH + m;
        r.bodyH = Math.max(0, r.footY - m - r.bodyY);
        if (p.tab == LAW_TAB) {
            lawPage(r, p, width, th, pad);
        } else {
            resourcePage(r, p, width, th, pad);
        }
        return r;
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
        boolean wide = width >= dp(p.density, 560);
        int controls = touch * 2 + m + th + pad;
        if (wide) {
            r.cardW = Math.max(dp(p.density, 210), Math.min(dp(p.density, 280), Math.round(width * 0.36f)));
            r.cardX = r.x1 - r.cardW;
            r.cardY = r.bodyY;
            r.cardH = r.bodyH;
            r.tableX = r.x0;
            r.tableY = r.bodyY;
            r.tableW = r.cardX - m - r.x0;
            r.tableH = r.bodyH;
        } else {
            int want = controls + m * 2 + (th + pad) * 5;
            r.cardW = width;
            r.cardX = r.x0;
            // 表格先保证表头加两行，其余给概况卡；高度不够时 usable() 会拒绝这种屏幕。
            int tableMin = touch + m + touch * 2 + m;
            r.cardH = Math.max(controls + m * 2, Math.min(want, r.bodyH - tableMin - m));
            r.cardY = r.bodyY + r.bodyH - r.cardH;
            r.tableX = r.x0;
            r.tableY = r.bodyY;
            r.tableW = width;
            r.tableH = Math.max(0, r.cardY - m - r.bodyY);
        }

        // 表格列：国旗+国名 | 影响力 | 可出口 | 已订 | − | +
        r.listY = r.tableY + touch + m;
        r.listH = Math.max(0, r.tableY + r.tableH - r.listY);
        int body = Math.max(touch, th * 2 + pad * 3);
        r.rowH = body;
        r.rowStep = body + m;
        r.visibleRows = Math.max(0, (r.listH + m) / r.rowStep);
        int maxFirst = Math.max(0, p.rowCount - r.visibleRows);
        r.firstRow = Math.max(0, Math.min(p.scroll, maxFirst));
        r.plusX = r.tableX + r.tableW - m - touch;
        r.minusX = r.plusX - m - touch;
        r.lotsW = dp(p.density, 36);
        r.lotsX = r.minusX - m - r.lotsW;
        r.volumeW = dp(p.density, 64);
        r.volumeX = r.lotsX - m - r.volumeW;
        r.influenceW = touch;
        r.influenceX = r.volumeX - m - r.influenceW;
        r.nameX = r.tableX + m;
        r.nameW = Math.max(0, r.influenceX - m - r.nameX);
        r.flagW = Math.max(th, dp(p.density, 24));
        r.hots.add(new Hot(HOT_SORT_INFLUENCE, 0, r.influenceX, r.tableY, r.influenceW, touch));
        r.hots.add(new Hot(HOT_SORT_VOLUME, 0, r.volumeX, r.tableY, r.volumeW, touch));
        int shown = Math.min(r.visibleRows, Math.max(0, p.rowCount - r.firstRow));
        for (int i = 0; i < shown; i++) {
            int y = r.listY + i * r.rowStep + (r.rowH - touch) / 2;
            r.hots.add(new Hot(HOT_MINUS, r.firstRow + i, r.minusX, y, touch, touch));
            r.hots.add(new Hot(HOT_PLUS, r.firstRow + i, r.plusX, y, touch, touch));
        }

        // 概况卡：控件贴底，其余留给数据
        int cx = r.cardX + m;
        int cw = r.cardW - m * 2;
        int autoY = r.cardY + r.cardH - m - touch;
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
        r.statsY = r.cardY + m;
        r.statsH = Math.max(0, r.budgetLabelY - m - r.statsY);
    }
}
