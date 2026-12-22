package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Top-left coordinates. The caller owns the reusable [x, y, width, height] array. */
public final class Hoi4Drawer500 {
    private Hoi4Drawer500() {}

    public static void computeLeftDrawerRect(int screenW, int screenH, int safeLeft, int safeTop,
            int safeRight, int safeBottom, float density, int topReserveY, int bottomReserveY,
            int[] outRect) {
        int gap = Math.max(4, Math.round(8.0f * density));
        int touch = Hoi4Theme500.minTouchSize(density);
        int left = Math.max(0, safeLeft);
        int top = Math.max(Math.max(0, safeTop), topReserveY);
        int right = screenW - Math.max(0, safeRight);
        int mapStart = (int) (screenW * 55L / 100);
        int bottom = Math.min(screenH - Math.max(0, safeBottom),
                bottomReserveY > 0 ? bottomReserveY : screenH);
        // Collapse margins before sacrificing the close target or covering the live map.
        if (Math.min(right, mapStart) - left < touch || bottom - top < touch) {
            outRect[0] = outRect[1] = outRect[2] = outRect[3] = 0;
            return;
        }
        int dx = Math.min(gap, Math.min(mapStart - left - touch, (right - left - touch) / 2));
        int dy = Math.min(gap, (bottom - top - touch) / 2);
        outRect[0] = left + dx;
        outRect[1] = top + dy;
        outRect[2] = Math.min(mapStart, right - dx) - outRect[0];
        outRect[3] = bottom - dy - outRect[1];
    }

    public static void computeFromHud(int screenW, int screenH, int safeLeft, int safeTop,
            int safeRight, int safeBottom, float density, int[] outRect) {
        int top;
        int bottom;
        try {
            top = Math.max(HudLayout399s43.flagY + HudLayout399s43.flagH,
                    HudLayout399s43.statsY + HudLayout399s43.statsH);
            top = Math.max(top, HudLayout399s43.actionsY + HudLayout399s43.actionsH);
            top = Math.max(top, HudLayout399s43.alertsY + HudLayout399s43.alertsH);
            top = Math.max(top, HudLayout399s43.clockY + HudLayout399s43.clockH);
            bottom = HudLayout399s43.armyH > 0 ? HudLayout399s43.armyY : screenH;
        } catch (LinkageError | RuntimeException unavailable) {
            // Use safe insets if the HUD is unavailable during startup.
            top = 0;
            bottom = screenH;
        }
        computeLeftDrawerRect(screenW, screenH, safeLeft, safeTop, safeRight, safeBottom,
                density, top, bottom, outRect);
        // A HUD at the top edge leaves no space, even though zero means no reserve.
        if (bottom <= 0) outRect[3] = 0;
    }

    public static boolean containsPoint(int[] rect, int px, int py) {
        return px >= rect[0] && py >= rect[1]
                && px < rect[0] + rect[2] && py < rect[1] + rect[3];
    }

    /** Reuse this rectangle for both containsPoint and drawCloseButton. */
    public static void computeCloseRect(int[] drawer, float density, int[] outRect) {
        int minTouch = Hoi4Theme500.minTouchSize(density);
        int drawerW = Math.max(0, drawer[2]);
        int closeW = Math.min(drawerW, Math.max(drawerW / 3, minTouch));
        int titleW = drawerW - closeW;
        outRect[0] = drawer[0] + titleW;
        outRect[1] = drawer[1];
        outRect[2] = closeW;
        outRect[3] = Math.max(0, Math.min(drawer[3], minTouch));
    }

    public static void drawDrawerShell(SpriteBatch sb, int x, int y, int w, int h) {
        plate(sb, HudSkin399s43.PANEL_METAL, Hoi4Theme500.BG_DRAWER, x, y, w, h);
    }

    public static void drawDrawerHeader(SpriteBatch sb, int x, int y, int w, int h) {
        plate(sb, HudSkin399s43.DRAWER_HEADER, Hoi4Theme500.BG_HEADER, x, y, w, h);
    }

    public static void drawDrawerCard(SpriteBatch sb, int x, int y, int w, int h) {
        plate(sb, HudSkin399s43.DRAWER_CARD, Hoi4Theme500.BG_CARD, x, y, w, h);
    }

    public static void drawCloseButton(SpriteBatch sb, int x, int y, int w, int h) {
        plate(sb, HudSkin399s43.DRAWER_CLOSE, Hoi4Theme500.BG_BUTTON, x, y, w, h);
    }

    private static final Color saved = new Color(1f, 1f, 1f, 1f);

    private static void plate(SpriteBatch sb, int slot, Color fill, int x, int y, int w, int h) {
        if (sb == null || w <= 0 || h <= 0) return;
        boolean close = slot == HudSkin399s43.DRAWER_CLOSE;
        saved.set(sb.getColor());
        try {
            if (close ? HudSkin399s43.drawIconFit(sb, slot, x, y, w, h, 1f)
                      : HudSkin399s43.draw(sb, slot, x, y, w, h)) return;
            Image pixel = ImageManager.getImage(Images.pix255_255_255);
            if (pixel == null) return;
            sb.setColor(fill);
            pixel.draw(sb, x, y, w, h);
            sb.setColor(Hoi4Theme500.BORDER_BRASS);
            pixel.draw(sb, x, y, w, 1);
            pixel.draw(sb, x, y + h - 1, w, 1);
            pixel.draw(sb, x, y, 1, h);
            pixel.draw(sb, x + w - 1, y, 1, h);
            if (close) {
                int side = Math.min(w, h) / 2;
                int stroke = Math.max(1, side / 8);
                int left = x + (w - side) / 2, top = y + (h - side) / 2;
                sb.setColor(Hoi4Theme500.BORDER_BRASS_HI);
                for (int i = 0; i <= side - stroke; i++) {
                    pixel.draw(sb, left + i, top + i, stroke, stroke);
                    pixel.draw(sb, left + side - stroke - i, top + i, stroke, stroke);
                }
            }
        } finally {
            sb.setColor(saved);
        }
    }
}
