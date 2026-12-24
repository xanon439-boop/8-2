package com.badlogic.gdx.graphics.g2d;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import java.util.ArrayList;
import java.util.List;

public class SpriteBatch {
    private Color color = Color.WHITE;
    public final List<String> textures = new ArrayList<>();
    public final List<Color> provinceFills = new ArrayList<>();
    public final List<String> text = new ArrayList<>();

    public Color getColor() { return color; }
    public void setColor(Color color) { this.color = color; }
    public void setColor(float r, float g, float b, float a) { color = new Color(r, g, b, a); }
    public void draw(Texture texture, float x, float y, float w, float h,
                     int srcX, int srcY, int srcW, int srcH, boolean flipX, boolean flipY) {
        textures.add(texture.path());
    }
}
