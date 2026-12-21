package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：政治、建设、海军三页“看板”整屏面板的版式。纯计算：只依赖屏幕参数、字高和量字宽的回调，
 * 不读游戏状态，绘制和触控命中用同一份结果。
 *
 * 顶栏：左边三页的页签（政治、建设、海军），中间一行概况，右边“关闭”；
 * 正文：卡片按列排布（两列时按顺序成对等高，三列时放进当前最短的一列），整体上下拖动滚动；
 * 底栏：提示或操作结果。可点的东西（页签、关闭、卡片标题右侧按钮、可点的行）都至少 48 dp 见方，间距 8 dp，全部留在安全区内。
 */
final class BoardLayout400 {
    private static final int[] DRAWER = new int[4];
    static final int HOT_CLOSE = 1;
    static final int HOT_TAB = 2;
    static final int HOT_CARD = 3;
    static final int HOT_LINE = 4;
    static final int HOT_QUICK = 5;
    static final String[] QUICK_LABELS = {"国策", "科研", "外交", "贸易", "生产", "陆军"};
    private static final int[] QUICK_ACTIONS = {BoardData400.ACT_FOCUS, BoardData400.ACT_TECH,
            BoardData400.ACT_DIP, BoardData400.ACT_TRADE, BoardData400.ACT_PRODUCTION, BoardData400.ACT_ARMY};

    static final int TONE_TEXT = 0;
    static final int TONE_DIM = 1;
    static final int TONE_GOOD = 2;
    static final int TONE_BAD = 3;
    static final int TONE_GOLD = 4;

    static final int TOUCH_DP = 48;
    static final int GAP_DP = 8;
    /** 一张卡片的最小宽度；正文连一列都放不下就不开面板，回落旧菜单。 */
    static final int CARD_MIN_DP = 260;
    static final int CARD_PREFER_DP = 340;
    static final int MAX_COLUMNS = 3;
    static final String[] TABS = {"政治", "建设", "海军"};

    private BoardLayout400() {}

    /** 量字宽（游戏里是 CFG.frontTextWidth，测试里是假实现）。 */
    interface Measure {
        int width(String s);
    }

    /** 卡片里的一行：左标签、右数值，可选进度条（0～1，负数表示没有）、折行说明，可点时 action ≥ 0。 */
    static final class Line {
        String label = "";
        String value = "";
        int tone = TONE_TEXT;
        float bar = -1f;
        int barTone = TONE_GOLD;
        /** 分段条：各段占比（和不超过 1），与 segTones 一一对应；非空时代替单色进度条。 */
        float[] segs;
        int[] segTones;
        String detail;
        int action = -1;

        Line() {}

        Line(String label, String value) {
            this.label = label == null ? "" : label;
            this.value = value == null ? "" : value;
        }

        Line tone(int t) {
            tone = t;
            return this;
        }

        Line bar(float f, int t) {
            bar = f < 0f ? -1f : f > 1f ? 1f : f;
            barTone = t;
            return this;
        }

        Line detail(String d) {
            detail = d;
            return this;
        }

        Line action(int a) {
            action = a;
            return this;
        }
    }

    static final class Card {
        String title = "";
        String button;
        int action = -1;
        final List<Line> lines = new ArrayList<Line>();

        Card(String title) {
            this.title = title == null ? "" : title;
        }

        Card button(String label, int a) {
            button = label;
            action = a;
            return this;
        }

        Line add(String label, String value) {
            Line l = new Line(label, value);
            lines.add(l);
            return l;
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
        int page;
        int scroll;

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
            p.page = page;
            p.scroll = scroll;
            return p;
        }
    }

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

    /** 一行在卡片里的位置（相对正文顶端、未减滚动量），以及折好的说明行。 */
    static final class PlacedLine {
        int y;
        int h;
        int textY;
        int barY;
        int barH;
        int detailY;
        final List<String> detail = new ArrayList<String>();
        String label = "";
        String value = "";
        int valueW;
    }

    static final class PlacedCard {
        int x;
        int y;
        int w;
        int h;
        int headH;
        int buttonX;
        int buttonW;
        String title = "";
        String button = "";
        final List<PlacedLine> lines = new ArrayList<PlacedLine>();
    }

    static final class Layout {
        int x0;
        int y0;
        int x1;
        int y1;
        int pad;
        int gap;
        int touch;
        int th;
        int headerH;
        int tabAccentH;
        int tabX;
        int tabW;
        int tabH;
        int statsX;
        int statsW;
        int bodyX;
        int bodyY;
        int bodyW;
        int bodyH;
        int footY;
        int footH;
        int quickCount;
        int noticeX;
        int noticeW;
        int columns;
        int columnW;
        int contentH;
        int maxScroll;
        int scroll;
        final List<PlacedCard> cards = new ArrayList<PlacedCard>();
        final List<Hot> hots = new ArrayList<Hot>();

        Hot hit(int x, int y) {
            for (int i = hots.size() - 1; i >= 0; i--) {
                Hot h = hots.get(i);
                if (h.contains(x, y)) return h;
            }
            return null;
        }

        boolean inBody(int x, int y) {
            return x >= bodyX && x < bodyX + bodyW && y >= bodyY && y < bodyY + bodyH;
        }
    }

    static int dp(float density, int value) {
        return Math.round(value * Math.max(1f, density));
    }

    /** 屏幕能不能放下面板：正文至少一列卡片宽、能露出三行可点行的高度。 */
    static boolean usable(Params p) {
        return usable(p, estimate(p));
    }

    static boolean usable(Params p, Measure m) {
        Layout l = frame(p, m);
        int pad = Math.max(2, p.padding);
        int th = Math.max(8, p.textHeight);
        int minStatsW = Math.max(dp(p.density, 40), th * 2 + pad * 2);
        int minStatsTextW = Math.max(dp(p.density, 32), th * 2);
        return l.bodyW >= dp(p.density, CARD_MIN_DP) && l.bodyH >= minBodyHeight(l)
                && l.statsW >= minStatsW && l.statsW - l.pad * 2 >= minStatsTextW;
    }

    private static Measure estimate(Params p) {
        final int glyphWidth = Math.max(dp(p.density, 24), Math.max(8, p.textHeight) * 2);
        return new Measure() {
            public int width(String s) {
                return s.length() * glyphWidth;
            }
        };
    }

    private static int minBodyHeight(Layout l) {
        return (l.th + l.pad) * 3;
    }

    /** 只算顶栏、正文、底栏的框架（不排卡片）。 */
    static Layout frame(Params p) {
        return frame(p, estimate(p));
    }

    private static Layout frame(Params p, Measure m) {
        Layout l = new Layout();
        l.pad = Math.max(2, Math.max(p.padding, dp(p.density, 4)));
        l.gap = dp(p.density, GAP_DP);
        l.touch = dp(p.density, TOUCH_DP);
        l.th = Math.max(1, p.textHeight);
        Hoi4Drawer500.computeFromHud(p.width, p.height, p.left, p.top, p.right, p.bottom, p.density, DRAWER);
        l.x0 = DRAWER[0];
        l.y0 = DRAWER[1];
        l.x1 = l.x0 + DRAWER[2];
        l.y1 = l.y0 + DRAWER[3];
        l.headerH = Math.max(l.touch, l.th + l.pad * 2);
        l.tabH = l.headerH;
        l.tabAccentH = dp(p.density, 2);
        int closeW = Math.max(l.touch * 3 / 2, l.th * 3);
        l.tabW = Math.max(l.touch * 3 / 2, l.th * 2 + l.pad * 4);
        int drawerW = l.x1 - l.x0;
        int statsMin = Math.max(dp(p.density, 40), Math.max(dp(p.density, 32), l.th * 2) + l.pad * 2);
        int buttonsW = Math.max(0, drawerW - statsMin - (TABS.length + 1) * l.gap);
        if (l.tabW * TABS.length + closeW > buttonsW) {
            closeW = Math.min(closeW, buttonsW / (TABS.length + 1));
            l.tabW = Math.min(l.tabW, (buttonsW - closeW) / TABS.length);
        }
        l.tabX = l.x0;
        l.statsX = l.tabX + (l.tabW + l.gap) * TABS.length;
        l.statsW = l.x1 - closeW - l.gap - l.statsX;
        l.hots.add(new Hot(HOT_CLOSE, 0, 0, l.x1 - closeW, l.y0, closeW, l.headerH));
        for (int i = 0; i < TABS.length; i++) {
            l.hots.add(new Hot(HOT_TAB, i, 0, l.tabX + i * (l.tabW + l.gap), l.y0, l.tabW, l.tabH));
        }
        l.bodyX = l.x0;
        l.bodyY = l.y0 + l.headerH + l.gap;
        l.bodyW = l.x1 - l.x0;
        sizeFooter(p, l, m);
        return l;
    }

    private static void sizeFooter(Params p, Layout l, Measure m) {
        int footInset = Math.max(2, l.pad);
        int quickBtnH = Math.max(l.touch, l.th + l.pad * 2);
        int quickFootH = quickBtnH + footInset * 2;
        int[] widths = new int[QUICK_LABELS.length];
        if (l.y1 - quickFootH - l.gap - l.bodyY >= minBodyHeight(l)) {
            int available = l.bodyW - footInset * 2 - dp(p.density, 160) - l.pad * 4;
            int used = 0;
            for (int i = 0; i < widths.length; i++) {
                widths[i] = Math.max(l.touch, m.width(QUICK_LABELS[i]) + l.pad * 4);
                used += widths[i] + l.gap;
                if (used > available) break;
                if ((i + 1) % 2 == 0) l.quickCount = i + 1;
            }
        }
        l.footH = l.quickCount > 0 ? quickFootH : Math.max(dp(p.density, 28), l.th + l.pad * 2);
        l.footY = l.y1 - l.footH;
        l.bodyH = Math.max(0, l.footY - l.gap - l.bodyY);
        int inset = l.quickCount > 0 ? footInset : 0;
        int qx = l.x0 + inset;
        int qy = l.footY + inset;
        for (int i = 0; i < l.quickCount; i++) {
            l.hots.add(new Hot(HOT_QUICK, QUICK_ACTIONS[i], i, qx, qy, widths[i], quickBtnH));
            qx += widths[i] + l.gap;
        }
        l.noticeX = qx;
        l.noticeW = l.x1 - inset - l.noticeX;
    }

    /** 完整版式：排卡片、折说明、生成命中区；滚动量夹在 [0, maxScroll]。 */
    static Layout compute(Params p, List<Card> cards, Measure m) {
        Layout l = frame(p, m);
        int minW = dp(p.density, CARD_MIN_DP);
        int prefer = dp(p.density, CARD_PREFER_DP);
        int cols = Math.max(1, Math.min(MAX_COLUMNS, (l.bodyW + l.gap) / (prefer + l.gap)));
        while (cols > 1 && (l.bodyW - l.gap * (cols - 1)) / cols < minW) cols--;
        l.columns = cols;
        l.columnW = (l.bodyW - l.gap * (cols - 1)) / cols;
        int barH = dp(p.density, 8);
        int content = 0;
        if (cols == 2) {
            int rightX = l.bodyX + l.columnW + l.gap;
            int rowY = 0;
            for (int i = 0; i < cards.size(); i += 2) {
                PlacedCard left = place(l, cards.get(i), l.bodyX, rowY, l.columnW, barH, m);
                l.cards.add(left);
                if (i + 1 < cards.size()) {
                    PlacedCard right = place(l, cards.get(i + 1), rightX, rowY, l.columnW, barH, m);
                    int rowH = Math.max(left.h, right.h);
                    left.h = rowH;
                    right.h = rowH;
                    l.cards.add(right);
                }
                rowY += left.h + l.gap;
            }
            content = rowY;
        } else {
            int[] colH = new int[cols];
            for (int i = 0; i < cards.size(); i++) {
                int c = 0;
                for (int k = 1; k < cols; k++) if (colH[k] < colH[c]) c = k;
                PlacedCard pc = place(l, cards.get(i), l.bodyX + c * (l.columnW + l.gap), colH[c], l.columnW, barH, m);
                l.cards.add(pc);
                colH[c] += pc.h + l.gap;
            }
            for (int h : colH) content = Math.max(content, h);
        }
        l.contentH = Math.max(0, content - l.gap);
        l.maxScroll = Math.max(0, l.contentH - l.bodyH);
        l.scroll = Math.max(0, Math.min(p.scroll, l.maxScroll));
        // 命中区：只登记按钮和可点行在正文中露出且达到最小高度的部分。
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            PlacedCard pc = l.cards.get(i);
            int cy = l.bodyY + pc.y - l.scroll;
            if (card.button != null && card.action >= 0 && pc.buttonW > 0) {
                addIfVisible(l, new Hot(HOT_CARD, i, -1, pc.buttonX, cy, pc.buttonW, pc.headH));
            }
            for (int k = 0; k < card.lines.size(); k++) {
                Line line = card.lines.get(k);
                if (line.action < 0) continue;
                PlacedLine pl = pc.lines.get(k);
                addIfVisible(l, new Hot(HOT_LINE, i, k, pc.x, cy + pl.y, pc.w, pl.h));
            }
        }
        return l;
    }

    private static void addIfVisible(Layout l, Hot h) {
        int visTop = Math.max(h.y, l.bodyY);
        int visBot = Math.min(h.y + h.h, l.bodyY + l.bodyH);
        if (visBot - visTop >= Math.min(h.h, Touch399s6b.dp(24))) {
            l.hots.add(new Hot(h.id, h.arg, h.arg2, h.x, visTop, h.w, visBot - visTop));
        }
    }

    private static PlacedCard place(Layout l, Card card, int x, int y, int w, int barH, Measure m) {
        PlacedCard pc = new PlacedCard();
        pc.x = x;
        pc.y = y;
        pc.w = w;
        int inner = w - l.pad * 4;
        pc.headH = card.button != null && card.action >= 0 ? Math.max(l.touch, l.th + l.pad * 2) : l.th + l.pad * 2;
        if (card.button != null && card.action >= 0) {
            pc.buttonW = Math.min(inner / 2, Math.max(l.touch * 3 / 2, m.width(card.button) + l.pad * 4));
            pc.buttonX = x + w - pc.buttonW;
            pc.button = fit(card.button, pc.buttonW - l.pad * 2, m);
        }
        int titleW = (pc.buttonW > 0 ? pc.buttonX - l.pad : x + w - l.pad * 2) - (x + l.pad * 2);
        pc.title = fit(card.title, titleW, m);
        int cy = pc.headH + l.gap;
        for (Line line : card.lines) {
            PlacedLine pl = new PlacedLine();
            pl.y = cy;
            int textH = l.th + l.pad * 2;
            pl.textY = l.pad;
            int arrow = line.action >= 0 ? m.width(" ›") : 0;
            int valueRoom = Math.max(0, inner - arrow);
            pl.valueW = Math.min(m.width(line.value), valueRoom * 3 / 5);
            pl.value = fit(line.value, pl.valueW, m);
            int labelW = Math.max(0, valueRoom - pl.valueW - (pl.valueW > 0 ? l.pad * 2 : 0));
            pl.label = fit(line.label, labelW, m);
            int h = textH;
            boolean hasBar = line.bar >= 0f || (line.segs != null && line.segs.length > 0);
            if (hasBar) {
                pl.barH = barH;
                pl.barY = h;
                h += pl.barH + l.pad;
            }
            if (line.detail != null && !line.detail.isEmpty()) {
                pl.detail.addAll(wrap(line.detail, inner, m));
                pl.detailY = h;
                h += pl.detail.size() * (l.th + l.pad / 2) + l.pad / 2;
            }
            if (line.action >= 0) {
                int extra = Math.max(0, l.touch - h);
                pl.textY += extra / 2;
                pl.barY += extra / 2;
                pl.detailY += extra / 2;
                h = Math.max(h, l.touch);
            }
            pl.h = h;
            pc.lines.add(pl);
            cy += h + (line.action >= 0 ? l.gap : 0);
        }
        pc.h = cy + l.pad;
        return pc;
    }

    /** 放不下时截断并补省略号。 */
    static String fit(String s, int width, Measure m) {
        if (s == null) return "";
        if (width <= 0) return "";
        if (m.width(s) <= width) return s;
        int n = s.length();
        while (n > 1 && m.width(s.substring(0, n) + "…") > width) n--;
        if (m.width(s.substring(0, n) + "…") > width) {
            return m.width("…") <= width ? "…" : "";
        }
        return s.substring(0, n) + "…";
    }

    /** 按宽度逐字折行，不截断（说明有多长就折多少行）。 */
    static List<String> wrap(String s, int width, Measure m) {
        List<String> out = new ArrayList<String>();
        if (s == null || s.isEmpty() || width <= 0) return out;
        for (String para : s.split("\n")) {
            String rest = para;
            if (rest.isEmpty()) continue;
            while (!rest.isEmpty()) {
                if (m.width(rest) <= width) {
                    out.add(rest);
                    break;
                }
                int n = rest.length();
                while (n > 1 && m.width(rest.substring(0, n)) > width) n--;
                out.add(rest.substring(0, n));
                rest = rest.substring(n);
            }
        }
        return out;
    }
}
