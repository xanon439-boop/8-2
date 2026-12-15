package age.of.civilizations2.jakowski.lukasz;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.WeakHashMap;

/** Additional equipment wear after both sides have taken today's losses. */
public final class CombatWear399s20 {
    private CombatWear399s20() {}

    // A Battle is created in Daily398t.open and has at most three consecutive days.
    // No turn or unit identifiers survive a reload, rollback or second battle.
    private static final WeakHashMap<Daily398t$Battle, CombatWear399s20> battles = new WeakHashMap<>();
    private final IdentityHashMap<DivisionModel$Division, Double> lastGear = new IdentityHashMap<>();
    private int day;

    private static CombatWear399s20 state(Daily398t$Battle battle) {
        if (battle == null || battle.atk == null || battle.atk.landing || battle.days <= 0) return null;
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.landEnabled || !LandingCombat.land(battle.cell)) return null;
        synchronized (battles) {
            CombatWear399s20 state = battles.get(battle);
            if (state == null) {
                state = new CombatWear399s20();
                battles.put(battle, state);
            }
            return state;
        }
    }

    // Preserve the personnel entry and its log time. Equipment is settled after wear.
    public static void casualties(int civ, DivisionCombat$Force f) {
        Daily398t$Battle battle = (Daily398t$Battle) Daily398t.current.get();
        CombatWear399s20 state = state(battle);
        if (state == null) {
            CommanderLedger399s15.recordLandCasualties(civ, f);
            return;
        }
        if (!state.lastGear.containsKey(f.d)) state.lastGear.put(f.d, f.initialGear);
        CommanderLedger399s15.recordLandCasualties(civ, -1, f.lost, 0.0, false);
    }

    private void equipmentLoss(DivisionCombat$Force f) {
        DivisionModel$Division d = f.d;
        Double before = lastGear.get(d);
        if (before == null) return;
        lastGear.put(d, d.gear);
        if (before <= d.gear || d.template == null) return;
        // Same heavy equipment share as CommanderLedger399s15, applied to today's delta.
        double share = Math.min(1.0, Math.max(0.0, d.template.armorShare() + d.template.share(2)));
        if (share > 0.0) {
            CommanderLedger399s15.recordLandCasualties(f.c, -1, 0, (before - d.gear) * share, true);
        }
    }

    public static void wear(Daily398t$Battle battle, List<DivisionCombat$Force> attackers,
                            List<DivisionCombat$Force> defenders) {
        if (attackers.isEmpty() || defenders.isEmpty()) return;
        CombatWear399s20 state = state(battle);
        if (state == null || state.day >= battle.days) return;
        state.day = battle.days;
        IdentityHashMap<DivisionModel$Division, Boolean> seen =
                new IdentityHashMap<>(attackers.size() + defenders.size());
        state.apply(attackers, true, seen);
        state.apply(defenders, false, seen);
    }

    private void apply(List<DivisionCombat$Force> front, boolean attack,
                       IdentityHashMap<DivisionModel$Division, Boolean> seen) {
        for (int i = 0; i < front.size(); i++) {
            DivisionCombat$Force f = front.get(i);
            if (seen.put(f.d, Boolean.TRUE) != null) continue;
            if (f.d.men > 0) reduce(f, attack);
            equipmentLoss(f);
        }
    }

    private static void reduce(DivisionCombat$Force f, boolean attack) {
        DivisionModel$Division d = f.d;
        // Force.lost is still today's value. Daily398t sums it after this hook.
        double lost = Math.max(0, f.lost);
        double ratio = lost / (d.men + lost);
        double rate = attack ? Math.min(0.050, 0.022 + 1.15 * ratio)
                             : Math.min(0.024, 0.0075 + 0.60 * ratio);
        Equipment.sync(d);
        // Slot 5 has its own supply accounting.
        for (int slot = 0; slot < Equipment.SUPPLY; slot++) {
            if (d.equipment[slot] > 0.0) d.equipment[slot] *= 1.0 - rate;
        }
        Equipment.commit(d);
        // Only shrink known lots. Let the native legacy path initialize missing lots.
        double[] lots = d.rifles350;
        if (lots != null && lots.length == 5 && RifleLots.total(lots) > d.equipment[0]) {
            RifleLots.fit(lots, d.equipment[0], 0);
        }
        d.stability = Math.min(d.stability, d.cap());
    }
}
