package com.badlogic.gdx.graphics;

public class Color {
    public static final Color WHITE = new Color(1, 1, 1, 1);
    public final float r, g, b, a;

    public Color(float r, float g, float b, float a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }
}
