package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/** Render-thread scratch space shared by the two Civilization_Region name loops. */
public final class MapLabels399s18 {
    private MapLabels399s18() {}

    private static final boolean ENABLED = load();
    private static final Color INK = new Color();
    private static final Color PREVIOUS_FONT = new Color();
    private static final Matrix4 PREVIOUS = new Matrix4();
    private static final Matrix4 ROTATED = new Matrix4();
    private static final StringBuilder LETTER = new StringBuilder(" ");
    private static final int QUAD = 20; // four vertices, each x, y, packed color, u, v
    private static final float[] PAIR = new float[2 * QUAD];
    private static float shadowBits;
    private static float offset;

    private static boolean load() {
        try {
            JsonValue flag = new JsonReader().parse(Gdx.files.internal(
                    "UI/v399s18_visual/labels.json").readString("UTF-8")).get("enabled");
            return flag != null && flag.isBoolean() && flag.asBoolean();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    // Called once per region, after the game selects its font scale.
    public static Color ink() {
        INK.set(1f, 1f, 1f, Game_Render.CIVILIZATION_NAMES_ALPHA);
        Map382.tintName(INK);
        if (!ENABLED) return INK;

        float zoom = CFG.map.getMapScale().getCurrentScale();
        if (!(zoom > 0f)) zoom = 1f;
        float t = Math.min(1f, Math.max(0f, (zoom - 0.45f) / 1.05f));
        t = t * t * (3f - 2f * t);
        // The atlas already includes a grey outline. Keep Map382's fade untouched.
        INK.set(0.975f - 0.05f * t, 0.936f - 0.052f * t, 0.824f - 0.04f * t, INK.a);
        shadowBits = Color.toFloatBits(0.06f, 0.055f, 0.045f, INK.a * (0.34f - 0.13f * t));
        offset = (0.85f - 0.15f * t) / Math.max(0.45f, zoom);
        return INK;
    }

    public static void draw(SpriteBatch batch, char letter, int x, int y, Color ink, float angle) {
        BitmapFont font = CFG.fontBorder;
        if (font == null) return;
        PREVIOUS.set(batch.getTransformMatrix());
        PREVIOUS_FONT.set(font.getColor());
        try {
            // Same rotation, translation order and negative Y as CFG.drawTextRotatedBorder.
            batch.setTransformMatrix(ROTATED.idt().rotate(0f, 0f, 1f, angle).trn(x, -y, 0f));
            font.setColor(ink);
            LETTER.setCharAt(0, letter);
            if (!ENABLED) {
                font.draw(batch, LETTER, 0f, 0f);
                return;
            }

            // setText performs the same clear + addText as BitmapFont.draw.
            BitmapFontCache cache = font.getCache();
            cache.setText(LETTER, 0f, 0f);
            drawCached(batch, font, cache);
        } catch (NullPointerException | IndexOutOfBoundsException error) {
            if (CFG.LOGS) CFG.exceptionStack(error);
        } finally {
            font.setColor(PREVIOUS_FONT);
            batch.setTransformMatrix(PREVIOUS);
        }
    }

    private static void drawCached(SpriteBatch batch, BitmapFont font, BitmapFontCache cache) {
        int page = -1;
        int pages = font.getRegions().size;
        for (int i = 0; i < pages; i++) {
            int count = cache.getVertexCount(i);
            if (count == 0) continue;
            if (count != QUAD || page >= 0) {
                cache.draw(batch);
                return;
            }
            page = i;
        }
        if (page < 0) return;

        // SpriteBatch copies both quads immediately. Leave the cached glyph intact.
        float[] face = cache.getVertices(page);
        System.arraycopy(face, 0, PAIR, QUAD, QUAD);
        for (int i = 0; i < QUAD; i += 5) {
            PAIR[i] = face[i] + offset * 0.25f;
            PAIR[i + 1] = face[i + 1] - offset;
            PAIR[i + 2] = shadowBits;
            PAIR[i + 3] = face[i + 3];
            PAIR[i + 4] = face[i + 4];
        }
        batch.draw(font.getRegion(page).getTexture(), PAIR, 0, PAIR.length);
    }
}
