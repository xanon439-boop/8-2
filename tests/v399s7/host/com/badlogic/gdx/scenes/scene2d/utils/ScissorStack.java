package com.badlogic.gdx.scenes.scene2d.utils;

import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayDeque;

/** 离线替身：记录裁剪矩形（GL 坐标，原点在左下角），由 SpiritHost.Canvas 换算成 Java2D 裁剪。 */
public class ScissorStack {
    public static final ArrayDeque<Rectangle> STACK = new ArrayDeque<Rectangle>();
    public static java.util.function.Consumer<Rectangle> listener;

    public static boolean pushGame(Rectangle rect) {
        if (rect.width <= 0 || rect.height <= 0) return false;
        STACK.push(new Rectangle(rect));
        if (listener != null) listener.accept(rect);
        return true;
    }

    public static Rectangle popScissors() {
        Rectangle old = STACK.pop();
        if (listener != null) listener.accept(STACK.peek());
        return old;
    }
}
