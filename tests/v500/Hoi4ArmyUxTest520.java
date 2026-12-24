package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.Hoi4CombatSnapshot520.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4HourlyMarch506.estimateLegHours;
import static age.of.civilizations2.jakowski.lukasz.Hoi4MobileCmd517.*;
import static age.of.civilizations2.jakowski.lukasz.Hoi4TacticalHud517.*;

public final class Hoi4ArmyUxTest520 {
    private static int passed;
    private static final int S = 520;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        passed++;
    }

    private static void province(int id, boolean attack, int session) {
        recordProvinceEval(id, 1, 2, 10, 22, session, 7, 3, 2, true, true,
                attack ? .75 : 1.25, .5, .875, attack ? .625 : 1.5, attack, 2);
    }

    // The test game must expose civilizations 1 and 2 as being at war.
    private static void verify(int id, int session, int flags) {
        int slot = findSlotRaw(id, 10, 22, session);
        check(slot >= 0 && slot < 64 && getProvId(slot) == id, "raw slot " + id);
        int[] meta = new int[8];
        double[] values = new double[8];
        check(readSlot(id, 10, 22, session, meta, values), "read " + id);
        boolean a = (flags & 16) != 0, d = (flags & 32) != 0;
        int[] expected = {1, 2, 10, 22, 7, 3, 2, flags};
        double[] factors = {a ? .75 : 1, d ? 1.25 : 1, a ? .5 : 1, a ? .875 : 1,
                a ? .625 : 1, d ? 1.5 : 1, (flags & 4) != 0 ? .25 : 1, (flags & 8) != 0 ? 2 : 1};
        double[] raw = {getTerrainAtkMult(slot), getTerrainDefMult(slot), getFortMult(slot),
                getNightMult(slot), getAtkProvMult(slot), getDefProvMult(slot),
                getAtkFinalMult(slot), getDefFinalMult(slot)};
        for (int i = 0; i < 8; i++) {
            check(meta[i] == expected[i], "metadata " + id + "/" + i + " expected " + expected[i]);
            check(values[i] == factors[i], "factor " + id + "/" + i);
            check(raw[i] == values[i], "raw mismatch " + id + "/" + i);
        }
    }

    private static void snapshots() {
        clear();
        noteClockHour(10, 22, S);
        check(resolveAbsHour(10, 0, S) == 264L, "missed hour 23");
        check(resolveAbsHour(11, 0, S) == 264L, "calendar catches up");
        clear();
        for (boolean attack : new boolean[]{true, false}) {
            int id = attack ? 1 : 2;
            province(id, attack, S);
            recordFinalEval(id, 1, 2, 10, 22, S, 3, !attack, 2);
            verify(id, S, attack ? 19 : 35);
            recordFinalEval(id, 1, 2, 10, 22, S, attack ? .25 : 2, attack, 2);
            verify(id, S, attack ? 23 : 43);
            province(id, !attack, S);
            verify(id, S, attack ? 55 : 59);
            recordFinalEval(id, 1, 2, 10, 22, S, attack ? 2 : .25, !attack, 2);
            verify(id, S, 63);
        }
        int[][] invalid = {{-1, 2}, {24, 2}, {22, 0}, {22, 4}};
        province(3, true, S);
        for (int[] pair : invalid) {
            recordProvinceEval(1, 1, 2, 10, pair[0], S, 9, 0, 1, false, false,
                    1, 1, 1, 1, true, pair[1]);
            recordFinalEval(3, 1, 2, 10, pair[0], S, 3, true, pair[1]);
            verify(1, S, 63);
            verify(3, S, 19);
        }
        for (double bad : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0, -1}) {
            for (int i = 0; i < 4; i++) {
                double[] m = {1, 1, 1, 1};
                m[i] = bad;
                recordProvinceEval(1, 1, 2, 10, 22, S, 9, 0, 1, false, false,
                        m[0], m[1], m[2], m[3], true, 2);
                verify(1, S, 63);
            }
            recordFinalEval(3, 1, 2, 10, 22, S, bad, true, 2);
            verify(3, S, 19);
        }
        check(findSlotRaw(1, 11, 22, S) >= 0, "24h inclusive");
        check(findSlotRaw(1, 11, 23, S) == -1, "25h expired");
        check(!readSlot(1, 11, 23, S, new int[8], new double[8]), "expired read");
        clear();
        for (int id = 1; id <= 64; id++) province(id, true, S);
        for (int id = 1; id <= 64; id++) verify(id, S, 19);
        province(65, true, S);
        check(findSlotRaw(1, 10, 22, S) == -1, "oldest evicted");
        for (int id = 2; id <= 65; id++) {
            verify(id, S, 19);
            check(findSlotRaw(id, 10, 22, S + 1) == -1, "session isolation " + id);
        }
        check(!readSlot(65, 10, 22, S + 1, new int[8], new double[8]), "foreign session");
        province(65, false, S + 1);
        verify(65, S + 1, 35);
        check(findSlotRaw(65, 10, 22, S) == -1, "old session cannot read replacement");
        clear();
    }

    private static void march() {
        // Full leg hours and progress in eighths keep rounding expectations exact.
        double[][] legs = {{1,1,24}, {2,0,24}, {1,1.5,36}, {.5,2,96}, {.125,1,120},
                {.01,1,120}, {0,10,168}, {-1,2,168}, {Double.NaN,2,48},
                {.5,Double.POSITIVE_INFINITY,48}, {Double.NEGATIVE_INFINITY,-1,24}};
        for (double[] leg : legs) {
            float supply = (float) leg[0], wait = (float) leg[1];
            int full = (int) leg[2];
            for (int i = -1; i <= 9; i++) {
                int expected = i < 0 ? full : i >= 8 ? 1 : (full * (8 - i) + 7) / 8;
                check(estimateLegHours(supply, wait, i / 8.0) == expected,
                        "ETA " + supply + "/" + wait + "/" + i);
            }
            check(estimateLegHours(supply, wait, Double.NaN) == full, "NaN progress " + full);
            check(estimateLegHours(supply, wait, Double.POSITIVE_INFINITY) == full, "infinite progress " + full);
        }
        check(estimateLegHours(0, Float.MAX_VALUE, 0) == 168, "ETA minimum step at maximum wait");
        for (float supply : new float[]{Math.nextDown(.01f), .01f, Math.nextUp(.01f)}) {
            check(estimateLegHours(supply, 1f, 0) == 120, "ETA near 1% supply " + supply);
        }
        int previous = 120;
        for (int i = 0; i <= 1000; i++) {
            float supply = i / 1000f;
            double factor = Math.max(0.20, Math.min(1.0, supply));
            double step = Math.max(1.0 / 168, Math.min(1.0 / 6, factor / 24.0));
            int expected = (int) Math.ceil((1.0 - 1e-9) / step);
            int actual = estimateLegHours(supply, 1f, 0);
            check(actual == expected, "ETA at supply " + supply + " expected " + expected);
            check(actual <= previous && previous - actual <= 1, "ETA discontinuity at supply " + supply);
            previous = actual;
        }
    }

    private static void hud() {
        check(resolveHudState(0, 5, 0) == 1, "idle");
        check(resolveHudState(0, 0, 1) == 2, "selection");
        check(resolveHudState(1, 0, 1) == 3, "empty army");
        check(resolveHudState(1, 1, 0) == 4, "army");
        check(clampBarX(0, 41, 10, 110) == 10, "left");
        check(clampBarX(60, 41, 10, 110) == 40, "center");
        check(clampBarX(120, 41, 10, 110) == 69, "right");
        check(clampBarX(80, 121, 10, 110) == 10, "oversized");
        for (int units = 0; units <= 25; units++) {
            check(resolveSmartButtonMode(units, 1, true) == CLEAR, "plan " + units);
            check(resolveSmartButtonMode(units, 0, false) == SELECT, "no reserves " + units);
            check(resolveSmartButtonMode(units, 1, false) == (units < 24 ? FILL : SELECT), "fill " + units);
        }
        int[] out = new int[4];
        for (int w = 240; w <= 2400; w += 120)
        for (int h : new int[]{150, 240, 360, 540, 720, 900, 1080})
        for (int pad : new int[]{2, 8, 16, 32})
        for (int width : new int[]{48, 220, 480, 2500})
        for (int anchor : new int[]{0, w / 2, w}) {
            int left = pad, right = w - 2 * pad, top = pad + 12, barY = h - 56;
            String label = w + "x" + h + "/" + pad + "/" + width + "/" + anchor;
            boolean ok = computePopupBounds(left, right, top, anchor, barY, pad, width, 44, out);
            int size = Math.min(width, right - left);
            check(ok == (size >= 3 * pad + 2 && barY - top >= 6 * pad + 4), "fit " + label);
            if (!ok) continue;
            check(out[2] == size && out[2] > 0, "width " + label);
            check(out[3] > 0 && out[3] == 5 * pad + 4 * Math.min(44, (barY - top - 6 * pad) / 4),
                    "height " + label);
            check(out[0] >= left && out[0] + (long) out[2] <= right, "horizontal " + label);
            check(out[1] >= top && out[1] + (long) out[3] == barY - pad, "vertical " + label);
            check(out[0] == Math.min(right, Math.max(left + size, anchor)) - size, "anchor " + label);
        }
    }

    private static void mobile() {
        check(MODE_DRAG_ORDER == 4, "drag order");
        check(!isTapWithinSlop(0, 0, -1), "negative slop");
        check(!isTapWithinSlop(Integer.MIN_VALUE, 0, 5), "distance overflow");
        long start = 1000000000L;
        for (int x = -12; x <= 12; x++)
        for (int y = -12; y <= 12; y++) {
            boolean near = x * x + y * y <= 100;
            String label = x + "/" + y;
            check(isTapWithinSlop(x, y, 10) == near, "tap " + label);
            check(!shouldTriggerLongPress(319, x, y, 10), "early " + label);
            check(shouldTriggerLongPress(320, x, y, 10) == near, "hold " + label);
            check(isDoubleTapWithinDist(start, start + 380000000L, 7, 7, x, y, 10) == near,
                    "double distance " + label);
        }
        check(!isDoubleTapWithinDist(start, start + 380000001L, 7, 7, 0, 0, 10), "late by 1 ns");
        check(!isDoubleTapWithinDist(start, start + 1, 7, 8, 0, 0, 10), "changed key");
        check(isDoubleTap(0, 7, 7) && isDoubleTap(380, 7, 7), "double boundaries");
        check(!isDoubleTap(-1, 7, 7) && !isDoubleTap(381, 7, 7), "double time");
        check(!isDoubleTap(1, 0, 0) && !isDoubleTap(1, 7, 8), "double key");
        int[] cycle = {0, 1, 2, 0, 0};
        for (int i = -1; i <= 3; i++) check(nextStance(i) == cycle[i + 1], "stance " + i);
        for (int n = -1; n <= 26; n++)
        for (int k = -1; k <= 26; k++) {
            int room = Math.max(0, 24 - Math.max(n, 0));
            check(capJoinCount(n, k, 24) == Math.min(room, Math.max(k, 0)), "join " + n + "/" + k);
        }
        check(capJoinCount(0, 3, -1) == 0, "invalid limit");
    }

    public static void main(String[] args) {
        snapshots();
        march();
        hud();
        mobile();
        check(passed >= 5000, "assertion count");
        System.out.println("Hoi4ArmyUxTest520: PASS (" + passed + " assertions)");
    }
}
