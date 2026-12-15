package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

public final class Visual399s16 {
    private static final String ROOT = "UI/v399s16_visual/";
    private static final int BRASS = 0xB69456, GOLD = 0xF4CD76;
    private static boolean loaded, enabled = true, hud = true, dock = true, turns = true, fuel = true;
    private static float brass = .92f;
    private static NinePatch steel, nav, army, turn;
    private static Texture pixel;
    private static final Color SAVED = new Color();

    private Visual399s16() {}

    private static float clamp(float v) {
        return v > 0 ? Math.min(v, 1f) : 0f;
    }

    private static NinePatch loadPatch(String path, int edge) {
        Texture texture = null;
        try {
            texture = new Texture(Gdx.files.internal(path));
            return new NinePatch(texture,edge,edge,edge,edge);
        } catch (Exception unavailable) {
            if (texture != null) {
                try { texture.dispose(); } catch (Exception ignored) {}
            }
            return null;
        }
    }

    private static void load() {
        if (loaded || Gdx.files == null) return;
        loaded = true;
        try {
            JsonValue c = new JsonReader().parse(Gdx.files.internal(ROOT + "visual_overhaul_config.json").readString("UTF-8"));
            enabled = c.getBoolean("enabled", true);
            hud = c.getBoolean("hud_steel_skin", true);
            dock = c.getBoolean("army_dock_overhaul", true);
            turns = c.getBoolean("turn_panel_overhaul", true);
            fuel = c.getBoolean("fuel_gauge_overhaul", true);
            brass = clamp(c.getFloat("brass_accent_alpha", .92f));
        } catch (Exception ignored) { /* Keep defaults for missing settings. */ }
        if (!enabled) return;
        if (hud) {
            steel = loadPatch(ROOT + "hoi4_hud_steel_bar.png",18);
            nav = loadPatch(ROOT + "hoi4_hud_nav_btn.png",14);
        }
        if (dock) army = loadPatch(ROOT + "hoi4_hud_army_card.png",18);
        if (turns) turn = loadPatch(ROOT + "hoi4_hud_turn_btn.png",14);
    }

    private static void rect(SpriteBatch sb,int x,int y,int w,int h,int rgb,float a) {
        if (w <= 0 || h <= 0 || a <= 0) return;
        if (pixel == null) {
            Image white = ImageManager.getImage(Images.pix255_255_255);
            if (white == null) return;
            pixel = white.getTexture();
        }
        if (pixel == null) return;
        sb.setColor((rgb >> 16)/255f, ((rgb >> 8)&255)/255f, (rgb&255)/255f, a);
        sb.draw(pixel,x,-y-h,w,h);
    }

    private static void frame(SpriteBatch sb,int x,int y,int w,int h,int rgb,float a) {
        if (w < 2 || h < 2) return;
        rect(sb,x,y,w,1,rgb,a);
        rect(sb,x,y+h-1,w,1,rgb,a);
        rect(sb,x,y+1,1,h-2,rgb,a);
        rect(sb,x+w-1,y+1,1,h-2,rgb,a);
    }

    private static void classic(SpriteBatch sb,int x,int y,int w,int h,float a) {
        rect(sb,x,y,w,h,0x333333,a);
        frame(sb,x,y,w,h,0x171717,a);
    }

    private static void skin(SpriteBatch sb,NinePatch patch,int edge,int x,int y,int w,int h,int rgb,float a) {
        if (patch != null && w >= edge*2 && h >= edge*2) {
            sb.setColor(1,1,1,a);
            patch.draw(sb,x,-y-h,w,h);
        } else {
            rect(sb,x,y,w,h,rgb,a);
        }
    }

    public static void drawSteelBar(SpriteBatch sb, int x, int y, int w, int h, float alpha) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            if (!enabled || !hud) {
                classic(sb,x,y,w,h,clamp(alpha));
                return;
            }
            if (w < 1 || h < 1) return;
            float a = clamp(alpha);
            skin(sb, steel, 18, x,y,w,h, 0x293238,a);
            rect(sb,x,y,w,1,0xC2D0D5,.34f*a);
            rect(sb,x,y+h-1,w,1,BRASS,brass*a);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    public static void drawNavButton(SpriteBatch sb, int x, int y, int w, int h, boolean active, boolean hovered) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            if (!enabled || !hud) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            if (w < 4 || h < 4) return;
            skin(sb,nav,14,x,y,w,h,0x344047,1);
            if (hovered) rect(sb,x,y,w,h,0xFFF1C8,.12f);
            if (active) {
                rect(sb,x,y+h-4,w,4,BRASS,.28f*brass);
                rect(sb,x,y+h-2,w,2,GOLD,brass);
            }
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    public static void drawArmyCard(SpriteBatch sb, int x, int y, int w, int h, boolean selected) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            if (!enabled || !dock) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            if (w < 2 || h < 2) return;
            skin(sb,army,18,x,y,w,h,0x252E32,1);
            int size = Math.min(w,h)-8;
            rect(sb,x+4,y+4,size,size,0x101619,.72f);
            frame(sb,x+4,y+4,size,size,BRASS,brass);
            frame(sb,x,y,w,h,selected ? GOLD : 0x111719,selected ? 1 : .8f);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    public static void drawEmptyArmyCard(SpriteBatch sb, int x, int y, int w, int h) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            if (!enabled || !dock) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            if (w < 2 || h < 2) return;
            rect(sb,x,y,w,h,0x161C20,1);
            frame(sb,x,y,w,h,0x080C0F,1);
            rect(sb,x+1,y+h-2,w-2,1,0x859399,.32f);
            frame(sb,x+2,y+2,w-4,h-4,BRASS,.38f*brass);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    public static void drawTurnButton(SpriteBatch sb, int x, int y, int w, int h, boolean pressed) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            if (!enabled || !turns) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            if (w < 2 || h < 2) return;
            skin(sb,turn,14,x,y,w,h,0x465438,1);
            rect(sb,x,y,w,h,pressed ? 0x060C05 : 0x697D45,pressed ? .34f : .12f);
            frame(sb,x,y,w,h,BRASS,brass);
            rect(sb,x+1,y+1,w-2,1,pressed ? 0 : GOLD,.48f);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    public static void drawFuelGauge(SpriteBatch sb, int x, int y, int w, int h, float ratio, int state) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            // 0 normal, 1 low, 2 depleted. The caller supplies the state.
            int fill = state == 2 ? 0x9C3535 : state == 1 ? 0xB87D2B : 0x3D7A52;
            if (!enabled || !fuel) {
                classic(sb,x,y,w,h,1f);
                if (w > 2 && h > 2) {
                    rect(sb,x+1,y+1,Math.round((w-2)*clamp(ratio)),h-2,fill,1);
                }
                return;
            }
            if (w < 4 || h < 4) return;
            rect(sb,x,y,w,h,0x192126,1);
            rect(sb,x+2,y+2,Math.round((w-4)*clamp(ratio)),h-4,fill,1);
            rect(sb,x+1,y+1,w-2,1,0x070C0E,.91f);
            frame(sb,x,y,w,h,BRASS,brass);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    public static void drawAlertPill(SpriteBatch sb, int x, int y, int w, int h, int severity) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            if (!enabled || !hud) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            if (w < 5 || h < 3) return;
            int lamp = severity >= 2 ? 0xD84A39 : 0xE4AE41;
            rect(sb,x,y,w,h,0x242C31,1);
            frame(sb,x,y,w,h,BRASS,.7f*brass);
            rect(sb,x+1,y+1,w-2,1,lamp,1);
            rect(sb,x+1,y+1,3,h-2,lamp,1);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    public static void drawOutlineTab(SpriteBatch sb, int x, int y, int w, int h, boolean expanded) {
        if (sb == null) return;
        SAVED.set(sb.getColor());
        try {
            load();
            if (!enabled || !hud) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            if (w < 4 || h < 4) return;
            skin(sb,nav,14,x,y,w,h,0x303A40,1);
            frame(sb,x,y,w,h,BRASS,brass);
            rect(sb,x+2,y+2,2,h-4,expanded ? GOLD : BRASS,brass);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }
}
