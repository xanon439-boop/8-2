package age.of.civilizations2.jakowski.lukasz;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Insets;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.view.Display;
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
        final boolean landscape;
        Bounds(int w, int h, int l, int t, int r, int b) {
            this(w, h, l, t, r, b, false);
        }

        Bounds(int w, int h, int l, int t, int r, int b, boolean landscape) {
            this.w = w; this.h = h; this.l = l; this.t = t; this.r = r; this.b = b;
            this.landscape = landscape;
        }

        boolean same(Bounds other) {
            return other != null && w == other.w && h == other.h
                    && l == other.l && t == other.t && r == other.r && b == other.b && landscape == other.landscape;
        }

        Bounds onSurface(int width, int height) {
            if (width == w && height == h) return this;
            return new Bounds(width, height, Math.round((float)l * width / w),
                    Math.round((float)t * height / h), Math.round((float)r * width / w),
                    Math.round((float)b * height / h), landscape);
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

    static Bounds fromLandscapeWindow(int x, int w, int h, int windowWidth, int cutoutDepth) {
        if (w <= 0 || h <= 0 || windowWidth <= 0) return null;
        if (cutoutDepth <= 0) return new Bounds(w, h, 0, 0, 0, 0, true);
        Bounds fit = fromWindow(x, 0, w, h, windowWidth, h, cutoutDepth, 0, cutoutDepth, 0);
        return fit == null ? null : new Bounds(w, h, fit.l, 0, fit.r, 0, true);
    }

    static int sideCutoutDepth(int width, Rect hole, int safeInset, int waterfall, boolean left) {
        int depth = hole != null && !hole.isEmpty() ? (left ? hole.right : width - hole.left)
                : safeInset > waterfall ? safeInset : 0;
        return Math.max(0, Math.min(width, depth));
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
        private int previousRotation = -1;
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
                Display display = view.getDisplay();
                int rotation = display == null ? -1 : display.getRotation();
                if (rotation != previousRotation || (now == null ? previous != null : !now.equals(previous))) {
                    previousRotation = rotation;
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
        Activity activity = view.getContext() instanceof Activity ? (Activity)view.getContext() : null;
        int orientation = activity == null ? ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED : activity.getRequestedOrientation();
        if (orientation == ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
                || orientation != ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT && width > height) {
            return measureLandscape(view, root, activity, insets, width, height);
        }
        if (insets != null && root.getWidth() > 0 && root.getHeight() > 0) {
            view.getLocationInWindow(location);
            root.getLocationInWindow(rootAt);
            return measurePortraitInsets(insets, location[0] - rootAt[0], location[1] - rootAt[1], width, height,
                    root.getWidth(), root.getHeight());
        }

        view.getLocationOnScreen(location);
        if (Build.VERSION.SDK_INT >= 30 && view.getContext() instanceof Activity) {
            WindowMetrics metrics = ((Activity)view.getContext()).getWindowManager().getCurrentWindowMetrics();
            Rect frame = metrics.getBounds();
            return measurePortraitInsets(metrics.getWindowInsets(), location[0] - frame.left, location[1] - frame.top,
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

    private static Measurement measureLandscape(View view, View root, Activity activity, WindowInsets insets,
                                                int width, int height) {
        if (Build.VERSION.SDK_INT < 28) {
            Bounds bounds = new Bounds(width, height, 0, 0, 0, 0, true);
            return new Measurement(bounds, bounds);
        }
        int[] at = new int[2], rootAt = new int[2];
        view.getLocationOnScreen(at);
        root.getLocationOnScreen(rootAt);
        Rect frame = root.getWidth() > 0 && root.getHeight() > 0
                ? new Rect(rootAt[0], rootAt[1], rootAt[0] + root.getWidth(), rootAt[1] + root.getHeight())
                : new Rect(at[0], at[1], at[0] + width, at[1] + height);
        boolean split = activity != null && Build.VERSION.SDK_INT >= 24 && activity.isInMultiWindowMode();
        if (activity != null && Build.VERSION.SDK_INT >= 30 && (insets == null || split)) {
            WindowMetrics metrics = activity.getWindowManager().getCurrentWindowMetrics();
            Rect current = metrics.getBounds();
            if (!current.isEmpty()) frame = current;
            if (insets == null) insets = metrics.getWindowInsets();
        }
        DisplayCutout local = insets == null ? null : insets.getDisplayCutout();
        Display display = view.getDisplay();
        Point size = new Point();
        if (display != null) display.getRealSize(size);
        DisplayCutout raw = Build.VERSION.SDK_INT >= 29 && display != null ? display.getCutout() : null;
        boolean complete = size.x > 0 && size.y > 0 && frame.left >= 0 && frame.right <= size.x
                && at[0] >= 0 && at[0] + width <= size.x;
        boolean turning = !split && size.x > 0 && size.x < size.y && width < height;
        Bounds bounds;
        if (!split && complete && raw != null) {
            bounds = fromLandscapeWindow(at[0], width, height, size.x, maxSide(raw, size.x, size.y));
            if (turning && Build.VERSION.SDK_INT >= 29) {
                // A portrait surface can arrive before the launcher rotation takes effect. Its top or
                // bottom cutout becomes a side cutout on the first landscape surface.
                int waterfallTop = 0, waterfallBottom = 0;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets waterfall = raw.getWaterfallInsets();
                    waterfallTop = waterfall.top;
                    waterfallBottom = waterfall.bottom;
                }
                int top = sideCutoutDepth(size.y, vertical(raw.getBoundingRectTop()), raw.getSafeInsetTop(), waterfallTop, true);
                int bottom = sideCutoutDepth(size.y, vertical(raw.getBoundingRectBottom()), raw.getSafeInsetBottom(), waterfallBottom, false);
                Bounds rotated = fromLandscapeWindow(at[1], height, width, size.y, Math.max(top, bottom));
                if (rotated != null) {
                    Bounds interim = portraitTransition(insets, at, frame, width, height);
                    return new Measurement(interim, new Bounds(width, height, 0, rotated.l, 0, rotated.r, true));
                }
            }
        } else {
            if (!complete && insets != null && frame.width() > frame.height())
                return measureInsets(insets, at[0] - frame.left, at[1] - frame.top, width, height, frame.width(), frame.height());
            int left = sideDepth(local, frame.width(), frame.height(), true);
            int right = sideDepth(local, frame.width(), frame.height(), false);
            if (complete && !split) {
                // Older Android may expose only the remaining cutout in a window already offset on display.
                int pad = Math.max(left == 0 ? 0 : frame.left + left, right == 0 ? 0 : size.x - frame.right + right);
                bounds = fromLandscapeWindow(at[0], width, height, size.x, pad);
            } else {
                if (complete && raw != null) {
                    left = Math.max(left, overlappingDepth(raw, size, frame, true));
                    right = Math.max(right, overlappingDepth(raw, size, frame, false));
                }
                bounds = fromLandscapeWindow(at[0] - frame.left, width, height, frame.width(), Math.max(left, right));
            }
        }
        return new Measurement(turning ? portraitTransition(insets, at, frame, width, height) : bounds, bounds);
    }

    private static Bounds portraitTransition(WindowInsets insets, int[] at, Rect frame, int width, int height) {
        return insets == null ? new Bounds(width, height, 0, 0, 0, 0)
                : measurePortraitInsets(insets, at[0] - frame.left, at[1] - frame.top,
                        width, height, frame.width(), frame.height()).visible;
    }

    private static Rect vertical(Rect rectangle) {
        return rectangle.isEmpty() ? rectangle : new Rect(rectangle.top, rectangle.left, rectangle.bottom, rectangle.right);
    }

    private static int maxSide(DisplayCutout cutout, int width, int height) {
        return Math.max(sideDepth(cutout, width, height, true), sideDepth(cutout, width, height, false));
    }

    private static int sideDepth(DisplayCutout cutout, int width, int height, boolean left) {
        if (cutout == null) return 0;
        int safe = left ? cutout.getSafeInsetLeft() : cutout.getSafeInsetRight();
        int waterfallDepth = 0;
        if (Build.VERSION.SDK_INT >= 30) {
            Insets waterfall = cutout.getWaterfallInsets();
            waterfallDepth = left ? waterfall.left : waterfall.right;
        }
        return sideCutoutDepth(width, sideHole(cutout, width, height, left), safe, waterfallDepth, left);
    }

    private static Rect sideHole(DisplayCutout cutout, int width, int height, boolean left) {
        if (Build.VERSION.SDK_INT >= 29) return left ? cutout.getBoundingRectLeft() : cutout.getBoundingRectRight();
        Rect side = new Rect();
        for (Rect hole : cutout.getBoundingRects()) {
            // API 28 has no edge-specific getter. Keep top/bottom and corner-only rectangles out.
            if (hole.top > 0 && hole.bottom < height && (left ? hole.left <= 0 : hole.right >= width)) side.union(hole);
        }
        return side;
    }

    private static int overlappingDepth(DisplayCutout cutout, Point size, Rect frame, boolean left) {
        Rect hole = sideHole(cutout, size.x, size.y, left);
        if (!hole.isEmpty() && (hole.bottom <= frame.top || hole.top >= frame.bottom)) return 0;
        int depth = sideDepth(cutout, size.x, size.y, left);
        return Math.max(0, depth - (left ? frame.left : size.x - frame.right));
    }

    private static Measurement measureInsets(WindowInsets insets, int x, int y, int width, int height,
                                             int windowWidth, int windowHeight) {
        if (windowWidth > windowHeight) {
            DisplayCutout cutout = Build.VERSION.SDK_INT >= 28 ? insets.getDisplayCutout() : null;
            Bounds bounds = fromLandscapeWindow(x, width, height, windowWidth, maxSide(cutout, windowWidth, windowHeight));
            return new Measurement(bounds, bounds);
        }
        return measurePortraitInsets(insets, x, y, width, height, windowWidth, windowHeight);
    }

    private static Measurement measurePortraitInsets(WindowInsets insets, int x, int y, int width, int height,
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
        Bounds clip = measured == null ? new Bounds(w, h, 0, 0, 0, 0, w > h) : measured.onSurface(w, h);
        if (clip.l + clip.r >= w || clip.t + clip.b >= h) return;
        screenW = w; screenH = h;
        clipLeft = clip.l; clipTop = clip.t; clipRight = clip.r; clipBottom = clip.b;
        margin = clipRight;
        MenuSurface.resize(viewport, w, h, clipLeft, clipTop, clipRight, clipBottom,
                measured == null ? w : measured.w, measured == null ? h : measured.h, clip.landscape);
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
