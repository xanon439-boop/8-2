package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/** Decorative insets for the live country card. All coordinates come from its draw calls. */
public final class Panel399s18 {
    private static final int LEADER = 1, CABINET = 2, FOCUS = 4, SPIRITS = 8;
    private static final int STEEL = 0x24303A, SHADE = 0x0C131A, LIGHT = 0xA6BDCA;
    private static final int BRONZE = 0xBD985A, GOLD = 0xEDD194;
    private static final Color SAVED = new Color();
    private static boolean loaded;
    private static int sections;

    private Panel399s18() {}

    private static void load() {
        if (loaded || Gdx.files == null) return;
        loaded = true;
        JsonValue c = new JsonReader().parse(
                Gdx.files.internal("UI/v399s18_visual/panel.json").readString("UTF-8"));
        if (!c.isObject() || !c.getBoolean("enabled", true)) return;
        sections = (c.getBoolean("leader_frame", true) ? LEADER : 0)
                | (c.getBoolean("cabinet", true) ? CABINET : 0)
                | (c.getBoolean("focus_strip", true) ? FOCUS : 0)
                | (c.getBoolean("spirits", true) ? SPIRITS : 0);
    }

    public static void leader(SpriteBatch sb, int x, int y, int w, int h) {
        draw(sb, x, y, w, h, LEADER);
    }

    public static void cabinet(SpriteBatch sb, int x, int y, int w, int h) {
        draw(sb, x, y, w, h, CABINET);
    }

    public static void spirits(SpriteBatch sb, int x, int y, int w, int h) {
        draw(sb, x, y, w, h, SPIRITS);
    }

    /** Called only over a valid native focus strip. False keeps the original well. */
    public static boolean focus(SpriteBatch sb, int x, int y, int w, int h) {
        return draw(sb, x, y, w, h, FOCUS);
    }

    private static boolean draw(SpriteBatch sb, int x, int y, int w, int h, int part) {
        if (sb == null || w < 16 || h < 12) return false;
        try {
            load();
            if ((sections & part) == 0 || !sb.isDrawing()) return false;
            Image white = ImageManager.getImage(Images.pix255_255_255);
            Texture pixel = white == null ? null : white.getTexture();
            if (pixel == null) return false;
            SAVED.set(sb.getColor());
            try {
                if (part == LEADER) portraitRim(sb, pixel, x, y, w, h);
                else if (part == FOCUS) focusRim(sb, pixel, x, y, w, h);
                // Only the spirits surface inherits Image.draw's source-height offset.
                else if (part == SPIRITS) recess(sb, pixel, x, y + white.getHeight(), w, h, false);
                else recess(sb, pixel, x, y, w, h, true);
                return true;
            } finally {
                sb.setColor(SAVED);
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Backgrounds and content belong to the original renderer.
            return false;
        }
    }

    private static void rect(SpriteBatch sb, Texture pixel, int x, int y, int w, int h,
                             int rgb, float alpha) {
        sb.setColor((rgb >> 16) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, alpha);
        sb.draw(pixel, x, -y - h, w, h);
    }

    private static void portraitRim(SpriteBatch sb, Texture p, int x, int y, int w, int h) {
        // drawPortrait reserves exactly two pixels per side. Leave the whole interior clear.
        int right = x + w - 1, bottom = y + h - 1;
        rect(sb, p, x, y, w, 2, SHADE, .91f);
        rect(sb, p, x, bottom - 1, w, 2, SHADE, .91f);
        rect(sb, p, x, y + 2, 2, h - 4, SHADE, .91f);
        rect(sb, p, right - 1, y + 2, 2, h - 4, SHADE, .91f);

        rect(sb, p, x + 2, y, w - 4, 1, BRONZE, .98f);
        rect(sb, p, x, y + 2, 1, h - 4, BRONZE, .87f);
        rect(sb, p, right, y + 2, 1, h - 4, BRONZE, .72f);
        rect(sb, p, x + 2, bottom, w - 4, 1, BRONZE, .63f);
        rect(sb, p, x + 1, y + 1, 1, 1, GOLD, .98f);
        rect(sb, p, right - 1, y + 1, 1, 1, GOLD, .88f);
        rect(sb, p, x + 1, bottom - 1, 1, 1, GOLD, .76f);
        rect(sb, p, right - 1, bottom - 1, 1, 1, GOLD, .60f);
        int glint = Math.min(9, w / 5);
        rect(sb, p, x + 2, y, glint, 1, GOLD, .84f);
        rect(sb, p, right - 1 - glint, y, glint, 1, GOLD, .58f);
    }

    private static void recess(SpriteBatch sb, Texture p, int x, int y, int w, int h,
                               boolean cabinet) {
        rect(sb, p, x, y, w, h, STEEL, .72f);
        rect(sb, p, x, y, w, h, SHADE, cabinet ? .47f : .28f);
        rect(sb, p, x, y, w, 1, SHADE, .92f);
        rect(sb, p, x + 2, y + h - 2, w - 4, 1, SHADE, .74f);
        rect(sb, p, x + 2, y + h - 1, w - 4, 1, LIGHT, .25f);
        if (cabinet) {
            // Match the four rows in drawPoliticsCard. Labels can start at x itself.
            int row = h / 4;
            rect(sb, p, x, y + 1, w, row - 1, LIGHT, .08f);
            rect(sb, p, x, y + row - 1, w, 1, BRONZE, .45f);
            rect(sb, p, x, y + row - 1, Math.min(14, w / 4), 1, GOLD, .66f);
            rect(sb, p, x, y + 3 * row, w, h - 3 * row - 2, BRONZE, .07f);
        } else {
            // The modern header and the compact title share this inner surface.
            rect(sb, p, x, y + 1, w, 2, SHADE, .31f);
            rect(sb, p, x + 1, y + 1, 1, h - 3, SHADE, .58f);
            rect(sb, p, x + w - 2, y + 1, 1, h - 3, SHADE, .58f);
            int lip = Math.min(18, w / 5);
            rect(sb, p, x + 2, y + 1, lip, 1, BRONZE, .83f);
            rect(sb, p, x + w - 2 - lip, y + 1, lip, 1, BRONZE, .83f);
            rect(sb, p, x + 1, y + 2, 1, 1, GOLD, .75f);
            rect(sb, p, x + w - 2, y + 2, 1, 1, GOLD, .75f);
        }
    }

    private static void focusRim(SpriteBatch sb, Texture p, int x, int y, int w, int h) {
        // Let the original nine-patch show through. Hover and progress are drawn separately.
        rect(sb, p, x + 3, y + 3, w - 6, h - 6, STEEL, .36f);
        rect(sb, p, x + 4, y + 3, w - 8, 1, SHADE, .88f);
        rect(sb, p, x + 4, y + h - 4, w - 8, 1, LIGHT, .21f);
        int lip = Math.min(15, w / 5);
        rect(sb, p, x + 2, y + 1, lip, 1, GOLD, .58f);
        rect(sb, p, x + w - 2 - lip, y + 1, lip, 1, GOLD, .58f);
        rect(sb, p, x + 1, y + 2, 1, 1, BRONZE, .86f);
        rect(sb, p, x + w - 2, y + 2, 1, 1, BRONZE, .86f);
    }
}
