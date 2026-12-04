package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

/**
 * v400：法律与政党面板的绘制。所有矩形都来自 LawLayout400（DipLayout400 的数据类），与触控命中用的是同一份结果；
 * 文字截断、折行和列宽分配沿用 DipView400 的同名方法。每行文字区只让到自己这一行的按钮左缘。
 */
final class LawView400 {
    private static final Color SHADE = new Color(0.03f, 0.04f, 0.035f, 0.985f);
    private static final Color EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color HEAD = new Color(0.20f, 0.18f, 0.11f, 0.98f);
    private static final Color ROW = new Color(0.13f, 0.14f, 0.12f, 0.98f);
    private static final Color ROW_SEL = new Color(0.20f, 0.27f, 0.15f, 0.98f);
    private static final Color BTN = new Color(0.22f, 0.20f, 0.15f, 1f);
    private static final Color BTN_SURE = new Color(0.46f, 0.34f, 0.10f, 1f);
    private static final Color BTN_DOWN = new Color(0.36f, 0.30f, 0.14f, 1f);
    private static final Color BTN_OFF = new Color(0.12f, 0.12f, 0.11f, 1f);
    private static final Color TEXT = new Color(0.92f, 0.90f, 0.84f, 1f);
    private static final Color DIM = new Color(0.62f, 0.60f, 0.54f, 1f);
    private static final Color GOLD = new Color(0.95f, 0.80f, 0.42f, 1f);
    private static final Color GOOD = new Color(0.50f, 0.76f, 0.36f, 1f);
    private static final Color BAD = new Color(0.86f, 0.34f, 0.26f, 1f);
    private static final Color TRACK = new Color(0.25f, 0.25f, 0.22f, 1f);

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
        DipLayout400.Layout l = LawDesk400.layout();
        rect(b, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, SHADE);
        drawHeader(b, l);
        drawCategories(b, l);
        drawTable(b, l);
        drawFooter(b, l);
        b.setColor(Color.WHITE);
    }

    private static DipLayout400.Hot find(DipLayout400.Layout l, int id) {
        for (DipLayout400.Hot h : l.hots) if (h.id == id) return h;
        return null;
    }

    private static void drawHeader(SpriteBatch b, DipLayout400.Layout l) {
        int ty = l.y0 + (l.headerH - CFG.TEXT_HEIGHT) / 2;
        String title = "法律与政党 · " + Law400.CATEGORY_NAMES[LawDesk400.category];
        text(b, DipView400.fit(title, l.titleW), l.titleX, ty, l.titleW, GOLD, false);
        text(b, DipView400.fit(LawData400.points(LawDesk400.me), l.statsW), l.statsX, ty, l.statsW, TEXT, false);
        DipLayout400.Hot close = find(l, LawLayout400.HOT_CLOSE);
        if (close != null) {
            frame(b, close.x, close.y, close.w, close.h, EDGE, down(close) ? BTN_DOWN : BTN);
            text(b, "关闭", close.x + 2, close.y + (close.h - CFG.TEXT_HEIGHT) / 2, close.w - 4, TEXT, true);
        }
    }

    private static void drawCategories(SpriteBatch b, DipLayout400.Layout l) {
        List<LawData400.Cat> list = LawDesk400.cats;
        int pad = l.pad;
        for (DipLayout400.Hot h : l.hots) {
            if (h.id != LawLayout400.HOT_CATEGORY || h.arg >= list.size()) continue;
            LawData400.Cat c = list.get(h.arg);
            boolean sel = h.arg == LawDesk400.category;
            frame(b, h.x, h.y, h.w, h.h, sel ? GOLD : TRACK, down(h) ? BTN_DOWN : sel ? ROW_SEL : ROW);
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

    /** 选项表三列的位置：按当前可见行的内容测宽后分配，名称列和代价列优先，效果列拿剩下的。 */
    static DipView400.Cols columns(DipLayout400.Layout l, List<LawData400.Item> rows) {
        DipView400.Cols c = new DipView400.Cols();
        int pad = l.pad;
        c.tx = l.rightX + pad * 2;
        int shown = Math.max(0, Math.min(l.visibleRows, rows.size() - l.rowFirst));
        int needA = 0;
        int needCost = 0;
        int needCool = 0;
        int minTW = l.rightX + l.rightW - pad * 2 - c.tx;
        for (int k = 0; k < shown; k++) {
            LawData400.Item it = rows.get(l.rowFirst + k);
            needA = Math.max(needA, Math.max(CFG.frontTextWidth(it.name), CFG.frontTextWidth(it.status)));
            needCost = Math.max(needCost, CFG.frontTextWidth(it.cost));
            needCool = Math.max(needCool, CFG.frontTextWidth(it.cool));
            minTW = Math.min(minTW, DipView400.limit(l, l.rowFirst + k) - c.tx);
        }
        minTW = Math.max(1, minTW);
        c.minTW = minTW;
        int gap = pad;
        int aMin = Math.min(needA, Math.max(1, minTW * 30 / 100));
        int bFull = Math.max(needCost, Math.min(needCool, Math.max(1, minTW * 28 / 100)));
        c.bW = Math.max(1, Math.min(bFull, minTW - gap - aMin));
        c.aW = Math.max(1, Math.min(needA, minTW - gap - c.bW));
        c.bx = c.tx + c.aW + gap;
        c.cx = c.bx + c.bW + gap;
        return c;
    }

    private static void drawTable(SpriteBatch b, DipLayout400.Layout l) {
        int pad = l.pad;
        text(b, DipView400.fit(LawDesk400.info, l.rightW), l.rightX, l.infoY + (l.infoH - CFG.TEXT_HEIGHT) / 2,
                l.rightW, GOLD, false);
        List<LawData400.Item> rows = LawDesk400.rows;
        DipView400.Cols c = columns(l, rows);
        int rightEdge = l.rightX + l.rightW - pad * 2;
        rect(b, l.rightX, l.headY, l.rightW, l.headH, HEAD);
        int hy = l.headY + (l.headH - CFG.TEXT_HEIGHT) / 2;
        text(b, DipView400.fit("选项 · 状态", c.aW), c.tx, hy, c.aW, DIM, false);
        text(b, DipView400.fit("代价 · 冷却", c.bW), c.bx, hy, c.bW, DIM, false);
        text(b, DipView400.fit("效果", rightEdge - c.cx), c.cx, hy, Math.max(0, rightEdge - c.cx), DIM, false);
        int shown = Math.min(l.visibleRows, rows.size() - l.rowFirst);
        int minEffect = CFG.frontTextWidth("效果");
        for (int k = 0; k < shown; k++) {
            int index = l.rowFirst + k;
            LawData400.Item it = rows.get(index);
            int y = l.rowY(k);
            frame(b, l.rightX, y, l.rightW, l.rowH, it.head ? GOLD : TRACK, ROW);
            int y1 = y + pad;
            int y2 = y + pad * 2 + CFG.TEXT_HEIGHT;
            text(b, DipView400.fit(it.name, c.aW), c.tx, y1, c.aW, it.head ? GOLD : TEXT, false);
            text(b, DipView400.fit(it.status, c.aW), c.tx, y2, c.aW, tone(it.tone), false);
            text(b, DipView400.fit(it.cost, c.bW), c.bx, y1, c.bW, TEXT, false);
            text(b, DipView400.fit(it.cool, c.bW), c.bx, y2, c.bW, DIM, false);
            int ew = DipView400.limit(l, index) - c.cx;
            if (ew < minEffect) continue;
            List<String> lines = DipView400.wrap(it.effect, ew, 2);
            for (int i = 0; i < lines.size(); i++) text(b, lines.get(i), c.cx, i == 0 ? y1 : y2, ew, DIM, false);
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
        Color fill = !btn.enabled ? BTN_OFF : down(h) ? BTN_DOWN : sure ? BTN_SURE : BTN;
        frame(b, h.x, h.y, h.w, h.h, btn.enabled ? (sure ? GOLD : EDGE) : TRACK, fill);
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

    /** 底部确认提示：动作说明和代价分开，免费动作不出现“花费”。 */
    static String confirmSentence(LawData400.Btn btn) {
        return "再点一次确认：" + btn.confirm + (btn.cost != null ? "，花费 " + btn.cost : "") + "；点别处取消";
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
        frame(b, l.noticeX, l.noticeY, l.noticeW, l.noticeH, TRACK, ROW);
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
