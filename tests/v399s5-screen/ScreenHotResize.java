package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.ScreenGeometry.*;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/** Runs the two hot-window regressions through the native pinch and background entry points. */
public final class ScreenHotResize {
    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void near(double actual, double expected, double tolerance, String label) {
        check(Math.abs(actual - expected) <= tolerance, label + " expected=" + expected + " actual=" + actual);
    }

    private static void pinch() throws Exception {
        Field scheduler = field(CFG.class, "renderUpdate_3");
        scheduler.set(null, Proxy.newProxyInstance(CFG.class.getClassLoader(),
                new Class<?>[]{scheduler.getType()}, (target, method, arguments) -> null));
        Method span = MapPinch385.class.getDeclaredMethod("span", int.class, int.class, int.class, int.class);
        Method aim = MapPinch385.class.getDeclaredMethod("aim", int.class, int.class, int.class, int.class);
        span.setAccessible(true);
        aim.setAccessible(true);
        Class<?> pinch = MapPinch385.class;
        Field target = field(pinch, "targetZoom");
        int x = (int)MenuSurface.x(341), y = (int)MenuSurface.y(294);
        float horizontal = (Float)span.invoke(null, (int)MenuSurface.x(281), (int)MenuSurface.x(401), y, y);
        field(pinch, "initialSpan").setFloat(null, horizontal);
        field(pinch, "initialZoom").setFloat(null, 1f);
        target.setFloat(null, 1f);

        aim.invoke(null, x, x, (int)MenuSurface.y(234), (int)MenuSurface.y(354));
        double fixedDistance = target.getFloat(null);
        near(fixedDistance, 1, .006, "rotating a 120px pinch around the same center preserves zoom");
        near(field(pinch, "targetX").getFloat(null), x, 0, "logical anchor X");
        near(field(pinch, "targetY").getFloat(null), y, 0, "logical anchor Y");
        aim.invoke(null, x, x, (int)MenuSurface.y(174), (int)MenuSurface.y(414));
        double doubledDistance = target.getFloat(null);
        near(doubledDistance, 2, .015, "doubling the physical separation still doubles zoom");
        System.out.printf("PASS hot-split native zoom at 120px/240px: %.4f / %.4f%n", fixedDistance, doubledDistance);
    }

    private static final class CaptureBatch extends SpriteBatch {
        Rectangle drawn;

        @Override public void draw(Texture texture, float x, float y, float originX, float originY,
                                   float width, float height, float scaleX, float scaleY, float angle,
                                   int srcX, int srcY, int srcWidth, int srcHeight, boolean flipX, boolean flipY) {
            drawn = new Rectangle(x, y, width * scaleX, height * scaleY);
        }
    }

    private static void background(Viewport view) throws Exception {
        Image image = instanceWithoutPlatformConstructor(Image.class);
        seed(image, "iWidth", 1600);
        seed(image, "iHeight", 900);
        @SuppressWarnings("unchecked") List<Image> images = (List<Image>)field(ImageManager.class, "images").get(null);
        images.add(image);
        CaptureBatch batch = instanceWithoutPlatformConstructor(CaptureBatch.class);
        CFG_Zetvl.drawBG(batch, images.size() - 1);
        Rectangle drawn = batch.drawn;
        double shownWidth = drawn.width * view.getScreenWidth() / CFG.GAME_WIDTH;
        double shownHeight = drawn.height * view.getScreenHeight() / CFG.GAME_HEIGHT;
        near(shownWidth / shownHeight, 16.0 / 9, .002, "background retains 16:9 in framebuffer pixels");
        check(drawn.x <= 0 && drawn.x + drawn.width >= CFG.GAME_WIDTH
                && drawn.y <= -CFG.GAME_HEIGHT && drawn.y + drawn.height >= 0, "background covers all safe edges");
        near(2 * drawn.x + drawn.width, CFG.GAME_WIDTH, 1, "centered horizontal crop");
        near(2 * drawn.y + drawn.height, -CFG.GAME_HEIGHT, 1, "centered vertical crop");
        System.out.printf("PASS hot-split native cover physical aspect %.4f%n", shownWidth / shownHeight);
    }

    public static void main(String[] args) throws Exception {
        platform();
        CFG.GAME_WIDTH = 1198;
        CFG.GAME_HEIGHT = 588;
        Viewport view = new FitViewport(CFG.GAME_WIDTH, CFG.GAME_HEIGHT, new TestCamera());
        size(1280, 588, 1);
        MenuSurface.resize(view, 1280, 588, 41, 0, 41, 0);
        size(682, 588, 1);
        MenuSurface.resize(view, 682, 588, 41, 0, 41, 0);
        exactViewport(view, 41, 0, 41, 0, "hot split fills height with mirrored sides");
        fourCorners(41, 0, 41, 0, "hot split click coordinates");
        if (args.length != 0 && args[0].equals("background")) background(view);
        else if (args.length != 0 && args[0].equals("pinch")) pinch();
        else {
            pinch();
            background(view);
        }
    }
}
