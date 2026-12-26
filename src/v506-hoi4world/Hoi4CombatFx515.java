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
    private static final int[] attackers = new int[MAX_BATTLES], defenders = new int[MAX_BATTLES];
    private static final int[] srcProv = new int[MAX_BATTLES];
    private static final boolean[] armored = new boolean[MAX_BATTLES], surrounded = new boolean[MAX_BATTLES];
    private static final int MAX_WIPES = 32;
    private static final long WIPE_MS = 900L;
    private static final int[] wipeProv = new int[MAX_WIPES], wipeSeed = new int[MAX_WIPES];
    private static final long[] wipeStartMs = new long[MAX_WIPES];
    private static int wipeCount;
    private static final Color LABEL = new Color(), SAVED_FONT = new Color();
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

    public static synchronized void resetSession() {
        java.util.Arrays.fill(srcProv, -1);
        java.util.Arrays.fill(armored, false);
        java.util.Arrays.fill(surrounded, false);
        java.util.Arrays.fill(wipeProv, -1);
        java.util.Arrays.fill(wipeStartMs, 0L);
        java.util.Arrays.fill(wipeSeed, 0);
        wipeCount = 0;
        java.util.Arrays.fill(provIds, 0);
        java.util.Arrays.fill(attackers, 0);
        java.util.Arrays.fill(defenders, 0);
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

    public static synchronized void onCombatRecorded(int provinceId, int attackerCiv, int defenderCiv, double progress) {
        upsert(provinceId, attackerCiv, defenderCiv, progress);
    }

    public static synchronized void noteDirectionalBattle(int defProv, int atkProv, int atkCiv, int defCiv,
                                                           double progress, boolean encircled, boolean isArmored) {
        int i = upsert(defProv, atkCiv, defCiv, progress);
        if (i < 0) return;
        srcProv[i] = atkProv;
        armored[i] = isArmored;
        surrounded[i] = encircled;
    }

    private static int upsert(int provinceId, int attackerCiv, int defenderCiv, double progress) {
        if (sessionGame != CFG.game) resetSession();
        if (sessionGame == null || provinceId < 0 || provinceId >= CFG.game.getProvincesSize()
                || Double.isNaN(progress) || Double.isInfinite(progress)) return -1;
        int oldest = count == MAX_BATTLES ? evictCursor : 0, i = 0;
        while (i < count && provIds[i] != provinceId) {
            if (turnStamp[i] < turnStamp[oldest]) oldest = i;
            i++;
        }
        int turn = Game_Calendar.TURN_ID;
        long nowMs = updateClock();
        boolean sameBattle = i < count && isLive(i, turn, nowMs)
                && attackers[i] == attackerCiv && defenders[i] == defenderCiv;
        if (i == count) {
            if (count == MAX_BATTLES) {
                i = oldest;
                evictCursor = (evictCursor + 1) % MAX_BATTLES;
            } else count++;
        }
        if (!sameBattle) {
            srcProv[i] = -1;
            armored[i] = surrounded[i] = false;
        }
        provIds[i] = provinceId;
        attackers[i] = attackerCiv;
        defenders[i] = defenderCiv;
        prog[i] = Math.max(1.0, Math.min(99.0, progress));
        turnStamp[i] = turn;
        lastMs[i] = nowMs;
        seed[i] = provinceId * 73856093 ^ attackerCiv * 19349663 ^ defenderCiv * 83492791;
        return i;
    }

    public static synchronized void notePocketWipe(int provId) {
        if (sessionGame != CFG.game) resetSession();
        if (sessionGame == null || provId < 0 || provId >= CFG.game.getProvincesSize()) return;
        long now = updateClock();
        expireWipes(now);
        int oldest = 0;
        for (int i = 0; i < wipeCount; i++) {
            if (wipeProv[i] == provId) return;
            if (wipeStartMs[i] < wipeStartMs[oldest]) oldest = i;
        }
        int slot = wipeCount < MAX_WIPES ? wipeCount++ : oldest;
        wipeProv[slot] = provId;
        wipeStartMs[slot] = now;
        wipeSeed[slot] = provId * 73856093 ^ (int)now;
    }

    private static void expireWipes(long now) {
        for (int i = wipeCount - 1; i >= 0; i--) {
            if (now - wipeStartMs[i] < WIPE_MS) continue;
            --wipeCount;
            wipeProv[i] = wipeProv[wipeCount];
            wipeStartMs[i] = wipeStartMs[wipeCount];
            wipeSeed[i] = wipeSeed[wipeCount];
        }
    }

    private static boolean isLive(int i, int turn, long nowMs) {
        int age = turn - turnStamp[i];
        return age >= 0 && age <= 1 && nowMs - lastMs[i] < LIFE_MS;
    }

    private static void expire(int turn, long nowMs) {
        for (int i = count - 1; i >= 0; i--) {
            if (isLive(i, turn, nowMs)) continue;
            // The tail has already been checked this frame.
            --count;
            provIds[i] = provIds[count];
            attackers[i] = attackers[count];
            defenders[i] = defenders[count];
            prog[i] = prog[count];
            turnStamp[i] = turnStamp[count];
            lastMs[i] = lastMs[count];
            seed[i] = seed[count];
            srcProv[i] = srcProv[count];
            armored[i] = armored[count];
            surrounded[i] = surrounded[count];
            srcProv[count] = -1;
            attackers[count] = defenders[count] = 0;
            armored[count] = surrounded[count] = false;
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

    public static synchronized void draw(SpriteBatch batch) {
        if (sessionGame != CFG.game) resetSession();
        if (app != Gdx.app || gl != Gdx.gl) {
            releaseTextures();
            app = Gdx.app;
            gl = Gdx.gl;
        }
        long nowMs = updateClock();
        expireWipes(nowMs);
        if (!frozen) expire(Game_Calendar.TURN_ID, nowMs);
        if (pauseAlpha <= 0f) return;
        if ((count == 0 && wipeCount == 0) || batch == null || app == null || gl == null || CFG.map == null) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        if (!(scale >= 0.14f) || Float.isInfinite(scale)) return;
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
        boolean medium = scale >= 0.35f, full = scale >= 0.75f;
        double margin = Math.max(26.0, minSize * 1.5 + 12.0);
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
                double cx = p.getCenterX(), x = cx + ox;
                double dx = 0, sy = y, distance = 0;
                if (medium && srcProv[i] >= 0 && srcProv[i] != provIds[i] && srcProv[i] < CFG.game.getProvincesSize()) {
                    Province source = CFG.game.getProvince(srcProv[i]);
                    if (source != null) {
                        dx = cx - source.getCenterX();
                        dx -= Math.floor(dx / width + 0.5) * width;
                        sy = source.getCenterY() + oy;
                        distance = Math.sqrt(dx * dx + (y - sy) * (y - sy));
                        if (distance < 6 || distance > 450) {
                            dx = distance = 0;
                            sy = y;
                        }
                    }
                }
                float arcH = full ? (float)Math.min(62, distance * 0.26) : 0f;
                if (Math.max(y, sy) < -margin || Math.min(y, sy) - arcH > bottom) continue;
                // Cull wrapped defender copies against the full source-to-target interval.
                double left = -margin + Math.min(0, dx), limit = right + Math.max(0, dx);
                x -= Math.floor((x - left) / width) * width;
                if (x > limit) continue;
                if (ring == null) ring = texture(RING);
                if (medium && smoke == null) smoke = texture(SMOKE);
                if (medium && flash == null) flash = texture(FLASH);
                double lat = Math.max(-1.35, Math.min(1.35, (0.5 - cy / height) * 2.4));
                double sun = Math.sin(lat) * sinDec + Math.cos(lat) * cosDec
                        * Light397.hourCos(cx * realWidth / width);
                float night = (float)Math.max(0.0, Math.min(1.0, (0.025 - sun) / 0.115));
                float fade = pauseAlpha * Math.min(1f, (LIFE_MS - (nowMs - lastMs[i])) / (float)FADE_MS);
                if (fade <= 0f) continue;
                for (; x <= limit; x += width) {
                    drawBattle(batch, i, (float)x, (float)-y, time, night, minSize, fade, medium, full);
                    if (distance > 0) drawFire(batch, i, (float)(x - dx), (float)sy, (float)x, (float)y,
                            (float)distance, arcH, time, minSize, fade);
                }
            }
            if (wipeCount > 0) drawWipes(batch, nowMs, scale, ox, oy, width);
        } finally {
            batch.setColor(SAVED_COLOR);
        }
    }

    // Trajectories use map coordinates (positive Y down). Negate only at the batch boundary.
    private static void streak(SpriteBatch batch, float ax, float ay, float bx, float by, float thickness) {
        float dx = bx - ax, dy = ay - by;
        float length = (float)Math.sqrt(dx * dx + dy * dy);
        if (length < 0.01f) return;
        batch.draw(flash, ax, -ay - thickness / 2, 0f, thickness / 2, length, thickness,
                1f, 1f, (float)Math.toDegrees(Math.atan2(dy, dx)), 0, 0, 32, 32, false, false);
    }

    private static void burst(SpriteBatch batch, float x, float y, float size, float alpha) {
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(flash, x - size / 2, -y - size / 2, size, size);
    }

    private static float cycle(double phase) {
        return (float)(phase - Math.floor(phase));
    }

    private static void drawFire(SpriteBatch batch, int i, float sx, float sy, float ex, float ey,
                                 float distance, float arcH, double time, float minSize, float fade) {
        double t = time + (seed[i] & 65535) / 4096.0;
        float dx = ex - sx, dy = ey - sy;
        float thickness = Math.max(2.4f, minSize * 0.55f);
        float span = Math.min(0.38f, Math.max(14f, minSize * 2f) / distance);
        for (int k = 0; k < 2; k++) {
            float u = cycle(t / 0.86 + k * 0.5);
            float v = Math.max(0f, u - span);
            float jitter = (k == 0 ? 1f : -1f) * (1f + ((seed[i] >>> (k * 4)) & 15) * 0.1f) / distance;
            float head = jitter * 4f * u * (1f - u), tail = jitter * 4f * v * (1f - v);
            batch.setColor(1f, k == 0 ? 1f : 0.79f, k == 0 ? 0.91f : 0.42f, fade);
            streak(batch, sx + dx * v - dy * tail, sy + dy * v + dx * tail,
                    sx + dx * u - dy * head, sy + dy * u + dx * head, thickness);
            if (u < 0.2f) {
                float power = armored[i] ? 1.5f : 1f;
                burst(batch, sx, sy, Math.max(11f, minSize) * power, fade * 0.66f * power * (1f - 5f * u));
            }
        }
        if (arcH <= 0f) return;
        for (int k = 0; k < (armored[i] ? 2 : 1); k++) {
            float phase = cycle(t / 2.1 + k * 0.5);
            float u = Math.min(1f, phase / 0.88f);
            float h = k == 0 ? arcH : arcH * 0.72f;
            float x = sx + dx * u, y = sy + dy * u - 4f * h * u * (1f - u);
            if (u >= 1f) {
                burst(batch, ex, ey, 17f, fade * (1f - phase) / 0.12f);
                continue;
            }
            burst(batch, x, y, Math.max(6f, minSize), fade);
            for (int j = 0; j < 3 && u > 0f; j++) {
                u = Math.max(0f, u - 0.04f);
                float tx = sx + dx * u, ty = sy + dy * u - 4f * h * u * (1f - u);
                batch.setColor(1f, 0.86f, 0.52f, fade * (0.9f - j * 0.3f));
                streak(batch, tx, ty, x, y, thickness);
                x = tx;
                y = ty;
            }
        }
    }

    private static void drawWipes(SpriteBatch batch, long now, float scale, double ox, double oy, double width) {
        float unit = Math.max(1f, 0.5f / scale);
        double pad = 72.0 * unit;
        double right = CFG.GAME_WIDTH / (double)scale + pad;
        double bottom = CFG.GAME_HEIGHT / (double)scale + pad;
        for (int i = 0; i < wipeCount; i++) {
            if (wipeProv[i] >= CFG.game.getProvincesSize()) continue;
            Province p = CFG.game.getProvince(wipeProv[i]);
            if (p == null) continue;
            float y = (float)(p.getCenterY() + oy);
            if (y < -pad || y > bottom) continue;
            double x = p.getCenterX() + ox;
            x -= Math.floor((x + pad) / width) * width;
            if (x > right) continue;
            if (ring == null) ring = texture(RING);
            float t = (now - wipeStartMs[i]) / (float)WIPE_MS;
            float remaining = 1f - t;
            float alpha = pauseAlpha * remaining * (float)Math.sqrt(remaining);
            float radius = unit * (6f + (34f + (wipeSeed[i] & 7)) * (1f - remaining * remaining));
            for (; x <= right; x += width) {
                float cx = (float)x;
                batch.setColor(1f, 0.84f - 0.68f * t, 0.09f, alpha);
                batch.draw(ring, cx - radius, -y - radius, radius * 2, radius * 2);
                if (scale >= 0.35f && t < 0.24f) {
                    if (flash == null) flash = texture(FLASH);
                    burst(batch, cx, y, 35f * unit, pauseAlpha * (1f - t / 0.24f));
                }
                if (scale >= 0.50f && CFG.fontMain != null) drawLabel(batch, cx, y, scale, t, alpha);
            }
        }
    }

    private static void drawLabel(SpriteBatch batch, float x, float y, float scale, float t, float alpha) {
        float oldX = CFG.fontMain.getData().scaleX, oldY = CFG.fontMain.getData().scaleY;
        SAVED_FONT.set(CFG.fontMain.getColor());
        try {
            CFG.fontMain.getData().setScale(0.85f / scale, 0.85f / scale);
            LABEL.set(1f, 0.86f, 0.38f, alpha);
            CFG.drawTextWithShadow(batch, "歼灭!", Math.round(x - 18f / scale),
                    Math.round(y - (22f + 15f * t) / scale), LABEL);
        } finally {
            CFG.fontMain.getData().setScale(oldX, oldY);
            CFG.fontMain.setColor(SAVED_FONT);
        }
    }

    private static void drawBattle(SpriteBatch batch, int i, float x, float y, double time, float night,
                                   float minSize, float fade, boolean medium, boolean full) {
        double t = time + (seed[i] & 65535) / 4096.0;
        float pulse = (float)Math.sin(t * 3.0);
        float size = Math.max(13f + 2f * pulse, minSize * 1.65f);
        float alpha = (0.66f + 0.18f * pulse) * fade;
        if (prog[i] >= 55) batch.setColor(0.12f, 1f, 0.55f, alpha);
        else if (prog[i] >= 40) batch.setColor(1f, 0.73f, 0.12f, alpha);
        else batch.setColor(1f, 0.19f, 0.12f, alpha);
        batch.draw(ring, x - size / 2, y - size / 2, size, size);
        if (surrounded[i]) {
            float warning = (float)Math.sin(t * 5.5);
            float outer = size * (1.55f + 0.08f * warning);
            batch.setColor(0.95f, 0.14f, 0.12f, fade * (0.72f + 0.26f * warning));
            batch.draw(ring, x - outer / 2, y - outer / 2, outer, outer);
        }
        if (!medium) return;

        for (int k = 0; k < (full ? 2 : 1); k++) {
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
