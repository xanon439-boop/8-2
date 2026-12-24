package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;

/** Run native battle records, perspective, art, registration and menu lifecycle.
 * The outer renderer and gesture recognizer are outside this host. */
public final class BubbleProbe {
    static BubbleBatch batch;
    static final Color tint = new Color(.19f, .73f, .52f, .44f);
    static final Map<Integer, DivisionMap.CombatBubble> battles = DivisionMap.COMBATS;
    static final DivisionModel.Order order = new DivisionModel.Order();
    static final DivisionCombat.Job job = new DivisionCombat.Job(1, order);

    static void ongoing() {
        DivisionMap.recordCombat(10, 1, 2, 63.6);
        DivisionMap.CombatBubble b = battles.get(10);
        b.days397k = 3;
        b.ongoing397k = Collections.singletonList(job);
        b.participants242 = new HashSet<Integer>(Arrays.asList(1, 2, 4, 5));
        b.defenders397o = new HashSet<Integer>(Arrays.asList(2, 5));
    }

    static void player(boolean patched, int country, String expected) {
        CFG.game.current = CFG.game.getCiv(country);
        UiLayout.labels.clear();
        DivisionMap.drawCombatBubbles(batch, 2f);
        if (patched) {
            ObserverBattle399s26.draw(batch);
            assert !ObserverBattle399s26.tap(540, 300);
        }
        if (expected == null) {
            assert UiLayout.labels.isEmpty() && CampaignOps.boxes.isEmpty();
        } else {
            assert UiLayout.labels.equals(Collections.singletonList(expected)) : UiLayout.labels;
            assert CampaignOps.boxes.size() == 1;
            assert Arrays.equals(CampaignOps.boxes.get(0), new int[]{524, 284, 557, 317, 10});
        }
    }

    static void draw(String... expected) {
        UiLayout.labels.clear();
        batch.setColor(tint);
        DivisionMap.drawCombatBubbles(batch, CFG.map.scale.value);
        ObserverBattle399s26.draw(batch);
        assert batch.getColor().equals(tint);
        assert UiLayout.labels.equals(Arrays.asList(expected)) : UiLayout.labels;
        assert CampaignOps.boxes.isEmpty();
        assert !ObserverBattle399s26.capture(1, 2, 3, 4);
    }

    static void miss(int x, int y) {
        assert !ObserverBattle399s26.tap(x, y) && OrderMenu.active == null : x + "," + y;
    }

    static String open(int x, int y) {
        Civilization before = CFG.game.current;
        DivisionMap.CombatBubble record = battles.get(10);
        assert ObserverBattle399s26.tap(x, y) : x + "," + y;
        OrderMenu menu = OrderMenu.active;
        assert menu.open && menu.visible && menu.back == null;
        assert !ObserverBattle399s26.tap(x, y);
        menu.actionClose();
        assert !menu.open && !menu.visible && OrderMenu.active == null && CFG.menuManager.view == 0;
        assert CFG.SPECTATOR_MODE && CFG.game.current == before;
        assert record == battles.get(10) && Game_Calendar.TURN_ID == 42;
        assert order.id == 72 && order.from == 7 && order.to == 10 && !order.combatSuspended;
        assert job.order == order && job.c == 1;
        return CampaignWindow.notices;
    }

    static void guards() {
        // Real Desk348.tap receives map coordinates. Stop at its province lookup.
        draw("64");
        OccMap340.occupied = true;
        miss(540, 300);
        draw();
        miss(540, 300);
        assert Desk348.tap(CFG.game, 270, 150) && CFG.game.hoverCalls == 1;
        OccMap340.occupied = false;
        miss(540, 300);
        assert !Desk348.tap(CFG.game, 270, 150) && CFG.game.hoverCalls == 1;
        draw("64");
        assert open(540, 300).contains("Town10");
        for (int block = 1; block <= 10; block++) {
            draw("64");
            CFG.menuManager.block = block;
            miss(540, 300);
            if (block <= 8) draw();
            CFG.menuManager.block = 0;
            if (block <= 8) miss(540, 300);
        }
        draw("64");
        CFG.map.pos.x++;
        miss(540, 300);
        CFG.map.pos.x--;
        CFG.map.pos.y++;
        miss(540, 300);
        CFG.map.pos.y--;
        CFG.map.scale.value = 1f;
        miss(540, 300);
        CFG.map.scale.value = .29f;
        draw();
        CFG.map.scale.value = 2f;
        miss(540, 300);
        SeaAreas.targeting = true;
        draw();
        SeaAreas.targeting = false;
        CFG.brushTool = true;
        draw();
        CFG.brushTool = false;
        FieldTouch.editor = new Object();
        draw();
        FieldTouch.editor = null;
        FieldTouch.sea = new SeaMap();
        draw();
        FieldTouch.sea = null;
        draw("64");
        batch.drawing = false;
        draw();
        batch.drawing = true;
        miss(540, 300);
        draw("64");
        Game game = CFG.game;
        CFG.game = new Game();
        miss(540, 300);
        draw();
        CFG.game = game;
        miss(540, 300);
    }

    static void observer() {
        // Scale 2. Native art offsets Town10 one third of the way to Town7.
        draw("64");
        miss(600, 300);
        miss(270, 150);
        miss(523, 300);
        miss(557, 300);
        miss(540, 283);
        miss(540, 317);
        String detail = open(524, 284);
        assert detail.equals(ObserverBattle399s26.detail(battles.get(10)));
        for (String line : Arrays.asList("陆战进行中", "Town10", "42", "3 天", "Civ1、Civ4", "Civ2、Civ5", "64%"))
            assert detail.contains(line) : detail;
        assert open(556, 316).equals(detail);
        CFG.game.current = CFG.game.getCiv(3);
        draw("64");
        assert open(540, 300).equals(detail);
        guards();

        draw("64");
        DivisionMap.recordCombat(10, 1, 2, 35);
        miss(540, 300);
        CampaignOps.reportGame = CFG.game;
        CampaignOps.reports.put(10, "摘要");
        CampaignOps.reportTurns.put(10, 41);
        draw("战报");
        miss(540, 300);
        assert !open(600, 300).contains("摘要");
        CampaignOps.reportTurns.put(10, 42);
        String report = open(600, 300);
        assert report.contains("陆战战报") && report.contains("35%") && report.contains("摘要");
        CampaignOps.reportGame = new Game();
        assert !open(600, 300).contains("摘要");
        Game_Calendar.TURN_ID = 43;
        draw("战报");
        Game_Calendar.TURN_ID = 44;
        miss(600, 300);
        draw();
        Game_Calendar.TURN_ID = 41;
        draw();
        assert battles.size() == 1;
        Game_Calendar.TURN_ID = 42;

        battles.clear();
        DivisionMap.recordCombat(12, 1, 2, 25);
        draw("战报");
        miss(600, 300);
        assert open(720, 300).contains("Town12");
        ongoing();
        UiLayout.failAt = 2;
        draw("64", "战报");
        miss(540, 300);
        miss(720, 300);
        UiLayout.failAt = 0;
        draw("64", "战报");
        assert open(540, 300).equals(detail);
        battles.clear();
        miss(540, 300);
        // Exercise growth past the initial 64 boxes, then a frame with none.
        CFG.map.scale.value = .5f;
        for (int i = 1; i <= 80; i++) DivisionMap.recordCombat(i, 1, 2, 55);
        draw(Collections.nCopies(80, "战报").toArray(new String[80]));
        assert open(1200, 75).contains("Town80");
        battles.clear();
        draw();
        CFG.map.scale.value = 2f;
        ongoing();
        miss(540, 300);
        draw("64");
        CFG.SPECTATOR_MODE = false;
        miss(540, 300);
        player(true, 2, "36");
    }

    public static void main(String[] args) throws Exception {
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object u = f.get(null);
        batch = (BubbleBatch)u.getClass().getMethod("allocateInstance", Class.class).invoke(u, BubbleBatch.class);
        batch.tint = new Color(tint);
        batch.drawing = true;
        order.id = 72;
        order.from = 7;
        order.to = 10;
        ongoing();
        boolean patched = args[0].equals("26");
        assert (BubbleProbe.class.getResource("ObserverBattle399s26.class") != null) == patched;
        player(patched, 1, "64");
        player(patched, 2, "36");
        player(patched, 3, null);
        CFG.SPECTATOR_MODE = true;
        CFG.game.current = null;
        if (patched) observer();
        else {
            DivisionMap.drawCombatBubbles(batch, 2f);
            assert UiLayout.labels.isEmpty() && CampaignOps.boxes.isEmpty();
        }
        System.out.println("s" + args[0] + " player and spectator battle markers passed");
    }
}
