package age.of.civilizations2.jakowski.lukasz;

/** Top-left coordinates. The caller owns the reusable [x, y, width, height] array. */
public final class Hoi4Drawer500 {
    private Hoi4Drawer500() {}

    private static int gap(float density) {
        return Math.max(4, Math.round(8.0f * density));
    }

    public static void computeLeftDrawerRect(int screenW, int screenH, int safeLeft, int safeTop,
            int safeRight, int safeBottom, float density, int topReserveY, int bottomReserveY,
            int[] outRect) {
        int gap = gap(density);
        int x = Math.max(0, safeLeft) + gap;
        int y = Math.max(Math.max(0, safeTop), topReserveY) + gap;
        int width = Math.round(screenW * 0.55f) - x;
        int available = screenW - x - Math.max(0, safeRight) - gap;
        int bottom = Math.min(screenH - Math.max(0, safeBottom),
                bottomReserveY > 0 ? bottomReserveY : screenH) - gap;
        int height = Math.max(0, bottom - y);
        outRect[0] = x;
        outRect[1] = y;
        outRect[2] = Math.max(0, Math.min(width, available));
        outRect[3] = height;
    }

    public static void computeFromHud(int screenW, int screenH, int safeLeft, int safeTop,
            int safeRight, int safeBottom, float density, int[] outRect) {
        int top = 0;
        int bottom = screenH - Math.max(0, safeBottom);
        try {
            top = Math.max(HudLayout399s43.flagY + HudLayout399s43.flagH,
                    HudLayout399s43.statsY + HudLayout399s43.statsH);
            top = Math.max(top, HudLayout399s43.actionsY + HudLayout399s43.actionsH);
            top = Math.max(top, HudLayout399s43.alertsY + HudLayout399s43.alertsH);
            top = Math.max(top, HudLayout399s43.clockY + HudLayout399s43.clockH);
            if (HudLayout399s43.armyH > 0) {
                bottom = Math.min(bottom, HudLayout399s43.armyY);
            }
        } catch (LinkageError | RuntimeException unavailable) {
            // Use safe insets if the HUD is unavailable during startup.
            top = 0;
            bottom = screenH - Math.max(0, safeBottom);
        }
        computeLeftDrawerRect(screenW, screenH, safeLeft, safeTop, safeRight, safeBottom,
                density, top, bottom, outRect);
        // A short viewport can leave less room than the preferred minimum.
        outRect[3] = Math.max(0, Math.min(outRect[3], bottom - gap(density) - outRect[1]));
    }

    public static boolean containsPoint(int[] rect, int px, int py) {
        return px >= rect[0] && py >= rect[1]
                && px < rect[0] + rect[2] && py < rect[1] + rect[3];
    }
}
