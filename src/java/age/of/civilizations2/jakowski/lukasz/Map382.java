package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.graphics.Texture$TextureWrap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Matrix4;
import java.util.List;
import java.util.Random;

/**
 * v382：地图质感向 HOI4 靠拢。
 *  1. 边界：国界加一圈本国颜色的柔光（宽、淡两层），省界随缩放变淡（远看几乎看不见，拉近才清楚）。
 *  2. 远景雾：地图斜过来以后屏幕顶部加一层蓝灰色渐变雾，倾角越大越浓，俯视时没有。
 *  3. 直立兵牌：斜视时兵牌只跟着地图移动位置，牌子本身正对屏幕，不被压扁。
 *  4. 国家色纹理：国家色块上盖一层随地图移动的细纸纹，远看更明显；国界柔光让颜色在边界处更浓。
 *  6. 国名：深色半透明大字（HOI4 风格），沿原来的弯曲路径排布，字号放大 1.2 倍。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Map382 {
    private Map382() {}

    private static long frameId = -1;
    private static Texture white, paper, fog;
    private static TextureRegion whiteRegion;
    private static float baseBorderAlpha = -1f;
    private static final Color tmp = new Color();
    private static final Matrix4 oldTransform = new Matrix4(), moved = new Matrix4();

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

    private static void textures() {
        if (white != null) return;
        Pixmap w = new Pixmap(2, 2, Pixmap$Format.RGBA8888);
        w.setColor(Color.WHITE);
        w.fill();
        white = new Texture(w);
        w.dispose();
        whiteRegion = new TextureRegion(white);

        // 纸纹：平滑的值噪声，深褐色、只带透明度，叠在国家色上像旧地图纸面。
        int n = 128;
        Random r = new Random(382);
        float[] g = new float[17 * 17];
        for (int i = 0; i < g.length; i++) g[i] = r.nextFloat();
        Pixmap p = new Pixmap(n, n, Pixmap$Format.RGBA8888);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float fx = x * 16f / n, fy = y * 16f / n;
                int ix = (int) fx, iy = (int) fy;
                float tx = fx - ix, ty = fy - iy;
                tx = tx * tx * (3 - 2 * tx);
                ty = ty * ty * (3 - 2 * ty);
                int x1 = (ix + 1) % 16, y1 = (iy + 1) % 16;
                float a = g[iy * 17 + ix], b = g[iy * 17 + x1], c = g[y1 * 17 + ix], d = g[y1 * 17 + x1];
                float v = a + (b - a) * tx + (c - a) * ty + (a - b - c + d) * tx * ty;
                float fine = r.nextFloat();
                float alpha = 0.10f * v + 0.06f * fine;
                p.setColor(0.24f, 0.20f, 0.15f, Math.min(1f, alpha));
                p.drawPixel(x, y);
            }
        }
        paper = new Texture(p);
        paper.setWrap(Texture$TextureWrap.Repeat, Texture$TextureWrap.Repeat);
        paper.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
        p.dispose();

        // 远景雾：竖直渐变，上浓下淡。
        Pixmap f = new Pixmap(1, 64, Pixmap$Format.RGBA8888);
        for (int y = 0; y < 64; y++) {
            float t = 1f - y / 63f;
            f.setColor(0.70f, 0.76f, 0.83f, t * t * 0.72f);
            f.drawPixel(0, y);
        }
        fog = new Texture(f);
        fog.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
        f.dispose();
    }

    // ------------------------------------------------------------ 1 + 4：纸纹、国界柔光、省界淡出

    /** 地图缩放阶段、画边界之前调用（每帧只做一次）。 */
    static void borders(SpriteBatch b) {
        long id = Gdx.graphics.getFrameId();
        if (id == frameId) return;
        frameId = id;
        try {
            if (CFG.menuManager == null || !CFG.menuManager.getInGameView()) return;
            textures();
            float s = Math.max(0.05f, scale());
            fadeProvinceBorders(s);
            Color keep = new Color(b.getColor());
            drawPaper(b, s);
            drawGlow(b, s);
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }

    private static void fadeProvinceBorders(float s) {
        Color c = CFG.COLOR_PROVINCE_STRAIGHT;
        if (c == null) return;
        if (baseBorderAlpha < 0) baseBorderAlpha = c.a;
        c.a = baseBorderAlpha * (0.12f + 0.88f * step(0.8f, 1.8f, s));
    }

    private static void drawPaper(SpriteBatch b, float s) {
        Map_Coordinates mc = CFG.map.getMapCoordinates();
        float w = CFG.GAME_WIDTH / s, h = CFG.GAME_HEIGHT / s;
        float tile = 384f; // 地图像素一格，跟着地图移动
        float u = -mc.getPosX() / tile, v = -mc.getPosY() / tile;
        float strength = 1f - 0.45f * step(0.6f, 1.8f, s);
        b.setColor(1f, 1f, 1f, strength);
        b.draw(paper, 0f, 0f, w, h, u, v, u + w / tile, v + h / tile);
    }

    private static void drawGlow(SpriteBatch b, float s) {
        Game g = CFG.game;
        int n = CFG.NUM_OF_PROVINCES_IN_VIEW;
        float wide = Math.max(1.5f, 9f / s), mid = Math.max(1f, 4.5f / s);
        float far = 1f - step(1.2f, 2.6f, s) * 0.35f; // 拉近时光晕略收
        int posY = CFG.map.getMapCoordinates().getPosY();
        for (int i = 0; i < n; i++) {
            Province p = g.getProvince(g.getProvinceInViewID(i));
            if (p == null || p.getSeaProvince() || p.getWasteland() >= 0) continue;
            int civ = p.getCivID();
            if (civ <= 0) continue;
            Civilization c = g.getCiv(civ);
            if (c == null) continue;
            float r = c.getR() / 255f, gg = c.getG() / 255f, bb = c.getB() / 255f;
            List borders = p.lProvinceBordersLandByLand;
            int bn = Math.min(p.iProvinceBordersLandByLandSize, borders == null ? 0 : borders.size());
            int tx = p.getTranslateProvincePosX();
            for (int j = 0; j < bn; j++) {
                Province_Border pb = (Province_Border) borders.get(j);
                if (pb == null || !pb.getIsCivilizationBorder()) continue;
                List lines = pb.provinceBorderLine;
                int ln = Math.min(pb.iProvinceBorderLineSize, lines.size());
                for (int pass = 0; pass < 2; pass++) {
                    float t = pass == 0 ? wide : mid;
                    b.setColor(r, gg, bb, (pass == 0 ? 0.20f : 0.34f) * far);
                    for (int q = 0; q < ln; q++) {
                        Province_Border_Line l = (Province_Border_Line) lines.get(q);
                        float x = l.getPosX() + tx, y = l.getPosY() + posY;
                        b.draw(whiteRegion, x, y - t / 2f, 0f, t / 2f, Math.max(1, l.getWidth()), t, 1f, 1f, l.getAngle());
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ 2：远景雾

    /** 界面阶段、地图叠加层之前调用（屏幕坐标）。 */
    static void haze(SpriteBatch b) {
        try {
            float k = Tilt381.drawnK;
            if (k <= 0.001f || CFG.menuManager == null || !CFG.menuManager.getInGameView()) return;
            textures();
            float t = Math.min(1f, k / Tilt381.KMAX);
            Color keep = new Color(b.getColor());
            b.setColor(1f, 1f, 1f, t);
            float h = CFG.GAME_HEIGHT * (0.22f + 0.20f * t);
            // 相机 y 朝下：纹理第 0 行（最浓）放在屏幕顶端
            b.draw(fog, 0f, 0f, CFG.GAME_WIDTH, h, 0f, 0f, 1f, 1f);
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }

    // ------------------------------------------------------------ 3：直立兵牌

    /** 替代 Province.drawArmy 里的 DivisionMap.draw：斜视时牌子正对屏幕，只把位置换到透视后的位置。 */
    static boolean army(Province p, SpriteBatch b, float f) {
        float k = Tilt381.drawnK;
        if (k == 0f || p == null) return DivisionMap.draw(p, b, f);
        float s = scale();
        int ax, ay;
        try {
            ax = SeaMap.x(p, s);
            ay = SeaMap.y(p, s);
        } catch (RuntimeException ex) {
            return DivisionMap.draw(p, b, f);
        }
        boolean scaled = Math.abs(AoCGame.camera.viewportWidth - CFG.GAME_WIDTH) > 1f;
        float dx = Tilt381.sx(ax, ay) - ax, dy = Tilt381.sy(ax, ay) - ay;
        if (scaled && s > 0) {
            dx /= s;
            dy /= s;
        }
        oldTransform.set(b.getTransformMatrix());
        b.setProjectionMatrix(AoCGame.camera.combined);
        b.setTransformMatrix(moved.set(oldTransform).translate(dx, dy, 0f));
        try {
            return DivisionMap.draw(p, b, f);
        } finally {
            b.setTransformMatrix(oldTransform);
            Tilt381.on(b);
        }
    }

    // ------------------------------------------------------------ 6：国名

    static float nameScale(float s) {
        return s * 1.2f;
    }

    /** 国名改成 HOI4 那样的深色半透明字。 */
    static void tintName(Color c) {
        if (c == null) return;
        float a = c.a;
        c.set(0.10f, 0.09f, 0.08f, Math.min(1f, a) * 0.78f);
    }
}
