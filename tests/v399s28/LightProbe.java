package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.List;

/** Drive both DEX exports through their real city cache, sun fade and sprite pass. */
public final class LightProbe extends SpriteBatch {
    private static final List<City> cities = CFG.game.province.cities;
    private static final int LONDON = 2085;
    private final List<float[]> calls = new ArrayList<>();
    private int city = -1;
    private boolean fail;

    @Override public void setColor(float r, float g, float b, float a) {
        // Light397 sets a white tint before every night-side city, even dark ones.
        if (r == 1 && g == 1 && b == 1) city++;
        super.setColor(r, g, b, a);
    }

    @Override public void draw(Texture texture, float x, float y, float w, float h) {
        if (fail) throw new IllegalStateException("injected draw failure");
        assert w == h && w > 0 && Float.isFinite(x + y + w);
        com.badlogic.gdx.graphics.Color c = getColor();
        assert c.a > 0 && c.a <= 1 && c.r >= c.g && c.g >= c.b;
        City place = cities.get(city);
        calls.add(new float[]{city, place.rank, x + w / 2 - place.x, -y - h / 2 - place.y,
                w, c.r * c.a, c.g * c.a, c.b * c.a});
    }

    private static Field field(String name) throws Exception {
        Field field = Light397.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static List<float[]> frame(float zoom, double sun, boolean occupied, float pan) throws Exception {
        Rules397k.sun = sun;
        CFG.game.province.occupied = occupied;
        Game_Calendar.TURN_ID++;
        LightProbe recorder = new LightProbe();
        Method pass = Light397.class.getDeclaredMethod("lights", SpriteBatch.class,
                float.class, int.class, float.class, float.class, float.class, float.class);
        pass.setAccessible(true);
        pass.invoke(null, recorder, zoom, 1, pan, pan, 5200f, 3000f);
        assert recorder.city + 1 == (sun < 0 ? cities.size() : 0);
        return recorder.calls;
    }

    private static void checkCache(boolean historical) throws Exception {
        float[] sizes = (float[]) field("cSize").get(null);
        Set<Integer> locations = new HashSet<>();
        assert sizes.length == cities.size();
        for (int i = 0; i < sizes.length; i++) {
            City c = cities.get(i);
            boolean first = locations.add(c.y * 8192 + c.x);
            float expected = historical ? (!first || c.rank == 0 ? 0 : .72f + .16f * c.rank)
                    : Light397.citySize(c.level);
            assert Math.abs(sizes[i] - expected) < .00001f : "size at " + c.x + "," + c.y;
        }
        assert locations.size() == 3941;
    }

    private static void checkFrame(List<float[]> night, List<float[]> other, float pan, float dim) {
        // The new emitter can cull individual sprites below its .004 alpha cutoff.
        int i = 0;
        for (float[] b : other) {
            while (i < night.size() && (night.get(i)[0] < b[0] ||
                    (dim < 1 && Math.abs(night.get(i)[4] - b[4]) > .0001f))) i++;
            float[] a = night.get(i++);
            assert a[0] == b[0] && a[4] == b[4];
            assert Math.abs(a[2] + pan - b[2]) < .001f && Math.abs(a[3] + pan - b[3]) < .001f;
            for (int k = 5; k < 8; k++) assert Math.abs(a[k] * dim - b[k]) < .0001f;
        }
        assert other.size() > night.size() * .8 && (dim < 1 || night.size() == other.size());
    }

    private static void checkEdits(double[] earth) {
        float[] x = {LONDON, 500, LONDON, 4440, -1};
        float[] y = {881, 50, 881, 500, 500};
        float[] sizes = new float[x.length];
        UrbanGlow399s28.prepare(x, y, sizes, x.length, earth, earth);
        assert Math.abs(sizes[0] - 2.32f) < .0001f && Math.abs(sizes[1] - 1.04f) < .0001f;
        assert sizes[2] == 0 && sizes[3] == 0 && sizes[4] == 0;
        LightProbe before = new LightProbe();
        before.city = 0;
        UrbanGlow399s28.draw(before, null, 0, 0, 30, 0, sizes[0]);
        // Move the same records between coordinates, then re-use the shorter cache.
        x[0] = 500; y[0] = 50;
        x[1] = LONDON; y[1] = 881;
        UrbanGlow399s28.prepare(x, y, sizes, 2, earth, earth);
        assert Math.abs(sizes[1] - 2.32f) < .0001f && Math.abs(sizes[0] - 1.04f) < .0001f;
        LightProbe after = new LightProbe();
        after.city = 0;
        UrbanGlow399s28.draw(after, null, 0, 0, 30, 1, sizes[1]);
        assert before.calls.size() > 2 && Arrays.deepEquals(before.calls.toArray(), after.calls.toArray());
    }

    private static void checkColor(boolean historical) {
        float size = historical ? 2.32f : 1.85f;
        LightProbe probe = new LightProbe();
        probe.setColor(.19f, .65f, .31f, .83f);
        int color = Float.floatToRawIntBits(probe.getPackedColor());
        probe.city = 0;
        if (historical) {
            for (float diameter : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY})
                UrbanGlow399s28.draw(probe, null, 0, 0, diameter, 0, size);
            assert probe.calls.isEmpty();
        }
        UrbanGlow399s28.draw(probe, null, 0, 0, 30, 0, size);
        assert !probe.calls.isEmpty() && Float.floatToRawIntBits(probe.getPackedColor()) == color;
        probe.fail = true;
        try {
            UrbanGlow399s28.draw(probe, null, 0, 0, 30, 0, size);
            throw new AssertionError("No draw exception");
        } catch (IllegalStateException failure) {
            assert "injected draw failure".equals(failure.getMessage());
            assert Float.floatToRawIntBits(probe.getPackedColor()) == color;
        }
    }

    private static void replay(String name, boolean historical) throws Exception {
        Method geography = Light397.class.getDeclaredMethod("geography");
        geography.setAccessible(true);
        assert Boolean.TRUE.equals(geography.invoke(null));
        assert frame(1.2f, 1, false, 0).isEmpty();
        checkCache(historical);
        try (PrintWriter out = new PrintWriter(name + ".csv", "UTF-8")) {
            for (float z : new float[]{.35f, 1.2f, 2.05f}) {
                List<float[]> night = frame(z, -1, false, 0);
                assert !night.isEmpty();
                if (MapStyle399s17.isCityLights()) {
                    Field density = MapStyle399s17.class.getDeclaredField("cityDensity");
                    density.setAccessible(true);
                    float expected = z < 1 ? .2f : z > 2 ? .68f : .42f;
                    assert Math.abs(density.getFloat(null) - expected) < .00001f;
                }
                checkFrame(night, frame(z, -1, false, 137), 137, 1);
                checkFrame(night, frame(z, -1, true, 0), 0, .26f);
                Set<Integer> lit = new HashSet<>();
                for (float[] a : night) {
                    if (historical) assert a[1] > 0;
                    lit.add((int) a[0]);
                    out.print(z + "," + (int) a[0] + "," + (int) a[1]);
                    for (int i = 2; i < a.length; i++) out.print("," + a[i]);
                    out.println("," + flux(a));
                }
                if (historical) {
                    for (int i = 0; i < cities.size(); i++) {
                        City c = cities.get(i);
                        if (c.rank == 10) assert lit.contains(i) : c.x;
                    }
                }
            }
            if (out.checkError()) throw new IOException("Sprite capture failed");
        }
    }

    public static void main(String[] args) throws Exception {
        boolean enabled = Boolean.parseBoolean(args[1]);
        boolean historical = "28".equals(args[0]) && enabled;
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                new InvocationHandler() {
                    @Override public Object invoke(Object proxy, Method method, Object[] arguments) {
                        assert "internal".equals(method.getName());
                        return new FileHandle((String) arguments[0]);
                    }
                });
        assert MapStyle399s17.isCityLights() == enabled;
        assert MapStyle399s17.lightSizeMul() == .48f && MapStyle399s17.lightHaloAlphaMul() == .35f;
        double[] earth = (double[]) field("EARTH_Y").get(null);
        Rivers395.fitY = earth.clone();
        field("cosDec").setDouble(null, 1);
        try (BufferedReader in = new BufferedReader(new FileReader("cities.csv"))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] s = line.split(",");
                cities.add(new City(Integer.parseInt(s[0]), Integer.parseInt(s[1]),
                        Integer.parseInt(s[2]), Integer.parseInt(s[3])));
            }
        }
        replay(args[0], historical);
        if (historical) checkEdits(earth);
        if ("28".equals(args[0])) checkColor(historical);
        if (enabled) {
            // A map with equal fit coefficients but a distinct identity must
            // preserve the old effect even after rendering the historical map.
            CFG.map.path = "Alternate/";
            replay(args[0] + "-other", false);
            if (historical) {
                checkColor(false);
                preview(new File(args[2]));
            }
        }
    }

    // Light397.textures() uses a 64 x 64 radial texture, with a hotter core.
    // Integrate its tinted output before additive clipping.
    private static final double[] average = new double[3];
    static {
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double r = Math.hypot(x - 31.5, y - 31.5) / 32;
            if (r >= 1) continue;
            double core = Math.pow(Math.max(0, 1 - r / .3), 2);
            double alpha = core + (1 - core) * .65 * Math.pow(1 - r, 2.2);
            average[0] += alpha / 4096;
            average[1] += (.74 * alpha + .22 * core) / 4096;
            average[2] += (.26 * alpha + .56 * core) / 4096;
        }
    }

    private static double flux(float[] a) {
        return a[4] * a[4] * (.2126 * average[0] * a[5] + .7152 * average[1] * a[6]
                + .0722 * average[2] * a[7]);
    }

    private static final int WIDTH = 760, HEIGHT = 408;
    private static final float SCALE = 2.05f;
    private static final int[] LEFT = {1968, 910, 3465}, TOP = {782, 954, 1043};
    private static final String FACE = "Noto Sans CJK SC";
    private static final boolean ZH = new Font(FACE, 0, 18).canDisplay('城');

    private static void text(Graphics2D g, int x, int y, int size, int rgb, String zh, String en) {
        g.setFont(new Font(ZH ? FACE : "SansSerif", size >= 24 ? Font.BOLD : Font.PLAIN, size));
        g.setColor(new Color(rgb));
        g.drawString(ZH ? zh : en, x, y);
    }

    private static int add(int color, double delta) {
        return Math.min(255, (color & 255) + (int) Math.round(255 * delta));
    }

    // Evaluate the same radial function at pixel centers and add SRC_ALPHA, ONE.
    // No coastlines, interpolated settlements or artificial bloom.
    private static void paint(BufferedImage layer, float cx, float cy, float radius,
                              float red, float green, float blue) {
        for (int y = Math.max(0, (int) (cy - radius)); y < Math.min(HEIGHT, cy + radius); y++) {
            for (int x = Math.max(0, (int) (cx - radius)); x < Math.min(WIDTH, cx + radius); x++) {
                double r = Math.hypot(x + .5 - cx, y + .5 - cy) / radius;
                if (r >= 1) continue;
                double core = Math.pow(Math.max(0, 1 - r / .3), 2);
                double alpha = core + (1 - core) * .65 * Math.pow(1 - r, 2.2);
                int c = layer.getRGB(x, y);
                layer.setRGB(x, y, add(c >> 16, red * alpha) << 16
                        | add(c >> 8, green * (.74 * alpha + .22 * core)) << 8
                        | add(c, blue * (.26 * alpha + .56 * core)));
            }
        }
    }

    private static BufferedImage layer(int region, String version) throws IOException {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0x061020));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.dispose();
        try (BufferedReader in = new BufferedReader(new FileReader(version + ".csv"))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] s = line.split(",");
                if (Float.parseFloat(s[0]) != SCALE) continue;
                City c = cities.get(Integer.parseInt(s[1]));
                float x = SCALE * (c.x - LEFT[region] + Float.parseFloat(s[3]));
                float y = SCALE * (c.y - TOP[region] + Float.parseFloat(s[4]));
                float r = SCALE * Float.parseFloat(s[5]) / 2;
                if (x + r < 0 || y + r < 0 || x - r >= WIDTH || y - r >= HEIGHT) continue;
                paint(image, x, y, r, Float.parseFloat(s[6]), Float.parseFloat(s[7]), Float.parseFloat(s[8]));
            }
        }
        return image;
    }

    private static void preview(File file) throws IOException {
        BufferedImage image = new BufferedImage(1640, 1680, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x101e31));
        g.fillRect(0, 0, 1640, 1680);
        int white = 0xf2f5fb, gold = 0xffcd89, soft = 0xb5c9dd;
        text(g, 48, 74, 45, white, "1936 年城市灯光", "City lights in 1936");
        text(g, 850, 65, 21, soft, "灯光单层模拟     /     全域入夜     /     近景 2.05×",
                "Light layer simulation     /     Full night     /     Zoom 2.05×");
        text(g, 48, 136, 28, soft, "S27    原城市等级", "S27    Original city levels");
        text(g, 832, 136, 28, gold, "S28    战前城市与工业分布", "S28    Prewar cities and industry");
        String[] zh = {"西欧与中欧     /     伦敦、巴黎、鲁尔区、柏林",
                "北美东北部     /     五大湖至大西洋沿岸", "东亚沿海     /     京津、上海与日本列岛"};
        String[] en = {"Western and Central Europe     /     London, Paris, Ruhr, Berlin",
                "Northeastern North America     /     Great Lakes to Atlantic coast",
                "Coastal East Asia     /     Beijing, Tianjin, Shanghai and Japan"};
        for (int i = 0; i < 3; i++) {
            int y = 208 + i * 474;
            g.setColor(new Color(0x37485d));
            g.drawLine(48, y - 52, 1592, y - 52);
            text(g, 48, y - 16, 20, gold, "0" + (i + 1), "0" + (i + 1));
            text(g, 100, y - 16, 20, white, zh[i], en[i]);
            g.drawImage(layer(i, "27"), 48, y, null);
            g.drawImage(layer(i, "28"), 832, y, null);
        }
        text(g, 48, 1623, 19, soft, "按原表顺序回放 3,947 条城市记录，取自两版实际绘制参数。新版权重为美术估计，未使用实测用电数据。",
                "3,947 city records in source order. Both versions use captured draw calls. Historical weights are artistic estimates.");
        text(g, 48, 1654, 18, soft, "软件模拟径向纹理与加法混合，未叠加地形、铁路线或战斗闪光。",
                "Software rendering of the radial texture and additive blending. Terrain, rails and combat flashes excluded.");
        g.dispose();
        if (!ImageIO.write(image, "png", file)) throw new IOException("No PNG writer");
    }
}
