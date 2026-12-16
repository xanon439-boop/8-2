package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * OpeningCampaignProbe's two-axis attack with withdrawal maintenance and a quiet rear.
 * The player_host map provides supply and neutral modifiers, with no manpower or production.
 * Let the exported AI attack until occupation. Sample enemy-target eligibility without
 * ordering a counterattack. The defender never receives a scripted loss or retreat.
 */
public final class RecoveryCampaign {
    private static int resolve(DivisionModel.State attacker, int turn) {
        List<DivisionCombat.Job> jobs = new ArrayList<>();
        for (DivisionModel.Order o : DivisionModel.due(attacker, turn)) {
            assert o.to == 20;
            jobs.add(new DivisionCombat.Job(1, o));
        }
        if (!jobs.isEmpty()) DivisionCombat.resolve(jobs, 20);
        return jobs.size();
    }

    public static void main(String[] args) {
        boolean old = "24".equals(args[0]);
        Game g = CFG.game = new Game();
        CFG.SPECTATOR_MODE = g.player = false;
        Game_Calendar.TURN_ID = 45;
        DivisionRuntime.game = IndustryRules.indexedGame = SupplyNetwork.publishedGame = g;
        SupplyNetwork.published = new SupplyNetwork();
        DivisionModel.State a = DivisionRuntime.state(1);
        DivisionModel.State b = DivisionRuntime.state(2);
        g.cells.put(10, new Province(1, 20, 11, 40));
        g.cells.put(11, new Province(1, 20, 10, 40));
        g.cells.put(40, new Province(1, 10, 11));
        g.cells.put(20, new Province(2, 10, 11, 21));
        g.cells.put(21, new Province(2, 20));
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        for (int c = 1; c <= 2; c++) Arrays.fill(Equipment.ensure(c).equipmentStock, 0, 5, 10000);
        for (int i = 0; i < 2; i++) PlayerOrderProbe.add(10 + i, 10, false);
        DivisionModel.Division d = PlayerOrderProbe.add(20, 10, false);
        int broke = 0, rear = 0, occupied = 0, fit = 0, eligible = 0, full = 0;
        double minLoss = Double.POSITIVE_INFINITY, maxGain = 0;
        System.out.println("version,turn,due,owner20,location,pending,before,afterBattle,afterRefill,"
                + "cap,weight,eligibleVsEnemy,men,gear,trench");
        for (int turn = 45; turn <= 75; turn++) {
            Game_Calendar.TURN_ID = turn;
            double before = d.stability;
            int due = resolve(a, turn);
            double fought = d.stability;
            Land397l.maintain(1, a);
            Land397l.maintain(2, b);
            DivisionModel.replenish(a, new DivisionRuntime.World(1));
            DivisionModel.replenish(b, new DivisionRuntime.World(2));
            assert DivisionModel.find(b, d.id) == d && d.men > 0;
            if (turn >= 46 && turn <= 50) {
                assert due == 2 && d.lastCombat == turn && fought == d.stability;
                minLoss = Math.min(minLoss, before - fought);
            }
            if (turn == 52) assert Math.abs(d.stability - fought - (old ? 9 : 4.5)) < 1e-7;
            if (turn == 53) assert due == 2 && before - fought > (old ? 9 : 4.5);
            if (broke == 0 && fought == 0) {
                assert due == 2 && d.lastCombat == turn && Land397l.pending(d);
                assert d.withdrawDue397l == turn + 2 && d.withdrawTo397l == 22;
                broke = turn;
            }
            boolean enemy = g.getProvince(20).owner == 1;
            if (enemy && occupied == 0) occupied = turn;
            if (d.province == 21 && rear == 0) {
                assert !Land397l.pending(d) && d.retreatTurn == turn && turn == broke + 2;
                rear = turn;
            }
            boolean selectable = enemy && d.province == 21 && DivisionRuntime.eligible(2, 21, 20).contains(d);
            if (rear != 0) {
                maxGain = Math.max(maxGain, d.stability - fought);
                assert d.province == 21 && d.stability >= fought && d.stability <= d.cap();
                if (fit == 0 && Land397l.fit(d)) fit = turn;
                if (eligible == 0 && selectable) eligible = turn;
                if (full == 0 && d.stability == d.cap()) full = turn;
            }
            System.out.printf(Locale.ROOT, "%s,%d,%d,%d,%d,%b,%.3f,%.3f,%.3f,%.3f,%d,%b,%d,%.3f,%.2f%n",
                    args[0], turn, due, g.getProvince(20).owner, d.province, Land397l.pending(d),
                    before, fought, d.stability, d.cap(), BattleAssessment.weight(d), selectable,
                    d.men, d.gear, d.entrenchment);
            if (!enemy) AiFront399s19.prepareAttack(1, a.divisions);
        }
        assert broke == 54 && rear == 56 && occupied == (old ? 57 : 56);
        assert fit == (old ? 56 : 58) && eligible == (old ? 57 : 64) && full == (old ? 61 : 74);
        assert minLoss > 9 && (old ? maxGain == 25 && minLoss < maxGain
                                  : maxGain == 4.5 && minLoss > maxGain);
        System.out.printf(Locale.ROOT, "s%s broke=%d rear=%d occupied=%d fit=%d eligibleVsEnemy=%d "
                        + "full=%d minLossT46to50=%.3f maxRearGain=%.3f%n",
                args[0], broke, rear, occupied, fit, eligible, full, minLoss, maxGain);
    }
}
