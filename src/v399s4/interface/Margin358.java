package age.of.civilizations2.jakowski.lukasz;

import android.graphics.Rect;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.RoundedCorner;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidGraphics;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.viewport.Viewport;

final class Margin358 {
    static int margin;
    private static volatile Bounds bounds = new Bounds(0, 0, 0, 0, 0, 0);
    private static int screenW, screenH, clipLeft, clipTop, clipRight, clipBottom;

    private Margin358() {}

    private static final class Bounds {
        final int w, h, l, t, r, b;
        Bounds(int w, int h, int l, int t, int r, int b) {
            this.w = w; this.h = h; this.l = l; this.t = t; this.r = r; this.b = b;
        }
        boolean same(Bounds other) {
            return w == other.w && h == other.h && l == other.l && t == other.t && r == other.r && b == other.b;
        }
    }

    static void init() {
        bounds = new Bounds(0, 0, 0, 0, 0, 0);
        margin = 0;
        if (!(Gdx.graphics instanceof AndroidGraphics)) return;
        final View view = ((AndroidGraphics)Gdx.graphics).getView();
        view.post(() -> {
            final ViewTreeObserver.OnGlobalLayoutListener layout = () -> sample(view);
            final ViewTreeObserver.OnPreDrawListener insetChange = new ViewTreeObserver.OnPreDrawListener() {
                private WindowInsets previous;
                public boolean onPreDraw() {
                    if (Build.VERSION.SDK_INT >= 23) {
                        WindowInsets now = view.getRootWindowInsets();
                        if (previous != now && (now == null || !now.equals(previous))) sample(view);
                        previous = now;
                    }
                    return true;
                }
            };
            view.getViewTreeObserver().addOnGlobalLayoutListener(layout);
            view.getViewTreeObserver().addOnPreDrawListener(insetChange);
            view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                public void onViewAttachedToWindow(View ignored) {}
                public void onViewDetachedFromWindow(View detached) {
                    ViewTreeObserver observer = detached.getViewTreeObserver();
                    if (observer.isAlive()) {
                        observer.removeOnGlobalLayoutListener(layout);
                        observer.removeOnPreDrawListener(insetChange);
                    }
                    detached.removeOnAttachStateChangeListener(this);
                }
            });
            sample(view);
        });
    }

    private static int corner(WindowInsets insets, int position) {
        RoundedCorner corner = insets.getRoundedCorner(position);
        return corner == null ? 0 : (int)Math.ceil(corner.getRadius() * (1 - Math.sqrt(0.5)));
    }

    private static void sample(View view) {
        int w = view.getWidth(), h = view.getHeight();
        if (w == 0 || h == 0) return;
        int[] location = new int[2];
        int l, t, r, b;
        WindowInsets insets = Build.VERSION.SDK_INT >= 23 ? view.getRootWindowInsets() : null;
        if (insets != null) {
            View root = view.getRootView();
            view.getLocationInWindow(location);
            int[] rootLocation = new int[2];
            root.getLocationInWindow(rootLocation);
            int dx = location[0] - rootLocation[0], dy = location[1] - rootLocation[1];
            l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop();
            r = insets.getSystemWindowInsetRight(); b = insets.getSystemWindowInsetBottom();
            if (Build.VERSION.SDK_INT >= 28) {
                DisplayCutout cut = insets.getDisplayCutout();
                if (cut != null) {
                    l = Math.max(l, cut.getSafeInsetLeft()); t = Math.max(t, cut.getSafeInsetTop());
                    r = Math.max(r, cut.getSafeInsetRight()); b = Math.max(b, cut.getSafeInsetBottom());
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                int tl = corner(insets, RoundedCorner.POSITION_TOP_LEFT), tr = corner(insets, RoundedCorner.POSITION_TOP_RIGHT);
                int bl = corner(insets, RoundedCorner.POSITION_BOTTOM_LEFT), br = corner(insets, RoundedCorner.POSITION_BOTTOM_RIGHT);
                l = Math.max(l, Math.max(tl, bl)); t = Math.max(t, Math.max(tl, tr));
                r = Math.max(r, Math.max(tr, br)); b = Math.max(b, Math.max(bl, br));
            }
            l -= dx; t -= dy; r -= root.getWidth() - dx - w; b -= root.getHeight() - dy - h;
        } else {
            Rect frame = new Rect();
            view.getWindowVisibleDisplayFrame(frame);
            view.getLocationOnScreen(location);
            l = frame.left - location[0]; t = frame.top - location[1];
            r = location[0] + w - frame.right; b = location[1] + h - frame.bottom;
        }
        Bounds next = new Bounds(w, h, Math.max(0, l), Math.max(0, t), Math.max(0, r), Math.max(0, b));
        if (next.same(bounds)) return;
        bounds = next;
        Gdx.app.postRunnable(() -> {
            if (next == bounds && AoCGame.viewport != null && Gdx.graphics instanceof AndroidGraphics
                    && ((AndroidGraphics)Gdx.graphics).getView() == view && screenW > 0 && screenH > 0) {
                resize(AoCGame.viewport, screenW, screenH);
                CFG.setRender_3(true);
            }
        });
    }

    static void resize(Viewport viewport, int w, int h) {
        screenW = w; screenH = h;
        Bounds v = bounds;
        clipLeft = v.w == 0 ? 0 : Math.round((float)v.l * w / v.w);
        clipRight = v.w == 0 ? 0 : Math.round((float)v.r * w / v.w);
        clipTop = v.h == 0 ? 0 : Math.round((float)v.t * h / v.h);
        clipBottom = v.h == 0 ? 0 : Math.round((float)v.b * h / v.h);
        margin = clipRight;
        MenuSurface.resize(viewport, w, h, clipLeft, clipTop, clipRight, clipBottom);
    }

    private static void band(GL20 gl, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        gl.glScissor(x, y, w, h);
        gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }

    static void clear() {
        if ((clipLeft | clipTop | clipRight | clipBottom) == 0) return;
        GL20 gl = Gdx.gl;
        int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight();
        int l = Math.round((float)clipLeft * w / screenW), r = Math.round((float)clipRight * w / screenW);
        int t = Math.round((float)clipTop * h / screenH), b = Math.round((float)clipBottom * h / screenH);
        gl.glEnable(GL20.GL_SCISSOR_TEST);
        gl.glClearColor(0, 0, 0, 1);
        band(gl, 0, 0, l, h); band(gl, w - r, 0, r, h);
        band(gl, l, 0, w - l - r, b); band(gl, l, h - t, w - l - r, t);
        gl.glDisable(GL20.GL_SCISSOR_TEST);
    }
}
