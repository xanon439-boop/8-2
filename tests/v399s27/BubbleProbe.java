package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

public final class BubbleProbe {
    static final Map<Integer, DivisionMap.CombatBubble> battles = DivisionMap.COMBATS;
    static final Color tint = new Color(.19f, .73f, .52f, .44f);
    static BubbleBatch batch;
    static Map_TouchManager touch;
    static boolean patched;

    static DivisionModel.State state(int country) {
        return CFG.game.getCiv(country).civGameData.divisionState;
    }

    static void setup() throws Exception {
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object u = f.get(null);
        batch = (BubbleBatch)u.getClass().getMethod("allocateInstance", Class.class).invoke(u, BubbleBatch.class);
        touch = (Map_TouchManager)u.getClass().getMethod("allocateInstance", Class.class).invoke(u, Map_TouchManager.class);
        batch.tint = new Color(tint);
        batch.drawing = true;
        DivisionRuntime.game = CFG.game;
        for (int i = 1; i <= 3; i++) {
            DivisionModel.State s = new DivisionModel.State();
            CFG.game.getCiv(i).civGameData.divisionState = s;
            if (i == 3) continue;
            DivisionModel.Division d = new DivisionModel.Division();
            d.id = 100 + i;
            d.name = "Unit" + d.id;
            d.template = DivisionModel.standard("Inf", 0, 6);
            d.men = 6000;
            d.province = i == 1 ? 7 : 10;
            d.moving = i == 1;
            s.divisions.add(d);
        }
        DivisionModel.Order order = new DivisionModel.Order();
        order.id = 72;
        order.from = 7;
        order.to = 10;
        order.battleDays397k = 3;
        order.divisions.add(101L);
        state(1).orders.add(order);
        DivisionMap.recordCombat(10, 1, 2, 63.6);
        DivisionMap.CombatBubble b = battles.get(10);
        b.days397k = 3;
        b.ongoing397k = Collections.singletonList(new DivisionCombat.Job(1, order));
    }

    static void draw(String... expected) {
        UiLayout.labels.clear();
        batch.setColor(tint);
        DivisionMap.drawCombatBubbles(batch, CFG.map.scale.value);
        ObserverBattle399s26.draw(batch);
        assert UiLayout.labels.equals(Arrays.asList(expected)) : UiLayout.labels;
        if (CFG.SPECTATOR_MODE) {
            assert batch.getColor().equals(tint);
            assert CampaignOps.boxes.isEmpty();
        }
    }

    static void release(int x, int y, boolean consumed) {
        DivisionTouch.handledMapTap = false;
        try {
            java.lang.reflect.Method m = Map_TouchManager.class.getDeclaredMethod(
                    "actionUp_setActiveProvinceID", int.class, int.class);
            m.setAccessible(true);
            m.invoke(touch, x, y);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        assert DivisionTouch.handledMapTap == consumed;
    }

    static void tap(int x, int y) {
        if (CFG.SPECTATOR_MODE) release(x, y, true);
        else assert Markers397r.tap(x, y);
        assert CFG.menuManager.view == 1;
        assert !ObserverBattle399s26.tap(x, y);
    }

    // Called from the host as the actual window constructor enters SliderMenu.
    static void verifyRoute(boolean live) {
        if (!patched && CFG.SPECTATOR_MODE) return;
        StringBuilder route = new StringBuilder();
        for (StackTraceElement f : Thread.currentThread().getStackTrace()) {
            String name = f.getClassName();
            route.append(name.substring(name.lastIndexOf('.') + 1)).append('.').append(f.getMethodName()).append(' ');
        }
        String tail = "Markers397r$Target.open " + (CFG.SPECTATOR_MODE ?
                "BattleViewer399s27.open ObserverBattle399s26.tap " : "Markers397r.tap ");
        String head = live ? "CombatPanel397q.open BattleDesk397p.show BattleDesk397p.open " : "OrderMenu.show ";
        assert route.toString().contains(head + tail) : route;
    }

    static void closed() {
        assert OrderMenu.active == null && CombatPanel397q.active == null && CFG.menuManager.view == 0;
    }

    static DivisionModel.Division unit(int country, int i) {
        return (DivisionModel.Division)state(country).divisions.get(i);
    }

    static void live(int x, int y) throws IOException {
        byte[] before = CFG.SPECTATOR_MODE ? save() : null;
        tap(x, y);
        CombatPanel397q panel = CombatPanel397q.active;
        assert OrderMenu.active == null && panel != null && panel.visible;
        BattleDesk397p desk = panel.battle;
        assert desk.valid() && desk.bubble == battles.get(10) && desk.cell == 10;
        assert desk.attack.size() == 1 && desk.defense.size() == state(2).divisions.size();
        if (CFG.SPECTATOR_MODE) assert Arrays.equals(before, save()) : "opening changed saved units";
        int buttons = 0, close = -1;
        for (int i = 0; i < panel.getMenuElementsSize(); i++) {
            if (panel.getMenuElement(i).getClickable()) { buttons++; close = i; }
        }
        assert panel.getMenuElementsSize() >= 8;
        if (CFG.SPECTATOR_MODE) {
            assert desk.country == -1 && desk.orders.isEmpty() && desk.guards.isEmpty() && desk.exits.isEmpty();
            assert buttons == 1;
            UiLayout.labels.clear();
            for (Object row : panel.rows) ((CombatPanel397q.Tile)row).paint.draw(batch, 0, 0, 320, 48);
            assert Arrays.equals(before, save()) : "painting changed saved units";
            assert UiLayout.labels.contains("Town10 · 陆战") && UiLayout.labels.contains("进攻方优势 64%");
            for (int c = 1; c <= 2; c++) {
                for (int i = 0; i < state(c).divisions.size(); i++) {
                    DivisionModel.Division original = unit(c, i);
                    DivisionCombat.Force force = (DivisionCombat.Force)(c == 1 ? desk.attack : desk.defense).get(i);
                    DivisionModel.Division view = force.d;
                    assert force.c == c && view.id == original.id && view.name.equals(original.name);
                    assert view != original && view.template != original.template;
                    assert original.equipment == null || view.equipment != original.equipment;
                    assert view.men == original.men && view.province == original.province;
                    assert Arrays.equals(view.template.line, original.template.line);
                    assert Collections.frequency(UiLayout.labels, original.name) == 1 : UiLayout.labels;
                }
            }
            panel.actionElement(close);
        } else {
            assert ((DivisionCombat.Force)desk.attack.get(0)).d == unit(1, 0);
            assert ((DivisionCombat.Force)desk.defense.get(0)).d == unit(2, 0);
            assert desk.country == CFG.game.current.id;
            if (desk.country == 1) assert desk.orders.equals(Collections.singletonList(72L));
            else assert desk.guards.equals(Collections.singletonList(102L));
            assert buttons == (desk.country == 1 ? 3 : 2);
            assert panel.rows.size() == (desk.country == 1 ? 14 : 13);
            panel.onBackPressed();
        }
        if (CFG.SPECTATOR_MODE) assert Arrays.equals(before, save()) : "closing changed saved units";
        assert !panel.visible;
        closed();
    }

    static String report() {
        tap(600, 300);
        OrderMenu menu = OrderMenu.active;
        assert CombatPanel397q.active == null && menu != null && menu.open && menu.visible && menu.back == null;
        assert menu.getMenuElementsSize() == 1;
        assert ((EventEditorUi.Row)menu.getMenuElement(0)).label.equals("关闭");
        menu.actionElement(0);
        assert !menu.open && !menu.visible;
        closed();
        return CampaignWindow.notices;
    }

    static void miss(int x, int y) {
        assert !ObserverBattle399s26.tap(x, y);
        closed();
    }

    static void guards() throws ReflectiveOperationException {
        draw("64");
        miss(523, 300);
        miss(557, 300);
        miss(540, 283);
        miss(540, 317);
        miss(270, 150);
        Field suppress = MapPinch385.class.getDeclaredField("suppressTap");
        suppress.setAccessible(true);
        suppress.setBoolean(null, true);
        release(540, 300, false);
        MapPinch385.clear();
        CFG.map.scale.scaling = true;
        release(540, 300, false);
        CFG.map.scale.scaling = false;
        Tilt381.screenX = Tilt381.downX + 20;
        release(540, 300, false);
        Tilt381.screenX = Tilt381.downX;
        closed();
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
        draw("64");
        Game game = CFG.game;
        CFG.game = new Game();
        miss(540, 300);
        draw();
        CFG.game = game;
        miss(540, 300);
    }

    static byte[] save() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            for (int i = 1; i < CFG.game.getCivsSize(); i++) out.writeObject(state(i));
        }
        return bytes.toByteArray();
    }

    static void reload() throws Exception {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(save()))) {
            CFG.game = new Game();
            DivisionRuntime.game = CFG.game;
            for (int i = 1; i < CFG.game.getCivsSize(); i++) {
                CFG.game.getCiv(i).civGameData.divisionState = (DivisionModel.State)in.readObject();
            }
        }
        Land397l.restoreBattles();
        assert battles.get(10).days397k == 3;
        assert ((DivisionCombat.Job)battles.get(10).ongoing397k.get(0)).order == state(1).orders.get(0);
        miss(540, 300);
        draw("64");
    }

    static void equipment(boolean legacy) {
        for (int c = 1; c <= 2; c++) {
            for (Object item : state(c).divisions) {
                DivisionModel.Division d = (DivisionModel.Division)item;
                d.armorScale229 = !legacy;
                d.gear = 300;
                d.equipmentMark = legacy ? 0 : 120;
                d.equipment = legacy ? null : new double[]{80, 20, 10, 0, 10, 0};
            }
        }
    }

    static void wideBattle() throws IOException {
        // 21 defenders at width 18 exceed width 210. The spectator preview must
        // not call the combat scorer, which can initialize national research.
        for (int i = 0; i < 20; i++) {
            DivisionModel.Division d = new DivisionModel.Division();
            d.id = 103 + i;
            d.name = "Unit" + d.id;
            d.template = unit(2, 0).template;
            d.men = 6000;
            d.province = 10;
            state(2).divisions.add(d);
        }
        equipment(false);
        live(540, 300);
        assert UiLayout.labels.contains("预计参战师  11") && UiLayout.labels.contains("战斗预备队  10");

        // A saved line takes precedence over estimates. Choose the last defender
        // so a fresh allocation or a lost identity mapping cannot pass.
        Roster397r roster = Roster397r.capture(
                Collections.singletonList(new DivisionCombat.Force(1, unit(1, 0))),
                Collections.singletonList(new DivisionCombat.Force(2, unit(2, 20))), 36);
        Roster397r.attach(10, roster);
        live(540, 300);
        assert Collections.frequency(UiLayout.labels, "参战师  1") == 2;
        int reserves = UiLayout.labels.indexOf("战斗预备队  20");
        assert UiLayout.labels.indexOf("Unit122") < reserves && reserves < UiLayout.labels.indexOf("Unit102");
        assert Roster397r.saved.get(battles.get(10)) == roster;
        assert roster.attack.contains(unit(1, 0)) && roster.defense.contains(unit(2, 20));
    }

    static void spectator(String playerReport) throws Exception {
        CFG.SPECTATOR_MODE = true;
        CFG.game.current = null;
        CampaignOps.boxes.clear();
        Land397l.restoreBattles();
        guards();
        draw("64");
        reload();
        if (!patched) {
            tap(540, 300);
            assert CombatPanel397q.active == null && CampaignWindow.notices.contains("陆战进行中");
            OrderMenu.active.onBackPressed();
            closed();
            return;
        }
        // Detect any implicit ensureLists repair of legacy, unrelated fields.
        state(1).templates = null;
        state(2).recruits = null;
        equipment(true);
        byte[] before = save();
        DivisionMap.CombatBubble record = battles.get(10);
        live(524, 284);
        assert CFG.game.current == null;
        Civilization current = CFG.game.getCiv(2);
        CFG.game.current = current;
        live(556, 316);
        assert CFG.SPECTATOR_MODE && CFG.game.current == current && Game_Calendar.TURN_ID == 42;
        assert battles.get(10) == record && Arrays.equals(before, save());

        DivisionModel.Order order = (DivisionModel.Order)state(1).orders.get(0);
        order.battleDays397k = 0;
        miss(540, 300);
        order.battleDays397k = 3;
        state(1).orders.clear();
        miss(540, 300);
        DivisionModel.Order replacement = new DivisionModel.Order();
        replacement.id = order.id;
        replacement.battleDays397k = 3;
        replacement.to = order.to;
        state(1).orders.add(replacement);
        miss(540, 300);
        state(1).orders.set(0, order);
        live(540, 300);
        wideBattle();
        before = save();
        DivisionMap.recordCombat(10, 1, 2, 35);
        miss(540, 300);
        draw("战报");
        CampaignOps.reportGame = CFG.game;
        CampaignOps.reports.put(10, "摘要");
        CampaignOps.reportTurns.put(10, 41);
        assert report().equals(playerReport);
        CampaignOps.reportTurns.put(10, 42);
        assert report().equals(playerReport + "\n摘要");
        CampaignOps.reportGame = new Game();
        assert report().equals(playerReport);
        assert CFG.game.current == current && Arrays.equals(before, save());
        Game_Calendar.TURN_ID = 43;
        draw("战报");
        Game_Calendar.TURN_ID = 44;
        miss(600, 300);
        draw();
        Game_Calendar.TURN_ID = 41;
        draw();
        Game_Calendar.TURN_ID = 42;
        draw("战报");
        CFG.SPECTATOR_MODE = false;
        miss(600, 300);
    }

    public static void main(String[] args) throws Exception {
        patched = args[0].equals("27");
        setup();
        for (int c = 1; c <= 2; c++) {
            CFG.game.current = CFG.game.getCiv(c);
            draw(c == 1 ? "64" : "36");
            assert CampaignOps.boxes.size() == 1;
            assert Arrays.equals(CampaignOps.boxes.get(0), new int[]{524, 284, 557, 317, 10});
            miss(540, 300);
            live(540, 300);
            FrontlineRules.fog = true;
            assert !Markers397r.tap(540, 300) && !BattleDesk397p.isActive(10);
            // The defender has no independent planned attack markers.
            if (c == 2) draw();
            FrontlineRules.fog = false;
        }
        CFG.game.current = CFG.game.getCiv(3);
        draw();
        assert !BattleDesk397p.isActive(10);
        CFG.game.current = CFG.game.getCiv(2);
        DivisionMap.recordCombat(10, 1, 2, 35);
        draw("战报");
        String playerReport = report();
        assert playerReport.equals("Town10 · 战报\n第 42 回合 · 进攻方优势 35%") : playerReport;
        FrontlineRules.fog = true;
        assert !Markers397r.tap(600, 300);
        spectator(playerReport);
        System.out.println("s" + args[0] + " player and spectator battle windows passed");
    }
}
