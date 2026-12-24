package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;

public final class AiSupplyBudget399s13 {
    // Provinces share a node's reservations across rebuilds within the AI turn.
    private static final HashMap<Integer, AiSupplyBudget399s13> nodes =
            new HashMap<Integer, AiSupplyBudget399s13>();
    private static int turn = Integer.MIN_VALUE;
    private static Object lastGameRef;
    private static long epoch;

    public static void invalidate() {
        nodes.clear();
        epoch = 0L;
        turn = Integer.MIN_VALUE;
        lastGameRef = null;
    }

    public static void refreshCapacitySnapshot() {
        if (turn != Game_Calendar.TURN_ID || CFG.game != lastGameRef) {
            invalidate();
            return;
        }
        // Invalidate only capacity data. Reservations stay with the cached nodes.
        epoch++;
    }

    private long readEpoch;
    private long cap;
    private long troops;
    private float shortage;
    private long reservedDelta;

    private AiSupplyBudget399s13(int provId) {
        readSnapshot(provId);
    }

    private void readSnapshot(int provId) {
        // A rebuild during the read must leave an already cached node dirty.
        readEpoch = epoch;
        long capacity = 0L;
        long present = 0L;
        try {
            capacity = SupplyRules.localCapacity(provId);
            present = SupplyRules.localTroops(provId);
        } catch (RuntimeException unavailable) {
            // A partial snapshot cannot establish spare capacity.
            capacity = 0L;
        }
        float gap;
        try {
            gap = SupplyNetwork.shortageFraction(provId);
        } catch (RuntimeException unavailable) {
            gap = 0f;
        }
        cap = capacity;
        troops = present;
        shortage = gap;
    }

    public static int nodeId(int provId) {
        int node = SupplyRules.areaForProjection(provId);
        return node >= 0 ? node : (provId >= 0 ? -provId - 1 : -1);
    }

    public static boolean sameNode(int provA, int provB) {
        if (provA == provB) return true;
        snapshot(provA);
        snapshot(provB);
        return nodeId(provA) == nodeId(provB);
    }

    private static long saturatedAdd(long value, long delta) {
        if (delta > 0L && value > Long.MAX_VALUE - delta) return Long.MAX_VALUE;
        if (delta < 0L && value < Long.MIN_VALUE - delta) return Long.MIN_VALUE;
        return value + delta;
    }

    private static AiSupplyBudget399s13 snapshot(int provId) {
        if (turn != Game_Calendar.TURN_ID || CFG.game != lastGameRef) {
            nodes.clear();
            epoch = 0L;
            turn = Game_Calendar.TURN_ID;
            lastGameRef = CFG.game;
        }
        int key = nodeId(provId);
        AiSupplyBudget399s13 node = nodes.get(key);
        if (node != null) {
            if (node.readEpoch != epoch) node.readSnapshot(provId);
            return node;
        }

        AiSupplyBudget399s13 fresh = new AiSupplyBudget399s13(provId);
        // localCapacity can initialize the province-to-node mapping on first use.
        int resolved = nodeId(provId);
        if (resolved != key) {
            node = nodes.get(resolved);
            if (node != null) {
                if (node.readEpoch != epoch) node.readSnapshot(provId);
                return node;
            }
        }
        // Rebuilds before insertion only affected nodes already in the map.
        fresh.readEpoch = epoch;
        nodes.put(resolved, fresh);
        return fresh;
    }

    static long capacity(int provId) {
        return snapshot(provId).cap;
    }

    public static double projectedRatio(int provId, long extraTroops) {
        AiSupplyBudget399s13 node = snapshot(provId);
        if (node.cap > 0L) {
            return saturatedAdd(saturatedAdd(node.troops, node.reservedDelta), extraTroops)
                    / (double) node.cap;
        }
        return node.shortage > 0.001f ? 1.0 / Math.max(0.1, 1.0 - node.shortage) : -1.0;
    }

    public static long remainingCapacity(int provId) {
        AiSupplyBudget399s13 node = snapshot(provId);
        if (node.cap <= 0L) return 0L;
        return Math.max(0L, node.cap - Math.max(0L, saturatedAdd(node.troops, node.reservedDelta)));
    }

    public static float shortage(int provId) {
        return snapshot(provId).shortage;
    }

    public static boolean isOverloadedForEvac(int provId) {
        return projectedRatio(provId, 0L) > AiSupplyConfig399s13.evacuateTriggerRatio
                || shortage(provId) >= AiSupplyConfig399s13.evacuateShortageTrigger;
    }

    public static void reserveMove(int fromProv, int toProv, long troops) {
        if (troops <= 0L || sameNode(fromProv, toProv)) return;
        AiSupplyBudget399s13 from = snapshot(fromProv);
        AiSupplyBudget399s13 to = snapshot(toProv);
        from.reservedDelta = saturatedAdd(from.reservedDelta, -troops);
        to.reservedDelta = saturatedAdd(to.reservedDelta, troops);
    }

    public static void reserveSpawn(int provId, long troops) {
        if (troops <= 0L) return;
        AiSupplyBudget399s13 node = snapshot(provId);
        node.reservedDelta = saturatedAdd(node.reservedDelta, troops);
    }

    public static long estimateDivisionTroops(DivisionModel$Division d) {
        return d != null && d.men > 0 ? d.men : AiSupplyConfig399s13.defaultDivisionTroops;
    }
}
