package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.Collections;

/** The marker, the same native window and its reinforcement report must agree. */
public final class StatusProbe {
    static boolean inReport;

    static void replay(int country, boolean retreat) throws Exception {
        CFG.SPECTATOR_MODE = country == -1;
        CampaignOps.boxes.clear();
        CFG.game.current = CFG.game.getCiv(country == -1 ? 1 : country);
        DivisionMap.CombatBubble b = BubbleProbe.battles.get(10);
        DivisionModel.Division a = BubbleProbe.unit(1, 0), d = BubbleProbe.unit(2, 0);
        BalanceProbe.equip(a);
        BalanceProbe.equip(d);
        if (retreat) {
            d.withdrawFrom397l = 10;
            d.withdrawTo397l = 14;
            d.stability = 0;
        }
        byte[] before = BubbleProbe.save();
        BubbleBalance399s29.record(b, Collections.singletonList(new DivisionCombat.Force(1, a)),
                Collections.singletonList(new DivisionCombat.Force(2, d)));
        assert BubbleBalance399s29.withdrawing(b) == retreat;
        String score = String.valueOf(Math.round(BattleAssessment.perspective(b, country)));
        String title = retreat ? "守方撤退中" : (country == 2 ? "防守方态势 " : "进攻方态势 ") + score;
        if (!retreat) assert !score.equals("64") && !score.equals("36");
        BubbleProbe.draw(retreat ? "守退" : score);
        BubbleProbe.tap(540, 300);
        CombatPanel397q panel = CombatPanel397q.active;
        assert panel != null;
        UiLayout.labels.clear();
        for (Object row : panel.rows) ((CombatPanel397q.Tile)row).drawButtonBG(BubbleProbe.batch, 0, 0, false);
        assert UiLayout.labels.contains(title) : UiLayout.labels;
        panel.onBackPressed();
        BubbleProbe.closed();
        if (!CFG.SPECTATOR_MODE) {
            inReport = true;
            try {
                CampaignOps.battle(10);
            } finally {
                inReport = false;
            }
            assert CampaignWindow.notices.contains("第 42 回合 · " + title) : CampaignWindow.notices;
            OrderMenu.active.actionClose();
        } else assert Arrays.equals(before, BubbleProbe.save());
    }

    public static void main(String[] args) throws Exception {
        BubbleProbe.patched = true;
        BubbleProbe.setup();
        for (boolean retreat : new boolean[]{false, true}) {
            for (int country : new int[]{1, 2, -1}) replay(country, retreat);
        }
        DivisionMap.CombatBubble b = BubbleProbe.battles.get(10);
        b.days397k = 0;
        assert BattleCard399s29.report(b, "记录").equals("记录");
        System.out.println("map, live panel and report agree for both sides and observer, including withdrawal");
    }
}
