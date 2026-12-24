package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/** Rendering only. The menu retains all original actions, scrolling, checkboxes and row text. */
public final class MapModes399s19 {
    private static final GlyphLayout HEADING = new GlyphLayout(), VALUE = new GlyphLayout();
    private static final Color SAVED = new Color(), FONT = new Color();
    private static final Color LABEL = new Color(.78f, .84f, .87f, 1f);
    private static final Color ACTIVE = new Color(1f, .86f, .59f, 1f);
    private static final int BRASS = 0xCBA560, GOLD = 0xFFDC93, EDGE = 0xA3B5C0;
    private static boolean loaded, enabled, steel;

    private MapModes399s19() {}

    private static void load() {
        if (loaded || Gdx.files == null) return;
        loaded = true;
        JsonValue config = new JsonReader().parse(Gdx.files.internal(
                "UI/v399s16_visual/visual_overhaul_config.json").readString("UTF-8"));
        if (!config.isObject()) return;
        steel = config.getBoolean("hud_steel_skin", true);
        enabled = config.getBoolean("enabled", true);
    }

    private static boolean inGame() {
        return CFG.menuManager != null && CFG.menuManager.getInGameView();
    }

    /** Desk348.navy can stay set after closing the pressure view. Match seaLayer's session. */
    public static boolean pressure() {
        try {
            if (!inGame() || !Desk348.navy || !OccMap340.active()
                    || CFG.game == null || CFG.map == null || CFG.NUM_OF_SEA_PROVINCES_IN_VIEW <= 0
                    || NavalPressureMap.session != CFG.game || NavalPressureMap.country <= 0
                    || NavalPressureMap.country != Desk348.observer()) return false;
            load();
            return enabled;
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    private static Texture pixel(SpriteBatch sb) {
        if (sb == null || !sb.isDrawing() || !inGame()) return null;
        load();
        if (!enabled || !steel) return null;
        Image white = ImageManager.getImage(Images.pix255_255_255);
        return white == null ? null : white.getTexture();
    }

    private static void rect(SpriteBatch sb, Texture pixel, int x, int y, int w, int h,
                             int rgb, float alpha) {
        sb.setColor((rgb >> 16) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, alpha);
        sb.draw(pixel, x, -y - h, w, h);
    }

    /** The shared base classes also serve the new-game and vassal menus. */
    private static boolean mode(MenuElement button) {
        return button instanceof Menu_InGame_MapModes$1 || button instanceof Menu_InGame_MapModes$2
                || button instanceof Menu_InGame_MapModes$3 || button instanceof Menu_InGame_MapModes$4
                || button instanceof Desk348$Mode || button instanceof Stance354$Mode;
    }

    public static boolean row(Button_Options_NS_MapModes button, SpriteBatch sb, int dx, int dy,
                              boolean pressed) {
        try {
            if (!mode(button)) return false;
            Texture p = pixel(sb);
            if (p == null) return false;
            int x = button.getPosX() + dx, y = button.getPosY() + dy + CFG.PADDING / 2;
            int w = button.getWidth(), h = button.getHeight() - CFG.PADDING;
            if (w < 36 || h < 12) return false;
            boolean checked = button.getCheckboxState(), live = button.getClickable();
            boolean down = live && pressed, hover = live && button.getIsHovered();
            int base = down ? 0x121D25 : hover ? 0x374A56 : checked ? 0x3E3B2E
                    : button instanceof Button_Options_NS_MapModes2 ? 0x1C2831 : 0x24313A;
            SAVED.set(sb.getColor());
            try {
                rect(sb, p, x, y, w, h, 0x0B1117, .95f);
                rect(sb, p, x + 1, y + 1, w - 2, h - 2, base, live ? .96f : .48f);
                rect(sb, p, x + 1, y + 1, w - 2, h / 3, down ? 0x030607 : EDGE, down ? .35f : .08f);
                rect(sb, p, x + 1, y + 1, w - 2, 1, checked ? BRASS : EDGE,
                        down ? .14f : checked || hover ? .8f : .23f);
                if (checked) {
                    int tab = Math.min(5, Math.max(2, h / 7));
                    rect(sb, p, x + 1, y + 1, tab, h - 2, BRASS, 1f);
                    rect(sb, p, x + 1, y + h / 3, tab, h / 3, GOLD, 1f);
                    rect(sb, p, x + 1, y + h - 2, w - 2, 1, BRASS, .65f);
                }
                if (down || hover) {
                    rect(sb, p, x + w - 3, y + 1, 2, h - 2, down ? GOLD : EDGE, .92f);
                }
                return true;
            } finally {
                sb.setColor(SAVED);
            }
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    private static MenuElement current(Menu_InGame_MapModes menu) {
        // Include scrolled-out rows, exclude retired ones. Custom modes override the checkbox.
        for (int i = 0, n = menu.getMenuElementsSize(); i < n; i++) {
            MenuElement e = menu.getMenuElement(i);
            if (mode(e) && e.getVisible() && e.getHeight() > 0 && e.getCheckboxState()) return e;
        }
        return null;
    }

    // Reuse the measured glyphs for drawing, including after font or language changes.
    private static boolean fit(BitmapFont font, String heading, String value, float scale,
                               int room, int h) {
        font.getData().setScale(scale);
        font.setColor(LABEL);
        HEADING.setText(font, heading);
        font.setColor(ACTIVE);
        VALUE.setText(font, value);
        return HEADING.width > 0 && VALUE.width > 0 && HEADING.width + VALUE.width <= room
                && Math.max(HEADING.height, VALUE.height) <= h - 5;
    }

    public static boolean title(Menu_InGame_MapModes menu, SpriteBatch sb, int dx, int panelX,
                                int bottom, int w) {
        try {
            Texture p = pixel(sb);
            BitmapFont font = CFG.fontMain;
            if (p == null || font == null || menu == null) return false;
            SliderMenuTitle title = menu.getTitle();
            MenuElement active = current(menu);
            if (active == null || title == null || title.getText() == null || active.getText() == null)
                return false;

            int h = title.getHeight(), x = dx + panelX, y = bottom - h;
            int pad = Math.max(5, CFG.PADDING * 2);
            int close = menu.getCloseable() ? ImageManager.getImage(Images.btn_close).getWidth() : 0;
            // SliderMenu.endClip draws the close button over the right end of this strip.
            int room = w - close - pad * 3 - 6;
            if (h < 14 || room < 24) return false;
            float sx = font.getScaleX(), sy = font.getScaleY();
            SAVED.set(sb.getColor());
            FONT.set(font.getColor());
            try {
                String heading = title.getText(), value = active.getText();
                if (!fit(font, heading, value, .6f, room, h)
                        && !fit(font, heading, value, .54f, room, h)) return false;
                int labelX = x + w - close - pad - (int) Math.ceil(VALUE.width);
                rect(sb, p, x, y, w, h, 0x101B23, .99f);
                rect(sb, p, x + 1, y + 1, w - 2, h / 2, EDGE, .10f);
                rect(sb, p, x + 1, y + 1, w - 2, 1, EDGE, .3f);
                rect(sb, p, x + 1, bottom - 1, w - 2, 1, BRASS, .82f);
                rect(sb, p, labelX - pad, y + h / 4, 2, h / 2, BRASS, .95f);
                font.draw(sb, HEADING, x + pad, -y - h / 2 + (int) (HEADING.height / 2));
                font.draw(sb, VALUE, labelX, -y - h / 2 + (int) (VALUE.height / 2));
                return true;
            } finally {
                sb.setColor(SAVED);
                font.setColor(FONT);
                font.getData().setScale(sx, sy);
            }
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
