package com.badlogic.gdx.graphics.g2d;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;

public class SpriteBatch {
    private final Color color = new Color(1, 1, 1, 1);
    public Texture texture;
    public int cellX;
    public int cellY;

    public Color getColor() { return color; }
    public void setColor(float r, float g, float b, float a) { color.set(r, g, b, a); }
    public void flush() {}

    public void draw(Texture texture, float x, float y, float w, float h,
                     int srcX, int srcY, int srcW, int srcH, boolean flipX, boolean flipY) {
        this.texture = texture;
        cellX = srcX;
        cellY = srcY;
    }
}
