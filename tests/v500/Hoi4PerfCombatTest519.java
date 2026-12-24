package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Method;
import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatMath400.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4Defines400.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatTick500.rollHourlyReinforce;
import static age.of.civilizations2.jakowski.lukasz.Hoi4LandBattle500.combineWithDailyScale;

public final class Hoi4PerfCombatTest519 {
    private static int checks;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }

    private static void eq(double expected, double actual, String label) {
        check(Math.abs(expected - actual) < 1e-9, label + ": expected " + expected + ", got " + actual);
    }

    private static void clock() {
        for (int speed = 1; speed <= 5; speed++) {
            eq(speed < 4 ? 12 : 2, Clock399s43.clampHoursPerFrame(12, speed), "speed " + speed);
            eq(1, Clock399s43.clampHoursPerFrame(1, speed), "single hour");
            eq(0, Clock399s43.clampHoursPerFrame(0, speed), "zero hours");
            eq(0, Clock399s43.clampHoursPerFrame(-1, speed), "negative hours");
        }
        eq(65, Clock399s43.remainingBudgetNs(100, 135, 100), "remaining");
        eq(0, Clock399s43.remainingBudgetNs(100, 200, 100), "exact budget");
        eq(0, Clock399s43.remainingBudgetNs(100, 201, 100), "over budget");
        eq(100, Clock399s43.remainingBudgetNs(100, 99, 100), "rollback");
        eq(0, Clock399s43.remainingBudgetNs(100, 99, -1), "invalid budget");
    }

    // Share the low 32 bits. Distinct binary fractions identify misplaced slots exactly.
    private static long id(int i) { return ((long)i << 32) | 7L; }
    private static double delta(int i) { return (i + 1) / 8192.0; }

    private static void march() throws Exception {
        Method advance = Hoi4HourlyMarch506.class.getDeclaredMethod("advance",
                long.class, int.class, int.class, double.class, int.class, int.class);
        Method prune = Hoi4HourlyMarch506.class.getDeclaredMethod("prune", int.class);
        advance.setAccessible(true);
        prune.setAccessible(true);
        int size = Hoi4HourlyMarch506.hashCapacity(2048);
        check(Hoi4HourlyMarch506.hashCapacity(2049) > size, "hash growth boundary");
        long[] keys = new long[64];
        int[] slots = new int[64];
        // Force a probe chain across the end of the table.
        long first = 1;
        while (first < 10000 && Hoi4HourlyMarch506.hashBucket(keys, first) != 63) first++;
        long second = first + 1;
        while (second < 10000 && Hoi4HourlyMarch506.hashBucket(keys, second) != 63) second++;
        check(second < 10000, "collision fixture");
        keys[63] = first;
        slots[63] = 8;
        eq(0, Hoi4HourlyMarch506.hashBucket(keys, second), "probe wrap");
        keys[0] = second;
        slots[0] = 9;
        eq(8, Hoi4HourlyMarch506.hashLookup(keys, slots, first), "collision head");
        eq(9, Hoi4HourlyMarch506.hashLookup(keys, slots, second), "collision tail");
        eq(-1, Hoi4HourlyMarch506.hashLookup(keys, slots, 0), "empty sentinel");
        for (int n : new int[]{0, 1, 64, 2048, 2049}) {
            Hoi4HourlyMarch506.resetSession();
            int cap = Hoi4HourlyMarch506.hashCapacity(n);
            check(cap > n && (cap & (cap - 1)) == 0, "capacity " + n);
            for (int i = 0; i < n; i++) advance.invoke(null, id(i), 1, 2, delta(i), 1, 1);
            eq(0, Hoi4HourlyMarch506.getDivisionProgress(id(n)), "absent " + n);
            for (int i = 0; i < n; i++) {
                eq(delta(i), Hoi4HourlyMarch506.getDivisionProgress(id(i)), "insert " + i);
                advance.invoke(null, id(i), 1, 2, 0.125, 1, 1);
                eq(delta(i), Hoi4HourlyMarch506.getDivisionProgress(id(i)), "duplicate " + i);
                if ((i & 1) == 1) advance.invoke(null, id(i), 1, 2, 0.125, 2, 1);
            }
            prune.invoke(null, 2);
            for (int i = 0; i < n; i++) {
                eq((i & 1) == 0 ? 0 : delta(i) + 0.125,
                        Hoi4HourlyMarch506.getDivisionProgress(id(i)), "compact " + i);
            }
            for (int i = 0; i < n; i += 2) advance.invoke(null, id(i), 1, 2, 0.25, 3, 1);
            for (int i = 0; i < n; i++) {
                eq((i & 1) == 0 ? 0.25 : delta(i) + 0.125,
                        Hoi4HourlyMarch506.getDivisionProgress(id(i)), "reinsert " + i);
            }
            prune.invoke(null, 4);
            for (int i = 0; i < n; i++)
                eq(0, Hoi4HourlyMarch506.getDivisionProgress(id(i)), "remove " + i);
        }
    }

    private static void formulas() {
        eq(17, effectiveHits(80, 50), "mixed hits");
        eq(8, effectiveHits(80, 80), "covered");
        eq(32, effectiveHits(80, 0), "uncovered");
        eq(0.5, hourlyArmorStrMultiplier(11, 10), "armor");
        eq(1, hourlyArmorStrMultiplier(10, 10), "pierced");
        eq(1.4, hourlyArmorOrgMultiplier(11, 10, 10, 10), "pressure");
        eq(0.5, hourlyArmorOrgMultiplier(10, 10, 11, 10), "protected");
        eq(0.7, hourlyArmorOrgMultiplier(11, 10, 11, 10), "mutual armor");
        eq(1, hourlyArmorOrgMultiplier(10, 10, 10, 10), "armor tie");
        int[] dirs = {1, 2, 4, 6, 9};
        int[] extra = {0, 1, 3, 5, 5};
        for (int i = 0; i < dirs.length; i++)
            eq(80 + 80 * FLANK_WIDTH_STEP * extra[i], effectiveCombatWidth(80, dirs[i]), "dirs " + dirs[i]);
        eq(1, overwidthMultiplier(80, 80), "exact width");
        eq(0.8, overwidthMultiplier(96, 80), "excess");
        eq(0.55, overwidthMultiplier(800, 80), "width cap");
        eq(0.25, fortAttackMultiplier(5, 1), "fort front");
        eq(0.55, fortAttackMultiplier(5, 3), "fort flank");
        eq(0.70, fortAttackMultiplier(5, 6), "fort bypass");
        eq(0.7, riverAttackMultiplier(true, false), "minor river");
        eq(0.4, riverAttackMultiplier(false, true), "major river");
        eq(0.4, riverAttackMultiplier(true, true), "river once");
        double w = terrainBaseWidth("plains");
        eq(0.8, computeTotalAttackMod("plains",0,1,false,false,false,false,0,1,w*1.2), "width once");
        eq(0.5, computeTotalAttackMod("plains",0,1,false,false,true,false,0,1,0), "night");
        eq(0.7, computeTotalAttackMod("plains",0,1,false,false,false,true,0,1,0), "surrounded");
        eq(1.1, computeTotalAttackMod("plains",0,1,false,false,false,false,0.1,1,0), "plan");
        eq(1 + MAX_PLANNING_BONUS, computeTotalAttackMod("plains",0,1,false,false,false,false,99,2,0), "plan cap");
        eq(1 + 5 * ENTRENCH_PER_POINT, computeTotalDefenseMod("plains",false,5,1,0,w), "dig in");
        eq(0.7, computeTotalDefenseMod("plains",true,0,2,0,w), "defense surrounded");
        eq(MIN_SUPPLY_MULT, computeTotalDefenseMod("plains",false,0,-1,0,w), "supply floor");
        eq(0.1, computeTotalAttackMod("plains",5,1,false,true,true,true,0,0,999), "total floor");
        eq(3, combatModifier(0,10,false,false,false,0,1), "total ceiling");
        eq(0, hourlyReinforceChance(-1,-1,1), "rate floor");
        eq(0.25, hourlyReinforceChance(1,1,1), "rate cap");
        eq(0.03, hourlyReinforceChance(0.04,0.02,0.5), "radio and supply");
        check(!rollHourlyReinforce(7,0), "never");
        check(rollHourlyReinforce(7,1), "always");
        check(!rollHourlyReinforce(7,Double.NaN), "invalid chance");
        boolean[] replay = new boolean[128];
        int successes = 0;
        for (int i = 0; i < replay.length; i++)
            if ((replay[i] = rollHourlyReinforce(i,0.25))) successes++;
        check(successes > 0 && successes < replay.length, "seed variation");
        for (int i = replay.length - 1; i >= 0; i--)
            check(replay[i] == rollHourlyReinforce(i,0.25), "replay " + i);
        eq(1.2, combineWithDailyScale(0.8,1.5), "daily product");
        eq(0.15, combineWithDailyScale(-2,-2), "daily floor");
        eq(2.2, combineWithDailyScale(2,2), "daily cap");
        eq(0.8, combineWithDailyScale(Double.NaN,0.8), "bad base");
        eq(1.2, combineWithDailyScale(1.2,Double.POSITIVE_INFINITY), "bad tactic");
    }
    private static boolean exchange(int battle, long hour, double soft, double hard, double[] out) {
        return Hoi4CombatTick500.stepFullHourlyCombatExchange(battle, hour,
                soft, hard, 20, 0, 0, 0, 1, 600, 1000, 60, 80,
                hard, soft, 50, 0, 0, 0.4, 1, 800, 1200, 70, 100, out);
    }

    private static void combat() {
        Hoi4CombatTick500.resetSession();
        double[] out = new double[4];
        for (int h = 0; h < 72; h++) {
            check(exchange(31,h,100,50,out), "new hour " + h);
            // Forward: 100 * .6 + 50 * .4 = 80. Counter: 50 against 20.
            eq(17 * LAND_COMBAT_STR_DAMAGE_MODIFIER, out[0], "forward STR " + h);
            eq(17 * LAND_COMBAT_ORG_DAMAGE_MODIFIER, out[1], "forward ORG " + h);
            eq(14 * LAND_COMBAT_STR_DAMAGE_MODIFIER, out[2], "counter STR " + h);
            eq(14 * LAND_COMBAT_ORG_DAMAGE_MODIFIER, out[3], "counter ORG " + h);
            check(!exchange(31,h,100,50,out), "duplicate hour " + h);
            for (double loss : out) eq(0, loss, "stale output " + h);
        }
        check(!exchange(31,70,100,50,out), "older hour");
        check(exchange(32,71,1e12,1e12,out), "independent battle");
        eq(60,out[0],"defender STR cap");
        eq(15,out[1],"defender ORG cap");
        eq(50,out[2],"attacker STR cap");
        eq(12,out[3],"attacker ORG cap");
        eq(2,clampHourlyStrLoss(999,2,1000),"remaining STR");
        eq(1,clampHourlyOrgLoss(999,1,100),"remaining ORG");
        check(exchange(31,72,Double.NaN,Double.POSITIVE_INFINITY,out), "invalid attacks");
        for (double loss : out) eq(0,loss,"nonfinite damage");
        check(exchange(31,73,100,50,out) && out[0] > 0, "recovery");
    }

    private static void layout() {
        int[] r = new int[4];
        int[][] images = {{535,79},{34,37},{49,49}};
        int[][] slots = {{1070,158},{68,74},{98,98},{123,41},{41,123},{57,57},{1,1}};
        for (int[] image : images) {
            for (int[] slot : slots) {
                int sw = image[0], sh = image[1], w = slot[0], h = slot[1];
                String label = sw + "x" + sh + " in " + w + "x" + h;
                HudSkin399s43.computeFitRect(sw,sh,13,27,w,h,r);
                int x = r[0]-13, y = r[1]-27, dw = r[2], dh = r[3];
                check(x >= 0 && y >= 0 && x+dw <= w && y+dh <= h, "bounds " + label);
                check(dw > 0 && dh > 0 && (dw == w || dh == h), "fill " + label);
                eq((w-dw)/2,x,"center x " + label);
                eq((h-dh)/2,y,"center y " + label);
                // Round the unconstrained dimension to the nearest pixel, minimum one.
                if (w*sh <= h*sw)
                    eq(Math.max(1,(2*w*sh+sw)/(2*sw)),dh,"height " + label);
                else
                    eq(Math.max(1,(2*h*sw+sh)/(2*sh)),dw,"width " + label);
            }
        }
        for (int[] d : new int[][]{{0,37,40,40},{34,0,40,40},{34,37,0,40},{34,37,40,0}}) {
            java.util.Arrays.fill(r,-1);
            HudSkin399s43.computeFitRect(d[0],d[1],13,27,d[2],d[3],r);
            check(r[0]==13 && r[1]==27 && r[2]==0 && r[3]==0, "empty rectangle");
        }
    }

    public static void main(String[] args) throws Exception {
        try {
            clock();
            march();
            formulas();
            combat();
            layout();
            System.out.println("Hoi4PerfCombatTest519 PASS: " + checks + " checks");
        } finally {
            Hoi4HourlyMarch506.resetSession();
            Hoi4CombatTick500.resetSession();
        }
    }
}
