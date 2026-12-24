package com.badlogic.gdx.graphics.g2d;

// Record the renderer's request without opening a GL context.
public class SpriteBatch {
    public int colors;
    public void setColor(float r,float g,float b,float a){
        if(r!=1 || g!=1 || b!=0 || a!=1)throw new AssertionError("active color");
        colors++;
    }
}
