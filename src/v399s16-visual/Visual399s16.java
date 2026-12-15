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
    private static final int BRASS = 0xAA8A52, GOLD = 0xEDD194;
    private static final int STEEL = 0x24303A, SEAM = 0x0D151C, GLINT = 0xB9CBD3;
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

    private static boolean fits(NinePatch patch, int w, int h) {
        return patch != null && w >= 12 && h >= 12;
    }

    private static void metal(SpriteBatch sb,int x,int y,int w,int h,int rgb,float a) {
        rect(sb,x,y,w,h,rgb,a);
        if (w >= 4 && h >= 4) {
            rect(sb,x,y,w,h/3,GLINT,.065f*a);
            rect(sb,x,y+h-h/3,w,h/3,SEAM,.32f*a);
            rect(sb,x,y+h-1,w,1,SEAM,.85f*a);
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
            skin(sb,steel,18,x,y,w,h,STEEL,a);
            rect(sb,x,y,w,1,GLINT,.24f*a);
            // CommandHud326.band draws its own seam on the final row.
            if (h >= 3) rect(sb,x,y+h-2,w,1,BRASS,brass*a);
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
            if (!enabled || !hud || w < 4 || h < 4) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            skin(sb,nav,14,x,y,w,h,STEEL,1);
            if (hovered) {
                rect(sb,x+1,y+1,w-2,h-2,GLINT,.12f);
                frame(sb,x,y,w,h,GLINT,.52f);
            }
            if (active) {
                rect(sb,x+1,y+1,w-2,h-2,BRASS,.17f*brass);
                rect(sb,x+1,y+h-3,w-2,2,BRASS,brass);
                rect(sb,x+1,y+h-2,w-2,1,GOLD,brass);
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
            skin(sb,army,18,x,y,w,h,STEEL,1);
            frame(sb,x,y,w,h,selected ? GOLD : SEAM,selected ? brass : .58f);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
        }
    }

    // Command376 owns portraits, labels, selection and the group color. Match
    // the original two-pixel strip, including its gold default for group tabs.
    public static boolean drawArmyCardPlate(SpriteBatch sb, int x, int y, int w, int h, Color accent) {
        if (sb == null || !sb.isDrawing() || w <= 0 || h <= 0) return false;
        SAVED.set(sb.getColor());
        try {
            try {
                load();
                if (enabled && dock && fits(army,w,h)) {
                    skin(sb,army,18,x,y,w,h,STEEL,1);
                    frame(sb,x,y,w,h,BRASS,.70f*brass);
                    Image white = ImageManager.getImage(Images.pix255_255_255);
                    if (accent == null) sb.setColor(196f/255f,165f/255f,100f/255f,1f);
                    else sb.setColor(accent);
                    white.draw(sb,x+1,y-white.getHeight(),w-2,2);
                    return true;
                }
            } catch (Exception unavailable) {
                sb.setColor(SAVED);
            }
            return GameUiPolish399s9.drawArmyCardPlate(sb,x,y,w,h,accent);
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
            rect(sb,x,y,w,h,0x151F28,1);
            if (w < 4 || h < 4) return;
            // FormationDockUi draws the plus in the right lane and owns the portrait.
            int lane = Math.max(18,h/3);
            if (w >= lane+12) {
                rect(sb,x+w-lane,y+1,lane-1,h-2,STEEL,1);
                rect(sb,x+w-lane,y+2,1,h-4,BRASS,.42f*brass);
            }
            frame(sb,x,y,w,h,SEAM,1);
            rect(sb,x+1,y+1,w-2,1,0x050A0F,.72f);
            rect(sb,x+1,y+h-2,w-2,1,GLINT,.32f);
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
            if (!enabled || !turns || !fits(turn,w,h)) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            skin(sb,turn,14,x,y,w,h,0x465438,1);
            if (pressed) rect(sb,x+1,y+1,w-2,h-2,0x050B06,.32f);
            frame(sb,x,y,w,h,BRASS,brass);
            rect(sb,x+2,y+2,w-4,1,pressed ? SEAM : GOLD,pressed ? .84f : .46f*brass);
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
            int fill = state == 2 ? 0x8C3933 : state == 1 ? 0x895A26 : 0x34654D;
            if (!enabled || !fuel || w < 4 || h < 4) {
                classic(sb,x,y,w,h,1f);
                if (w > 2 && h > 2) {
                    rect(sb,x+1,y+1,Math.round((w-2)*clamp(ratio)),h-2,fill,1);
                }
                return;
            }
            int light = state == 2 ? 0xEA7762 : state == 1 ? 0xE8AC53 : 0x91C6A2;
            int pad = w >= 8 && h >= 8 ? 2 : 1;
            int track = w-pad*2;
            int filled = Math.round(track*clamp(ratio));
            rect(sb,x,y,w,h,SEAM,1);
            rect(sb,x+pad,y+pad,filled,h-pad*2,fill,1);
            rect(sb,x+pad,y+pad,filled,1,light,.72f);
            // Keep the warning visible even at zero fuel. Ticks stay below the text.
            frame(sb,x,y,w,h,state == 0 ? BRASS : light,state == 0 ? .73f*brass : .90f);
            if (track >= 36 && h >= 12) {
                for (int i=1; i<4; i++) {
                    rect(sb,x+pad+track*i/4,y+h-3,1,2,GLINT,.58f);
                }
            }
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
            if (!enabled || !hud || w < 5 || h < 3) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            int lamp = severity >= 2 ? 0xEB6852 : 0xE4AE52;
            metal(sb,x,y,w,h,STEEL,1);
            frame(sb,x,y,w,h,SEAM,1);
            rect(sb,x+1,y+1,w-2,1,lamp,.76f);
            rect(sb,x,y+1,2,h-2,lamp,1);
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
            if (!enabled || !hud || !fits(nav,w,h)) {
                classic(sb,x,y,w,h,1f);
                return;
            }
            skin(sb,nav,14,x,y,w,h,STEEL,1);
            frame(sb,x,y,w,h,BRASS,brass);
            rect(sb,x+2,y+2,1,h-4,expanded ? GOLD : BRASS,brass);
        } catch (Exception ignored) {
            // Optional HUD decoration.
        } finally {
            sb.setColor(SAVED);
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
        if (sb == null || w <= 0 || h <= 0) return;
        SAVED.set(sb.getColor());
        try {
            load();
            boolean active = tint == AdaptiveUi$Theme.ACTIVE;
            if (enabled && (isTurn ? turns : hud) && fits(isTurn ? turn : nav,w+2,h+2)) {
                if (active) rect(sb,x,y,w,h/3,GOLD,.075f*brass);
                return;
            }
            // Reproduce CampaignSkin.surface without building tile paths per frame.
            Image tile = ArmyDesk.loadImage(active ? "UI/command/brass.png" : "UI/command/slate.png");
            if (tile == null) tile = ImageManager.getImage(active ? Images.btnh_menu_h : Images.btn_menu_h);
            if (tile != null && tint != null) {
                sb.setColor(.65f+.35f*tint.r,.65f+.35f*tint.g,.65f+.35f*tint.b,tint.a);
                tile.draw(sb,x,y-tile.getHeight(),w,h);
            }
        } catch (Exception ignored) {
            // The classic dark underlay remains if a fallback image is unavailable.
        } finally {
            sb.setColor(SAVED);
        }
    }
}
