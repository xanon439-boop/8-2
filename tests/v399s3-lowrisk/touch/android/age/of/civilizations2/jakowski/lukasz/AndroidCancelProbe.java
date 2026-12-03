package age.of.civilizations2.jakowski.lukasz;

import android.view.MotionEvent;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.backends.android.AndroidTouchHandler;
import com.badlogic.gdx.backends.android.BackendFixture;
import com.badlogic.gdx.backends.android.DefaultAndroidInput;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class CFG {
    public static AoCMap map = new AoCMap();
    public static MenuManager menuManager = new MenuManager();
    public static int PADDING = 4;
    public static int TEXT_HEIGHT = 10;
    public static void setRender_3(boolean render) {}
}

class AoCMap {}

class MenuManager {
    public boolean getInGameView() { return true; }
}

class Touch {
    int one;
    int two;
    int otherX;
    int otherY;
    static int resets;

    public void actionMove(int x, int y, int pointer) { one++; }
    public void actionMove(int x0, int y0, int x1, int y1) {
        two++;
        otherX = x1;
        otherY = y1;
    }
    public static final void resetAllModes() { resets++; }
}

public final class AndroidCancelProbe {
    static final int DOWN = 0;
    static final int UP = 1;
    static final int MOVE = 2;
    static final int CANCEL = 3;
    static final int POINTER_DOWN = 5 | (1 << 8);
    static final int POINTER_UP = 6 | (1 << 8);
    static final AndroidTouchHandler handler = new AndroidTouchHandler();

    static final class RecordingInput extends InputAdapter {
        final List<String> events = new ArrayList<>();
        final Touch map = new Touch();
        int orders;

        @Override public boolean touchDown(int x, int y, int pointer, int button) {
            events.add("down" + pointer);
            MapPinch385.down(x, y, pointer, button);
            if (pointer == 0) MapPinch385.mapDown();
            return true;
        }

        @Override public boolean touchDragged(int x, int y, int pointer) {
            events.add("move" + pointer);
            MapPinch385.route(map, x, y, pointer);
            return true;
        }

        @Override public boolean touchUp(int x, int y, int pointer, int button) {
            events.add("up" + pointer);
            MapPinch385.up(x, y, pointer, button);
            if (pointer == 0 && x == 900) orders++;
            return true;
        }

        @Override public boolean touchCancelled(int x, int y, int pointer, int button) {
            events.add("cancel" + pointer);
            return true;
        }
    }

    static void send(DefaultAndroidInput input, int action, int... x) {
        int[] ids = new int[x.length];
        float[] xx = new float[x.length];
        float[] yy = new float[x.length];
        for (int i = 0; i < x.length; i++) {
            ids[i] = 6 + 2 * i;
            xx[i] = x[i];
            yy[i] = 100 + i * 100;
        }
        handler.onTouch(new MotionEvent(action, ids, xx, yy), input);
    }

    static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        boolean expectBaseline = args.length > 0 && args[0].equals("baseline");
        boolean expectFullCaptureClear = args.length > 0 && args[0].equals("full");
        Graphics graphics = (Graphics) Proxy.newProxyInstance(Graphics.class.getClassLoader(),
                new Class<?>[] {Graphics.class}, (self, method, values) -> null);
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[] {Application.class}, (self, method, values) -> method.getName().equals("getGraphics") ? graphics : null);

        RecordingInput recording = new RecordingInput();
        DefaultAndroidInput input = BackendFixture.newInput(recording);
        Gdx.input = input;

        send(input, DOWN, 200);
        send(input, POINTER_DOWN, 200, 590);
        input.processEvents();
        require(recording.events.equals(List.of("down0", "down1")), "ordinary initial DOWN dispatch " + recording.events);
        require(field(MapPinch385.class, "contacts").getInt(null) == 3, "expected both contacts active");

        Field pendingOrder = field(MapOrder398a.class, "selected");
        pendingOrder.set(null, new LinkedHashSet<>());
        Field pointerCapture = field(Dept397y.class, "swallowed");
        pointerCapture.setInt(null, 3);
        Field fieldTracking = field(FieldTouch.class, "tracking");
        fieldTracking.setBoolean(null, true);
        Field confirmedSelection = field(FieldTouch.class, "pickedGroups");
        @SuppressWarnings("unchecked")
        Set<Object> actualSelection = (Set<Object>) confirmedSelection.get(null);
        actualSelection.add(23);
        Field draft = field(ArmyDesk.class, "draft");
        Field before = field(ArmyDesk.class, "before");
        Field holding = field(ArmyDesk.class, "held");
        List<Integer> savedDraft = new ArrayList<>(List.of(5, 7));
        List<Integer> preview = new ArrayList<>(List.of(5, 7, 9));
        draft.set(null, preview);
        before.set(null, savedDraft);
        holding.setInt(null, -2);

        Field commandCapture = field(Command376.class, "pressed");
        Field objectAllocator = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        objectAllocator.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) objectAllocator.get(null);
        commandCapture.set(null, unsafe.allocateInstance(commandCapture.getType()));
        Field pickerCapture = field(Pick368.class, "pressed");
        pickerCapture.setBoolean(null, true);
        Field feedPress = field(Ui394.class, "pressedItem");
        feedPress.set(null, unsafe.allocateInstance(feedPress.getType()));
        Field undoPress = field(Army382.class, "pressed");
        undoPress.set(null, new Object());
        Field undoTracking = field(Army382.class, "tracking");
        undoTracking.setBoolean(null, true);
        Field stackPress = field(DivisionStackPopup.class, "pressedPanel");
        stackPress.setBoolean(null, true);

        send(input, CANCEL, 200, 590);
        require(BackendFixture.pending(input) == 1, "Android must enqueue exactly one CANCEL");
        require(BackendFixture.allPointersReleased(input), "native CANCEL must immediately release all pointers");
        send(input, UP, 900);
        require(BackendFixture.pending(input) == 1, "late UP should not be enqueued");
        input.processEvents();
        require(BackendFixture.pending(input) == 0, "events must be recycled");
        require(recording.orders == 0 && recording.events.stream().noneMatch(event -> event.startsWith("up")),
                "CANCEL must never replay action-confirming UP");
        if (expectBaseline) {
            require(field(MapPinch385.class, "contacts").getInt(null) == 3, "baseline fixture no longer reproduces");
        } else {
            require(Touch.resets == 1, "game cleanup did not run exactly once for the CANCEL");
            require(field(MapPinch385.class, "contacts").getInt(null) == 0, "map pinch was left active");
            require(pendingOrder.get(null) == null, "pending order preview was left active");
            require(pointerCapture.getInt(null) == 0, "department pointer capture was left active");
            require(!fieldTracking.getBoolean(null), "map selection tracking was left active");
            require(actualSelection.contains(23), "actual confirmed selection was removed");
            require(commandCapture.get(null) == null && !pickerCapture.getBoolean(null), "command capture was left active");
            require(!Command376.up(900, 100, 0), "real command release consumed the canceled gesture");
            if (expectFullCaptureClear) {
                require(feedPress.get(null) == null, "feed press was left active");
                require(undoPress.get(null) == null && !undoTracking.getBoolean(null), "undo capture was left active");
                require(!stackPress.getBoolean(null), "stack popup capture was left active");
            }
            require(draft.get(null) == savedDraft && holding.getInt(null) == 0,
                    "unfinished stroke was not rolled back without touching confirmed draft");
        }

        send(input, DOWN, 210);
        send(input, MOVE, 215);
        input.processEvents();
        if (expectBaseline) {
            require(recording.map.one == 0 && recording.map.two == 1 && recording.map.otherX == 590,
                    "baseline stale second contact expected");
            System.out.println("Baseline: exact Android CANCEL path leaves second pointer at " + recording.map.otherX + "," + recording.map.otherY);
            return;
        }
        require(recording.map.one == 1 && recording.map.two == 0, "fresh single contact move should pan");
        send(input, UP, 900);
        input.processEvents();
        require(recording.orders == 1 && recording.events.get(recording.events.size() - 1).equals("up0"),
                "normal UP must reach command target once");
        require(BackendFixture.allPointersReleased(input), "normal UP did not release pointer");
        send(input, DOWN, 220);
        send(input, POINTER_DOWN, 220, 420);
        send(input, MOVE, 225, 430);
        input.processEvents();
        require(recording.map.two == 2 && recording.map.otherX == 430 && recording.map.otherY == 200,
                "new two pointer action failed to pinch using current coordinates");
        send(input, POINTER_UP, 225, 430);
        send(input, UP, 225);
        input.processEvents();
        require(recording.events.subList(recording.events.size() - 2, recording.events.size()).equals(List.of("up1", "up0")),
                "normal two-pointer UP dispatch was lost");
        require(recording.orders == 1, "two-finger normal release issued an unexpected order");

        // A new native DOWN may already be queued when the render thread drains the CANCEL.
        int movesBefore = recording.map.one;
        int pinchesBefore = recording.map.two;
        send(input, DOWN, 230);
        send(input, POINTER_DOWN, 230, 460);
        send(input, CANCEL, 230, 460);
        send(input, DOWN, 240);
        send(input, MOVE, 245);
        input.processEvents();
        require(Touch.resets == 2 && recording.map.one == movesBefore + 1 && recording.map.two == pinchesBefore,
                "same-frame new down did not preserve FIFO cancellation/dispatch");
        send(input, UP, 245);
        input.processEvents();

        // Repeat without an InputProcessor to cover the other CANCEL queue-drain branch.
        input.setInputProcessor(null);
        MapPinch385.down(210, 100, 0, 0);
        send(input, CANCEL, 210);
        input.processEvents();
        require(Touch.resets == 3 && field(MapPinch385.class, "contacts").getInt(null) == 0,
                "no-processor branch skipped or repeated game cancel");
        System.out.println("Candidate: one CANCEL, no replayed UP/order, preserved selection and prior draft, fresh single-finger pan and two-finger pinch, normal UP once, same-frame FIFO, null processor also clears.");
    }
}
