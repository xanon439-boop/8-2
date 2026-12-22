package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;

/** Shared palette. Treat the Color instances as read-only. */
public final class Hoi4Theme500 {
    private Hoi4Theme500() {}

    // #1B2023
    public static final float BG_DRAWER_R = 0x1B / 255.0f;
    public static final float BG_DRAWER_G = 0x20 / 255.0f;
    public static final float BG_DRAWER_B = 0x23 / 255.0f;
    public static final float BG_DRAWER_A = 0.96f;
    public static final Color BG_DRAWER = new Color(
            BG_DRAWER_R, BG_DRAWER_G, BG_DRAWER_B, BG_DRAWER_A);

    // #232A2E
    public static final float BG_CARD_R = 0x23 / 255.0f;
    public static final float BG_CARD_G = 0x2A / 255.0f;
    public static final float BG_CARD_B = 0x2E / 255.0f;
    public static final float BG_CARD_A = 0.95f;
    public static final Color BG_CARD = new Color(
            BG_CARD_R, BG_CARD_G, BG_CARD_B, BG_CARD_A);

    // #2B3338
    public static final float BG_HEADER_R = 0x2B / 255.0f;
    public static final float BG_HEADER_G = 0x33 / 255.0f;
    public static final float BG_HEADER_B = 0x38 / 255.0f;
    public static final float BG_HEADER_A = 0.98f;
    public static final Color BG_HEADER = new Color(
            BG_HEADER_R, BG_HEADER_G, BG_HEADER_B, BG_HEADER_A);

    // #323C42
    public static final float BG_SELECTED_R = 0x32 / 255.0f;
    public static final float BG_SELECTED_G = 0x3C / 255.0f;
    public static final float BG_SELECTED_B = 0x42 / 255.0f;
    public static final float BG_SELECTED_A = 0.98f;
    public static final Color BG_SELECTED = new Color(
            BG_SELECTED_R, BG_SELECTED_G, BG_SELECTED_B, BG_SELECTED_A);

    // #2C3532
    public static final float BG_BUTTON_R = 0x2C / 255.0f;
    public static final float BG_BUTTON_G = 0x35 / 255.0f;
    public static final float BG_BUTTON_B = 0x32 / 255.0f;
    public static final float BG_BUTTON_A = 0.96f;
    public static final Color BG_BUTTON = new Color(
            BG_BUTTON_R, BG_BUTTON_G, BG_BUTTON_B, BG_BUTTON_A);

    // #8A7240
    public static final float BORDER_BRASS_R = 0x8A / 255.0f;
    public static final float BORDER_BRASS_G = 0x72 / 255.0f;
    public static final float BORDER_BRASS_B = 0x40 / 255.0f;
    public static final float BORDER_BRASS_A = 0.95f;
    public static final Color BORDER_BRASS = new Color(
            BORDER_BRASS_R, BORDER_BRASS_G, BORDER_BRASS_B, BORDER_BRASS_A);

    // #BFA15F
    public static final float BORDER_BRASS_HI_R = 0xBF / 255.0f;
    public static final float BORDER_BRASS_HI_G = 0xA1 / 255.0f;
    public static final float BORDER_BRASS_HI_B = 0x5F / 255.0f;
    public static final float BORDER_BRASS_HI_A = 1.0f;
    public static final Color BORDER_BRASS_HI = new Color(
            BORDER_BRASS_HI_R, BORDER_BRASS_HI_G, BORDER_BRASS_HI_B, BORDER_BRASS_HI_A);

    // #E6E1D3
    public static final float TEXT_MAIN_R = 0xE6 / 255.0f;
    public static final float TEXT_MAIN_G = 0xE1 / 255.0f;
    public static final float TEXT_MAIN_B = 0xD3 / 255.0f;
    public static final float TEXT_MAIN_A = 1.0f;
    public static final Color TEXT_MAIN = new Color(
            TEXT_MAIN_R, TEXT_MAIN_G, TEXT_MAIN_B, TEXT_MAIN_A);

    // #9DA6AA
    public static final float TEXT_MUTED_R = 0x9D / 255.0f;
    public static final float TEXT_MUTED_G = 0xA6 / 255.0f;
    public static final float TEXT_MUTED_B = 0xAA / 255.0f;
    public static final float TEXT_MUTED_A = 1.0f;
    public static final Color TEXT_MUTED = new Color(
            TEXT_MUTED_R, TEXT_MUTED_G, TEXT_MUTED_B, TEXT_MUTED_A);

    // #5E9E5E
    public static final float ACCENT_GREEN_R = 0x5E / 255.0f;
    public static final float ACCENT_GREEN_G = 0x9E / 255.0f;
    public static final float ACCENT_GREEN_B = 0x5E / 255.0f;
    public static final float ACCENT_GREEN_A = 1.0f;
    public static final Color ACCENT_GREEN = new Color(
            ACCENT_GREEN_R, ACCENT_GREEN_G, ACCENT_GREEN_B, ACCENT_GREEN_A);

    // #C44D4D
    public static final float ACCENT_RED_R = 0xC4 / 255.0f;
    public static final float ACCENT_RED_G = 0x4D / 255.0f;
    public static final float ACCENT_RED_B = 0x4D / 255.0f;
    public static final float ACCENT_RED_A = 1.0f;
    public static final Color ACCENT_RED = new Color(
            ACCENT_RED_R, ACCENT_RED_G, ACCENT_RED_B, ACCENT_RED_A);

    public static int compactHeaderHeight(float density) {
        return minTouchSize(density);
    }

    public static int minTouchSize(float density) {
        return Math.max(44, (int) Math.ceil(48.0 * density));
    }

    private static boolean sameRgb(Color c, Color fill) {
        final float tolerance = 0.5f / 255f;
        return Math.abs(c.r - fill.r) <= tolerance && Math.abs(c.g - fill.g) <= tolerance
                && Math.abs(c.b - fill.b) <= tolerance;
    }

    /** Remap a caller-owned fill in place, leaving its alpha untouched. */
    public static void rethemeColor(Color c) {
        if (c == null || !(c.b > c.r + 0.03f && c.b > 0.08f && c.r < 0.25f)
                || c.g > c.b || sameRgb(c, BG_SELECTED) || sameRgb(c, BG_DRAWER)
                || sameRgb(c, BG_CARD) || sameRgb(c, BG_HEADER) || sameRgb(c, BG_BUTTON)) {
            return;
        }
        float luma = 0.2126f * c.r + 0.7152f * c.g + 0.0722f * c.b;
        Color fill = luma < 0.14f ? BG_DRAWER : luma < 0.18f ? BG_CARD : BG_HEADER;
        c.r = fill.r;
        c.g = fill.g;
        c.b = fill.b;
    }
}
