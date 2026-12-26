package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;

/** Session-only march chains. The waypoint just before each cursor is in flight. */
public final class Hoi4Waypoint539 {
    private static final int MAX_QUEUES = 256;
    private static final int MAX_HOPS = 12;
    private static final long[] divIds = new long[MAX_QUEUES];
    private static final int[] civIds = new int[MAX_QUEUES];
    private static final int[] lengths = new int[MAX_QUEUES];
    private static final int[] cursors = new int[MAX_QUEUES];
    private static final int[] waypoints = new int[MAX_QUEUES * MAX_HOPS];
    private static final int[] resumeCivs = new int[MAX_QUEUES];
    private static int count;

    private Hoi4Waypoint539() {}

    public static synchronized void resetSession() {
        count = 0;
        Arrays.fill(divIds, 0L);
        Arrays.fill(civIds, 0);
        Arrays.fill(lengths, 0);
        Arrays.fill(cursors, 0);
        Arrays.fill(waypoints, 0);
        Arrays.fill(resumeCivs, 0);
    }

    private static int index(long id) {
        for (int i = 0; i < count; i++) {
            if (divIds[i] == id) return i;
        }
        return -1;
    }

    private static void remove(int i) {
        int tail = --count;
        if (i != tail) {
            divIds[i] = divIds[tail];
            civIds[i] = civIds[tail];
            lengths[i] = lengths[tail];
            cursors[i] = cursors[tail];
            System.arraycopy(waypoints, tail * MAX_HOPS, waypoints, i * MAX_HOPS, MAX_HOPS);
        }
        divIds[tail] = 0L;
        civIds[tail] = lengths[tail] = cursors[tail] = 0;
        Arrays.fill(waypoints, tail * MAX_HOPS, (tail + 1) * MAX_HOPS, 0);
    }

    public static synchronized void clearDivision(long divId) {
        int i = index(divId);
        if (i >= 0) remove(i);
    }

    public static synchronized void clearDivisions(Collection ids) {
        if (ids == null) return;
        for (Object id : ids) {
            if (id instanceof Number) clearDivision(((Number) id).longValue());
        }
    }

    private static DivisionModel$State state(int civId) {
        if (civId <= 0 || !DivisionRuntime.active(civId)) return null;
        return DivisionRuntime.state(civId);
    }

    public static synchronized boolean commitChain(int civId, Collection divisionIds,
                                                   int[] chain, int chainLen) {
        if (divisionIds == null || divisionIds.isEmpty() || chain == null || chainLen <= 0) return false;
        int limit = CFG.game == null ? Integer.MAX_VALUE : CFG.game.getProvincesSize();
        int[] path = new int[MAX_HOPS];
        int n = 0;
        for (int k = 0; k < chainLen && k < chain.length && n < MAX_HOPS; k++) {
            int p = chain[k];
            if (p >= 0 && p < limit && (n == 0 || p != path[n - 1])) path[n++] = p;
        }
        if (n == 0) return false;
        DivisionModel$State s = state(civId);
        if (s == null) return false;
        boolean issued = false;
        HashSet<Long> seen = new HashSet<Long>();
        for (Object value : divisionIds) {
            if (!(value instanceof Number)) continue;
            long id = ((Number) value).longValue();
            if (id <= 0 || !seen.add(Long.valueOf(id))) continue;
            DivisionModel$Division d = DivisionModel.find(s, id);
            if (d == null || d.men <= 0 || d.province < 0 || d.province >= limit) continue;
            int i = index(id);
            if (n > 1 && i < 0 && count == MAX_QUEUES) continue;
            LandMarch.remember(d, d.province, path[0], civId);
            issued = true;
            if (n == 1) {
                if (i >= 0) remove(i);
                continue;
            }
            if (i < 0) i = count++;
            divIds[i] = id;
            civIds[i] = civId;
            lengths[i] = n;
            cursors[i] = 1;
            System.arraycopy(path, 0, waypoints, i * MAX_HOPS, MAX_HOPS);
        }
        if (issued) LandMarch.resume(civId, s);
        return issued;
    }

    // A packed march holds hop+1 above destination+1. A direct order has no packed target.
    // Return -1 for a redirected or abandoned march, 0 while en route, or 1 on arrival.
    private static int progress(DivisionModel$State s, DivisionModel$Division d, int expected) {
        long target = LandMarch.target(d);
        if (target != 0L && (int) target - 1 != expected) return -1;
        int hop = target == 0L ? expected : (int) (target >>> 32) - 1;
        boolean ordered = false;
        for (int j = 0; s.orders != null && j < s.orders.size(); j++) {
            DivisionModel$Order order = (DivisionModel$Order) s.orders.get(j);
            if (order == null || order.divisions == null) continue;
            for (int k = 0; k < order.divisions.size(); k++) {
                Long id = (Long) order.divisions.get(k);
                if (id == null || id.longValue() != d.id) continue;
                if (order.to != expected && order.to != hop) return -1;
                ordered = true;
                break;
            }
        }
        if (d.moving) return 0;
        if (d.province == expected) return 1;
        return target == 0L && !ordered ? -1 : 0;
    }

    public static synchronized int advanceHourly() {
        if (count == 0 || CFG.game == null) return 0;
        int limit = CFG.game.getProvincesSize();
        int advanced = 0;
        int pending = 0;
        for (int i = 0; i < count; ) {
            int civ = civIds[i];
            DivisionModel$State s = state(civ);
            DivisionModel$Division d = s == null ? null : DivisionModel.find(s, divIds[i]);
            int pos = i * MAX_HOPS + cursors[i];
            if (d == null || d.men <= 0 || d.province < 0 || d.province >= limit
                    || waypoints[pos - 1] >= limit || waypoints[pos] >= limit) {
                remove(i);
                continue;
            }
            int status = progress(s, d, waypoints[pos - 1]);
            if (status < 0) {
                remove(i);
                continue;
            }
            if (status == 0) {
                i++;
                continue;
            }
            LandMarch.remember(d, d.province, waypoints[pos], civ);
            advanced++;
            int j = 0;
            while (j < pending && resumeCivs[j] != civ) j++;
            if (j == pending) resumeCivs[pending++] = civ;
            if (++cursors[i] == lengths[i]) remove(i);
            else i++;
        }
        // resume routes all of a country's pending marches in one pass.
        for (int j = 0; j < pending; j++) {
            int civ = resumeCivs[j];
            resumeCivs[j] = 0;
            DivisionModel$State s = state(civ);
            if (s != null) LandMarch.resume(civ, s);
        }
        return advanced;
    }

    public static synchronized int queuedHopCount(long divId) {
        int i = index(divId);
        return i < 0 ? 0 : lengths[i] - cursors[i];
    }

    public static synchronized int peekNextWaypoint(long divId) {
        int i = index(divId);
        return i < 0 ? -1 : waypoints[i * MAX_HOPS + cursors[i]];
    }

    public static synchronized int readDivWaypoints(long divId, int[] outBuf) {
        if (outBuf == null) return 0;
        int i = index(divId);
        if (i < 0) return 0;
        int n = Math.min(outBuf.length, lengths[i] - cursors[i]);
        System.arraycopy(waypoints, i * MAX_HOPS + cursors[i], outBuf, 0, n);
        return n;
    }

    /** Coarse HUD estimate of one three-day turn per nonempty segment. */
    public static int estimateChainHours(int startProv, int[] chain, int chainLen) {
        int limit = CFG.game == null ? Integer.MAX_VALUE : CFG.game.getProvincesSize();
        if (chain == null || startProv < 0 || startProv >= limit) return 0;
        int hours = 0;
        int n = 0;
        int prev = -1;
        for (int k = 0; k < chainLen && k < chain.length && n < MAX_HOPS; k++) {
            int p = chain[k];
            if (p < 0 || p >= limit || p == prev) continue;
            if (n > 0 || p != startProv) hours += 72;
            prev = p;
            n++;
        }
        return hours;
    }
}
