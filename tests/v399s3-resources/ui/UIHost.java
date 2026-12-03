package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

final class Game_Calendar {
    static int currentTurn() { return 1; }
}

final class SeaMap {
    static String place(int province) { return "province " + province; }
}

final class Images {
    static int pix255_255_255;
}

record Image(Texture texture, int width, int height) {
    Texture getTexture() { return texture; }
    int getWidth() { return width; }
    int getHeight() { return height; }
}

final class ImageManager {
    static final String PIXEL = "<fallback>";
    static Path assets;
    private static final List<Image> images = new ArrayList<>(
            List.of(new Image(new Texture(PIXEL), 1, 1)));

    static int getImagesSize() { return images.size(); }
    static Image getImage(int index) { return images.get(index); }

    static int addImage(String relative) {
        try {
            var png = ImageIO.read(assets.resolve(relative).toFile());
            if (png == null) throw new IllegalArgumentException(relative);
            images.add(new Image(new Texture(relative), png.getWidth(), png.getHeight()));
            return images.size() - 1;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}

class MenuElement {
    int getPosX() { return 0; }
    int getPosY() { return 0; }
    int getWidth() { return 360; }
    int getHeight() { return 90; }
}

class Button_Transparent extends MenuElement {
    Button_Transparent(int x, int y, int width, int height, boolean visible) {}
}

class SliderMenu {
    final List<MenuElement> elements = new ArrayList<>();
    int getMenuElementsSize() { return elements.size(); }
    MenuElement getMenuElement(int index) { return elements.get(index); }
    int getPosX() { return 0; }
    int getPosY() { return 0; }
}

final class IndustryUi$StockCard {
    static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {}
}

final class UiLayout {
    static void text(SpriteBatch batch, String text, int x, int y, int width, int height,
                     Color color, boolean center) {
        batch.text.add(text);
    }
}
