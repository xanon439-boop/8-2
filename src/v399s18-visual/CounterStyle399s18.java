package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/** Land counters only. All draw calls stay on the render thread. */
public final class CounterStyle399s18 {
    private static final Color STEEL = new Color(0x18242BFF);
    private static final Color RIM = new Color(0x0B1217FF);
    private static final Color SHADOW = new Color(0x080F15A8);
    private static final Color GLINT = new Color(0xFFF5D842);
    private static final Color SHADE = new Color(0x070D163D);
    private static final Color GOLD = new Color(0xFFD47CFF);
    private static final Color LIGHT_GOLD = new Color(0xFFE49BFF);
    private static final Color GREEN = new Color(0x6DDF91FF);
    private static final Color AMBER = new Color(0xFFBC46FF);
    private static final Color SAVED = new Color();
    private static final Color STACK = new Color();
    private static final Color FRONT = new Color();
    private static final boolean ENABLED, FRONTLINES;

    static {
        boolean enabled = false, fronts = false;
        try {
            JsonValue config = new JsonReader().parse(Gdx.files.internal(
                    "UI/v399s18_visual/counters.json").readString("UTF-8"));
            fronts = config.getBoolean("frontlines", true);
            enabled = config.getBoolean("enabled", false);
        } catch (Exception unavailable) {
            // Missing or unreadable settings keep the original artwork.
        }
        ENABLED = enabled;
        FRONTLINES = enabled && fronts;
    }

    private CounterStyle399s18() {}

    // Theme.rect uses Image.draw's original pixel offset and resets the batch tint.
    private static void rect(SpriteBatch sb, int x, int y, int w, int h, Color color) {
        SAVED.set(sb.getColor());
        try {
            AdaptiveUi$Theme.rect(sb, x, y, w, h, color);
        } finally {
            sb.setColor(SAVED);
        }
    }

    static void shadow(SpriteBatch sb, int x, int y, int w, int h, Color stock) {
        rect(sb, x, y, w, h, ENABLED ? SHADOW : stock);
    }

    static void frame(SpriteBatch sb, int x, int y, int w, int h, Color stock) {
        // The pinned DivisionCounters palette has a warm PICKED and a cool EDGE.
        Color edge = stock.r > stock.b ? GOLD : STEEL;
        rect(sb, x, y, w, h, ENABLED ? edge : stock);
    }

    static void face(SpriteBatch sb, int x, int y, int w, int h, Color country) {
        // Preserve the exact field behind the number chosen by numberColor().
        rect(sb, x, y, w, h, country);
        if (ENABLED && h > 2) {
            rect(sb, x, y, w, 1, GLINT);
            rect(sb, x, y + h - 1, w, 1, SHADE);
        }
    }

    static void divider(SpriteBatch sb, int x, int y, int w, int h, Color stock) {
        rect(sb, x, y, w, h, ENABLED ? STEEL : stock);
    }

    static void rim(SpriteBatch sb, int x, int y, int w, int h, Color stock) {
        rect(sb, x, y, w, h, ENABLED ? RIM : stock);
    }

    static void stack(SpriteBatch sb, int x, int y, int w, int h, Color stock) {
        // Each rear card exposes one pixel of tinted metal beside its dark rim.
        Color tint = ENABLED ? STACK.set(.22f + .65f * stock.r, .24f + .65f * stock.g,
                .25f + .65f * stock.b, stock.a) : stock;
        rect(sb, x, y, w, h, tint);
    }

    private static void meter(SpriteBatch sb, int x, int y, int w, int h, double value, Color color) {
        SAVED.set(sb.getColor());
        try {
            DivisionCounters.drawMeter(sb, x, y, w, h, value, color);
        } finally {
            sb.setColor(SAVED);
        }
    }

    static void organization(SpriteBatch sb, int x, int y, int w, int h, double value, Color stock) {
        meter(sb, x, y, w, h, value, ENABLED ? GREEN : stock);
    }

    static void equipment(SpriteBatch sb, int x, int y, int w, int h, double value, Color stock) {
        meter(sb, x, y, w, h, value, ENABLED ? AMBER : stock);
    }

    static void selection(SpriteBatch sb, int left, int top, int right, int bottom) {
        SAVED.set(sb.getColor());
        try {
            if (ENABLED) {
                FieldTouch.outline(sb, left - 2, top - 2, right + 2, bottom + 2, 4, RIM);
                FieldTouch.outline(sb, left - 1, top - 1, right + 1, bottom + 1, 2, LIGHT_GOLD);
            } else {
                FieldTouch.edge(sb, left, top, right, bottom);
            }
        } finally {
            sb.setColor(SAVED);
        }
    }

    // The original drawFront consumes this color synchronously. Never edit the plan palette.
    static Color front(Color stock, boolean selected) {
        if (!FRONTLINES) return stock;
        float lift = selected ? .26f : .11f;
        float keep = 1f - lift;
        return FRONT.set(stock.r * keep + lift, stock.g * keep + lift,
                stock.b * keep + lift, stock.a);
    }
}
