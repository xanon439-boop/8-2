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
        BTN_HUD_NORMAL=32, BTN_HUD_WIDE=33, ARMY_BADGE_BG=34,
        CMD_BAR_BG=35, CMD_FRONT_OFF=36, CMD_FRONT_ON=37, CMD_ATTACK_OFF=38,
        CMD_ATTACK_ON=39, CMD_PLAY_OFF=40, CMD_PLAY_ON=41, CMD_STOP_OFF=42,
        CMD_STOP_ON=43, CMD_STANCE_CAUTIOUS=44, CMD_STANCE_BALANCED=45, CMD_STANCE_AGGRESSIVE=46,
        CMD_FILL=47, CMD_CLEAR=48, CMD_SELECT=49, CMD_MORE=50,
        TOP_POLITICS=51, TOP_FOCUS=52, TOP_RESEARCH=53, TOP_DIPLOMACY=54,
        TOP_TRADE=55, TOP_CONSTRUCTION=56, TOP_PRODUCTION=57, TOP_ARMY=58,
        TOP_NAVY=59, DRAWER_HEADER=60, DRAWER_CARD=61, DRAWER_CLOSE=62,
        PANEL_METAL=63;
    private static final String[] NAMES={
        "hoi4_ui/panel_top.png", "hoi4_ui/panel_functions.png", "hoi4_ui/panel_clock.png",
        "hoi4_ui/panel_modes.png", "hoi4_ui/flag_frame.png", "hoi4_ui/clock_minus.png",
        "hoi4_ui/clock_pause.png", "hoi4_ui/clock_play.png", "hoi4_ui/clock_plus.png",
        "hoi4_ui/speed_on.png", "hoi4_ui/speed_off.png", "hoi4_ui/tension_globe.png",
        "hoi4_ui/army_card.png", "hoi4_ui/alert_default.png", "hoi4_ui/panel_stats.png",
        "hoi4_ui/action_normal.png", "hoi4_ui/action_selected.png", "hoi4_ui/alert_frame.png",
        "hoi4_ui/army_selected.png", "hoi4_ui/army_add.png", "hoi4_ui/mm_pol_off.png",
        "hoi4_ui/mm_pol_on.png", "hoi4_ui/mm_dip_off.png", "hoi4_ui/mm_dip_on.png",
        "hoi4_ui/mm_sup_off.png", "hoi4_ui/mm_sup_on.png", "hoi4_ui/mm_ter_off.png",
        "hoi4_ui/mm_ter_on.png", "hoi4_ui/mm_rail_off.png", "hoi4_ui/mm_rail_on.png",
        "hoi4_ui/panel_mapmode_bg.png", "hoi4_ui/panel_date_overlay.png", "hoi4_ui/btn_hud_normal.png",
        "hoi4_ui/btn_hud_wide.png", "hoi4_ui/army_badge_bg.png", "hoi4_ui/cmd/bar_bg.png",
        "hoi4_ui/cmd/front_off.png", "hoi4_ui/cmd/front_on.png", "hoi4_ui/cmd/attack_off.png",
        "hoi4_ui/cmd/attack_on.png", "hoi4_ui/cmd/play_off.png", "hoi4_ui/cmd/play_on.png",
        "hoi4_ui/cmd/stop_off.png", "hoi4_ui/cmd/stop_on.png", "hoi4_ui/cmd/stance_cautious.png",
        "hoi4_ui/cmd/stance_balanced.png", "hoi4_ui/cmd/stance_aggressive.png", "hoi4_ui/cmd/fill.png",
        "hoi4_ui/cmd/clear.png", "hoi4_ui/cmd/select_all.png", "hoi4_ui/cmd/more.png",
        "hoi4_ui/top/politics.png", "hoi4_ui/top/focus.png", "hoi4_ui/top/research.png",
        "hoi4_ui/top/diplomacy.png", "hoi4_ui/top/trade.png", "hoi4_ui/top/construction.png",
        "hoi4_ui/top/production.png", "hoi4_ui/top/army.png", "hoi4_ui/top/navy.png",
        "hoi4_ui/drawer/panel_header.png", "hoi4_ui/drawer/panel_card.png", "hoi4_ui/drawer/close.png",
        "hoi4_ui/panel_metal.png"
    };
    private static final String[] LEGACY=new String[NAMES.length];
    static {
        for(int i=0;i<NAMES.length;i++) {
            LEGACY[i]="UI/hoi4_hud/"+NAMES[i].substring(NAMES[i].lastIndexOf('/')+1);
        }
    }
    private static final Texture[] cache=new Texture[NAMES.length];
    private static final boolean[] checked=new boolean[NAMES.length];
    private static final int[] retryCount=new int[NAMES.length];
    private static final long[] nextRetryNs=new long[NAMES.length];
    private static long contextGeneration;
    private static final Color saved=new Color();
    private static Object ownerApp, ownerGl;

    private static void checkContext() {
        if(ownerApp==Gdx.app && ownerGl==Gdx.gl) return;
        clear(false);
        ownerApp=Gdx.app;
        ownerGl=Gdx.gl;
    }

    /** Both entry points share the same per-slot retry budget. */
    public static Texture tex(int slot) {
        return texture(slot);
    }

    public static Texture texture(int slot) {
        checkContext();
        return lookup(slot);
    }

    private static Texture lookup(int slot) {
        if(slot<0 || slot>=NAMES.length) return null;
        if(!checked[slot] && Gdx.files!=null && Gdx.gl!=null) {
            if(retryCount[slot]>0 && System.nanoTime()-nextRetryNs[slot]<0L) return null;
            boolean failed=false;
            Texture t=null;
            try {
                t=load(NAMES[slot]);
            } catch(RuntimeException unavailable) {
                failed=true;
            }
            if(t==null) try {
                t=load(LEGACY[slot]);
            } catch(RuntimeException unavailable) {
                failed=true;
            }
            cache[slot]=t;
            if(t==null && failed && retryCount[slot]<4) {
                retryCount[slot]++;
                nextRetryNs[slot]=System.nanoTime()+1_500_000_000L;
            } else {
                checked[slot]=true;
            }
        }
        return cache[slot];
    }

    private static Texture load(String path) {
        FileHandle file=Gdx.files.internal(path);
        return file.exists()?new Texture(file):null;
    }

    /** Resume between batches. Never delete handles belonging to a previous GL owner. */
    public static void invalidateGl() {
        clear(false);
    }

    public static void dispose() {
        clear(ownerApp!=null && ownerApp==Gdx.app && ownerGl!=null && ownerGl==Gdx.gl);
    }

    private static void clear(boolean disposeTextures) {
        ownerApp=ownerGl=null;
        contextGeneration++;
        for(int i=0;i<cache.length;i++) {
            Texture t=cache[i];
            cache[i]=null;
            checked[i]=false;
            retryCount[i]=0;
            nextRetryNs[i]=0L;
            if(disposeTextures && t!=null) try {
                int handle=t.getTextureObjectHandle();
                if(handle!=0 && Gdx.gl.glIsTexture(handle)) t.dispose();
            } catch(RuntimeException ignored) {}
        }
    }

    public static void reload() {
        dispose();
        for(int i=0;i<NAMES.length;i++) texture(i);
    }

    private static final int[] fitRect=new int[4];

    /** Top-left coordinates. Invalid dimensions yield an empty rectangle at the box origin. */
    public static void computeFitRect(int srcW,int srcH,int boxX,int boxY,int boxW,int boxH,int[] out4) {
        if(out4==null || out4.length<4) return;
        if(srcW<=0 || srcH<=0 || boxW<=0 || boxH<=0) {
            out4[0]=boxX;
            out4[1]=boxY;
            out4[2]=out4[3]=0;
            return;
        }
        float scale=Math.min((float)boxW/srcW,(float)boxH/srcH);
        int dw=Math.max(1,Math.min(boxW,Math.round(srcW*scale)));
        int dh=Math.max(1,Math.min(boxH,Math.round(srcH*scale)));
        out4[0]=boxX+(boxW-dw)/2;
        out4[1]=boxY+(boxH-dh)/2;
        out4[2]=dw;
        out4[3]=dh;
    }

    public static int topEntrySlotForLabel(String label) {
        if ("政治".equals(label)) return TOP_POLITICS;
        if ("国策".equals(label)) return TOP_FOCUS;
        if ("科研".equals(label)) return TOP_RESEARCH;
        if ("外交".equals(label)) return TOP_DIPLOMACY;
        if ("贸易".equals(label)) return TOP_TRADE;
        if ("建设".equals(label)) return TOP_CONSTRUCTION;
        if ("生产".equals(label)) return TOP_PRODUCTION;
        if ("陆军".equals(label)) return TOP_ARMY;
        if ("海军".equals(label)) return TOP_NAVY;
        return -1;
    }

    public static boolean drawTopEntryIconByLabel(SpriteBatch batch, String label, int x, int y, int w, int h) {
        if (batch == null || w <= 0 || h <= 0) return false;
        int slot = topEntrySlotForLabel(label);
        if (slot < 0) return false;
        return drawIconFit(batch, slot, x, y, w, h, 1f);
    }

    public static boolean drawIconFit(SpriteBatch batch,int id,int x,int y,int w,int h,float alpha) {
        if(batch==null || w<=0 || h<=0 || !(alpha>0f)) return false;
        saved.set(batch.getColor());
        try {
            Texture t=tex(id);
            if(t==null) return false;
            computeFitRect(t.getWidth(),t.getHeight(),x,y,w,h,fitRect);
            if(fitRect[2]<=0 || fitRect[3]<=0) return false;
            Image p=ImageManager.getImage(Images.pix255_255_255);
            batch.setColor(1f,1f,1f,Math.min(1f,alpha));
            batch.draw(t,fitRect[0],-fitRect[1]-fitRect[3]-(p==null?1:p.getHeight()),fitRect[2],fitRect[3]);
            return true;
        } catch(RuntimeException unavailable) {
            return false;
        } finally {
            batch.setColor(saved);
        }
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
            if(p==null || slot>=CMD_BAR_BG) return false;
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
