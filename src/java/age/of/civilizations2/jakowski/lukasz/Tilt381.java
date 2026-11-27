package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;

/** 地图采用平面透视。界面布局和手势距离始终使用屏幕坐标。 */
final class Tilt381 {
    private Tilt381() {}

    static final float KMAX = 0.30f;
    private static float k;
    /** 本帧地图实际用的倾斜（v382 的直立兵牌、远景雾也读它）。 */
    static float drawnK;
    private static long frameId = -1;
    private static final Matrix4 projection = new Matrix4(), tilt = new Matrix4();
    static int screenX, screenY, downX, downY;
    static int provinceAlpha = 170;
    static boolean pinching;
    private static float firstX, firstY, anchorX, anchorY;

    private static float step(float lo, float hi, float scale) {
        if (scale <= lo) return 0f;
        if (scale >= hi) return 1f;
        float t = (float) (Math.log(scale / lo) / Math.log(hi / lo));
        return t * t * (3f - 2f * t);
    }

    private static boolean flat() {
        return ArmyDesk.panel != null || BattlePlans.picking != 0 || DivisionUi.picking
                || DivisionUi.eventPicking != null || CFG.regroupArmyMode || CFG.migrateMode
                || SeaAreas.targeting || ResourceMap.active();
    }

    static int displayAlpha(int base, float scale) {
        if (base <= 0) return 0;
        // 默认 170 在远端约为 235，近端约为 105。同一缩放下滑块仍单调生效。
        float far = base + (255 - base) * (65f / 85f);
        float near = base * (105f / 170f);
        return Math.round(far + (near - far) * step(.6f, 1.8f, scale));
    }

    private static void update() {
        long id = Gdx.graphics.getFrameId();
        if (frameId == id) return;
        frameId = id;
        boolean game = CFG.menuManager != null && CFG.menuManager.getInGameView();
        float scale = CFG.map == null ? 1f : CFG.map.getMapScale().getCurrentScale();
        int base = CFG.settingsManager == null ? 170 : CFG.settingsManager.PROVINCE_ALPHA;
        provinceAlpha = game ? displayAlpha(base, scale) : base;
        if (!game) {
            k = 0;
        } else if (Gdx.input == null || !Gdx.input.isTouched()) {
            float target = flat() ? 0f : KMAX * step(1f, 2.6f, scale);
            float dt = Math.max(0f, Math.min(.1f, Gdx.graphics.getDeltaTime()));
            k += (target - k) * (1f - (float) Math.exp(-6f * dt));
            if (Math.abs(target-k) < .0008f) k = target;
            else CFG.setRender_3(true);
        }
        drawnK = k > .0005f ? k : 0f;
    }

    static void map(SpriteBatch batch) {
        update();
        on(batch);
    }

    static void on(SpriteBatch batch) {
        if (drawnK == 0f) return;
        tilt.idt();
        tilt.val[Matrix4.M00] = 1f + drawnK;
        tilt.val[Matrix4.M13] = drawnK;
        tilt.val[Matrix4.M31] = drawnK;
        // 2D 精灵放在裁剪体中面，避免 w 变小时越过近裁剪面。
        tilt.val[Matrix4.M22] = 0f;
        batch.setProjectionMatrix(projection.set(AoCGame.camera.combined).mulLeft(tilt));
    }

    static void off(SpriteBatch batch) {
        if (drawnK != 0f) batch.setProjectionMatrix(AoCGame.camera.combined);
    }

    static void point(int x, int y) {
        screenX = x;
        screenY = y;
    }

    static void down(int x, int y) {
        point(x, y);
        downX = x;
        downY = y;
    }

    static boolean moved(int tolerance) {
        return Math.abs(screenX-downX) > tolerance || Math.abs(screenY-downY) > tolerance;
    }

    static void brushOrigin() {
        downX = screenX;
        downY = screenY;
    }

    static boolean tap() {
        float tolerance = CFG.PADDING * CFG.DENSITY;
        return Math.abs(screenX-downX) < tolerance && Math.abs(screenY-downY) < tolerance;
    }

    private static float mapY(float y) {
        if (drawnK == 0f) return y;
        float h = CFG.GAME_HEIGHT;
        float ndc = 1f - 2f * y / h;
        return h * .5f * (1f - (ndc - drawnK) / (1f - drawnK * ndc));
    }

    private static float mapX(float x, float y) {
        if (drawnK == 0f) return x;
        float w = CFG.GAME_WIDTH;
        float ndcY = 1f - 2f * y / CFG.GAME_HEIGHT;
        return w * .5f * (1f + (2f*x/w-1f) * (1f-drawnK) / (1f-drawnK*ndcY));
    }

    static int mx(int x, int y) { return Math.round(mapX(x,y)); }

    /** v382：地图平面坐标 → 屏幕坐标（正变换），给直立兵牌定位。 */
    static int sx(int x, int y) {
        if (drawnK == 0f) return x;
        float w = CFG.GAME_WIDTH, vx = 2f * x / w - 1f, vy = 1f - 2f * y / CFG.GAME_HEIGHT;
        return Math.round((1f + (1f + drawnK) * vx / (1f + drawnK * vy)) * w * .5f);
    }

    static int sy(int x, int y) {
        if (drawnK == 0f) return y;
        float h = CFG.GAME_HEIGHT, vy = 1f - 2f * y / h;
        return Math.round((1f - (vy + drawnK) / (1f + drawnK * vy)) * h * .5f);
    }
    static int my(int x, int y) { return Math.round(mapY(y)); }

    // 两指距离仍按真实像素算，只有缩放锚点换算到地图平面。
    static void startPinch(int x1, int x2, int y1, int y2) {
        float x = (x1 + (float)x2) * .5f, y = (y1 + (float)y2) * .5f;
        firstX = mapX(x,y);
        firstY = mapY(y);
    }

    static void zoom(Map_Scale scale, float next, float x, float y) {
        anchorX = mapX(x,y);
        anchorY = mapY(y);
        pinching = true;
        try {
            scale.setNewCurrentScaleByTouch(next,anchorX,anchorY);
        } finally {
            pinching = false;
        }
    }

    static void placePinch(int startX, int startY, float oldScale, float nextScale) {
        Map_Coordinates coords = CFG.map.getMapCoordinates();
        coords.setNewPosX(startX + Math.round(anchorX / nextScale - firstX / oldScale));
        coords.setNewPosY(startY + Math.round(anchorY / nextScale - firstY / oldScale));
    }
}
