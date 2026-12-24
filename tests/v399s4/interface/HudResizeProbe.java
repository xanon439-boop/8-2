package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.utils.viewport.Viewport;
import java.lang.reflect.Proxy;
public final class HudResizeProbe {
    public static void main(String[] args) {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(), new Class<?>[]{Application.class}, (obj,m,v) -> m.getName().equals("getType") ? Application.ApplicationType.Android : null);
        Gdx.input = (Input) Proxy.newProxyInstance(Input.class.getClassLoader(), new Class<?>[]{Input.class}, (obj,m,v) -> null);
        Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(com.badlogic.gdx.Files.class.getClassLoader(), new Class<?>[]{com.badlogic.gdx.Files.class}, (obj,m,v) -> m.getReturnType() == com.badlogic.gdx.files.FileHandle.class ? new com.badlogic.gdx.files.FileHandle(String.valueOf(v[0])) : null);
        Gdx.graphics = (com.badlogic.gdx.Graphics) Proxy.newProxyInstance(com.badlogic.gdx.Graphics.class.getClassLoader(), new Class<?>[]{com.badlogic.gdx.Graphics.class}, (obj,m,v) -> null);
        CFG.GAME_WIDTH=960;
        CFG.GAME_HEIGHT=480;
        AoCGame.viewport = new Viewport() {
            @Override public void update(int w,int h,boolean centerCamera) { setScreenBounds(0,0,w,h); }
            @Override public void apply(boolean centerCamera) {}
        };
        AoCGame game = new AoCGame(null);
        game.resize(1200,600);
        if (!MenuSurface.begin(0,900,450)) throw new AssertionError("begin rejected");
        System.out.printf("before resize active=%s press=(%.0f,%.0f)%n",MenuSurface.active(0),MenuSurface.dragX(900),MenuSurface.dragY(450));
        game.resize(1200,600);
        if (!MenuSurface.active(0)) throw new AssertionError("same-size resize discarded the press");
        game.resize(960,480);
        System.out.printf("after resize active=%s old=(%.0f,%.0f), current=(%.0f,%.0f)%n",MenuSurface.active(0),MenuSurface.dragX(900),MenuSurface.dragY(450),MenuSurface.x(900),MenuSurface.y(450));
        if (MenuSurface.active(0)) throw new AssertionError("stale pointer survived resize");
        MenuSurface.end(0);
        if (!MenuSurface.begin(0,900,450)) throw new AssertionError("fresh begin rejected");
        System.out.printf("fresh press=(%.0f,%.0f)%n",MenuSurface.dragX(900),MenuSurface.dragY(450));
        MenuSurface.resize(AoCGame.viewport,1000,550,20,30,40,50);
        if (MenuSurface.active(0) || MenuSurface.begin(1,19,100) || MenuSurface.begin(1,960,100)
                || MenuSurface.begin(1,100,29) || MenuSurface.begin(1,100,500)) throw new AssertionError("unsafe edge accepted");
        if (!MenuSurface.begin(1,20,30) || MenuSurface.dragX(20)!=0 || MenuSurface.dragY(30)!=0) throw new AssertionError("safe area origin");
        MenuSurface.clearGesture();
        if (MenuSurface.active(1)) throw new AssertionError("system cancel left a capture");
    }
}
