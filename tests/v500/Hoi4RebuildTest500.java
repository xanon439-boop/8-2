package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import java.lang.reflect.Field;
import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatMath400.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatTick500.*;

public final class Hoi4RebuildTest500 {
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static Object state(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void exchange(int slot, int turn, int hour, float[] result) {
        computeHourlyExchange(slot, turn, hour, 200, 100, 100, .25f, 60, 40,
                100, 0, 100, .5f, 20, 30, 1, 1, result);
    }

    private static void hourlyLosses() {
        resetSession();
        int slot = registerOrFindBattle(1);
        for (double bad : new double[]{Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, -24.0}) {
            check(stepHourlyStrengthLoss(slot, true, 12.0) == 0, "seed strength carry");
            check(stepHourlyOrgLoss(slot, true, 12.0) == 0, "seed org carry");
            check(stepHourlyStrengthLoss(slot, true, bad) == 0, "invalid strength " + bad);
            check(stepHourlyOrgLoss(slot, true, bad) == 0, "invalid org " + bad);
            int strength = 0;
            int org = 0;
            for (int h = 0; h < 24; h++) {
                strength += stepHourlyStrengthLoss(slot, true, 24.0);
                org += stepHourlyOrgLoss(slot, true, 24.0);
            }
            check(strength == 24, "daily strength after " + bad);
            check(org == 24, "daily org after " + bad);
            check(stepHourlyStrengthLoss(slot, true, 12.0) == 1, "strength carry after " + bad);
            check(stepHourlyOrgLoss(slot, true, 12.0) == 1, "org carry after " + bad);
        }
        int directStrength = 0;
        int directOrg = 0;
        for (int h = 0; h < 24; h++) {
            directStrength += stepHourlyDirectStrengthLoss(slot, false, 1.0);
            directOrg += stepHourlyDirectOrgLoss(slot, false, 1.0);
        }
        check(directStrength == 24, "direct hourly strength");
        check(directOrg == 24, "direct hourly org");
    }

    private static void combat() throws ReflectiveOperationException {
        resetSession();
        for (float daily : new float[]{100f, 37.5f}) {
            int slot = registerOrFindBattle(1);
            int total = 0;
            for (int h = 0; h < 24; h++) total += stepHourlyIntegerLoss(slot, false, daily);
            check(Math.abs(total - daily) < 1, "daily " + daily + " got " + total);
            clearBattle(1);
        }

        int first = registerOrFindBattle(10);
        int middle = registerOrFindBattle(20);
        int last = registerOrFindBattle(30);
        check(first == 0 && middle == 1 && last == 2 && registerOrFindBattle(30) == last,
                "stable battle slots");
        stepHourlyIntegerLoss(first, false, 7);
        stepHourlyIntegerLoss(last, false, 13);
        stepHourlyIntegerLoss(last, true, 5);
        clearBattle(20);
        check(registerOrFindBattle(30) == middle && registerOrFindBattle(10) == first,
                "swap removal");
        check(stepHourlyIntegerLoss(first, false, 17) == 1, "first carry");
        check(stepHourlyIntegerLoss(middle, false, 11) == 1, "moved attacker carry");
        check(stepHourlyIntegerLoss(middle, true, 19) == 1, "moved defender carry");

        float[] result = new float[4];
        double forward = effectiveHits(150, 100);
        double counter = effectiveHits(75, 100);
        double[] expected = {hourlyStrDamage(forward, false), hourlyOrgDamage(forward, true, false),
                hourlyStrDamage(counter, true), hourlyOrgDamage(counter, false, true)};
        exchange(first, 7, 2, null);
        exchange(first, 7, 2, new float[2]);
        exchange(first, 7, 2, result);
        for (int i = 0; i < 4; i++) {
            check(result[i] > 0 && result[i] == (float) expected[i], "damage channel " + i);
        }
        exchange(first, 7, 3, result);
        check(result[0] > 0, "next hour");
        exchange(first, 7, 2, result);
        for (float damage : result) check(damage == 0, "duplicate hour");
        exchange(middle, 7, 2, result);
        check(result[0] > 0, "independent battle");
        exchange(first, 8, 2, result);
        check(result[0] > 0, "new turn");

        stepHourlyIntegerLoss(first, false, 7);
        stepHourlyIntegerLoss(middle, true, 13);
        resetSession();
        for (String name : new String[]{"atkHpRem", "defHpRem", "atkOrgRem", "defOrgRem"}) {
            for (float value : (float[]) state(Hoi4CombatTick500.class, name))
                check(value == 0, "reset " + name);
        }
        for (String name : new String[]{"atkCorrection", "defCorrection"}) {
            for (double value : (double[]) state(Hoi4CombatTick500.class, name))
                check(value == 0, "reset " + name);
        }
        check(registerOrFindBattle(30) == 0, "session slots");
    }

    private static void engine() throws ReflectiveOperationException {
        int[] counts = new int[24];
        for (int civ = 0; civ < 96; civ++) {
            int due = 0;
            for (int h = 0; h < 24; h++) {
                if (Hoi4Engine500.isCivDueThisHour(civ, h)) {
                    counts[h]++;
                    due++;
                }
            }
            check(due == 1, "schedule civ " + civ);
        }
        for (int h = 0; h < 24; h++) check(counts[h] == 4, "hour " + h);
        Class<?> engine = Hoi4Engine500.class;
        Hoi4Engine500.resetSession();
        int generation = Hoi4TickEngine400.sessionGeneration();
        Hoi4Engine500.onHour(9, 3, 1000000);
        Hoi4Engine500.onHour(9, 3, 1000000);
        check((Long) state(engine, "totalHoursProcessed") == 1L
                && (Integer) state(engine, "hourMask") == 8, "dedup");
        Hoi4Engine500.resetSession();
        check(Hoi4TickEngine400.sessionGeneration() == generation + 1, "generation");
        check((Long) state(engine, "totalHoursProcessed") == 0L
                && (Integer) state(engine, "hourMask") == 0
                && (Integer) state(engine, "lastTurnId") == -1
                && (Integer) state(engine, "lastHour") == -1, "reset cursors");
        Hoi4Engine500.onHour(9, 3, 1000000);
        check((Long) state(engine, "totalHoursProcessed") == 1L, "replay after reset");
    }

    private static void drawer() {
        StringBuilder overlaps = new StringBuilder();
        for (int[] size : new int[][]{{1280,720}, {1920,1080}, {2560,1440}, {2400,1080}}) {
            int w = size[0], h = size[1], top = h / 10, bottom = h - h / 8;
            int[] r = new int[4];
            Hoi4Drawer500.computeLeftDrawerRect(w, h, 0, 0, 0, 0, h / 720f, top, bottom, r);
            check(r[2] > .52 * w && r[2] < .58 * w, "width " + w);
            check(r[1] >= top && r[3] > 0 && r[1] + r[3] <= bottom, "reserves " + w);
            int y = r[1] + r[3] / 2;
            check(Hoi4Drawer500.containsPoint(r, r[0] + r[2] / 2, y), "inside " + w);
            int hits = 0;
            for (int x = w * 55 / 100; x < w; x++) {
                if (Hoi4Drawer500.containsPoint(r, x, y)) hits++;
            }
            if (hits != 0) overlaps.append(" ").append(w).append("x").append(h)
                    .append("=").append(hits).append("px");
        }
        check(overlaps.length() == 0, "live map overlap:" + overlaps);
    }

    private static void theme() {
        Color navy = new Color(.06f, .12f, .22f, .92f);
        Hoi4Theme500.rethemeColor(navy);
        check(navy.r == 27 / 255f && navy.g == 32 / 255f && navy.b == 35 / 255f
                && navy.a == .92f, "charcoal steel RGBA");
        for (float[] rgb : new float[][]{{.8f,.2f,.2f}, {.2f,.8f,.2f}, {.9f,.7f,.2f}}) {
            Color accent = new Color(rgb[0], rgb[1], rgb[2], .8f);
            Hoi4Theme500.rethemeColor(accent);
            check(accent.r == rgb[0] && accent.g == rgb[1] && accent.b == rgb[2]
                    && accent.a == .8f, "accent changed");
        }
        for (float d : new float[]{.75f, 1, 1.5f, 2, 3}) {
            check(Hoi4Theme500.compactHeaderHeight(d) >= Math.max(32, Math.round(36 * d)),
                    "header " + d);
            check(Hoi4Theme500.minTouchSize(d) >= Math.max(44, Math.round(48 * d)),
                    "touch " + d);
        }
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        hourlyLosses();
        combat();
        System.out.println("PASS Hoi4CombatTick500");
        engine();
        System.out.println("PASS Hoi4Engine500");
        theme();
        System.out.println("PASS Hoi4Theme500");
        drawer();
        System.out.println("PASS Hoi4Drawer500");
    }
}
