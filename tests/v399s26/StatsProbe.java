package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Numeric fixtures are independent of the DEX's stat tables. Each VM runs a single export. */
@SuppressWarnings("unchecked")
public final class StatsProbe {
    private static void near(String label, double actual, double expected) {
        if (!(Math.abs(actual - expected) < 1e-7))
            throw new AssertionError(label + " expected " + expected + " got " + actual);
    }

    private static DivisionModel.Template template(int... types) {
        DivisionModel.Template t = new DivisionModel.Template();
        t.name = "标准";
        t.id = 7;
        for (int i = 0; i < types.length; i++) TemplateSpecialties.setLine(t, i, types[i]);
        return t;
    }

    private static DivisionModel.Template support(int id) {
        DivisionModel.Template t = template(0);
        if (id == 5) TemplateSpecialties.setAntitank(t, true);
        else t.support[id] = true;
        return t;
    }

    private static DivisionModel.Template mix() {
        return template(0, 0, 2, 3, 4);
    }

    private static void profile(String name, DivisionModel.Division d, double hp, double soft, double hard,
                                double defense, double brk, double armor, double pen, double hardness) {
        ArmyStats399s26 p = new ArmyStats399s26();
        p.read(d);
        assert !p.legacy : name;
        near(name + " HP", p.hp, hp);
        near(name + " soft", p.soft, soft);
        near(name + " hard", p.hard, hard);
        near(name + " defense", p.defense, defense);
        near(name + " breakthrough", p.breakthrough, brk);
        near(name + " armor", p.armor, armor);
        near(name + " piercing", p.piercing, pen);
        near(name + " hardness", p.hardness, hardness);
    }

    private static void design(String name, DivisionModel.Template t, int men, double cap, double gain,
                               double hp, double soft, double hard, double defense, double brk,
                               double armor, double pen, double hardness, double attackAI, double defenseAI) {
        DivisionModel.Division d = DivisionTactics.full(t);
        profile(name, d, hp, soft, hard, defense, brk, armor, pen, hardness);
        assert d.men == men : name;
        near(name + " cap", d.cap(), cap);
        near(name + " template recovery", t.recovery(), gain * 4);
        assert cap > 40 : name;
        double[] stats = Designer398s.stats(t);
        near(name + " designer cap", stats[0], cap);
        near(name + " designer soft", stats[1], soft);
        near(name + " designer defense", stats[2], defense);
        near(name + " designer breakthrough", stats[3], brk);
        near(name + " designer hard", stats[6], hard);
        near(name + " designer piercing", stats[7], pen);
        // Nominal and equipped estimates agree at full readiness with full screening.
        // A second native specialist penalty or support multiplier breaks this equality.
        for (boolean attack : new boolean[] {true, false}) {
            double value = attack ? attackAI : defenseAI;
            near(name + " nominal", t.modifier(attack) * men, value);
            near(name + " equipped", Equipment.loadedPower(d, attack), value);
            near(name + " screened", d.power(attack, 1), value);
        }
    }

    private static void formations() {
        //                         men    cap   gain   HP    SA   HA   DEF   BRK  ARM   PEN   hardness  AI atk/def
        design("foot", template(0), 1000, 88, 4.5, 25, 3, .5, 20, 2, 0, 1, 0, 1050, 1550);
        design("horse", template(1), 1000, 284./3, 4.5, 25, 3, .5, 20, 2.4, 0, 1, 0, 1054, 1550);
        design("guns", template(2), 500, 46.16, 1.5, 1.6, 26, 2, 11, 10, 0, 5, 0, 2137.5, 825);
        design("motor", template(3), 1200, 88, 4.5, 27.5, 3, .5, 20, 7, 0, 1, .1, 1267, 1660);
        design("armor", template(4), 500, 51.293333333, 4.5, 2, 19, 14, 5, 41.4, 60, 61, .9, 2391.5, 525);
        design("mountain", template(5), 1000, 284./3, 6, 20, 3, .5, 20, 2.6, 0, 1, 0, 1056, 1550);
        design("marine", template(6), 1000, 284./3, 6, 20, 3, .5, 20, 2.6, 0, 1, 0, 1056, 1550);
        design("engineer", support(0), 1300, 224./3, 4.5, 27, 4.5, 1, 42, 5, 0, 1, 0, 1435.5, 2815);
        design("recon", support(1), 1500, 224./3, 4.5, 27, 3.3, .55, 30, 3, 0, 1, 0, 1497, 2325);
        design("artillery", support(2), 1300, 68, 3, 25.2, 16, 1.5, 25.5, 7, 0, 3.8, 0, 2160.5, 1990);
        design("hospital", support(3), 1500, 224./3, 4.5, 27, 3, .5, 20, 7, 0, .7, 0, 1517.5, 1825);
        design("logistics", support(4), 1500, 214./3, 4.5, 26, 3, .5, 20, 7, 0, .7, 0, 1517.5, 1825);
        design("AT", support(5), 1300, 68, 3, 25.2, 5.4, 10.5, 22.4, 2, 0, 36, 0, 1744.5, 1835);
        design("mixed", mix(), 4200, 220./3, 3.9, 81.1, 54, 17.5, 76, 62.4, 31.2, 32.68, .2, 7896, 6110);
        design("eight", template(0,0,0,0,0,0,0,0), 8000, 88, 4.5, 200, 24, 4, 160, 16, 0, 1, 0, 8400, 12400);
        // Supporting guns count in the armor and piercing means, never the hardness mean.
        DivisionModel.Template combined = template(0, 4);
        combined.support[2] = true;
        TemplateSpecialties.setAntitank(combined, true);
        design("armor + guns + AT", combined, 2100, 179./3, 3, 27.4, 37.4, 25.5, 32.9,
               48.4, 33, 42.1, .45, 5246.5, 2800);
        DivisionModel.Division d = DivisionTactics.full(mix());
        near("tactics piercing", d.piercing(), 32.68 / 60);
        near("tactics screened", d.breakthrough(1), 62.4 / 34.5);
        near("tactics exposed", d.breakthrough(0), 12.48 / 34.5);
        near("piercing limit", DivisionTactics.full(template(4)).piercing(), .9);
    }

    private static void depleted() {
        DivisionModel.Division d = DivisionTactics.full(mix());
        d.equipment[2] = 0;
        d.equipment[3] = 25;
        Equipment.commit(d);
        // Two infantry, artillery and half the tank strength. The truck shortage
        // removes only the motorized points. The HP denominator remains nominal.
        profile("depleted", d, 81.1, 41.5, 10, 53.5, 34.7, 15.6, 16.7, .09);
        near("depleted AI", Equipment.loadedPower(d, true), 5578.25);
        near("nominal after shortage", Designer398s.stats(d.template)[1], 54);
        d.men = 2100;
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        profile("half staffed", d, 81.1, 27, 8.75, 38, 31.2, 15.6, 16.34, .2);
        near("half staffing cap", d.cap(), 154./3);
        d = DivisionTactics.full(support(5));
        d.equipment[1] = 12;
        Equipment.commit(d);
        profile("half AT", d, 25.2, 4.2, 5.5, 21.2, 2, 0, 18.15, 0);
        d = DivisionTactics.full(support(0));
        d.equipment[4] = 0;
        Equipment.commit(d);
        profile("no tools", d, 27, 3, .5, 20, 2, 0, .7, 0);
    }

    private static void recover(DivisionModel.Template t, double gain) {
        DivisionModel.State state = DivisionRuntime.state(1);
        state.divisions.clear();
        DivisionModel.Division d = DivisionTactics.full(t);
        d.id = state.next();
        d.province = 10;
        d.supplies = 100;
        d.stability = 0;
        state.divisions.add(d);
        DivisionRuntime.World world = new DivisionRuntime.World(1);
        for (int turn = 1; turn <= 2; turn++) {
            Game_Calendar.TURN_ID++;
            DivisionModel.replenish(state, world);
            near("three days", d.stability, turn * gain);
            DivisionModel.replenish(state, world);
            near("same turn", d.stability, turn * gain);
        }
    }

    private static void orders() {
        DivisionModel.Division d = DivisionTactics.full(mix());
        d.stability = 39.999;
        assert !AttackReadiness.stable(d, 40);
        d.stability = 40;
        assert AttackReadiness.stable(d, 40);
        // Native low-cap allowance is 85% of cap for an all-artillery formation.
        d = DivisionTactics.full(template(2));
        d.stability = 39.23;
        assert !AttackReadiness.stable(d, 40);
        d.stability = 39.24;
        assert AttackReadiness.stable(d, 40);
        recover(mix(), 3.9);
        recover(template(2), 1.5);
        recover(template(5,6), 6);
        recover(support(2), 3);
    }

    private static class Panel extends DivisionUi.Panel {
        final DivisionModel.State state = new DivisionModel.State();
        final List<String> lines = new ArrayList<>();
        DivisionModel.State data() { return state; }
        void text(String line) { lines.add(line); }

        Panel(DivisionModel.Template current, DivisionModel.Template prior) {
            province = -1;
            w = 900;
            working = current;
            state.templates.add(prior);
            TemplateStatsUi.compare(this);
        }

        void row(String label, String before, String current, String difference) throws Exception {
            List<String> expected = Arrays.asList(label, before, current, difference);
            for (Object row : rows) {
                List<String> actual = new ArrayList<>();
                for (String key : new String[] {"label", "before", "current", "difference"}) {
                    Field field = row.getClass().getDeclaredField(key);
                    field.setAccessible(true);
                    actual.add((String) field.get(row));
                }
                if (!label.equals(actual.get(0))) continue;
                assert actual.equals(expected) : actual + " expected " + expected;
                return;
            }
            throw new AssertionError("missing " + label + " in " + lines);
        }
    }

    private static void display(boolean old, DivisionModel.Template legacy) throws Exception {
        Panel p = new Panel(mix(), template(0,0,0,0,0));
        p.row("战宽", "10", "11", "+1");
        p.row("满员人数", "5,000", "4,200", "−800");
        p.row("装甲占比", "0%", "12%", "+12点");
        p.row("装备总数", "500", "409", "−91");
        if (old) {
            p.row("进攻", "5,250", "7,960", "+2,710");
            p.row("穿甲", "15%", "22%", "+7点");
            p.row("突破防护", "0倍", "0.71倍", "+0.71倍");
            return;
        }
        assert p.lines.get(0).equals("满装硬攻 17.5 · 穿甲 32.7") : p.lines;
        assert p.lines.get(1).equals("装甲 31.2 · 硬度 20.0% · HP 81.1") : p.lines;
        assert p.lines.get(2).startsWith("满装行军") : p.lines;
        p.row("软攻", "15", "54", "+39");
        p.row("防御", "100", "76", "−24");
        p.row("组织度", "88", "73.3", "−14.7");
        p.row("穿甲", "1", "32.7", "+31.7");
        p.row("突破", "10", "62.4", "+52.4");
        p.row("每回合恢复", "4.5", "3.9", "−0.6");
        Panel converted = new Panel(mix(), legacy);
        assert converted.lines.contains("新编制 · 满员满装") : converted.lines;
    }

    private static void editor(DivisionModel.Template legacy) throws Exception {
        // Exercise the real apply and undo handlers, skipping the font-dependent redraw.
        DivisionUi.Panel panel = new DivisionUi.Panel() {
            void rebuild() {}
        };
        panel.working = legacy.copy();
        Designer398s.Session session = Designer398s.session(panel);
        session.baselineStats = Designer398s.stats(session.baseline);
        assert session.baselineStats[1] == 1000;
        Designer398s.apply(panel, 0, false, 0);
        assert session == Designer398s.session(panel);
        double[] now = Designer398s.stats(panel.working);
        assert ArmyStats399s26.editorTitle(session).equals("满装 · 当前");
        assert "3.0".equals(ArmyStats399s26.currentOnly(session, now, 1));
        assert "20.0".equals(ArmyStats399s26.currentOnly(session, now, 2));
        Designer398s.class.getDeclaredMethod("lambda$5", Designer398s.Session.class, DivisionUi.Panel.class)
                .invoke(null, session, panel);
        assert session == Designer398s.session(panel);
        assert panel.working.legacyMen == 1000 && session.baselineStats[1] == 1000;
        assert ArmyStats399s26.editorTitle(session).equals("满装 · 编辑前 → 当前");
        assert ArmyStats399s26.currentOnly(session, Designer398s.stats(panel.working), 1) == null;
        panel.working = template(0);
        session = Designer398s.session(panel);
        session.baselineStats = Designer398s.stats(session.baseline);
        Designer398s.apply(panel, 1, false, 0);
        now = Designer398s.stats(panel.working);
        assert now[1] == 6 && session.baselineStats[1] == 3;
        assert ArmyStats399s26.editorTitle(session).equals("满装 · 编辑前 → 当前");
        assert ArmyStats399s26.currentOnly(session, now, 1) == null;

        // Count-only specialties must not consume artillery slots or persist across edits.
        DivisionModel.Template oldRoles = template(2, 5, 0, 6, 0);
        oldRoles.battalionRoles208 = 0;
        near("old specialty order", Designer398s.stats(oldRoles)[3], 19.2);
        near("old specialty recovery", oldRoles.recovery(), 18);
        oldRoles.specialists201 = 0;
        near("cleared specialties", Designer398s.stats(oldRoles)[3], 18);
        near("cleared recovery", oldRoles.recovery(), 15.6);
    }

    public static void main(String[] args) throws Exception {
        boolean old = args[0].equals("25");
        Game game = CFG.game = new Game(100);
        DivisionRuntime.game = IndustryRules.indexedGame = SupplyNetwork.publishedGame = game;
        SupplyNetwork.published = new SupplyNetwork();
        Arrays.fill(Equipment.ensure(1).equipmentStock, 0, 5, 10000);
        DivisionModel.Template legacy = template();
        legacy.legacyMen = 1000;
        DivisionModel.Division d = DivisionTactics.full(legacy);
        near("legacy cap", d.cap(), 100);
        near("legacy recovery", legacy.recovery(), 50);
        near("legacy piercing", d.piercing(), .15);
        near("legacy breakthrough", d.breakthrough(1), 0);
        near("legacy power", d.power(true, 1), 1000);
        assert Arrays.equals(Designer398s.stats(legacy), new double[]{100,1000,1000,0,2,.02,1000,15});
        recover(legacy, 6);
        recover(template(0,0,0,0,0,0,0,0), 4.5);
        display(old, legacy);
        if (!old) {
            editor(legacy);
            formations();
            depleted();
            orders();
        }
        System.out.println(old ? "s25 legacy, infantry and original comparison passed"
                : "s26 7 battalions, 6 companies, mixed, depleted, legacy, AI, recovery and designer passed");
    }
}

// The actual comparison builds CellRows. Skip only the native font initialization.
class Button_Menu extends Button {
    Button_Menu(String label, int pad, int x, int y, int w, int h, boolean click) {}
}
