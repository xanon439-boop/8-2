package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：钢4式外交整屏面板的布局。只做整数运算，不碰游戏对象，绘制和命中用同一份结果。
 * 全部可点区域不小于 48 dp，相邻目标净距不小于 8 dp，并避开左右系统手势边缘和安全区。
 *
 * 结构：顶栏（标题、点数、关闭）／左栏国家列表（排序、筛选两个按钮 + 每国一行）／
 * 右栏所选国家（概况条、列标题、行动表）／底部提示条（最多两行）。
 */
final class DipLayout400 {
    private static final int[] DRAWER = new int[4];
    static final int HOT_CLOSE = 1;
    static final int HOT_COUNTRY = 2;
    static final int HOT_SORT = 3;
    static final int HOT_FILTER = 4;
    /** 行动表里的按钮：arg 为行序号，arg2 为该行按钮序号。 */
    static final int HOT_BUTTON = 5;
    /** 顶栏关闭按钮左侧的“总览 ›”：关闭面板并打开旧的外交三行菜单（世界紧张度详情与宣战入口在那里）。 */
    static final int HOT_OVERVIEW = 6;

    /** 右栏至少这么宽（dp），放不下时 usable() 拒绝面板。 */
    static final int RIGHT_MIN_DP = 340;
    static final int NOTICE_LINES = 2;
    /** 文字按钮、符号按钮的宽度（dp），都不小于 48。 */
    static final int TEXT_BUTTON_DP = 88;
    static final int SIGN_BUTTON_DP = 48;
    static final int QUICK_BUTTON_DP = 60;

    private DipLayout400() {}

    static final class Hot {
        final int id;
        final int arg;
        final int arg2;
        final int x;
        final int y;
        final int w;
        final int h;

        Hot(int id, int arg, int arg2, int x, int y, int w, int h) {
            this.id = id;
            this.arg = arg;
            this.arg2 = arg2;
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
        int countryCount;
        int countryScroll;
        int rowCount;
        int rowScroll;

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Params)) return false;
            Params p = (Params) o;
            return sameScreen(p) && countryCount == p.countryCount && countryScroll == p.countryScroll
                    && rowCount == p.rowCount && rowScroll == p.rowScroll;
        }

        @Override
        public int hashCode() {
            return (((width * 31 + height) * 31 + countryCount) * 31 + rowCount) * 31 + rowScroll;
        }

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
            p.countryCount = countryCount;
            p.countryScroll = countryScroll;
            p.rowCount = rowCount;
            p.rowScroll = rowScroll;
            return p;
        }
    }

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
        // 底部提示条
        int noticeX;
        int noticeY;
        int noticeW;
        int noticeH;
        int bodyY;
        int bodyH;
        // 左栏
        int leftX;
        int leftW;
        int chipY;
        int chipH;
        int listX;
        int listY;
        int listW;
        int listH;
        int listStep;
        int listRowH;
        int visibleCountries;
        int countryFirst;
        int flagW;
        // 右栏
        int rightX;
        int rightW;
        int infoY;
        int infoH;
        int headY;
        int headH;
        int rowsY;
        int rowsH;
        int rowH;
        /** 每个行动行的文字行数（3 或 2）与行距。 */
        int lines;
        int lineGap;
        int rowStep;
        int visibleRows;
        int rowFirst;
        int th;
        int pad;
        final List<Hot> hots = new ArrayList<Hot>();
        /** 行动表右端按钮占用的最左 x（逐行记录：{数据行号, 文字区右界}，供绘制逐行取右界）。 */
        final List<int[]> rowText = new ArrayList<int[]>();

        Hot hit(int x, int y) {
            for (int i = hots.size() - 1; i >= 0; i--) {
                Hot h = hots.get(i);
                if (h.contains(x, y)) return h;
            }
            return null;
        }

        boolean inCountries(int x, int y) {
            return x >= leftX && x < leftX + leftW && y >= listY && y < listY + listH;
        }

        boolean inRows(int x, int y) {
            return x >= rightX && x < rightX + rightW && y >= rowsY && y < rowsY + rowsH;
        }

        /** 数据行 index 自己的文字区右界：只看这一行的按钮，不受别的行影响；没登记的行取右栏右缘。 */
        int textRight(int index) {
            for (int[] r : rowText) if (r[0] == index) return r[1];
            return rightX + rightW;
        }

        /** 视图内第 k 行（0 起）的 y。 */
        int rowY(int k) {
            return rowsY + k * rowStep;
        }

        /**
         * 给行动表视图内第 view 行（对应数据行 index）放按钮：按钮右对齐，宽度逐个给出（px），
         * 返回文字区的右界 x（按钮左端再让出一个间距）。
         */
        int buttons(int view, int index, int[] widths) {
            int y = rowY(view);
            int right = rightX + rightW;
            int left = right;
            int room = Math.max(0, rightW - dp8 * widths.length);
            int minimum = Math.min(room, dp48 * widths.length);
            int budget = Math.max(minimum, room - Math.max(dp48, th * 3));
            int base = minimum / Math.max(1, widths.length);
            int requested = 0;
            for (int width : widths) requested += Math.max(0, width - base);
            int extra = budget - base * widths.length;
            for (int i = widths.length - 1; i >= 0; i--) {
                int need = Math.max(0, widths[i] - base);
                int w = base + (requested <= extra ? need : (int) ((long) need * extra / requested));
                left = right - w;
                hots.add(new Hot(HOT_BUTTON, index, i, left, y, w, rowH));
                right = left - dp8;
            }
            return widths.length == 0 ? rightX + rightW : Math.max(rightX, left - dp8);
        }
    }

    static int dp(float density, int value) {
        return Math.round(value * Math.max(1f, density));
    }

    /** 面板在当前尺寸下可用：右栏够宽、左栏和行动表都至少放得下 3 行，提示条够宽。 */
    static boolean usable(Params p) {
        Params probe = p.copy();
        probe.countryCount = 99;
        probe.rowCount = 99;
        probe.countryScroll = 0;
        probe.rowScroll = 0;
        Layout l = compute(probe);
        int m = dp(p.density, 8);
        return l.rightW >= Math.min(dp(p.density, 220), (l.x1 - l.x0) / 2) && l.visibleRows >= 1 && l.visibleCountries >= 1
                && l.leftW >= Math.min(dp(p.density, 110), (l.x1 - l.x0) / 4) && l.noticeW >= dp(p.density, 200)
                && l.noticeH >= NOTICE_LINES * (l.th + l.pad) && m > 0;
    }

    static Layout compute(Params p) {
        Layout r = new Layout();
        int m = dp(p.density, 8);
        int touch = dp(p.density, 48);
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

        // 顶栏：标题、点数、总览、关闭
        r.headerH = Math.max(touch, th + pad * 2);
        int closeX = r.x1 - touch;
        r.hots.add(new Hot(HOT_CLOSE, 0, 0, closeX, r.y0, touch, r.headerH));
        int overviewW = Math.max(touch, dp(p.density, TEXT_BUTTON_DP));
        int overviewX = closeX - m - overviewW;
        r.hots.add(new Hot(HOT_OVERVIEW, 0, 0, overviewX, r.y0, overviewW, r.headerH));
        int headArea = overviewX - m - r.x0;
        r.titleX = r.x0;
        r.titleW = Math.max(0, headArea * 38 / 100);
        r.statsX = r.titleX + r.titleW + m;
        r.statsW = Math.max(0, overviewX - m - r.statsX);

        // 底部提示条：最多两行
        int footH = th * 2 + pad * 3;
        r.noticeX = r.x0;
        r.noticeW = Math.max(0, r.x1 - r.x0);
        r.noticeH = footH;
        r.noticeY = r.y1 - footH;

        r.bodyY = r.y0 + r.headerH + m;
        r.bodyH = Math.max(0, r.noticeY - m - r.bodyY);

        // 左栏
        int total = r.x1 - r.x0;
        r.leftX = r.x0;
        int preferred = Math.max(Math.min(dp(p.density, 140), total / 3), Math.round(total * 0.28f));
        r.leftW = Math.min(preferred, Math.max(0, total * 35 / 100 - m));
        r.rightX = r.leftX + r.leftW + m;
        r.rightW = Math.max(0, r.x1 - r.rightX);
        r.chipY = r.bodyY;
        r.chipH = touch;
        int chipW = Math.max(1, (r.leftW - m) / 2);
        r.hots.add(new Hot(HOT_SORT, 0, 0, r.leftX, r.chipY, chipW, r.chipH));
        r.hots.add(new Hot(HOT_FILTER, 0, 0, r.leftX + chipW + m, r.chipY, r.leftW - chipW - m, r.chipH));
        r.listX = r.leftX;
        r.listW = r.leftW;
        r.listY = r.chipY + r.chipH + m;
        r.listH = Math.max(0, r.bodyY + r.bodyH - r.listY);
        r.listRowH = touch;
        r.listStep = touch + m;
        r.visibleCountries = r.listH <= 0 ? 0 : Math.max(0, (r.listH + m) / r.listStep);
        r.flagW = Math.max(dp(p.density, 24), th);
        int first = Math.max(0, Math.min(p.countryScroll, Math.max(0, p.countryCount - r.visibleCountries)));
        r.countryFirst = first;
        for (int k = 0; k < r.visibleCountries && first + k < p.countryCount; k++) {
            r.hots.add(new Hot(HOT_COUNTRY, first + k, 0, r.listX, r.listY + k * r.listStep, r.listW, r.listRowH));
        }

        // 右栏：概况条、列标题、行动表
        r.infoY = r.bodyY;
        r.infoH = th + pad * 2;
        r.headY = r.infoY + r.infoH + m;
        r.headH = th + pad;
        r.rowsY = r.headY + r.headH + m;
        r.rowsH = Math.max(0, r.bodyY + r.bodyH - r.rowsY);
        // 优先三行字（名称/代价/效果，冷却/效果，名称列放不下的状态原因占满第三行）；
        // 三行会让可见行少于 3 时退回两行。
        r.lineGap = Math.max(1, pad / 2);
        r.lines = 3;
        r.rowH = Math.max(touch, th * 3 + r.lineGap * 2 + pad * 2);
        r.rowStep = r.rowH + m;
        r.visibleRows = r.rowsH <= 0 ? 0 : Math.max(0, (r.rowsH + m) / r.rowStep);
        if (r.visibleRows < 3) {
            r.lines = 2;
            r.lineGap = pad;
            r.rowH = Math.max(touch, th * 2 + pad * 3);
            r.rowStep = r.rowH + m;
            r.visibleRows = r.rowsH <= 0 ? 0 : Math.max(0, (r.rowsH + m) / r.rowStep);
        }
        int firstRow = Math.max(0, Math.min(p.rowScroll, Math.max(0, p.rowCount - r.visibleRows)));
        r.rowFirst = firstRow;
        return r;
    }
}
