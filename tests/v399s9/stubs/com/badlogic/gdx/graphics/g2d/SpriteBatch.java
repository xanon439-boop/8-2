package com.badlogic.gdx.graphics.g2d;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
public final class SpriteBatch {
    private float packedColor = 0.25f;
    public boolean isDrawing() { return true; }
    public float getPackedColor() { return packedColor; }
    public void setPackedColor(float value) { packedColor = value; }
    public void setColor(Color color) { packedColor = 1f; }
    public void flush() {}
    public void draw(Texture texture, float x, float y, float w, float h,
                     int sx, int sy, int sw, int sh, boolean flipX, boolean flipY) {
        if (texture.disposals != 0) throw new AssertionError("draw after disposal");
        ScissorStack.events.add("texture:" + texture.path);
    }
}
