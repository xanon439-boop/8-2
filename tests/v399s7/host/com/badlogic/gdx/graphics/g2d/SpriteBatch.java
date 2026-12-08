package com.badlogic.gdx.graphics.g2d;

/** 离线替身：只提供 flush()（无 GL）。 */
public class SpriteBatch {
    public int flushes;

    public void flush() {
        flushes++;
    }
}
