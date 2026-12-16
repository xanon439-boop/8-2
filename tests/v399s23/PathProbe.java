package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;

// Only the map and safety queries are simulated. Run separately against each full JAR.
class Province {
    int[] edges;
    boolean sea, unsafe;
    int wasteland = -1, owner = 1;

    Province(int... edges) { this.edges = edges; }
    int getNeighboringProvincesSize() { return edges.length; }
    int getNeighboringProvinces(int i) { return edges[i]; }
    boolean getSeaProvince() { return sea; }
    int getWasteland() { return wasteland; }
    int getCivID() { return owner; }
}

class FrontlineRules {
    static Province[] map;
    static boolean reenter, fail;
    static int reads;
    static final List<Integer> safety = new ArrayList<>();

    static Province province(int id) {
        reads++;
        return map[id];
    }

    static boolean safe(int civ, int id) {
        assert map[id].owner == civ;
        safety.add(id);
        if (reenter) {
            reenter = false;
            assert TurnPerf399s15.fastPaths(civ, id, map.length + 50) == null;
        }
        if (fail) throw new IllegalStateException();
        return !map[id].unsafe;
    }
}

public final class PathProbe {
    private static boolean baseline;
    private static int searches, lookups, safeCalls, depthTen;

    private static int[] array(Class<?> type, Object instance, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return (int[]) field.get(instance);
    }

    // Independent breadth-first traversal. As in s22, only successful visits are marked.
    private static void check(Province[] map, int start, int civ) throws Exception {
        int n = map.length;
        int[] distance = new int[n], next = new int[n];
        Arrays.fill(distance, -1);
        distance[start] = 0;
        ArrayDeque<Integer> pending = new ArrayDeque<>();
        pending.add(start);
        List<Integer> checks = new ArrayList<>();
        LinkedHashSet<Integer> seen = new LinkedHashSet<>();
        int expansions = 0, attempts = 0;
        while (!pending.isEmpty()) {
            int current = pending.remove();
            if (distance[current] == 10) {
                depthTen++;
                continue;
            }
            expansions++;
            if (map[current] == null) continue;
            for (int id : map[current].edges) {
                if (id < 0 || id >= n || distance[id] >= 0) continue;
                attempts++;
                seen.add(id);
                Province p = map[id];
                if (p == null || p.sea || p.wasteland >= 0 || p.owner != civ) continue;
                checks.add(id);
                if (p.unsafe) continue;
                distance[id] = distance[current] + 1;
                next[id] = current;
                pending.add(id);
            }
        }

        FrontlineRules.map = map;
        FrontlineRules.reads = 0;
        FrontlineRules.safety.clear();
        Object result = TurnPerf399s15.fastPaths(civ, start, n);
        assert result != null;
        assert Arrays.equals(distance, array(result.getClass(), result, "distance")) : searches;
        assert Arrays.equals(next, array(result.getClass(), result, "next")) : searches;
        assert FrontlineRules.reads == expansions + (baseline ? attempts : seen.size()) : searches;
        // Preserve the first call (including lazy DMZ initialization) and all first visits.
        if (!baseline) checks = new ArrayList<>(new LinkedHashSet<>(checks));
        assert FrontlineRules.safety.equals(checks) : searches;
        searches++;
        lookups += FrontlineRules.reads;
        safeCalls += FrontlineRules.safety.size();
    }

    private static void fixtures() throws Exception {
        assert TurnPerf399s15.fastPaths(1, 0, 0) == null;
        assert TurnPerf399s15.fastPaths(1, -1, 1) == null;
        assert TurnPerf399s15.fastPaths(1, 1, 1) == null;
        CompleteConfig399s15.fastGarrisonBfs = false;
        assert TurnPerf399s15.fastPaths(1, 0, 1) == null;
        CompleteConfig399s15.fastGarrisonBfs = true;
        CompleteConfig399s15.turnPerfEnabled = false;
        assert TurnPerf399s15.fastPaths(1, 0, 1) == null;
        CompleteConfig399s15.turnPerfEnabled = true;

        // No rejected ids. Leave a sentinel in the FIFO slot for a tenth hop.
        Province[] chain = new Province[12];
        for (int i = 0; i < chain.length; i++) chain[i] = new Province(i + 1, i, i - 1);
        check(chain, 0, 1);
        int[] queue = array(TurnPerf399s15.class, null, "queue");
        Arrays.fill(queue, -99);
        check(chain, 0, 1);
        assert queue == array(TurnPerf399s15.class, null, "queue");
        assert queue[10] == (baseline ? 10 : -99);

        // Mixed full queue, duplicate blocked edges, equal-distance paths via 2 and 1.
        Province[] map = {new Province(0, 4, 4, 2, 1, 5, 6, 7, 8, -1, 9),
                new Province(3, 4, 5, 6, 7, 8), new Province(0, 3, 4, 4, 5, 6, 7, 8),
                new Province(2, 0), new Province(), null, new Province(),
                new Province(), new Province()};
        map[4].unsafe = true;
        map[6].owner = 2;
        map[7].wasteland = 0;
        map[8].sea = true;
        FrontlineRules.reenter = true;
        check(map, 0, 1);
        assert !FrontlineRules.reenter;
        map[4].unsafe = false;
        map[5] = new Province(0, 1);
        map[7].wasteland = -1;
        map[8].sea = false;
        map[1].unsafe = true;
        check(map, 0, 1);
        check(map, 0, 2);
        FrontlineRules.fail = true;
        try {
            TurnPerf399s15.fastPaths(1, 0, map.length);
            throw new AssertionError("failed safety check swallowed");
        } catch (IllegalStateException expected) {
            FrontlineRules.fail = false;
        }
        check(map, 0, 1);
    }

    private static void randomGraphs() throws Exception {
        Random rng = new Random(39923L);
        for (int round = 0; round < 1000; round++) {
            int n = 1 + rng.nextInt(128);
            Province[] map = new Province[n];
            for (int i = 0; i < n; i++) {
                int[] edges = new int[rng.nextInt(25)];
                for (int j = 0; j < edges.length; j++) edges[j] = rng.nextInt(n + 2) - 1;
                Province p = map[i] = new Province(edges);
                switch (rng.nextInt(12)) {
                    case 0: map[i] = null; break;
                    case 1: p.owner = 2; break;
                    case 2: p.wasteland = 0; break;
                    case 3: p.sea = true; break;
                    case 4: case 5: p.unsafe = true; break;
                }
            }
            check(map, rng.nextInt(n), 1);
        }
    }

    private static DivisionModel.Division unit(int... types) {
        DivisionModel.Division d = new DivisionModel.Division();
        d.template = new DivisionModel.Template();
        System.arraycopy(types, 0, d.template.line, 0, types.length);
        return d;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void armor() throws Exception {
        Method count = AiForceProd399s15.class.getDeclaredMethod("countArmor", DivisionModel.State.class);
        count.setAccessible(true);
        DivisionModel.State state = new DivisionModel.State();
        List units = state.divisions;
        assert (int) count.invoke(null, state) == 0;
        DivisionModel.Division exact = unit(4, 0, 2), heavy = unit(4, 4, 3);
        DivisionModel.Division legacy = unit(4);
        legacy.template.legacyMen = 500;
        legacy.template.support = null;
        assert exact.template.armorShare() == 0.25;
        assert heavy.template.armorShare() > 0.25;
        units.addAll(Arrays.asList(unit(0), exact, heavy, legacy));
        assert (int) count.invoke(null, state) == 1;
        exact.template.line[2] = -1;
        assert (int) count.invoke(null, state) == 2;
        DivisionModel.Division missing = unit(), broken = unit();
        missing.template = null;
        broken.template.line = null;
        // Old saves can supply a raw list before DivisionIndex280 installs its typed wrapper.
        state.divisions = new ArrayList<>(state.divisions);
        units = state.divisions;
        for (Object bad : new Object[]{null, "bad", missing, broken}) {
            units.add(bad);
            assert (int) count.invoke(null, state) == -1;
            units.remove(units.size() - 1);
        }
        heavy.template.support = null;
        try {
            int value = (int) count.invoke(null, state);
            assert !baseline && value == -1;
        } catch (InvocationTargetException ex) {
            assert baseline && ex.getCause() instanceof NullPointerException : ex;
        }
        assert heavy.template.support == null && legacy.template.support == null;
    }

    public static void main(String[] args) throws Exception {
        if (!PathProbe.class.desiredAssertionStatus()) throw new AssertionError("enable -ea");
        baseline = "baseline".equals(args[0]);
        fixtures();
        randomGraphs();
        armor();
        System.out.println("searches=" + searches + " lookups=" + lookups + " safeCalls=" + safeCalls
                + " depthTen=" + depthTen + " armor=pass");
    }
}
