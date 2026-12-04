package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.ScreenGeometry.*;

import android.content.pm.ActivityInfo;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.WindowInsets;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.android.AndroidTouchHandler;
import com.badlogic.gdx.backends.android.DefaultAndroidInput;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Screen2Geometry {
    private static final Class<?>[] LANDSCAPE_ARGS = {int.class, int.class, int.class, int.class, int.class};

    private static Object landscape(int x, int w, int h, int windowWidth, int cutout) throws Exception {
        return invokeMargin("fromLandscapeWindow", LANDSCAPE_ARGS, x, w, h, windowWidth, cutout);
    }

    private static void ready(Viewport view, Object rawBounds, int w, int h) throws Exception {
        Method scale = rawBounds.getClass().getDeclaredMethod("onSurface", int.class, int.class);
        scale.setAccessible(true);
        Object surface = scale.invoke(rawBounds, w, h);
        initialViewport(rawBounds, surface, ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE, w, h);
        size(w, h, 1);
        Margin358.resize(view, w, h);
    }

    private static void drawBands(Rectangle... expected) {
        bands.clear();
        cleared = 0;
        Margin358.clear();
        equality(bands, Arrays.asList(expected), "only reserved side bands are cleared");
        check(!scissor && cleared == expected.length, "scissor state restored");
    }

    private static int edge(Object bounds, String name) throws Exception {
        Field field = bounds.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getInt(bounds);
    }

    private static Object visibleInsets(WindowInsets insets, int x, int y, int w, int h, int windowWidth, int windowHeight) throws Exception {
        Object measurement = invokeMargin("measureInsets", new Class<?>[] {WindowInsets.class, int.class, int.class,
                int.class, int.class, int.class, int.class}, insets, x, y, w, h, windowWidth, windowHeight);
        Field visible = measurement.getClass().getDeclaredField("visible");
        visible.setAccessible(true);
        return visible.get(measurement);
    }

    private static void fullSurface(Viewport view) throws Exception {
        ready(view, landscape(0, 1280, 588, 1280, 41), 1280, 588);
        equality(CFG.GAME_WIDTH, 1198, "cutout baseline width");
        equality(CFG.GAME_HEIGHT, 588, "cutout baseline height");
        exactViewport(view, 41, 0, 41, 0, "1280×588 cutoff with mirrored side bands");
        fourCorners(41, 0, 41, 0, "1280×588 mirrored side bands");
        drawBands(new Rectangle(0, 0, 41, 588), new Rectangle(1239, 0, 41, 588));

        ready(view, landscape(0, 1280, 588, 1280, 0), 1280, 588);
        exactViewport(view, 0, 0, 0, 0, "no-cutout 1280×588 fills all sides");
        fourCorners(0, 0, 0, 0, "no-cutout widescreen");
        drawBands();
        ready(view, landscape(0, 1280, 720, 1280, 0), 1280, 720);
        exactViewport(view, 0, 0, 0, 0, "no-cutout 16:9 fills all sides");
        fourCorners(0, 0, 0, 0, "no-cutout 16:9");
        System.out.println("PASS mirrored physical cutout, full height, no-cutout 1280×588 and 16:9");
    }

    private static void windowTransitions(Viewport view) throws Exception {
        Object glass = landscape(0, 1280, 588, 1280, 41);
        ready(view, glass, 1280, 588);
        Input fakeInput = Gdx.input;
        int[] ids = new int[20];
        Arrays.fill(ids, -1);
        boolean[] touched = new boolean[20];
        List<Object> queued = new ArrayList<>();
        Gdx.input = nativeInput(queued, ids, touched);
        check(MenuSurface.begin(0, 41, 0), "pinch before mirrored rotation");
        ids[0] = 17;
        touched[0] = true;
        queued.add(new Object());
        measuredWindow(null, landscape(0, 1280, 588, 1280, 41), null);
        Margin358.resize(view, 1280, 588);
        check(MenuSurface.active(0) && queued.size() == 1, "a side flip with the same symmetric result preserves active geometry");

        measuredWindow(null, landscape(41, 1239, 588, 1280, 41), null);
        size(1239, 588, 1);
        Margin358.resize(view, 1239, 588);
        exactViewport(view, 0, 0, 41, 0, "system already excluded left notch");
        fourCorners(0, 0, 41, 0, "View pre-cropped on left");
        check(!MenuSurface.active(0) && queued.isEmpty() && ids[0] == -1 && !touched[0], "changing the View rectangle clears old input capture");
        measuredWindow(null, landscape(0, 1239, 588, 1280, 41), null);
        Margin358.resize(view, 1239, 588);
        exactViewport(view, 41, 0, 0, 0, "system already excluded right notch");
        fourCorners(41, 0, 0, 0, "View pre-cropped on right");
        measuredWindow(null, landscape(41, 1198, 588, 1280, 41), null);
        size(1198, 588, 1);
        Margin358.resize(view, 1198, 588);
        exactViewport(view, 0, 0, 0, 0, "system already excluded both ends");

        measuredWindow(null, landscape(220, 831, 503, 1280, 41), null);
        size(831, 503, 1);
        Margin358.resize(view, 831, 503);
        exactViewport(view, 0, 0, 0, 0, "warm split whose aspect differs from the opening CFG");
        fourCorners(0, 0, 0, 0, "warm split");
        equality(CFG.GAME_WIDTH, 1198, "running split preserves opening logical width");
        equality(CFG.GAME_HEIGHT, 588, "running split preserves opening logical height");
        drawBands();

        Object splitEdge = landscape(17, 731, 510, 1133, 51);
        measuredWindow(null, splitEdge, null);
        size(731, 510, 1);
        Margin358.resize(view, 731, 510);
        exactViewport(view, 34, 0, 0, 0, "live split intersecting left cutout");
        fourCorners(34, 0, 0, 0, "dynamic split at fixed logical size");
        drawBands(new Rectangle(0, 0, 34, 510));
        Gdx.input = fakeInput;
        ready(view, splitEdge, 731, 510);
        equality(CFG.GAME_WIDTH, 697, "cold split starts at current safe width");
        equality(CFG.GAME_HEIGHT, 510, "cold split starts at current full height");
        check(landscape(0, 20, 588, 1280, 41) == null, "view fully inside cutout cannot become a game viewport");
        System.out.println("PASS flip, View already pre-cropped on either side, and dynamic/cold split without top or bottom black bands");
    }

    private static void scaledView(Viewport view, boolean nativeEvents) throws Exception {
        // The View has 600×350 input pixels, GL has 1200×700 surface pixels and no extra HiDPI conversion.
        ready(view, landscape(20, 600, 350, 1280, 40), 1200, 700);
        exactViewport(view, 40, 0, 0, 0, "scaled raw View");
        int[][] points = {{20, 0, 0, 0}, {599, 0, 1158, 0}, {20, 349, 0, 698}, {599, 349, 1158, 698}};
        for (int[] point : points) inside(point[0], point[1], point[2], point[3], "scaled View corner");
        check(!MenuSurface.begin(0, 19, 0) && !MenuSurface.begin(0, 20, -1), "scaled black side and out-of-View coordinates are rejected");
        check(!MenuSurface.begin(0, 600, 349) && !MenuSurface.begin(0, 599, 350), "scaled right and bottom edges are exclusive");
        check(MenuSurface.begin(0, 20, 0), "scaled drag starts at first visible point");
        equality(MenuSurface.dragX(18), -4f, "captured drag can extend into mirrored band");
        MenuSurface.end(0);
        if (nativeEvents) {
            int[] ids = new int[20];
            Arrays.fill(ids, -1);
            List<Object> queued = new ArrayList<>();
            DefaultAndroidInput input = nativeInput(queued, ids, new boolean[20]);
            AndroidTouchHandler handler = new AndroidTouchHandler();
            motion(handler, input, MotionEvent.ACTION_DOWN, 19, 0);
            check(queued.isEmpty() && ids[0] == -1, "real black-band MotionEvent refused");
            for (int[] point : points) {
                motion(handler, input, MotionEvent.ACTION_DOWN, point[0], point[1]);
                check(ids[0] != -1 && queued.size() == 1, "real corner MotionEvent dispatched");
                equality(input.getX(0), point[2], "real raw touch x into game coordinates");
                equality(input.getY(0), point[3], "real raw touch y into game coordinates");
                motion(handler, input, MotionEvent.ACTION_UP, point[0], point[1]);
                check(ids[0] == -1 && queued.size() == 2, "real corner release dispatched");
                queued.clear();
            }
            motion(handler, input, MotionEvent.ACTION_DOWN, 20, 0);
            motion(handler, input, MotionEvent.ACTION_MOVE, 18, 2);
            equality(input.getX(0), -4, "real captured raw drag x");
            equality(input.getY(0), 4, "real captured raw drag y");
            motion(handler, input, MotionEvent.ACTION_UP, 18, 2);
            check(ids[0] == -1, "real band release clears capture");
        }
        System.out.println("PASS distinct View–GL coordinate scales, four edges and " + (nativeEvents ? "real MotionEvent dispatch" : "captured dragging"));
    }

    private static WindowInsets sdkInsets(boolean flipped, boolean physical) {
        Insets safe = physical ? (flipped ? Insets.of(27, 0, 41, 0) : Insets.of(41, 0, 27, 0)) : Insets.of(9, 0, 9, 0);
        Rect left = !physical ? null : new Rect(0, 220, flipped ? 27 : 41, 300);
        Rect right = !physical ? null : new Rect(flipped ? 1239 : 1253, 220, 1280, 300);
        return new WindowInsets.Builder().setDisplayCutout(new DisplayCutout(safe, left, null, right, null, Insets.of(9, 0, 9, 0)))
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, 27, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, 27))
                .setVisible(WindowInsets.Type.systemBars(), true)
                .setRoundedCorner(RoundedCorner.POSITION_TOP_LEFT, new RoundedCorner(RoundedCorner.POSITION_TOP_LEFT, 90, 90, 90))
                .setRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT, new RoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT, 90, 1190, 498))
                .build();
    }

    private static void measuredAndroid(Viewport view, boolean baseline) throws Exception {
        if (Build.VERSION.SDK_INT < 31) return;
        for (boolean flipped : new boolean[] {false, true}) {
            Object measured = visibleInsets(sdkInsets(flipped, true), 0, 0, 1280, 588, 1280, 588);
            ready(view, measured, 1280, 588);
            if (baseline) {
                int left = edge(measured, "l"), right = edge(measured, "r");
                check(left != right, "screen1 uses unequal horizontal bands");
                exactViewport(view, left, 27, right, 27, "old screen1 screenshot-like layout from real Android WindowInsets");
                return;
            }
            exactViewport(view, 41, 0, 41, 0, "real SDK cutout plus waterfall and rounded/system insets");
            fourCorners(41, 0, 41, 0, "real SDK cutout mirror");
        }
        ready(view, visibleInsets(sdkInsets(false, false), 0, 0, 1280, 588, 1280, 588), 1280, 588);
        exactViewport(view, 0, 0, 0, 0, "only SDK waterfall, rounded corners and bars");
        ready(view, visibleInsets(sdkInsets(false, true), 41, 0, 1239, 588, 1280, 588), 1239, 588);
        exactViewport(view, 0, 0, 41, 0, "real SDK already excluded left hole");
        ready(view, visibleInsets(sdkInsets(true, true), 0, 0, 1239, 588, 1280, 588), 1239, 588);
        exactViewport(view, 41, 0, 0, 0, "real SDK already excluded right hole");
        Class<?>[] sideArgs = {int.class, Rect.class, int.class, int.class, boolean.class};
        equality(invokeMargin("sideCutoutDepth", sideArgs, 1280, new Rect(0, 220, 41, 300), 80, 9, true),
                41, "real left hole depth takes precedence over an oversized safe inset");
        equality(invokeMargin("sideCutoutDepth", sideArgs, 1280, new Rect(1239, 220, 1280, 300), 70, 9, false),
                41, "real right hole depth is measured from the opposite View edge");
        equality(invokeMargin("sideCutoutDepth", sideArgs, 1280, new Rect(), 9, 9, false),
                0, "waterfall by itself is zero horizontal cutout");
        System.out.println("PASS real Android " + Build.VERSION.SDK_INT + " horizontal cutout only; flip, rounded corners, waterfall and visible bars");
    }

    private static final class BackgroundCaptured extends RuntimeException {}

    private static final class BackgroundBatch extends SpriteBatch {
        List<Rectangle> draws;
        int limit;
        @Override public void setColor(Color color) {}
        @Override public void setColor(float r, float g, float b, float a) {}
        @Override public void draw(Texture texture, float x, float y, float originX, float originY,
                                  float width, float height, float scaleX, float scaleY, float angle,
                                  int srcX, int srcY, int srcWidth, int srcHeight, boolean flipX, boolean flipY) {
            draws.add(new Rectangle(x, y, width, height));
            if (limit != 0 && draws.size() == limit) throw new BackgroundCaptured();
        }
    }

    private static int backgroundImage(int width, int height) throws Exception {
        Field store = ImageManager.class.getDeclaredField("images");
        store.setAccessible(true);
        @SuppressWarnings("unchecked") List<Image> images = (List<Image>)store.get(null);
        Image image = instanceWithoutPlatformConstructor(Image.class);
        seed(image, "iWidth", width);
        seed(image, "iHeight", height);
        images.add(image);
        return images.size() - 1;
    }

    private static void fills(Rectangle draw, int width, int height, int wantWidth, int wantHeight, String label) {
        equality(draw.width, (float)wantWidth, label + " scaled width");
        equality(draw.height, (float)wantHeight, label + " scaled height");
        check(draw.x <= 0 && draw.x + draw.width >= width && draw.y <= -height && draw.y + draw.height >= 0,
                label + " must cover every edge: " + draw);
        check(Math.abs(2 * draw.x + draw.width - width) <= 1 && Math.abs(2 * draw.y + draw.height + height) <= 1,
                label + " crop centered to within one pixel: " + draw);
    }

    private static void backgrounds(boolean baseline) throws Exception {
        CFG.GAME_WIDTH = 1280;
        CFG.GAME_HEIGHT = 720;
        int wide = backgroundImage(1919, 1000);
        int tall = backgroundImage(729, 1001);
        BackgroundBatch batch = instanceWithoutPlatformConstructor(BackgroundBatch.class);
        batch.draws = new ArrayList<>();
        CFG_Zetvl.drawBG(batch, -1);
        check(batch.draws.isEmpty(), "missing background leaves batch untouched");
        CFG_Zetvl.drawBG(batch, wide);
        Rectangle direct = batch.draws.get(0);
        if (baseline) {
            check(direct.height < 720, "screen1 misses rows for image and viewport with the same truncated integer aspect");
            System.out.println("PASS screen1 background underfill reproduced: " + direct);
            return;
        }
        fills(direct, 1280, 720, 1382, 720, "fractional wide background");
        Images.backgrounds = new ArrayList<>(Arrays.asList(wide, tall));
        Images.backgroundLast = 0;
        Images.background = 1;
        Menu_Main menu = instanceWithoutPlatformConstructor(Menu_Main.class);
        batch.draws.clear();
        batch.limit = 2;
        try { menu.draw(batch, 0, 0, false); }
        catch (BackgroundCaptured done) { /* Stop before fonts/buttons; both real background layers were drawn. */ }
        equality(batch.draws.size(), 2, "both menu background layers");
        fills(batch.draws.get(0), 1280, 720, 1382, 720, "menu previous image");
        fills(batch.draws.get(1), 1280, 720, 1280, 1758, "menu destination image");

        Menu_zLoadingScreen loading = instanceWithoutPlatformConstructor(Menu_zLoadingScreen.class);
        seed(loading, "load_str", Collections.emptyList());
        long beforeNextImage = System.currentTimeMillis() + 60_000;
        seed(loading, "lTime", beforeNextImage);
        seed(loading, "ImageTime", beforeNextImage);
        seed(loading, "ImageID", tall);
        batch.draws.clear();
        batch.limit = 1;
        try { loading.draw(batch, 0, 0, false); }
        catch (BackgroundCaptured done) { /* The next layer is outside the background contract. */ }
        equality(batch.draws.size(), 1, "real loading-screen background draw");
        fills(batch.draws.get(0), 1280, 720, 1280, 1758, "loading image");

        CFG.GAME_WIDTH = 1153;
        int standard = backgroundImage(1920, 1080);
        batch.draws.clear();
        batch.limit = 0;
        CFG_Zetvl.drawBG(batch, standard);
        fills(batch.draws.get(0), 1153, 720, 1280, 720, "1920×1080 image in 1.6:1 landscape");
        int invalid = backgroundImage(0, 150);
        try {
            CFG_Zetvl.drawBG(batch, invalid);
            throw new AssertionError("invalid dimensions were accepted by the real background hook");
        } catch (IllegalArgumentException error) {
            check(error.getMessage().contains("1153×720") && error.getMessage().contains("0×150"),
                    "invalid background diagnostics include actual view and image dimensions");
        }
        equality(batch.draws.size(), 1, "invalid background must not add another draw");
        System.out.println("PASS real main menu and loading-screen background cover and center rounded dimensions");
    }

    public static void main(String[] args) throws Exception {
        platform();
        Viewport view = new FitViewport(1280, 588, new TestCamera());
        String mode = args.length == 0 ? "" : args[0];
        if (mode.startsWith("baseline")) {
            ready(view, resolvedWindow(0, 0, 1280, 588, 1280, 588, 41, 27, 9, 27), 1280, 588);
            exactViewport(view, 41, 27, 9, 27, "old screen1 screenshot-like crop");
            drawBands(new Rectangle(0, 0, 41, 588), new Rectangle(1271, 0, 9, 588),
                    new Rectangle(41, 0, 1230, 27), new Rectangle(41, 561, 1230, 27));
            check(!MenuSurface.begin(0, 41, 26), "screen1 top area also refuses taps");
            System.out.println("PASS screen1 reproduction: L41/T27/R9/B27 cutout and corner/system bands");
            if (mode.equals("baseline-sdk")) measuredAndroid(view, true);
            backgrounds(true);
            return;
        }
        fullSurface(view);
        windowTransitions(view);
        scaledView(view, mode.equals("sdk"));
        if (mode.equals("sdk")) measuredAndroid(view, false);
        backgrounds(false);
    }
}
