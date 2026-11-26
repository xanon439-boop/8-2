package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * v358l：右侧也留黑边（圆角屏看不全右边的内容）。
 *  - 宽度：和左边一样——系统为摄像头挖孔留出的黑边宽度 = 屏幕真实宽度 − 游戏画面宽度；
 *    测不到（没有挖孔黑边）时用屏幕宽度的 3%；最多 8%。
 *  - 做法：游戏逻辑宽度减去黑边宽度，画面只画在左侧区域，右侧每帧清成黑色；
 *    界面坐标与触摸仍是 1:1，不影响点击位置。
 */
final class Margin358 {
    private Margin358() {}

    static int margin;

    /** AoCGame.create 里设好 GAME_WIDTH 之后调用。 */
    static void init() {
        margin = 0;
        try {
            if (!CFG.isAndroid()) return;
            int w = CFG.GAME_WIDTH;
            if (w <= 0) return;
            int m = letterbox(w);
            if (m <= 0) m = Math.round(w * 0.03f);
            m = Math.max(0, Math.min(m, Math.round(w * 0.08f)));
            margin = m;
            CFG.GAME_WIDTH = w - m;
        } catch (Throwable ex) {
            margin = 0;
        }
    }

    /** 系统在挖孔一侧留的黑边：真实屏幕长边 − 画面宽度。 */
    private static int letterbox(int surfaceW) {
        try {
            Object app = Gdx.app;
            Object wm = app.getClass().getMethod("getWindowManager").invoke(app);
            Object display = Class.forName("android.view.WindowManager").getMethod("getDefaultDisplay").invoke(wm);
            Class<?> pc = Class.forName("android.graphics.Point");
            Object pt = pc.newInstance();
            Class.forName("android.view.Display").getMethod("getRealSize", pc).invoke(display, pt);
            int x = pc.getField("x").getInt(pt);
            int y = pc.getField("y").getInt(pt);
            int real = Math.max(x, y);
            int sw = Math.max(surfaceW, Math.max(Gdx.graphics.getWidth(), Gdx.graphics.getHeight()));
            int d = real - sw;
            return d > 0 ? d : 0;
        } catch (Throwable ex) {
            return 0;
        }
    }

    /** AoCGame.resize：画面只占左侧，右侧留给黑边。 */
    static void resize(Viewport v, int w, int h) {
        int m = margin;
        if (m > 0 && w > h && w - m > 0) MenuSurface.resize(v, w - m, h);
        else MenuSurface.resize(v, w, h);
    }

    /** 每帧清屏后：把右侧黑边区域清成黑色。 */
    static void clear() {
        int m = margin;
        if (m <= 0) return;
        try {
            GL20 gl = Gdx.gl;
            int fw = Gdx.graphics.getBackBufferWidth();
            int fh = Gdx.graphics.getBackBufferHeight();
            int sw = Math.max(1, Gdx.graphics.getWidth());
            int bm = Math.round(m * (fw / (float) sw));
            gl.glEnable(GL20.GL_SCISSOR_TEST);
            gl.glScissor(fw - bm, 0, bm, fh);
            gl.glClearColor(0f, 0f, 0f, 1f);
            gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            gl.glDisable(GL20.GL_SCISSOR_TEST);
        } catch (Throwable ex) {
            // 忽略
        }
    }
}
