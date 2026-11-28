package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.graphics.Texture$TextureWrap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.PixmapTextureData;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import java.util.List;
import java.util.Random;

/**
 * v394：地图美化第一批（基于 GPT v392）。
 *  1. 海：海域省份盖一层深蓝，带缓慢起伏的波纹高光（着色器，按地图坐标，随地图移动）；
 *     近岸画一圈浅色泡沫带。
 *  2. 首都：每个国家首都画金色菱形标记（拉远也能看到），拉近后稍大。
 *  4. 云：拉到很远时地图上飘两层薄云，随地图移动并缓慢漂移，拉近淡出。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Map394 {
    private Map394() {}

    private static final String VERT =
            "attribute vec4 a_position;\nattribute vec4 a_color;\nattribute vec2 a_texCoord0;\n"
            + "uniform mat4 u_projTrans;\nvarying vec4 v_color;\nvarying vec2 v_tex;\nvarying vec2 v_world;\n"
            + "void main(){\n v_color = a_color;\n v_color.a *= 255.0/254.0;\n v_tex = a_texCoord0;\n"
            + " v_world = a_position.xy;\n gl_Position = u_projTrans * a_position;\n}\n";
    private static final String FRAG =
            "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "varying vec4 v_color;\nvarying vec2 v_tex;\nvarying vec2 v_world;\n"
            + "uniform sampler2D u_texture;\nuniform float u_time;\nuniform vec2 u_origin;\nuniform float u_alpha;\n"
            + "void main(){\n float mask = texture2D(u_texture, v_tex).a;\n"
            + " vec2 p = (v_world - u_origin) * 0.045;\n"
            + " float w = sin(p.x * 1.7 + p.y * 0.6 + u_time * 0.55) * 0.5 + sin(p.y * 2.3 - p.x * 0.4 - u_time * 0.4) * 0.35"
            + " + sin((p.x + p.y) * 4.1 + u_time * 0.9) * 0.15;\n"
            + " float crest = smoothstep(0.55, 0.95, w);\n"
            + " vec3 deep = vec3(0.055, 0.135, 0.245);\n vec3 lit = vec3(0.30, 0.46, 0.60);\n"
            + " vec3 col = mix(deep, lit, crest * 0.55 + (w * 0.5 + 0.5) * 0.10);\n"
            + " gl_FragColor = vec4(col, mask * u_alpha * v_color.a);\n}\n";

    private static ShaderProgram sea;
    private static boolean seaFailed;
    private static Texture white, cloud;
    private static TextureRegion whiteRegion;
    private static long frameId = -1;
    private static final long START = System.currentTimeMillis();

    private static float scale() {
        try {
            return CFG.map.getMapScale().getCurrentScale();
        } catch (RuntimeException ex) {
            return 1f;
        }
    }

    private static float step(float lo, float hi, float v) {
        if (v <= lo) return 0f;
        if (v >= hi) return 1f;
        float t = (float) (Math.log(v / lo) / Math.log(hi / lo));
        return t * t * (3f - 2f * t);
    }

    private static boolean inGame() {
        return CFG.menuManager != null && CFG.menuManager.getInGameView();
    }

    private static void textures() {
        if (white != null) return;
        Pixmap w = new Pixmap(2, 2, Pixmap$Format.RGBA8888);
        w.setColor(Color.WHITE);
        w.fill();
        white = managed(w);
        whiteRegion = new TextureRegion(white);

        // 云：多层值噪声叠加（fBm），只用透明度
        int n = 256;
        Random r = new Random(394);
        float[][] layers = new float[4][];
        int[] grid = {8, 16, 32, 64};
        for (int l = 0; l < 4; l++) {
            int g = grid[l];
            layers[l] = new float[g * g];
            for (int i = 0; i < g * g; i++) layers[l][i] = r.nextFloat();
        }
        Pixmap c = new Pixmap(n, n, Pixmap$Format.RGBA8888);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float v = 0f, amp = 0.55f, sum = 0f;
                for (int l = 0; l < 4; l++) {
                    int g = grid[l];
                    float fx = x * (float) g / n, fy = y * (float) g / n;
                    int ix = (int) fx, iy = (int) fy;
                    float tx = fx - ix, ty = fy - iy;
                    tx = tx * tx * (3 - 2 * tx);
                    ty = ty * ty * (3 - 2 * ty);
                    int x1 = (ix + 1) % g, y1 = (iy + 1) % g;
                    float[] a = layers[l];
                    float s00 = a[iy * g + ix], s10 = a[iy * g + x1], s01 = a[y1 * g + ix], s11 = a[y1 * g + x1];
                    v += amp * (s00 + (s10 - s00) * tx + (s01 - s00) * ty + (s00 - s10 - s01 + s11) * tx * ty);
                    sum += amp;
                    amp *= 0.5f;
                }
                v /= sum;
                float alpha = Math.max(0f, Math.min(1f, (v - 0.52f) * 3.2f));
                c.setColor(1f, 1f, 1f, alpha * 0.85f);
                c.drawPixel(x, y);
            }
        }
        cloud = managed(c);
        cloud.setWrap(Texture$TextureWrap.Repeat, Texture$TextureWrap.Repeat);
        cloud.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
    }

    /** 受管纹理：安卓切后台再回来、GL 环境重建后自动重新上传（像素图保留在内存里）。 */
    private static Texture managed(Pixmap p) {
        return new Texture(new PixmapTextureData(p, p.getFormat(), false, false, true));
    }

    private static ShaderProgram seaShader() {
        if (sea != null || seaFailed) return sea;
        ShaderProgram.pedantic = false;
        ShaderProgram s = new ShaderProgram(VERT, FRAG);
        if (!s.isCompiled()) {
            seaFailed = true;
            try {
                Gdx.app.error("Map394", s.getLog());
            } catch (RuntimeException ignored) {}
            s.dispose();
            return null;
        }
        sea = s;
        return sea;
    }

    // ------------------------------------------------------------ 1：海与近岸泡沫（地图缩放阶段、画边界之前）

    static void sea(SpriteBatch b) {
        long id = Gdx.graphics.getFrameId();
        if (id == frameId) return;
        frameId = id;
        if (!inGame()) return;
        try {
            textures();
            float s = Math.max(0.05f, scale());
            Color keep = new Color(b.getColor());
            ShaderProgram prev = b.getShader();
            ShaderProgram sh = seaShader();
            if (sh != null) {
                Game g = CFG.game;
                Map_Coordinates mc = CFG.map.getMapCoordinates();
                b.setShader(sh);
                sh.setUniformf("u_time", (System.currentTimeMillis() - START) / 1000f);
                sh.setUniformf("u_origin", mc.getPosX(), mc.getPosY());
                sh.setUniformf("u_alpha", 0.62f - 0.12f * step(0.8f, 2.2f, s));
                b.setColor(Color.WHITE);
                int n = CFG.NUM_OF_SEA_PROVINCES_IN_VIEW;
                try {
                    for (int i = 0; i < n; i++) {
                        Province p = g.getProvince(g.getSeaProvinceInViewID(i));
                        if (p == null || !p.getSeaProvince()) continue;
                        try {
                            p.drawLandProvince(b);
                        } catch (RuntimeException skip) {
                            // 没有轮廓图的海域省份跳过
                        }
                    }
                } finally {
                    b.setShader(prev);
                }
            }
            foam(b, s);
            b.setColor(keep);
        } catch (RuntimeException ignored) {
            // 着色器已在 finally 里恢复
        }
    }

    private static void foam(SpriteBatch b, float s) {
        Game g = CFG.game;
        int n = CFG.NUM_OF_PROVINCES_IN_VIEW;
        int posY = CFG.map.getMapCoordinates().getPosY();
        float wide = Math.max(1.5f, 7f / s), thin = Math.max(1f, 2.5f / s);
        for (int pass = 0; pass < 2; pass++) {
            float t = pass == 0 ? wide : thin;
            b.setColor(0.78f, 0.88f, 0.92f, pass == 0 ? 0.16f : 0.38f);
            for (int i = 0; i < n; i++) {
                Province p = g.getProvince(g.getProvinceInViewID(i));
                if (p == null || p.getSeaProvince()) continue;
                List borders = p.getProvinceBordersLandBySea();
                if (borders == null) continue;
                int bn = Math.min(p.getProvinceBordersLandBySeaSize(), borders.size());
                int tx = p.getTranslateProvincePosX();
                for (int j = 0; j < bn; j++) {
                    Province_Border pb = (Province_Border) borders.get(j);
                    if (pb == null) continue;
                    List lines = pb.provinceBorderLine;
                    int ln = Math.min(pb.iProvinceBorderLineSize, lines.size());
                    for (int q = 0; q < ln; q++) {
                        Province_Border_Line l = (Province_Border_Line) lines.get(q);
                        b.draw(whiteRegion, l.getPosX() + tx, l.getPosY() + posY - t / 2f, 0f, t / 2f,
                                Math.max(1, l.getWidth()), t, 1f, 1f, l.getAngle());
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ 4：云（界面阶段、地图叠加层之前，屏幕坐标）

    static void clouds(SpriteBatch b) {
        if (!inGame()) return;
        try {
            float s = scale();
            float a = 1f - step(0.42f, 0.85f, s);
            if (a <= 0.01f) return;
            textures();
            Map_Coordinates mc = CFG.map.getMapCoordinates();
            Color keep = new Color(b.getColor());
            float t = (System.currentTimeMillis() - START) / 1000f;
            float w = CFG.GAME_WIDTH, h = CFG.GAME_HEIGHT;
            for (int l = 0; l < 2; l++) {
                float tile = (l == 0 ? 2400f : 1500f) * s; // 屏幕上一格云的大小，随缩放
                float drift = t * (l == 0 ? 6f : 10f);
                float u = (-mc.getPosX() * s + drift) / tile, v = (-mc.getPosY() * s + drift * 0.3f) / tile;
                b.setColor(1f, 1f, 1f, a * (l == 0 ? 0.55f : 0.35f));
                b.draw(cloud, 0f, 0f, w, h, u, v, u + w / tile, v + h / tile);
            }
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }

    // ------------------------------------------------------------ 2：首都标记（地图叠加层，跟透视走）

    static void capitals(SpriteBatch b) {
        if (!inGame()) return;
        try {
            float s = scale();
            if (s < 0.3f) return;
            textures();
            Game g = CFG.game;
            int bg = CFG.map.getMapBG().getMapScale();
            int posY = CFG.map.getMapCoordinates().getPosY();
            Color keep = new Color(b.getColor());
            float size = Math.max(7f, Math.min(15f, 9f * (float) Math.sqrt(s))) * Math.max(1f, CFG.DENSITY * 0.6f);
            int civs = g.getCivsSize();
            for (int c = 1; c < civs; c++) {
                Civilization civ = g.getCiv(c);
                if (civ == null) continue;
                int cap = civ.getCapitalProvinceID();
                if (cap < 0) continue;
                Province p = g.getProvince(cap);
                if (p == null || p.getCivID() != c || p.getCitiesSize() <= 0) continue;
                City city = p.getCity(0);
                float x = (city.getPosX() * bg + p.getTranslateProvincePosX()) * s;
                float y = (city.getPosY() * bg + posY) * s;
                if (x < -size || y < -size || x > CFG.GAME_WIDTH + size || y > CFG.GAME_HEIGHT + size) continue;
                float o = size + 3f;
                b.setColor(0.08f, 0.07f, 0.05f, 0.85f);
                b.draw(whiteRegion, x - o / 2f, y - o / 2f, o / 2f, o / 2f, o, o, 1f, 1f, 45f);
                b.setColor(0.98f, 0.80f, 0.30f, 1f);
                b.draw(whiteRegion, x - size / 2f, y - size / 2f, size / 2f, size / 2f, size, size, 1f, 1f, 45f);
                b.setColor(1f, 0.95f, 0.75f, 1f);
                float in = size * 0.38f;
                b.draw(whiteRegion, x - in / 2f, y - in / 2f, in / 2f, in / 2f, in, in, 1f, 1f, 45f);
            }
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }
}
