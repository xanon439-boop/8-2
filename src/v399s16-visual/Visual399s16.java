package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

public final class Visual399s16 {
    private static final String ROOT = "UI/v399s16_visual/";
    private static final int BRASS = 0x9E8452, OLIVE = 0x737E53;
    private static final int STEEL = 0x2B333A, IRON = 0x1E2429, SEAM = 0x0D1012, GLINT = 0x929895;
    private static boolean loaded, enabled = true, hud = true, dock = true, turns = true, fuel = true;
    private static float brass = .92f;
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
            texture.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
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
    }

    private static boolean begin(SpriteBatch sb,int w,int h) {
        try {
            if (sb == null || w <= 0 || h <= 0 || !sb.isDrawing()) return false;
            SAVED.set(sb.getColor());
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static void restore(SpriteBatch sb) {
        try { sb.setColor(SAVED); } catch (RuntimeException ignored) {}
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
        rect(sb,x,y,w,h,IRON,a);
        frame(sb,x,y,w,h,SEAM,a);
    }

    private static boolean fits(NinePatch patch, int w, int h) {
        return patch != null && w >= 12 && h >= 12;
    }

    private static void metal(SpriteBatch sb,int x,int y,int w,int h,int rgb,float a) {
        // Non-overlapping bands keep translucent panels at the requested alpha.
        int rows = Math.min(h,12);
        for (int i=0; i<rows; i++) {
            int start = h*i/rows;
            int end = h*(i+1)/rows;
            int shade = i*13/Math.max(1,rows-1);
            rect(sb,x,y+start,w,end-start,rgb-shade*0x010101,a);
        }
    }

    private static void plate(SpriteBatch sb,int slot,int x,int y,int w,int h,float a) {
        if (a <= 0) return;
        boolean textured = false;
        if (a == 1f && w >= 4 && h >= 4) {
            try {
                // HudSkin accounts for Image.draw's offset. Our rect uses raw batch coordinates.
                Image white = ImageManager.getImage(Images.pix255_255_255);
                int offset = white == null ? 1 : white.getHeight();
                textured = HudSkin399s43.draw(sb,slot,x,y-offset,w,h);
            } catch (RuntimeException unavailable) {
                // Repaint the full area, including any partial fallback rim.
            }
        }
        if (textured) rect(sb,x,y,w,h,SEAM,.22f);
        else metal(sb,x,y,w,h,STEEL,a);
        frame(sb,x,y,w,h,SEAM,a);
        if (h >= 4) rect(sb,x+1,y+1,w-2,1,GLINT,.28f*a);
    }

    private static void card(SpriteBatch sb,int x,int y,int w,int h,int slot) {
        plate(sb,slot,x,y,w,h,1f);
        if (w < 10 || h < 10) return;
        if (slot == HudSkin399s43.ARMY_SELECTED) {
            rect(sb,x+1,y+1,w-2,h-2,OLIVE,.23f);
            frame(sb,x+1,y+1,w-2,h-2,BRASS,.80f*brass);
        }
        for (int i=0; i<2; i++) {
            int left = i == 0 ? x+2 : x+w-4;
            rect(sb,left,y+h-4,2,2,SEAM,.94f);
            rect(sb,left,y+h-4,2,1,GLINT,.57f);
        }
    }

    private static void skin(SpriteBatch sb,NinePatch patch,int edge,int x,int y,int w,int h,int rgb,float a) {
        if (!fits(patch,w,h)) {
            metal(sb,x,y,w,h,rgb,a);
            return;
        }
        // Keep the source cuts. Scale just the destination rims on shallow bars,
        // reserving a center strip and resetting all four sizes on every draw.
        int rim = Math.min(edge,(Math.min(w,h)-2)/2);
        patch.setLeftWidth(rim);
        patch.setRightWidth(rim);
        patch.setTopHeight(rim);
        patch.setBottomHeight(rim);
        sb.setColor(1,1,1,a);
        patch.draw(sb,x,-y-h,w,h);
    }

    public static void drawSteelBar(SpriteBatch sb, int x, int y, int w, int h, float alpha) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            if (!enabled || !hud) {
                classic(sb,x,y,w,h,clamp(alpha));
                return;
            }
            if (w < 1 || h < 1) return;
            float a = clamp(alpha);
            plate(sb,HudSkin399s43.PANEL_TOP,x,y,w,h,a);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    public static void drawNavButton(SpriteBatch sb, int x, int y, int w, int h, boolean active, boolean hovered) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            if (!enabled || !hud || w < 4 || h < 4) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            plate(sb,HudSkin399s43.PANEL_FUNCTIONS,x,y,w,h,1f);
            if (hovered || active) rect(sb,x+1,y+1,w-2,h-2,GLINT,active ? .16f : .09f);
            if (active) rect(sb,x+1,y+h-3,w-2,2,BRASS,brass);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    public static void drawArmyCard(SpriteBatch sb, int x, int y, int w, int h, boolean selected) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            if (!enabled || !dock) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            card(sb,x,y,w,h,selected ? HudSkin399s43.ARMY_SELECTED : HudSkin399s43.ARMY_CARD);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    // Command376 owns portraits, labels, selection and the group color. Match
    // the original two-pixel strip, including its brass default for group tabs.
    public static boolean drawArmyCardPlate(SpriteBatch sb, int x, int y, int w, int h, Color accent) {
        if (!begin(sb,w,h)) return false;
        try {
            load();
            if (!enabled || !dock) return GameUiPolish399s9.drawArmyCardPlate(sb,x,y,w,h,accent);
            Image white = ImageManager.getImage(Images.pix255_255_255);
            if (white == null || white.getTexture() == null || w < 3 || h < 2) return false;
            card(sb,x,y,w,h,HudSkin399s43.ARMY_CARD);
            if (accent == null) rect(sb,x+1,y,w-2,2,BRASS,brass);
            else {
                sb.setColor(accent);
                white.draw(sb,x+1,y-white.getHeight(),w-2,2);
            }
            return true;
        } catch (Exception unavailable) {
            return false;
        } finally {
            restore(sb);
        }
    }

    public static void drawEmptyArmyCard(SpriteBatch sb, int x, int y, int w, int h) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            if (!enabled || !dock) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            card(sb,x,y,w,h,HudSkin399s43.ARMY_ADD);
            // FormationDockUi owns the portrait and plus glyph.
            int lane = Math.max(18,h/3);
            if (w >= lane+12) rect(sb,x+w-lane,y+2,1,h-4,SEAM,.72f);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    public static void drawTurnButton(SpriteBatch sb, int x, int y, int w, int h, boolean pressed) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            if (!enabled || !turns) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            plate(sb,pressed ? HudSkin399s43.ACTION_SELECTED : HudSkin399s43.ACTION_NORMAL,x,y,w,h,1f);
            rect(sb,x+1,y+1,w-2,h-2,pressed ? SEAM : OLIVE,pressed ? .32f : .18f);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    public static void drawFuelGauge(SpriteBatch sb, int x, int y, int w, int h, float ratio, int state) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            // 0 normal, 1 low, 2 depleted. The caller supplies the state.
            int fill = state == 2 ? 0x853931 : state == 1 ? 0xAA702C : 0x627443;
            if (!enabled || !fuel || w < 4 || h < 4) {
                classic(sb,x,y,w,h,1f);
                if (w > 2 && h > 2) {
                    rect(sb,x+1,y+1,Math.round((w-2)*clamp(ratio)),h-2,fill,1);
                }
                return;
            }
            int light = state == 2 ? 0xC56653 : state == 1 ? 0xD39C51 : 0x9EAC78;
            int pad = w >= 8 && h >= 8 ? 2 : 1;
            int track = w-pad*2;
            int filled = Math.round(track*clamp(ratio));
            rect(sb,x,y,w,h,SEAM,1);
            rect(sb,x+pad,y+pad,filled,h-pad*2,fill,1);
            rect(sb,x+pad,y+pad,filled,1,light,.72f);
            // Keep the warning visible even at zero fuel. Ticks stay below the text.
            if (pad == 2) frame(sb,x+1,y+1,w-2,h-2,GLINT,.36f);
            if (state != 0) rect(sb,x,y,1,h,light,.94f);
            if (track >= 36 && h >= 12) {
                for (int i=1; i<4; i++) {
                    rect(sb,x+pad+track*i/4,y+h-3,1,2,GLINT,.58f);
                }
            }
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    public static void drawAlertPill(SpriteBatch sb, int x, int y, int w, int h, int severity) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            if (!enabled || !hud || w < 5 || h < 3) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            plate(sb,HudSkin399s43.PANEL_STATS,x,y,w,h,1f);
            rect(sb,x,y,w,1,BRASS,.81f*brass);
            rect(sb,x,y+h-1,w,1,BRASS,.67f*brass);
            if (severity >= 2) rect(sb,x,y+1,2,h-2,0x994339,1f);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    public static void drawOutlineTab(SpriteBatch sb, int x, int y, int w, int h, boolean expanded) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            if (!enabled || !hud) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            plate(sb,expanded ? HudSkin399s43.ACTION_SELECTED : HudSkin399s43.ACTION_NORMAL,x,y,w,h,1f);
            if (expanded) rect(sb,x+2,y+2,1,h-4,BRASS,brass);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            restore(sb);
        }
    }

    static void turnSurface(SpriteBatch sb, int x, int y, int w, int h, Color tint) {
        inset(sb,x,y,w,h,tint,true);
    }

    static void outlineSurface(SpriteBatch sb, int x, int y, int w, int h, Color tint) {
        inset(sb,x,y,w,h,tint,false);
    }

    // The cloned tab has already painted its full plate. This second call is
    // inset by one pixel and still carries the original CARD / ACTIVE color.
    private static void inset(SpriteBatch sb, int x, int y, int w, int h, Color tint, boolean isTurn) {
        if (!begin(sb,w,h)) return;
        try {
            load();
            boolean active = tint == AdaptiveUi$Theme.ACTIVE;
            if (enabled && (isTurn ? turns : hud) && active) {
                rect(sb,x,y,w,h,OLIVE,.15f);
                rect(sb,x,y+h-1,w,1,BRASS,brass);
            }
        } catch (Exception ignored) {
            // The classic dark underlay remains if a fallback image is unavailable.
        } finally {
            restore(sb);
        }
    }
}
