package age.of.civilizations2.jakowski.lukasz;


import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

public final class Hoi4HourlyMarch506 {
    private static boolean validNumber(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    private static boolean validNumber(float v) {
        return !Float.isNaN(v) && !Float.isInfinite(v);
    }

    private Hoi4HourlyMarch506() {}

    public static void invalidateGl() {
        white = null;
    }

    private static final int INITIAL_CAPACITY = 2048;
    private static long[] divIds = new long[INITIAL_CAPACITY];
    private static int[] fromProv = new int[INITIAL_CAPACITY];
    private static int[] toProv = new int[INITIAL_CAPACITY];
    private static double[] progress = new double[INITIAL_CAPACITY];
    private static double[] hourDelta = new double[INITIAL_CAPACITY];
    private static long[] lastHourKey = new long[INITIAL_CAPACITY];
    private static int[] recCiv = new int[INITIAL_CAPACITY];
    private static long[] countryScannedKey;
    private static int[] countryHours;
    private static final byte PROJECT = 3, INVALIDATE = 2, RESUME = 1;
    private static byte[] pendingArrival = new byte[0];
    private static int scanTurn;
    private static boolean[] settled = new boolean[INITIAL_CAPACITY];
    private static long[] hashKeys = new long[hashCapacity(INITIAL_CAPACITY)];
    private static int[] hashSlots = new int[hashKeys.length];
    private static int[] occupied = new int[INITIAL_CAPACITY];
    private static int count;
    private static volatile Routes published;

    // The simulation never changes a published route table. Geometry belongs
    // exclusively to the renderer and expires with this exact set of routes.
    private static final class Routes {
        final int size = count;
        final int[] from = Arrays.copyOf(fromProv, size);
        final int[] to = Arrays.copyOf(toProv, size);
        final int[] civ = Arrays.copyOf(recCiv, size);
        final double[] done = Arrays.copyOf(progress, size);
        final double[] step = Arrays.copyOf(hourDelta, size);
        final boolean[] ended = Arrays.copyOf(settled, size);
        final long[] keys = new long[hashCapacity(size)];
        final int[] slots = new int[keys.length];
        final int[] head, next = new int[size];
        final float[] segDx = new float[size], segDy = new float[size];
        final float[] segLen = new float[size], segAngleDeg = new float[size];
        final float[] segWidth = new float[size];
        // Render keys are boxed once per snapshot, never during a frame.
        final Long[] selectionKeys = new Long[size];

        Routes(int provinces) {
            if (overlay.rows.length < size) overlay = new OverlayScratch(keys.length);
            head = new int[provinces];
            for (int i = size - 1; i >= 0; --i) {
                long id = divIds[i];
                selectionKeys[i] = Long.valueOf(id);
                int bucket = hashBucket(keys, id);
                keys[bucket] = id;
                slots[bucket] = i;
                int origin = from[i];
                if (origin < 0 || origin >= provinces) continue;
                next[i] = head[origin];
                head[origin] = i + 1;
            }
        }

        double interpolatedProgress(int i, double frac) {
            double value = done[i] + step[i] * frac;
            return validNumber(value) ? Math.max(0.0, Math.min(1.0, value)) : -1.0;
        }

        boolean cacheSegment(int i, Province from, float width) {
            if (segWidth[i] != width) {
                Province to = CFG.game.getProvince(this.to[i]);
                if (from == null || to == null) return false;
                float dx = ((float) to.getCenterX() - from.getCenterX()) % width;
                if (dx > width * 0.5f) dx -= width;
                else if (dx < -width * 0.5f) dx += width;
                float dy = (float) from.getCenterY() - to.getCenterY();
                double length = Math.hypot(dx, dy);
                segDx[i] = dx;
                segDy[i] = dy;
                segLen[i] = length <= 520.0 ? (float) length : -1f;
                if (segLen[i] > 0f) segAngleDeg[i] = (float) Math.toDegrees(Math.atan2(dy, dx));
                segWidth[i] = width;
            }
            return segLen[i] > 0f;
        }
    }

    public static synchronized void resetSession() {
        published = null;
        lastGlideRoutes = null;
        lastGlideProv = null;
        clearHash(count);
        countryScannedKey = null;
        countryHours = null;
        pendingArrival = new byte[0];
        count = 0;
    }

    static int hashCapacity(int capacity) {
        return Integer.highestOneBit(Math.max(32, capacity * 2 - 1)) << 1;
    }

    // Positive IDs only. At most half the buckets are occupied.
    static int hashBucket(long[] keys, long id) {
        long mixed = (id ^ (id >>> 33)) * 0xff51afd7ed558ccdL;
        int mask = keys.length - 1;
        int b = (int) (mixed ^ (mixed >>> 33)) & mask;
        while (keys[b] != 0L && keys[b] != id) b = (b + 1) & mask;
        return b;
    }

    static int hashLookup(long[] keys, int[] slots, long id) {
        if (id <= 0L) return -1;
        int b = hashBucket(keys, id);
        return keys[b] == id ? slots[b] : -1;
    }

    private static int find(long id) {
        return hashLookup(hashKeys, hashSlots, id);
    }

    private static void indexDivision(int i) {
        long id = divIds[i];
        int b = hashBucket(hashKeys, id);
        hashKeys[b] = id;
        hashSlots[b] = i;
        occupied[i] = b;
    }

    private static void clearHash(int size) {
        // Bound clearing by the active set even after a large army disbands.
        for (int i = 0; i < size; i++) hashKeys[occupied[i]] = 0L;
    }

    private static void grow() {
        int newCap = divIds.length * 2;
        divIds = Arrays.copyOf(divIds, newCap);
        fromProv = Arrays.copyOf(fromProv, newCap);
        toProv = Arrays.copyOf(toProv, newCap);
        progress = Arrays.copyOf(progress, newCap);
        hourDelta = Arrays.copyOf(hourDelta, newCap);
        settled = Arrays.copyOf(settled, newCap);
        lastHourKey = Arrays.copyOf(lastHourKey, newCap);
        recCiv = Arrays.copyOf(recCiv, newCap);
        hashKeys = new long[hashCapacity(newCap)];
        hashSlots = new int[hashKeys.length];
        occupied = new int[newCap];
        for (int i = 0; i < count; i++) indexDivision(i);
    }

    public static float getDivisionProgress(long divId) {
        Routes routes = published;
        if (routes != null) {
            int i = hashLookup(routes.keys, routes.slots, divId);
            return i < 0 ? 0f : (float) routes.done[i];
        }
        return initialProgress(divId);
    }

    // Before the first completed scan the writer still owns the only table.
    private static synchronized float initialProgress(long divId) {
        int i = find(divId);
        return i < 0 ? 0f : (float) progress[i];
    }

    private static synchronized int advance(long id, int from, int to, double delta, int key, int civId) {
        return advance(id, from, to, delta, (long) key, civId);
    }

    private static synchronized int advance(long id, int from, int to, double delta, long key, int civId) {
        if (id <= 0L) return -1;
        int i = find(id);
        boolean added = i < 0;
        if (added) {
            if (count == divIds.length) grow();
            i = count++;
            divIds[i] = id;
            indexDivision(i);
        }
        recCiv[i] = civId;
        boolean repair = !validNumber(progress[i]);
        boolean sameRoute = !added && fromProv[i] == from && toProv[i] == to;
        if (!sameRoute || repair) {
            // Keep the last hour stamp so a reissued order cannot move twice.
            fromProv[i] = from;
            toProv[i] = to;
            progress[i] = hourDelta[i] = 0.0;
            settled[i] = false;
        }
        if (!added && lastHourKey[i] == key) {
            return progress[i] >= 1.0 - 1e-9 && !settled[i] ? i : -1;
        }
        lastHourKey[i] = key;
        // Recheck access after combat without advancing or submitting the order again.
        if (settled[i]) return i;
        double next = progress[i] + delta;
        boolean arrived = next >= 1.0 - 1e-9;
        progress[i] = arrived ? 1.0 : next;
        hourDelta[i] = arrived ? 0.0 : delta;
        return arrived && !settled[i] ? i : -1;
    }

    private static synchronized void prune(int key) {
        prune((long) key);
    }

    private static synchronized void prune(long key) {
        final long[] scanned = countryScannedKey;
        int oldCount = count;
        for (int i = count - 1; i >= 0; i--) {
            if (lastHourKey[i] == key) continue;
            int civ = recCiv[i];
            if (scanned != null && (civ <= 0 || civ >= scanned.length || scanned[civ] != key)) continue;
            int tail = --count;
            divIds[i] = divIds[tail];
            recCiv[i] = recCiv[tail];
            fromProv[i] = fromProv[tail];
            toProv[i] = toProv[tail];
            progress[i] = progress[tail];
            hourDelta[i] = hourDelta[tail];
            settled[i] = settled[tail];
            lastHourKey[i] = lastHourKey[tail];
        }
        if (oldCount != count) {
            clearHash(oldCount);
            for (int i = 0; i < count; i++) indexDivision(i);
        }
    }

    public static void onHour(int turnId, int hour) {
        onHourChecked(turnId, hour);
    }

    public static synchronized boolean onHourChecked(int turnId, int hour) {
        if (turnId < 0 || hour < 0 || hour >= 24) return false;
        boolean complete = true;
        long absHour = (long) turnId * 24L + hour;
        Game game = CFG.game;
        if (game == null) return false;
        int countries = game.getCivsSize();
        int provinces = game.getProvincesSize();
        long[] scanned = countryScannedKey;
        if (scanned == null || scanned.length != countries) {
            scanned = new long[countries];
            countryHours = countryHours == null ? new int[countries] : Arrays.copyOf(countryHours, countries);
            pendingArrival = Arrays.copyOf(pendingArrival, countries);
            countryScannedKey = scanned;
        }
        if (scanTurn != turnId) {
            Arrays.fill(countryHours, 0);
            scanTurn = turnId;
        }
        int bit = 1 << hour;
        for (int civId = 1; civId < scanned.length; civId++) {
            if ((countryHours[civId] & bit) != 0) {
                scanned[civId] = ~absHour;
                continue;
            }
            scanned[civId] = ~absHour;
            try {
                DivisionModel$State st = DivisionRuntime.state(civId);
                tickCountry(civId, provinces, absHour, st);
                if (pendingArrival[civId] != 0) {
                    if (st == null || st.divisions == null) {
                        complete = false;
                        continue;
                    }
                    finishArrival(civId, st);
                }
                countryHours[civId] |= bit;
                // Native midnight checks this per-country stamp before the global guard.
                if (st != null && countryHours[civId] == 0xFFFFFF) st.marchTurnPlusOne = turnId + 1;
                scanned[civId] = absHour;
            } catch (RuntimeException | LinkageError failure) {
                complete = false;
                // A failed country must not interrupt other countries' marches.
            }
        }
        prune(absHour);
        published = count == 0 ? null : new Routes(provinces);
        return complete;
    }

    private static boolean adjacent(Province p, int to) {
        for (int k = 0; k < p.getNeighboringProvincesSize(); k++)
            if (p.getNeighboringProvinces(k) == to) return true;
        for (int k = 0; k < p.getNeighboringSeaProvincesSize(); k++)
            if (p.getNeighboringSeaProvinces(k) == to) return true;
        return false;
    }

    static int decodeHopProvince(long raw, int provinces) {
        if (raw >= 0L && raw < provinces) return (int) raw;
        if (raw <= 0L || (raw >>> 32) == 0L) return -1;
        int hop = (int) ((raw >>> 32) - 1L);
        return hop >= 0 && hop < provinces ? hop : -1;
    }

    static int decodeFinalProvince(long raw, int provinces) {
        if (raw >= 0L && raw < provinces) return (int) raw;
        if (raw <= 0L || (raw >>> 32) == 0L) return -1;
        long dest = (raw & 0xffffffffL) - 1L;
        return dest >= 0L && dest < provinces ? (int) dest : -1;
    }

    public static int decodeTargetProvince(long raw, int provinces) {
        return decodeHopProvince(raw, provinces);
    }

    private static boolean canEnter(int civ, Province p) {
        Game game = CFG.game;
        int owner = p.getCivID();
        boolean access = owner == civ || (owner > 0 && owner < game.getCivsSize()
                && !game.getCivsAtWar(civ, owner)
                && (game.getCivsAreAllied(civ, owner) || game.getMilitaryAccess(owner, civ) > 0));
        return access && !FrontlineRules.enemyAt(p, civ);
    }

    private static void tickCountry(int civId, int provinces, long key, DivisionModel$State st) {
        if (st == null || st.divisions == null || st.divisions.isEmpty()) return;
        for (int j = 0; j < st.divisions.size(); j++) {
            DivisionModel$Division d = (DivisionModel$Division) st.divisions.get(j);
            if (d == null || !d.moving) continue;
            int from = d.province;
            int hop = decodeHopProvince(d.marchTarget, provinces);
            if (from < 0 || from >= provinces || hop < 0 || from == hop) continue;
            Province pFrom = CFG.game.getProvince(from);
            Province pTo = CFG.game.getProvince(hop);
            if (pFrom == null || pTo == null || !adjacent(pFrom, hop)) continue;
            double delta = computeHourlyStep((float) d.supplies, d.marchWait);
            int index = advance(d.id, from, hop, delta, key, civId);
            if (index < 0) continue;
            boolean safe = canEnter(civId, pTo);
            if (!safe) {
                if (!settled[index]) {
                    // Keep the moving order intact for the native combat phase.
                    d.marchWait = 0;
                    settled[index] = true;
                    if (pendingArrival[civId] == 0) pendingArrival[civId] = RESUME;
                }
                continue;
            }
            settled[index] = true;
            int finalDest = decodeFinalProvince(d.marchTarget, provinces);
            d.province = hop;
            d.moving = false;
            d.marchWait = 0;
            // resume reads both the completed hop and the destination from the packed value.
            if (finalDest < 0 || hop == finalDest) d.marchTarget = 0L;
            pendingArrival[civId] = PROJECT;
        }
    }

    // Advance only after success. A failed stage survives pruning and hour changes.
    private static void finishArrival(int civId, DivisionModel$State st) {
        if (pendingArrival[civId] == PROJECT) {
            DivisionRuntime.project(civId);
            pendingArrival[civId] = INVALIDATE;
        }
        if (pendingArrival[civId] == INVALIDATE) {
            Army378Detail.invalidateFrame();
            pendingArrival[civId] = RESUME;
        }
        // Native resume may mutate the roster. Combat consumes moving orders separately.
        LandMarch.resume(civId, st);
        pendingArrival[civId] = 0;
    }

    private static double computeHourlyStep(float supplies, float marchWait) {
        return baseHourlyStep(supplies, marchWait);
    }

    private static double baseHourlyStep(float supplies, float marchWait) {
        if (!validNumber(supplies)) supplies = 1.0f;
        if (!validNumber(marchWait)) marchWait = 1.0f;
        double hours = marchWait > 1f ? marchWait * 24.0 : 24.0;
        double factor = Math.max(0.20, Math.min(1.0, supplies));
        return Math.max(1.0 / 168, Math.min(1.0 / 6, factor / hours));
    }

    public static int estimateLegHours(float supplies, float marchWait, double progress) {
        return remainingHours(computeHourlyStep(supplies, marchWait), progress);
    }

    private static int remainingHours(double step, double progress) {
        if (step <= 0.0) return -1;
        if (!validNumber(progress)) progress = 0.0;
        progress = Math.max(0.0, Math.min(1.0 - 1e-9, progress));
        double hours = Math.ceil((1.0 - 1e-9 - progress) / step);
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE / 4, hours));
    }

    private static boolean land(Province p) {
        return p != null && !p.getSeaProvince() && p.getWasteland() < 0;
    }

    private static DivisionModel$Division selectedDivision(DivisionModel$State state, Object unit) {
        for (int i = 0; i < state.divisions.size(); i++) {
            DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(i);
            if (d == null || d.id <= 0L || d.men <= 0) continue;
            if (unit == d || (unit instanceof Long && ((Long) unit).longValue() == d.id)) return d;
        }
        return null;
    }

    public static int estimateDirectMarchHours(int civ, int target, List<?> selectedUnits) {
        return estimateDirectMarchHours(civ, target, (Collection<?>) selectedUnits);
    }

    // FieldTouch.units is a Set of IDs. Scan the country's roster without copying the selection.
    static int estimateDirectMarchHours(int civ, int target, Collection<?> selectedUnits) {
        Game game = CFG.game;
        if (game == null || civ <= 0 || civ >= game.getCivsSize()
                || selectedUnits == null || selectedUnits.isEmpty()) return -1;
        int provinces = game.getProvincesSize();
        if (target < 0 || target >= provinces || !land(game.getProvince(target))) return -1;
        Civilization country = game.getCiv(civ);
        if (country == null || country.civGameData == null) return -1;
        DivisionModel$State state = country.civGameData.divisionState;
        if (state == null || state.divisions == null) return -1;
        List<?> list = selectedUnits instanceof List ? (List<?>) selectedUnits : null;
        Iterator<?> ids = list == null ? selectedUnits.iterator() : null;
        Routes routes = published;
        int slowest = -1;
        for (int j = 0; list != null ? j < list.size() : ids.hasNext(); j++) {
            DivisionModel$Division d = selectedDivision(state, list != null ? list.get(j) : ids.next());
            if (d == null) continue;
            int from = d.province;
            if (from < 0 || from >= provinces || from == target) return -1;
            Province origin = game.getProvince(from);
            if (!land(origin)) return -1;
            // The simulation also accepts sea links. A direct land ETA must not use them.
            int k = 0, n = origin.getNeighboringProvincesSize();
            while (k < n && origin.getNeighboringProvinces(k) != target) k++;
            if (k == n) return -1;

            boolean marching = d.moving && decodeHopProvince(d.marchTarget, provinces) == target;
            int i = marching && routes != null ? hashLookup(routes.keys, routes.slots, d.id) : -1;
            boolean sameLeg = i >= 0 && routes.civ[i] == civ && routes.from[i] == from
                    && routes.to[i] == target && !routes.ended[i];
            int hours = remainingHours(computeHourlyStep((float) d.supplies, marching ? d.marchWait : 1f),
                            sameLeg ? routes.done[i] : 0.0);
            if (hours < 0) return -1;
            slowest = Math.max(slowest, hours);
        }
        return slowest;
    }

    private static Object context, glContext;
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

    private static boolean textureReady() {
        if (context != Gdx.app || glContext != Gdx.gl) {
            context = Gdx.app;
            glContext = Gdx.gl;
            white = null;
        }
        if (context == null || glContext == null) return false;
        if (white != null && !Gdx.gl.glIsTexture(white.getTextureObjectHandle())) white = null;
        return true;
    }

    // Screen-space endpoints. Both helpers use the caller's current batch color.
    static void drawLine(SpriteBatch batch, float x, float y, float ex, float ey, float thickness) {
        drawSegment(batch, x, y, ex, ey, thickness, false);
    }

    static void drawArrow(SpriteBatch batch, float x, float y, float ex, float ey, float thickness) {
        drawSegment(batch, x, y, ex, ey, thickness, true);
    }

    private static void drawSegment(SpriteBatch batch, float x, float y, float ex, float ey,
                                    float thickness, boolean arrow) {
        if (batch == null || !validNumber(thickness) || thickness <= 0f) return;
        float dx = ex - x, dy = ey - y;
        float length = (float) Math.hypot(dx, dy);
        if (!validNumber(length) || length <= 0f || !textureReady()) return;
        if (white == null) white = createWhite();
        float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
        stroke(batch, x, y, length, thickness, angle);
        if (arrow) {
            float wing = Math.min(11f, length * 0.5f);
            stroke(batch, ex, ey, wing, thickness, angle - 140f);
            stroke(batch, ex, ey, wing, thickness, angle + 140f);
        }
    }

    private static Province lastGlideProv;
    private static double lastGlideFraction;
    private static float lastGlideDx, lastGlideDy;
    private static float cachedWorldW;

    private static boolean mapReady() {
        return CFG.game != null && CFG.map != null && CFG.map.getMapBG() != null
                && CFG.map.getMapCoordinates() != null;
    }

    private static Routes lastGlideRoutes;

    public static float counterGlideDx(Province p) {
        Routes routes = published;
        if (p == null || routes == null || !mapReady()) return 0f;
        lookupGlide(routes, p);
        return lastGlideDx;
    }

    public static float counterGlideDy(Province p) {
        Routes routes = published;
        if (p == null || routes == null || !mapReady()) return 0f;
        lookupGlide(routes, p);
        return lastGlideDy;
    }

    private static void lookupGlide(Routes routes, Province p) {
        if (!mapReady()) {
            lastGlideProv = null;
            lastGlideDx = lastGlideDy = 0f;
            return;
        }
        float worldW = CFG.map.getMapBG().getWidth();
        double frac = Clock399s43.hourFraction();
        if (routes == lastGlideRoutes && p == lastGlideProv && frac == lastGlideFraction && worldW == cachedWorldW) return;
        lastGlideRoutes = routes;
        cachedWorldW = worldW;
        lastGlideProv = p;
        lastGlideFraction = frac;
        lastGlideDx = lastGlideDy = 0f;
        if (!validNumber(frac) || !validNumber(worldW) || worldW <= 0f) return;
        int id = p.getProvinceID();
        int total = CFG.game.getProvincesSize();
        if (id < 0 || id >= total || id >= routes.head.length) return;
        int best = -1;
        double t = -1.0;
        for (int i = routes.head[id] - 1; i >= 0; i = routes.next[i] - 1) {
            if (routes.ended[i] || routes.to[i] < 0 || routes.to[i] >= total) continue;
            double candidate = routes.interpolatedProgress(i, frac);
            if (candidate > t) {
                best = i;
                t = candidate;
            }
        }
        if (best < 0) return;
        if (!routes.cacheSegment(best, p, worldW)) return;
        lastGlideDx = (float) (routes.segDx[best] * t * 0.90f);
        lastGlideDy = (float) (routes.segDy[best] * t * 0.90f);
    }

    public static boolean suppressLegacyArrows() {
        if (published == null || !mapReady() || CFG.SPECTATOR_MODE || !RTS.isEnabled()
                || CFG.map.getMapScale() == null || Gdx.app == null || Gdx.gl == null) return false;
        float scale = CFG.map.getMapScale().getCurrentScale();
        float worldW = CFG.map.getMapBG().getWidth();
        return validNumber(scale) && scale > 0f && validNumber(worldW) && worldW > 0f;
    }

    public static boolean suppressesLegacyMoveArrow(int civ) {
        if (civ <= 0) return false;
        try {
            return ArmyIntel.full(civ);
        } catch (Throwable ignored) {
            return false;
        }
    }

    // Grow before route publication. Only the render thread writes the arrays.
    private static volatile OverlayScratch overlay = new OverlayScratch(INITIAL_CAPACITY);

    private static final class OverlayScratch {
        final int[] buckets, rows;
        final float[] fractions;

        OverlayScratch(int capacity) {
            buckets = new int[hashCapacity(capacity)];
            rows = new int[capacity];
            fractions = new float[capacity];
        }

        int bucket(Routes routes, int civ, int from, int to) {
            int mask = buckets.length - 1;
            int b = ((civ * 31 + from) * 31 + to) & mask;
            while (buckets[b] != 0) {
                int i = rows[buckets[b] - 1];
                if (routes.civ[i] == civ && routes.from[i] == from && routes.to[i] == to) break;
                b = (b + 1) & mask;
            }
            return b;
        }

        void hide(Routes routes, int civ, int from, int to) {
            int slot = buckets[bucket(routes, civ, from, to)] - 1;
            if (slot >= 0) fractions[slot] = -1f;
        }

        // Cyan orders can also cover a second leg beyond the current march hop.
        void hideOrders(Routes routes, int civ) {
            Civilization country = CFG.game.getCiv(civ);
            if (country == null || country.civGameData == null) return;
            DivisionModel$State state = country.civGameData.divisionState;
            if (state == null || state.orders == null) return;
            for (int i = 0; i < state.orders.size(); i++) {
                DivisionModel$Order order = (DivisionModel$Order) state.orders.get(i);
                if (order == null || order.divisions == null) continue;
                for (int j = 0; j < order.divisions.size(); j++) {
                    if (!FieldTouch.units.contains(order.divisions.get(j))) continue;
                    if (order.viaPlusOne > 0) {
                        int via = order.viaPlusOne - 1;
                        hide(routes, civ, order.from, via);
                        hide(routes, civ, via, order.to);
                    } else {
                        hide(routes, civ, order.from, order.to);
                    }
                    break;
                }
            }
        }

        int collect(Routes routes, int total, double sub) {
            Arrays.fill(buckets, 0);
            int n = 0, lastCiv = 0;
            boolean visible = false;
            int selected = FieldTouch.units == null || FieldTouch.units.isEmpty() ? 0 : FieldTouch.civ;
            boolean hasSelectedCiv = false;
            for (int i = 0; i < routes.size; i++) {
                int civ = routes.civ[i], from = routes.from[i], to = routes.to[i];
                if (routes.ended[i] || routes.done[i] >= 1f || from < 0 || from >= total || to < 0 || to >= total) continue;
                if (lastCiv != civ) {
                    lastCiv = civ;
                    visible = suppressesLegacyMoveArrow(civ);
                }
                if (!visible) continue;
                float p = (float) routes.interpolatedProgress(i, sub);
                if (p < 0f) continue;
                int b = bucket(routes, civ, from, to);
                int slot = buckets[b] - 1;
                if (slot < 0) {
                    slot = n++;
                    buckets[b] = slot + 1;
                    rows[slot] = i;
                    fractions[slot] = p;
                } else if (fractions[slot] >= 0f) {
                    fractions[slot] = Math.max(fractions[slot], p);
                }
                if (civ == selected) {
                    hasSelectedCiv = true;
                    // A selected division wins regardless of iteration order.
                    if (FieldTouch.units.contains(routes.selectionKeys[i])) fractions[slot] = -1f;
                }
            }
            if (hasSelectedCiv) hideOrders(routes, selected);
            return n;
        }
    }

    public static void drawLinearMarchOverlay(SpriteBatch batch) {
        Routes routes = published;
        if (batch == null || routes == null || !mapReady() || CFG.map.getMapScale() == null) return;
        if (!textureReady()) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        float worldW = CFG.map.getMapBG().getWidth();
        if (!validNumber(scale) || !validNumber(worldW) || scale <= 0f || worldW <= 0f) return;
        double rawOx = CFG.map.getMapCoordinates().getPosX();
        double w = worldW;
        float ox = (float) (rawOx - Math.floor(rawOx / w) * w);
        float oy = CFG.map.getMapCoordinates().getPosY();
        double sub = Clock399s43.hourFraction();
        if (!validNumber(sub) || !validNumber(ox) || !validNumber(oy)) return;
        final float thickness = 3f;
        int total = CFG.game.getProvincesSize();
        // Cull in map units and project visible copies into screen pixels.
        float unit = 1f / scale;
        float right = CFG.GAME_WIDTH * unit, bottom = CFG.GAME_HEIGHT * unit;
        float pad = 14f * unit;
        if (!validNumber(right) || !validNumber(bottom) || !validNumber(pad)) return;
        savedColor.set(batch.getColor());
        try {
            OverlayScratch edges = overlay;
            int size = edges.collect(routes, total, sub);
            for (int slot = 0; slot < size; slot++) {
                float p = edges.fractions[slot];
                if (p < 0f) continue;
                int i = edges.rows[slot];
                Province from = CFG.game.getProvince(routes.from[i]);
                if (from == null || !routes.cacheSegment(i, from, worldW)) continue;
                if (routes.segLen[i] > 240f || routes.segLen[i] * scale > 360f) continue;
                float fx = from.getCenterX(), fy = from.getCenterY();
                float y = -(fy + oy), dy = routes.segDy[i], dx = routes.segDx[i];
                if (Math.max(y, y + dy) < -bottom - pad || Math.min(y, y + dy) > pad) continue;
                float x = fx + ox;
                x -= (float) Math.floor((x + Math.max(dx, 0f) + pad) / worldW) * worldW;
                float limit = right + pad - Math.min(dx, 0f);
                if (x > limit) continue;
                float sy = y * scale;
                float my = (y + dy * p) * scale;
                float ey = (y + dy) * scale;
                float length = routes.segLen[i] * scale;
                if (!validNumber(length) || !validNumber(sy) || !validNumber(my) || !validNumber(ey)) continue;
                float wing = Math.min(9f, length * 0.5f);
                float angle = routes.segAngleDeg[i];
                if (white == null) white = createWhite();
                for (; x <= limit; x += worldW) {
                    float sx = x * scale;
                    float mx = (x + dx * p) * scale;
                    float ex = (x + dx) * scale;
                    if (!validNumber(sx) || !validNumber(mx) || !validNumber(ex)) continue;
                    batch.setColor(0.08f, 0.10f, 0.12f, 0.72f);
                    stroke(batch, sx, sy, length, thickness + 1.8f, angle);
                    stroke(batch, ex, ey, wing + 0.9f, thickness + 1.8f, angle - 140f);
                    stroke(batch, ex, ey, wing + 0.9f, thickness + 1.8f, angle + 140f);
                    if (p < 1f) {
                        batch.setColor(0.34f, 0.42f, 0.50f, 0.72f);
                        stroke(batch, mx, my, length * (1f - p), thickness, angle);
                    }
                    batch.setColor(0.36f, 0.84f, 0.42f, 0.94f);
                    if (p > 0f) stroke(batch, sx, sy, length * p, thickness, angle);
                    stroke(batch, ex, ey, wing, thickness, angle - 140f);
                    stroke(batch, ex, ey, wing, thickness, angle + 140f);
                }
            }
        } finally {
            batch.setColor(savedColor);
        }
    }
}
