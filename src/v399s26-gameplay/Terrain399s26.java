package age.of.civilizations2.jakowski.lukasz;

import java.util.List;
import java.util.Locale;

/** Unscaled terrain defaults and one repeatable reserve check per combat day. */
public final class Terrain399s26 {
    private Terrain399s26() {}

    private static final double DAILY_CHANCE = 1.0 - StrictMath.pow(0.98, 24);

    // CombatWidth resolves editor overrides first and applies the map scale afterwards.
    public static int defaultTerrain(String name) {
        if (name == null) return 70;
        String key = name.toLowerCase(Locale.ROOT);
        if (key.contains("urban") || key.contains("city") || key.contains("cities")
                || key.contains("城")) return 80;
        if (key.contains("hill") || key.contains("丘")) return 70;
        if (key.contains("mountain") || key.contains("alpine") || key.contains("山")
                || key.contains("swamp") || key.contains("marsh") || key.contains("沼")) return 50;
        if (key.contains("forest") || key.contains("jungle") || key.contains("林")) return 60;
        return 70;
    }

    // SplitMix64 finalizer. Use the entire long ID even on very old saves.
    private static long mix(long x) {
        x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
        x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
        return x ^ (x >>> 31);
    }

    static boolean roll(int turn, int cell, int day, boolean attack, int civ, long id) {
        long battle = ((long) turn << 32) | (cell & 0xffffffffL);
        long side = ((long) civ << 32) | (day * 2L + (attack ? 1 : 0));
        long bits = mix(mix(mix(battle) ^ side) ^ id);
        return (bits >>> 11) * 0x1.0p-53 < DAILY_CHANCE;
    }

    private static boolean hasFront(List front) {
        for (int i = 0; front != null && i < front.size(); i++) {
            DivisionCombat$Force f = (DivisionCombat$Force) front.get(i);
            if (f != null && f.d != null && Daily398t.ready(f)) return true;
        }
        return false;
    }

    // Called only after fillFront has checked both reserve switches, readiness,
    // width, stability and the local supply cap. Opening deployment is separate.
    public static boolean reinforce(List front, List all, DivisionCombat$Force f) {
        Daily398t$Battle b = (Daily398t$Battle) Daily398t.current.get();
        if (b == null || b.atk == null || b.atk.landing) return true;
        boolean attack = front == b.frontA && all == b.allA;
        if (!attack && (front != b.frontD || all != b.allD)) return true;
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.landEnabled || !LandingCombat.land(b.cell)) return true;
        if (!hasFront(b.frontA) || !hasFront(b.frontD)) return true;
        // Daily398t increments days only after filling both sides.
        return roll(Game_Calendar.TURN_ID, b.cell, b.days + 1, attack, f.c, f.d.id);
    }
}
