package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Render thread only. Slot IDs index both positive and negative cache entries. */
public final class HudSkin399s43 {
    private HudSkin399s43() {}

    public static void rethemeColor(Color c) {
        if (c == null) return;
        if (c.b > c.r + 0.02f && c.b >= c.g && c.r < 0.42f && c.b < 0.56f) {
            float lum = c.r * 0.30f + c.g * 0.50f + c.b * 0.20f;
            c.r = lum * 0.88f;
            c.g = lum * 0.94f;
            c.b = lum * 0.96f;
        }
    }

    public static final int PANEL_TOP=0, PANEL_FUNCTIONS=1, PANEL_CLOCK=2, PANEL_MODES=3,
        FLAG_FRAME=4, CLOCK_MINUS=5, CLOCK_PAUSE=6, CLOCK_PLAY=7, CLOCK_PLUS=8,
        SPEED_ON=9, SPEED_OFF=10, TENSION_GLOBE=11, ARMY_CARD=12, ALERT_DEFAULT=13,
        PANEL_STATS=14, ACTION_NORMAL=15, ACTION_SELECTED=16, ALERT_FRAME=17,
        ARMY_SELECTED=18, ARMY_ADD=19,
        MM_POL_OFF=20, MM_POL_ON=21, MM_DIP_OFF=22, MM_DIP_ON=23,
        MM_SUP_OFF=24, MM_SUP_ON=25, MM_TER_OFF=26, MM_TER_ON=27,
        MM_RAIL_OFF=28, MM_RAIL_ON=29, PANEL_MAPMODE_BG=30, PANEL_DATE_OVERLAY=31,
        BTN_HUD_NORMAL=32, BTN_HUD_WIDE=33, ARMY_BADGE_BG=34;
    private static final String[] NAMES={
        "panel_top.png","panel_functions.png","panel_clock.png","panel_modes.png",
        "flag_frame.png","clock_minus.png","clock_pause.png","clock_play.png","clock_plus.png",
        "speed_on.png","speed_off.png","tension_globe.png","army_card.png","alert_default.png",
        "panel_stats.png","action_normal.png","action_selected.png","alert_frame.png",
        "army_selected.png","army_add.png",
        "mm_pol_off.png","mm_pol_on.png","mm_dip_off.png","mm_dip_on.png",
        "mm_sup_off.png","mm_sup_on.png","mm_ter_off.png","mm_ter_on.png",
        "mm_rail_off.png","mm_rail_on.png","panel_mapmode_bg.png","panel_date_overlay.png",
        "btn_hud_normal.png","btn_hud_wide.png","army_badge_bg.png"
    };
    private static final Texture[] cache=new Texture[NAMES.length];
    private static final boolean[] checked=new boolean[NAMES.length];
    private static final boolean[] deferred=new boolean[NAMES.length];
    private static final Color saved=new Color();
    private static Object ownerApp, ownerGl;

    private static void checkContext() {
        if(ownerApp==Gdx.app && ownerGl==Gdx.gl) return;
        clear(false);
        ownerApp=Gdx.app;
        ownerGl=Gdx.gl;
    }

    /** Render-time lookup. Only explicit texture requests or a rebuild retry failed loads. */
    public static Texture tex(int slot) {
        checkContext();
        return slot>=0 && slot<deferred.length && !deferred[slot] ? lookup(slot) : null;
    }

    public static Texture texture(int slot) {
        checkContext();
        return lookup(slot);
    }

    private static Texture lookup(int slot) {
        if(slot<0 || slot>=NAMES.length) return null;
        if(!checked[slot] && Gdx.files!=null && Gdx.gl!=null) {
            try {
                String name=NAMES[slot];
                FileHandle file=Gdx.files.internal("UI/hoi4_hud/" + name);
                deferred[slot]=false;
                if(!file.exists()) {
                    checked[slot]=true;
                    return null;
                }
                cache[slot]=new Texture(file);
                checked[slot]=true;
            } catch(RuntimeException invalidAsset) {
                cache[slot]=null;
                checked[slot]=false;
                deferred[slot]=true;
            }
        }
        return cache[slot];
    }

    /** Call between batches to invalidate missing slots as well as loaded textures. */
    public static void dispose() {
        clear(ownerApp==Gdx.app && ownerGl==Gdx.gl && ownerGl!=null);
        ownerApp=ownerGl=null;
    }

    private static void clear(boolean release) {
        for(int i=0;i<cache.length;i++) {
            Texture t=cache[i];
            cache[i]=null;
            checked[i]=false;
            deferred[i]=false;
            if(release && t!=null) try { t.dispose(); } catch(RuntimeException ignored) {}
        }
    }

    public static void reload() {
        dispose();
        for(int i=0;i<NAMES.length;i++) texture(i);
    }

    private static void fill(SpriteBatch sb,Image pixel,int x,int y,int w,int h,int rgb) {
        if(w<=0 || h<=0) return;
        sb.setColor((rgb>>16)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1f);
        pixel.draw(sb,x,y,w,h);
    }

    /** Top-left game coordinates. False lets the caller overlay native icon glyphs. */
    public static boolean draw(SpriteBatch sb,int slot,int x,int y,int w,int h) {
        if(sb==null || w<=0 || h<=0) return false;
        saved.set(sb.getColor());
        try {
            Texture t=tex(slot);
            Image p=ImageManager.getImage(Images.pix255_255_255);
            if(t!=null) {
                sb.setColor(1f,1f,1f,1f);
                // Match Image.draw's inverted Y and source-height offset.
                sb.draw(t,x,-y-h-(p==null?1:p.getHeight()),w,h);
                return true;
            }
            if(p==null) return false;
            if(slot==PANEL_MAPMODE_BG) {
                sb.setColor(.10f,.13f,.16f,.88f);
                p.draw(sb,x,y,w,h);
                if(w>=4 && h>=4) {
                    fill(sb,p,x+1,y+1,w-2,1,0xb49760);
                    fill(sb,p,x+1,y+h-2,w-2,1,0xb49760);
                    fill(sb,p,x+1,y+2,1,h-4,0xb49760);
                    fill(sb,p,x+w-2,y+2,1,h-4,0xb49760);
                }
                return false;
            }
            if(slot==SPEED_ON || slot==SPEED_OFF) {
                fill(sb,p,x,y,w,h,slot==SPEED_ON?0xb4bd70:0x363e40);
                return false;
            }
            boolean selected=slot==ACTION_SELECTED || slot==ARMY_SELECTED;
            int rim=selected?0xe6c583:slot==ARMY_CARD || slot==PANEL_MODES?0x858959:0xb49760;
            fill(sb,p,x,y,w,1,0xd3ba83);
            fill(sb,p,x,y+h-1,w,1,0x544936);
            fill(sb,p,x,y,1,h,rim);
            fill(sb,p,x+w-1,y,1,h,rim);
            if(slot!=FLAG_FRAME) {
                fill(sb,p,x+1,y+1,w-2,h-2,0x191e23);
                fill(sb,p,x+2,y+2,w-4,h-4,selected?0x625039:0x272b2c);
                fill(sb,p,x+2,y+2,w-4,(h-4)/3,selected?0x80683f:0x353a3b);
                if(h>=6) fill(sb,p,x+2,y+h-3,w-4,1,0x49504b);
            }
            return false;
        } catch(RuntimeException unavailable) {
            return false;
        } finally {
            sb.setColor(saved);
        }
    }
}
