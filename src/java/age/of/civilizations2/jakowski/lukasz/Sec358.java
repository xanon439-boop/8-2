package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.List;

/**
 * v358j：决议面板里的标题行和按钮区分开。
 *  原来标题（“决议 · 政治点数”“—— 国家决议 ——”等）和按钮一样用按钮外框，看起来能点。
 *  现在 Decide358.build 返回前把这些行换成不可点的标题：
 *   - 总标题：金色大字，左对齐，下方一条金线；
 *   - 分组标题：去掉破折号，金色字居中，两侧细线，没有按钮外框；
 *   - 提示行（如“决议只对本国可用”）：灰色字，无外框。
 *  v358k：按钮换成 Btn358 并统一重排高度。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Sec358 extends Text {
    static final int TITLE = 0, GROUP = 1, NOTE = 2;

    private static final Color GOLD = new Color(0.95f, 0.82f, 0.48f, 1f);
    private static final Color LINE = new Color(0.95f, 0.82f, 0.48f, 0.45f);
    private static final Color BAND = new Color(0f, 0f, 0f, 0.28f);
    private static final Color GREY = new Color(0.72f, 0.74f, 0.76f, 1f);
    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.8f);

    private final int kind;

    private Sec358(String text, int kind, int x, int y, int w, int h) {
        super(text, 0, x, y, h);
        this.kind = kind;
        setWidth(w);
        setClickable(false);
    }

    /**
     * 把列表里的标题行换成不可点的标题；按钮换成 Btn358（无重复悬停框，不能执行的变暗）；
     * 再按新高度重新排：标题矮一些，按钮约一行字加边距，一屏能看到更多项。
     */
    static void mark(List list) {
        if (list == null || list.isEmpty()) return;
        int p = Math.max(2, CFG.PADDING);
        int y = ((MenuElement) list.get(0)).getPosY();
        int btnH = CFG.TEXT_HEIGHT + p * 3;
        int groupH = CFG.TEXT_HEIGHT + p * 3;
        int titleH = Math.round(CFG.TEXT_HEIGHT * 1.1f) + p * 4;
        int gap = Math.max(1, p / 2);
        for (int i = 0; i < list.size(); i++) {
            Object o = list.get(i);
            if (!(o instanceof EventEditorUi$Row)) continue;
            EventEditorUi$Row e = (EventEditorUi$Row) o;
            String raw;
            try {
                raw = e.full;
                if (raw == null) raw = ((Button) e).getText();
            } catch (RuntimeException ex) {
                continue;
            }
            if (raw == null) raw = "";
            String s = clean(raw);
            int kind = -1;
            if (s.startsWith("——") && s.endsWith("——")) {
                kind = GROUP;
                s = s.replace("——", "").trim();
            } else if (s.startsWith("决议 ·") || s.startsWith("决议·")) {
                kind = TITLE;
            } else if (s.startsWith("决议只对本国可用") || s.startsWith("决议 · 没有")) {
                kind = NOTE;
            }
            MenuElement out;
            if (kind >= 0) {
                int h = kind == TITLE ? titleH : groupH;
                if (kind == GROUP && i > 0) y += p;
                out = new Sec358(s, kind, e.getPosX(), y, e.getWidth(), h);
                y += h + gap;
            } else {
                boolean ready = raw.indexOf(Hi341.GOOD) >= 0 || raw.indexOf(Hi341.KEY) >= 0 || s.endsWith("›");
                out = new Btn358(raw, e.getPosX(), y, e.getWidth(), btnH, e.action, !ready);
                y += btnH + gap;
            }
            list.set(i, out);
        }
    }

    private static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x20 || c == '\n') b.append(c);
        }
        return b.toString().trim();
    }

    @Override
    protected void draw(SpriteBatch b, int ix, int iy, boolean active, boolean scroll) {
        int x = getPosX() + ix;
        int y = getPosY() + iy;
        int w = getWidth();
        int h = getHeight();
        int p = Math.max(2, CFG.PADDING);
        String s = getText();
        if (s == null) s = "";
        int line = Math.max(1, p / 3);
        if (kind == TITLE) {
            float sc = 1.1f;
            int th = Math.round(CFG.TEXT_HEIGHT * sc);
            IndustryUi$StockCard.rect(b, x, y, w, h, BAND);
            int ty = y + (h - th) / 2;
            UiLayout.label(b, s, x + p * 2 + 1, ty + 1, SHADOW, sc);
            UiLayout.label(b, s, x + p * 2, ty, GOLD, sc);
            IndustryUi$StockCard.rect(b, x + p, y + h - line * 2, w - p * 2, line * 2, LINE);
        } else if (kind == GROUP) {
            float sc = 0.95f;
            int tw = Math.round(CFG.frontTextWidth(s) * sc);
            int th = Math.round(CFG.TEXT_HEIGHT * sc);
            int tx = x + (w - tw) / 2;
            int ty = y + (h - th) / 2;
            int ly = y + h / 2;
            int gap = p * 2;
            if (tx - gap > x + p * 2) {
                IndustryUi$StockCard.rect(b, x + p * 2, ly, tx - gap - (x + p * 2), line, LINE);
                IndustryUi$StockCard.rect(b, tx + tw + gap, ly, x + w - p * 2 - (tx + tw + gap), line, LINE);
            }
            UiLayout.label(b, s, tx + 1, ty + 1, SHADOW, sc);
            UiLayout.label(b, s, tx, ty, GOLD, sc);
        } else {
            float sc = 0.9f;
            int th = Math.round(CFG.TEXT_HEIGHT * sc);
            UiLayout.label(b, s, x + p * 2, y + (h - th) / 2, GREY, sc);
        }
        b.setColor(Color.WHITE);
    }
}
