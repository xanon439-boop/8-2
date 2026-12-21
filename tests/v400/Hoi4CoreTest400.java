package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatMath400.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4TickEngine400.*;
import static age.of.civilizations2.jakowski.lukasz.LightCache399s61.*;

public final class Hoi4CoreTest400 {
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static void near(String label, double expected, double actual) {
        check(Math.abs(expected - actual) <= 1e-12,
                label + " expected " + expected + ", got " + actual);
    }

    private static void hits() {
        near("covered", 5, effectiveHits(50, 100));
        near("equal", 10, effectiveHits(100, 100));
        near("uncovered", 40, effectiveHits(100, 0));
        near("mixed", 30, effectiveHits(150, 100));
        near("excess x4", 4 * effectiveHits(1, 1),
                effectiveHits(101, 100) - effectiveHits(100, 100));
    }

    private static void armor() {
        double org = hourlyOrgDamage(100, false, false);
        double str = hourlyStrDamage(100, false);
        check(org > 0 && str > 0, "baseline damage");
        near("attacker armor", org * 1.5, hourlyOrgDamage(100, true, false));
        near("defender org", org * .5, hourlyOrgDamage(100, false, true));
        near("both armored", org * .75, hourlyOrgDamage(100, true, true));
        near("defender str", str * .5, hourlyStrDamage(100, true));
    }

    private static void modifiers() {
        near("encircled", .7, combatModifier(0, 0, true, false, false, 0, 1));
        near("river", .7, combatModifier(0, 0, false, true, false, 0, 1));
        near("landing", .5, combatModifier(0, 0, false, false, true, 0, 1));
        near("width", .8, combatModifier(0, 0, false, false, false, .2, 1));
        near("width cap", .67, combatModifier(0, 0, false, false, false, .8, 1));
        near("supply", .35, combatModifier(0, 0, false, true, false, 0, .5));
        near("floor", .1, combatModifier(0, 0, true, true, true, 0, 1));
        near("ceiling", 3, combatModifier(150, 0, false, false, false, 0, 1));
    }

    private static void recovery() {
        double base = Hoi4Defines400.ORG_RECOVERY_BASE_HOURLY;
        check(base > 0, "positive recovery");
        near("rear", 4 * base, hourlyOrgRecovery(50, 10, 1, false, false, false));
        near("front", 2 * base, hourlyOrgRecovery(50, 10, 1, true, false, false));
        near("combat", 0, hourlyOrgRecovery(50, 10, 1, true, false, true));
        near("march", Hoi4Defines400.HOURLY_ORG_MOVEMENT_IMPACT,
                hourlyOrgRecovery(50, 10, 1, false, true, false));
        near("exhausted", -.05, hourlyOrgRecovery(50, .05, 1, false, true, false));
        near("cap", .01, hourlyOrgRecovery(50, 49.99, 1, false, false, false));
        near("full", 0, hourlyOrgRecovery(50, 50, 1, false, false, false));
    }

    private static void finite(String label, double value) {
        check(Double.isFinite(value) && value >= 0, label + " returned " + value);
    }

    private static void invalidCombatInputs() {
        for (double x : new double[]{Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, -1.0}) {
            finite("attack " + x, effectiveHits(x, 100));
            finite("defense " + x, effectiveHits(100, x));
            finite("org damage " + x, hourlyOrgDamage(x, false, false));
            finite("strength damage " + x, hourlyStrDamage(x, false));
            finite("entrenchment " + x, combatModifier(x, 0, false, false, false, 0, 1));
            finite("planning " + x, combatModifier(0, x, false, false, false, 0, 1));
            finite("width " + x, combatModifier(0, 0, false, false, false, x, 1));
            finite("supply " + x, combatModifier(0, 0, false, false, false, 0, x));
            finite("max org " + x, hourlyOrgRecovery(x, 10, 1, false, false, false));
            finite("current org " + x, hourlyOrgRecovery(50, x, 1, false, false, false));
            finite("recovery supply " + x, hourlyOrgRecovery(50, 10, x, false, false, false));
        }
    }

    private static void staleClaims() {
        resetSession();
        check(claimHour(10, 1), "first claim");
        check(!claimHour(9, 1), "stale turn");
        check(!claimHour(10, 1), "stale turn must preserve current claims");
        check(claimHour(11, 0), "next turn");
        resetSession();
        check(claimHour(1, 0), "restart claims");
    }

    private static void speeds() {
        int[] rates = {1, 2, 4, 8, 20};
        for (int speed = 1; speed <= 5; speed++) {
            near("speed " + speed, rates[speed - 1], hoursPerSecond(speed));
            resetSession();
            int hours = 0;
            for (int i = 0; i < 10; i++) hours += advanceHours(100_000_000L, speed, false);
            check(hours == rates[speed - 1], "engine speed " + speed);
        }
        near("low speed", 1, hoursPerSecond(0));
        near("high speed", 20, hoursPerSecond(6));
    }

    private static void ticks() {
        resetSession();
        int hours = 0;
        // Each frame adds 1.4 hours. Most day boundaries retain a fraction.
        for (int frame = 1; hours < 720; frame++) {
            long nanos = Math.min(70_000_000L, 36_000_000_000L - (frame - 1) * 70_000_000L);
            int delta = advanceHours(nanos, 5, false);
            check(hours + delta == Math.min(720, frame * 7 / 5), "drift frame " + frame);
            for (int i = 0; i < delta; i++, hours++) {
                int day = hours / 24 + 1;
                int hour = hours % 24;
                check(claimHour(day, hour) && isHourClaimed(day, hour)
                        && !claimHour(day, hour) && claimedHourCount(day) == hour + 1,
                        "claim " + hours);
                check(!claimHour(day, 0), "repeat day " + day);
            }
        }
        check(advanceHours(49_999_999L, 5, false) == 0, "positive drift");
        check(advanceHours(1, 5, false) == 1, "negative drift");
        check(advanceHours(25_000_000L, 5, false) == 0, "seed carry");
        int generation = sessionGeneration();
        resetSession();
        check(sessionGeneration() == generation + 1, "generation");
        check(claimedHourCount(30) == 0 && claimedHourCount(0) == 0
                && !isHourClaimed(30, 23) && claimHour(30, 23), "reset claims");
        check(advanceHours(25_000_000L, 5, false) == 0, "reset carry");
    }

    private static void bits(String label, double expected, double actual) {
        check(Double.doubleToRawLongBits(expected) == Double.doubleToRawLongBits(actual), label);
    }

    private static boolean[] flags(String owner, String name) throws ReflectiveOperationException {
        Field field = Class.forName(LightCache399s61.class.getName() + "$" + owner)
                .getDeclaredField(name);
        field.setAccessible(true);
        return (boolean[]) field.get(null);
    }

    private static void cache() throws ReflectiveOperationException {
        reset();
        for (String name : new String[]{"trigInit", "sqrtInit"}) {
            Field initialized = LightCache399s61.class.getDeclaredField(name);
            initialized.setAccessible(true);
            check(!initialized.getBoolean(null), "cold reset initialized " + name);
        }
        for (int key : new int[]{0, 65535, -1, 65536}) {
            for (double x : new double[]{.25, 2.5, 0.0, -0.0}) {
                for (int pass = 0; pass < 2; pass++) {
                    String at = " key=" + key + " x=" + x + " pass=" + pass;
                    bits("cos" + at, Math.cos(x), cachedCos(key, x));
                    bits("sin" + at, Math.sin(x), cachedSin(key, x));
                    bits("sqrt" + at, Math.sqrt(x), cachedSqrt(key, x));
                }
            }
        }
        // Clearing a valid bit has no observable effect on the numerical result.
        boolean[][] valid = {flags("Angles", "cosValid"), flags("Angles", "sinValid"),
                flags("Roots", "valid")};
        for (boolean[] v : valid) check(v[0] && v[65535], "cache populated");
        reset();
        for (boolean[] v : valid) check(!v[0] && !v[65535], "cache invalidated");
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        cache();
        invalidCombatInputs();
        staleClaims();
        hits();
        armor();
        modifiers();
        recovery();
        speeds();
        ticks();
        System.out.println("V400_CORE_TESTS_PASS");
    }
}
