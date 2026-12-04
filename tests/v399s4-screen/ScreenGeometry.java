package age.of.civilizations2.jakowski.lukasz;

import android.content.pm.ActivityInfo;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.View;
import android.view.WindowInsets;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.android.AndroidGraphics;
import com.badlogic.gdx.backends.android.AndroidTouchHandler;
import com.badlogic.gdx.backends.android.DefaultAndroidInput;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class ScreenGeometry {
    private static final List<Rectangle> bands = new ArrayList<>();
    private static Rectangle applied;
    private static int width, height, bufferWidth, bufferHeight;
    private static boolean scissor;
    private static int cleared;

    private static final class TestCamera extends Camera {
        @Override public void update() {}
        @Override public void update(boolean updateFrustum) {}
    }

    private interface FakeCall {
        Object invoke(String method, Object[] args);
    }

    private static <T> T fake(Class<T> type, FakeCall callback) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (target, method, args) -> callback.invoke(method.getName(), args)));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void equality(Object actual, Object expected, String label) {
        check(expected.equals(actual), label + " expected=" + expected + " actual=" + actual);
    }

    private static void platform() {
        Gdx.app = fake(Application.class, (name, args) -> {
            if (name.equals("getType")) return Application.ApplicationType.Android;
            if (name.equals("getGraphics")) return Gdx.graphics;
            throw new AssertionError(name);
        });
        Gdx.input = fake(Input.class, (name, args) -> { throw new AssertionError(name); });
        Gdx.graphics = fake(Graphics.class, (name, args) -> {
            switch (name) {
                case "getWidth": return width;
                case "getHeight": return height;
                case "getBackBufferWidth": return bufferWidth;
                case "getBackBufferHeight": return bufferHeight;
                case "getBackBufferScale": return (float)bufferWidth / width;
                case "requestRendering": return null;
                default: throw new AssertionError(name);
            }
        });
        Gdx.gl = fake(GL20.class, (name, args) -> {
            switch (name) {
                case "glViewport": applied = rectangle(args); break;
                case "glEnable":
                    equality(args[0], GL20.GL_SCISSOR_TEST, "state enabled");
                    check(!scissor, "duplicate scissor enable");
                    scissor = true;
                    break;
                case "glScissor":
                    check(scissor, "scissor must be enabled before setting band");
                    bands.add(rectangle(args));
                    break;
                case "glClear":
                    equality(args[0], GL20.GL_COLOR_BUFFER_BIT, "band clear mask");
                    check(scissor && cleared == bands.size() - 1, "clear must stay inside current band");
                    cleared++;
                    break;
                case "glClearColor":
                    equality(Arrays.asList(args), Arrays.asList(0f, 0f, 0f, 1f), "band color");
                    break;
                case "glDisable":
                    equality(args[0], GL20.GL_SCISSOR_TEST, "state disabled");
                    check(scissor, "scissor disabled without enable");
                    scissor = false;
                    break;
                default: throw new AssertionError(name);
            }
            return null;
        });
        Gdx.gl20 = Gdx.gl;
    }

    private static Rectangle rectangle(Object[] values) {
        return new Rectangle((Integer)values[0], (Integer)values[1], (Integer)values[2], (Integer)values[3]);
    }

    private static void size(int w, int h, int density) {
        width = w;
        height = h;
        bufferWidth = w * density;
        bufferHeight = h * density;
    }

    private static void clip(Viewport view, int l, int t, int r, int b) {
        MenuSurface.resize(view, width, height, l, t, r, b);
    }

    private static void exactViewport(Viewport view, int l, int t, int r, int b, String label) {
        int w = width - l - r, h = height - t - b;
        equality(new Rectangle(view.getScreenX(), view.getScreenY(), view.getScreenWidth(), view.getScreenHeight()),
                new Rectangle(l, b, w, h), label + " viewport");
        int density = bufferWidth / width;
        equality(applied, new Rectangle(l * density, b * density, w * density, h * density), label + " GL viewport");
        equality(view.getWorldWidth(), (float)CFG.GAME_WIDTH, label + " logical width");
        equality(view.getWorldHeight(), (float)CFG.GAME_HEIGHT, label + " logical height");
    }

    private static void inside(int x, int y, int logicalX, int logicalY, String label) {
        check(MenuSurface.begin(0, x, y), label + " accepted");
        check(MenuSurface.active(0), label + " active");
        equality(MenuSurface.x(x), (float)logicalX, label + " x");
        equality(MenuSurface.y(y), (float)logicalY, label + " y");
        equality(MenuSurface.dragX(x), (float)logicalX, label + " drag x");
        equality(MenuSurface.dragY(y), (float)logicalY, label + " drag y");
        MenuSurface.end(0);
        check(!MenuSurface.active(0), label + " released");
    }

    private static void fourCorners(int l, int t, int r, int b, String label) {
        int lastX = width - r - 1, lastY = height - b - 1;
        // Android integer touch coordinates refer to pixel centers at this test sampling scale.
        int x = (lastX - l) * CFG.GAME_WIDTH / (width - l - r);
        int y = (lastY - t) * CFG.GAME_HEIGHT / (height - t - b);
        inside(l, t, 0, 0, label + " upper left");
        inside(lastX, t, x, 0, label + " upper right");
        inside(l, lastY, 0, y, label + " lower left");
        inside(lastX, lastY, x, y, label + " lower right");
        check(!MenuSurface.begin(0, l - 1, t), label + " left outside");
        check(!MenuSurface.begin(0, l, t - 1), label + " top outside");
        check(!MenuSurface.begin(0, lastX + 1, lastY), label + " right outside");
        check(!MenuSurface.begin(0, lastX, lastY + 1), label + " bottom outside");
        check(!MenuSurface.active(0), label + " rejected points inactive");
    }

    private static void face(Viewport view, String label, int w, int h, int l, int t, int r, int b, int density) throws Exception {
        Object bounds = resolvedWindow(0, 0, w, h, w, h, l, t, r, b);
        initialViewport(bounds, bounds, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, w, h);
        size(w, h, density);
        Margin358.resize(view, width, height);
        exactViewport(view, l, t, r, b, label);
        fourCorners(l, t, r, b, label);
        Rectangle projected = new Rectangle(0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT);
        MenuSurface.project(projected);
        equality(projected, new Rectangle(l, b, w - l - r, h - t - b), label + " full scissor");
        System.out.println("PASS " + label + " and four touch corners");
    }

    private static void clippedScissors(Viewport view) {
        size(1280, 588, 1);
        CFG.GAME_WIDTH = 1248;
        CFG.GAME_HEIGHT = 576;
        clip(view, 20, 8, 12, 4);
        Rectangle region = new Rectangle(-CFG.GAME_WIDTH / 4f, -CFG.GAME_HEIGHT / 4f,
                3 * CFG.GAME_WIDTH / 4f, 3 * CFG.GAME_HEIGHT / 4f);
        MenuSurface.project(region);
        equality(region, new Rectangle(20, 4, 624, 288), "partially clipped bottom-left");
        region.set(3 * CFG.GAME_WIDTH / 2f, 3 * CFG.GAME_HEIGHT / 2f, 10, 10);
        MenuSurface.project(region);
        check(region.width == 0 && region.height == 0, "fully outside clip must have no area");
        region.set(3 * CFG.GAME_WIDTH / 4f, 3 * CFG.GAME_HEIGHT / 4f, -CFG.GAME_WIDTH / 2f, -CFG.GAME_HEIGHT / 2f);
        MenuSurface.project(region);
        equality(region, new Rectangle(332, 148, 624, 288), "inverted logical clip");
        bands.clear();
        check(ScissorStack.pushGame(new Rectangle(0, 0, 624, 288)), "primary game scissor accepted");
        check(ScissorStack.pushGame(new Rectangle(312, 144, 624, 288)), "nested game scissor accepted");
        check(!ScissorStack.pushGame(new Rectangle(1000, 0, 100, 100)), "nested disjoint scissor rejected");
        ScissorStack.popScissors();
        ScissorStack.popScissors();
        equality(bands, Arrays.asList(new Rectangle(20, 4, 624, 288), new Rectangle(332, 148, 312, 144),
                new Rectangle(20, 4, 624, 288)), "actual GL scissors receive clipped and restored screen rectangles");
        check(!scissor, "pop restores disabled scissor state");
        System.out.println("PASS real clipping for partial, rejected and inverted rectangles plus nested game scissors");
    }

    private static void seed(Object target, String member, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(member);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static <T> T instanceWithoutPlatformConstructor(Class<T> type) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field field = unsafeClass.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return type.cast(unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, type));
    }

    private static DefaultAndroidInput nativeInput(List<Object> queued, int[] pointerIds, boolean[] touched) throws Exception {
        DefaultAndroidInput input = instanceWithoutPlatformConstructor(DefaultAndroidInput.class);
        seed(input, "realId", pointerIds);
        seed(input, "touched", touched);
        seed(input, "touchX", new int[20]);
        seed(input, "touchY", new int[20]);
        seed(input, "button", new int[20]);
        seed(input, "pressure", new float[20]);
        seed(input, "deltaX", new int[20]);
        seed(input, "deltaY", new int[20]);
        seed(input, "touchEvents", queued);
        Constructor<?> touch = Class.forName(DefaultAndroidInput.class.getName() + "$TouchEvent").getDeclaredConstructor();
        touch.setAccessible(true);
        seed(input, "usedTouchEvents", new Pool<Object>() {
            @Override protected Object newObject() {
                try { return touch.newInstance(); }
                catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            }
        });
        return input;
    }

    private static void activeTouches(Viewport view) throws Exception {
        size(1280, 588, 1);
        CFG.GAME_WIDTH = 1240;
        CFG.GAME_HEIGHT = 588;
        clip(view, 40, 0, 0, 0);
        int[] pointerIds = new int[20];
        Arrays.fill(pointerIds, -1);
        boolean[] touched = new boolean[20];
        List<Object> queued = new ArrayList<>();
        Input oldInput = Gdx.input;
        Gdx.input = nativeInput(queued, pointerIds, touched);
        check(!MenuSurface.begin(2, 39, 200), "cutout down must be rejected");
        check(!MenuSurface.begin(-1, 40, 200) && !MenuSurface.begin(32, 40, 200), "invalid pointer IDs");
        check(MenuSurface.begin(0, 40, 200) && MenuSurface.begin(31, 1200, 200), "independent active pointers");
        check(MenuSurface.dragX(20) < 0, "captured drag may leave the safe rectangle");
        MenuSurface.end(0);
        check(!MenuSurface.active(0) && MenuSurface.active(31), "one pointer releases independently");
        pointerIds[0] = 17;
        touched[0] = true;
        queued.add(new Object());
        clip(view, 40, 0, 0, 0);
        check(MenuSurface.active(31), "unchanged insets leave active pointers alone");
        check(pointerIds[0] == 17 && touched[0] && queued.size() == 1, "unchanged insets preserve Android input queue");
        clip(view, 0, 0, 40, 0);
        check(!MenuSurface.active(31), "insets move from left to right and cancel capture");
        check(pointerIds[0] == -1 && !touched[0] && queued.isEmpty(), "resize flushes native queued touches and pointer IDs");
        check(MenuSurface.begin(0, 0, 0), "new gesture uses updated safe rectangle");
        size(960, 540, 1);
        clip(view, 0, 22, 0, 10);
        check(!MenuSurface.active(0), "split-screen resize cancels held pointer");
        exactViewport(view, 0, 49, 0, 36, "split-screen running fit");
        fourCorners(0, 49, 0, 36, "split-screen running fit");
        check(MenuSurface.begin(0, 0, 49), "split-screen pointer uses updated origin");
        MenuSurface.clearGesture();
        check(!MenuSurface.active(0), "platform cancel clears fresh gesture");
        size(720, 1280, 1);
        clip(view, 0, 22, 0, 35);
        exactViewport(view, 0, 463, 0, 476, "9:16 rotation running fit");
        fourCorners(0, 463, 0, 476, "9:16 rotation running fit");
        Gdx.input = oldInput;
        System.out.println("PASS input capture and cancellation on changed insets, split-screen and platform cancel");
    }

    private static Object resolvedWindow(int... sample) throws Exception {
        Method method = Margin358.class.getDeclaredMethod("fromWindow", int.class, int.class, int.class, int.class,
                int.class, int.class, int.class, int.class, int.class, int.class);
        Object[] args = Arrays.stream(sample).boxed().toArray();
        return method.invoke(null, args);
    }

    private static Object invokeMargin(String name, Class<?>[] types, Object... arguments) throws Exception {
        Method method = Margin358.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(null, arguments);
    }

    private static void measuredWindow(View view, Object measured, Object baseline) throws Exception {
        Class<?> type = Class.forName(Margin358.class.getName() + "$WindowWatch");
        Constructor<?> constructor = type.getDeclaredConstructor(View.class);
        constructor.setAccessible(true);
        Object watch = constructor.newInstance(view);
        seed(watch, "bounds", measured);
        seed(watch, "baseline", baseline);
        Field window = Margin358.class.getDeclaredField("window");
        window.setAccessible(true);
        window.set(null, watch);
    }

    private static void initialViewport(Object measured, Object surface, int orientation, int fallbackW, int fallbackH) throws Exception {
        Class<?> bounds = surface.getClass();
        Object baseline = invokeMargin("initialBounds", new Class<?>[] {bounds, int.class}, surface, orientation);
        View nativeView = instanceWithoutPlatformConstructor(Class.forName(
                "com.badlogic.gdx.backends.android.surfaceview.GLSurfaceView20").asSubclass(View.class));
        AndroidGraphics nativeGraphics = instanceWithoutPlatformConstructor(AndroidGraphics.class);
        seed(nativeGraphics, "view", nativeView);
        measuredWindow(nativeView, measured, baseline);
        Graphics fakeGraphics = Gdx.graphics;
        try {
            Gdx.graphics = nativeGraphics;
            invokeMargin("initialSize", new Class<?>[] {int.class, int.class}, fallbackW, fallbackH);
        } finally {
            Gdx.graphics = fakeGraphics;
        }
    }

    private static void window(Viewport view) throws Exception {
        Object split = resolvedWindow(20, 50, 600, 350, 1280, 588, 40, 60, 48, 12);
        check(split != null, "split child has safe intersection");
        Method scaled = split.getClass().getDeclaredMethod("onSurface", int.class, int.class);
        Object surface = scaled.invoke(split, 1200, 700);
        initialViewport(split, surface, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, 1200, 700);
        size(1200, 700, 1);
        Margin358.resize(view, width, height);
        exactViewport(view, 40, 20, 0, 0, "600×350 View and 1200×700 GL surface");
        inside(20, 10, 0, 0, "scaled View upper left");
        inside(599, 10, 1158, 0, "scaled View upper right");
        inside(20, 349, 0, 678, "scaled View lower left");
        inside(599, 349, 1158, 678, "scaled View lower right");
        check(!MenuSurface.begin(0, 19, 10) && !MenuSurface.begin(0, 20, 9), "scaled View black bands reject down");
        check(!MenuSurface.begin(0, 600, 349) && !MenuSurface.begin(0, 599, 350), "scaled View right/bottom bounds are exclusive");
        check(MenuSurface.begin(0, 20, 10), "scaled View drag begins inside");
        equality(MenuSurface.dragX(18), -4f, "scaled View captured drag extends into left band");
        equality(MenuSurface.dragY(9), -2f, "scaled View captured drag extends into top band");
        bands.clear();
        cleared = 0;
        Margin358.clear();
        equality(bands, Arrays.asList(new Rectangle(0, 0, 40, 700), new Rectangle(40, 680, 1160, 20)), "clear left and top bands only");
        check(!scissor && cleared == bands.size(), "band clearing restores the scissor state");
        Object resizedView = resolvedWindow(0, 0, 1200, 700, 1200, 700, 40, 20, 0, 0);
        measuredWindow(null, resizedView, null);
        Margin358.resize(view, width, height);
        check(!MenuSurface.active(0), "a raw View size change alone clears the old gesture");
        inside(40, 20, 0, 0, "new View coordinates while surface is unchanged");

        Object corners = resolvedWindow(0, 0, 1280, 588, 1280, 588, 15, 15, 20, 20);
        initialViewport(corners, corners, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, 1280, 588);
        size(1280, 588, 1);
        Margin358.resize(view, width, height);
        exactViewport(view, 15, 15, 20, 20, "asymmetric rounded-corner insets");
        bands.clear();
        cleared = 0;
        Margin358.clear();
        equality(bands, Arrays.asList(new Rectangle(0, 0, 15, 588), new Rectangle(1260, 0, 20, 588),
                new Rectangle(15, 0, 1245, 20), new Rectangle(15, 573, 1245, 15)), "clear four safe bands");
        check(!scissor && cleared == bands.size(), "all four scissor bands clear");
        check(resolvedWindow(0, 0, 20, 588, 1280, 588, 40, 0, 0, 0) == null, "occluded child has no safe rectangle");
        check(resolvedWindow(0, 0, 0, 588, 1280, 588, 0, 0, 0, 0) == null, "zero-sized transient child has no safe rectangle");
        initialViewport(split, split, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, 600, 350);
        equality(CFG.GAME_WIDTH, 580, "cold split width is measured from the current child");
        equality(CFG.GAME_HEIGHT, 340, "cold split height is measured from the current child");
        Object portrait = resolvedWindow(0, 0, 588, 1280, 588, 1280, 0, 25, 0, 0);
        initialViewport(portrait, portrait, ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE, 588, 1280);
        equality(CFG.GAME_WIDTH, 1255, "pre-rotation logical landscape width");
        equality(CFG.GAME_HEIGHT, 588, "pre-rotation logical landscape height");
        initialViewport(corners, corners, ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT, 1280, 588);
        equality(CFG.GAME_WIDTH, 553, "pre-rotation logical portrait width");
        equality(CFG.GAME_HEIGHT, 1245, "pre-rotation logical portrait height");
        Object finalPortrait = resolvedWindow(0, 0, 588, 1280, 588, 1280, 15, 15, 20, 20);
        initialViewport(finalPortrait, finalPortrait, ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT, 588, 1280);
        equality(CFG.GAME_WIDTH, 553, "already portrait width retained");
        equality(CFG.GAME_HEIGHT, 1245, "already portrait height retained");
        System.out.println("PASS actual window intersection, rounded-corner insets and GL backbuffer clip bands");
    }

    private static void androidInsets() throws Exception {
        if (Build.VERSION.SDK_INT < 31) return;
        Rect edges = new Rect();
        DisplayCutout cutout = new DisplayCutout(Insets.of(41, 0, 0, 0), new Rect(0, 220, 41, 300), null, null, null,
                Insets.of(0, 0, 9, 0));
        WindowInsets insets = new WindowInsets.Builder().setDisplayCutout(cutout)
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, 24, 0, 0))
                .setVisible(WindowInsets.Type.statusBars(), true)
                .setRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT, new RoundedCorner(RoundedCorner.POSITION_TOP_RIGHT, 60, 1220, 60))
                .setRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT, new RoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT, 48, 48, 540))
                .build();
        invokeMargin("systemInsets", new Class<?>[] {WindowInsets.class, Rect.class, boolean.class}, insets, edges, true);
        equality(edges, new Rect(41, 24, 9, 0), "real API 31+ cutout, waterfall, and visible bars merge");
        invokeMargin("roundedInsets", new Class<?>[] {WindowInsets.class, int.class, int.class, Rect.class}, insets, 1280, 588, edges);
        check(edges.left == 41 && edges.top >= 24 && edges.right >= 9 && edges.bottom > 0, "remaining corner insets only expand existing safe edges");
        check(Math.hypot(60 - edges.right, 60 - edges.top) <= 60, "different top right radius clears the curved corner");
        check(Math.hypot(48 - edges.left, 48 - edges.bottom) <= 48, "different bottom left radius clears the curved corner");
        System.out.println("PASS real Android " + Build.VERSION.SDK_INT + " WindowInsets, cutout, waterfall and asymmetric corners");
    }

    private static void motion(AndroidTouchHandler handler, DefaultAndroidInput input, int action, int x, int y) {
        MotionEvent event = MotionEvent.obtain(1, 2, action, x, y, 0);
        try { handler.onTouch(event, input); }
        finally { event.recycle(); }
    }

    private static void androidMotion(Viewport view) throws Exception {
        Object measured = resolvedWindow(20, 50, 600, 350, 1280, 588, 40, 60, 48, 12);
        Object surface = measured.getClass().getDeclaredMethod("onSurface", int.class, int.class).invoke(measured, 1200, 700);
        initialViewport(measured, surface, ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE, 1200, 700);
        size(1200, 700, 1);
        Margin358.resize(view, width, height);
        int[] pointerIds = new int[20];
        Arrays.fill(pointerIds, -1);
        List<Object> queue = new ArrayList<>();
        DefaultAndroidInput input = nativeInput(queue, pointerIds, new boolean[20]);
        AndroidTouchHandler handler = new AndroidTouchHandler();
        motion(handler, input, MotionEvent.ACTION_DOWN, 19, 10);
        check(queue.isEmpty() && pointerIds[0] == -1, "actual MotionEvent in black band is ignored");
        int[][] points = {{20, 10, 0, 0}, {599, 10, 1158, 0}, {20, 349, 0, 678}, {599, 349, 1158, 678}};
        for (int[] point : points) {
            motion(handler, input, MotionEvent.ACTION_DOWN, point[0], point[1]);
            check(pointerIds[0] != -1 && queue.size() == 1, "MotionEvent accepts View corner");
            equality(input.getX(0), point[2], "native event logical x");
            equality(input.getY(0), point[3], "native event logical y");
            motion(handler, input, MotionEvent.ACTION_UP, point[0], point[1]);
            check(pointerIds[0] == -1 && queue.size() == 2, "native corner release delivered");
            queue.clear();
        }
        motion(handler, input, MotionEvent.ACTION_DOWN, 20, 10);
        motion(handler, input, MotionEvent.ACTION_MOVE, 18, 9);
        equality(input.getX(0), -4, "native move remains captured with scaled negative x");
        equality(input.getY(0), -2, "native move remains captured with scaled negative y");
        motion(handler, input, MotionEvent.ACTION_UP, 18, 9);
        check(pointerIds[0] == -1, "native release in View black band clears capture");
        System.out.println("PASS Android MotionEvent uses raw View values through the real touch handler");
    }

    private static void baseline(Viewport view) {
        size(1280, 588, 1);
        clip(view, 37, 0, 0, 0);
        check(view.getScreenX() > 37 && view.getScreenWidth() < 1243, "legacy FitViewport adds internal side gutters");
        check(!MenuSurface.begin(0, 37, 0), "legacy rejects the safe upper-left pixel");
        System.out.println("PASS baseline reproduction: left inset 37, old drawn/input left=" + view.getScreenX());
        CFG.GAME_WIDTH = 1280;
        CFG.GAME_HEIGHT = 588;
        clip(view, 37, 0, 0, 0);
        check(view.getScreenHeight() < 588 && !MenuSurface.begin(0, 37, 0), "legacy same-as-display aspect still letterboxes with left cutout");
        System.out.println("PASS baseline reproduction: same-as-display aspect loses height, old painted height=" + view.getScreenHeight());
    }

    public static void main(String[] args) throws Exception {
        platform();
        CFG.GAME_WIDTH = 1600;
        CFG.GAME_HEIGHT = 900;
        Viewport view = new FitViewport(CFG.GAME_WIDTH, CFG.GAME_HEIGHT, new TestCamera());
        if (args.length != 0 && args[0].equals("baseline")) {
            baseline(view);
            return;
        }
        face(view, "1280×588 without cutout", 1280, 588, 0, 0, 0, 0, 1);
        face(view, "1280×588 left cutout", 1280, 588, 37, 0, 0, 0, 1);
        face(view, "1280×588 right cutout", 1280, 588, 0, 0, 37, 0, 1);
        face(view, "16:9 without cutout and HiDPI", 1280, 720, 0, 0, 0, 0, 2);
        face(view, "9:16 rotation with bottom safe inset", 720, 1280, 0, 22, 0, 35, 1);
        face(view, "split screen with two unequal axes", 830, 497, 5, 18, 20, 7, 1);
        clippedScissors(view);
        activeTouches(view);
        window(view);
        if (args.length != 0 && args[0].equals("motion")) {
            androidInsets();
            androidMotion(view);
        }
    }
}

// CFG initializes game flag textures eagerly. Headless ART has no asset or GL context.
class UnionFlagsToGenerate_Manager {}
