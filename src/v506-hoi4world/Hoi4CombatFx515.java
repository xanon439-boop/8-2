package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class Hoi4CombatFx515 {
    private Hoi4CombatFx515() {}

    public static void invalidateGl() {
        Hoi4TerrainProps506.invalidateGlow();
        ring = null;
        smoke = null;
        flash = null;
    }

    private static final int MAX_BATTLES = 256;
    private static final int[] provIds = new int[MAX_BATTLES];
    private static final double[] prog = new double[MAX_BATTLES];
    private static final int[] turnStamp = new int[MAX_BATTLES];
    private static final long[] lastMs = new long[MAX_BATTLES];
    private static final long LIFE_MS = 2500L, FADE_MS = 350L;
    private static long pausedAtMs, pausedTotalMs, lastWallMs;
    private static float pauseAlpha = 1f;
    private static boolean frozen;
    private static final int[] seed = new int[MAX_BATTLES];
    private static int count, evictCursor;
    private static Object sessionGame, app, gl;
    private static final Color SAVED_COLOR = new Color();
    private static Texture ring, smoke, flash;

    public static void resetSession() {
        java.util.Arrays.fill(provIds, 0);
        java.util.Arrays.fill(prog, 0.0);
        java.util.Arrays.fill(turnStamp, 0);
        java.util.Arrays.fill(lastMs, 0L);
        java.util.Arrays.fill(seed, 0);
        count = 0;
        evictCursor = 0;
        frozen = false;
        pausedAtMs = pausedTotalMs = lastWallMs = 0L;
        pauseAlpha = 1f;
        sessionGame = CFG.game;
    }

    private static long updateClock() {
        long wallMs = System.nanoTime() / 1000000L;
        // Advance the previous fade first so reversing it preserves brightness.
        float step = lastWallMs == 0L ? 0f : (wallMs - lastWallMs) / (float)FADE_MS;
        pauseAlpha = frozen ? Math.max(0f, pauseAlpha - step) : Math.min(1f, pauseAlpha + step);
        lastWallMs = wallMs;
        boolean paused = Clock399s43.paused();
        if (paused && !frozen) pausedAtMs = wallMs;
        if (!paused && frozen) pausedTotalMs += wallMs - pausedAtMs;
        frozen = paused;
        return (paused ? pausedAtMs : wallMs) - pausedTotalMs;
    }

    public static void onCombatRecorded(int provinceId, int attackerCiv, int defenderCiv, double progress) {
        if (sessionGame != CFG.game) resetSession();
        if (sessionGame == null || provinceId < 0 || provinceId >= CFG.game.getProvincesSize()
                || Double.isNaN(progress) || Double.isInfinite(progress)) return;
        int oldest = count == MAX_BATTLES ? evictCursor : 0, i = 0;
        while (i < count && provIds[i] != provinceId) {
            if (turnStamp[i] < turnStamp[oldest]) oldest = i;
            i++;
        }
        if (i == MAX_BATTLES) {
            i = oldest;
            evictCursor = (evictCursor + 1) % MAX_BATTLES;
        } else if (i == count) count++;
        provIds[i] = provinceId;
        prog[i] = Math.max(1.0, Math.min(99.0, progress));
        turnStamp[i] = Game_Calendar.TURN_ID;
        lastMs[i] = updateClock();
        seed[i] = provinceId * 73856093 ^ attackerCiv * 19349663 ^ defenderCiv * 83492791;
    }

    private static void expire(int turn, long nowMs) {
        for (int i = count - 1; i >= 0; i--) {
            int age = turn - turnStamp[i];
            if (age >= 0 && age <= 1 && nowMs - lastMs[i] < LIFE_MS) continue;
            // The tail has already been checked this frame.
            --count;
            provIds[i] = provIds[count];
            prog[i] = prog[count];
            turnStamp[i] = turnStamp[count];
            lastMs[i] = lastMs[count];
            seed[i] = seed[count];
        }
    }

    private static final int RING = 0, SMOKE = 1, FLASH = 2;

    private static Texture texture(int kind) {
        Pixmap p = new Pixmap(32, 32, Pixmap$Format.RGBA8888);
        try {
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 32; x++) {
                    double dx = x - 15.5, dy = y - 15.5;
                    double r = Math.sqrt(dx * dx + dy * dy) / 16.0;
                    double edge = Math.max(0.0, 1.0 - r);
                    int rgb = 0xffffff00;
                    double alpha;
                    if (kind == RING) {
                        alpha = Math.max(0.0, 1.0 - Math.abs(r - 0.81) / 0.19);
                    } else if (kind == SMOKE) {
                        alpha = edge * edge * (3.0 - 2.0 * edge);
                    } else {
                        double core = Math.max(0.0, 1.0 - r * 3.2);
                        rgb = 0xff000000 | ((int)(140 + 115 * core) << 16)
                                | ((int)(18 + 237 * core) << 8);
                        alpha = Math.min(1.0, edge * edge + core);
                    }
                    p.drawPixel(x, y, rgb | (int)(255 * alpha));
                }
            }
            return new Texture(p);
        } finally {
            p.dispose();
        }
    }

    public static void dispose() {
        releaseTextures();
        resetSession();
        sessionGame = null;
    }

    private static void releaseTexture(Texture texture) {
        if (texture == null) return;
        try {
            texture.dispose();
        } catch (RuntimeException ignored) {
            // Continue releasing the remaining textures.
        }
    }

    private static void releaseTextures() {
        boolean release = app != null && app == Gdx.app && gl != null && gl == Gdx.gl;
        if (release) {
            releaseTexture(ring);
            releaseTexture(smoke);
            releaseTexture(flash);
        }
        ring = smoke = flash = null;
        app = gl = null;
    }

    public static void draw(SpriteBatch batch) {
        if (sessionGame != CFG.game) resetSession();
        if (app != Gdx.app || gl != Gdx.gl) {
            releaseTextures();
            app = Gdx.app;
            gl = Gdx.gl;
        }
        long nowMs = updateClock();
        if (count == 0) return;
        if (!frozen) expire(Game_Calendar.TURN_ID, nowMs);
        if (pauseAlpha <= 0f) return;
        if (count == 0 || batch == null || app == null || gl == null || CFG.map == null) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        if (!(scale >= 0.14f)) return;
        float minSize = Math.min(44f, 6f / scale);
        if (ring != null && !Gdx.gl.glIsTexture(ring.getTextureObjectHandle())) ring = null;
        if (smoke != null && !Gdx.gl.glIsTexture(smoke.getTextureObjectHandle())) smoke = null;
        if (flash != null && !Gdx.gl.glIsTexture(flash.getTextureObjectHandle())) flash = null;
        double width = CFG.map.getMapBG().getWidth();
        double height = CFG.map.getMapBG().getHeight();
        double realWidth = CFG.map.getMapBG().getWidth_Real();
        if (width <= 0 || height <= 0 || realWidth <= 0) return;
        double ox = CFG.map.getMapCoordinates().getPosX();
        double oy = CFG.map.getMapCoordinates().getPosY();
        double margin = Math.max(20.0, minSize + 12.0);
        double right = CFG.GAME_WIDTH / (double) scale + margin;
        double bottom = CFG.GAME_HEIGHT / (double) scale + margin;
        double time = nowMs * 0.001;
        double sinDec = Light397.sunSinDec(), cosDec = Light397.sunCosDec();
        SAVED_COLOR.set(batch.getColor());
        try {
            for (int i = 0; i < count; i++) {
                if (provIds[i] >= CFG.game.getProvincesSize()) continue;
                Province p = CFG.game.getProvince(provIds[i]);
                if (p == null) continue;
                double cy = p.getCenterY(), y = cy + oy;
                if (y < -margin || y > bottom) continue;
                double cx = p.getCenterX(), x = cx + ox;
                x -= Math.floor((x + margin) / width) * width;
                if (x > right) continue;
                if (ring == null) ring = texture(RING);
                if (smoke == null) smoke = texture(SMOKE);
                if (flash == null) flash = texture(FLASH);
                double lat = Math.max(-1.35, Math.min(1.35, (0.5 - cy / height) * 2.4));
                double sun = Math.sin(lat) * sinDec + Math.cos(lat) * cosDec
                        * Light397.hourCos(cx * realWidth / width);
                float night = (float)Math.max(0.0, Math.min(1.0, (0.025 - sun) / 0.115));
                float fade = pauseAlpha * Math.min(1f, (LIFE_MS - (nowMs - lastMs[i])) / (float)FADE_MS);
                if (fade <= 0f) continue;
                for (; x <= right; x += width) {
                    drawBattle(batch, i, (float)x, (float)-y, time, night, minSize, fade);
                }
            }
        } finally {
            batch.setColor(SAVED_COLOR);
        }
    }

    private static void drawBattle(SpriteBatch batch, int i, float x, float y, double time, float night,
                                   float minSize, float fade) {
        double t = time + (seed[i] & 65535) / 4096.0;
        float pulse = (float)Math.sin(t * 3.0);
        float size = Math.max(13f + 2f * pulse, minSize * 1.65f);
        float alpha = (0.66f + 0.18f * pulse) * fade;
        if (prog[i] >= 55) batch.setColor(0.12f, 1f, 0.55f, alpha);
        else if (prog[i] >= 40) batch.setColor(1f, 0.73f, 0.12f, alpha);
        else batch.setColor(1f, 0.19f, 0.12f, alpha);
        batch.draw(ring, x - size / 2, y - size / 2, size, size);

        for (int k = 0; k < 2; k++) {
            double phase = t / 3.8 + k * 0.5;
            float age = (float)(phase - Math.floor(phase));
            size = Math.max(5f + 8f * age, minSize * (1f + 0.6f * age));
            float sx = x + (k == 0 ? -2f : 2f) + 3f * age;
            batch.setColor(0.27f, 0.24f, 0.21f, fade * 0.78f * (1f - age) * Math.min(1f, age * 8f));
            batch.draw(smoke, sx - size / 2, y + 11f * age - size / 2, size, size);
        }

        for (int k = 0; k < 3; k++) {
            double phase = t / 1.65 + k / 3.0;
            float age = (float)(phase - Math.floor(phase)) * 1650f / FADE_MS;
            if (age >= 1f) continue;
            double angle = (seed[i] >>> 16) * 0.0000958738 + k * 2.0943951;
            float fx = x + 3f * (float)Math.cos(angle);
            float fy = y + 3f * (float)Math.sin(angle);
            size = Math.max(7f + 4f * night, minSize) * (1f + 0.7f * age);
            batch.setColor(0.78f, 0.70f, 0.59f, fade * 0.6f * (1f - age));
            batch.draw(ring, fx - size / 2, fy - size / 2, size, size);
            size = Math.max((7f + 4f * night) * (1f - 0.35f * age), minSize);
            batch.setColor(1f, 1f, 1f, fade * (0.88f + 0.12f * night) * (1f - age * age));
            batch.draw(flash, fx - size / 2, fy - size / 2, size, size);
        }
    }
}
