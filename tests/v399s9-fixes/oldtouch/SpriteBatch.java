package com.badlogic.gdx.graphics.g2d;

import com.badlogic.gdx.graphics.Color;

/** 离线测试用的最小批绘制：不碰 GL，只吞下颜色设置。 */
public class SpriteBatch {
    public boolean isDrawing() { return true; }
    public float getPackedColor() { return 0f; }
    public void setPackedColor(float value) { }
    public void setColor(Color color) {}
}
