package age.of.civilizations2.jakowski.lukasz;


import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;

public final class Hoi4HourlyMarch506 {
    private Hoi4HourlyMarch506() {}

    private static final int INITIAL_CAPACITY = 2048;
    private static long[] divIds = new long[INITIAL_CAPACITY];
    private static int[] fromProv = new int[INITIAL_CAPACITY];
    private static int[] toProv = new int[INITIAL_CAPACITY];
    private static float[] progress = new float[INITIAL_CAPACITY];
    private static float[] hourDelta = new float[INITIAL_CAPACITY];
    private static int[] lastHourKey = new int[INITIAL_CAPACITY];
    private static int count;

    public static void resetSession() {
        count = 0;
    }

    private static int find(long id) {
        for (int i = 0; i < count; i++) {
            if (divIds[i] == id) return i;
        }
        return -1;
    }

    public static float getDivisionProgress(long divId) {
        int i = find(divId);
        return i < 0 ? 0f : progress[i];
    }

    private static boolean advance(long id, int from, int to, float delta, int key) {
        int i = find(id);
        if (i < 0) {
            i = count++;
            divIds[i] = id;
            fromProv[i] = -1;
        } else if (lastHourKey[i] == key) {
            return false;
        }
        if (progress[i] >= 1f || fromProv[i] != from || toProv[i] != to) {
            fromProv[i] = from;
            toProv[i] = to;
            progress[i] = 0f;
        }
        lastHourKey[i] = key;
        hourDelta[i] = delta;
        float next = progress[i] + delta;
        // Allow for float accumulation over up to 72 hourly additions.
        if (next >= 1f - 0.000001f) {
            progress[i] = 1f;
            hourDelta[i] = 0f;
            return true;
        }
        progress[i] = next;
        return false;
    }

    private static void prune(int key) {
        for (int i = count - 1; i >= 0; i--) {
            if (lastHourKey[i] == key) continue;
            int tail = --count;
            divIds[i] = divIds[tail];
            fromProv[i] = fromProv[tail];
            toProv[i] = toProv[tail];
            progress[i] = progress[tail];
            hourDelta[i] = hourDelta[tail];
            lastHourKey[i] = lastHourKey[tail];
        }
    }

    public static void onHour(int turnId, int hour) {
        if (turnId < 0 || hour < 0 || hour >= 24) return;
        int key = turnId * 24 + hour;
        Game game = CFG.game;
        if (game == null) return;
        int countries = game.getCivsSize();
        int provinces = game.getProvincesSize();
        for (int civId = 1; civId < countries; civId++) {
            try {
                tickCountry(civId, provinces, key);
            } catch (RuntimeException | LinkageError failure) {
                // A failed country must not interrupt other countries' marches.
            }
        }
        prune(key);
    }

    private static boolean adjacent(Province p, int to) {
        for (int k = 0; k < p.getNeighboringProvincesSize(); k++)
            if (p.getNeighboringProvinces(k) == to) return true;
        for (int k = 0; k < p.getNeighboringSeaProvincesSize(); k++)
            if (p.getNeighboringSeaProvinces(k) == to) return true;
        return false;
    }

    private static void tickCountry(int civId, int provinces, int key) {
        DivisionModel$State st = DivisionRuntime.state(civId);
        if (st == null || st.divisions == null || st.divisions.isEmpty()) return;
        boolean arrived = false;
        for (int j = 0; j < st.divisions.size(); j++) {
            DivisionModel$Division d = (DivisionModel$Division) st.divisions.get(j);
            if (d == null || !d.moving) continue;
            int from = d.province;
            if (from <= 0 || from >= provinces || d.marchTarget <= 0
                    || d.marchTarget >= provinces || from == d.marchTarget) continue;
            int to = (int) d.marchTarget;
            if (to <= 0) continue;
            Province pFrom = CFG.game.getProvince(from);
            Province pTo = CFG.game.getProvince(to);
            if (pFrom == null || pTo == null || !adjacent(pFrom, to)) continue;
            if (count >= divIds.length) {
                int newCap = divIds.length * 2;
                divIds = Arrays.copyOf(divIds, newCap);
                fromProv = Arrays.copyOf(fromProv, newCap);
                toProv = Arrays.copyOf(toProv, newCap);
                progress = Arrays.copyOf(progress, newCap);
                hourDelta = Arrays.copyOf(hourDelta, newCap);
                lastHourKey = Arrays.copyOf(lastHourKey, newCap);
            }
            float delta = computeHourlyStep((float) d.supplies, d.marchWait);
            if (advance(d.id, from, to, delta, key)) {
                d.marchWait = 0;
                arrived = true;
            }
        }
        // Resume once after scanning, since resume can mutate the division list.
        if (arrived) LandMarch.resume(civId, st);
    }

    private static float computeHourlyStep(float supplies, float marchWait) {
        float hours = marchWait > 1f ? marchWait * 24f : 24f;
        return Math.max(1f / 72f, Math.min(1f / 6f, Math.min(1f, supplies) / hours));
    }

    private static Object context;
    private static Texture white;
    private static final Color savedColor = new Color();

    private static Texture createWhite() {
        Pixmap pixels = new Pixmap(2, 2, Pixmap$Format.RGBA8888);
        try {
            pixels.setColor(Color.WHITE);
            pixels.fill();
            return new Texture(pixels);
        } finally {
            pixels.dispose();
        }
    }

    // Rotate about the middle of the left edge.
    private static void stroke(SpriteBatch batch, float x, float y, float length,
                               float thickness, float angle) {
        float half = thickness * 0.5f;
        batch.draw(white, x, y - half, 0f, half, length, thickness,
                1f, 1f, angle, 0, 0, 2, 2, false, false);
    }

    public static void drawLinearMarchOverlay(SpriteBatch batch) {
        if (batch == null || count == 0 || CFG.game == null || CFG.map == null) return;
        if (context != Gdx.app) {
            context = Gdx.app;
            white = null;
        }
        if (context == null) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        float worldW = CFG.map.getMapBG().getWidth_Real();
        if (!(scale > 0f && worldW > 0f)) return;
        float ox = CFG.map.getMapCoordinates().getPosX();
        float oy = CFG.map.getMapCoordinates().getPosY();
        float sub = MoveInterp399s43.subHourProgress();
        int total = CFG.game.getProvincesSize();
        // Cull in map units and project visible copies into screen pixels.
        float unit = 1f / scale;
        float right = CFG.GAME_WIDTH * unit, bottom = CFG.GAME_HEIGHT * unit;
        float pad = 10f * unit;
        savedColor.set(batch.getColor());
        try {
            for (int i = 0; i < count; i++) {
                if (progress[i] >= 1f || fromProv[i] >= total || toProv[i] >= total) continue;
                if (fromProv[i] <= 0 || toProv[i] <= 0) continue;
                Province from = CFG.game.getProvince(fromProv[i]);
                Province to = CFG.game.getProvince(toProv[i]);
                if (from == null || to == null) continue;
                float fx = from.getCenterX(), fy = from.getCenterY();
                float tx = to.getCenterX(), ty = to.getCenterY();
                if (Math.hypot(tx - fx, ty - fy) > 220f) continue;
                float y = -(fy + oy), dy = fy - ty;
                if (Math.max(y, y + dy) < -bottom - pad || Math.min(y, y + dy) > pad) continue;
                float dx = (tx - fx) % worldW;
                if (dx > worldW * 0.5f) dx -= worldW;
                else if (dx < -worldW * 0.5f) dx += worldW;
                float x = fx + ox;
                x -= (float) Math.floor((x + Math.max(dx, 0f) + pad) / worldW) * worldW;
                float limit = right + pad - Math.min(dx, 0f);
                if (x > limit || (dx == 0f && dy == 0f)) continue;
                float p = Math.min(1.0f, progress[i] + hourDelta[i] * sub);
                float sy = -(fy + oy) * scale;
                float my = -(MoveInterp399s43.lerpY(fy, ty, p) + oy) * scale;
                float length = (float) Math.sqrt(dx * dx + dy * dy) * scale;
                float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (white == null) white = createWhite();
                for (; x <= limit; x += worldW) {
                    float sx = x * scale;
                    float mx = (x + dx * p) * scale;
                    batch.setColor(0.10f, 0.12f, 0.08f, 0.92f);
                    stroke(batch, sx, sy, length, 6f, angle);
                    batch.setColor(0.79f, 0.61f, 0.30f, 1f);
                    stroke(batch, sx, sy, length, 4f, angle);
                    batch.setColor(0.32f, 0.76f, 0.35f, 1f);
                    stroke(batch, sx, sy, length * p, 3f, angle);
                    batch.setColor(0.08f, 0.14f, 0.08f, 1f);
                    batch.draw(white, mx - 5f, my - 4f, 10f, 8f);
                    batch.setColor(0.32f, 0.76f, 0.35f, 1f);
                    batch.draw(white, mx - 4f, my - 3f, 8f, 6f);
                    for (int side = -1; side <= 1; side += 2) {
                        float back = angle + side * 140f;
                        batch.setColor(0.08f, 0.14f, 0.08f, 1f);
                        stroke(batch, mx, my, 9f, 5f, back);
                        batch.setColor(1f, 0.86f, 0.49f, 1f);
                        stroke(batch, mx, my, 8f, 3f, back);
                    }
                }
            }
        } finally {
            batch.setColor(savedColor);
        }
    }
}
