package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

// The test runs native game logic without creating OpenGL texture objects.
class UnionFlagsToGenerate_Manager {
    protected List<Integer> lCivs_FlagsToLoad = new ArrayList<>();
    protected List<UnionFlagsToGenerate> lFlags = new ArrayList<>();
    protected List<Image> lFlags_H = new ArrayList<>();
    protected List<Image> lFlags_Small = new ArrayList<>();

    protected final void addFlagToLoad(int country) {}
    protected final void generateFlags(SpriteBatch batch) {}
    protected final void loadImages() {}
}
