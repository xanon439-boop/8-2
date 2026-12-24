package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.awt.AlphaComposite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

// 离线宿主：同名替身排在游戏 JAR 之前，只提供被测代码（民族精神栏 / 方块 / 说明框）用到的成员。
// 绘制统一落到 Canvas（Java2D），布局与裁剪由被测的真实代码决定。

class CFG {
    static MenuManager menuManager;
    static Game game;
    static float DENSITY = 1f;
    static int TEXT_HEIGHT = 16, PADDING = 4, BUTTON_HEIGHT = 40, GAME_WIDTH = 1280, GAME_HEIGHT = 720;
    static int CIV_INFO_MENU_WIDTH = 320;
    static int activeCiv = 1;

    static int getActiveCivInfo() { return activeCiv; }

    /** 与游戏字体宽度同量级的估算：CJK 满宽，ASCII 半宽。 */
    static int frontTextWidth(String text) {
        int w = 0;
        for (int i = 0; i < text.length(); i++) w += text.charAt(i) < 0x80 ? TEXT_HEIGHT / 2 : TEXT_HEIGHT;
        return w;
    }
}

class FrontlineRules {
    static boolean valid(int id) { return id > 0; }
}

class ShellSkin327 {
    static Color text(Color c) { return c; }
    static Color row(Color c) { return c; }
    static Color edge(Color c) { return c; }
    static Color panel(Color c) { return c; }
    static Color gold(Color c) { return c; }
}

class Game_Calendar {
    static int TURN_ID = 1;
}

class Civilization {
    final List<CivBonus_GameData> bonuses = new ArrayList<CivBonus_GameData>();

    int getBonusesSize() { return bonuses.size(); }
    CivBonus_GameData getBonus(int i) { return bonuses.get(i); }
}

class Game {
    final List<Civilization> civs = new ArrayList<Civilization>();

    Civilization getCiv(int i) { return civs.get(i); }
}

class SliderMenuTitle {}

class MenuElement {
    int x, y, w, h;
    boolean inView = true;
    MenuElement_Hover menuElementHover;

    int getPosX() { return x; }
    int getPosY() { return y; }
    int getWidth() { return w; }
    int getHeight() { return h; }
    boolean getIsInView() { return inView; }
    void drawAt(SpriteBatch b, int ox, int oy, boolean active) {}
}

class AdaptiveUi$SpiritIcon extends MenuElement {
    final CivBonus_GameData bonus;
    final Image image;
    boolean pressed;

    AdaptiveUi$SpiritIcon(CivBonus_GameData bonus, int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.bonus = bonus;
        this.image = SpiritIcons400s7.icon(bonus);
    }

    // 与 v399s7 补丁后的 smali 相同：drawButtonBG / drawText 都转给 SpiritTile400s7。
    @Override
    void drawAt(SpriteBatch b, int ox, int oy, boolean active) {
        SpiritTile400s7.bg(this, b, ox, oy, pressed);
        SpiritTile400s7.face(this, b, ox, oy, pressed);
    }
}

class SliderMenu {
    private boolean visible;
    private int posX, posY, width, height, menuPosY;
    private boolean scrollable;
    private List<MenuElement> elements = new ArrayList<MenuElement>();

    protected boolean getVisible() { return visible; }
    protected void setVisible(boolean v) { visible = v; }
    protected int getPosX() { return posX; }
    protected int getPosY() { return posY; }
    protected int getWidth() { return width; }
    protected int getHeight() { return height; }
    protected int getMenuPosY() { return menuPosY; }
    protected void setMenuPosY(int v) { menuPosY = v; }
    protected void setPosX(int v) { posX = v; }
    protected void setPosY(int v) { menuPosY += v - posY; posY = v; }
    protected boolean getScrollableY() { return scrollable; }
    protected void stopScrolling() {}
    protected int getMenuElementsSize() { return elements.size(); }
    protected MenuElement getMenuElement(int i) { return elements.get(i); }
    protected void updateMenuElements_IsInView() {
        for (MenuElement e : elements) e.inView = e.y + menuPosY - posY + e.h > 0 && e.y + menuPosY - posY < height;
    }
    protected void actionElement(int i) {}
    protected void draw(SpriteBatch b, int ox, int oy, boolean active) {}

    protected final void initMenu(SliderMenuTitle t, int x, int y, int w, int h, List<MenuElement> list, boolean v,
            boolean a, boolean b) {
        posX = x;
        posY = y;
        menuPosY = y;
        width = w;
        height = h;
        visible = v;
        elements = list;
        int bottom = 0;
        for (MenuElement e : list) bottom = Math.max(bottom, e.y + e.h);
        scrollable = bottom > h;
        updateMenuElements_IsInView();
    }

    protected final void drawMenuElements(SpriteBatch b, int ox, int oy, boolean active) {
        // 元素相对菜单原点；菜单原点 = menuPosY（滚动后上移），ox/oy 是调用方给的偏移。
        for (MenuElement e : elements) {
            if (e.inView) e.drawAt(b, ox + posX, oy + menuPosY, active);
        }
    }

    int scrollOffset() { return posY - menuPosY; }
    int maxScroll() {
        int bottom = 0;
        for (MenuElement e : elements) bottom = Math.max(bottom, e.y + e.h);
        return Math.max(0, bottom - height);
    }
    void scrollTo(int offset) {
        menuPosY = posY - Math.max(0, Math.min(maxScroll(), offset));
        updateMenuElements_IsInView();
    }
}

class MenuManager {
    int INGAME = 3, INGAME_CIV_INFO_DIPLOMACY = 5;
    SliderMenu root = new SliderMenu(), stats = new SliderMenu();
    final List<SliderMenu> active = new ArrayList<SliderMenu>();
    int viewId = 3, opened;

    int getViewID() { return viewId; }
    SliderMenu getInGame_CivInfo() { return root; }
    SliderMenu getInGame_CivInfo_Stats() { return stats; }
    List<SliderMenu> getActiveMenu() { return active; }
    int pbufAddPanel(int view, SliderMenu panel) { active.add(panel); return active.size() - 1; }
    void setOrderOfMenu(int i) {}
    void showNationalSpirits(int civ) { opened = civ; }
}

/** 调用 ScissorStack 的裁剪、Theme/UiLayout/Image 的绘制都落到这里。 */
class Canvas {
    static BufferedImage img;
    static Graphics2D g;
    static Font font;
    static final List<String> texts = new ArrayList<String>();

    static void begin(int w, int h) {
        img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(new java.awt.Color(0.10f, 0.12f, 0.12f));
        g.fillRect(0, 0, w, h);
        texts.clear();
        ScissorStack.STACK.clear();
        ScissorStack.listener = new java.util.function.Consumer<Rectangle>() {
            @Override
            public void accept(Rectangle r) {
                g.setClip(null);
                if (r != null) {
                    g.setClip(Math.round(r.x), Math.round(CFG.GAME_HEIGHT - r.y - r.height), Math.round(r.width),
                            Math.round(r.height));
                }
            }
        };
    }

    static void fill(int x, int y, int w, int h, Color c) {
        if (g == null || w <= 0 || h <= 0) return;
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(new java.awt.Color(clamp(c.r), clamp(c.g), clamp(c.b), clamp(c.a)));
        g.fillRect(x, y, w, h);
    }

    static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }

    static Font font(float px) {
        if (font == null) {
            for (String name : new String[] {"WenQuanYi Zen Hei", "Noto Sans CJK SC", "Unifont", "SansSerif"}) {
                Font f = new Font(name, Font.PLAIN, 20);
                if (f.canDisplay('民') ) { font = f; break; }
            }
            if (font == null) font = new Font("SansSerif", Font.PLAIN, 20);
        }
        return font.deriveFont(px);
    }

    /** 文字左上角在 (x, y)，字高按 TEXT_HEIGHT*scale。 */
    static void text(String s, int x, int y, Color c, float scale) {
        texts.add(s);
        if (g == null) return;
        float px = Math.max(6f, CFG.TEXT_HEIGHT * scale * 0.9f);
        g.setFont(font(px));
        g.setColor(new java.awt.Color(clamp(c.r), clamp(c.g), clamp(c.b), clamp(c.a)));
        FontMetrics m = g.getFontMetrics();
        g.drawString(s, x, y + Math.round(CFG.TEXT_HEIGHT * scale * 0.82f));
        if (m == null) return;
    }
}

class AdaptiveUi$Theme {
    static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) { Canvas.fill(x, y, w, h, c); }
}

class UiLayout {
    /** 与游戏同样的缩放与居中公式（见 UiLayout.text 的 smali），省略号裁剪用简化版。 */
    static void text(SpriteBatch b, String s, int x, int y, int w, int h, Color c, boolean center) {
        if (w <= 0 || h <= 0) return;
        float scale = Math.min(1f, h / (float) Math.max(1, CFG.TEXT_HEIGHT));
        scale = Math.min(scale, Math.max(0.65f, w / (float) Math.max(1, CFG.frontTextWidth(s))));
        int tw = Math.round(CFG.frontTextWidth(s) * scale);
        int th = Math.round(CFG.TEXT_HEIGHT * scale);
        int dx = center ? Math.max(0, (w - tw) / 2) : 0;
        int dy = Math.max(0, (h - th) / 2);
        Canvas.text(s, x + dx, y + dy, c, scale);
    }

    static void label(SpriteBatch b, String s, int x, int y, Color c, float scale) { Canvas.text(s, x, y, c, scale); }
}

/** 图像替身：natural 宽高；draw(y) 与真实 Image 相同——真实绘制位置是 y + 自然高度，调用方因此要传 y - getHeight()。 */
class Image {
    final BufferedImage pixels;
    final int w, h;

    Image(Texture t) { throw new UnsupportedOperationException(); }

    Image(BufferedImage pixels) {
        this.pixels = pixels;
        w = pixels.getWidth();
        h = pixels.getHeight();
    }

    int getWidth() { return w; }
    int getHeight() { return h; }

    void draw(SpriteBatch b, int x, int y, int dw, int dh) {
        if (Canvas.g == null) return;
        Canvas.g.setComposite(AlphaComposite.SrcOver);
        Canvas.g.drawImage(pixels, x, y + h, dw, dh, null);
    }
}
