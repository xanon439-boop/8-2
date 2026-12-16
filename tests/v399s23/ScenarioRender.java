package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;

// The game draws rectangles through its one-pixel texture.
class ImageManager {
    static Image getImage(int id) { assert id == Images.pix255_255_255; return new Image(); }
}
class Image {
    void draw(SpriteBatch b, int x, int y, int w, int h) {
        ScenarioRender.g.setColor(ScenarioRender.color(b.getColor()));
        ScenarioRender.g.fillRect(x, y + 1, w, h);
    }
}

/** Desktop capture of the game's drawing calls. No Android GL context or base-game flag pack. */
final class ScenarioRender implements InvocationHandler {
    static Graphics2D g;
    static File assets;
    static final BufferedImage canvas = new BufferedImage(1280, 588, BufferedImage.TYPE_INT_RGB);
    static final Font font = new Font("Noto Sans CJK SC", Font.PLAIN, CFG.TEXT_HEIGHT);
    static final List<String> labels = new ArrayList<String>();
    static final List<Rectangle> boxes = new ArrayList<Rectangle>();
    static final Set<String> textures = new HashSet<String>();
    static DesktopBatch batch;

    static java.awt.Color color(Color c) { return new java.awt.Color(c.r, c.g, c.b, c.a); }
    static int width(String s) { return g.getFontMetrics(font).stringWidth(s); }

    // Skip constructors requiring an Android graphics context.
    static <T> T blank(Class<T> type) throws Exception {
        Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return type.cast(unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type));
    }

    public Object invoke(Object proxy, Method method, Object[] args) {
        if (method.getName().equals("getDeltaTime")) return 1f / 60f;
        if (method.getName().equals("internal")) return new FileHandle(new File(assets, (String)args[0]));
        if (method.getName().equals("local")) return new FileHandle(new File(assets, ".missing"));
        throw new AssertionError(method);
    }

    static final class Picture extends Texture {
        Picture() { super(""); }
        BufferedImage image;
        String path;
        public int getWidth() { return image.getWidth(); }
        public int getHeight() { return image.getHeight(); }
        static Picture read(String path) {
            try {
                Picture t = blank(Picture.class);
                t.image = ImageIO.read(new File(assets, path));
                t.path = new File(path).getName();
                return t;
            } catch (Exception e) { throw new AssertionError(path, e); }
        }
    }

    static final class DesktopBatch extends SpriteBatch {
        Color tint;
        public boolean isDrawing() { return true; }
        public Color getColor() { return tint; }
        public void setColor(Color c) { tint.set(c); }
        public void setColor(float r, float green, float b, float a) { tint.set(r, green, b, a); }
        public float getPackedColor() { return tint.toFloatBits(); }
        public void setPackedColor(float p) { Color.abgr8888ToColor(tint, p); }
        public void draw(Texture t, float x, float y, float w, float h) {
            draw(t, x, y, w, h, 0, 0, t.getWidth(), t.getHeight(), false, false);
        }
        public void draw(Texture t, float x, float y, float w, float h,
                         int sx, int sy, int sw, int sh, boolean flipX, boolean flipY) {
            assert !flipX && !flipY && tint.a > .99f;
            Picture p = (Picture)t;
            textures.add(p.path);
            g.drawImage(p.image, (int)x, (int)(-y-h), (int)(x+w), (int)-y, sx, sy, sx+sw, sy+sh, null);
        }
    }

    // Let the original GlyphLayout and StartupAssets.drawFittedText compute the fit.
    static final class DesktopFont extends BitmapFont {
        Color ink;
        static final BitmapFontData metrics = new BitmapFontData() {
            public Glyph getGlyph(char c) {
                Glyph glyph = new Glyph();
                glyph.id = c;
                glyph.width = glyph.xadvance = width(Character.toString(c));
                glyph.height = CFG.TEXT_HEIGHT;
                return glyph;
            }
        };
        public BitmapFontData getData() { return metrics; }
        public Color getColor() { return ink; }
        public void setColor(Color c) { ink.set(c); }
        public void draw(Batch b, GlyphLayout layout, float px, float py) {
            StringBuilder s = new StringBuilder();
            for (GlyphLayout.GlyphRun run : layout.runs)
                for (Glyph glyph : run.glyphs) s.append((char)glyph.id);
            int x = Math.round(px), y = -Math.round(py), h = Math.round(layout.height);
            Rectangle rect = new Rectangle(x, y, Math.round(layout.width), h);
            assert new Rectangle(1280, 588).contains(rect) : rect;
            for (Rectangle prior : boxes) assert !prior.intersects(rect) : s + " " + rect + " " + prior;
            boxes.add(rect);
            labels.add(s.toString());
            g.setFont(font.deriveFont(CFG.TEXT_HEIGHT * metrics.scaleX));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(color(ink));
            g.drawString(s.toString(), x, y + (h - fm.getHeight()) / 2 + fm.getAscent());
        }
    }

    static void setup(File root) throws Exception {
        assets = root;
        assert font.canDisplayUpTo(ScenarioProbe.TITLE) < 0 : "Install Noto Sans CJK SC";
        g = canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        batch = blank(DesktopBatch.class);
        batch.tint = new Color(Color.WHITE);
        DesktopFont desktop = blank(DesktopFont.class);
        desktop.ink = new Color(Color.WHITE);
        DesktopFont.metrics.capHeight = CFG.TEXT_HEIGHT;
        Field data = BitmapFont.class.getDeclaredField("data");
        data.setAccessible(true);
        data.set(desktop, DesktopFont.metrics);
        CFG.fontMain = desktop;
        ClassLoader loader = ScenarioRender.class.getClassLoader();
        Gdx.files = (Files)Proxy.newProxyInstance(loader, new Class<?>[]{Files.class}, new ScenarioRender());
        Gdx.graphics = (Graphics)Proxy.newProxyInstance(loader, new Class<?>[]{Graphics.class}, new ScenarioRender());
        Pick368.cfg = new JsonReader().parse(Gdx.files.internal("map/Earth/scenarios/kaissreich/kaissreich_BOOKMARK.json"));
        assert Pick368.cfg.getString("title").equals(ScenarioProbe.TITLE);
        CountryPanelAssets399s9.setLoaderForTesting(new CountryPanelAssets399s9.Loader() {
            public Texture load(String path) { return Picture.read(path); }
        });
        Class<?> type = Class.forName(StartupAssets399s10.class.getName() + "$Asset");
        Field path = type.getDeclaredField("path"), texture = type.getDeclaredField("texture");
        Field attempted = type.getDeclaredField("attempted");
        for (Object asset : type.getEnumConstants()) {
            texture.set(asset, Picture.read((String)path.get(asset)));
            attempted.setBoolean(asset, true);
        }
    }

    static void draw() {
        boxes.clear();
        labels.clear();
        textures.clear();
        g.setColor(java.awt.Color.BLACK);
        g.fillRect(0, 0, 1280, 588);
        StartupScenario399s10.draw(batch);
        assert Math.abs(DesktopFont.metrics.scaleX - 1) < .001f && Color.WHITE.equals(CFG.fontMain.getColor());
        for (String token : new String[]{"全部剧本", "自定义沙盒", "切换历史时代", "切换地图"})
            for (String s : labels) assert !s.contains(token) : s;
        for (String s : new String[]{"1936", ScenarioProbe.TITLE, "1936年1月1日", "帝国公约",
                "第三国际", "协约国", "莫斯科协约", "载入存档", StartupConfig399s10.scenarioChoose,
                StartupConfig399s10.scenarioBack}) assert labels.contains(s) : s + " " + labels;
        for (String name : new String[]{"menu_panel", "dispatch_paper", "startup_crest", "btn_accept",
                "btn_steel", "flag_frame"}) assert textures.contains("hoi4_" + name + ".png") : textures;
    }

    static void save(File output) throws Exception {
        assert introVisible();
        assert ImageIO.write(canvas, "png", new File(output, "1280x588-scenario.png"));
    }

    static boolean introVisible() {
        for (String s : labels) if (s.startsWith("1914年萨拉热窝")) return true;
        return false;
    }

    static void scrolled() {
        draw();
        assert !introVisible() : "paper did not scroll";
    }
}
