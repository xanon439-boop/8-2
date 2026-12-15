package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

public final class MapVisual399s16 {
    private static final float[] quad = new float[20];
    private static boolean loaded, enabled;
    private static float edge, tint;

    private MapVisual399s16() {}

    private static float alpha(float value) {
        return Math.max(0f, Math.min(1f, value));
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
        quad[i] = x;
        quad[i+1] = y;
        quad[i+2] = color;
        quad[i+3] = .5f;
        quad[i+4] = (Float.floatToRawIntBits(color) >>> 24) == 0 ? .75f : .25f;
    }

    private static void fill(SpriteBatch sb, Texture pixel, float x, float y, float w, float h,
                             float tl, float tr, float br, float bl) {
        vertex(0, x, -y-h, bl);
        vertex(5, x, -y, tl);
        vertex(10, x+w, -y, tr);
        vertex(15, x+w, -y-h, br);
        // Vertex colors leave the batch color untouched.
        sb.draw(pixel, quad, 0, 20);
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
            float w = CFG.GAME_WIDTH, h = CFG.GAME_HEIGHT;
            if (tint > 0) {
                float paper = Color.toFloatBits(.94f,.72f,.41f,tint);
                fill(sb,pixel,0,0,w,h,paper,paper,paper,paper);
            }
            if (edge > 0) {
                Image gradient = ImageManager.getImage(Images.gradient);
                Texture shade = gradient == null ? null : gradient.getTexture();
                if (shade == null) shade = pixel;
                float dark = Color.toFloatBits(.06f,.05f,.04f,edge);
                float clear = Color.toFloatBits(.06f,.05f,.04f,0f);
                float dx = w*.22f, dy = h*.26f;
                fill(sb,shade,0,0,dx,h,dark,clear,clear,dark);
                fill(sb,shade,w-dx,0,dx,h,clear,dark,dark,clear);
                fill(sb,shade,0,0,w,dy,dark,dark,clear,clear);
                fill(sb,shade,0,h-dy,w,dy,clear,clear,dark,dark);
            }
        } catch (Throwable ignored) {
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
