package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/**
 * v400：法律与政党面板的绘制。所有矩形都来自 LawLayout400（DipLayout400 的数据类），与触控命中用的是同一份结果；
 * 文字截断、折行和列宽分配沿用 DipView400 的同名方法。每行文字区只让到自己这一行的按钮左缘。
 * 选项行高度不一：状态、代价、冷却、效果放不进列里时，整段移到该行按钮下方的详情区，占整行宽度并折行，行被撑高，
 * 因此窄屏上不会再把原因截成几个字或静默丢掉效果；只有超过选项表高度的极端长文字才会以省略号收尾。
 */
final class LawView400 {
    private static final Color SHADE = new Color(0.063f, 0.078f, 0.098f, 0.985f);
    private static final Color HEAD = new Color(41f / 255f, 52f / 255f, 64f / 255f, 1f);
    private static final Color CARD = new Color(0.106f, 0.141f, 0.180f, 0.98f);
    private static final Color TRACK = new Color(17f / 255f, 24f / 255f, 32f / 255f, 1f);
    private static final Color ROW = new Color(0.137f, 0.180f, 0.224f, 0.98f);
    private static final Color ROW_OFF = new Color(0.102f, 0.133f, 0.169f, 0.98f);
    private static final Color ROW_SEL = new Color(0.208f, 0.263f, 0.322f, 1.0f);
    private static final Color BTN = new Color(0.204f, 0.255f, 0.306f, 1.0f);
    private static final Color BTN_DOWN = new Color(0.275f, 0.337f, 0.396f, 1.0f);
    private static final Color BTN_OFF = new Color(0.125f, 0.161f, 0.196f, 1.0f);
    private static final Color EDGE = new Color(0.337f, 0.396f, 0.455f, 1.0f);
    private static final Color BRASS = new Color(184f / 255f, 154f / 255f, 98f / 255f, 1f);
    private static final Color GOLD = new Color(0.902f, 0.773f, 0.471f, 1.0f);
    private static final Color TEXT = new Color(0.945f, 0.933f, 0.902f, 1.0f);
    private static final Color DIM = new Color(0.737f, 0.776f, 0.816f, 1.0f);
    private static final Color GOOD = new Color(0.639f, 0.812f, 0.533f, 1.0f);
    private static final Color BAD = new Color(0.961f, 0.541f, 0.506f, 1.0f);
    private static final Color CLOSE = new Color(0.510f, 0.176f, 0.231f, 1.0f);
    private static final Color CLOSE_DOWN = new Color(0.380f, 0.125f, 0.173f, 1.0f);
    private static final Color CLOSE_EDGE = new Color(0.792f, 0.471f, 0.502f, 1.0f);

    private LawView400() {}

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color edge, Color fill) {
        rect(b, x, y, w, h, edge);
        rect(b, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        if (w > 0 && s != null && s.length() > 0) UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    private static boolean down(DipLayout400.Hot h) {
        DipLayout400.Hot p = LawDesk400.pressed;
        return p != null && h != null && p.id == h.id && p.arg == h.arg && p.arg2 == h.arg2;
    }

    private static Color tone(int tone) {
        return tone == LawData400.TONE_GOOD ? GOOD : tone == LawData400.TONE_BAD ? BAD
                : tone == LawData400.TONE_DIM ? DIM : TEXT;
    }

    static void draw(SpriteBatch b) {
        float saved = b.getPackedColor();
        try {
            DipLayout400.Layout l = LawDesk400.layout();
            rect(b, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, SHADE);
            drawHeader(b, l);
            drawCategories(b, l);
            drawTable(b, l);
            drawFooter(b, l);
        } finally {
            b.setPackedColor(saved);
        }
    }

    private static DipLayout400.Hot find(DipLayout400.Layout l, int id) {
        for (DipLayout400.Hot h : l.hots) if (h.id == id) return h;
        return null;
    }

    private static void drawHeader(SpriteBatch b, DipLayout400.Layout l) {
        if (!GameUiPolish399s9.drawDeskHeaderPlate(b, 0, l.y0, CFG.GAME_WIDTH, l.headerH)) {
            rect(b, 0, l.y0, CFG.GAME_WIDTH, l.headerH, HEAD);
            rect(b, 0, l.y0 + l.headerH - 1, CFG.GAME_WIDTH, 1, BRASS);
        }
        int ty = l.y0 + (l.headerH - CFG.TEXT_HEIGHT) / 2;
        String title = "法律与政党 · " + Law400.CATEGORY_NAMES[LawDesk400.category];
        text(b, DipView400.fit(title, l.titleW), l.titleX, ty, l.titleW, GOLD, false);
        text(b, DipView400.fit(LawData400.points(LawDesk400.me), l.statsW), l.statsX, ty, l.statsW, TEXT, false);
        DipLayout400.Hot close = find(l, LawLayout400.HOT_CLOSE);
        if (close != null) {
            if (!GameUiPolish399s9.drawHoi4CloseButton(b, close.x, close.y, close.w, close.h, down(close))) {
                frame(b, close.x, close.y, close.w, close.h, CLOSE_EDGE, down(close) ? CLOSE_DOWN : CLOSE);
            }
            text(b, "关闭", close.x + 2, close.y + (close.h - CFG.TEXT_HEIGHT) / 2, close.w - 4, TEXT, true);
        }
    }

    private static void drawCategories(SpriteBatch b, DipLayout400.Layout l) {
        List<LawData400.Cat> list = LawDesk400.cats;
        int pad = l.pad;
        for (int i = 0; i < l.hots.size(); i++) {
            DipLayout400.Hot h = l.hots.get(i);
            if (h.id != LawLayout400.HOT_CATEGORY || h.arg >= list.size()) continue;
            LawData400.Cat c = list.get(h.arg);
            boolean sel = h.arg == LawDesk400.category;
            frame(b, h.x, h.y, h.w, h.h, sel ? BRASS : EDGE, down(h) ? BTN_DOWN : sel ? ROW_SEL : ROW);
            if (sel) DipView400.activeAccent(b, h);
            int tx = h.x + pad * 2;
            int w = h.w - pad * 4;
            int y1 = h.y + pad;
            int y2 = y1 + CFG.TEXT_HEIGHT + pad;
            String badge = c.badge > 0 ? String.valueOf(c.badge) : "";
            int badgeW = badge.isEmpty() ? 0 : Math.min(w / 3, CFG.frontTextWidth(badge));
            int nameW = w - (badgeW > 0 ? badgeW + pad : 0);
            text(b, DipView400.fit(c.name, nameW), tx, y1, nameW, sel ? GOLD : TEXT, false);
            if (badgeW > 0) text(b, badge, tx + w - badgeW, y1, badgeW, GOOD, false);
            text(b, DipView400.fit(c.value, w), tx, y2, w, DIM, false);
        }
    }

    private static void scrollMark(SpriteBatch b, int x, int y, int h, int total, int visible, int first) {
        if (total <= visible || visible <= 0 || h <= 0) return;
        rect(b, x, y, 3, h, TRACK);
        int th = Math.max(6, h * visible / total);
        int ty = y + (h - th) * first / Math.max(1, total - visible);
        rect(b, x, ty, 3, th, GOLD);
    }

    /**
     * 选项表三列的位置：对本类别的全部行测宽（与滚动位置无关，行高因此稳定）。名称列放名称和不长的状态，
     * 代价列放不长的代价与冷却，效果列拿剩下的；放不进列里的状态、代价、冷却和效果整段移到该行下方的详情区。
     */
    static DipView400.Cols columns(DipLayout400.Layout l, List<LawData400.Item> rows) {
        DipView400.Cols c = new DipView400.Cols();
        int pad = l.pad;
        c.tx = l.rightX + pad * 2;
        int minTW = l.rightX + l.rightW - pad * 2 - c.tx;
        for (int i = 0; i < rows.size(); i++) minTW = Math.min(minTW, DipView400.limit(l, i) - c.tx);
        minTW = Math.max(1, minTW);
        c.minTW = minTW;
        int capA = Math.max(1, minTW * 30 / 100);
        int capB = Math.max(1, minTW * 35 / 100);
        int needA = 0;
        int needB = 0;
        for (LawData400.Item it : rows) {
            needA = Math.max(needA, CFG.frontTextWidth(it.name));
            int status = CFG.frontTextWidth(it.status);
            if (status <= capA) needA = Math.max(needA, status);
            int cost = CFG.frontTextWidth(it.cost);
            if (cost <= capB) needB = Math.max(needB, cost);
            int cool = CFG.frontTextWidth(it.cool);
            if (cool <= capB) needB = Math.max(needB, cool);
        }
        int gap = pad;
        int aMin = Math.min(needA, capA);
        c.bW = Math.max(1, Math.min(needB, minTW - gap - aMin));
        c.aW = Math.max(1, Math.min(needA, minTW - gap - c.bW));
        c.bx = c.tx + c.aW + gap;
        c.cx = c.bx + c.bW + gap;
        return c;
    }

    static boolean statusInline(DipView400.Cols c, LawData400.Item it) {
        return CFG.frontTextWidth(it.status) <= c.aW;
    }

    static boolean costInline(DipView400.Cols c, LawData400.Item it) {
        return CFG.frontTextWidth(it.cost) <= c.bW;
    }

    static boolean coolInline(DipView400.Cols c, LawData400.Item it) {
        return CFG.frontTextWidth(it.cool) <= c.bW;
    }

    /** 效果放进右侧效果列：列够宽，且折两行内能写完；否则整段移到行下方。 */
    static boolean effectInline(DipLayout400.Layout l, DipView400.Cols c, int index, LawData400.Item it) {
        if (it.effect == null || it.effect.isEmpty()) return true;
        int ew = DipView400.limit(l, index) - c.cx;
        if (ew < CFG.frontTextWidth("效果")) return false;
        return DipView400.wrap(it.effect, ew, 99).size() <= 2;
    }

    /** 详情区文字的颜色类别。 */
    static final int KIND_STATUS = 0;
    static final int KIND_COST = 1;
    static final int KIND_DIM = 2;

    /** 一行下方的详情区：放不进列里的状态、代价、冷却、效果，按整行宽度折行。 */
    static final class Detail {
        final List<String> lines = new ArrayList<String>();
        final List<Integer> kinds = new ArrayList<Integer>();
        /** 为真表示行数超出可用高度，最后一行以省略号收尾。 */
        boolean clipped;
    }

    static Detail detail(DipLayout400.Layout l, DipView400.Cols c, int index, LawData400.Item it) {
        Detail d = new Detail();
        int dw = l.rightX + l.rightW - l.pad * 2 - c.tx;
        List<String> texts = new ArrayList<String>();
        List<Integer> kinds = new ArrayList<Integer>();
        if (!statusInline(c, it)) {
            texts.add(it.status);
            kinds.add(KIND_STATUS);
        }
        if (!costInline(c, it)) {
            texts.add("代价 " + it.cost);
            kinds.add(KIND_COST);
        }
        if (!coolInline(c, it)) {
            texts.add(it.cool);
            kinds.add(KIND_DIM);
        }
        if (!effectInline(l, c, index, it)) {
            texts.add(it.effect);
            kinds.add(KIND_DIM);
        }
        int cap = Math.max(1, (l.rowsH - l.rowH) / Math.max(1, l.th + l.pad));
        for (int k = 0; k < texts.size(); k++) {
            for (String line : DipView400.wrap(texts.get(k), dw, 99)) {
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
            d.lines.set(last, DipView400.fit(d.lines.get(last) + "…", dw));
        }
        return d;
    }

    private static Color kindColor(LawData400.Item it, int kind) {
        return kind == KIND_STATUS ? tone(it.tone) : kind == KIND_COST ? TEXT : DIM;
    }

    private static void drawTable(SpriteBatch b, DipLayout400.Layout l) {
        int pad = l.pad;
        text(b, DipView400.fit(LawDesk400.info, l.rightW), l.rightX, l.infoY + (l.infoH - CFG.TEXT_HEIGHT) / 2,
                l.rightW, GOLD, false);
        List<LawData400.Item> rows = LawDesk400.rows;
        DipView400.Cols c = LawDesk400.columns();
        int rightEdge = l.rightX + l.rightW - pad * 2;
        rect(b, l.rightX, l.headY, l.rightW, l.headH, HEAD);
        rect(b, l.rightX, l.headY + l.headH - 1, l.rightW, 1, BRASS);
        int hy = l.headY + (l.headH - CFG.TEXT_HEIGHT) / 2;
        text(b, DipView400.fit("选项 · 状态", c.aW), c.tx, hy, c.aW, DIM, false);
        text(b, DipView400.fit("代价 · 冷却", c.bW), c.bx, hy, c.bW, DIM, false);
        text(b, DipView400.fit("效果", rightEdge - c.cx), c.cx, hy, Math.max(0, rightEdge - c.cx), DIM, false);
        int shown = Math.min(l.visibleRows, rows.size() - l.rowFirst);
        for (int k = 0; k < shown; k++) {
            int index = l.rowFirst + k;
            LawData400.Item it = rows.get(index);
            int y = LawLayout400.rowTop(l, index);
            int h = LawLayout400.rowHeight(l, index);
            if (y < 0) continue;
            if (!it.head || !GameUiPolish399s9.drawDeskCardHeaderPlate(b, l.rightX, y, l.rightW, h)) {
                frame(b, l.rightX, y, l.rightW, h, it.head ? BRASS : EDGE,
                        it.head ? HEAD : it.tone == LawData400.TONE_DIM ? ROW_OFF : ROW);
            }
            int y1 = y + pad;
            int y2 = y + pad * 2 + CFG.TEXT_HEIGHT;
            text(b, DipView400.fit(it.name, c.aW), c.tx, y1, c.aW, it.head ? GOLD : TEXT, false);
            if (statusInline(c, it)) text(b, it.status, c.tx, y2, c.aW, tone(it.tone), false);
            if (costInline(c, it)) text(b, it.cost, c.bx, y1, c.bW, TEXT, false);
            if (coolInline(c, it)) text(b, it.cool, c.bx, y2, c.bW, DIM, false);
            // v399s6j：效果是否内联和详情折行取布局缓存（LawDesk400.layout），结果与逐帧现算一致。
            Boolean inline = LawDesk400.effectInlineOf(index);
            if (inline != null ? inline.booleanValue() : effectInline(l, c, index, it)) {
                int ew = DipView400.limit(l, index) - c.cx;
                if (ew >= CFG.frontTextWidth("效果")) {
                    List<String> lines = DipView400.wrap(it.effect, ew, 2);
                    for (int i = 0; i < lines.size(); i++) text(b, lines.get(i), c.cx, i == 0 ? y1 : y2, ew, DIM, false);
                }
            }
            Detail d = LawDesk400.detailOf(index);
            if (d == null) d = detail(l, c, index, it);
            int dw = rightEdge - c.tx;
            int dy = y + l.rowH;
            if (h > l.rowH && !d.lines.isEmpty()) {
                rect(b, l.rightX + 1, dy - 1, l.rightW - 2, 1, EDGE);
                rect(b, l.rightX + 1, dy, l.rightW - 2, h - l.rowH - 1, TRACK);
            }
            for (int i = 0; i < d.lines.size(); i++) {
                text(b, d.lines.get(i), c.tx, dy, dw, kindColor(it, d.kinds.get(i)), false);
                dy += CFG.TEXT_HEIGHT + pad;
            }
        }
        scrollMark(b, l.rightX + l.rightW - 3, l.rowsY, l.rowsH, rows.size(), l.visibleRows, l.rowFirst);
        for (DipLayout400.Hot h : l.hots) {
            if (h.id != LawLayout400.HOT_BUTTON || h.arg >= rows.size()) continue;
            LawData400.Item it = rows.get(h.arg);
            if (h.arg2 >= it.buttons.size()) continue;
            drawButton(b, l, h, it, it.buttons.get(h.arg2));
        }
    }

    private static void drawButton(SpriteBatch b, DipLayout400.Layout l, DipLayout400.Hot h, LawData400.Item it,
                                   LawData400.Btn btn) {
        boolean sure = LawDesk400.confirming(it.key, btn);
        if (sure || !GameUiPolish399s9.drawHoi4SteelButton(b, h.x, h.y, h.w, h.h, down(h), false, btn.enabled)) {
            Color fill = !btn.enabled ? BTN_OFF : sure ? (down(h) ? CLOSE_DOWN : CLOSE) : (down(h) ? BTN_DOWN : BTN);
            frame(b, h.x, h.y, h.w, h.h, !btn.enabled ? EDGE : sure ? GOLD : BRASS, fill);
        }
        Color c = btn.enabled ? TEXT : DIM;
        if (sure) {
            int line1 = h.y + l.pad;
            int line2 = line1 + CFG.TEXT_HEIGHT + l.pad;
            text(b, "再点一次确认", h.x + 2, line1, h.w - 4, TEXT, true);
            text(b, DipView400.fit("· " + sureText(btn), h.w - 4), h.x + 2, line2, h.w - 4, GOLD, true);
        } else {
            text(b, btn.label, h.x + 2, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w - 4, c, true);
        }
    }

    /** 确认态按钮第二行：有代价写代价，免费动作写动作短语。 */
    static String sureText(LawData400.Btn btn) {
        return btn.sure != null ? btn.sure : btn.cost != null ? btn.cost : btn.confirm;
    }

    /** 底部确认提示：动作说明、代价和关键后果分开，免费动作不出现“花费”。 */
    static String confirmSentence(LawData400.Btn btn) {
        return "再点一次确认：" + btn.confirm + (btn.cost != null ? "，花费 " + btn.cost : "")
                + (btn.after != null ? "；" + btn.after : "") + "；点别处取消";
    }

    /** 底部提示条：二次确认提示优先，其次是刚发生的结果，都没有时给本类别的说明；最多两行。 */
    static String status() {
        String confirm = confirmText();
        if (confirm != null) return confirm;
        String note = LawDesk400.liveNotice();
        if (note != null) return note;
        return LawDesk400.hint;
    }

    private static String confirmText() {
        if (!LawDesk400.confirmLive()) return null;
        for (LawData400.Item it : LawDesk400.rows) {
            for (LawData400.Btn btn : it.buttons) {
                if (LawDesk400.confirming(it.key, btn)) return confirmSentence(btn);
            }
        }
        return null;
    }

    private static void drawFooter(SpriteBatch b, DipLayout400.Layout l) {
        frame(b, l.noticeX, l.noticeY, l.noticeW, l.noticeH, EDGE, CARD);
        rect(b, l.noticeX, l.noticeY, l.noticeW, 1, BRASS);
        int pad = l.pad;
        int w = l.noticeW - pad * 2;
        List<String> lines = DipView400.wrap(status(), w, DipLayout400.NOTICE_LINES);
        int step = CFG.TEXT_HEIGHT + pad;
        int textH = lines.size() * step - pad;
        int y = l.noticeY + 1 + (l.noticeH - 1 - textH) / 2;
        for (int i = 0; i < lines.size(); i++) {
            text(b, lines.get(i), l.noticeX + pad, y, w, TEXT, false);
            y += step;
        }
    }
}
