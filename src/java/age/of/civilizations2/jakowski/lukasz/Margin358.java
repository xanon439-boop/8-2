package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * v358l：右侧也留黑边（圆角屏看不全右边的内容）。
 *  - 宽度（v359d 改）：
 *    左边有系统挖孔黑边时 = 左边黑边宽度（读画面在屏幕上的实际位置），
 *      若右边本来就有系统留的空白（如侧边导航栏），只补差额；
 *    没有挖孔黑边但屏幕是圆角时 = 圆角半径的一半；
 *    都没有（普通平板、直角屏）= 0，不留黑边；最多 8%。
 *  - 只在横屏启用；竖屏不处理。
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
            if (!CFG.isAndroid() || !CFG.LANDSCAPE) return;
            int w = CFG.GAME_WIDTH;
            if (w <= 0) return;
            int m = measure(w);
            m = Math.max(0, Math.min(m, Math.round(w * 0.08f)));
            margin = m;
            CFG.GAME_WIDTH = w - m;
        } catch (Throwable ex) {
            margin = 0;
        }
    }

    /** 读画面在屏幕上的位置和圆角半径，算出右侧要补的黑边。 */
    private static int measure(int surfaceW) {
        Object view;
        try {
            view = Gdx.graphics.getClass().getMethod("getView").invoke(Gdx.graphics);
        } catch (Throwable ex) {
            view = null;
        }
        if (view == null) return 0;
        Class<?> vc;
        try {
            vc = Class.forName("android.view.View");
        } catch (Throwable ex) {
            return 0;
        }
        int left = 0, real = 0;
        try {
            int[] loc = new int[2];
            vc.getMethod("getLocationOnScreen", int[].class).invoke(view, (Object) loc);
            left = Math.max(0, loc[0]);
        } catch (Throwable ex) {
            left = 0;
        }
        try {
            Object app = Gdx.app;
            Object wm = app.getClass().getMethod("getWindowManager").invoke(app);
            Object display = Class.forName("android.view.WindowManager").getMethod("getDefaultDisplay").invoke(wm);
            Class<?> pc = Class.forName("android.graphics.Point");
            Object pt = pc.newInstance();
            Class.forName("android.view.Display").getMethod("getRealSize", pc).invoke(display, pt);
            real = Math.max(pc.getField("x").getInt(pt), pc.getField("y").getInt(pt));
        } catch (Throwable ex) {
            real = 0;
        }
        int sw = Math.max(surfaceW, Gdx.graphics.getWidth());
        int rightGap = real > 0 ? Math.max(0, real - left - sw) : 0;
        if (left > 0) return Math.max(0, left - rightGap);
        if (rightGap > 0) return 0;
        // 没有挖孔黑边：看屏幕右上角的圆角半径（安卓 12 起）
        try {
            Object insets = vc.getMethod("getRootWindowInsets").invoke(view);
            if (insets != null) {
                Object rc = insets.getClass().getMethod("getRoundedCorner", int.class).invoke(insets, 1);
                if (rc != null) {
                    int r = ((Integer) rc.getClass().getMethod("getRadius").invoke(rc)).intValue();
                    return Math.max(0, Math.round(r * 0.5f));
                }
            }
        } catch (Throwable ex) {
            // 旧系统没有圆角接口
        }
        return 0;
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
