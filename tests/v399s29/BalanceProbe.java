package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionCombat.Force;
import age.of.civilizations2.jakowski.lukasz.DivisionMap.CombatBubble;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class BalanceProbe {
    static void equip(Division d) {
        d.equipment = Equipment.recipe(d.template, d.men);
        d.gear = d.equipmentMark = Equipment.total(d.equipment);
        d.stability = d.cap();
    }

    static Force reserve(int country, Division pattern, long id) {
        Division d = new Division();
        d.id = id;
        d.province = pattern.province;
        d.template = pattern.template.copy();
        d.men = pattern.men;
        d.moving = pattern.moving;
        equip(d);
        return new Force(country, d);
    }

    static int read(CombatBubble b) {
        double value = BattleAssessment.perspective(b, 1);
        assert value == (int) value && value >= 2 && value <= 98 : value;
        assert BattleAssessment.perspective(b, 2) == 100 - value;
        assert BattleAssessment.perspective(b, -1) == value;
        return (int) value;
    }

    static int score(CombatBubble b, List<Force> a, List<Force> d) {
        BubbleBalance399s29.record(b, a, d);
        return read(b);
    }

    public static void main(String[] args) throws Exception {
        BubbleProbe.setup();
        Division a = BubbleProbe.unit(1, 0), d = BubbleProbe.unit(2, 0);
        Order order = (Order) BubbleProbe.state(1).orders.get(0);
        equip(a);
        equip(d);
        Force left = new Force(1, a), right = new Force(2, d);
        left.order398u = order;
        List<Force> attack = Collections.singletonList(left), defense = Collections.singletonList(right);
        CombatBubble b = BubbleProbe.battles.get(10);
        int opening = score(b, attack, defense);
        assert opening < 50 : opening;
        b.days397k = 9;
        int week = score(b, attack, defense);
        b.days397k = 21;
        int stalled = score(b, attack, defense);
        assert stalled < week && week < opening;
        b.days397k = 3;
        d.stability = .12 * d.cap();
        int breaking = score(b, attack, defense);
        assert breaking > 50 && breaking < 98 : breaking;
        b.days397k = 21;
        assert score(b, attack, defense) == breaking;
        b.days397k = 3;
        a.stability = .08 * a.cap();
        assert score(b, attack, defense) < opening;
        equip(a);
        equip(d);
        a.province = 8;
        int river = score(b, attack, defense);
        assert river < opening;
        a.province = 7;
        d.entrenchment = 35;
        assert score(b, attack, defense) < opening;
        d.entrenchment = 0;
        d.men /= 2;
        assert score(b, attack, defense) > opening;
        d.men *= 2;

        // Even an overwhelmingly large force should lose its displayed
        // advantage if the enemy still holds at full strength weeks later.
        List<Force> mass = new ArrayList<>();
        for (int i = 0; i < 40; ++i) mass.add(reserve(1, a, 200 + i));
        int early = score(b, mass, defense);
        b.days397k = 6;
        int later = score(b, mass, defense);
        b.days397k = 30;
        int prolonged = score(b, mass, defense);
        assert early >= 95 && early > later && later > prolonged && prolonged < 80;
        d.stability = .12 * d.cap();
        assert score(b, mass, defense) > later;
        equip(d);
        b.days397k = 3;

        Force reinforcement = reserve(2, d, 103);
        List<Force> line = Arrays.asList(right, reinforcement);
        int reinforced = score(b, attack, line);
        assert reinforced < opening;
        assert score(b, attack, Arrays.asList(right, new Force(2, d))) == opening;
        reinforcement.d.withdrawFrom397l = 10;
        reinforcement.d.withdrawTo397l = 14;
        assert score(b, attack, line) == opening;
        assert reinforcement.d.withdrawTo397l == 14;
        reinforcement.d.withdrawTo397l = 0;

        // Last day's front collapses with a full-strength replacement in reserve.
        // The original 99 still goes into the order receipt and completed report.
        d.stability = 0;
        order.heldTurn397k = Rules397k.turn();
        DivisionMap.recordCombat(10, 1, 2, 99);
        b = BubbleProbe.battles.get(10);
        Daily398t.open(attack, line, 10, 18);
        try {
            Daily398t.Battle battle = (Daily398t.Battle) Daily398t.current.get();
            battle.days = 3;
            battle.frontA = attack;
            battle.frontD = defense;
            Rules397k.markBubble(10, Collections.singletonList(new DivisionCombat.Job(1, order)));
        } finally {
            Daily398t.close();
        }
        int replacement = read(b);
        assert replacement == opening && b.attackerPct == 99 && order.battlePct397m == 99;
        CFG.SPECTATOR_MODE = true;
        byte[] saved = BubbleProbe.save();
        for (int i = 0; i < 500; ++i) assert read(b) == replacement;
        assert Arrays.equals(saved, BubbleProbe.save());
        b.days397k = 0;
        assert BattleAssessment.perspective(b, 1) == 99;

        // Legacy equipment migration during the strength estimate is isolated.
        equip(d);
        BubbleProbe.equipment(true);
        b.days397k = 3;
        saved = BubbleProbe.save();
        int legacy = score(b, attack, defense);
        assert Arrays.equals(saved, BubbleProbe.save());
        Land397l.restoreBattles();
        b = BubbleProbe.battles.get(10);
        assert b.attackerPct == 63.6 && read(b) == legacy;

        // Missing legacy data must not make a combat or a reload fail.
        Force invalid = reserve(1, a, 110);
        invalid.d.template.line = null;
        assert score(b, Collections.singletonList(invalid), defense) == 64;

        // One order cancels while the other remains active. The cancelled
        // order still exists in the original bubble's list of jobs.
        CFG.SPECTATOR_MODE = false;
        Force extra = reserve(1, a, 104);
        Order second = new Order();
        second.id = 73;
        second.from = a.province;
        second.to = 10;
        second.battleDays397k = 3;
        second.divisions.add(extra.d.id);
        extra.order398u = second;
        BubbleProbe.state(1).orders.add(second);
        BubbleProbe.state(1).divisions.add(extra.d);
        b.ongoing397k = Arrays.asList(b.ongoing397k.get(0), new DivisionCombat.Job(1, second));
        int both = score(b, Arrays.asList(left, extra), defense);
        assert both > legacy;
        BubbleProbe.state(1).orders.remove(second);
        Rules397k.refreshAfterCancel(10);
        assert read(b) == legacy;
        // A depleted line without a retreat order is not withdrawing.
        d.stability = 0;
        BubbleBalance399s29.record(b, attack, defense);
        assert !BubbleBalance399s29.withdrawing(b);
        d.withdrawFrom397l = 10;
        d.withdrawTo397l = 14;
        Daily398t.open(attack, defense, 10, 18);
        try {
            Rules397k.markBubble(10, Collections.singletonList(new DivisionCombat.Job(1, order)));
        } finally {
            Daily398t.close();
        }
        assert BubbleBalance399s29.withdrawing(b);
        assert BubbleBalance399s29.attacker(b) == Math.round(b.attackerPct);
        // markBubble itself saves the native percentage on the order.
        assert order.battlePct397m == Math.round(b.attackerPct);
        saved = BubbleProbe.save();
        for (int i = 0; i < 500; ++i) assert BubbleBalance399s29.withdrawing(b);
        assert Arrays.equals(saved, BubbleProbe.save());

        // Any usable reserve, even below the march threshold, overrides
        // the label. Missing records or a different province cannot prove it.
        reinforcement.d.stability = .08 * reinforcement.d.cap();
        BubbleBalance399s29.record(b, attack, line);
        assert !BubbleBalance399s29.withdrawing(b);
        BubbleBalance399s29.record(b, attack, Arrays.asList(right, null));
        assert !BubbleBalance399s29.withdrawing(b);
        d.province = d.withdrawFrom397l = 11;
        BubbleBalance399s29.record(b, attack, defense);
        assert !BubbleBalance399s29.withdrawing(b);
        d.province = d.withdrawFrom397l = 10;
        double remaining = a.stability;
        a.stability = 0;
        BubbleBalance399s29.record(b, attack, defense);
        assert !BubbleBalance399s29.withdrawing(b);
        a.stability = remaining;

        CFG.SPECTATOR_MODE = true;
        Land397l.restoreBattles();
        b = BubbleProbe.battles.get(10);
        assert BubbleBalance399s29.withdrawing(b);
        assert d.withdrawFrom397l == 10 && d.withdrawTo397l == 14;
        Rules397k.refreshAfterCancel(10);
        assert BubbleBalance399s29.withdrawing(b);
        BubbleProbe.state(1).orders.clear();
        Rules397k.refreshAfterCancel(10);
        assert !BubbleBalance399s29.withdrawing(b);
        assert b.days397k == 0 && BubbleBalance399s29.attacker(b) == b.attackerPct;
        System.out.println("balance day3/9/21=" + opening + "/" + week + "/" + stalled
                + " mass3/6/30=" + early + "/" + later + "/" + prolonged
                + " river=" + river + " defender12%=" + breaking + " reserves=" + reinforced
                + " newLine=" + replacement + " restored=" + legacy + " withdrawal=true readOnly=true");
    }
}
