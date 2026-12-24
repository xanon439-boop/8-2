package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;

class CFG {
    static AoCMap map = new AoCMap();
    static Game game;
    static MenuManager menuManager = new MenuManager();
    static void setRender_3(boolean render) {}
    static int PADDING = 8;
    static int TEXT_HEIGHT = 24;
}
class AoCMap {}
class MenuManager {
    public boolean getInGameView() { return true; }
}
class ShellSkin327 {
    static Color row(Color color) { return color; }
    static Color alt(Color color) { return color; }
    static Color gold(Color color) { return color; }
    static Color panel(Color color) { return color; }
    static Color edge(Color color) { return color; }
    static Color active(Color color) { return color; }
    static Color muted(Color color) { return color; }
    static Color text(Color color) { return color; }
}
class Tilt381 {
    static void resetFraction() {}
}
class Army378 {
    static int pressed;
    static boolean pinch() { return false; }
    static boolean up(int x, int y, int pointer) { return Army378Input.up(x, y, pointer); }
}
class Army379 {
    static int highlights;
    static void highlight(int surface, long target) {
        if (surface != 0 || target != 0) throw new AssertionError("Unexpected new highlight");
        highlights++;
    }
    static void submit(int surface, long target, Army378Ops.Selection selection, DivisionModel.State state) {
        throw new AssertionError("Cancelled gesture submitted a command");
    }
}
class Touch {
    static int reset;
    int one, two, x1, y1;
    static void resetAllModes() { reset++; }
    public void actionMove(int x, int y, int pointer) { one++; }
    public void actionMove(int ax, int ay, int bx, int by) { two++; x1 = bx; y1 = by; }
}
public class TouchCancelRegression {
    static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
    static void put(Class<?> type, String name, Object value) throws Exception {
        field(type, name).set(null, value);
    }
    static Object get(Class<?> type, String name) throws Exception {
        return field(type, name).get(null);
    }
    static Object token(Class<?> type, String name) throws Exception {
        Field unsafe = field(sun.misc.Unsafe.class, "theUnsafe");
        return ((sun.misc.Unsafe) unsafe.get(null)).allocateInstance(field(type, name).getType());
    }
    static void primary(int x, int y) {
        MapPinch385.down(x, y, 0, 0);
        MapPinch385.mapDown();
    }

    public static void main(String[] args) throws Exception {
        boolean baseline = args.length > 0 && args[0].equals("baseline");
        Touch touch = new Touch();
        primary(200, 150);
        MapPinch385.down(590, 240, 1, 0);
        check(MapPinch385.route(touch, 210, 155, 0), "initial actual pinch dispatcher");
        check(touch.two == 1 && touch.x1 == 590 && touch.y1 == 240, "initial two pointer");

        if (baseline) {
            Gesture379a.systemCancel();
            primary(210, 160);
            MapPinch385.route(touch, 215, 165, 0);
            check(touch.one == 0 && touch.two == 2 && touch.x1 == 590 && touch.y1 == 240,
                    "baseline stale second contact reproduction");
            System.out.println("BASELINE: cancellation leaves the previous pointer at (590, 240)");
            return;
        }

        var initialSelection = (Set<?>) get(FieldTouch.class, "units");
        @SuppressWarnings("unchecked")
        var selection = (Set<Long>) initialSelection;
        selection.add(23L);
        var committedPlans = (Map<?,?>) get(Command376.class, "plans");

        put(Gesture379a.class, "pointers", 1);
        put(Gesture379a.class, "selection", token(Gesture379a.class, "selection"));
        put(Army378Input.class, "pointers", 1);
        Army378.pressed = 4;
        var dock = token(Command376.class, "pressed");
        put(Command376.class, "pressed", dock);
        put(Command376.class, "drawn", dock);
        put(Pick368.class, "pressed", true);
        put(MapOrder398a.class, "selected", Set.of(23L));
        put(MapOrder398a.class, "target", 42);
        put(Dept397y.class, "held", token(Dept397y.class, "held"));
        put(Dept397y.class, "swallowed", 3);
        put(Dept397y.class, "pressed", 8);
        put(FieldTouch.class, "pinch", true);
        put(FieldTouch.class, "swallowed", true);
        put(SeaAreas.class, "pressed", 9);
        List<Integer> priorDraft = List.of(100, 101);
        put(ArmyDesk.class, "held", -2);
        put(ArmyDesk.class, "draft", List.of(100, 102, 103));
        put(ArmyDesk.class, "before", priorDraft);
        put(ArmyDesk.class, "previousFoe", 12);
        put(ArmyDesk.class, "continuing", true);
        put(Army382.class, "tracking", true);
        put(Army382.class, "pressed", new Object());
        put(Ui394.class, "pressedItem", token(Ui394.class, "pressedItem"));
        put(DivisionStackPopup.class, "pressedPanel", true);

        CFG.map = new AoCMap();
        CFG.menuManager = new MenuManager();
        Gesture379a.systemCancel();
        check((int) get(Gesture379a.class, "pointers") == 0 && get(Gesture379a.class, "selection") == null
            && Army379.highlights == 1, "army command capture and highlight");
        check((int) get(Army378Input.class, "pointers") == 0 && Army378.pressed == -1, "army picker capture");
        check(get(Command376.class, "pressed") == null && !(boolean) get(Pick368.class, "pressed"),
            "command dock and country picker capture");
        check(get(Command376.class, "plans") == committedPlans, "existing command plans identity");
        check(get(MapOrder398a.class, "selected") == null && (int) get(MapOrder398a.class, "target") == -1,
            "map command preview");
        check(get(Dept397y.class, "held") == null && (int) get(Dept397y.class, "swallowed") == 0
            && (int) get(Dept397y.class, "pressed") == -1, "department capture");
        check(get(ArmyDesk.class, "draft") == priorDraft && (int) get(ArmyDesk.class, "foe") == 12
            && (boolean) get(ArmyDesk.class, "resumeStroke"), "discard partial stroke and preserve its old draft");
        check(get(FieldTouch.class, "units") == initialSelection && selection.equals(Set.of(23L)),
            "preserve selected unit");
        check(!(boolean) get(FieldTouch.class, "pinch") && !(boolean) get(FieldTouch.class, "swallowed")
            && (int) get(SeaAreas.class, "pressed") == 0, "map and sea capture reset");
        check(!(boolean) get(Army382.class, "tracking") && get(Army382.class, "pressed") == null
            && get(Ui394.class, "pressedItem") == null && !(boolean) get(DivisionStackPopup.class, "pressedPanel"),
            "undo, unread item, and stack panel capture");
        check(Touch.reset == 1, "native menu/map reset dispatch after switching context");
        check(!Gesture379a.up(210, 155, 0), "late gesture UP is inert");
        check(!Ui394.up(210, 155, 0), "late notification or undo UP is inert");
        check(!Command376.up(210, 155, 0), "late command dock UP is inert");
        MapOrder398a.finish(12);
        check(!DivisionStackPopup.release(0), "late stack panel UP is inert");
        System.out.println("PASS: command/department/map and panel capture cancelled across context change");

        primary(210, 160);
        check(MapPinch385.route(touch, 215, 165, 0), "single pointer recovered");
        check(touch.one == 1 && touch.two == 1, "new single pointer uses pan branch");
        MapPinch385.up(215, 165, 0, 0);
        primary(230, 180);
        MapPinch385.down(650, 280, 1, 0);
        check(MapPinch385.route(touch, 240, 185, 0), "second pinch recovered");
        check(touch.one == 1 && touch.two == 2 && touch.x1 == 650 && touch.y1 == 280,
            "second pinch reads the new second pointer");
        System.out.println("PASS: next finger pans and next double touch uses new coordinates");

        CFG.map = null;
        CFG.menuManager = null;
        Gesture379a.systemCancel();
        check((int) get(MapPinch385.class, "contacts") == 0 && Touch.reset == 1, "no native contexts");
        System.out.println("PASS: cancel clears contacts with no map or menu");
    }
}
