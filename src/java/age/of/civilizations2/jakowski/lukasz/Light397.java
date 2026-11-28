package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.PixmapTextureData;

/**
 * v397：光影（基于 GPT v394i 的地形明暗之上）。
 *  · 昼夜：按游戏日期算太阳直射点（季节决定南北），每回合太阳换一个时刻，地图上有一条柔和的晨昏线，
 *    夜半球压暗成深蓝，晨昏线附近带一点橙色霞光。回合之间不动，不额外耗电。
 *  · 城市灯光：夜半球的城市亮起暖黄色小光点，大城市更亮。
 *  · 暗角：屏幕四角轻微压暗，把视线收向中间。
 * 经纬度换算沿用 Rivers395 按城市名做的对位；对位失败时不画昼夜和灯光，暗角照常。
 */
final class Light397 {
    private Light397() {}

    private static Texture white, glow, vignette;
    private static long frameId = -1;
    private static final int GX = 28, GY = 16;
    private static float[] verts = new float[GX * GY * 20];
    // 城市（地图数据坐标、经纬度）
    private static Object citiesFor;
    private static float[] cx, cy, cLat, cLon, cSize;
    private static int cn;

    private static Texture managed(Pixmap p) {
        return new Texture(new PixmapTextureData(p, p.getFormat(), false, false, true));
    }

    private static void textures() {
        if (white != null) return;
        Pixmap w = new Pixmap(2, 2, Pixmap$Format.RGBA8888);
        w.setColor(Color.WHITE);
        w.fill();
        white = managed(w);
        Pixmap g = new Pixmap(32, 32, Pixmap$Format.RGBA8888);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            float d = (float) Math.hypot((x + 0.5f) / 16f - 1f, (y + 0.5f) / 16f - 1f);
            float a = Math.max(0f, 1f - d);
            g.setColor(1f, 1f, 1f, a * a);
            g.drawPixel(x, y);
        }
        glow = managed(g);
        glow.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
        Pixmap v = new Pixmap(64, 64, Pixmap$Format.RGBA8888);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            float dx = (x + 0.5f) / 32f - 1f, dy = (y + 0.5f) / 32f - 1f;
            float d = (float) Math.sqrt(dx * dx * 0.85f + dy * dy * 1.15f);
            float a = Math.max(0f, Math.min(1f, (d - 0.62f) / 0.55f));
            v.setColor(0f, 0f, 0.02f, a * a);
            v.drawPixel(x, y);
        }
        vignette = managed(v);
        vignette.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
    }

    private static boolean inGame() {
        return CFG.menuManager != null && CFG.menuManager.getInGameView();
    }

    private static float scale() {
        try {
            return Math.max(0.05f, CFG.map.getMapScale().getCurrentScale());
        } catch (RuntimeException ex) {
            return 1f;
        }
    }

    // ------------------------------------------------------------ 太阳

    private static double declination, hourUtc;

    private static void sun() {
        int m = Math.max(1, Math.min(12, Game_Calendar.currentMonth));
        int d = Math.max(1, Math.min(31, Game_Calendar.currentDay));
        int[] start = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};
        int doy = start[m - 1] + d;
        declination = Math.toRadians(23.44 * Math.sin(2 * Math.PI * (284 + doy) / 365.0));
        // 每回合换一个时刻（三天一回合，时刻按回合号错开，避免总在同一时刻）
        hourUtc = (Game_Calendar.TURN_ID * 7.0 + 10.0) % 24.0;
    }

    /** 太阳高度角的正弦。 */
    private static float sinElev(double latDeg, double lonDeg) {
        double la = Math.toRadians(latDeg);
        double h = Math.toRadians((hourUtc - 12.0) * 15.0 + lonDeg);
        return (float) (Math.sin(la) * Math.sin(declination) + Math.cos(la) * Math.cos(declination) * Math.cos(h));
    }

    // ------------------------------------------------------------ 地图坐标 ↔ 经纬度

    private static double lonOf(double x) {
        double[] f = Rivers395.fitX;
        return (x - f[0]) / f[1];
    }

    private static double latOf(double y) {
        double[] f = Rivers395.fitY;
        double m = (y - f[0]) / f[1];
        for (int i = 0; i < 8; i++) {
            double v = f[0] + f[1] * m + f[2] * m * m + f[3] * m * m * m - y;
            double dv = f[1] + 2 * f[2] * m + 3 * f[3] * m * m;
            if (Math.abs(dv) < 1e-9) break;
            m -= v / dv;
            if (m > 3.2) m = 3.2;
            if (m < -3.2) m = -3.2;
        }
        return Math.toDegrees(2 * Math.atan(Math.exp(m)) - Math.PI / 2);
    }

    private static float night(float se) {
        // se > 0.06 全亮；se < -0.16 全暗；之间平滑
        float t = (0.06f - se) / 0.22f;
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    // ------------------------------------------------------------ 昼夜 + 城市灯光（地图缩放阶段）

    static void draw(SpriteBatch b) {
        long id = Gdx.graphics.getFrameId();
        if (id == frameId) return;
        frameId = id;
        if (!inGame()) return;
        try {
            if (!Rivers395.ready()) return;
            textures();
            sun();
            float s = scale();
            int bg = CFG.map.getMapBG().getMapScale();
            Map_Coordinates mc = CFG.map.getMapCoordinates();
            float ox = mc.getPosX(), oy = mc.getPosY();
            float vw = CFG.GAME_WIDTH / s, vh = CFG.GAME_HEIGHT / s;
            Color keep = new Color(b.getColor());
            b.setColor(Color.WHITE);
            // 夜色网格：每个格点算一次太阳高度，顶点颜色插值成柔和的晨昏线
            float[] se = new float[(GX + 1) * (GY + 1)];
            for (int j = 0; j <= GY; j++) for (int i = 0; i <= GX; i++) {
                float wx = vw * i / GX, wy = vh * j / GY;
                double lon = lonOf((wx - ox) / bg), lat = latOf((wy - oy) / bg);
                lon = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
                se[j * (GX + 1) + i] = Math.abs(lat) > 89.0 ? -1f : sinElev(lat, lon);
            }
            int q = 0;
            for (int pass = 0; pass < 2; pass++) {
                q = 0;
                for (int j = 0; j < GY; j++) for (int i = 0; i < GX; i++) {
                    int a = j * (GX + 1) + i;
                    float x0 = vw * i / GX, x1 = vw * (i + 1) / GX, y0 = vh * j / GY, y1 = vh * (j + 1) / GY;
                    q = quad(q, x0, y0, x1, y1, col(pass, se[a]), col(pass, se[a + GX + 1]), col(pass, se[a + GX + 2]), col(pass, se[a + 1]));
                }
                b.draw(white, verts, 0, q);
            }
            lights(b, s, bg, ox, oy, vw, vh);
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }

    /** pass 0：夜色；pass 1：晨昏霞光。 */
    private static float col(int pass, float se) {
        if (pass == 0) {
            float n = night(se);
            return Color.toFloatBits(0.02f, 0.04f, 0.12f, 0.40f * n);
        }
        float t = 1f - Math.min(1f, Math.abs(se + 0.04f) / 0.10f);
        return Color.toFloatBits(1f, 0.55f, 0.22f, 0.10f * t * t);
    }

    /** 顶点顺序（y 朝下的相机）：左上、左下、右下、右上，各 5 个浮点（x, y, 颜色, u, v）。 */
    private static int quad(int q, float x0, float y0, float x1, float y1, float cTL, float cBL, float cBR, float cTR) {
        float[] v = verts;
        v[q] = x0; v[q + 1] = y0; v[q + 2] = cTL; v[q + 3] = 0; v[q + 4] = 0;
        v[q + 5] = x0; v[q + 6] = y1; v[q + 7] = cBL; v[q + 8] = 0; v[q + 9] = 1;
        v[q + 10] = x1; v[q + 11] = y1; v[q + 12] = cBR; v[q + 13] = 1; v[q + 14] = 1;
        v[q + 15] = x1; v[q + 16] = y0; v[q + 17] = cTR; v[q + 18] = 1; v[q + 19] = 0;
        return q + 20;
    }

    private static void cities() {
        Game g = CFG.game;
        Object stamp = g == null ? null : g.toString() + "#" + g.getProvincesSize();
        if (stamp == null || stamp.equals(citiesFor)) return;
        citiesFor = stamp;
        int total = 0, np = g.getProvincesSize();
        for (int i = 0; i < np; i++) {
            Province p = g.getProvince(i);
            if (p != null && !p.getSeaProvince()) total += p.getCitiesSize();
        }
        cx = new float[total]; cy = new float[total]; cLat = new float[total]; cLon = new float[total]; cSize = new float[total];
        cn = 0;
        for (int i = 0; i < np; i++) {
            Province p = g.getProvince(i);
            if (p == null || p.getSeaProvince()) continue;
            for (int c = 0; c < p.getCitiesSize() && cn < total; c++) {
                City city = p.getCity(c);
                if (city == null) continue;
                cx[cn] = city.getPosX();
                cy[cn] = city.getPosY();
                cLon[cn] = (float) lonOf(cx[cn]);
                cLat[cn] = (float) latOf(cy[cn]);
                cSize[cn] = 0.7f + 0.3f * Math.max(0, Math.min(3, city.getCityLevel()));
                cn++;
            }
        }
    }

    private static void lights(SpriteBatch b, float s, int bg, float ox, float oy, float vw, float vh) {
        float a = Math.min(1f, Math.max(0f, (s - 0.35f) / 0.25f)) * Math.min(1f, Math.max(0f, (2.4f - s) / 0.8f));
        if (a <= 0.01f) return;
        cities();
        float wrap = (float) (Rivers395.fitX[1] * 360.0 * bg);
        for (int i = 0; i < cn; i++) {
            float n = night(sinElev(cLat[i], cLon[i]));
            if (n < 0.25f) continue;
            float wy = cy[i] * bg + oy;
            if (wy < -20 / s || wy > vh + 20 / s) continue;
            float wx = cx[i] * bg + ox;
            if (wx < -20 / s) wx += wrap;
            else if (wx > vw + 20 / s) wx -= wrap;
            if (wx < -20 / s || wx > vw + 20 / s) continue;
            float size = 7f * cSize[i] / s;
            b.setColor(1f, 0.82f, 0.48f, 0.55f * a * n);
            b.draw(glow, wx - size / 2f, wy - size / 2f, size, size);
            float core = size * 0.35f;
            b.setColor(1f, 0.95f, 0.8f, 0.8f * a * n);
            b.draw(glow, wx - core / 2f, wy - core / 2f, core, core);
        }
    }

    // ------------------------------------------------------------ 暗角（界面阶段、地图叠加层之前，屏幕坐标）

    static void vignette(SpriteBatch b) {
        if (!inGame()) return;
        try {
            textures();
            Color keep = new Color(b.getColor());
            b.setColor(1f, 1f, 1f, 0.42f);
            b.draw(vignette, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT);
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }
}
