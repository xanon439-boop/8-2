package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.Hoi4MobileCmd517.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4TacticalHud517.*;

public final class Hoi4MobileCmdTest517 {
    private static int checks;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }

    // The release handler combines time/key matching with twice the touch slop.
    private static boolean twice(long ms, int previous, int current, int dx, int dy) {
        int slop = 10;
        return isDoubleTap(ms, previous, current) && isTapWithinSlop(dx, dy, 2 * slop);
    }

    public static void main(String[] args) {
        check(!shouldTriggerLongPress(319, 0, 0, 5), "early");
        check(shouldTriggerLongPress(320, 3, -4, 5), "both boundaries");
        check(shouldTriggerLongPress(321, 1, 1, 5), "held");
        check(!shouldTriggerLongPress(500, 6, 0, 5), "drag");
        check(isTapWithinSlop(0, 0, 0), "stationary");
        check(isTapWithinSlop(-5, 0, 5), "axis edge");
        check(!isTapWithinSlop(0, 6, 5), "outside");
        check(isTapWithinSlop(3, 4, 5), "diagonal edge");
        check(!isTapWithinSlop(4, 4, 5), "diagonal outside");
        check(!isTapWithinSlop(0, 0, -1), "negative slop");

        long lastNs = 1_000_000_000L;
        long nowNs = lastNs + 150_000_000L;
        check(isDoubleTapWithinDist(lastNs, nowNs, 7, 7, 1, -2, 5), "double tap near");
        check(!isDoubleTapWithinDist(lastNs, nowNs, 7, 7, 4, 4, 5), "double tap too far");
        check(!isDoubleTapWithinDist(lastNs, lastNs + 380_000_001L, 7, 7, 1, -2, 5), "double tap expired by 1 ns");
        check(!isDoubleTapWithinDist(lastNs, nowNs, 7, 8, 1, -2, 5), "double tap different keys");
        check(!isDoubleTapWithinDist(lastNs, nowNs, 0, 0, 1, -2, 5), "double tap invalid key");
        check(isDoubleTapWithinDist(lastNs, nowNs, 7, 7, 3, 4, 5), "double tap at max distance");

        check(twice(150, 7, 7, 1, -2), "near");
        check(twice(380, 7, 7, 12, 16), "double edge");
        check(!twice(381, 7, 7, 0, 0), "late");
        check(!twice(-1, 7, 7, 0, 0), "negative elapsed");
        check(!twice(100, 7, 8, 0, 0), "different province");
        check(!twice(100, 7, 7, 12, 17), "far");
        check(!twice(100, 0, 0, 0, 0), "zero key");
        check(!twice(100, -1, -1, 0, 0), "negative key");

        int[] stances = {1, 2, 0};
        for (int i = 0; i < stances.length; i++)
            check(nextStance(i) == stances[i], "stance " + i);
        check(nextStance(-1) == 0, "low stance");
        check(nextStance(3) == 0, "high stance");
        int[][] joins = {{23,1,1}, {23,5,1}, {24,3,0}, {0,24,24}, {-2,25,24}, {3,-1,0}};
        for (int[] row : joins)
            check(capJoinCount(row[0], row[1], 24) == row[2], "join " + row[0] + "/" + row[1]);
        check(capJoinCount(0, 3, -1) == 0, "negative limit");

        check(clampBarX(0, 40, 10, 110) == 10, "left");
        check(clampBarX(60, 40, 10, 110) == 40, "middle");
        check(clampBarX(120, 40, 10, 110) == 70, "right");
        check(clampBarX(80, 120, 10, 110) == 10, "oversize");
        check(resolveSmartButtonMode(23, 1, true) == CLEAR, "23/24 plan takes priority over fill");
        check(resolveSmartButtonMode(23, 1, false) == FILL, "23/24 fill without plan");
        check(resolveSmartButtonMode(24, 1, true) == CLEAR, "full with plan");
        check(resolveSmartButtonMode(23, 0, true) == CLEAR, "no reserves");
        check(resolveSmartButtonMode(24, 1, false) == SELECT, "full without plan");
        check(resolveSmartButtonMode(10, 0, false) == SELECT, "select");
        check(resolveSmartButtonMode(0, 1, true) == CLEAR, "empty army with visible plan");
        // Four-key empty armies pass showPlan=false. SELECT renders as disabled 0/24.
        check(resolveSmartButtonMode(0, 0, false) == SELECT, "0/24 no reserves");
        check(resolveSmartButtonMode(0, 1, false) == FILL, "0/24 guide to fill");
        System.out.println("Hoi4MobileCmdTest517 PASS " + checks);
    }
}
