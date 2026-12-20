package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Render thread only. Slot IDs index both positive and negative cache entries. */
public final class HudSkin399s43 {
    private HudSkin399s43() {}
    public static final int PANEL_TOP=0, PANEL_FUNCTIONS=1, PANEL_CLOCK=2, PANEL_MODES=3,
        FLAG_FRAME=4, CLOCK_MINUS=5, CLOCK_PAUSE=6, CLOCK_PLAY=7, CLOCK_PLUS=8,
        SPEED_ON=9, SPEED_OFF=10, TENSION_GLOBE=11, ARMY_CARD=12, ALERT_DEFAULT=13,
        PANEL_STATS=14, ACTION_NORMAL=15, ACTION_SELECTED=16, ALERT_FRAME=17,
        ARMY_SELECTED=18, ARMY_ADD=19;
    private static final String[] NAMES={
        "panel_top.png","panel_functions.png","panel_clock.png","panel_modes.png",
        "flag_frame.png","clock_minus.png","clock_pause.png","clock_play.png","clock_plus.png",
        "speed_on.png","speed_off.png","tension_globe.png","army_card.png","alert_default.png",
        "panel_stats.png","action_normal.png","action_selected.png","alert_frame.png",
        "army_selected.png","army_add.png"
    };
    private static final Texture[] cache=new Texture[NAMES.length];
    private static final boolean[] checked=new boolean[NAMES.length];
    private static final boolean[] deferred=new boolean[NAMES.length];
    private static final Color saved=new Color();

    public static Texture texture(int slot) {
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
        for(int i=0;i<cache.length;i++) {
            Texture t=cache[i];
            cache[i]=null;
            checked[i]=false;
            deferred[i]=false;
            if(t!=null) try { t.dispose(); } catch(RuntimeException ignored) {}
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
            // Only explicit texture requests or a rebuild retry a failed load.
            Texture t=slot>=0 && slot<deferred.length && deferred[slot] ? null : texture(slot);
            Image p=ImageManager.getImage(Images.pix255_255_255);
            if(t!=null) {
                sb.setColor(1f,1f,1f,1f);
                // Match Image.draw's inverted Y and source-height offset.
                sb.draw(t,x,-y-h-(p==null?1:p.getHeight()),w,h);
                return true;
            }
            if(p==null) return false;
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
