package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import age.of.civilizations2.jakowski.lukasz.DivisionCombat.Force;

// Fixture inputs to CombatWidth. No terrain resolution or scaling in the host.
class TerrainTypesManager {
    String getName(int id) { assert id == 7; return "城市"; }
}

class Terrain_GameData3 {
    int frontlineCombatWidth;
    String getName() { return "丘陵"; }
}

public final class TerrainProbe {
    static boolean supplied = true;
    static boolean candidate;

    static Force force(int cell, long id) {
        Force f = new Force(CFG.game.getProvince(cell).owner, ThreeDayCampaign.add(cell, 10, 0, 0, 0));
        f.d.id = id;
        return f;
    }

    static void widths(int old, int updated, String... names) {
        for (String name : names)
            assert CombatWidth.defaultTerrain(name) == (candidate ? updated : old) : name;
    }

    static void terrain() {
        widths(80, 70, null, "", "Unknown", "Plains", "平原", "Desert", "沙漠");
        widths(60, 70, "HILLS", "丘陵");
        widths(60, 80, "Urban", "City", "城市");
        widths(80, 80, "Cities");
        widths(50, 50, "Mountains", "Alpine", "山地", "Swamp", "Marsh", "沼泽");
        widths(60, 60, "Forest", "Jungle", "森林", "丛林");
        assert WarfareNavalConfig399s14.terrainWidthMultiplier == 3f;
        assert CombatWidth.terrain(20) == (candidate ? 210 : 240);
        TerrainTypesManager manager = CFG.terrainTypesManager = new TerrainTypesManager();
        assert CombatWidth.terrain(20) == (candidate ? 240 : 180);
        Terrain_GameData3 data = new Terrain_GameData3();
        for (int width : new int[]{0, -1, 501, 1, 500, 51}) {
            data.frontlineCombatWidth = width;
            CombatWidth.loaded(manager, data, 7);
            int raw = width > 0 && width <= 500 ? width : (candidate ? 70 : 60);
            assert CombatWidth.terrain(20) == 3 * raw : width;
        }
        WarfareNavalConfig399s14.terrainWidthMultiplier = 1.5f;
        assert CombatWidth.terrain(20) == 77;
        List<Force> forces = new ArrayList<Force>();
        forces.add(force(10, 10));
        forces.add(force(10, 11));
        assert CombatWidth.battleWidth(forces, 20) == 77;
        forces.add(force(11, 12));
        assert CombatWidth.battleWidth(forces, 20) == 116;
        forces.add(force(40, 13));
        assert CombatWidth.battleWidth(forces, 20) == 154;
        WarfareNavalConfig399s14.terrainWidthMultiplier = 3;
        CombatWidth.resetTerrain(manager);
        assert CombatWidth.terrain(20) == (candidate ? 240 : 180);
    }

    static List fill(Daily398t.Battle b, boolean attack) {
        return BreakthroughCombat399s12.fillFront(attack ? b.frontA : b.frontD,
                attack ? b.allA : b.allD, b.width);
    }

    static void rolls(Daily398t.Battle b, boolean attack) {
        Force reserve = (attack ? b.allA : b.allD).get(1);
        int samples = 20000, any = 0;
        int[] counts = new int[3];
        for (int i = 0; i < samples; i++) {
            reserve.d.id = 100L + i;
            int mask = 0;
            for (b.days = 0; b.days < 3; b.days++) {
                boolean joined = fill(b, attack).contains(reserve);
                assert fill(b, attack).contains(reserve) == joined;
                if (joined) {
                    mask |= 1 << b.days;
                    counts[b.days]++;
                }
            }
            if (mask != 0) any++;
            if (i == 0) assert mask == (candidate ? (attack ? 5 : 6) : 7);
            if (i == 1) assert mask == (candidate ? (attack ? 6 : 5) : 7);
        }
        for (int n : counts)
            assert candidate ? Math.abs(n / (double) samples - (1 - Math.pow(.98, 24))) < .015
                             : n == samples;
        assert candidate ? Math.abs(any / (double) samples - (1 - Math.pow(.98, 72))) < .015
                         : any == samples;
        System.out.println((attack ? "attack " : "defense ") + Arrays.toString(counts)
                + " joined at least once=" + any + "/" + samples);
        b.days = 0;
    }

    static void reserves() {
        Daily398t.Battle b = new Daily398t.Battle();
        b.cell = 20;
        b.width = 210;
        b.atk = new Daily398t.Hit(0, 2, 45, 1, 1, 1, 1, false);
        Force a = force(10, 1), d = force(20, 2), r = force(10, 101);
        b.frontA = Collections.singletonList(a);
        b.frontD = Collections.singletonList(d);
        b.allA = Arrays.asList(a, r);
        b.allD = Arrays.asList(d, force(20, 100));
        assert fill(b, true).contains(r);
        Daily398t.current.set(b);
        rolls(b, true);
        rolls(b, false);

        r.d.id = 101; // Fails the first attack roll.
        assert fill(b, true).contains(r) != candidate;
        b.atk.landing = true;
        assert fill(b, true).contains(r);
        b.atk.landing = false;
        CombatNightConfig399s12.reserveReinforceEnabled = false;
        assert fill(b, true).contains(r);
        CombatNightConfig399s12.reserveReinforceEnabled = true;
        WarfareNavalConfig399s14.landEnabled = false;
        assert fill(b, true).contains(r);
        WarfareNavalConfig399s14.landEnabled = true;
        b.frontD = Collections.emptyList();
        assert fill(b, true).contains(r);
        b.frontD = Collections.singletonList(d);
        d.d.stability = 0;
        assert fill(b, true).contains(r);
        d.d.stability = d.d.cap();
        b.frontA = Collections.emptyList();
        assert fill(b, true).equals(b.allA);
        b.frontA = Collections.singletonList(a);

        r.d.id = 100;
        r.d.stability = .01;
        assert !fill(b, true).contains(r);
        r.d.stability = 0;
        assert !fill(b, true).contains(r);
        r.d.stability = r.d.cap();
        b.width = (int) CombatWidth.unit(a.d);
        assert fill(b, true).equals(b.frontA);
        b.width *= 2;
        Force miss = force(10, 101);
        b.allA = Arrays.asList(a, miss, r, force(10, 102), force(10, 106), force(10, 110));
        assert fill(b, true).equals(Arrays.asList(a, candidate ? r : miss));
        b.width = 210;
        assert fill(b, true).size() == 4;
        supplied = false;
        assert fill(b, true).equals(Arrays.asList(a, candidate ? r : miss));
        Daily398t.current.remove();
    }

    public static void main(String[] args) {
        candidate = args[0].equals("26");
        ThreeDayCampaign.setup();
        terrain();
        reserves();
        System.out.println("s" + args[0] + " terrain and reserves passed");
    }
}
