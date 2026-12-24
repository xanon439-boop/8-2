package age.of.civilizations2.jakowski.lukasz;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Insets;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.RoundedCorner;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidGraphics;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.viewport.Viewport;

public final class Margin358 {
    static int margin;
    private static volatile WindowWatch window;
    private static int screenW, screenH, clipLeft, clipTop, clipRight, clipBottom;

    private Margin358() {}

    static final class Bounds {
        final int w, h, l, t, r, b;
        Bounds(int w, int h, int l, int t, int r, int b) {
            this.w = w; this.h = h; this.l = l; this.t = t; this.r = r; this.b = b;
        }

        boolean same(Bounds other) {
            return other != null && w == other.w && h == other.h
                    && l == other.l && t == other.t && r == other.r && b == other.b;
        }

        Bounds onSurface(int width, int height) {
            if (width == w && height == h) return this;
            return new Bounds(width, height, Math.round((float)l * width / w),
                    Math.round((float)t * height / h), Math.round((float)r * width / w),
                    Math.round((float)b * height / h));
        }
    }

    private static final class Measurement {
        final Bounds visible, permanent;
        Measurement(Bounds visible, Bounds permanent) {
            this.visible = visible; this.permanent = permanent;
        }
    }

    static Bounds fromWindow(int x, int y, int w, int h, int windowWidth, int windowHeight,
                             int left, int top, int right, int bottom) {
        if (w <= 0 || h <= 0 || windowWidth <= 0 || windowHeight <= 0) return null;
        int l = Math.max(0, left - x), t = Math.max(0, top - y);
        int r = Math.max(0, x + w - (windowWidth - right)), b = Math.max(0, y + h - (windowHeight - bottom));
        if (l + r >= w || t + b >= h) return null;
        return new Bounds(w, h, l, t, r, b);
    }

    // SurfaceView invokes this on the UI thread, before the GL thread receives its first size.
    public static void beforeSurfaceChanged(View view, int width, int height) {
        if (width <= 0 || height <= 0) return;
        if (Gdx.graphics instanceof AndroidGraphics && ((AndroidGraphics)Gdx.graphics).getView() != view) return;
        WindowWatch watch = watch(view);
        Measurement measured = measure(view);
        if (measured != null && measured.visible != null) watch.bounds = measured.visible;
        watch.surfaceChanged(width, height, measured);
    }

    static Bounds initialBounds(Bounds surface, int orientation) {
        int width = surface.w - surface.l - surface.r, height = surface.h - surface.t - surface.b;
        if (width <= 0 || height <= 0) {
            width = surface.w;
            height = surface.h;
        }
        // A surface can report its pre-rotation size during the launcher orientation transition.
        if (orientation == ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE && width < height
                || orientation == ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT && width > height) {
            int swap = width;
            width = height;
            height = swap;
        }
        return new Bounds(width, height, 0, 0, 0, 0);
    }

    static void initialSize(int width, int height) {
        WindowWatch watch = window;
        boolean active = watch != null && Gdx.graphics instanceof AndroidGraphics
                && ((AndroidGraphics)Gdx.graphics).getView() == watch.view;
        Bounds baseline = active ? watch.takeBaseline() : null;
        CFG.GAME_WIDTH = baseline == null ? width : baseline.w;
        CFG.GAME_HEIGHT = baseline == null ? height : baseline.h;
    }

    static void init() {
        if (!(Gdx.graphics instanceof AndroidGraphics)) return;
        final View view = ((AndroidGraphics)Gdx.graphics).getView();
        WindowWatch current = window;
        if (current == null || current.view != view) view.post(() -> {
            if (Gdx.graphics instanceof AndroidGraphics && ((AndroidGraphics)Gdx.graphics).getView() == view)
                watch(view).sample();
        });
    }

    private static WindowWatch watch(View view) {
        WindowWatch current = window;
        if (current != null && current.view == view) return current;
        WindowWatch next = new WindowWatch(view);
        window = next;
        ViewTreeObserver observer = view.getViewTreeObserver();
        observer.addOnGlobalLayoutListener(next);
        observer.addOnPreDrawListener(next);
        view.addOnAttachStateChangeListener(next);
        return next;
    }

    private static final class WindowWatch implements ViewTreeObserver.OnGlobalLayoutListener,
            ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        final View view;
        volatile Bounds bounds;
        private Bounds baseline, lastReference;
        private boolean baselineUsed;
        private int surfaceWidth, surfaceHeight, viewWidth, viewHeight;
        private WindowInsets previous;

        WindowWatch(View view) { this.view = view; }

        void surfaceChanged(int width, int height, Measurement measurement) {
            surfaceWidth = width;
            surfaceHeight = height;
            viewWidth = view.getWidth();
            viewHeight = view.getHeight();
            updateBaseline(measurement);
        }

        void updateBaseline(Measurement measurement) {
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return;
            synchronized (this) {
                if (baselineUsed) return;
            }
            Activity activity = view.getContext() instanceof Activity ? (Activity)view.getContext() : null;
            boolean multiWindow = activity != null && Build.VERSION.SDK_INT >= 24 && activity.isInMultiWindowMode();
            // Floating system bars must not change the ratio of the normal immersive layout.
            Bounds reference = measurement == null ? null : (multiWindow ? measurement.visible : measurement.permanent);
            if (reference != null) lastReference = reference;
            else if (lastReference != null && lastReference.w == viewWidth && lastReference.h == viewHeight)
                reference = lastReference;
            Bounds surface = reference == null ? new Bounds(surfaceWidth, surfaceHeight, 0, 0, 0, 0)
                    : reference.onSurface(surfaceWidth, surfaceHeight);
            int orientation = activity == null || multiWindow
                    ? ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED : activity.getRequestedOrientation();
            Bounds next = initialBounds(surface, orientation);
            synchronized (this) {
                if (!baselineUsed) baseline = next;
            }
        }

        synchronized Bounds takeBaseline() {
            baselineUsed = true;
            return baseline;
        }

        @Override public void onGlobalLayout() { sample(); }

        @Override public boolean onPreDraw() {
            if (Build.VERSION.SDK_INT >= 23) {
                WindowInsets now = view.getRootWindowInsets();
                if (now == null ? previous != null : !now.equals(previous)) {
                    previous = now;
                    sample();
                }
            }
            return true;
        }

        void sample() {
            if (window != this) return;
            Measurement measurement = measure(view);
            if (measurement == null) return;
            Bounds measured = measurement.visible;
            if (view.getWidth() == viewWidth && view.getHeight() == viewHeight) updateBaseline(measurement);
            if (measured == null || measured.same(bounds)) return;
            bounds = measured;
            if (Gdx.app == null) return;
            Gdx.app.postRunnable(() -> {
                if (window == this && bounds == measured && AoCGame.viewport != null
                        && Gdx.graphics instanceof AndroidGraphics && ((AndroidGraphics)Gdx.graphics).getView() == view
                        && screenW > 0 && screenH > 0) {
                    resize(AoCGame.viewport, screenW, screenH);
                    CFG.setRender_3(true);
                }
            });
        }

        @Override public void onViewAttachedToWindow(View ignored) {}

        @Override public void onViewDetachedFromWindow(View detached) {
            ViewTreeObserver observer = detached.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnGlobalLayoutListener(this);
                observer.removeOnPreDrawListener(this);
            }
            detached.removeOnAttachStateChangeListener(this);
            if (window == this) window = null;
        }
    }

    private static Measurement measure(View view) {
        int width = view.getWidth(), height = view.getHeight();
        if (width <= 0 || height <= 0) return null;
        int[] location = new int[2], rootAt = new int[2];
        View root = view.getRootView();
        WindowInsets insets = Build.VERSION.SDK_INT >= 23 ? view.getRootWindowInsets() : null;
        if (insets != null && root.getWidth() > 0 && root.getHeight() > 0) {
            view.getLocationInWindow(location);
            root.getLocationInWindow(rootAt);
            return measureInsets(insets, location[0] - rootAt[0], location[1] - rootAt[1], width, height,
                    root.getWidth(), root.getHeight());
        }

        view.getLocationOnScreen(location);
        if (Build.VERSION.SDK_INT >= 30 && view.getContext() instanceof Activity) {
            WindowMetrics metrics = ((Activity)view.getContext()).getWindowManager().getCurrentWindowMetrics();
            Rect frame = metrics.getBounds();
            return measureInsets(metrics.getWindowInsets(), location[0] - frame.left, location[1] - frame.top,
                    width, height, frame.width(), frame.height());
        }

        if (root.getWidth() <= 0 || root.getHeight() <= 0) return null;
        root.getLocationOnScreen(rootAt);
        Rect frame = new Rect();
        view.getWindowVisibleDisplayFrame(frame);
        int x = location[0] - rootAt[0], y = location[1] - rootAt[1];
        Bounds visible = fromWindow(x, y, width, height,
                root.getWidth(), root.getHeight(), Math.max(0, frame.left - rootAt[0]),
                Math.max(0, frame.top - rootAt[1]), Math.max(0, rootAt[0] + root.getWidth() - frame.right),
                Math.max(0, rootAt[1] + root.getHeight() - frame.bottom));
        return new Measurement(visible, fromWindow(x, y, width, height, root.getWidth(), root.getHeight(), 0, 0, 0, 0));
    }

    private static Measurement measureInsets(WindowInsets insets, int x, int y, int width, int height,
                                             int windowWidth, int windowHeight) {
        Rect edges = new Rect();
        systemInsets(insets, edges, false);
        if (Build.VERSION.SDK_INT >= 31) roundedInsets(insets, windowWidth, windowHeight, edges);
        Bounds permanent = fromWindow(x, y, width, height, windowWidth, windowHeight,
                edges.left, edges.top, edges.right, edges.bottom);
        edges.setEmpty();
        systemInsets(insets, edges, true);
        if (Build.VERSION.SDK_INT >= 31) roundedInsets(insets, windowWidth, windowHeight, edges);
        Bounds visible = fromWindow(x, y, width, height, windowWidth, windowHeight,
                edges.left, edges.top, edges.right, edges.bottom);
        return new Measurement(visible, permanent);
    }

    private static void systemInsets(WindowInsets insets, Rect edges, boolean includeBars) {
        if (includeBars) {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets visible = insets.getInsets(WindowInsets.Type.systemBars());
                edges.set(visible.left, visible.top, visible.right, visible.bottom);
            } else {
                edges.set(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
        }
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cut = insets.getDisplayCutout();
            if (cut == null) return;
            edges.set(Math.max(edges.left, cut.getSafeInsetLeft()), Math.max(edges.top, cut.getSafeInsetTop()),
                    Math.max(edges.right, cut.getSafeInsetRight()), Math.max(edges.bottom, cut.getSafeInsetBottom()));
            if (Build.VERSION.SDK_INT >= 30) {
                Insets waterfall = cut.getWaterfallInsets();
                edges.set(Math.max(edges.left, waterfall.left), Math.max(edges.top, waterfall.top),
                        Math.max(edges.right, waterfall.right), Math.max(edges.bottom, waterfall.bottom));
            }
        }
    }

    private static void roundedInsets(WindowInsets insets, int width, int height, Rect edges) {
        for (int position = RoundedCorner.POSITION_TOP_LEFT; position <= RoundedCorner.POSITION_BOTTOM_LEFT; position++) {
            RoundedCorner corner = insets.getRoundedCorner(position);
            if (corner == null || corner.getRadius() == 0) continue;
            boolean left = position == RoundedCorner.POSITION_TOP_LEFT || position == RoundedCorner.POSITION_BOTTOM_LEFT;
            boolean top = position == RoundedCorner.POSITION_TOP_LEFT || position == RoundedCorner.POSITION_TOP_RIGHT;
            Point center = corner.getCenter();
            int centerX = left ? center.x : width - center.x;
            int centerY = top ? center.y : height - center.y;
            int x = centerX - (left ? edges.left : edges.right);
            int y = centerY - (top ? edges.top : edges.bottom);
            int radius = corner.getRadius();
            if (x <= 0 || y <= 0 || Math.hypot(x, y) <= radius) continue;
            int diagonal = (int)(radius / Math.sqrt(2));
            // Existing insets can already cover one dimension of this corner. Only add the remainder.
            int keepX = y < diagonal ? Math.min(x, remainder(radius, y)) : Math.min(x, diagonal);
            int keepY = Math.min(y, remainder(radius, keepX));
            if (left) edges.left = centerX - keepX; else edges.right = centerX - keepX;
            if (top) edges.top = centerY - keepY; else edges.bottom = centerY - keepY;
        }
    }

    private static int remainder(int radius, int distance) {
        return (int)Math.sqrt((double)radius * radius - (double)distance * distance);
    }

    static void resize(Viewport viewport, int w, int h) {
        if (w <= 0 || h <= 0) return;
        WindowWatch watch = window;
        Bounds measured = watch == null ? null : watch.bounds;
        Bounds clip = measured == null ? new Bounds(w, h, 0, 0, 0, 0) : measured.onSurface(w, h);
        if (clip.l + clip.r >= w || clip.t + clip.b >= h) return;
        screenW = w; screenH = h;
        clipLeft = clip.l; clipTop = clip.t; clipRight = clip.r; clipBottom = clip.b;
        margin = clipRight;
        MenuSurface.resize(viewport, w, h, clipLeft, clipTop, clipRight, clipBottom,
                measured == null ? w : measured.w, measured == null ? h : measured.h);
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
