package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v365：AI 剩余部队的驻防部署（钢铁雄心4 式：守边、守海岸、守补给中心，不全堆在首都）。
 *
 * 原因：电脑国家和平时只把 40%～80% 的部队派去边境（Border353，按世界紧张度），
 * 剩下的师没有任何去处，就一直停在出生地——首都。岛国（英国）没有陆地边境，
 * Border353 直接不处理，于是全部堆在首都，海岸没人守。
 *
 * 做法：在 BattlePlans.aiCore 里 Border353.peace 之后执行。
 * 对还没有任务、闲着的师，按“需求”分到本国各省：
 *   港口省 2 个，其他沿海省 1 个，补给中心 1 个（3 级以上 2 个），首都 3 个，
 *   和平时与外国接壤的边境省 1 个；
 * 总需求不够分时，第二轮每省再加 1 个（上限 4 个）；再多的才留在原地。
 * 从兵多的省出发，按距离就近分配。每国每回合最多调 60 个师，几回合内分散完。
 * 打仗时：有陆地前线的国家交给原来的前线 AI，不处理；
 *        没有陆地前线的（例如英国隔海作战）照样守海岸。
 * 打仗时只调走多出来的兵，不把留守的标成“已有任务”，以免挡住登陆等作战计划。
 * 只对电脑国家生效。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Deploy365 {
    private Deploy365() {}

    static final int MAX_MOVES = 60;
    static final int DEPTH = 14;
    static final int HARD_CAP = 4;

    static Set run(int civ, List units, Set assigned) {
        Set out = assigned == null ? new HashSet() : assigned;
        try {
            Game g = CFG.game;
            if (g == null || civ <= 0 || civ >= g.getCivsSize() || units == null || units.isEmpty()) return out;
            if (CountryControl.player(civ) >= 0) return out;
            Civilization c = g.getCiv(civ);
            if (c == null || c.getNumOfProvinces() <= 0) return out;
            int n = g.getProvincesSize();
            boolean war = c.isAtWar();
            if (war && hasLandFront(g, civ, c)) return out;

            DivisionModel$State st = DivisionRuntime.state(civ);
            Set<Long> busy = new HashSet<Long>();
            int[] stationed = new int[n];
            int[] count = new int[n];
            if (st != null && st.orders != null) {
                for (Object oo : st.orders) {
                    DivisionModel$Order o = (DivisionModel$Order) oo;
                    if (o == null || o.divisions == null) continue;
                    busy.addAll(o.divisions);
                    if (o.to >= 0 && o.to < n) count[o.to] += o.divisions.size();
                }
            }
            Set<Long> holds = null;
            try {
                holds = FrontlineAi.holdIds(civ);
            } catch (RuntimeException ex) {
                holds = null;
            }
            Map<Integer, List<DivisionModel$Division>> idle = new HashMap<Integer, List<DivisionModel$Division>>();
            if (st != null && st.divisions != null) {
                for (Object dd : st.divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) dd;
                    if (d == null || d.province < 0 || d.province >= n) continue;
                    if (!busy.contains(d.id) && d.men > 0) {
                        count[d.province]++;
                        stationed[d.province]++;
                    }
                }
            }
            for (Object uo : units) {
                DivisionModel$Division d = (DivisionModel$Division) uo;
                if (d == null || d.men <= 0 || d.province < 0 || d.province >= n) continue;
                if (out.contains(d.id) || busy.contains(d.id) || d.moving || d.exercising) continue;
                if (holds != null && holds.contains(d.id)) continue;
                if (!own(g, civ, d.province)) continue;
                List<DivisionModel$Division> l = idle.get(d.province);
                if (l == null) idle.put(d.province, l = new ArrayList<DivisionModel$Division>());
                l.add(d);
            }
            if (idle.isEmpty()) return out;

            int[] want = new int[n];
            int cap = c.getCapitalProvinceID();
            int total = 0;
            for (int i = 0; i < c.getNumOfProvinces(); i++) {
                int p = c.getProvinceID(i);
                if (p < 0 || p >= n || !own(g, civ, p)) continue;
                want[p] = demand(g, civ, p, p == cap, war);
                total += want[p];
            }
            int idleCount = 0;
            for (List<DivisionModel$Division> l : idle.values()) idleCount += l.size();
            if (idleCount > total) {
                for (int i = 0; i < c.getNumOfProvinces(); i++) {
                    int p = c.getProvinceID(i);
                    if (p >= 0 && p < n && want[p] > 0) want[p] = Math.min(HARD_CAP, want[p] + 1);
                }
            }

            int[] reserved = new int[n];
            int moves = 0;
            int attempts = 0;
            for (Map.Entry<Integer, List<DivisionModel$Division>> e : idle.entrySet()) {
                int src = e.getKey();
                List<DivisionModel$Division> ds = e.getValue();
                int surplus = Math.min(ds.size(), stationed[src] - want[src]);
                if (surplus <= 0) {
                    if (!war) for (DivisionModel$Division d : ds) out.add(d.id);
                    continue;
                }
                if (moves < MAX_MOVES && attempts < MAX_MOVES) {
                    List<Long> ready = new ArrayList<Long>();
                    for (DivisionModel$Division d : ds) {
                        if (BattlePlans.ready(civ, d, false)) ready.add(d.id);
                        if (ready.size() >= Math.min(surplus, MAX_MOVES - moves)) break;
                    }
                    if (!ready.isEmpty()) {
                        int sent = 0;
                        for (int[] route : nearest(g, civ, src, want, count, reserved)) {
                            int target = route[0], step = route[1];
                            int room = want[target] - count[target] - reserved[target];
                            int size = Math.min(room, ready.size() - sent);
                            if (size <= 0) continue;
                            List<Long> group = new ArrayList<Long>(ready.subList(sent, sent + size));
                            attempts++;
                            boolean accepted;
                            try {
                                accepted = BattlePlans.issue(civ, src, step, group);
                            } catch (RuntimeException ex) {
                                accepted = false;
                            }
                            if (accepted) {
                                out.addAll(group);
                                sent += size;
                                moves += size;
                                stationed[src] -= size;
                                count[src] -= size;
                                count[step] += size;
                                if (step != target) reserved[target] += size;
                            }
                            if (sent == ready.size() || attempts >= MAX_MOVES) break;
                        }
                    }
                }
                // 留在原地守的也算有任务，避免后续逻辑再把它们拉走
                int stay = war ? 0 : Math.max(0, want[src]);
                for (DivisionModel$Division d : ds) {
                    if (stay <= 0) break;
                    if (!out.contains(d.id)) {
                        out.add(d.id);
                        stay--;
                    }
                }
            }
        } catch (RuntimeException ex) {
            // 不影响回合
        }
        return out;
    }

    private static boolean own(Game g, int civ, int p) {
        Province pr = g.getProvince(p);
        return pr != null && !pr.getSeaProvince() && pr.getWasteland() < 0 && pr.getCivID() == civ;
    }

    private static int demand(Game g, int civ, int p, boolean capital, boolean war) {
        Province pr = g.getProvince(p);
        int d = 0;
        if (pr.getNeighboringSeaProvincesSize() > 0) d = pr.getLevelOfPort() > 0 ? 2 : 1;
        int hub = pr.getLevelOfSupply();
        if (hub > 0) d = Math.max(d, hub >= 3 ? 2 : 1);
        if (capital) d = Math.max(d, 3);
        if (!war) {
            for (int i = 0; i < pr.getNeighboringProvincesSize(); i++) {
                Province q = g.getProvince(pr.getNeighboringProvinces(i));
                if (q == null || q.getSeaProvince() || q.getWasteland() >= 0) continue;
                int o = q.getCivID();
                if (o > 0 && o != civ) {
                    d = Math.max(d, 1);
                    break;
                }
            }
        }
        return d;
    }

    private static boolean hasLandFront(Game g, int civ, Civilization c) {
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            Province pr = g.getProvince(c.getProvinceID(i));
            if (pr == null) continue;
            for (int k = 0; k < pr.getNeighboringProvincesSize(); k++) {
                Province q = g.getProvince(pr.getNeighboringProvinces(k));
                if (q == null || q.getSeaProvince()) continue;
                try {
                    if (ArmyStrategy.hostile(civ, q)) return true;
                } catch (RuntimeException ex) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 按距离查找缺兵省份，记录可直接下令的第一步。 */
    private static List<int[]> nearest(Game g, int civ, int src, int[] want, int[] count, int[] reserved) {
        int n = g.getProvincesSize();
        List<int[]> res = new ArrayList<int[]>();
        Set<Integer> found = new HashSet<Integer>();
        int[] first = new int[n];
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        q.add(src);
        dist[src] = 0;
        while (!q.isEmpty()) {
            int u = q.poll();
            if ((u != src && found.contains(first[u])) || dist[u] >= DEPTH) continue;
            Province pu = g.getProvince(u);
            for (int i = 0; i < pu.getNeighboringProvincesSize(); i++) {
                int v = pu.getNeighboringProvinces(i);
                if (v < 0 || v >= n || dist[v] >= 0 || !own(g, civ, v)) continue;
                if (WarDiplomacyRules.isDmzFor(civ, v)) continue;
                first[v] = u == src ? v : first[u];
                dist[v] = dist[u] + 1;
                q.add(v);
                int room = want[v] - count[v] - reserved[v];
                if (room > 0 && found.add(first[v])) {
                    res.add(new int[]{v, first[v]});
                }
            }
        }
        return res;
    }
}
