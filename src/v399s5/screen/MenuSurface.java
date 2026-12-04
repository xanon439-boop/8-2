package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.DefaultAndroidInput;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.Viewport;

public final class MenuSurface {
    private static volatile MenuSurface current;
    private static MenuSurface gesture;
    private static int accepted;
    private final int left, bottom, top, width, height, surfaceWidth, surfaceHeight, inputWidth, inputHeight;
    private final int logicalWidth, logicalHeight;

    private MenuSurface(Viewport view, int screenWidth, int screenHeight, int inputWidth, int inputHeight) {
        left = view.getScreenX();
        bottom = view.getScreenY();
        width = view.getScreenWidth();
        height = view.getScreenHeight();
        top = screenHeight - bottom - height;
        surfaceWidth = screenWidth;
        surfaceHeight = screenHeight;
        this.inputWidth = inputWidth;
        this.inputHeight = inputHeight;
        logicalWidth = CFG.GAME_WIDTH;
        logicalHeight = CFG.GAME_HEIGHT;
    }

    private boolean same(MenuSurface other) {
        return other != null && left == other.left && bottom == other.bottom && top == other.top
                && width == other.width && height == other.height
                && surfaceWidth == other.surfaceWidth && surfaceHeight == other.surfaceHeight
                && inputWidth == other.inputWidth && inputHeight == other.inputHeight
                && logicalWidth == other.logicalWidth && logicalHeight == other.logicalHeight;
    }

    private double surfaceX(float point) { return (double)point * surfaceWidth / inputWidth; }
    private double surfaceY(float point) { return (double)point * surfaceHeight / inputHeight; }

    private float logicalX(float point) {
        return (float)Math.floor((surfaceX(point) - left) * logicalWidth / width);
    }

    private float logicalY(float point) {
        return (float)Math.floor((surfaceY(point) - top) * logicalHeight / height);
    }

    private double displayedWidth() { return (double)width * inputWidth / surfaceWidth; }
    private double displayedHeight() { return (double)height * inputHeight / surfaceHeight; }

    static float pinchSpan(int x1, int x2, int y1, int y2) {
        double dx = (double)x2 - x1, dy = (double)y2 - y1;
        MenuSurface view = current;
        if (view != null) {
            // Touch positions already use the game's logical coordinates. Undo both axis scales
            // for the distance only; the original midpoint remains the map's logical zoom anchor.
            dx *= view.displayedWidth() / view.logicalWidth;
            dy *= view.displayedHeight() / view.logicalHeight;
        }
        return (float)Math.hypot(dx, dy);
    }

    static double displayedAspect(int width, int height) {
        MenuSurface view = current;
        if (view == null || view.logicalWidth != width || view.logicalHeight != height) return 0;
        return view.displayedWidth() / view.displayedHeight();
    }

    public static boolean begin(int pointer, float x, float y) {
        if (pointer < 0 || pointer >= 32) return false;
        MenuSurface view = current;
        if (view != null) {
            double sx = view.surfaceX(x), sy = view.surfaceY(y);
            if (sx < view.left || sy < view.top || sx >= view.left + view.width || sy >= view.top + view.height) return false;
        }
        if (accepted == 0) gesture = view;
        accepted |= 1 << pointer;
        return true;
    }

    public static boolean active(int pointer) {
        return pointer >= 0 && pointer < 32 && (accepted & 1 << pointer) != 0;
    }

    public static void end(int pointer) {
        accepted &= ~(1 << pointer);
        if (accepted == 0) gesture = null;
    }

    public static void clearGesture() {
        accepted = 0;
        gesture = null;
    }

    public static float x(float value) {
        MenuSurface v = current;
        return v == null ? value : v.logicalX(value);
    }

    public static float y(float value) {
        MenuSurface v = current;
        return v == null ? value : v.logicalY(value);
    }

    public static float dragX(float value) {
        return gesture == null ? value : gesture.logicalX(value);
    }

    public static float dragY(float value) {
        return gesture == null ? value : gesture.logicalY(value);
    }

    static float tradeScale400() {
        MenuSurface v = current;
        return v == null ? 1f : Math.max((float)v.logicalWidth * v.surfaceWidth / v.inputWidth / v.width,
                (float)v.logicalHeight * v.surfaceHeight / v.inputHeight / v.height);
    }

    public static void project(Rectangle r) {
        MenuSurface v = current;
        if (v == null) return;
        int x1 = Math.round(Math.max(0, Math.min(r.x, r.x + r.width)) * v.width / v.logicalWidth);
        int x2 = Math.round(Math.min(v.logicalWidth, Math.max(r.x, r.x + r.width)) * v.width / v.logicalWidth);
        int y1 = Math.round(Math.max(0, Math.min(r.y, r.y + r.height)) * v.height / v.logicalHeight);
        int y2 = Math.round(Math.min(v.logicalHeight, Math.max(r.y, r.y + r.height)) * v.height / v.logicalHeight);
        r.set(v.left + x1, v.bottom + y1, Math.max(0, x2 - x1), Math.max(0, y2 - y1));
    }

    static void resize(Viewport view, int w, int h) { resize(view, w, h, 0, 0, 0, 0); }

    static void resize(Viewport view, int w, int h, int fullWidth) {
        resize(view, fullWidth, h, 0, 0, fullWidth - w, 0);
    }

    static void resize(Viewport view, int w, int h, int left, int top, int right, int bottom) {
        resize(view, w, h, left, top, right, bottom, w, h);
    }

    static void resize(Viewport view, int w, int h, int left, int top, int right, int bottom,
                       int inputWidth, int inputHeight) {
        resize(view, w, h, left, top, right, bottom, inputWidth, inputHeight, w > h);
    }

    static void resize(Viewport view, int w, int h, int left, int top, int right, int bottom,
                       int inputWidth, int inputHeight, boolean landscape) {
        int availableWidth = w - left - right, availableHeight = h - top - bottom;
        if (availableWidth <= 0 || availableHeight <= 0 || inputWidth <= 0 || inputHeight <= 0) return;
        view.setWorldSize(CFG.GAME_WIDTH, CFG.GAME_HEIGHT);
        boolean android = CFG.isAndroid();
        // Landscape always uses the whole cutout-safe rectangle. A hot aspect-ratio change keeps the
        // native logical layout and maps both axes to the new surface so edge controls stay reachable.
        if (android && (landscape || availableWidth == CFG.GAME_WIDTH && availableHeight == CFG.GAME_HEIGHT)) {
            view.setScreenBounds(left, bottom, availableWidth, availableHeight);
            view.apply(false);
        } else {
            view.update(availableWidth, availableHeight, false);
            if (left != 0 || bottom != 0) {
                view.setScreenPosition(view.getScreenX() + left, view.getScreenY() + bottom);
                view.apply(false);
            }
        }
        if (!android) return;
        MenuSurface next = new MenuSurface(view, w, h, inputWidth, inputHeight);
        if (next.width == 0 || next.height == 0) return;
        boolean changed;
        synchronized (Gdx.input) {
            changed = current != null && !next.same(current);
            if (changed) {
                clearGesture();
                if (Gdx.input instanceof DefaultAndroidInput) ((DefaultAndroidInput)Gdx.input).discardSurfacePointers();
            }
            current = next;
        }
        if (changed) HudInput399s.cancel();
    }
}
