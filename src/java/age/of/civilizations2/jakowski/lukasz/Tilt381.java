package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;

/**
 * v381：HOI4 式地图视角与国家色质感。
 *
 * 视角
 *  · 远看垂直俯视；放大后地图顶部向远处倾斜（透视），越近越斜，过渡平滑（按缩放的对数做 smoothstep，
 *    再按时间做指数缓动，缩放停下后倾角继续顺滑跟上）。
 *  · 做法：在地图各绘制阶段的投影矩阵左乘一个平面透视矩阵 M（NDC 中：X=(1+k)x/(1+ky)，Y=(y+k)/(1+ky)）。
 *    屏幕上部压缩、下部放大；屏幕四角都落在原来的可见范围里，地图不会出现空角。
 *  · 地图点击按 M 的逆变换换回地图坐标，点省份、点兵牌、框选都对得上。
 *  · 打开集团军操作台、画线、选目标、资源图等需要精确点地图的时候自动回到俯视（同样平滑过渡）。
 *
 * 国家色
 *  · 远看：国家色块接近不透明，纯色板块；拉近：色块逐渐变透明，露出地形，同样随缩放平滑过渡。
 *  · 以玩家在设置里的“省份透明度”为基准；在设置里改了会被当成新的基准。
 */
final class Tilt381 {
    private Tilt381() {}

    /** 最大倾斜系数（0.30 时屏幕底部约放大 1.9 倍，接近 HOI4 拉近时的角度）。 */
    static final float KMAX = 0.30f;
    /** 倾斜从这个缩放开始，到 TILT_FULL 达到最大。 */
    static final float TILT_START = 1.0f, TILT_FULL = 2.6f;
    /** 色块从 ALPHA_FAR 以下全不透明，到 ALPHA_NEAR 以上最透明。 */
    static final float ALPHA_FAR = 0.6f, ALPHA_NEAR = 1.8f;

    static float k;          // 当前倾斜
    static float drawnK;     // 本帧地图实际用的倾斜（点击换算用这个）
    private static long frameId = -1;
    private static final Matrix4 M = new Matrix4(), TMP = new Matrix4();

    private static int baseAlpha = -1, written = -1;

    private static float smooth(float a, float b, float v) {
        if (v <= a) return 0f;
        if (v >= b) return 1f;
        float t = (v - a) / (b - a);
        return t * t * (3f - 2f * t);
    }

    private static float scale() {
        try {
            return CFG.map.getMapScale().getCurrentScale();
        } catch (RuntimeException ex) {
            return 1f;
        }
    }

    private static float logStep(float lo, float hi, float s) {
        if (s <= 0) return 0f;
        return smooth((float) Math.log(lo), (float) Math.log(hi), (float) Math.log(s));
    }

    /** 需要精确点地图的模式：回到俯视。 */
    private static boolean flat() {
        try {
            if (CFG.menuManager == null || !CFG.menuManager.getInGameView()) return true;
            if (ArmyDesk.panel != null) return true;
            if (BattlePlans.picking != 0 || DivisionUi.picking || DivisionUi.eventPicking != null) return true;
            if (CFG.regroupArmyMode || CFG.migrateMode || SeaAreas.targeting) return true;
            if (ResourceMap.active()) return true;
            return false;
        } catch (RuntimeException ex) {
            return true;
        }
    }

    /** 每帧一次：更新倾斜与国家色透明度。 */
    private static void update() {
        long id = Gdx.graphics.getFrameId();
        if (id == frameId) return;
        frameId = id;
        float s = scale();
        float target = flat() ? 0f : KMAX * logStep(TILT_START, TILT_FULL, s);
        float dt = Math.min(0.1f, Math.max(0f, Gdx.graphics.getDeltaTime()));
        float a = 1f - (float) Math.exp(-dt * 6f);
        k += (target - k) * a;
        if (Math.abs(target - k) < 0.0008f) k = target;
        else {
            try {
                CFG.setRender_3(true);
            } catch (RuntimeException ignored) {}
        }
        alpha(s);
    }

    private static void alpha(float s) {
        try {
            SettingsManager sm = CFG.settingsManager;
            if (sm == null) return;
            int cur = sm.PROVINCE_ALPHA;
            if (baseAlpha < 0 || cur != written) baseAlpha = cur; // 玩家在设置里改过
            if (baseAlpha <= 0) return;
            float u = logStep(ALPHA_FAR, ALPHA_NEAR, s);
            float far = Math.max(baseAlpha, 235f);
            float near = Math.min(baseAlpha, 105f);
            int v = Math.max(1, Math.min(255, Math.round(far + (near - far) * u)));
            if (v != cur) {
                sm.PROVINCE_ALPHA = v;
                try {
                    CFG.setRender_3(true);
                } catch (RuntimeException ignored) {}
            }
            written = v;
        } catch (RuntimeException ignored) {}
    }

    private static Matrix4 tilted() {
        M.idt();
        float[] m = M.val;
        m[Matrix4.M00] = 1f + drawnK;
        m[Matrix4.M13] = drawnK;
        m[Matrix4.M31] = drawnK;
        return TMP.set(AoCGame.camera.combined).mulLeft(M);
    }

    /** 地图绘制阶段（缩放过的地图、地图细节、兵牌）开始时调用。 */
    static void map(SpriteBatch b) {
        try {
            update();
            drawnK = k;
            if (drawnK > 0.0005f) b.setProjectionMatrix(tilted());
        } catch (RuntimeException ignored) {}
    }

    /** 界面阶段里跟着地图走的叠加层（选中框、行军箭头、海军标记等）开始时调用。 */
    static void on(SpriteBatch b) {
        try {
            if (drawnK > 0.0005f) b.setProjectionMatrix(tilted());
        } catch (RuntimeException ignored) {}
    }

    /** 叠加层结束、回到界面时调用。 */
    static void off(SpriteBatch b) {
        try {
            if (drawnK > 0.0005f) b.setProjectionMatrix(AoCGame.camera.combined);
        } catch (RuntimeException ignored) {}
    }

    // ------------------------------------------------------------ 点击换算

    /** 屏幕坐标 → 地图绘制用的虚拟屏幕坐标（逆变换），返回 x<<32|y。 */
    static long toMap(int x, int y) {
        float kk = drawnK;
        if (kk <= 0.0005f) return ((long) x << 32) | (y & 0xffffffffL);
        float w = CFG.GAME_WIDTH, h = CFG.GAME_HEIGHT;
        float X = 2f * x / w - 1f, Y = 1f - 2f * y / h;
        float vy = (Y - kk) / (1f - kk * Y);
        float vx = X * (1f + kk * vy) / (1f + kk);
        int rx = Math.round((vx + 1f) * w / 2f), ry = Math.round((1f - vy) * h / 2f);
        return ((long) rx << 32) | (ry & 0xffffffffL);
    }

    /** 虚拟屏幕坐标 → 屏幕坐标（正变换）。 */
    static long toScreen(int x, int y) {
        float kk = drawnK;
        if (kk <= 0.0005f) return ((long) x << 32) | (y & 0xffffffffL);
        float w = CFG.GAME_WIDTH, h = CFG.GAME_HEIGHT;
        float vx = 2f * x / w - 1f, vy = 1f - 2f * y / h;
        float d = 1f + kk * vy;
        float X = (1f + kk) * vx / d, Y = (vy + kk) / d;
        int rx = Math.round((X + 1f) * w / 2f), ry = Math.round((1f - Y) * h / 2f);
        return ((long) rx << 32) | (ry & 0xffffffffL);
    }

    static int mx(int x, int y) { return (int) (toMap(x, y) >> 32); }
    static int my(int x, int y) { return (int) toMap(x, y); }
    static int sx(int x, int y) { return (int) (toScreen(x, y) >> 32); }
    static int sy(int x, int y) { return (int) toScreen(x, y); }
}
