package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.util.Collections;
import java.util.List;

// Supply only a nonmodal world, a white pixel, system glyphs and a software batch.
// ArmyDesk, Army378, LineInput399s19, SlotStrip and the skin run from each DEX.
class AoCGame { static int LEFT, RIGHT; }
class Game_Calendar { static int TURN_ID = 3; }
class Game { Civilization getCurrentCiv() { return civ; } final Civilization civ = new Civilization(); }
class Civilization { int getCivID() { return 1; } }
class MenuManager {
    boolean getInGameView() { return true; }
    int getViewID() { return 0; }
}
class ArmySlotMenu { static boolean modal() { return false; } }
class DivisionStackPopup { static boolean showing274() { return false; } }
class DivisionTouch { static boolean inputReady() { return true; } }
class Army379 {
    static void beginFrame() {}
    static void publishDesk() {}
    static boolean hideDeskCards() { return true; }
}
class TouchCommand {
    static String status() { return null; }
    static String hint(String s) { return s; }
    static void arrow(SpriteBatch b) {}
    static void pointer(SpriteBatch b) {}
    static void drag() {}
}
class AoCMap { Map_Scale getMapScale() { return new Map_Scale(); } }
class Map_Scale { float getCurrentScale() { return 1f; } }
class FrontRoster {
    static int country() { return 1; }
    static java.util.Map<?, ?> orders(DivisionModel.State state) {
        assert state.orders.isEmpty();
        return Collections.emptyMap();
    }
}
class FrontUX397p {
    static void draw(SpriteBatch b) {}
    static void invalidate() {}
}
class SeaMap {
    static String message;
    static void note(String s) { message = s; }
}
class CatalogFilesAuthority { static int armyLimit() { return 24; } }
// Observe the original s24 colour argument at its texture boundary. The s25
// command keys bypass this texture and submit their own mesh to BarBatch.
class CampaignSkin {
    static int mask, count;
    static void button(SpriteBatch b, int x, int y, int w, int h, Color color) {
        if (y == ArmyDesk.toolY()) {
            assert CommandBarProbe.buttons.get(count).equals(new Rectangle(x, y, w, h));
            assert color == ArmyDesk.bar || color == ArmyDesk.base;
            if (color == ArmyDesk.bar) mask |= 1 << count;
            count++;
        }
    }
}
class FormationDockUi {
    static boolean modalExcept378(MenuManager m, SliderMenu p) { return false; }
    static List<?> obstaclesExcept378(int top, int bottom, boolean all, SliderMenu p) {
        return Collections.emptyList();
    }
}
class CFG {
    static int GAME_WIDTH, GAME_HEIGHT, BUTTON_HEIGHT, TEXT_HEIGHT, PADDING;
    static boolean SPECTATOR_MODE;
    static Game game = new Game();
    static AoCMap map = new AoCMap();
    static MenuManager menuManager = new MenuManager();
    static BitmapFont fontMain;
    static int frontTextWidth(String s) {
        return Math.round(BarBatch.g.getFontMetrics(BarFont.base).stringWidth(s) * BarFont.data.scaleX);
    }
    static void drawTextWithShadow(SpriteBatch b, String s, int x, int y, Color c) {
        fontMain.setColor(c.r * .2f, c.g * .2f, c.b * .2f, c.a * .7f);
        fontMain.draw(b, s, x - 1, -y - 1);
        fontMain.setColor(c);
        fontMain.draw(b, s, x, -y);
    }
}
class Images { static int pix255_255_255 = 1; }
class ImageManager {
    static Image pixel = new Image();
    static Image getImage(int id) { assert id == 1; return pixel; }
}
class Image {
    int getHeight() { return 1; }
    Texture getTexture() { return null; }
    void draw(SpriteBatch batch, int x, int y, int w, int h) {
        Color c = batch.getColor();
        BarBatch.g.setColor(new java.awt.Color(c.r, c.g, c.b, c.a));
        BarBatch.g.fillRect(x, y + 1, w, h);
    }
}
class BarFont extends BitmapFont {
    static final BitmapFontData data = new BitmapFontData();
    static final Color ink = new Color();
    static Font base;
    public BitmapFontData getData() { return data; }
    public Color getColor() { return ink; }
    public void setColor(Color c) { ink.set(c); }
    public void setColor(float r, float g, float b, float a) { ink.set(r,g,b,a); }
    public GlyphLayout draw(Batch batch, CharSequence chars, float px, float py) {
        Graphics2D g = BarBatch.g;
        String s = chars.toString();
        g.setFont(base.deriveFont(CFG.TEXT_HEIGHT * data.scaleX));
        FontMetrics fm = g.getFontMetrics();
        int h = Math.round(CFG.TEXT_HEIGHT * data.scaleY);
        int x = Math.round(px), y = Math.round(-py);
        CommandBarProbe.glyph(s, new Rectangle(x, y, fm.stringWidth(s), h));
        g.setColor(new java.awt.Color(ink.r, ink.g, ink.b, ink.a));
        g.drawString(s, x, y + (h - fm.getHeight()) / 2 + fm.getAscent());
        return null;
    }
}
class BarBatch extends SpriteBatch {
    static Graphics2D g;
    static Rectangle badge;
    Color tint;
    float packed;
    public void setColor(Color c) { tint.set(c); packed = c.toFloatBits(); }
    public void setColor(float r, float g, float b, float a) {
        tint.set(r, g, b, a);
        packed = tint.toFloatBits();
    }
    public Color getColor() { return tint; }
    public float getPackedColor() { return packed; }
    public void setPackedColor(float v) { packed = v; Color.abgr8888ToColor(tint, v); }
    public boolean isDrawing() { return true; }
    static java.awt.Color rgb(float value) {
        int bits = Float.floatToRawIntBits(value);
        assert bits >>> 24 == 254;
        return new java.awt.Color(bits & 255, (bits >> 8) & 255, (bits >> 16) & 255);
    }
    public void draw(Texture pixel, float[] v, int offset, int count) {
        assert pixel == null && count > 0 && count % 20 == 0;
        Rectangle area = CommandBarProbe.mesh();
        badge = null;
        for (int i = offset; i < offset + count; i += 20) {
            Path2D.Float quad = new Path2D.Float();
            for (int j = i; j < i + 20; j += 5) {
                float x = v[j], y = -v[j+1];
                assert x >= area.x && x <= area.getMaxX() && y >= area.y && y <= area.getMaxY() : area;
                assert v[j+3] == .5f && v[j+4] == .5f;
                if (j == i) quad.moveTo(x, y);
                else quad.lineTo(x, y);
            }
            quad.closePath();
            // A solid quad or a pair of horizontal edges with per-vertex RGB.
            assert v[i+2] == v[i+17] && v[i+7] == v[i+12];
            if (v[i+2] == v[i+7]) g.setColor(rgb(v[i+2]));
            else {
                assert v[i+1] == v[i+16] && v[i+6] == v[i+11];
                g.setPaint(new GradientPaint(0, -v[i+1], rgb(v[i+2]), 0, -v[i+6], rgb(v[i+7])));
            }
            // The first icon pass is the dark silhouette. Include both its shadow
            // and every following highlight/foreground quad in the collision check.
            if (badge != null) badge.add(quad.getBounds());
            else if (rgb(v[i+2]).getRGB() == 0xff071418) badge = quad.getBounds();
            g.fill(quad);
        }
    }
}
