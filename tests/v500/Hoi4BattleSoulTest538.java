package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatMath400.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatSnapshot520.*;

public final class Hoi4BattleSoulTest538 {
    private static int passed;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        passed++;
    }

    private static void near(double actual, double expected, String id) {
        check(Math.abs(actual - expected) < 1e-10, id + " expected " + expected + " got " + actual);
    }

    private static void tactics() {
        // Rows assault, blitz, envelop, probe. Columns elastic, counter, ambush, hold.
        int[][] counters = {{0,-1,0,1}, {-1,1,0,0}, {1,0,-1,0}, {0,0,1,-1}};
        double[][] widths = {{1,1,.9,1}, {1,1,.9,1}, {1.2,1.2,.9,1.2}, {.9,.9,.9,1}};
        double[] fire = {1.2,1.25,1.12,.95,.95,1.2,1.15,.95};
        double[] protection = {.9,1.1,1,1.15,1.2,.95,1.1,1.25};
        for (int i = 0; i < 8; i++) {
            String name = tacticName538(i);
            check(name != null && !name.trim().isEmpty(), "name " + i);
            near(tacticFire538(i, false), fire[i], "fire " + i);
            near(tacticProtection538(i, false), protection[i], "protection " + i);
            near(tacticFire538(i, true), 1, "countered fire " + i);
            near(tacticProtection538(i, true), 1, "countered protection " + i);
        }
        for (int a = 0; a < 4; a++) {
            for (int d = 4; d < 8; d++) {
                String id = a + "/" + d;
                int c = counters[a][d - 4];
                check(tacticCounter538(a, d) == c, "counter " + id);
                near(tacticWidth538(a, d), widths[a][d - 4], "width " + id);
                double atk = (c < 0 ? 1 : fire[a]) / (c > 0 ? 1 : protection[d]);
                double def = (c > 0 ? 1 : fire[d]) / (c < 0 ? 1 : protection[a]);
                near(tacticCombinedMultiplier538(a, d, true), Math.max(.8, Math.min(1.25, atk)), "attack " + id);
                near(tacticCombinedMultiplier538(a, d, false), Math.max(.8, Math.min(1.25, def)), "defense " + id);
            }
        }
        for (int flags = 0; flags < 4; flags++) {
            boolean armor = (flags & 1) != 0, fort = flags >= 2;
            int axes = fort ? 2 : 1;
            int attacks = 0, defenses = 0;
            for (long seed = -32; seed < 32; seed++) {
                int a = pickAttackerTactic538(seed, armor, axes);
                int d = pickDefenderTactic538(seed, fort);
                check(a >= 0 && a < 4 && a == pickAttackerTactic538(seed, armor, axes), "attack seed " + seed);
                check(d >= 4 && d < 8 && d == pickDefenderTactic538(seed, fort), "defense seed " + seed);
                attacks |= 1 << a;
                defenses |= 1 << d;
            }
            check(attacks == (9 | (armor ? 2 : 0) | (axes == 2 ? 4 : 0)), "attack pool " + flags);
            check(defenses == (fort ? 240 : 112), "defense pool " + flags);
        }
    }

    private static void tick() throws Exception {
        Hoi4CombatTick500.resetSession();
        // Start off the global 12-hour boundary. Every adjacent pair differs.
        int[] attack = {2, 3, 2, 3, 3, 1};
        int[] defense = {4, 7, 5, 4, 6, 4};
        int[] countered = {2, 1, 0, 0, 2, 1};
        int[] state = new int[9];
        int handle = -1;
        for (int elapsed = 0; elapsed < 72; elapsed++) {
            int hour = 5 + elapsed;
            int cycle = elapsed / 12;
            // 55 width fits two 20-wide divisions plus a possible reinforcement.
            // First successful rolls for (13, 2, 3) occur at absolute hours 16 and 15.
            int a = hour < 16 ? 2 : 3;
            int d = hour < 15 ? 2 : 3;
            int[] expected = {55, 20 * a, 20 * d, a, 4 - a, d, 5 - d, 6, 6};
            for (int pass = 0; pass < 2; pass++) {
                String id = "hour " + hour + " pass " + pass;
                boolean first = pass == 0;
                int current = Hoi4CombatTick500.ensureTactics538(13, 2, 3, hour, first, first ? 2 : 1, first);
                if (elapsed == 0 && first) handle = current;
                check(current >= 0 && current == handle, id + " handle");
                check(Hoi4CombatTick500.getAtkTactic538(handle) == attack[cycle], id + " attack");
                check(Hoi4CombatTick500.getDefTactic538(handle) == defense[cycle], id + " defense");
                check(Hoi4CombatTick500.getCounteredSide538(handle) == countered[cycle], id + " counter");
                check(Hoi4CombatTick500.getTacticHoursLeft538(handle) == 12 - elapsed % 12, id + " countdown");
                Hoi4CombatTick500.updateFrontlineReserves538(handle, hour, first ? 55 : 200, 80, 4, 1, 100, 5, 1);
                Hoi4CombatTick500.readFrontlineState538(handle, state);
                check(java.util.Arrays.equals(state, expected), id + " front " + java.util.Arrays.toString(state));
            }
        }
        Hoi4CombatTick500.clearBattle(13);
        check(Hoi4CombatTick500.getAtkTactic538(handle) == -1 && Hoi4CombatTick500.getDefTactic538(handle) == -1
                && Hoi4CombatTick500.getTacticHoursLeft538(handle) == 0, "clear tactics");
        Hoi4CombatTick500.readFrontlineState538(handle, state);
        check(java.util.Arrays.equals(state, new int[9]), "clear front by handle");
        java.util.Arrays.fill(state, -1);
        Hoi4CombatTick500.readFrontlineState538(13, 2, 3, state);
        check(java.util.Arrays.equals(state, new int[9]), "clear front by battle");

        int hour = 77;
        for (double bad : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -10}) {
            int next = Hoi4CombatTick500.ensureTactics538(13, 2, 3, hour, true, 2, true);
            check(next >= 0 && next != handle, "new handle after clear");
            Hoi4CombatTick500.updateFrontlineReserves538(next, hour++, bad, bad, 2, 1, bad, 3, 1);
            Hoi4CombatTick500.readFrontlineState538(next, state);
            check(java.util.Arrays.equals(state, new int[]{0, 4, 4, 1, 1, 1, 2, 6, 6}), "sanitize " + bad);
        }

        check(Hoi4CombatTick500.claimPocketWipe538(13, 80L), "infer unique battle");
        check(!Hoi4CombatTick500.claimPocketWipe538(13, 2, 3, 80L), "duplicate wipe");
        check(Hoi4CombatTick500.claimPocketWipe538(14, 2, 3, 80L), "other province same hour");
        check(!Hoi4CombatTick500.claimPocketWipe538(13, 2, 3, 91L), "cooldown hour 11");
        check(Hoi4CombatTick500.claimPocketWipe538(13, 2, 3, 92L), "cooldown hour 12");
        // Force reuse of the oldest slot (province 14), leaving other slots expired.
        for (int i = 2; i < Hoi4CombatTick500.MAX_BATTLES; i++) {
            check(Hoi4CombatTick500.claimPocketWipe538(100 + i, 2, 3, 92L), "fill cooldown " + i);
        }
        check(Hoi4CombatTick500.claimPocketWipe538(999, 2, 3, 105L), "reuse expired cooldown");
        check(!Hoi4CombatTick500.claimPocketWipe538(14, 2, 3, 104L), "rollback after eviction");
        check(Hoi4CombatTick500.claimPocketWipe538(14, 2, 3, 105L), "current hour after rollback");

        int promoted = Hoi4CombatTick500.ensureTactics538(11, 2, 3, 11L, true, 2, true);
        Hoi4CombatTick500.updateFrontlineReserves538(promoted, 11L, 55, 80, 4, 1, 100, 5, 1);
        Hoi4CombatTick500.ensureTactics538(11, 2, 3, 33L, true, 2, true);
        Hoi4CombatTick500.updateFrontlineReserves538(promoted, 33L, 55, 80, 4, 1, 100, 5, 1);
        Hoi4CombatTick500.readFrontlineState538(promoted, state);
        check(state[3] == 3 && state[5] == 3, "both reinforcement flags set before reset");
        int slot = Hoi4CombatTick500.registerOrFindBattle(13);
        Hoi4CombatTick500.onHour(13, 80L);
        Hoi4CombatTick500.onHour(1, 8);
        for (boolean attacker : new boolean[]{true, false}) {
            Hoi4CombatTick500.stepHourlyStrengthLoss(slot, attacker, 5.0);
            Hoi4CombatTick500.stepHourlyOrgLoss(slot, attacker, 7.0);
        }
        Hoi4CombatTick500.resetSession();
        for (java.lang.reflect.Field field : Hoi4CombatTick500.class.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) || !field.getType().isArray()) continue;
            field.setAccessible(true);
            Object array = field.get(null);
            int length = java.lang.reflect.Array.getLength(array);
            int i = 0;
            for (; i < length; i++) {
                Object value = java.lang.reflect.Array.get(array, i);
                if (value instanceof Boolean ? (Boolean) value : ((Number) value).doubleValue() != 0.0) break;
            }
            check(i == length, field.getName() + "[" + i + "] survived reset");
        }
    }

    private static int[] payload(int id) {
        int[] data = new int[48];
        for (int i = 0; i < data.length; i++) data[i] = id * 100 + i;
        data[29] = 63;
        return data;
    }

    private static String[] rows(int id) {
        return new String[]{"a" + id, "b" + id, "c" + id, "d" + id, "e" + id, "f" + id};
    }

    private static void cleared(int[] data, String[] names, int flags, String id) {
        if (data != null) Arrays.fill(data, -1);
        if (names != null) Arrays.fill(names, "stale");
        int[] legacy = new int[8];
        double[] values = new double[8];
        check(readBattle538(1, 10, 22, 3, legacy, values, data, names), id + " legacy read");
        check(legacy[7] == flags, id + " sides");
        if (data != null) {
            check(data[29] == 0, id + " mask");
            check(Arrays.equals(data, new int[data.length]), id + " ints");
        }
        if (names != null) check(Arrays.equals(names, new String[names.length]), id + " names");
        int[] meta = new int[8];
        double[] mult = new double[8];
        check(readSlot(1, 10, 22, 3, meta, mult) && Arrays.equals(meta, legacy)
                && Arrays.equals(mult, values), id + " readSlot");
    }

    private static void snapshots() {
        clear();
        for (int id = 1; id <= 64; id++) {
            for (boolean atk : new boolean[]{true, false}) {
                recordProvinceEval(id, 1, 2, 10, 22, 3, 7, 3, 2, false, false, 1, 1, 1, .9, atk, 1);
            }
            int[] data = payload(id);
            String[] names = rows(id);
            long seq = currentSeq538(id, 1, 2, 10, 22, 3);
            check(seq > 0 && (int) seq == currentSeq538(id), "sequence " + id);
            check(id % 2 == 0 ? recordExtended538(id, (int) seq, data, names)
                    : recordExtended538(id, 1, 2, 10, 22, 3, seq, data, names), "write " + id);
            Arrays.fill(data, -1);
            Arrays.fill(names, "changed");
        }
        int[] data = new int[48];
        String[] names = new String[6];
        for (int id = 64; id >= 1; id--) {
            check(readBattle538(id, 10, 22, 3, new int[8], new double[8], data, names), "read " + id);
            check(Arrays.equals(data, payload(id)) && Arrays.equals(names, rows(id)), "copy " + id);
        }
        cleared(data, null, 48, "null names");
        cleared(data, new String[5], 48, "short names");
        cleared(null, names, 48, "null ints");
        cleared(new int[47], names, 48, "short ints");
        check(readBattle538(1, 10, 22, 3, new int[8], new double[8], data, names)
                && Arrays.equals(data, payload(1)) && Arrays.equals(names, rows(1)), "stored data intact");
        long old = currentSeq538(1, 1, 2, 10, 22, 3);
        invalidateSide(1, 1, 2, 10, 22, 3, true, 1);
        long fresh = currentSeq538(1, 1, 2, 10, 22, 3);
        check(fresh > 0 && fresh != old && currentSeq538(1) == (int) fresh, "partial invalidation");
        check(!recordExtended538(1, (int) old, data, names), "stale province token");
        check(!recordExtended538(1, 1, 2, 10, 22, 3, old, data, names), "stale full key");
        cleared(data, names, 32, "only defender remains");
        clear();
    }

    private static Object fx(String name) throws ReflectiveOperationException {
        Field field = Hoi4CombatFx515.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void direction(boolean live, String id) throws ReflectiveOperationException {
        check((Integer) fx("count") == 1 && ((int[]) fx("srcProv"))[0] == (live ? 9 : -1)
                && ((boolean[]) fx("armored"))[0] == live
                && ((boolean[]) fx("surrounded"))[0] == live, id);
    }

    private static void effects() throws ReflectiveOperationException {
        boolean paused = RTS.PAUSE;
        int turn = Game_Calendar.TURN_ID;
        try {
            // Freeze the FX clock so no assertion depends on wall time or machine speed.
            RTS.PAUSE = true;
            Hoi4CombatFx515.resetSession();
            int[] provinces = (int[]) fx("wipeProv");
            long[] starts = (long[]) fx("wipeStartMs");
            int[] seeds = (int[]) fx("wipeSeed");
            check(provinces.length == 32, "wipe capacity");
            for (int i = 0; i < 32; i++) {
                Hoi4CombatFx515.notePocketWipe(i + 1);
                check((Integer) fx("wipeCount") == i + 1 && provinces[i] == i + 1, "wipe " + i);
            }
            long now = starts[0];
            starts[7] = now - 1;
            Hoi4CombatFx515.notePocketWipe(8);
            check((Integer) fx("wipeCount") == 32 && starts[7] == now - 1 && provinces[7] == 8, "dedup");
            Hoi4CombatFx515.notePocketWipe(33);
            check((Integer) fx("wipeCount") == 32, "bounded pool");
            for (int i = 0; i < 32; i++) {
                check(provinces[i] == (i == 7 ? 33 : i + 1), "oldest eviction " + i);
            }
            Method expire = Hoi4CombatFx515.class.getDeclaredMethod("expireWipes", long.class);
            expire.setAccessible(true);
            expire.invoke(null, now + 899);
            check((Integer) fx("wipeCount") == 32, "live at 899 ms");
            expire.invoke(null, now + 900);
            check((Integer) fx("wipeCount") == 0, "expired at 900 ms");
            Hoi4CombatFx515.notePocketWipe(8);
            check((Integer) fx("wipeCount") == 1, "reuse after expiry");

            Hoi4CombatFx515.noteDirectionalBattle(10, 9, 1, 2, 40, true, true);
            Hoi4CombatFx515.onCombatRecorded(10, 1, 2, 55);
            direction(true, "live battle");
            near(((double[]) fx("prog"))[0], 55, "live progress");
            ((long[]) fx("lastMs"))[0] -= 2500;
            Hoi4CombatFx515.onCombatRecorded(10, 1, 2, 60);
            direction(false, "expired battle");
            Hoi4CombatFx515.noteDirectionalBattle(10, 9, 1, 2, 40, true, true);
            Hoi4CombatFx515.onCombatRecorded(10, 3, 2, 60);
            direction(false, "new attacker");
            Hoi4CombatFx515.noteDirectionalBattle(10, 9, 1, 2, 40, true, true);
            Hoi4CombatFx515.onCombatRecorded(10, 1, 3, 60);
            direction(false, "new defender");
            Hoi4CombatFx515.noteDirectionalBattle(10, 9, 1, 2, 40, true, true);
            Game_Calendar.TURN_ID += 2;
            Hoi4CombatFx515.onCombatRecorded(10, 1, 2, 60);
            direction(false, "expired turn");
            Hoi4CombatFx515.noteDirectionalBattle(10, 9, 1, 2, 40, true, true);
            Hoi4CombatFx515.resetSession();
            check((Integer) fx("wipeCount") == 0 && (Integer) fx("count") == 0, "reset counts");
            for (int i = 0; i < 32; i++) {
                check(provinces[i] == -1 && starts[i] == 0 && seeds[i] == 0, "reset wipe " + i);
            }
            int[] sources = (int[]) fx("srcProv");
            boolean[] armor = (boolean[]) fx("armored"), surrounded = (boolean[]) fx("surrounded");
            for (int i = 0; i < sources.length; i++) {
                check(sources[i] == -1 && !armor[i] && !surrounded[i], "reset direction " + i);
            }
        } finally {
            Game_Calendar.TURN_ID = turn;
            RTS.PAUSE = paused;
            Hoi4CombatFx515.resetSession();
        }
    }

    public static void main(String[] args) throws Exception {
        passed = 0;
        tactics();
        tick();
        snapshots();
        effects();
        System.out.println("Hoi4BattleSoulTest538: " + passed + " assertions, ALL PASSED");
    }
}
