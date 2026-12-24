package com.badlogic.gdx.backends.android;

import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.utils.Pool;
import sun.misc.Unsafe;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;

public final class BackendFixture {
    public static DefaultAndroidInput newInput(InputProcessor processor) throws Exception {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        DefaultAndroidInput input = (DefaultAndroidInput) unsafe.allocateInstance(DefaultAndroidInput.class);
        input.realId = new int[20];
        Arrays.fill(input.realId, -1);
        input.touchX = new int[20];
        input.touchY = new int[20];
        input.deltaX = new int[20];
        input.deltaY = new int[20];
        input.button = new int[20];
        input.pressure = new float[20];
        input.touched = new boolean[20];
        input.touchEvents = new ArrayList<>();
        input.keyEvents = new ArrayList<>();
        input.usedTouchEvents = new Pool<DefaultAndroidInput.TouchEvent>() {
            @Override protected DefaultAndroidInput.TouchEvent newObject() {
                return new DefaultAndroidInput.TouchEvent();
            }
        };
        Field pressed = DefaultAndroidInput.class.getDeclaredField("justPressedButtons");
        pressed.setAccessible(true);
        pressed.set(input, new boolean[20]);
        input.setInputProcessor(processor);
        return input;
    }

    public static boolean allPointersReleased(DefaultAndroidInput input) {
        for (int i = 0; i < input.realId.length; i++) {
            if (input.realId[i] != -1 || input.touched[i]) return false;
        }
        return true;
    }

    public static int pending(DefaultAndroidInput input) {
        return input.touchEvents.size();
    }
}
