package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class GameUiPolish399s9 {
    private static final Color BRASS = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color DARK_BRASS = new Color(0.42f, 0.34f, 0.22f, 1f);
    private static final Color GOLD = new Color(0.90f, 0.74f, 0.40f, 1f);
    private static final Color PAPER = new Color(0.94f, 0.89f, 0.77f, 1f);
    private static final Color TAB_IDLE = new Color(0.10f, 0.12f, 0.14f, 1f);
    private static final Color STEEL = new Color(0.13f, 0.15f, 0.17f, 1f);
    private static final Color STEEL_LIT = new Color(0.19f, 0.22f, 0.25f, 1f);
    private static final Color STEEL_HOVER = new Color(0.24f, 0.28f, 0.31f, 1f);
    private static final Color LOCKED_EDGE = new Color(0.25f, 0.23f, 0.24f, 1f);
    private static final Color LOCKED_FILL = new Color(0.11f, 0.11f, 0.13f, 1f);
    private static final Color LOCKED_STRIPE = new Color(0.49f, 0.31f, 0.30f, 1f);
    private static final Color LOCKED_TEXT = new Color(0.90f, 0.56f, 0.52f, 1f);

    private GameUiPolish399s9() {}

    public static void drawDiploTabBG(MenuElement btn, SpriteBatch batch, int ox, int oy,
                                      boolean active, boolean selected) {
        if (btn == null || batch == null) return;
        try {
            if (!batch.isDrawing()) return;
            int x = btn.getPosX() + ox;
            int y = btn.getPosY() + oy;
            int w = btn.getWidth();
            int h = btn.getHeight();
            if (w <= 0 || h <= 0) return;
            boolean lit = active || btn.getIsHovered();
            float packed = batch.getPackedColor();
            try {
                rect(batch, x, y, w, h, selected ? BRASS : DARK_BRASS);
                Color fill = selected ? (lit ? STEEL_HOVER : STEEL_LIT) : (lit ? STEEL : TAB_IDLE);
                rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
                if (selected) {
                    rect(batch, x, y, w, Math.min(2, h), GOLD);
                } else {
                    rect(batch, x, y + h - 1, w, 1, BRASS);
                }
            } finally {
                batch.setPackedColor(packed);
            }
        } catch (Throwable ignored) {}
    }

    public static void drawActionRowBG(MenuElement btn, SpriteBatch batch, int ox, int oy,
                                       boolean active) {
        if (btn == null || batch == null) return;
        try {
            if (!batch.isDrawing()) return;
            int x = btn.getPosX() + ox + 3;
            int y = btn.getPosY() + oy + 2;
            int w = btn.getWidth() - 6;
            int h = btn.getHeight() - 4;
            if (w <= 4 || h <= 4) return;
            boolean enabled = btn.getClickable();
            boolean lit = enabled && (active || btn.getIsHovered());
            float packed = batch.getPackedColor();
            try {
                rect(batch, x, y, w, h, enabled ? (lit ? GOLD : DARK_BRASS) : LOCKED_EDGE);
                rect(batch, x + 1, y + 1, w - 2, h - 2,
                        enabled ? (lit ? STEEL_LIT : STEEL) : LOCKED_FILL);
                rect(batch, x + 1, y + 1, 3, h - 2, enabled ? GOLD : LOCKED_STRIPE);
            } finally {
                batch.setPackedColor(packed);
            }
        } catch (Throwable ignored) {}
    }

    public static void drawOpinionRowBG(MenuElement btn, SpriteBatch batch, int ox, int oy,
                                        boolean active) {
        try {
            if (btn == null || batch == null || !batch.isDrawing()) return;
            int x = btn.getPosX() + ox + 3;
            int y = btn.getPosY() + oy + 2;
            int w = btn.getWidth() - 6;
            int h = btn.getHeight() - 4;
            if (w <= 0 || h <= 0) return;
            boolean lit = active || btn.getIsHovered();
            float packed = batch.getPackedColor();
            try {
                rect(batch, x, y, w, h, lit ? GOLD : DARK_BRASS);
                rect(batch, x + 1, y + 1, w - 2, h - 2, lit ? STEEL_LIT : STEEL);
            } finally {
                batch.setPackedColor(packed);
            }
        } catch (Throwable ignored) {}
    }

    public static Color actionTextColor(boolean active, boolean clickable, boolean hovered) {
        if (active) {
            Color configured = CFG.COLOR_TEXT_OPTIONS_NS_ACTIVE;
            return configured != null ? configured : GOLD;
        }
        if (clickable) return hovered ? GOLD : PAPER;
        return LOCKED_TEXT;
    }

    public static void drawResourceTitle(SpriteBatch batch, String text, int x, int y, int w,
                                         int h, Color color, boolean center) {
        if (batch == null || w <= 0 || h <= 0) return;
        try {
            if (!batch.isDrawing()) return;
            float packed = batch.getPackedColor();
            try {
                int pad = CFG.PADDING;
                rect(batch, x - pad, y, w + pad * 2, 1, DARK_BRASS);
                batch.setPackedColor(packed);
                if (text == null || text.isEmpty()) return;
                int th = Math.max(1, CFG.TEXT_HEIGHT);
                int tw = Math.max(1, CFG.frontTextWidth(text));
                int safeH = Math.max(1, h - 2);
                float scale = Math.min(0.78f, Math.min(w / (float) tw,
                        Math.max(1f, h - 2f) / th * 0.88f));
                int dy = Math.max(0, (safeH - Math.round(th * scale)) / 2);
                drawFittedLabel(batch, text, x, y + 1 + dy, w, color, center, scale);
            } finally {
                batch.setPackedColor(packed);
            }
        } catch (Throwable ignored) {}
    }

    public static void drawResourceCount(SpriteBatch batch, String text, int x, int y, int w,
                                         int h, Color color, boolean center) {
        if (text == null || text.isEmpty() || w <= 0 || h <= 0 || batch == null) return;
        try {
            if (!batch.isDrawing()) return;
            float packed = batch.getPackedColor();
            try {
                int tw = Math.max(1, CFG.frontTextWidth(text));
                int th = Math.max(1, CFG.TEXT_HEIGHT);
                int safeH = Math.max(1, h - 4);
                float scale = Math.min(0.82f, Math.min(w / (float) tw, (safeH * 0.88f) / (float) th));
                int dy = Math.max(0, (safeH - Math.round(th * scale)) / 2 - 1);
                drawFittedLabel(batch, text, x, y + dy, w, color, center, scale);
            } finally {
                batch.setPackedColor(packed);
            }
        } catch (Throwable ignored) {}
    }

    public static void drawBoundedText(SpriteBatch batch, String text, int x, int y, int w,
                                        int h, Color color, boolean center) {
        if (text == null || text.isEmpty() || w <= 0 || h <= 0 || batch == null) return;
        try {
            if (!batch.isDrawing()) return;
            float packed = batch.getPackedColor();
            try {
                int th = Math.max(1, CFG.TEXT_HEIGHT);
                boolean tight = h <= th * 1.15f;
                float vScale = tight
                        ? Math.min(1f, Math.max(1f, h - 2f) * 0.90f / (float) th)
                        : Math.min(1f, h / (float) th);
                float hScale = Math.max(0.65f, w / (float) Math.max(1, CFG.frontTextWidth(text)));
                float scale = Math.min(vScale, hScale);
                int fh = Math.round(th * scale);
                int dy = Math.max(0, (h - fh) / 2 - (tight ? 1 : 0));
                drawFittedLabel(batch, text, x, y + dy, w, color, center, scale);
            } finally {
                batch.setPackedColor(packed);
            }
        } catch (Throwable ignored) {}
    }

    private static void drawFittedLabel(SpriteBatch batch, String text, int x, int y, int w,
                                         Color color, boolean center, float scale) {
        String fitted = UiLayout.fit(text, w, scale);
        int fw = Math.round(CFG.frontTextWidth(fitted) * scale);
        int dx = center ? Math.max(0, (w - fw) / 2) : 0;
        UiLayout.label(batch, fitted, x + dx, y, color, scale);
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        if (w > 0 && h > 0) AdaptiveUi$Theme.rect(batch, x, y, w, h, color);
    }
}
