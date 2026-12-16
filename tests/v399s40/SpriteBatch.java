package com.badlogic.gdx.graphics.g2d;
import com.badlogic.gdx.graphics.Texture;
public class SpriteBatch {
    public float[] points;
    public void draw(Texture t,float[] v,int offset,int count){
        assert offset==0 && count==20;
        points=v.clone();
    }
}
