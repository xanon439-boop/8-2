package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/**
 * v400：外交整屏面板的绘制。所有矩形都来自 DipLayout400，与触控命中用的是同一份结果。
 */
final class DipView400 {
    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.22f);
    private static final Color HEAD = Hoi4Theme500.BG_HEADER;
    private static final Color CARD = new Color(0.106f, 0.141f, 0.180f, 0.98f);
    private static final Color TRACK = new Color(17f / 255f, 24f / 255f, 32f / 255f, 1f);
    private static final Color ROW = new Color(0.137f, 0.180f, 0.224f, 0.98f);
    private static final Color ROW_OFF = new Color(0.102f, 0.133f, 0.169f, 0.98f);
    private static final Color ROW_SEL = new Color(0.208f, 0.263f, 0.322f, 1.0f);
    private static final Color BTN = new Color(0.204f, 0.255f, 0.306f, 1.0f);
    private static final Color BTN_DOWN = new Color(0.275f, 0.337f, 0.396f, 1.0f);
    private static final Color BTN_OFF = new Color(0.125f, 0.161f, 0.196f, 1.0f);
    private static final Color EDGE = new Color(0.337f, 0.396f, 0.455f, 1.0f);
    private static final Color BRASS = Hoi4Theme500.BORDER_BRASS_HI;
    private static final Color GOLD = new Color(0.902f, 0.773f, 0.471f, 1.0f);
    private static final Color TEXT = new Color(0.945f, 0.933f, 0.902f, 1.0f);
    private static final Color DIM = new Color(0.737f, 0.776f, 0.816f, 1.0f);
    private static final Color GOOD = new Color(0.639f, 0.812f, 0.533f, 1.0f);
    private static final Color BAD = new Color(0.961f, 0.541f, 0.506f, 1.0f);
    private static final Color CLOSE = new Color(0.510f, 0.176f, 0.231f, 1.0f);
    private static final Color CLOSE_DOWN = new Color(0.380f, 0.125f, 0.173f, 1.0f);

    private DipView400() {}

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    static void activeAccent(SpriteBatch b, DipLayout400.Hot h) {
        rect(b, h.x + 1, h.y, h.w - 2, 2, GOLD);
        rect(b, h.x + 1, h.y + 2, h.w - 2, 1, BRASS);
        rect(b, h.x + 1, h.y + 2, 2, h.h - 3, GOLD);
    }

    private static final Color RIM = new Color(52f / 255f, 67f / 255f, 84f / 255f, 1f);
    private static final Color WELL = new Color(14f / 255f, 20f / 255f, 28f / 255f, 1f);

    static void statTile(SpriteBatch b, DipLayout400.Layout l, String value, int ty) {
        int pad = Math.min(l.pad + 1, l.statsW / 4);
        int width = l.statsW - 2 * pad;
        if (width <= 0) return;
        frame(b, l.statsX, l.y0 + 1, l.statsW, l.headerH - 2, RIM, WELL);
        rect(b, l.statsX + 1, l.y0 + 1, l.statsW - 2, 1, BRASS);
        rect(b, l.statsX + 1, l.y0 + l.headerH - 2, l.statsW - 2, 1, BRASS);
        text(b, fit(value, width), l.statsX + pad, ty, width, TEXT, false);
    }

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color edge, Color fill) {
        if (edge == EDGE && (fill == ROW || fill == CARD)) {
            Hoi4Drawer500.drawDrawerCard(b, x, y, w, h);
            return;
        }
        rect(b, x, y, w, h, edge);
        rect(b, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        if (w > 0 && s != null && s.length() > 0) UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    // v399s6j：fit/wrap 走 Perf400s6j 里的有界 LRU 缓存（键含文本、宽度[、行数]；字体或屏幕尺寸变化时整表清空）。
    // 缓存状态都放在新类里，本类不新增任何字段；算法本身是下面的 fitRaw/wrapRaw，与 v399s6b 逐字相同。
    /** v399s6j：手动清空 fit/wrap 缓存（测试和字体重建用）。 */
    static void clearTextCache() {
        Perf400s6j.clearText();
    }

    /** 放不下时截断并补省略号，不靠压扁字形。 */
    static String fit(String s, int width) {
        return Perf400s6j.fit(s, width);
    }

    /** v399s6j：v399s6b 原 fit 算法，未改动。 */
    static String fitRaw(String s, int width) {
        if (s == null) return "";
        if (width <= 0 || CFG.frontTextWidth(s) <= width) return s;
        int n = s.length();
        while (n > 1 && CFG.frontTextWidth(s.substring(0, n) + "…") > width) n--;
        return s.substring(0, Math.max(1, n)) + "…";
    }

    /** 按宽度折成最多 lines 行，超出的部分截断。 */
    static List<String> wrap(String s, int width, int lines) {
        return Perf400s6j.wrap(s, width, lines);
    }

    /** v399s6j：v399s6b 原 wrap 算法，未改动（内部的 fit 走缓存，结果与原 fit 逐字一致）。 */
    static List<String> wrapRaw(String s, int width, int lines) {
        List<String> out = new ArrayList<String>();
        if (s == null || s.isEmpty() || width <= 0) return out;
        String rest = s;
        while (!rest.isEmpty() && out.size() < lines) {
            if (CFG.frontTextWidth(rest) <= width) {
                out.add(rest);
                rest = "";
                break;
            }
            int n = rest.length();
            while (n > 1 && CFG.frontTextWidth(rest.substring(0, n)) > width) n--;
            if (out.size() == lines - 1) {
                out.add(fit(rest, width));
                rest = "";
                break;
            }
            out.add(rest.substring(0, n));
            rest = rest.substring(n);
        }
        return out;
    }

    private static boolean down(DipLayout400.Hot h) {
        DipLayout400.Hot p = DipDesk400.pressed;
        return p != null && h != null && p.id == h.id && p.arg == h.arg && p.arg2 == h.arg2;
    }

    private static void flag(SpriteBatch b, int civ, int x, int y, int w, int h) {
        Civilization c = CFG.game.getCiv(civ);
        if (c.getFlag_IsNull()) c.loadFlag();
        Image f = c.getFlag();
        if (f == null) return;
        rect(b, x - 1, y - 1, w + 2, h + 2, EDGE);
        b.setColor(Color.WHITE);
        f.draw(b, x, y - f.getHeight(), w, h);
        Pick368.flagFrame372(f, b, x, y - f.getHeight(), w, h);
    }

    private static Color tone(int tone) {
        return tone == DipData400.TONE_GOOD ? GOOD : tone == DipData400.TONE_BAD ? BAD
                : tone == DipData400.TONE_DIM ? DIM : TEXT;
    }

    static void draw(SpriteBatch b) {
        float saved = b.getPackedColor();
        try {
            DipLayout400.Layout l = DipDesk400.layout();
            int w = l.x1 - l.x0, h = l.y1 - l.y0;
            Hoi4Drawer500.drawDrawerShell(b, l.x0, l.y0, w, h);
            drawHeader(b, l);
            drawCountries(b, l);
            drawTable(b, l);
            drawFooter(b, l);
            rect(b, l.x0, l.y0 + l.headerH - 1, w, 1, BRASS);
            int shadow = Math.min(w - 2, Math.max(1, (l.dp8 + 1) / 2));
            rect(b, l.x1 - 1 - shadow, l.y0 + 1, shadow, h - 2, SHADOW);
            Color edge = Hoi4Theme500.BORDER_BRASS;
            rect(b, l.x0, l.y0, w, 1, edge);
            rect(b, l.x0, l.y1 - 1, w, 1, edge);
            rect(b, l.x0, l.y0, 1, h, edge);
            rect(b, l.x1 - 1, l.y0, 1, h, edge);
        } finally {
            b.setPackedColor(saved);
        }
    }

    private static DipLayout400.Hot find(DipLayout400.Layout l, int id) {
        for (DipLayout400.Hot h : l.hots) if (h.id == id) return h;
        return null;
    }

    private static void chip(SpriteBatch b, DipLayout400.Hot h, String label) {
        if (h == null) return;
        frame(b, h.x, h.y, h.w, h.h, EDGE, down(h) ? BTN_DOWN : BTN);
        text(b, label, h.x + 2, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w - 4, TEXT, true);
    }

    private static void drawHeader(SpriteBatch b, DipLayout400.Layout l) {
        Hoi4Drawer500.drawDrawerHeader(b, l.x0, l.y0, l.x1 - l.x0, l.headerH);
        int ty = l.y0 + (l.headerH - CFG.TEXT_HEIGHT) / 2;
        String title = "外交" + (DipDesk400.target > 0 ? " · " + Dip345.name(DipDesk400.target) : "");
        text(b, fit(title, l.titleW), l.titleX, ty, l.titleW, GOLD, false);
        // v399s6j：头部点数串走 DipDesk400 的缓存，不再每帧扫描全世界师团。
        statTile(b, l, Perf400s6j.stats(), ty);
        DipLayout400.Hot close = find(l, DipLayout400.HOT_CLOSE);
        if (close != null) {
            if (down(close)) {
                frame(b, close.x, close.y, close.w, close.h, Hoi4Theme500.BORDER_BRASS, BTN_DOWN);
            }
            Hoi4Drawer500.drawCloseButton(b, close.x + 2, close.y + 2, close.w - 4, close.h - 4);
        }
        DipLayout400.Hot overview = find(l, DipLayout400.HOT_OVERVIEW);
        if (overview != null) {
            if (!GameUiPolish399s9.drawHoi4SteelButton(b, overview.x, overview.y, overview.w, overview.h,
                    down(overview), false, true)) {
                frame(b, overview.x, overview.y, overview.w, overview.h, EDGE, down(overview) ? BTN_DOWN : BTN);
            }
            text(b, "总览 ›", overview.x + 2, overview.y + (overview.h - CFG.TEXT_HEIGHT) / 2, overview.w - 4, TEXT, true);
        }
    }

    private static void drawCountries(SpriteBatch b, DipLayout400.Layout l) {
        chip(b, find(l, DipLayout400.HOT_SORT), "排序：" + DipData400.SORT_NAMES[DipDesk400.sortMode]);
        chip(b, find(l, DipLayout400.HOT_FILTER), "显示：" + DipData400.FILTER_NAMES[DipDesk400.filterMode]);
        List<DipData400.Country> list = DipDesk400.countries;
        if (list.isEmpty()) {
            text(b, "没有符合条件的国家", l.listX, l.listY + l.pad, l.listW, DIM, false);
        }
        int pad = l.pad;
        for (DipLayout400.Hot h : l.hots) {
            if (h.id != DipLayout400.HOT_COUNTRY || h.arg >= list.size()) continue;
            DipData400.Country c = list.get(h.arg);
            boolean sel = c.civ == DipDesk400.target;
            frame(b, h.x, h.y, h.w, h.h, sel ? GOLD : EDGE, down(h) ? BTN_DOWN : sel ? ROW_SEL : ROW);
            if (sel) activeAccent(b, h);
            int fh = Math.max(8, h.h - pad * 4);
            int fw = Math.max(l.flagW, fh * 3 / 2);
            flag(b, c.civ, h.x + pad * 2, h.y + (h.h - fh) / 2, fw, fh);
            int tx = h.x + pad * 3 + fw;
            String rel = DipData400.signed(c.relation);
            int relW = Math.min(h.w / 3, CFG.frontTextWidth(rel));
            int nameW = h.x + h.w - pad - relW - pad - tx;
            int ty = h.y + (h.h - CFG.TEXT_HEIGHT) / 2;
            int relX = h.x + h.w - pad - relW;
            rect(b, relX - pad / 2, h.y + pad, relW + pad, h.h - pad * 2, TRACK);
            text(b, fit(c.name, nameW), tx, ty, nameW, sel ? GOLD : TEXT, false);
            text(b, rel, relX, ty, relW,
                    c.war ? BAD : c.relation >= 50 ? GOOD : c.relation <= -30 ? BAD : DIM, false);
        }
        scrollMark(b, l.listX + l.listW - 3, l.listY, l.listH, DipDesk400.countries.size(), l.visibleCountries,
                l.countryFirst);
    }

    private static void scrollMark(SpriteBatch b, int x, int y, int h, int total, int visible, int first) {
        if (total <= visible || visible <= 0 || h <= 0) return;
        rect(b, x, y, 3, h, TRACK);
        int th = Math.max(6, h * visible / total);
        int ty = y + (h - th) * first / Math.max(1, total - visible);
        rect(b, x, ty, 3, th, GOLD);
    }

    /** Stable column positions independent of the visible rows. */
    static final class Cols {
        int tx;
        int aW;
        int bx;
        int bW;
        int cx;
        int minTW;
    }

    /** 数据行 index 的文字区右界：自己的按钮左缘，没有按钮的行让出滚动条。 */
    static int limit(DipLayout400.Layout l, int index) {
        return Math.min(l.textRight(index), l.rightX + l.rightW - l.pad * 2);
    }

    static Cols columns(DipLayout400.Layout l, List<DipData400.Item> rows) {
        // Reserve the widest button group across the list, including offscreen rows.
        float density = CFG.DENSITY * MenuSurface.tradeScale400();
        int reserve = 2 * l.pad;
        for (int i = 0; i < rows.size(); i++) {
            DipData400.Item item = rows.get(i);
            int width = 0;
            for (int k = 0; k < item.buttons.size(); k++) {
                DipData400.Btn btn = item.buttons.get(k);
                if (DipDesk400.buttonVisible(btn)) width += DipLayout400.dp(density, btn.widthDp()) + l.dp8;
            }
            reserve = Math.max(reserve, width);
        }
        return tableColumns(l, l.rightW - 2 * l.pad - reserve);
    }

    static Cols tableColumns(DipLayout400.Layout l, int width) {
        Cols c = new Cols();
        c.tx = l.rightX + 2 * l.pad;
        c.minTW = Math.max(0, width);
        int gap = Math.min(l.pad, c.minTW / 6);
        int usable = c.minTW - 2 * gap;
        c.aW = Math.min(usable, Math.max(1, usable * 40 / 100));
        c.bW = Math.min(usable - c.aW, Math.max(1, usable * 30 / 100));
        c.bx = c.tx + c.aW + gap;
        c.cx = c.bx + c.bW + gap;
        return c;
    }

    private static void drawTable(SpriteBatch b, DipLayout400.Layout l) {
        int pad = l.pad;
        rect(b, l.rightX, l.infoY, l.rightW, l.infoH, TRACK);
        text(b, fit(DipDesk400.target > 0 ? Perf400s6j.info() : "", l.rightW),
                l.rightX, l.infoY + (l.infoH - CFG.TEXT_HEIGHT) / 2, l.rightW, GOLD, false);
        List<DipData400.Item> rows = DipDesk400.rows;
        // v399s6j：三列宽度随布局缓存（布局、行表不变时复用），不再每帧对可见行逐个测宽。
        Cols c = Perf400s6j.dipColumns(l, rows);
        int rightEdge = l.rightX + l.rightW - pad * 2;
        frame(b, l.rightX, l.headY, l.rightW, l.headH, EDGE, HEAD);
        rect(b, l.rightX, l.headY + l.headH - 1, l.rightW, 1, BRASS);
        int hy = l.headY + (l.headH - CFG.TEXT_HEIGHT) / 2;
        text(b, fit("行动 · 状态", c.aW), c.tx, hy, c.aW, GOLD, false);
        text(b, fit("代价 · 冷却", c.bW), c.bx, hy, c.bW, GOLD, false);
        text(b, fit("效果", rightEdge - c.cx), c.cx, hy, Math.max(0, rightEdge - c.cx), GOLD, false);
        int shown = Math.min(l.visibleRows, rows.size() - l.rowFirst);
        int minEffect = CFG.frontTextWidth("效果");
        for (int k = 0; k < shown; k++) {
            int index = l.rowFirst + k;
            DipData400.Item it = rows.get(index);
            int y = l.rowY(k);
            frame(b, l.rightX, y, l.rightW, l.rowH, it.head ? BRASS : EDGE,
                    it.head ? HEAD : it.tone == DipData400.TONE_DIM ? ROW_OFF : ROW);
            if (it.head) rect(b, l.rightX + 1, y + l.rowH - 1, l.rightW - 2, 1, BRASS);
            int y1 = y + pad;
            int y2 = y1 + CFG.TEXT_HEIGHT + l.lineGap;
            int y3 = y2 + CFG.TEXT_HEIGHT + l.lineGap;
            int fullW = limit(l, index) - c.tx;
            text(b, fit(it.name, c.aW), c.tx, y1, c.aW, it.head ? GOLD : TEXT, false);
            // 状态原因在名称列放不下时，改到第三行占满整行文字区，不再截成半句。
            boolean wide = l.lines >= 3 && it.status != null && CFG.frontTextWidth(it.status) > c.aW;
            if (wide) text(b, fit(it.status, fullW), c.tx, y3, fullW, tone(it.tone), false);
            else text(b, fit(it.status, c.aW), c.tx, y2, c.aW, tone(it.tone), false);
            text(b, fit(it.cost, c.bW), c.bx, y1, c.bW, it.head ? GOLD : TEXT, false);
            text(b, fit(it.cool, c.bW), c.bx, y2, c.bW, DIM, false);
            int ew = limit(l, index) - c.cx;
            if (ew < minEffect) continue;
            List<String> lines = wrap(it.effect, ew, wide || l.lines < 3 ? 2 : 3);
            for (int i = 0; i < lines.size(); i++) text(b, lines.get(i), c.cx, i == 0 ? y1 : i == 1 ? y2 : y3, ew, DIM, false);
        }
        scrollMark(b, l.rightX + l.rightW - 3, l.rowsY, l.rowsH, rows.size(), l.visibleRows, l.rowFirst);
        for (DipLayout400.Hot h : l.hots) {
            if (h.id != DipLayout400.HOT_BUTTON || h.arg >= rows.size()) continue;
            DipData400.Item it = rows.get(h.arg);
            DipData400.Btn btn = DipDesk400.visibleButton(it, h.arg2);
            if (btn != null) drawButton(b, l, h, it, btn);
        }
    }

    private static void drawButton(SpriteBatch b, DipLayout400.Layout l, DipLayout400.Hot h, DipData400.Item it,
                                   DipData400.Btn btn) {
        boolean sure = DipDesk400.confirming(it.key, btn);
        if (sure || !GameUiPolish399s9.drawHoi4SteelButton(b, h.x, h.y, h.w, h.h, down(h), false, btn.enabled)) {
            Color fill = !btn.enabled ? BTN_OFF : sure ? (down(h) ? CLOSE_DOWN : CLOSE) : (down(h) ? BTN_DOWN : BTN);
            frame(b, h.x, h.y, h.w, h.h, !btn.enabled ? EDGE : sure ? GOLD : BRASS, fill);
        }
        Color c = btn.enabled ? TEXT : DIM;
        if (sure) {
            int line1 = h.y + l.pad;
            int line2 = line1 + CFG.TEXT_HEIGHT + l.pad;
            text(b, "再点一次确认", h.x + 2, line1, h.w - 4, TEXT, true);
            text(b, fit("· " + sureText(btn), h.w - 4), h.x + 2, line2, h.w - 4, GOLD, true);
        } else {
            text(b, btn.label, h.x + 2, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w - 4, c, true);
        }
    }

    /** 确认态按钮第二行：有代价写代价，免费动作写动作短语。 */
    static String sureText(DipData400.Btn btn) {
        return btn.sure != null ? btn.sure : btn.cost != null ? btn.cost : btn.confirm;
    }

    /** 底部确认提示：动作说明和代价分开，免费动作不出现“花费”。 */
    static String confirmSentence(DipData400.Btn btn) {
        return "再点一次确认：" + btn.confirm + (btn.cost != null ? "，花费 " + btn.cost : "") + "；点别处取消";
    }

    /** 底部提示条：二次确认提示优先，其次是刚发生的结果，都没有时给操作说明；最多两行。 */
    static String status() {
        String confirm = confirmText();
        if (confirm != null) return confirm;
        String note = DipDesk400.liveNotice();
        if (note != null) return note;
        return "点左边国家，右边每行就是一个外交行动；花点数的行动要连点两次确认，点别处取消。";
    }

    private static String confirmText() {
        if (!DipDesk400.confirmLive()) return null;
        for (DipData400.Item it : DipDesk400.rows) {
            for (DipData400.Btn btn : it.buttons) {
                if (DipDesk400.buttonVisible(btn) && DipDesk400.confirming(it.key, btn)) {
                    return confirmSentence(btn);
                }
            }
        }
        return null;
    }

    private static void drawFooter(SpriteBatch b, DipLayout400.Layout l) {
        frame(b, l.noticeX, l.noticeY, l.noticeW, l.noticeH, EDGE, CARD);
        rect(b, l.noticeX, l.noticeY, l.noticeW, 1, BRASS);
        int pad = l.pad;
        int w = l.noticeW - pad * 2;
        String message = status();
        Color color = message == DipDesk400.notice ? TEXT : DipDesk400.confirmLive() ? GOLD : DIM;
        List<String> lines = wrap(message, w, DipLayout400.NOTICE_LINES);
        int step = CFG.TEXT_HEIGHT + pad;
        int textH = lines.size() * step - pad;
        int y = l.noticeY + 1 + (l.noticeH - 1 - textH) / 2;
        for (int i = 0; i < lines.size(); i++) {
            text(b, lines.get(i), l.noticeX + pad, y, w, color, false);
            y += step;
        }
    }
}
