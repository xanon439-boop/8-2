package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v363：AI 不再把大量部队堆在补给中心附近吃补给。
 * 每个 AI 国家行动的最后一步：后方省（周围没有敌人）里闲着的师超过上限时，
 * 把多出来的师分散到附近有补给、人少的本国后方省。前线省不动，正在执行命令、
 * 训练、撤退、被前线 AI 指派驻守的师不动。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Spread363 {
    private Spread363() {}

    /** 后方一个省最多停几个闲置师。补给中心省多 1 个。 */
    static final int CAP = 3;
    static final int SEARCH = 4;
    static final int MAX_MOVES = 40;

    static void run(int civ) {
        try {
            if (civ <= 0 || CountryControl.player(civ) >= 0) return;
            Game g = CFG.game;
            if (g == null || civ >= g.getCivsSize()) return;
            DivisionModel$State st = DivisionRuntime.state(civ);
            if (st == null || st.divisions == null || st.divisions.isEmpty()) return;
            int n = g.getProvincesSize();

            Set<Long> busy = new HashSet<Long>();
            Map<Integer, Integer> incoming = new HashMap<Integer, Integer>();
            if (st.orders != null) {
                for (Object oo : st.orders) {
                    DivisionModel$Order o = (DivisionModel$Order) oo;
                    if (o == null || o.divisions == null) continue;
                    busy.addAll(o.divisions);
                    if (o.to >= 0) {
                        Integer c = incoming.get(o.to);
                        incoming.put(o.to, (c == null ? 0 : c) + o.divisions.size());
                    }
                }
            }
            Set<Long> holds = null;
            try {
                holds = FrontlineAi.holdIds(civ);
            } catch (RuntimeException ex) {
                holds = null;
            }

            int[] count = new int[n];
            Map<Integer, List<DivisionModel$Division>> idle = new HashMap<Integer, List<DivisionModel$Division>>();
            for (Object dd : st.divisions) {
                DivisionModel$Division d = (DivisionModel$Division) dd;
                if (d == null || d.province < 0 || d.province >= n) continue;
                count[d.province]++;
                if (d.moving || d.exercising || busy.contains(d.id)) continue;
                if (holds != null && holds.contains(d.id)) continue;
                List<DivisionModel$Division> l = idle.get(d.province);
                if (l == null) idle.put(d.province, l = new ArrayList<DivisionModel$Division>());
                l.add(d);
            }
            for (Map.Entry<Integer, Integer> e : incoming.entrySet()) {
                int p = e.getKey();
                if (p >= 0 && p < n) count[p] += e.getValue();
            }

            int moves = 0;
            for (Map.Entry<Integer, List<DivisionModel$Division>> e : idle.entrySet()) {
                if (moves >= MAX_MOVES) break;
                int p = e.getKey();
                if (!rear(g, civ, p)) continue;
                int cap = cap(g, p);
                int extra = Math.min(e.getValue().size(), count[p] - cap);
                if (extra <= 0) continue;
                List<DivisionModel$Division> ds = e.getValue();
                int k = 0;
                while (extra > 0 && moves < MAX_MOVES) {
                    int to = target(g, civ, p, count);
                    if (to < 0) break;
                    DivisionModel$Division d = null;
                    while (k < ds.size() && d == null) {
                        DivisionModel$Division c = ds.get(k++);
                        try {
                            if (BattlePlans.ready(civ, c, false)) d = c;
                        } catch (RuntimeException ex) {
                            d = null;
                        }
                    }
                    if (d == null) break;
                    List<Long> one = new ArrayList<Long>(1);
                    one.add(d.id);
                    boolean ok = false;
                    try {
                        ok = BattlePlans.issue(civ, p, to, one);
                    } catch (RuntimeException ex) {
                        ok = false;
                    }
                    if (!ok) continue;
                    count[p]--;
                    count[to]++;
                    extra--;
                    moves++;
                }
            }
        } catch (RuntimeException ex) {
            // AI 分散失败不影响回合
        }
    }

    private static int cap(Game g, int p) {
        Province pr = g.getProvince(p);
        return CAP + (pr != null && pr.getLevelOfSupply() > 0 ? 1 : 0);
    }

    /** 本国陆地、周围没有敌对省。 */
    private static boolean rear(Game g, int civ, int p) {
        Province pr = g.getProvince(p);
        if (pr == null || pr.getSeaProvince() || pr.getWasteland() >= 0 || pr.getCivID() != civ) return false;
        for (int i = 0; i < pr.getNeighboringProvincesSize(); i++) {
            Province q = g.getProvince(pr.getNeighboringProvinces(i));
            if (q == null || q.getSeaProvince()) continue;
            try {
                if (ArmyStrategy.hostile(civ, q)) return false;
            } catch (RuntimeException ex) {
                return false;
            }
        }
        return true;
    }

    /** 从 p 出发 SEARCH 步内，找有补给、还有空位、最近的本国后方省。 */
    private static int target(Game g, int civ, int start, int[] count) {
        int n = g.getProvincesSize();
        int[] dist = new int[n];
        java.util.Arrays.fill(dist, -1);
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        q.add(start);
        dist[start] = 0;
        int best = -1, bestKey = Integer.MAX_VALUE;
        while (!q.isEmpty()) {
            int u = q.poll();
            if (dist[u] >= SEARCH) continue;
            Province pu = g.getProvince(u);
            for (int i = 0; i < pu.getNeighboringProvincesSize(); i++) {
                int v = pu.getNeighboringProvinces(i);
                if (v < 0 || v >= n || dist[v] >= 0) continue;
                Province pv = g.getProvince(v);
                if (pv == null || pv.getSeaProvince() || pv.getWasteland() >= 0 || pv.getCivID() != civ) continue;
                dist[v] = dist[u] + 1;
                q.add(v);
                if (!rear(g, civ, v)) continue;
                if (count[v] >= cap(g, v)) continue;
                boolean sup;
                try {
                    sup = SupplyRules.isSupplied(pv);
                } catch (RuntimeException ex) {
                    sup = true;
                }
                if (!sup) continue;
                int key = dist[v] * 10 + count[v];
                if (key < bestKey) {
                    bestKey = key;
                    best = v;
                }
            }
        }
        return best;
    }
}
