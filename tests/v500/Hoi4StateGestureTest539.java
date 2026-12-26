package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class Hoi4StateGestureTest539 {
    private static int passed;
    private static final int WIDTH = 70, HEIGHT = 60, SIZE = WIDTH * HEIGHT;
    private static final int LAND = 3780, LIMIT = 12, DIRTY = 25;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        passed++;
    }

    private static void hud() {
        int saved = CFG.GAME_HEIGHT;
        try {
            CFG.GAME_HEIGHT = 1080;
            int edge = HudRoot399s43.topHudSafeBottom();
            check(edge >= 0 && edge <= 1080, "HUD outside 1080: " + edge);
            // Screen Y increases downwards. Touching the edge does not overlap it.
            check(HudRoot399s43.isAboveTopHud(edge - 1f), "above HUD boundary");
            check(!HudRoot399s43.isAboveTopHud(edge), "equal to HUD boundary");
            check(!HudRoot399s43.isAboveTopHud(edge + 1f), "below HUD boundary");
            check(!HudRoot399s43.isAboveTopHud(Float.NaN), "NaN");
            check(HudRoot399s43.isAboveTopHud(Float.NEGATIVE_INFINITY), "negative infinity");
            for (int h : new int[] {0, -1}) {
                CFG.GAME_HEIGHT = h;
                check(HudRoot399s43.topHudSafeBottom() == 0, "invalid height " + h);
            }
        } finally {
            CFG.GAME_HEIGHT = saved;
        }
    }

    private static void emptyQueue(long id) {
        int[] out = {-77};
        check(Hoi4Waypoint539.queuedHopCount(id) == 0, "stale hops " + id);
        check(Hoi4Waypoint539.peekNextWaypoint(id) == -1, "stale head " + id);
        check(Hoi4Waypoint539.readDivWaypoints(id, out) == 0 && out[0] == -77,
                "empty read " + id);
    }

    private static void expectQueue(long id, int[] expected) {
        check(Hoi4Waypoint539.queuedHopCount(id) == expected.length, "hop count " + id);
        check(Hoi4Waypoint539.peekNextWaypoint(id) == expected[0], "head " + id);
        check(Hoi4Waypoint539.readDivWaypoints(id, null) == 0, "null buffer " + id);
        check(Hoi4Waypoint539.readDivWaypoints(id, new int[0]) == 0, "zero capacity " + id);
        int[] shortBuf = {-1};
        check(Hoi4Waypoint539.readDivWaypoints(id, shortBuf) == 1 && shortBuf[0] == expected[0],
                "truncated read " + id);
        int[] out = new int[expected.length + 1];
        Arrays.fill(out, -77);
        check(Hoi4Waypoint539.readDivWaypoints(id, out) == expected.length, "full read " + id);
        check(Arrays.equals(Arrays.copyOf(out, expected.length), expected), "route " + id);
        check(out[expected.length] == -77, "overwrote tail " + id);
        check(Hoi4Waypoint539.queuedHopCount(id) == expected.length, "destructive read " + id);
    }

    private static void waypoints() {
        Game saved = CFG.game;
        try {
            if (saved == null || saved.getProvincesSize() <= 13) CFG.game = new Game();
            if (CFG.game.getProvincesSize() <= 13) {
                java.lang.reflect.Field size = Game.class.getDeclaredField("iProvincesSize");
                size.setAccessible(true);
                size.setInt(CFG.game, 14);
            }
            DivisionModel$State state = DivisionRuntime.state(1);
            check(state != null && DivisionRuntime.active(1), "inactive waypoint fixture");
            int originalSize = state.divisions.size();
            try {
                for (long id = 101; id <= 103; id++) {
                    DivisionModel$Division d = new DivisionModel$Division();
                    d.id = id;
                    d.men = 1000;
                    d.province = 10;
                    state.divisions.add(d);
                }
                Hoi4Waypoint539.resetSession();
                emptyQueue(-1L);
                emptyQueue(Long.MAX_VALUE);
                Hoi4Waypoint539.clearDivisions(null);
                int[] route = {11, 12, 11, 13};
                int[] remaining = {12, 11, 13};
                List<Long> ids = Arrays.asList(101L, 102L, 101L, 103L, 102L);
                check(!Hoi4Waypoint539.commitChain(1, null, route, 4), "null divisions");
                check(!Hoi4Waypoint539.commitChain(1, ids, null, 4), "null route");
                check(!Hoi4Waypoint539.commitChain(1, ids, route, 0), "zero length");
                emptyQueue(101L);
                // Compare a single order with duplicates. A nonconsecutive return to 11 is intentional.
                check(Hoi4Waypoint539.commitChain(1, Arrays.asList(101L), route, 4), "single order");
                expectQueue(101L, remaining);
                DivisionModel$Division lead = DivisionModel.find(state, 101L);
                lead.moving = true;
                check(Hoi4Waypoint539.advanceHourly() == 0, "advanced in transit");
                expectQueue(101L, remaining);
                lead.moving = false;
                lead.province = 11;
                check(Hoi4Waypoint539.advanceHourly() == 1, "arrival at 11");
                expectQueue(101L, new int[] {11, 13});
                lead.province = 10;
                Hoi4Waypoint539.resetSession();
                emptyQueue(101L);
                int[] repeated = {11, 11, 12, 12, 11, 13, 13, 99};
                check(Hoi4Waypoint539.commitChain(1, ids, repeated, 7), "group order");
                for (long id = 101; id <= 103; id++) expectQueue(id, remaining);
                Hoi4Waypoint539.clearDivision(102L);
                emptyQueue(102L);
                expectQueue(101L, remaining);
                expectQueue(103L, remaining);
                Hoi4Waypoint539.clearDivisions(Arrays.asList(101L, 103L, 101L));
                for (long id = 101; id <= 103; id++) emptyQueue(id);
                check(Hoi4Waypoint539.commitChain(1, ids, route, 4), "requeue");
                Hoi4Waypoint539.resetSession();
                for (long id = 101; id <= 103; id++) emptyQueue(id);
                check(Hoi4Waypoint539.estimateChainHours(10, null, 2) == 0, "null estimate");
                check(Hoi4Waypoint539.estimateChainHours(10, new int[0], 1) == 0, "empty estimate");
                check(Hoi4Waypoint539.estimateChainHours(10, route, -1) == 0, "negative length");
                int hours = Hoi4Waypoint539.estimateChainHours(10, route, route.length);
                int over = Hoi4Waypoint539.estimateChainHours(10, route, route.length + 1);
                check(hours >= 0 && (over == 0 || over == hours), "oversize estimate " + over);
                check(Hoi4Waypoint539.estimateChainHours(-1, new int[] {-1, Integer.MAX_VALUE}, 2) >= 0,
                        "invalid province estimate");
            } finally {
                state.divisions.subList(originalSize, state.divisions.size()).clear();
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("waypoint map fixture", e);
        } finally {
            Hoi4Waypoint539.resetSession();
            CFG.game = saved;
        }
    }

    private static void deleteMode() {
        Hoi4MobileCmd517.resetSession();
        check(!Hoi4MobileCmd517.isDeleteMode(), "initial delete mode");
        Hoi4MobileCmd517.toggleDeleteMode();
        check(Hoi4MobileCmd517.isDeleteMode(), "toggle on");
        Hoi4MobileCmd517.toggleDeleteMode();
        check(!Hoi4MobileCmd517.isDeleteMode(), "toggle off");
        Hoi4MobileCmd517.toggleDeleteMode();
        check(Hoi4MobileCmd517.isDeleteMode(), "before cancel");
        Hoi4MobileCmd517.cancelDeleteMode();
        check(!Hoi4MobileCmd517.isDeleteMode(), "cancel");
        Hoi4MobileCmd517.cancelDeleteMode();
        check(!Hoi4MobileCmd517.isDeleteMode(), "repeat cancel");
        Hoi4MobileCmd517.toggleDeleteMode();
        check(Hoi4MobileCmd517.isDeleteMode(), "before reset");
        Hoi4MobileCmd517.resetSession();
        check(!Hoi4MobileCmd517.isDeleteMode(), "delete mode survived reset");
        check(Hoi4MobileCmd517.getSelectedCount() == 0, "selection survived reset");
    }

    // Each of the 5 x 6 regions has a 10-tile sea lane and a four-tile
    // moat around one isolated land tile. Adjacency is land-only, no wrapping.
    private static final class World {
        final boolean[] sea = new boolean[SIZE];
        final int[] regions = new int[SIZE];
        final int[][] adj = new int[SIZE][];
        final String[] names = new String[SIZE];

        World() {
            for (int p = 0; p < SIZE; p++) {
                int x = p % WIDTH, y = p / WIDTH;
                regions[p] = (y / 10) * 5 + x / 14;
                sea[p] = x % 14 == 13 || Math.abs(x % 14 - 6) + Math.abs(y % 10 - 5) == 1;
                names[p] = "Province-" + p;
            }
            int land = 0, islands = 0;
            for (int p = 0; p < SIZE; p++) {
                int[] neighbors = new int[4];
                int n = 0;
                if (!sea[p]) {
                    land++;
                    if (p % WIDTH > 0 && !sea[p - 1]) neighbors[n++] = p - 1;
                    if (p % WIDTH < WIDTH - 1 && !sea[p + 1]) neighbors[n++] = p + 1;
                    if (p >= WIDTH && !sea[p - WIDTH]) neighbors[n++] = p - WIDTH;
                    if (p + WIDTH < SIZE && !sea[p + WIDTH]) neighbors[n++] = p + WIDTH;
                    if (n == 0) islands++;
                }
                adj[p] = Arrays.copyOf(neighbors, n);
            }
            check(land == LAND && SIZE - land == 420 && islands == 30, "fixture geometry");
        }

        void build() {
            Hoi4State539.resetSession();
            int[][] edges = new int[SIZE][];
            for (int p = 0; p < SIZE; p++) edges[p] = adj[p].clone();
            Hoi4State539.buildFromGraphForTest(SIZE, sea.clone(), regions.clone(), edges, names.clone());
        }
    }

    private static int[] partition(World world) {
        int count = Hoi4State539.stateCount();
        check(count >= (LAND + LIMIT - 1) / LIMIT && count <= LAND, "state count " + count);
        int[] owner = new int[SIZE], sizes = new int[count], first = new int[count];
        for (int p = 0; p < SIZE; p++) {
            int s = owner[p] = Hoi4State539.stateOf(p);
            if (world.sea[p]) {
                check(s == -1, "sea assigned " + p);
            } else {
                check(s >= 0 && s < count, "unassigned land " + p);
                if (sizes[s]++ == 0) first[s] = p;
            }
        }
        boolean[] reached = new boolean[SIZE], listed = new boolean[SIZE];
        int[] queue = new int[LIMIT], members = new int[LIMIT];
        for (int s = 0; s < count; s++) {
            check(sizes[s] >= 1 && sizes[s] <= LIMIT, "state size " + s + ": " + sizes[s]);
            check(Hoi4State539.stateMemberCount(s) == sizes[s], "member count " + s);
            check(Hoi4State539.readStateMembers(s, members) == sizes[s], "member read " + s);
            for (int i = 0; i < sizes[s]; i++) {
                int p = members[i];
                check(p >= 0 && p < SIZE && owner[p] == s && !listed[p], "invalid member " + p);
                listed[p] = true;
            }
            // Independently flood-fill the original grid restricted to this state.
            queue[0] = first[s];
            reached[first[s]] = true;
            int tail = 1;
            for (int head = 0; head < tail; head++) {
                for (int q : world.adj[queue[head]]) {
                    if (!reached[q] && owner[q] == s) {
                        reached[q] = true;
                        queue[tail++] = q;
                    }
                }
            }
            check(tail == sizes[s], "disconnected state " + s);
        }
        return owner;
    }

    private static int[] rebuilds() {
        World world = new World();
        world.build();
        int[] baseline = partition(world);
        String[] names = new String[Hoi4State539.stateCount()];
        for (int s = 0; s < names.length; s++) {
            names[s] = Hoi4State539.stateName(s);
            check(names[s] != null && !names[s].trim().isEmpty(), "empty state name " + s);
        }
        for (int run = 1; run <= 5; run++) {
            world.build();
            check(Hoi4State539.stateCount() == names.length, "count on rebuild " + run);
            int[] current = partition(world);
            for (int p = 0; p < SIZE; p++)
                check(current[p] == baseline[p], "rebuild " + run + " province " + p);
            for (int s = 0; s < names.length; s++)
                check(names[s].equals(Hoi4State539.stateName(s)), "rebuild " + run + " name " + s);
        }
        return baseline;
    }

    private static void cleanFlush(String label) {
        check(Hoi4State539.flushDirty() == 0, label + " refreshed states");
        check(Hoi4State539.lastFlushProvinceVisits() == 0, label + " visited provinces");
    }

    private static int reduction(int[] states) {
        int[] reps = new int[Hoi4State539.stateCount()];
        Arrays.fill(reps, -1);
        for (int p = 0; p < SIZE; p++) {
            int s = states[p];
            if (s >= 0 && reps[s] < 0) {
                reps[s] = p;
                Hoi4State539.reconcileControl(p, 1);
            }
        }
        Hoi4State539.flushDirty();
        cleanFlush("idle");
        long before = Hoi4State539.ownerRevision();
        long oldCiv = Hoi4State539.civTerritoryRevision(1);
        long newCiv = Hoi4State539.civTerritoryRevision(2);
        long previous = before;
        int budget = 0;
        for (int s = 0; s < DIRTY; s++) {
            budget += Hoi4State539.stateMemberCount(s);
            Hoi4State539.onControlChanged(reps[s], 1, 2);
            long now = Hoi4State539.ownerRevision();
            check(now >= previous, "revision decreased at state " + s);
            previous = now;
        }
        int refreshed = Hoi4State539.flushDirty();
        long visits = Hoi4State539.lastFlushProvinceVisits();
        check(refreshed == DIRTY, "refreshed " + refreshed + " states");
        long after = Hoi4State539.ownerRevision();
        check(after >= previous && after > before, "owner revision failed to advance");
        check(Hoi4State539.civTerritoryRevision(1) > oldCiv, "losing civ revision");
        check(Hoi4State539.civTerritoryRevision(2) > newCiv, "gaining civ revision");
        check(visits >= DIRTY && visits <= budget && visits <= 300, "province visits " + visits);
        check(LAND > 12L * visits, "land scan reduction <= 12x");
        System.out.printf(Locale.ROOT,
                "25 states: %d visits, 4,200-province speedup %.3fx, 3,780-land speedup %.3fx (visits)%n",
                visits, (double) SIZE / visits, (double) LAND / visits);
        cleanFlush("after batch");
        return reps[DIRTY];
    }

    private static void control(int p) {
        check(Hoi4State539.reconcileControl(p, 2), "control change ignored " + p);
        Hoi4State539.flushDirty();
        long revision = Hoi4State539.ownerRevision();
        check(!Hoi4State539.reconcileControl(p, 2), "repeat control changed " + p);
        check(!Hoi4State539.reconcileControl(p, Integer.MAX_VALUE), "overflow civ accepted");
        // Probe the cached controller through the public change detector.
        check(!Hoi4State539.reconcileControl(p, 2), "overflow corrupted controller " + p);
        check(Hoi4State539.ownerRevision() == revision, "spurious control revision");
        cleanFlush("rejected control");
        check(Hoi4State539.reconcileControl(p, 1), "control stuck after overflow");
        check(Hoi4State539.reconcileControl(p, 2), "control restore failed");
        Hoi4State539.flushDirty();
    }

    private static void allocation(int total, int[] weights, int[] expected, int id) {
        int[] out = new int[weights.length];
        Arrays.fill(out, -1);
        Hoi4State539.allocateFactoriesByWeight(total, weights.clone(), out);
        long sum = 0, positive = 0;
        for (int w : weights) positive += Math.max(0, w);
        for (int i = 0; i < out.length; i++) {
            check(out[i] >= 0 && out[i] <= total, "invalid share " + id + "/" + i);
            if (positive > 0 && weights[i] <= 0)
                check(out[i] == 0, "nonpositive share " + id + "/" + i);
            sum += out[i];
        }
        long expectedSum = positive > 0 ? total : 0; check(sum == expectedSum, "allocation " + id + " sum " + sum + " expected " + expectedSum);
        if (expected != null)
            check(Arrays.equals(out, expected), "allocation " + id + " got " + Arrays.toString(out));
    }

    private static void factories() {
        int big = Integer.MAX_VALUE / 4;
        int cases = 0;
        allocation(0, new int[] {1, 2, 3}, new int[] {0, 0, 0}, cases++);
        allocation(8, new int[] {0, -4, 2}, new int[] {0, 0, 8}, cases++);
        allocation(2, new int[] {1, 1, 1}, new int[] {1, 1, 0}, cases++);
        allocation(5, new int[] {7, 7}, new int[] {3, 2}, cases++);
        allocation(12, new int[] {1, 2, 3}, new int[] {2, 4, 6}, cases++);
        allocation(11, new int[] {0, 0, 0}, null, cases++);
        allocation(13, new int[] {-3, -5}, null, cases++);
        allocation(50000, new int[] {big, big, big, big, big},
                new int[] {10000, 10000, 10000, 10000, 10000}, cases++);
        for (int n = 1; n <= 12; n++) {
            for (int k = 0; k < 32; k++) {
                int[] weights = new int[n];
                for (int i = 0; i < n; i++) {
                    int v = (i * 17 + k * 7 + n) % 23;
                    weights[i] = k % 4 == 0 ? big - v : v - 6;
                }
                allocation(k * k + n, weights, null, cases++);
            }
        }
        check(cases == 392, "factory cases " + cases);
    }

    private static void summariesAndCard() {
        int count = Hoi4State539.stateCount();
        int[] first = new int[12], second = new int[12];
        check(!Hoi4State539.readStateSummary(-1, 2, first), "negative state");
        check(!Hoi4State539.readStateSummary(count, 2, first), "past last state");
        check(!Hoi4State539.readStateSummary(0, 2, null), "null summary");
        check(!Hoi4State539.readStateSummary(0, 2, new int[11]), "short summary");
        long revision = Hoi4State539.ownerRevision();
        for (int s = 0; s < count; s++) {
            Arrays.fill(first, -77);
            Arrays.fill(second, -88);
            check(Hoi4State539.readStateSummary(s, 2, first), "summary " + s);
            check(Hoi4State539.readStateSummary(s, 2, second), "repeat summary " + s);
            check(Arrays.equals(first, second), "incomplete or unstable summary " + s);
        }
        check(Hoi4State539.ownerRevision() == revision, "summary changed ownership");
        cleanFlush("summary read");
        for (int i = 0; i < 2; i++) {
            Hoi4StateCard539.resetSession();
            check(!Hoi4StateCard539.isVisible(), "card visible after reset");
            check(!Hoi4StateCard539.contains(0, 0), "hidden card captured origin");
            check(!Hoi4StateCard539.contains(540, 360), "hidden card captured tap");
            check(!Hoi4StateCard539.contains(Integer.MIN_VALUE, Integer.MAX_VALUE), "extreme tap");
        }
    }

    public static void main(String[] args) {
        passed = 0;
        try {
            hud();
            waypoints();
            deleteMode();
            int[] states = rebuilds();
            int unchanged = reduction(states);
            control(unchanged);
            factories();
            summariesAndCard();
        } finally {
            Hoi4StateCard539.resetSession();
            Hoi4State539.resetSession();
            Hoi4Waypoint539.resetSession();
            Hoi4MobileCmd517.resetSession();
        }
        System.out.println("Hoi4StateGestureTest539: " + passed + " assertions, ALL PASSED");
    }
}
