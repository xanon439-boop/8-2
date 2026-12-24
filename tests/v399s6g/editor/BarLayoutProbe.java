package age.of.civilizations2.jakowski.lukasz;

/**
 * v399s6g 归属页工具条 AssignBar400.layout() 离线版式探针：
 * 参照 tests/v399s6e/board/LayoutProbe 覆盖 8 种屏幕（含挖孔安全区、横竖屏、密度 2.0–3.0），
 * 断言 6 个按钮均在安全区内、不进入顶部与底部保留区、互不重叠、尺寸 >= 48dp、间距 >= 8dp。
 */
public final class BarLayoutProbe {
    private static final class Screen {
        final int w;
        final int h;
        final float density;
        final int left;
        final int top;
        final int right;
        final int bottom;
        final int topReserve;
        final int bottomReserve;

        Screen(int w, int h, float density, int left, int top, int right, int bottom,
                int topReserve, int bottomReserve) {
            this.w = w;
            this.h = h;
            this.density = density;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.topReserve = topReserve;
            this.bottomReserve = bottomReserve;
        }

        String label() {
            return w + "x" + h + "@" + density + "(" + left + "," + top + "," + right + "," + bottom + ")";
        }
    }

    private static final Screen[] SCREENS = new Screen[] {
            new Screen(1280, 720, 2.0f, 0, 0, 0, 0, 110, 150),
            new Screen(1920, 1080, 2.63f, 0, 0, 0, 0, 145, 200),
            new Screen(2400, 1080, 2.75f, 0, 0, 0, 0, 150, 210),
            new Screen(2340, 1080, 3.0f, 132, 66, 0, 0, 155, 210),
            new Screen(2400, 1080, 2.75f, 0, 0, 132, 66, 150, 210),
            new Screen(1600, 720, 2.0f, 0, 0, 0, 0, 110, 150),
            new Screen(2048, 1536, 2.0f, 0, 0, 0, 0, 120, 180),
            new Screen(1080, 2340, 2.75f, 0, 96, 0, 66, 150, 210)
    };

    private static void fail(String screen, String rule, String detail) {
        System.err.println("BarLayoutProbe 断言失败 | 屏幕=" + screen + " | 断言=" + rule + " | 详情=" + detail);
        System.exit(1);
    }

    public static void main(String[] args) {
        boolean sawSingleCol = false;
        boolean sawTwoCol = false;

        for (int si = 0; si < SCREENS.length; si++) {
            Screen sc = SCREENS[si];
            String lbl = sc.label();
            int textH = Math.round(14f * sc.density);
            int maxTextW = textH * 4; // “撤销一笔” 4 个汉字
            int[][] rects = AssignBar400.layout(
                    sc.w, sc.h, sc.density,
                    sc.left, sc.top, sc.right, sc.bottom,
                    sc.topReserve, sc.bottomReserve,
                    maxTextW, textH
            );
            if (rects == null || rects.length != AssignBar400.COUNT) {
                fail(lbl, "按钮数量", "期望 " + AssignBar400.COUNT + " 实际 " + (rects == null ? "null" : rects.length));
            }

            int touch = AssignBar400.dp(sc.density, AssignBar400.BTN_MIN_DP);
            int gap = AssignBar400.dp(sc.density, AssignBar400.GAP_DP);
            int safeX0 = sc.left;
            int safeY0 = sc.top;
            int safeX1 = sc.w - sc.right;
            int safeY1 = sc.h - sc.bottom;
            int minY = sc.top + sc.topReserve;
            int maxY = sc.h - sc.bottom - sc.bottomReserve;

            int distinctX = 1;
            int firstX = rects[0][0];
            for (int i = 0; i < rects.length; i++) {
                int x = rects[i][0];
                int y = rects[i][1];
                int w = rects[i][2];
                int h = rects[i][3];
                if (x != firstX) distinctX = 2;

                if (x < safeX0 || y < safeY0 || x + w > safeX1 || y + h > safeY1) {
                    fail(lbl, "安全区", "btn[" + i + "]=[" + x + "," + y + "," + (x + w) + "," + (y + h)
                            + "] safe=[" + safeX0 + "," + safeY0 + "," + safeX1 + "," + safeY1 + "]");
                }
                if (y < minY || y + h > maxY) {
                    fail(lbl, "顶底保留区", "btn[" + i + "] y=[" + y + "," + (y + h)
                            + "] allow=[" + minY + "," + maxY + "]");
                }
                if (w < touch || h < touch) {
                    fail(lbl, "最小尺寸48dp", "btn[" + i + "] w=" + w + " h=" + h + " touch=" + touch);
                }
            }
            if (distinctX == 1) sawSingleCol = true;
            else sawTwoCol = true;

            for (int i = 0; i < rects.length; i++) {
                int[] a = rects[i];
                for (int j = i + 1; j < rects.length; j++) {
                    int[] b = rects[j];
                    int dx = Math.max(b[0] - (a[0] + a[2]), a[0] - (b[0] + b[2]));
                    int dy = Math.max(b[1] - (a[1] + a[3]), a[1] - (b[1] + b[3]));
                    if (dx < 0 && dy < 0) {
                        fail(lbl, "互不重叠", "btn[" + i + "] 与 btn[" + j + "] 重叠");
                    }
                    if (dx < gap && dy < gap) {
                        fail(lbl, "间距>=8dp", "btn[" + i + "] 与 btn[" + j + "] dx=" + dx + " dy=" + dy + " gap=" + gap);
                    }
                }
            }
            System.out.println(lbl + " | cols=" + distinctX + " | btn=" + rects[0][2] + "x" + rects[0][3] + " gap=" + gap);
        }

        if (!sawSingleCol || !sawTwoCol) {
            fail("-", "单双列覆盖", "sawSingleCol=" + sawSingleCol + " sawTwoCol=" + sawTwoCol);
        }
        System.out.println("PASS: BarLayoutProbe 8 组屏幕全部通过");
    }
}
