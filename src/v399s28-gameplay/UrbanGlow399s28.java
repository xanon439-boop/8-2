package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;

/** Night lights for the 1936 Earth map, using its existing light pass and radial texture. */
final class UrbanGlow399s28 {
    private UrbanGlow399s28() {}

    // Stable directions and varying radii avoid concentric dots or a rotating sparkle.
    private static final float[] DX = {1f, .924f, .707f, .383f, 0, -.383f, -.707f, -.924f,
            -1f, -.924f, -.707f, -.383f, 0, .383f, .707f, .924f};
    private static final float[] DY = {0, .383f, .707f, .924f, 1f, .924f, .707f, .383f,
            0, -.383f, -.707f, -.924f, -1f, -.924f, -.707f, -.383f};
    private static int[] seen = new int[0];
    private static int[] seeds = new int[0];
    private static float[] weights = new float[0];
    private static float[] preparedSizes = new float[0];
    private static int preparedCount;

    private static boolean earthMap;

    // geography() uses EARTH_Y only for Earth/ at 4440 x 2600. Custom
    // maps have a separate latitude fit and retain the legacy light pass.
    // Only touch the renderer's size cache. City levels, names and province owners stay intact.
    static void prepare(float[] x, float[] y, float[] sizes, int n, double[] fit, double[] earth) {
        earthMap = fit != null && fit == earth && MapStyle399s17.isCityLights();
        preparedCount = 0;
        if (!earthMap || n <= 0) return;
        if (seeds.length < n) seeds = new int[n];
        if (weights.length < n) {
            weights = new float[n];
            preparedSizes = new float[n];
        }
        int length = 16;
        while (length < n * 2) length <<= 1;
        if (seen.length < length) seen = new int[length];
        else Arrays.fill(seen, 0, length, 0);
        int mask = length - 1;
        for (int i = 0; i < n; i++) {
            preparedSizes[i] = 0f;
            int px = (int) x[i], py = (int) y[i];
            if (px < 0 || px >= 4440 || py < 0 || py >= 2600) {
                sizes[i] = 0;
                continue;
            }
            int key = ((py << 13) | px) + 1;
            int seed = key * 0x9e3779b9;
            seed ^= seed >>> 16;
            seeds[i] = seed;
            int slot = seed & mask;
            while (seen[slot] != 0 && seen[slot] != key) slot = (slot + 1) & mask;
            if (seen[slot] == key) {
                sizes[i] = 0;
                continue;
            }
            seen[slot] = key;
            float rank = UrbanAtlas399s28.size(px, py);
            if (rank < 0) rank = 2; // Unlisted settlements in an edited map.
            sizes[i] = rank == 0f ? 0f : .72f + .16f * rank;
            preparedSizes[i] = sizes[i];
            weights[i] = weightOf(sizes[i]);
        }
        preparedCount = n;
    }

    private static float weightOf(float size) {
        return Math.max(0f, Math.min(1f, (size - .72f) / 1.6f));
    }

    private static void point(SpriteBatch batch, Texture glow, float x, float y,
                              float diameter, float alpha, float green, float blue) {
        if (alpha < .004f) return;
        batch.setColor(1f, green, blue, alpha);
        float half = diameter * .5f;
        batch.draw(glow, x - half, y - half, diameter, diameter);
    }

    private static boolean aligned(float[] m) {
        return m != null && m.length >= 16 && m[15] == 1f
                && m[1] == 0f && m[4] == 0f && m[8] == 0f && m[9] == 0f
                && m[3] == 0f && m[7] == 0f && m[11] == 0f
                && Math.abs(m[0]) > 0f && Math.abs(m[5]) > 0f;
    }

    // Test each submitted world copy in clip space, after pan and zoom.
    private static boolean outside(SpriteBatch batch, float x, float y, float radius) {
        if (batch.getProjectionMatrix() == null || batch.getTransformMatrix() == null) return false;
        float[] p = batch.getProjectionMatrix().val;
        float[] t = batch.getTransformMatrix().val;
        if (!aligned(p) || !aligned(t)) return false;
        float sx = p[0] * t[0], sy = p[5] * t[5];
        float cx = sx * x + (p[0] * t[12] + p[12]);
        float cy = sy * y + (p[5] * t[13] + p[13]);
        float rx = Math.abs(sx) * radius, ry = Math.abs(sy) * radius;
        if (!(rx > 0f && ry > 0f && Math.abs(cx) + Math.abs(cy) + rx + ry <= Float.MAX_VALUE))
            return false;
        return Math.abs(cx) > 1.0001f + rx || Math.abs(cy) > 1.0001f + ry;
    }

    static void draw(SpriteBatch batch, Texture glow, float left, float bottom, float diameter,
                     int index, float size) {
        if (!earthMap || !MapStyle399s17.isCityLights()) {
            float original = batch.getPackedColor();
            try {
                CityLights399a.draw(batch, glow, left, bottom, diameter, index, size);
            } finally {
                batch.setPackedColor(original);
            }
            return;
        }
        if (!(size > 0 && diameter > 0 && diameter <= Float.MAX_VALUE)) return;
        boolean prepared = index >= 0 && index < preparedCount;
        float weight = prepared && preparedSizes[index] == size ? weights[index] : weightOf(size);
        float x = left + diameter * .5f, y = bottom + diameter * .5f;
        float setting = MapStyle399s17.lightSizeMul();
        float core = diameter * Math.min(1.18f, setting * 1.67f) * (.92f + .12f * weight);
        if (!(core > 0)) return;
        // Seven satellites reach at most .807 core radii including their edges.
        float radius = core * (weight >= .35f ? .89f : .5f);
        if (outside(batch, x, y, radius)) return;
        // Sun and blackout vary per light. Reuse only within this submission.
        float night = batch.getColor().a;
        if (!(night > 0f)) return;
        int seed = prepared ? seeds[index] : index;
        float fade = MapStyle399s17.cityDrawFade(diameter, seed, .82f + 1.03f * weight);
        float power = night * fade;
        if (!(power > .005f)) return;
        float color = batch.getPackedColor();
        try {
            if (weight >= .35f) {
                point(batch, glow, x, y, core * 1.78f, power * MapStyle399s17.lightHaloAlphaMul()
                        * (.25f + .44f * weight), .74f, .53f);
            }
            point(batch, glow, x, y, core, power * (.26f + .73f * weight), .95f, .81f);
            if (weight < .44f) return;
            // Small lights in broken arcs on the two sides of the core.
            // Additional streets fade in only as the map is magnified.
            int hash = seed;
            int count = MapStyle399s17.satelliteCount(Math.min(7, Math.round(weight * 10f) - 3));
            float streetAlpha = power * (.28f + .32f * weight);
            for (int i = 0; i < count; i++) {
                hash = 1664525 * hash + 1013904223;
                int angle = (seed + 7 * i + (hash >>> 30)) & 15;
                float offset = core * (.23f + .048f * i + ((hash >>> 20) & 7) * .012f);
                float scale = .24f + ((hash >>> 12) & 7) * .024f;
                point(batch, glow, x + DX[angle] * offset, y + DY[angle] * offset,
                        core * scale, MapStyle399s17.satelliteAlpha(streetAlpha, i),
                        .82f + .06f * (i & 1), .62f);
            }
        } finally {
            batch.setPackedColor(color);
        }
    }
}
