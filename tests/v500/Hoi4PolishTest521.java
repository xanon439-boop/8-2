package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

public final class Hoi4PolishTest521 {
    private static int passed;
    private static final boolean[] FLAGS = {false, true};

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        passed++;
    }

    private static void topEntries() {
        String[] labels = {"政治", "国策", "科研", "外交", "贸易", "建设", "生产", "陆军", "海军"};
        int[] slots = {
            HudSkin399s43.TOP_POLITICS, HudSkin399s43.TOP_FOCUS, HudSkin399s43.TOP_RESEARCH,
            HudSkin399s43.TOP_DIPLOMACY, HudSkin399s43.TOP_TRADE, HudSkin399s43.TOP_CONSTRUCTION,
            HudSkin399s43.TOP_PRODUCTION, HudSkin399s43.TOP_ARMY, HudSkin399s43.TOP_NAVY
        };
        for (int i = 0; i < labels.length; i++) {
            check(HudSkin399s43.topEntrySlotForLabel(new String(labels[i])) == slots[i], labels[i]);
        }
        for (String label : new String[]{"决议", "", null, "未知", "政治 ", "海军部"}) {
            check(HudSkin399s43.topEntrySlotForLabel(label) == -1, "unexpected slot for " + label);
        }
    }

    private static void split() {
        check(Hoi4ArmyQuick517.computeSplitKeepCount(Integer.MIN_VALUE) == 0, "minimum integer");
        for (int n = -200; n <= 200; n++) {
            int keep = Hoi4ArmyQuick517.computeSplitKeepCount(n);
            String id = "split " + n + " kept " + keep;
            if (n < 2) {
                check(keep == Math.max(0, n), id);
            } else {
                int remain = n - keep;
                check(keep == n / 2, id);
                check(keep + remain == n, id + " total");
                check(keep >= 1 && remain >= 1, id + " empty group");
            }
        }
    }

    private static void warnings() {
        StringBuilder out = new StringBuilder("旧提示");
        for (int fort = 0; fort <= 10; fort++) {
            for (boolean night : FLAGS) {
                for (boolean surrounded : FLAGS) {
                    String id = "fort=" + fort + " night=" + night + " surrounded=" + surrounded;
                    int count = Hoi4MobileCmd517.formatDragWarning(out, "3天", fort, night, surrounded);
                    int expected = (fort > 0 ? 1 : 0) + (night ? 1 : 0) + (surrounded ? 1 : 0);
                    check(count == expected, id + " count=" + count);
                    String text = "3天" + (fort > 0 ? " · 堡" + fort : "")
                            + (night ? " · 夜" : "") + (surrounded ? " · 敌围" : "");
                    check(text.contentEquals(out), id + " expected " + text + " got " + out);
                }
            }
        }
        for (int gap = -5; gap <= 105; gap++) {
            for (boolean surrounded : FLAGS) {
                int expected = surrounded || gap >= 50 ? 2 : gap >= 20 ? 1 : 0;
                int actual = Hoi4MobileCmd517.classifySupplyAlert(gap, surrounded);
                check(actual == expected, "gap=" + gap + " surrounded=" + surrounded + " got " + actual);
            }
        }
    }

    private static void states() {
        int[] counts = {0, 1, 24, 200};
        for (long slot : new long[]{-1L, 0L, 1L, Long.MAX_VALUE}) {
            for (int army : counts) {
                for (int selected : counts) {
                    int expected = slot <= 0 ? (selected == 0 ? 1 : 2) : (army == 0 ? 3 : 4);
                    int actual = Hoi4TacticalHud517.resolveHudState(slot, army, selected);
                    check(actual == expected, "slot=" + slot + " army=" + army
                            + " selected=" + selected + " got " + actual);
                }
            }
        }
    }

    private static void popups() {
        int[][] screens = {{240,150}, {360,640}, {800,480}, {1920,1080}, {2400,1080}};
        int left = 12, top = 8, pad = 4, width = 320;
        for (int[] screen : screens) {
            int right = screen[0] - 16, barY = screen[1] - 40;
            for (int anchor : new int[]{left - 20, screen[0] / 2, right, right + 20}) {
                for (int rows = 1; rows <= 12; rows++) {
                    int[] box = {-1, -1, -1, -1};
                    String id = screen[0] + "x" + screen[1] + " rows=" + rows + " anchor=" + anchor;
                    boolean ok = Hoi4TacticalHud517.computePopupBounds(
                            left, right, top, anchor, barY, pad, width, 44, rows, box);
                    check(ok, id + " missing popup");
                    int x = box[0], y = box[1], w = box[2], h = box[3];
                    id += " " + Arrays.toString(box);
                    check(w > 0 && w <= width, id + " width");
                    check(h >= rows + (rows + 1) * pad, id + " height");
                    check(x >= left, id + " left");
                    check(y >= top, id + " top");
                    check((long) x + w <= right, id + " right");
                    check((long) y + h <= barY - pad, id + " bottom");
                    if (rows == 4) {
                        int[] other = new int[4];
                        check(Hoi4TacticalHud517.computePopupBounds(
                                left, right, top, anchor, barY, pad, width, 44, other)
                                && Arrays.equals(box, other), id + " default rows");
                        Arrays.fill(other, -1);
                        check(Hoi4TacticalHud517.computePopupBounds(
                                left, right, top, anchor, barY, pad, width, other)
                                && Arrays.equals(box, other), id + " default row height");
                    }
                }
            }
        }
        check(!Hoi4TacticalHud517.computePopupBounds(12, 24, 8, 24, 110, 4, 320, 44, 4, new int[4]),
                "insufficient width");
        check(!Hoi4TacticalHud517.computePopupBounds(12, 224, 8, 224, 35, 4, 320, 44, 4, new int[4]),
                "insufficient height");
    }

    public static void main(String[] args) {
        passed = 0;
        topEntries();
        split();
        warnings();
        states();
        popups();
        if (passed < 2000) throw new AssertionError("Only " + passed + " assertions");
        System.out.println("Hoi4PolishTest521: PASS (" + passed + " assertions)");
    }
}
