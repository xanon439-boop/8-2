package com.badlogic.gdx.scenes.scene2d.utils;
import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
public final class ScissorStack {
    public static final List<String> events = new ArrayList<>();
    private static final Deque<Rectangle> stack = new ArrayDeque<>();
    public static int depth() { return stack.size(); }
    public static boolean pushScissors(Rectangle rect) {
        stack.push(rect);
        events.add("push");
        return true;
    }
    public static Rectangle popScissors() {
        Rectangle rect = stack.pop();
        events.add("pop");
        return rect;
    }
}
