package com.badlogic.gdx.graphics.g2d;
import com.badlogic.gdx.graphics.Color;
public class SpriteBatch {
    Color c=new Color(Color.WHITE);
    public boolean isDrawing(){return true;}
    public Color getColor(){return c;}
    public void setColor(Color v){c.set(v);}
}
