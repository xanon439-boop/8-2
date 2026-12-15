package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

public final class MapVisual399s16 {
    // One optional paper wash, two interpolated strips along each of four edges.
    private static final float[] quads = new float[9*20];
    private static int width, height, count;
    private static boolean loaded, enabled;
    private static float edge, tint;

    private MapVisual399s16() {}

    private static float alpha(float value) {
        return value > 0f ? Math.min(1f, value) : 0f;
    }

    private static void load() {
        loaded = true;
        try {
            JsonValue c = new JsonReader().parse(Gdx.files.internal(
                    "UI/v399s16_visual/visual_overhaul_config.json").readString("UTF-8"));
            edge = c.getBoolean("map_vignette_enabled", true)
                    ? alpha(c.getFloat("map_vignette_alpha", .22f)) : 0f;
            tint = alpha(c.getFloat("map_warm_paper_tint", .05f));
            enabled = c.getBoolean("enabled", true);
        } catch (Exception invalid) {
            enabled = true;
            edge = .22f;
            tint = .05f;
        }
    }

    // The white pixel and interpolated vertex colors use the existing batch shader.
    private static void vertex(int i, float x, float y, float color) {
        quads[i] = x;
        quads[i+1] = y;
        quads[i+2] = color;
        quads[i+3] = .5f;
        quads[i+4] = .5f;
    }

    private static void fill(float x, float y, float right, float bottom,
                             float tl, float tr, float br, float bl) {
        vertex(count, x, -bottom, bl);
        vertex(count+5, x, -y, tl);
        vertex(count+10, right, -y, tr);
        vertex(count+15, right, -bottom, br);
        count += 20;
    }

    private static void prepare(int w, int h) {
        width = w;
        height = h;
        count = 0;
        if (tint > 0f) {
            float paper = Color.toFloatBits(.88f,.77f,.59f,tint);
            fill(0,0,w,h,paper,paper,paper,paper);
        }
        if (edge <= 0f) return;
        // Two sides overlap at each corner. Their combined opacity should be edge.
        float opacity = 1f - (float)Math.sqrt(1f-edge);
        float dark = Color.toFloatBits(.035f,.065f,.09f,opacity);
        float soft = Color.toFloatBits(.035f,.065f,.09f,.26f*opacity);
        float clear = Color.toFloatBits(.035f,.065f,.09f,0f);
        float dx = w*.19f, dy = h*.24f, ix = dx*.42f, iy = dy*.42f;
        fill(0,0,ix,h,dark,soft,soft,dark);
        fill(ix,0,dx,h,soft,clear,clear,soft);
        fill(w-dx,0,w-ix,h,clear,soft,soft,clear);
        fill(w-ix,0,w,h,soft,dark,dark,soft);
        fill(0,0,w,iy,dark,dark,soft,soft);
        fill(0,iy,w,dy,soft,soft,clear,clear);
        fill(0,h-dy,w,h-iy,clear,clear,soft,soft);
        fill(0,h-iy,w,h,soft,soft,dark,dark);
    }

    public static void drawScreenOverlay(SpriteBatch sb) {
        if (sb == null) return;
        try {
            if (CFG.menuManager == null || !CFG.menuManager.getInGameView() || !sb.isDrawing()) return;
            if (!loaded) load();
            if (!enabled || (edge == 0 && tint == 0)) return;
            Image white = ImageManager.getImage(Images.pix255_255_255);
            if (white == null) return;
            Texture pixel = white.getTexture();
            if (pixel == null) return;
            int w = CFG.GAME_WIDTH, h = CFG.GAME_HEIGHT;
            if (w <= 0 || h <= 0) return;
            if (width != w || height != h) prepare(w,h);
            // Packed vertex colors leave the batch tint, blend mode and shader intact.
            sb.draw(pixel,quads,0,count);
        } catch (Exception ignored) {
            // Resources may be temporarily unavailable.
        }
    }

    // Five-word adapters keep the original call sites and live registers intact.
    static void steel(SpriteBatch sb, int x, int y, int w, int h) {
        Visual399s16.drawSteelBar(sb,x,y,w,h,1f);
    }

    static void army(SpriteBatch sb, int x, int y, int w, int h) {
        Visual399s16.drawArmyCard(sb,x,y,w,h,false);
    }

    static void turn(SpriteBatch sb, int x, int y, int w, int h) {
        Visual399s16.drawTurnButton(sb,x,y,w,h,false);
    }

    static void outline(SpriteBatch sb, int x, int y, int w, int h) {
        Visual399s16.drawOutlineTab(sb,x,y,w,h,false);
    }
}
