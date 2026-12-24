package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
final class UiLayout {
    static void text(SpriteBatch batch, String text, int x, int y, int w, int h, Color color, boolean center) {
        ScissorStack.events.add("text:" + ScissorStack.depth() + ":" + text);
    }
}
