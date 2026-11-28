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
 * 画法（v396，照 HOI4）：
 *  · 河道是软边的水带，不再是描边线：横截面两侧渐隐、中间一条亮水光，转折处用圆形接头。
 *  · 粗细按河流等级；源头（不接别的河段的起点）一段内由 35% 渐宽到全宽，接合处不突变。
 *  · 先画在国家色下面，像画进地形里，再按缩放在国家色上叠一层半透明，拉近时清楚、拉远时被国家色盖住。
 *  · 宽度随缩放略微变宽（像真实河宽），大河缩放 0.45 起淡入，中河 0.7 起，小河 1.0 起。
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
    private static float[][] frac;         // 每个点的宽度系数（源头收细 0.35 → 1）
    private static float[] minX, maxX, minY, maxY;
    private static Map<String, float[]> places;
    private static float wrapData;          // 地图一圈的数据宽度（360° 对应）
    /** v397：对位结果给昼夜光影用。x = fitX[0] + fitX[1]·经度；y = fitY[0..3] 作用于墨卡托纬度。 */
    static double[] fitX, fitY;

    /** 读入数据并对位（不画河流也可调用）。成功返回 true。 */
    static boolean ready() {
        try {
            load();
            return loaded && fit() && fitX != null;
        } catch (RuntimeException ex) {
            return false;
        }
    }
    private static long frameId = -1;
    private static Texture white, bandTex, capTex;
    private static TextureRegion px, band, cap;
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
            // 水带横截面：两侧软边渐隐，中间稍亮
            Pixmap bp = new Pixmap(1, 32, Pixmap$Format.RGBA8888);
            for (int y = 0; y < 32; y++) {
                float d = Math.abs((y + 0.5f) / 16f - 1f);          // 0 中心 → 1 边缘
                float a = d < 0.55f ? 1f : Math.max(0f, 1f - (d - 0.55f) / 0.45f);
                a = a * a * (3f - 2f * a);
                float lift = Math.max(0f, 1f - d / 0.35f) * 0.22f;  // 中间水光
                bp.setColor(Math.min(1f, 0.82f + lift), Math.min(1f, 0.90f + lift), 1f, a);
                bp.drawPixel(0, y);
            }
            bandTex = new Texture(new PixmapTextureData(bp, bp.getFormat(), false, false, true));
            bandTex.setFilter(com.badlogic.gdx.graphics.Texture$TextureFilter.Linear, com.badlogic.gdx.graphics.Texture$TextureFilter.Linear);
            band = new TextureRegion(bandTex);
            // 圆形接头：同样的软边
            Pixmap cp = new Pixmap(32, 32, Pixmap$Format.RGBA8888);
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                float d = (float) Math.sqrt(Math.pow((x + 0.5f) / 16f - 1f, 2) + Math.pow((y + 0.5f) / 16f - 1f, 2));
                float a = d < 0.55f ? 1f : Math.max(0f, 1f - (d - 0.55f) / 0.45f);
                a = a * a * (3f - 2f * a);
                cp.setColor(0.82f, 0.90f, 1f, a);
                cp.drawPixel(x, y);
            }
            capTex = new Texture(new PixmapTextureData(cp, cp.getFormat(), false, false, true));
            capTex.setFilter(com.badlogic.gdx.graphics.Texture$TextureFilter.Linear, com.badlogic.gdx.graphics.Texture$TextureFilter.Linear);
            cap = new TextureRegion(capTex);
            loaded = true;
        } catch (Exception ex) {
            failed = true;
        }
    }

    private static long cell(float lo, float la) {
        return ((long) Math.round(lo / 0.03f) << 32) ^ (Math.round(la / 0.03f) & 0xffffffffL);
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
        fitX = fitY = null;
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
        fitX = cx;
        fitY = cy;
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
        // 源头收细：河道起点不接任何别的河段时，从起点开始一段距离内由 35% 渐宽到 100%。
        // Natural Earth 的河段基本按流向数字化（起点在上游）；接着别的河段的起点不收细，避免河中间突然变细。
        java.util.HashMap<Long, Integer> cells = new java.util.HashMap<Long, Integer>();
        for (int i = 0; i < nl; i++)
            for (int k = 0; k < lon[i].length; k++) {
                long c = cell(lon[i][k], lat[i][k]);
                Integer o = cells.get(c);
                cells.put(c, o == null ? i : (o == i ? i : -1)); // -1：多条河段共用
            }
        frac = new float[nl][];
        for (int i = 0; i < nl; i++) {
            int n = xs[i].length;
            frac[i] = new float[n];
            boolean free = true;
            for (int dxc = -1; dxc <= 1 && free; dxc++)
                for (int dyc = -1; dyc <= 1 && free; dyc++) {
                    Integer o = cells.get(cell(lon[i][0] + dxc * 0.03f, lat[i][0] + dyc * 0.03f));
                    if (o != null && o != i) free = false;
                }
            float total = 0f;
            float[] d = new float[n];
            for (int k = 1; k < n; k++) {
                total += (float) Math.hypot(xs[i][k] - xs[i][k - 1], ys[i][k] - ys[i][k - 1]);
                d[k] = total;
            }
            float lt = Math.min(total * 0.4f, 40f);
            for (int k = 0; k < n; k++) frac[i][k] = !free || lt <= 0 ? 1f : Math.min(1f, 0.35f + 0.65f * d[k] / lt);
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

    /** 国家色之前：河道画进地形里。 */
    static void under(SpriteBatch b) {
        paint(b, 1f, 0);
    }

    /** 国家色之后、国界之前：按缩放叠一层，拉近时河流能透出国家色。 */
    static void draw(SpriteBatch b) {
        float s = scale();
        paint(b, 0.15f + 0.45f * step(0.8f, 2.0f, s), 1);
    }

    private static final long[] frames = {-1, -1};

    private static float scale() {
        try {
            return Math.max(0.05f, CFG.map.getMapScale().getCurrentScale());
        } catch (RuntimeException ex) {
            return 1f;
        }
    }

    private static void paint(SpriteBatch b, float alpha, int slot) {
        long id = Gdx.graphics.getFrameId();
        if (frames[slot] == id) return;
        frames[slot] = id;
        try {
            if (alpha <= 0.01f || CFG.menuManager == null || !CFG.menuManager.getInGameView()) return;
            load();
            if (!loaded || !fit()) return;
            float s = scale();
            float big = step(0.45f, 0.65f, s), mid = step(0.7f, 1.0f, s), small = step(1.0f, 1.4f, s);
            if (big <= 0f) return;
            int bg = CFG.map.getMapBG().getMapScale();
            Map_Coordinates mc = CFG.map.getMapCoordinates();
            float ox = mc.getPosX(), oy = mc.getPosY();
            float viewW = CFG.GAME_WIDTH / s, viewH = CFG.GAME_HEIGHT / s;
            float wrap = wrapData * bg;
            float zoomW = (float) Math.pow(Math.max(0.7f, Math.min(2.2f, s)), 0.6);
            Color keep = new Color(b.getColor());
            for (int i = 0; i < xs.length; i++) {
                int rk = rank[i];
                float a = rk <= 3 ? big : rk <= 5 ? mid : small;
                if (a <= 0f) continue;
                float wMouth = (rk <= 1 ? 5.0f : rk <= 3 ? 4.0f : rk <= 5 ? 2.9f : 2.0f) * zoomW / s;
                float y0 = minY[i] * bg + oy, y1 = maxY[i] * bg + oy;
                if (y1 < -wMouth || y0 > viewH + wMouth) continue;
                CORE.set(0.36f, 0.56f, 0.72f, a * alpha);
                b.setColor(CORE);
                for (int copy = -1; copy <= 1; copy++) {
                    float dx = ox + copy * wrap;
                    float x0 = minX[i] * bg + dx, x1 = maxX[i] * bg + dx;
                    if (x1 < -wMouth || x0 > viewW + wMouth) continue;
                    river(b, xs[i], ys[i], frac[i], bg, dx, oy, wMouth, viewW, viewH);
                }
            }
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }

    private static void river(SpriteBatch b, float[] x, float[] y, float[] f, int bg, float dx, float dy,
                              float wMouth, float vw, float vh) {
        float px0 = x[0] * bg + dx, py0 = y[0] * bg + dy;
        float w0 = wMouth * f[0];
        for (int k = 1; k < x.length; k++) {
            float px1 = x[k] * bg + dx, py1 = y[k] * bg + dy;
            float w1 = wMouth * f[k];
            float w = Math.max(w0, w1);
            if (!(Math.max(px0, px1) < -w || Math.min(px0, px1) > vw + w || Math.max(py0, py1) < -w || Math.min(py0, py1) > vh + w)) {
                float ddx = px1 - px0, ddy = py1 - py0;
                float len = (float) Math.sqrt(ddx * ddx + ddy * ddy);
                if (len > 0.01f) {
                    float ang = (float) Math.toDegrees(Math.atan2(ddy, ddx));
                    float wm = (w0 + w1) * 0.5f;
                    b.draw(band, px0, py0 - wm / 2f, 0f, wm / 2f, len, wm, 1f, 1f, ang);
                    b.draw(cap, px1 - w1 / 2f, py1 - w1 / 2f, w1, w1); // 圆形接头
                }
            }
            px0 = px1;
            py0 = py1;
            w0 = w1;
        }
    }
}
