package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.Map;

import static age.of.civilizations2.jakowski.lukasz.AiSupplyBudget399s13.*;

// The budget, scheduler and configuration classes come from the full exported JAR.
class Game {
    int getProvincesSize() { return 4096; }
}
class CFG {
    static Game game = new Game();
}
class Game_Calendar {
    static int TURN_ID = 1;
}
class SupplyRules {
    static int reads, troopReads, rebuilds;
    static int pending = -1, sharedNode;
    static long cap = 100, troops = 20;
    static boolean rebuildOnRead, failRebuild, failCap, failTroops;

    static int areaForProjection(int id) {
        if (id == pending) return -1;
        return id == 2 ? sharedNode : id;
    }

    static long localCapacity(int id) {
        reads++;
        if (pending == id) pending = -1;
        if (rebuildOnRead) {
            rebuildOnRead = false;
            MapSupplyOpt399s14.runSupplyRefresh(Game_Calendar.TURN_ID);
        }
        if (failCap) throw new IllegalStateException();
        return cap;
    }

    static long localTroops(int id) {
        troopReads++;
        if (failTroops) throw new IllegalStateException();
        return troops;
    }

    static void refresh() {
        rebuilds++;
        assert MapSupplyOpt399s14.canReuseSupply(null) : "recursive refresh not blocked";
        if (failRebuild) throw new IllegalStateException();
    }
}
class SupplyNetwork {
    static int reads;
    static float gap;
    static boolean fail;
    static float shortageFraction(int id) {
        reads++;
        if (fail) throw new IllegalStateException();
        return gap;
    }
}

public final class SupplyProbe {
    private static void reentry() {
        MapSupplyOpt399s14.resetSupplySchedule();
        SupplyRules.pending = 1;
        SupplyRules.rebuildOnRead = true;
        assert nodeId(1) == -2;
        assert capacity(1) == 100;
        assert nodeId(1) == 1;
        reserveSpawn(1, 10);
        assert remainingCapacity(1) == 70 && SupplyRules.reads == 1 : "fresh insertion";

        // First read of province 2 resolves to an existing node, dirtied during that read.
        SupplyRules.sharedNode = 1;
        SupplyRules.pending = 2;
        SupplyRules.rebuildOnRead = true;
        SupplyRules.cap = 90;
        assert remainingCapacity(2) == 60 && SupplyRules.reads == 3 : "resolved hit";
        assert sameNode(1, 2);
        reserveMove(1, 2, 30);
        assert remainingCapacity(1) == 60 && SupplyRules.reads == 3;

        // An existing node must still be dirty after reentry, even on a failed read.
        MapSupplyOpt399s14.requestImmediateRefresh();
        SupplyRules.rebuildOnRead = SupplyRules.failTroops = true;
        assert capacity(1) == 0 && SupplyRules.reads == 4;
        SupplyRules.failTroops = false;
        SupplyRules.cap = 80;
        assert remainingCapacity(2) == 50 && SupplyRules.reads == 5;
        assert SupplyRules.rebuilds == 3;
        assert !MapSupplyOpt399s14.canReuseSupply(null);

        SupplyRules.failRebuild = true;
        try {
            MapSupplyOpt399s14.runSupplyRefresh(Game_Calendar.TURN_ID);
            throw new AssertionError("failed rebuild swallowed");
        } catch (IllegalStateException expected) {
            assert !MapSupplyOpt399s14.canReuseSupply(null) : "refresh depth leaked";
        }
        SupplyRules.failRebuild = false;
        assert remainingCapacity(1) == 50 && SupplyRules.reads == 5;
    }

    private static void reservations() {
        invalidate();
        SupplyRules.cap = 100;
        int before = SupplyRules.reads;
        reserveSpawn(1, 80);
        assert projectedRatio(2, 0) == 1.0 && remainingCapacity(2) == 0;
        reserveMove(2, 3, 30);
        reserveSpawn(3, -7);
        reserveMove(1, 3, 0);
        assert remainingCapacity(1) == 30 && remainingCapacity(3) == 50;

        SupplyRules.troops = 25;
        assert remainingCapacity(1) == 30;
        refreshCapacitySnapshot();
        refreshCapacitySnapshot();
        assert SupplyRules.reads == before + 2 : "eager reload";
        assert remainingCapacity(1) == 25 && remainingCapacity(2) == 25;
        assert SupplyRules.reads == before + 3;
        assert projectedRatio(3, 5) == 0.6 && SupplyRules.reads == before + 4;

        Game_Calendar.TURN_ID++;
        assert remainingCapacity(1) == 75;
        reserveSpawn(1, 7);
        Game_Calendar.TURN_ID--;
        refreshCapacitySnapshot();
        assert remainingCapacity(1) == 75;
        reserveSpawn(1, 8);
        CFG.game = new Game();
        assert remainingCapacity(1) == 75;
        reserveSpawn(1, 9);
        CFG.game = null;
        refreshCapacitySnapshot();
        assert remainingCapacity(1) == 75;
        CFG.game = new Game();

        reserveMove(1, 3, Long.MAX_VALUE);
        reserveMove(1, 3, Long.MAX_VALUE);
        assert remainingCapacity(1) == 100 && remainingCapacity(3) == 0;
        assert projectedRatio(1, -100) == Long.MIN_VALUE / 100.0;
        assert projectedRatio(3, 100) == Long.MAX_VALUE / 100.0;
        assert isOverloadedForEvac(3);
        invalidate();
        assert remainingCapacity(3) == 75;
    }

    private static void fallback() {
        assert nodeId(-9) == -1;
        SupplyRules.failCap = true;
        SupplyNetwork.gap = 0.5f;
        refreshCapacitySnapshot();
        assert remainingCapacity(1) == 0 && projectedRatio(1, 0) == 2.0;
        SupplyRules.failCap = false;
        SupplyRules.cap = 0;
        SupplyNetwork.gap = 1f;
        refreshCapacitySnapshot();
        assert projectedRatio(1, 10) == 10.0;
        SupplyNetwork.fail = true;
        refreshCapacitySnapshot();
        assert shortage(1) == 0f && projectedRatio(1, 0) == -1.0;
        SupplyNetwork.fail = false;
        SupplyNetwork.gap = 0f;
        SupplyRules.cap = 100;
        refreshCapacitySnapshot();
        assert remainingCapacity(1) == 75;
    }

    private static Field field(String name) throws Exception {
        Field f = AiSupplyBudget399s13.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    // Compare actual marker changes on fully warm caches, independent of JVM timing.
    private static void countChanges(boolean baseline) throws Exception {
        invalidate();
        SupplyRules.sharedNode = 2;
        int size = CFG.game.getProvincesSize();
        Map<?, ?> nodes = (Map<?, ?>) field("nodes").get(null);
        Field marker = field(baseline ? "stale" : "readEpoch");
        Field epoch = baseline ? null : field("epoch");
        int before = SupplyRules.reads;
        for (int i = 0; i < size; i++) reserveSpawn(i, 1);
        assert nodes.size() == size;
        int changedNodes = 0, changedEpochs = 0;
        for (int round = 0; round < 64; round++) {
            long current = baseline ? 0L : epoch.getLong(null);
            for (int i = 0; i < size; i++) {
                assert remainingCapacity(i) == SupplyRules.cap - 26;
                Object node = nodes.get(i);
                assert baseline ? !marker.getBoolean(node) : marker.getLong(node) == current;
            }
            SupplyRules.cap++;
            refreshCapacitySnapshot();
            if (!baseline) {
                assert epoch.getLong(null) == current + 1;
                changedEpochs++;
            }
            for (Object node : nodes.values()) {
                if (baseline ? marker.getBoolean(node) : marker.getLong(node) != current) {
                    changedNodes++;
                }
            }
        }
        for (int i = 0; i < size; i++) assert remainingCapacity(i) == SupplyRules.cap - 26;
        System.out.println("nodeChanges=" + changedNodes + " epochChanges=" + changedEpochs
                + " capacityReads=" + (SupplyRules.reads - before));
        if (!baseline) {
            epoch.setLong(null, Long.MAX_VALUE);
            assert remainingCapacity(1) == SupplyRules.cap - 26;
            SupplyRules.cap++;
            refreshCapacitySnapshot();
            assert epoch.getLong(null) == Long.MIN_VALUE;
            assert remainingCapacity(1) == SupplyRules.cap - 26;
        }
    }

    public static void main(String[] args) throws Exception {
        if (!SupplyProbe.class.desiredAssertionStatus()) throw new AssertionError("enable -ea");
        reentry();
        reservations();
        fallback();
        System.out.println("capacity=" + SupplyRules.reads + " troops=" + SupplyRules.troopReads
                + " shortage=" + SupplyNetwork.reads + " rebuilds=" + SupplyRules.rebuilds);
        countChanges("baseline".equals(args[0]));
    }
}
