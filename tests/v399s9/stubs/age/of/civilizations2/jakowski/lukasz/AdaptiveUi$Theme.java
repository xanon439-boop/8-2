package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
final class AdaptiveUi$Theme {
    static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        ScissorStack.events.add("rect:" + x + ":" + y + ":" + w + ":" + h);
    }
}
