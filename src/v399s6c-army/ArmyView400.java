package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/**
 * v400：军队调拨面板的绘制（ArmyDesk 是命令台，不是这个面板）。所有矩形都来自 ArmyLayout400，与触控命中用的是同一份结果；
 * 文字截断、折行沿用 DipView400 的同名方法。绘制只读缓存好的数据：不构造数据、不取省份名、不调用任何游戏规则方法。
 * 师行高度不一：放不进列里的名称、模板与省份、状态整段移到该行下方的详情区，占整行宽度并折行，行被撑高。
 */
final class ArmyView400 {
    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.22f);
    private static final Color HEAD = Hoi4Theme500.BG_HEADER;
    private static final Color CARD = new Color(0.106f, 0.141f, 0.180f, 0.98f);
    private static final Color TRACK = new Color(0.067f, 0.094f, 0.125f, 1.0f);
    private static final Color ROW = new Color(0.137f, 0.180f, 0.224f, 0.98f);
    private static final Color ROW_OFF = new Color(0.102f, 0.133f, 0.169f, 0.98f);
    private static final Color ROW_SEL = new Color(0.208f, 0.263f, 0.322f, 1.0f);
    private static final Color BTN = new Color(0.204f, 0.255f, 0.306f, 1.0f);
    private static final Color BTN_DOWN = new Color(0.275f, 0.337f, 0.396f, 1.0f);
    private static final Color BTN_OFF = new Color(0.125f, 0.161f, 0.196f, 1.0f);
    private static final Color EDGE = new Color(0.337f, 0.396f, 0.455f, 1.0f);
    private static final Color BRASS = new Color(0.722f, 0.604f, 0.384f, 1.0f);
    private static final Color GOLD = new Color(0.902f, 0.773f, 0.471f, 1.0f);
    private static final Color TEXT = new Color(0.945f, 0.933f, 0.902f, 1.0f);
    private static final Color DIM = new Color(0.737f, 0.776f, 0.816f, 1.0f);
    private static final Color GOOD = new Color(0.639f, 0.812f, 0.533f, 1.0f);
    private static final Color BAD = new Color(0.961f, 0.541f, 0.506f, 1.0f);
    private static final Color CLOSE = new Color(0.510f, 0.176f, 0.231f, 1.0f);
    private static final Color CLOSE_DOWN = new Color(0.380f, 0.125f, 0.173f, 1.0f);

    private ArmyView400() {}

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) IndustryUi$StockCard.rect(b, x, y, w, h, c);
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

    private static boolean down(DipLayout400.Hot h) {
        DipLayout400.Hot p = ArmyDesk400.pressed;
        return p != null && h != null && p.id == h.id && p.arg == h.arg && p.arg2 == h.arg2;
    }

    private static Color tone(int tone) {
        return tone == ArmyData400.TONE_GOOD ? GOOD : tone == ArmyData400.TONE_BAD ? BAD
                : tone == ArmyData400.TONE_DIM ? DIM : TEXT;
    }

    static void draw(SpriteBatch b) {
        float saved = b.getPackedColor();
        try {
            ArmyLayout400.Layout l = ArmyDesk400.layout();
            int w = l.x1 - l.x0, h = l.y1 - l.y0;
            Hoi4Drawer500.drawDrawerShell(b, l.x0, l.y0, w, h);
            drawHeader(b, l);
            drawEntries(b, l);
            drawTable(b, l);
            drawFooter(b, l);
            int shadow = Math.min(w - 2, Math.max(1, l.dp8 / 2));
            rect(b, l.x1 - 1 - shadow, l.y0 + 1, shadow, h - 2, SHADOW);
            rect(b, l.x0, l.y0, w, 1, Hoi4Theme500.BORDER_BRASS);
            rect(b, l.x0, l.y1 - 1, w, 1, Hoi4Theme500.BORDER_BRASS);
            rect(b, l.x0, l.y0 + 1, 1, h - 2, Hoi4Theme500.BORDER_BRASS);
            rect(b, l.x1 - 1, l.y0 + 1, 1, h - 2, Hoi4Theme500.BORDER_BRASS);
        } finally {
            b.setPackedColor(saved);
        }
    }

    private static DipLayout400.Hot find(ArmyLayout400.Layout l, int id) {
        for (int i = 0; i < l.hots.size(); i++) {
            DipLayout400.Hot h = l.hots.get(i);
            if (h.id == id) return h;
        }
        return null;
    }

    /**
     * 统计文字按宽度逐段缩短：“政治点”排在最前、最后才会被去掉（任命相关视图里必须看得见），先去掉末尾的“未编”，再去掉“师”；
     * 整段放得下才画，从不把数字截断。
     */
    static String statsFit(String full, int width) {
        if (full == null || width <= 0) return "";
        String[] parts = full.split(" · ");
        for (int to = parts.length; to >= 1; to--) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < to; i++) sb.append(i > 0 ? " · " : "").append(parts[i]);
            if (CFG.frontTextWidth(sb.toString()) <= width) return sb.toString();
        }
        return "";
    }

    private static void drawHeader(SpriteBatch b, ArmyLayout400.Layout l) {
        Hoi4Drawer500.drawDrawerHeader(b, l.x0, l.y0, l.x1 - l.x0, l.headerH);
        rect(b, l.x0, l.y0 + l.headerH - 1, l.x1 - l.x0, 1, Hoi4Theme500.BORDER_BRASS_HI);
        int block = CFG.TEXT_HEIGHT * 2 + l.pad;
        int ty = l.y0 + Math.max(0, (l.headerH - block) / 2);
        int sy = ty + CFG.TEXT_HEIGHT + l.pad;
        text(b, DipView400.fit(ArmyDesk400.TITLE, l.titleW - l.pad), l.titleX + l.pad, ty, l.titleW - l.pad, GOLD, false);
        String stats = statsFit(ArmyDesk400.stats(), l.statsW - l.pad);
        if (!stats.isEmpty()) text(b, stats, l.statsX + l.pad, sy, l.statsW - l.pad, TEXT, false);
        DipLayout400.Hot close = find(l, ArmyLayout400.HOT_CLOSE);
        if (close != null) {
            if (down(close)) frame(b, close.x, close.y, close.w, close.h,
                    Hoi4Theme500.BORDER_BRASS, CLOSE_DOWN);
            Hoi4Drawer500.drawCloseButton(b, close.x + 1, close.y + 1, close.w - 2, close.h - 2);
        }
    }

    private static void entry(SpriteBatch b, ArmyLayout400.Layout l, DipLayout400.Hot h, ArmyData400.Entry e) {
        boolean pick = e.kind == ArmyData400.ENTRY_ARMY || e.kind == ArmyData400.ENTRY_POOL;
        boolean sel = (pick && e.slot == ArmyDesk400.selected) || (e.kind == ArmyData400.ENTRY_NEW && ArmyDesk400.focusNew);
        boolean target = e.kind == ArmyData400.ENTRY_ARMY && e.slot == ArmyDesk400.target
                && ArmyDesk400.selected != e.slot;
        Color edge = sel ? BRASS : target ? GOOD : EDGE;
        boolean group = e.kind == ArmyData400.ENTRY_GROUP;
        Color fill = group ? HEAD : down(h) ? BTN_DOWN : sel ? ROW_SEL : ROW;
        frame(b, h.x, h.y, h.w, h.h, edge, fill);
        if (sel) DipView400.activeAccent(b, h);
        int pad = l.pad;
        int tx = h.x + pad * 2;
        int w = h.w - pad * 4;
        int y1 = h.y + pad;
        int y2 = y1 + CFG.TEXT_HEIGHT + pad;
        String badge = e.badge > 0 && e.kind != ArmyData400.ENTRY_GROUP ? String.valueOf(e.badge) : "";
        int badgeW = badge.isEmpty() ? 0 : Math.min(w / 3, CFG.frontTextWidth(badge));
        int nameW = w - (badgeW > 0 ? badgeW + pad : 0);
        text(b, DipView400.fit(e.line1, nameW), tx, y1, nameW, sel ? GOLD : e.kind == ArmyData400.ENTRY_GROUP ? DIM : TEXT, false);
        if (badgeW > 0) text(b, badge, tx + w - badgeW, y1, badgeW, tone(e.tone == ArmyData400.TONE_BAD ? e.tone : ArmyData400.TONE_GOOD), false);
        text(b, DipView400.fit(e.line2, w), tx, y2, w, e.tone == ArmyData400.TONE_BAD ? BAD : DIM, false);
    }

    private static void drawEntries(SpriteBatch b, ArmyLayout400.Layout l) {
        List<ArmyData400.Entry> list = ArmyDesk400.entries;
        for (DipLayout400.Hot h : l.hots) {
            if (h.id != ArmyLayout400.HOT_ENTRY) continue;
            ArmyData400.Entry e = h.arg == ArmyLayout400.ARG_POOL ? ArmyDesk400.poolEntry
                    : h.arg == ArmyLayout400.ARG_NEW ? ArmyDesk400.newEntry : h.arg >= 0 && h.arg < list.size() ? list.get(h.arg) : null;
            if (e != null) entry(b, l, h, e);
        }
        scrollMark(b, l.leftX + l.leftW - 3, l.listY, l.listH, list.size(), l.visibleEntries, l.entryFirst);
    }

    private static void scrollMark(SpriteBatch b, int x, int y, int h, int total, int visible, int first) {
        if (total <= visible || visible <= 0 || h <= 0) return;
        rect(b, x, y, 3, h, TRACK);
        int th = Math.max(6, h * visible / total);
        int ty = y + (h - th) * first / Math.max(1, total - visible);
        rect(b, x, ty, 3, th, GOLD);
    }

    // ------------------------------------------------------------------ 师行表的列与详情区

    /** 师行表的列位置：对当前全部行测宽（与滚动位置无关，行高因此稳定）。 */
    static final class Cols {
        int ax;
        int aW;
        int c1x;
        int c1W;
        int c2x;
        int c2W;
        int c3x;
        int c3W;
        int edge;
        int detailW;
    }

    static Cols columns(ArmyLayout400.Layout l, List<ArmyData400.Row> rows) {
        Cols c = new Cols();
        int pad = l.pad;
        c.edge = l.rightX + l.rightW - pad * 2 - 3;
        c.ax = l.rightX + pad * 2 + l.boxW + pad * 2;
        int width = Math.max(1, c.edge - c.ax);
        int cap = Math.max(1, width * 22 / 100);
        int n1 = 0;
        int n2 = 0;
        int n3 = 0;
        for (ArmyData400.Row r : rows) {
            n1 = Math.max(n1, CFG.frontTextWidth(r.c1));
            n2 = Math.max(n2, CFG.frontTextWidth(r.c2));
            n3 = Math.max(n3, CFG.frontTextWidth(r.c3));
        }
        c.c1W = Math.min(n1, cap);
        c.c2W = Math.min(n2, cap);
        c.c3W = Math.min(n3, cap);
        c.c3x = c.edge - c.c3W;
        c.c2x = c.c3x - pad - c.c2W;
        c.c1x = c.c2x - pad - c.c1W;
        c.aW = Math.max(1, c.c1x - pad - c.ax);
        c.detailW = Math.max(1, c.edge - c.ax);
        return c;
    }

    static final int KIND_NAME = 0;
    static final int KIND_SUB = 1;
    static final int KIND_STATUS = 2;

    /** 一行下方的详情区：放不进列里的名称、模板与省份、状态、数值，按整行宽度折行。 */
    static final class Detail {
        final List<String> lines = new ArrayList<String>();
        final List<Integer> kinds = new ArrayList<Integer>();
        boolean clipped;
    }

    static boolean statusFits(Cols c, ArmyData400.Row r) {
        return CFG.frontTextWidth(r.status) <= Math.max(1, c.edge - c.c1x);
    }

    static boolean nameFits(Cols c, ArmyData400.Row r) {
        return CFG.frontTextWidth(r.name) <= c.aW;
    }

    static boolean subFits(Cols c, ArmyData400.Row r) {
        return CFG.frontTextWidth(r.sub) <= c.aW;
    }

    static boolean valuesFit(Cols c, ArmyData400.Row r) {
        return CFG.frontTextWidth(r.c1) <= c.c1W && CFG.frontTextWidth(r.c2) <= c.c2W && CFG.frontTextWidth(r.c3) <= c.c3W;
    }

    static Detail detail(ArmyLayout400.Layout l, Cols c, ArmyData400.Row r) {
        Detail d = new Detail();
        List<String> texts = new ArrayList<String>();
        List<Integer> kinds = new ArrayList<Integer>();
        if (!nameFits(c, r)) {
            texts.add(r.name);
            kinds.add(KIND_NAME);
        }
        if (!subFits(c, r)) {
            texts.add(r.sub);
            kinds.add(KIND_SUB);
        }
        if (!valuesFit(c, r)) {
            texts.add(r.c1 + " · " + r.c2 + " · " + r.c3);
            kinds.add(KIND_SUB);
        }
        if (!statusFits(c, r)) {
            texts.add(r.status);
            kinds.add(KIND_STATUS);
        }
        int cap = Math.max(1, (l.rowsH - l.rowH) / Math.max(1, l.th + l.pad));
        for (int k = 0; k < texts.size(); k++) {
            for (String line : DipView400.wrap(texts.get(k), c.detailW, 99)) {
                d.lines.add(line);
                d.kinds.add(kinds.get(k));
            }
        }
        if (d.lines.size() > cap) {
            d.clipped = true;
            while (d.lines.size() > cap) {
                d.lines.remove(d.lines.size() - 1);
                d.kinds.remove(d.kinds.size() - 1);
            }
            int last = d.lines.size() - 1;
            d.lines.set(last, DipView400.fit(d.lines.get(last) + "…", c.detailW));
        }
        return d;
    }

    private static Color kindColor(ArmyData400.Row r, int kind) {
        return kind == KIND_STATUS ? tone(r.tone) : kind == KIND_NAME ? TEXT : DIM;
    }

    private static void drawTable(SpriteBatch b, ArmyLayout400.Layout l) {
        int pad = l.pad;
        List<ArmyData400.Row> rows = ArmyDesk400.rows;
        Cols c = ArmyDesk400.columns();
        int shown = Math.min(l.visibleRows, rows.size() - l.rowFirst);
        for (int k = 0; k < shown; k++) {
            int index = l.rowFirst + k;
            ArmyData400.Row r = rows.get(index);
            int y = ArmyLayout400.rowTop(l, index);
            int h = ArmyLayout400.rowHeight(l, index);
            if (y < 0) continue;
            boolean on = ArmyDesk400.rowOn(r);
            DipLayout400.Hot hot = hotFor(l, index);
            frame(b, l.rightX, y, l.rightW, h, on ? BRASS : EDGE, down(hot) ? BTN_DOWN : on ? ROW_SEL : r.usable ? ROW : ROW_OFF);
            int y1 = y + pad;
            int y2 = y + pad * 2 + CFG.TEXT_HEIGHT;
            if (r.kind != ArmyData400.ROW_NOTE) {
                int bx = l.rightX + pad * 2;
                int by = y + (l.rowH - l.boxW) / 2;
                frame(b, bx, by, l.boxW, l.boxW, EDGE, r.usable ? BTN_OFF : TRACK);
                if (on) rect(b, bx + 4, by + 4, Math.max(1, l.boxW - 8), Math.max(1, l.boxW - 8), GOLD);
            }
            Color main = r.usable ? TEXT : DIM;
            text(b, DipView400.fit(r.name, c.aW), c.ax, y1, c.aW, main, false);
            text(b, DipView400.fit(r.sub, c.aW), c.ax, y2, c.aW, DIM, false);
            text(b, DipView400.fit(r.c1, c.c1W), c.c1x, y1, c.c1W, main, false);
            text(b, DipView400.fit(r.c2, c.c2W), c.c2x, y1, c.c2W, main, false);
            text(b, DipView400.fit(r.c3, c.c3W), c.c3x, y1, c.c3W, main, false);
            if (statusFits(c, r)) text(b, r.status, c.c1x, y2, Math.max(1, c.edge - c.c1x), tone(r.tone), false);
            Detail d = ArmyDesk400.detailOf(index);
            int dy = y + l.rowH;
            if (d != null) {
                for (int i = 0; i < d.lines.size(); i++) {
                    text(b, d.lines.get(i), c.ax, dy, c.detailW, kindColor(r, d.kinds.get(i)), false);
                    dy += CFG.TEXT_HEIGHT + pad;
                }
            }
        }
        scrollMark(b, l.rightX + l.rightW - 3, l.rowsY, l.rowsH, rows.size(), l.visibleRows, l.rowFirst);
        List<ArmyData400.Op> acts = ArmyDesk400.acts;
        List<ArmyData400.Op> ops = ArmyDesk400.ops;
        for (DipLayout400.Hot h : l.hots) {
            if (h.id == ArmyLayout400.HOT_ACT && h.arg < acts.size()) drawButton(b, l, h, acts.get(h.arg));
            else if (h.id == ArmyLayout400.HOT_OP && h.arg < ops.size()) drawButton(b, l, h, ops.get(h.arg));
        }
    }

    private static DipLayout400.Hot hotFor(ArmyLayout400.Layout l, int index) {
        for (DipLayout400.Hot h : l.hots) if (h.id == ArmyLayout400.HOT_ROW && h.arg == index) return h;
        return null;
    }

    private static void drawButton(SpriteBatch b, ArmyLayout400.Layout l, DipLayout400.Hot h, ArmyData400.Op op) {
        boolean sure = ArmyDesk400.confirming(op);
        if (sure || !GameUiPolish399s9.drawHoi4SteelButton(b, h.x, h.y, h.w, h.h, down(h), false, op.enabled)) {
            Color fill = !op.enabled ? BTN_OFF : sure ? (down(h) ? CLOSE_DOWN : CLOSE) : (down(h) ? BTN_DOWN : BTN);
            frame(b, h.x, h.y, h.w, h.h, !op.enabled ? EDGE : sure ? GOLD : BRASS, fill);
        }
        Color c = op.enabled ? TEXT : DIM;
        if (sure) {
            int line1 = h.y + l.pad;
            int line2 = line1 + CFG.TEXT_HEIGHT + l.pad;
            text(b, "再点一次确认", h.x + 2, line1, h.w - 4, TEXT, true);
            text(b, DipView400.fit("· " + sureText(op), h.w - 4), h.x + 2, line2, h.w - 4, GOLD, true);
        } else {
            String label = op.code == ArmyData400.OP_TARGET ? ArmyData400.fitTarget(op.label, h.w - 4) : DipView400.fit(op.label, h.w - 4);
            text(b, label, h.x + 2, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w - 4, c, true);
        }
    }

    /** 确认态按钮第二行：有代价写代价，免费动作写动作短语。 */
    static String sureText(ArmyData400.Op op) {
        return op.cost != null ? op.cost : op.confirm;
    }

    /** “点别处取消”之前的部分：花费和后果（关键数字）排在最前，动作说明在后；整句最多两行，取消提示放最后。 */
    static String confirmCore(ArmyData400.Op op) {
        return "再点一次确认：" + (op.cost != null ? "花费 " + op.cost + "；" : "") + (op.after != null ? op.after + "；" : "")
                + op.confirm;
    }

    /** 底部确认提示：后果在前、动作说明在后，最后是取消提示。 */
    static String confirmSentence(ArmyData400.Op op) {
        return confirmCore(op) + "；点别处取消";
    }

    /** 底部提示条：二次确认提示优先，其次是刚发生的结果，都没有时给当前视图的概况（info，将领视图里含首次聘用扣点的说明）；最多两行。 */
    static String status() {
        String confirm = confirmText();
        if (confirm != null) return confirm;
        String note = ArmyDesk400.liveNotice();
        if (note != null) return note;
        String info = ArmyDesk400.info;
        return info == null ? "" : info;
    }

    private static String confirmText() {
        if (!ArmyDesk400.confirmLive()) return null;
        for (ArmyData400.Op op : ArmyDesk400.acts) if (ArmyDesk400.confirming(op)) return confirmSentence(op);
        for (ArmyData400.Op op : ArmyDesk400.ops) if (ArmyDesk400.confirming(op)) return confirmSentence(op);
        return null;
    }

    private static void drawFooter(SpriteBatch b, ArmyLayout400.Layout l) {
        frame(b, l.noticeX, l.noticeY, l.noticeW, l.noticeH, EDGE, CARD);
        int pad = l.pad;
        int w = l.noticeW - pad * 2;
        List<String> lines = DipView400.wrap(status(), w, DipLayout400.NOTICE_LINES);
        int y = l.noticeY + pad;
        for (String s : lines) {
            text(b, s, l.noticeX + pad, y, w, TEXT, false);
            y += CFG.TEXT_HEIGHT + pad;
        }
    }
}
