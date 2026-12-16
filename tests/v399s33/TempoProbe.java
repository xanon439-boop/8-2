package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.State;
import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.MapProbe.*;

/** Issue the same legal orders to both engines. Never adjust settled organization. */
public final class TempoProbe {
    private static void lane(int version, int n, int garrison, int start) {
        reset();
        candidate = true;
        OffensiveGuard399s27.reset();
        TurnRecovery.resetSession();
        path(40, 10, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36);
        List<Division> attackers = new ArrayList<>(), defenders = new ArrayList<>();
        for (int i = 0; i < n; ++i) attackers.add(unit(10));
        for (int i = 0; i < garrison; ++i) {
            Division d = unit(20);
            d.stability = start;
            d.lastCombat = Game_Calendar.TURN_ID;
            defenders.add(d);
        }
        State s = DivisionRuntime.state(1);
        int total = 0, retreats = 0, zero = 0, longest = 0, streak = 0, samples = 0;
        double org = 0;
        for (int t = 1; t <= 12; ++t) {
            int front = total == 0 ? 10 : 19 + total;
            int next = 20 + total;
            List<Long> ids = new ArrayList<>();
            for (Division d : attackers) {
                if (d.province == front && d.men > 0 && !d.moving && d.stability > d.cap() * .2)
                    ids.add(d.id);
            }
            if (!ids.isEmpty() && s.orders.isEmpty()) {
                try {
                    DivisionModel.order(s, ids, next, new DivisionRuntime.World(1));
                } catch (IllegalArgumentException blocked) {
                    String reason = blocked.getMessage();
                    if (!reason.contains("装备不足") && !reason.contains("正在重整")) throw blocked;
                }
            }
            ++Game_Calendar.TURN_ID;
            for (int c = 1; c <= 2; c++) DivisionRuntime.maintainCountry(c);
            hits.clear();
            battles.clear();
            DivisionCombat.advance();
            assert Daily398t.current.get() == null && !TurnRecovery.deferredCombat();
            if (CFG.game.getProvince(next).getCivID() == 1) {
                ++total;
                longest = Math.max(longest, ++streak);
            } else streak = 0;
            for (Division d : defenders) {
                if (d.men <= 0) continue;
                ++samples;
                if (d.retreatTurn == Game_Calendar.TURN_ID) ++retreats;
                if (d.stability < 1e-5) ++zero;
                assert d.stability >= 0 && d.stability <= d.cap() + 1e-6;
                org += d.stability;
            }
        }
        assert samples > 0;
        System.out.printf(Locale.ROOT, "s%d,%d,%d,%d,%d,%d,%d,%d,%d,%.2f%n", version, start,
                n, garrison, total, longest, retreats, zero, samples, org / samples);
    }

    public static void main(String[] args) {
        System.out.println("version,initialOrg,attack,defense,captured,longest,retreats,zero,samples,avgOrg");
        for (int start : new int[]{0, 10, 60})
            for (int n : new int[]{1, 3, 6, 12})
                for (int garrison : new int[]{1, 3, 6, 12, 36})
                    lane(Integer.parseInt(args[0]), n, garrison, start);
    }
}
