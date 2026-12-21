package age.of.civilizations2.jakowski.lukasz;

/** Render-only interpolation between province centres. */
public final class MoveInterp399s43 {
    private MoveInterp399s43() {}

    /** Use only simulation time so pausing holds the current position. */
    public static float subHourProgress() {
        float fraction = Clock399s43.hourFraction();
        return fraction > 0f ? Math.min(fraction, 0.99999994f) : 0f;
    }

    public static float lerpX(float x0, float x1, float width) {
        return lerpX(x0, x1, width, Clock399s43.turnProgress());
    }

    public static float lerpY(float y0, float y1) {
        return lerpY(y0, y1, Clock399s43.turnProgress());
    }

    /** Wrap the shortest horizontal displacement back into map coordinates. */
    public static float lerpX(float x0, float x1, float width, float progress) {
        if (!(width > 0f)) return lerpY(x0, x1, progress);
        if (!(progress > 0f)) return x0;
        if (progress >= 1f) return x1;
        float dx = (x1 - x0) % width;
        if (dx > width * 0.5f) dx -= width;
        else if (dx < -width * 0.5f) dx += width;
        float x = (x0 + dx * progress) % width;
        return x < 0f ? x + width : x;
    }

    public static float lerpY(float y0, float y1, float progress) {
        if (!(progress > 0f)) return y0;
        if (progress >= 1f) return y1;
        return y0 + (y1 - y0) * progress;
    }
}
