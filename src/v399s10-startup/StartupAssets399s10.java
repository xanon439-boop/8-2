package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupAssets399s10 {
    private StartupAssets399s10() {}

    private enum Asset {
        CREST("hoi4_startup_crest.png"), MENU_PANEL("hoi4_menu_panel.png"),
        DISPATCH_PAPER("hoi4_dispatch_paper.png"), LOADING_BAR("hoi4_loading_bar.png"),
        HUD_METAL("UI/hoi4_hud/panel_metal.png"), HUD_PAPER("UI/hoi4_hud/panel_paper.png"),
        HUD_ACCEPT("UI/hoi4_hud/btn_accept.png"), HUD_STEEL("UI/hoi4_hud/btn_steel.png");

        final String path;
        Texture texture;
        boolean attempted;

        Asset(String name) { path = name.startsWith("UI/") ? name : "UI/v399s9_panel/" + name; }

        Texture get() {
            if (!attempted) {
                if (Gdx.files == null || Gdx.gl == null) return null;
                attempted = true; // attempted + null caches a failed load until dispose.
                try {
                    texture = new Texture(Gdx.files.internal(path));
                    texture.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
                } catch (RuntimeException | LinkageError failed) {
                    release();
                }
            }
            return texture;
        }

        void release() {
            Texture old = texture;
            texture = null;
            try {
                if (old != null) old.dispose();
            } catch (RuntimeException | LinkageError ignored) {
                // Continue releasing the remaining textures after context loss.
            }
        }
    }

    public static void dispose() {
        for (Asset asset : Asset.values()) {
            asset.release();
            asset.attempted = false;
        }
    }

    private static final Color STEEL = new Color(0x1A232DFF), BRASS = new Color(0xB89B5EFF);
    private static final Color DARK = new Color(0x0C1219FF), BRONZE = new Color(0x695030FF);
    private static final Color GOLD = new Color(0xFFDA86FF), LIGHT = new Color(0x354553FF);
    private static final Color PAPER = new Color(0xE4D9C3FF), INK = new Color(0x523824FF);
    private static final Color WAX = new Color(0x872D28FF), GRAIN = new Color(0xFFFFFF0B);
    private static final Color TINT = new Color(), SAVED = new Color(), TEXT_BATCH = new Color();
    private static final Color FONT_COLOR = new Color();
    private static final GlyphLayout LAYOUT = new GlyphLayout();

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) AdaptiveUi$Theme.rect(b, x, y, w, h, c);
    }

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w < 1 || h < 1) return;
        rect(b,x,y,w,1,c);
        rect(b,x,y+h-1,w,1,c);
        rect(b,x,y+1,1,h-2,c);
        rect(b,x+w-1,y+1,1,h-2,c);
    }

    private static void steel(SpriteBatch b, int x, int y, int w, int h) {
        rect(b,x,y,w,h,STEEL);
        for (int i=2; i<h-2; i+=4) rect(b,x+2,y+i,w-4,1,GRAIN);
        frame(b,x,y,w,h,BRASS);
        frame(b,x+3,y+3,w-6,h-6,BRONZE);
        if (Math.min(w,h) < 14) return;
        for (int i=0; i<4; i++) {
            int u=x+((i&1)==0 ? 5 : w-6), v=y+(i<2 ? 5 : h-6);
            rect(b,u-2,v-2,5,5,DARK);
            rect(b,u-1,v-1,3,3,BRASS);
            rect(b,u-1,v-1,2,1,GOLD);
        }
    }

    // UI coordinates grow downwards. SpriteBatch takes the lower left corner.
    private static boolean image(SpriteBatch b, Asset asset, int x, int y, int w, int h) {
        Texture t=asset.get();
        if (t==null) return false;
        b.setColor(Color.WHITE);
        b.draw(t,x,-y-h,w,h,0,0,t.getWidth(),t.getHeight(),false,false);
        return true;
    }

    public static void drawVignette(SpriteBatch b, int w, int h, float alpha) {
        if (w<=0 || h<=0 || !(alpha>0)) return;
        SAVED.set(b.getColor());
        try {
            int n=Math.min(64,Math.min(w,h));
            for (int i=0; i<n; i++) {
                float f=1f-(i+0.5f)/n;
                TINT.set(0.01f,0.018f,0.03f,Math.min(1f,alpha)*f*f);
                int x=w*i/(3*n), y=h*i/(3*n);
                int dx=w*(i+1)/(3*n)-x, dy=h*(i+1)/(3*n)-y;
                rect(b,x,0,dx,h,TINT);
                rect(b,w-x-dx,0,dx,h,TINT);
                rect(b,0,y,w,dy,TINT);
                rect(b,0,h-y-dy,w,dy,TINT);
            }
        } finally { b.setColor(SAVED); }
    }

    public static void drawMenuPanel(SpriteBatch b, int x, int y, int w, int h) {
        if (w<=0 || h<=0) return;
        SAVED.set(b.getColor());
        try {
            Texture t=Asset.HUD_METAL.get();
            if (t==null) t=Asset.MENU_PANEL.get();
            if (t==null) { steel(b,x,y,w,h); return; }
            int tw=t.getWidth(), th=t.getHeight();
            int s=Math.min(40,Math.min(tw,th)/3), d=Math.min(s,Math.min(w,h)/2);
            b.setColor(Color.WHITE);
            for (int r=0; r<3; r++) {
                int sy=r==0 ? 0 : r==1 ? s : th-s;
                int dy=y+(r==0 ? 0 : r==1 ? d : h-d);
                int dh=r==1 ? h-2*d : d;
                for (int c=0; c<3; c++) {
                    int sx=c==0 ? 0 : c==1 ? s : tw-s;
                    int dx=x+(c==0 ? 0 : c==1 ? d : w-d);
                    int dw=c==1 ? w-2*d : d;
                    if (dw>0 && dh>0) b.draw(t,dx,-dy-dh,dw,dh,sx,sy,
                            c==1 ? tw-2*s : s,r==1 ? th-2*s : s,false,false);
                }
            }
        } finally { b.setColor(SAVED); }
    }

    // Return false so callers can retain their original button styles when missing.
    public static boolean drawHudButton(SpriteBatch b, int x, int y, int w, int h,
                                        boolean accept, boolean pressed) {
        if (w<=0 || h<=0) return false;
        Texture t=(accept ? Asset.HUD_ACCEPT : Asset.HUD_STEEL).get();
        if (t==null) return false;
        SAVED.set(b.getColor());
        try {
            b.setColor(pressed ? TINT.set(0.76f,0.76f,0.76f,1f) : Color.WHITE);
            b.draw(t,x,-y-h,w,h,0,0,t.getWidth(),t.getHeight(),false,false);
            return true;
        } finally { b.setColor(SAVED); }
    }

    public static void drawStartupCrest(SpriteBatch b, int x, int y, int w, int h,
                                        String title, String subtitle) {
        if (w<=0 || h<=0) return;
        SAVED.set(b.getColor());
        try {
            // The plate occupies pixels 164..353, 24..61 in the 512 x 128 crest.
            if (!image(b,Asset.CREST,x,y,w,h)) {
                for (int i=0; i<5; i++) {
                    int offset=w*(10+i)/48, span=w/3-offset;
                    int top=y+h*(4+i)/24;
                    rect(b,x+offset,top,span,h/32,BRASS);
                    rect(b,x+w-offset-span,top,span,h/32,BRASS);
                }
                steel(b,x+5*w/16,y+5*h/32,3*w/8,11*h/32);
            }
            boolean sub=subtitle!=null && !subtitle.isEmpty();
            int left=x+w/3, top=y+h/5, height=9*h/32;
            int main=sub ? height*3/5 : height;
            drawFittedText(b,title,left,top,w/3,main,1.6f,GOLD,true);
            if (sub) drawFittedText(b,subtitle,left,top+main,w/3,height-main,0.85f,PAPER,true);
        } finally { b.setColor(SAVED); }
    }

    public static void drawDispatchPaper(SpriteBatch b, int x, int y, int w, int h) {
        if (w<=0 || h<=0) return;
        SAVED.set(b.getColor());
        try {
            if (image(b,Asset.HUD_PAPER,x,y,w,h) || image(b,Asset.DISPATCH_PAPER,x,y,w,h)) return;
            rect(b,x,y,w,h,PAPER);
            frame(b,x,y,w,h,BRASS);
            frame(b,x+3,y+3,w-6,h-6,INK);
            frame(b,x+6,y+6,w-12,h-12,INK);
            int r=Math.min(24,Math.min(w,h)/12);
            for (int i=-r; i<=r && r>0; i++) {
                int a=(int)Math.sqrt(r*r-i*i);
                rect(b,x+w-2*r-a,y+2*r+i,2*a+1,1,WAX);
            }
        } finally { b.setColor(SAVED); }
    }

    public static void drawLoadingBar(SpriteBatch b, int x, int y, int w, int h, float progress) {
        if (w<=0 || h<=0) return;
        SAVED.set(b.getColor());
        try {
            if (!image(b,Asset.LOADING_BAR,x,y,w,h)) steel(b,x,y,w,h);
            int px=w/24, py=h/4, width=w-2*px, height=h-2*py;
            int fill=Math.round(width*Math.max(0f,Math.min(1f,progress)));
            int step=Math.max(4,width/40);
            for (int i=0; i<fill; i+=step) {
                float f=i/(float)Math.max(1,width-step);
                f=Math.min(1f,f);
                int len=Math.min(step-1,fill-i);
                TINT.set(1f-0.84f*f,0.66f+0.14f*f,0.16f+0.37f*f,1f);
                rect(b,x+px+i,y+py,len,height,TINT);
                TINT.lerp(Color.WHITE,0.45f);
                rect(b,x+px+i,y+py,len,Math.max(1,height/4),TINT);
            }
        } finally { b.setColor(SAVED); }
    }

    private static void card(SpriteBatch b, int x, int y, int w, int h,
                             boolean active, boolean hovered, boolean gold) {
        SAVED.set(b.getColor());
        try {
            rect(b,x,y,w,h,hovered ? LIGHT : STEEL);
            frame(b,x,y,w,h,active || hovered ? GOLD : gold ? BRASS : BRONZE);
            if (gold) frame(b,x+2,y+2,w-4,h-4,active ? BRASS : BRONZE);
            if (active) rect(b,x+1,y+1,w-2,1,GOLD);
        } finally { b.setColor(SAVED); }
    }

    public static void drawGoldCard(SpriteBatch b, int x, int y, int w, int h,
                                    boolean hovered, boolean active) {
        card(b,x,y,w,h,active,hovered,true);
    }

    public static void drawBrassBox(SpriteBatch b, int x, int y, int w, int h,
                                    boolean selected, boolean hovered) {
        card(b,x,y,w,h,selected,hovered,false);
    }

    public static void drawPillTab(SpriteBatch b, int x, int y, int w, int h, String label,
                                   boolean active, boolean hovered) {
        if (w<=0 || h<=0) return;
        SAVED.set(b.getColor());
        try {
            int r=Math.min(w,h)/2;
            Color body=active ? BRONZE : hovered ? LIGHT : STEEL;
            for (int i=0; i<h; i++) {
                int d=Math.max(0,r-1-Math.min(i,h-1-i));
                int inset=r-(int)Math.sqrt(r*r-d*d);
                rect(b,x+inset,y+i,w-2*inset,1,active && i<2 ? GOLD : i==h-1 ? BRONZE : body);
            }
            drawFittedText(b,label,x+r/2,y+2,w-r,h-4,1f,active ? GOLD : PAPER,true);
        } finally { b.setColor(SAVED); }
    }

    // Keep normalized startup labels across frames, including glyph substitutions.
    private static final String[] KEYS=new String[64], VALUES=new String[64];
    private static int next;

    private static String normalized(String text) {
        for (int i=0; i<KEYS.length; i++) {
            if (text.equals(KEYS[i])) return VALUES[i];
        }
        int slot=next;
        next=(next+1)%KEYS.length;
        KEYS[slot]=text;
        return VALUES[slot]=GameUiPolish399s9.normalizeGlyphs(text);
    }

    public static void drawFittedText(SpriteBatch b, String text, int x, int y, int w, int h,
                                      float scale, Color color, boolean centerX) {
        BitmapFont font=CFG.fontMain;
        if (font==null || text==null || text.isEmpty() || w<=0 || h<=0 || !(scale>0)) return;
        text=normalized(text);
        float sx=font.getData().scaleX, sy=font.getData().scaleY;
        TEXT_BATCH.set(b.getColor());
        FONT_COLOR.set(font.getColor());
        try {
            b.setColor(Color.WHITE);
            font.setColor(color);
            font.getData().setScale(scale);
            LAYOUT.setText(font,text);
            float fit=Math.min(w/Math.max(1f,LAYOUT.width),h/Math.max(1f,LAYOUT.height));
            if (fit<1f) {
                font.getData().setScale(scale*fit);
                LAYOUT.setText(font,text);
            }
            float left=centerX ? x+(w-LAYOUT.width)*0.5f : x;
            font.draw(b,LAYOUT,left,-y-(h-LAYOUT.height)*0.5f);
        } finally {
            font.getData().setScale(sx,sy);
            font.setColor(FONT_COLOR);
            b.setColor(TEXT_BATCH);
        }
    }
}
