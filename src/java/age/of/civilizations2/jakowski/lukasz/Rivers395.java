package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.PixmapTextureData;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * v395：矢量河流（HOI4 风格），替代底图里不好看的河流。
 *
 * 数据：assets/map/rivers395.bin，由 Natural Earth 1:10m 河流中心线（公有领域）简化而来，
 *       2154 段、5.4 万点，按等级 0–8 分粗细；另附 5785 个带经纬度的中文城市名，用来对位。
 * 对位：进游戏后按名字把本地图的城市和城市表配对（通常上千对），最小二乘拟合
 *       x = a·经度 + b、y = 墨卡托纬度的三次多项式，剔除离群点后再拟合。
 *       换了地图（省份坐标变了）也会自动重新对位；配对少于 40 个就不画，避免画歪。
 * 画法：画在国家色之上、边界之下；深色细描边 + 蓝色主体，宽度按屏幕像素算，转折处补方块免断口。
 *       大河（等级 0–3）缩放 0.45 起淡入，中河 0.7 起，小河 1.0 起。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Rivers395 {
    private Rivers395() {}

    private static final String FILE = "map/rivers395.bin";
    private static boolean loaded, failed;
    private static Object fittedFor;
    private static float[][] lon, lat;     // 原始经纬度
    private static byte[] rank;
    private static float[][] xs, ys;       // 换算后的地图数据坐标
    private static float[] minX, maxX, minY, maxY;
    private static Map<String, float[]> places;
    private static float wrapData;          // 地图一圈的数据宽度（360° 对应）
    private static long frameId = -1;
    private static Texture white;
    private static TextureRegion px;
    private static final Color OUT = new Color(), CORE = new Color();

    // ------------------------------------------------------------ 读取

    private static void load() {
        if (loaded || failed) return;
        try {
            FileHandle f = Gdx.files.internal(FILE);
            if (!f.exists()) f = Gdx.files.local(FILE);
            if (!f.exists()) { failed = true; return; }
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(f.readBytes()));
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (magic[0] != 'R' || magic[1] != 'I' || magic[2] != 'V' || magic[3] != '1') { failed = true; return; }
            int nc = in.readInt();
            places = new HashMap<String, float[]>(nc * 2);
            for (int i = 0; i < nc; i++) {
                byte[] nb = new byte[in.readShort()];
                in.readFully(nb);
                float la = in.readShort() / 100f, lo = in.readShort() / 100f;
                places.put(new String(nb, "UTF-8"), new float[] {la, lo});
            }
            int nl = in.readInt();
            lon = new float[nl][];
            lat = new float[nl][];
            rank = new byte[nl];
            for (int i = 0; i < nl; i++) {
                rank[i] = in.readByte();
                int n = in.readShort();
                lon[i] = new float[n];
                lat[i] = new float[n];
                for (int k = 0; k < n; k++) {
                    lon[i][k] = in.readShort() / 100f;
                    lat[i][k] = in.readShort() / 100f;
                }
            }
            Pixmap p = new Pixmap(2, 2, Pixmap$Format.RGBA8888);
            p.setColor(Color.WHITE);
            p.fill();
            white = new Texture(new PixmapTextureData(p, p.getFormat(), false, false, true));
            px = new TextureRegion(white);
            loaded = true;
        } catch (Exception ex) {
            failed = true;
        }
    }

    private static float merc(float la) {
        double l = Math.toRadians(Math.max(-85, Math.min(85, la)));
        return (float) Math.log(Math.tan(Math.PI / 4 + l / 2));
    }

    private static String key(String n) {
        if (n == null) return null;
        n = n.trim();
        return n;
    }

    // ------------------------------------------------------------ 对位（按城市名拟合）

    private static boolean fit() {
        Game g = CFG.game;
        Object stamp = g == null ? null : (Object) (g.toString() + "#" + g.getProvincesSize());
        if (stamp == null) return false;
        if (stamp.equals(fittedFor)) return xs != null;
        fittedFor = stamp;
        xs = null;
        List<float[]> pairs = new ArrayList<float[]>(); // 经度, 墨卡托纬度, x, y
        int np = g.getProvincesSize();
        for (int i = 0; i < np; i++) {
            Province p = g.getProvince(i);
            if (p == null) continue;
            int nc = p.getCitiesSize();
            for (int c = 0; c < nc; c++) {
                City city = p.getCity(c);
                if (city == null) continue;
                String n = key(city.getCityName());
                float[] ll = n == null ? null : places.get(n);
                if (ll == null && n != null && n.endsWith("市")) ll = places.get(n.substring(0, n.length() - 1));
                if (ll == null && n != null) ll = places.get(n + "市");
                if (ll == null) continue;
                pairs.add(new float[] {ll[1], merc(ll[0]), city.getPosX(), city.getPosY()});
            }
        }
        if (pairs.size() < 40) return false;
        boolean[] keepX = new boolean[pairs.size()], keepY = new boolean[pairs.size()];
        java.util.Arrays.fill(keepX, true);
        java.util.Arrays.fill(keepY, true);
        double[] cx = null, cy = null;
        for (int it = 0; it < 6; it++) {
            cx = solve(pairs, keepX, 2, 0, 2);
            cy = solve(pairs, keepY, 4, 1, 3);
            if (cx == null || cy == null) return false;
            reject(pairs, keepX, cx, 0, 2);
            reject(pairs, keepY, cy, 1, 3);
        }
        int inx = 0, iny = 0;
        for (int i = 0; i < pairs.size(); i++) { if (keepX[i]) inx++; if (keepY[i]) iny++; }
        if (inx < 30 || iny < 30 || cx[1] <= 0) return false;
        wrapData = (float) (cx[1] * 360.0);
        int nl = lon.length;
        xs = new float[nl][];
        ys = new float[nl][];
        minX = new float[nl]; maxX = new float[nl]; minY = new float[nl]; maxY = new float[nl];
        for (int i = 0; i < nl; i++) {
            int n = lon[i].length;
            xs[i] = new float[n];
            ys[i] = new float[n];
            float a = Float.MAX_VALUE, b = -Float.MAX_VALUE, c = Float.MAX_VALUE, d = -Float.MAX_VALUE;
            for (int k = 0; k < n; k++) {
                float x = (float) (cx[0] + cx[1] * lon[i][k]);
                float m = merc(lat[i][k]);
                float y = (float) (cy[0] + cy[1] * m + cy[2] * m * m + cy[3] * m * m * m);
                xs[i][k] = x;
                ys[i][k] = y;
                a = Math.min(a, x); b = Math.max(b, x); c = Math.min(c, y); d = Math.max(d, y);
            }
            minX[i] = a; maxX[i] = b; minY[i] = c; maxY[i] = d;
        }
        try {
            Gdx.app.log("Rivers395", "对位城市 " + pairs.size() + "，x 内点 " + inx + "，y 内点 " + iny);
        } catch (RuntimeException ignored) {}
        return true;
    }

    /** 最小二乘：基函数为 1, v, v², v³（取前 terms 个），v 取 pairs[i][src]，目标 pairs[i][dst]。 */
    private static double[] solve(List<float[]> pairs, boolean[] keep, int terms, int src, int dst) {
        double[][] m = new double[terms][terms + 1];
        for (int i = 0; i < pairs.size(); i++) {
            if (!keep[i]) continue;
            double v = pairs.get(i)[src], t = pairs.get(i)[dst];
            double[] f = new double[terms];
            f[0] = 1;
            for (int k = 1; k < terms; k++) f[k] = f[k - 1] * v;
            for (int r = 0; r < terms; r++) {
                for (int c = 0; c < terms; c++) m[r][c] += f[r] * f[c];
                m[r][terms] += f[r] * t;
            }
        }
        for (int c = 0; c < terms; c++) { // 高斯消元
            int p = c;
            for (int r = c + 1; r < terms; r++) if (Math.abs(m[r][c]) > Math.abs(m[p][c])) p = r;
            double[] tmp = m[c]; m[c] = m[p]; m[p] = tmp;
            if (Math.abs(m[c][c]) < 1e-12) return null;
            for (int r = 0; r < terms; r++) {
                if (r == c) continue;
                double k = m[r][c] / m[c][c];
                for (int q = c; q <= terms; q++) m[r][q] -= k * m[c][q];
            }
        }
        double[] out = new double[terms];
        for (int r = 0; r < terms; r++) out[r] = m[r][terms] / m[r][r];
        return out;
    }

    private static double eval(double[] c, double v) {
        double s = 0, f = 1;
        for (double k : c) { s += k * f; f *= v; }
        return s;
    }

    private static void reject(List<float[]> pairs, boolean[] keep, double[] c, int src, int dst) {
        double[] r = new double[pairs.size()];
        List<Double> kept = new ArrayList<Double>();
        for (int i = 0; i < pairs.size(); i++) {
            r[i] = Math.abs(eval(c, pairs.get(i)[src]) - pairs.get(i)[dst]);
            if (keep[i]) kept.add(r[i]);
        }
        if (kept.isEmpty()) return;
        java.util.Collections.sort(kept);
        double lim = Math.max(6.0, 4.0 * kept.get(kept.size() / 2));
        for (int i = 0; i < pairs.size(); i++) keep[i] = r[i] < lim;
    }

    // ------------------------------------------------------------ 绘制（地图缩放阶段、画边界之前）

    private static float step(float lo, float hi, float v) {
        if (v <= lo) return 0f;
        if (v >= hi) return 1f;
        float t = (float) (Math.log(v / lo) / Math.log(hi / lo));
        return t * t * (3f - 2f * t);
    }

    static void draw(SpriteBatch b) {
        long id = Gdx.graphics.getFrameId();
        if (id == frameId) return;
        frameId = id;
        try {
            if (CFG.menuManager == null || !CFG.menuManager.getInGameView()) return;
            load();
            if (!loaded || !fit()) return;
            float s = Math.max(0.05f, CFG.map.getMapScale().getCurrentScale());
            float big = step(0.45f, 0.65f, s), mid = step(0.7f, 1.0f, s), small = step(1.0f, 1.4f, s);
            if (big <= 0f) return;
            int bg = CFG.map.getMapBG().getMapScale();
            Map_Coordinates mc = CFG.map.getMapCoordinates();
            float ox = mc.getPosX(), oy = mc.getPosY();
            float viewW = CFG.GAME_WIDTH / s, viewH = CFG.GAME_HEIGHT / s;
            float wrap = wrapData * bg;
            Color keep = new Color(b.getColor());
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < xs.length; i++) {
                    int rk = rank[i];
                    float a = rk <= 3 ? big : rk <= 5 ? mid : small;
                    if (a <= 0f) continue;
                    float pxw = rk <= 1 ? 3.0f : rk <= 3 ? 2.4f : rk <= 5 ? 1.8f : 1.3f;
                    float w = (pass == 0 ? pxw + 1.4f : pxw) / s;
                    if (pass == 0) OUT.set(0.07f, 0.13f, 0.18f, 0.45f * a);
                    else CORE.set(0.30f, 0.50f, 0.66f, 0.92f * a);
                    b.setColor(pass == 0 ? OUT : CORE);
                    float y0 = minY[i] * bg + oy, y1 = maxY[i] * bg + oy;
                    if (y1 < -w || y0 > viewH + w) continue;
                    for (int copy = -1; copy <= 1; copy++) {
                        float dx = ox + copy * wrap;
                        float x0 = minX[i] * bg + dx, x1 = maxX[i] * bg + dx;
                        if (x1 < -w || x0 > viewW + w) continue;
                        line(b, xs[i], ys[i], bg, dx, oy, w, viewW, viewH);
                    }
                }
            }
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }

    private static void line(SpriteBatch b, float[] x, float[] y, int bg, float dx, float dy, float w, float vw, float vh) {
        float px0 = x[0] * bg + dx, py0 = y[0] * bg + dy;
        for (int k = 1; k < x.length; k++) {
            float px1 = x[k] * bg + dx, py1 = y[k] * bg + dy;
            if (!(Math.max(px0, px1) < -w || Math.min(px0, px1) > vw + w || Math.max(py0, py1) < -w || Math.min(py0, py1) > vh + w)) {
                float ddx = px1 - px0, ddy = py1 - py0;
                float len = (float) Math.sqrt(ddx * ddx + ddy * ddy);
                if (len > 0.01f) {
                    float ang = (float) Math.toDegrees(Math.atan2(ddy, ddx));
                    b.draw(px, px0, py0 - w / 2f, 0f, w / 2f, len, w, 1f, 1f, ang);
                    b.draw(px, px1 - w / 2f, py1 - w / 2f, w, w); // 转折处补方块
                }
            }
            px0 = px1;
            py0 = py1;
        }
    }
}
