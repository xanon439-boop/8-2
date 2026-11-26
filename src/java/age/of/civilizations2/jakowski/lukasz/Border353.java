package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v353：电脑和平时期的边境部署（参照钢铁雄心4）。
 *
 *  原来电脑只把交战国当作威胁，和平时只留约 10% 的师做驻防，其余部队待在原地，宣战后才往前线调。
 *  现在不在交战的电脑国家每回合：
 *   1. 找出所有陆地边境（邻国不是盟友、也没有通行权）；
 *   2. 给每个邻国算威胁分：
 *        基础 1；对方对我有宣称 +3，我对对方有宣称 +2；关系为负 最多 +2；意识形态不同 +0.5；
 *        对方正在别处打仗 +0.5；对方师数 / 我方师数 最多 +2；
 *   3. 上边境的师占可调动部队的比例随世界紧张度提高：紧张度 0% 时 40%，50% 及以上 80%；
 *   4. 按 威胁分 × √边境省数 分配到各段边境，每段内优先放在与对方接壤最多的省；
 *   5. 已经在目标省的师原地驻守；其余由近到远，每回合沿本国领土向目标走一步（不瞬移）。
 *  剩下的部队仍按原逻辑作为预备队。交战中的国家不走这里，仍按原来的战时逻辑。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Border353 {
    private Border353() {}

    static double share() {
        double t = 0;
        try {
            t = WorldTension.get();
        } catch (RuntimeException ex) {
            t = 0;
        }
        return 0.40 + 0.40 * Math.min(1.0, Math.max(0.0, t) / 50.0);
    }

    /** BattlePlans.aiCore 在驻防分配之后调用；返回“不进入默认计划”的师 id 集合（原集合 + 这里接管的）。 */
    static Set peace(int civ, List units, Set taken) {
        Set out = new HashSet();
        if (taken != null) out.addAll(taken);
        try {
            run(civ, units, out);
        } catch (RuntimeException ex) {
            // 出错时保持原逻辑
        }
        return out;
    }

    private static boolean ownLand(int prov, int civ) {
        Province p = FrontlineRules.province(prov);
        return p != null && !p.getSeaProvince() && p.getWasteland() < 0 && p.getCivID() == civ;
    }

    private static int divisions(int civ) {
        try {
            if (!DivisionRuntime.active(civ)) return 0;
            DivisionModel$State s = DivisionRuntime.state(civ);
            return s == null || s.divisions == null ? 0 : s.divisions.size();
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    static double threat(int civ, int n) {
        Game g = CFG.game;
        double t = 1.0;
        try {
            if (WarDiplomacyRules.claimThreatsOn(civ).contains(n)) t += 3.0;
            if (WarDiplomacyRules.claimThreatsOn(n).contains(civ)) t += 2.0;
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            float r = g.getCivRelation_OfCivB(civ, n);
            if (r < 0) t += Math.min(2.0, -r / 50.0);
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            if (g.getCiv(civ).getIdeologyID() != g.getCiv(n).getIdeologyID()) t += 0.5;
            if (g.getCiv(n).isAtWar()) t += 0.5;
        } catch (RuntimeException ex) {
            // 忽略
        }
        int mine = Math.max(1, divisions(civ));
        t += Math.min(2.0, divisions(n) / (double) mine);
        return t;
    }

    private static void run(int civ, List units, Set out) {
        Game g = CFG.game;
        if (g == null || units == null || units.isEmpty()) return;
        Civilization c = g.getCiv(civ);
        if (c == null || c.isAtWar() || c.getNumOfProvinces() <= 0) return;

        // 1. 边境省：按邻国分组，记录与该邻国接壤的省份数
        Map<Integer, Map<Integer, Integer>> border = new HashMap<Integer, Map<Integer, Integer>>();
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            int id = c.getProvinceID(i);
            if (!ownLand(id, civ)) continue;
            Province p = FrontlineRules.province(id);
            for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                int nb = p.getNeighboringProvinces(k);
                Province q = FrontlineRules.province(nb);
                if (q == null || q.getSeaProvince() || q.getWasteland() >= 0) continue;
                int n = q.getCivID();
                if (n == civ || !FrontlineRules.valid(n)) continue;
                if (FrontlineRules.safe(civ, nb)) continue; // 盟友或有通行权
                Map<Integer, Integer> m = border.get(n);
                if (m == null) {
                    m = new HashMap<Integer, Integer>();
                    border.put(n, m);
                }
                Integer was = m.get(id);
                m.put(id, was == null ? 1 : was + 1);
            }
        }
        if (border.isEmpty()) return;

        // 2. 可调动的师（不含驻防/已被接管的，必须在本国陆地上）
        List<DivisionModel$Division> free = new ArrayList<DivisionModel$Division>();
        for (Object o : units) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.men <= 0 || out.contains(d.id)) continue;
            if (!ownLand(d.province, civ)) continue;
            free.add(d);
        }
        if (free.size() < 2) return;
        int deploy = (int) Math.round(share() * free.size());
        if (deploy <= 0) return;

        // 3. 按威胁分配到各段边境，再分到具体省份
        Map<Integer, Double> weight = new HashMap<Integer, Double>();
        double sum = 0;
        for (Map.Entry<Integer, Map<Integer, Integer>> e : border.entrySet()) {
            double w = threat(civ, e.getKey()) * Math.sqrt(e.getValue().size());
            weight.put(e.getKey(), w);
            sum += w;
        }
        Map<Integer, Integer> capacity = new HashMap<Integer, Integer>();
        List<Integer> order = new ArrayList<Integer>(border.keySet());
        Collections.sort(order, (a, b) -> Double.compare(weight.get(b), weight.get(a)));
        int left = deploy;
        for (int idx = 0; idx < order.size() && left > 0; idx++) {
            int n = order.get(idx);
            int share = idx == order.size() - 1 ? left : (int) Math.round(deploy * weight.get(n) / sum);
            share = Math.min(left, Math.max(1, share));
            final Map<Integer, Integer> m = border.get(n);
            List<Integer> provs = new ArrayList<Integer>(m.keySet());
            Collections.sort(provs, (a, b) -> m.get(b) - m.get(a));
            for (int k = 0; k < share; k++) {
                int prov = provs.get(k % provs.size());
                Integer was = capacity.get(prov);
                capacity.put(prov, was == null ? 1 : was + 1);
            }
            left -= share;
        }

        // 4. 已在目标省的师原地驻守
        List<DivisionModel$Division> rest = new ArrayList<DivisionModel$Division>();
        for (DivisionModel$Division d : free) {
            Integer cap = capacity.get(d.province);
            if (cap != null && cap > 0) {
                capacity.put(d.province, cap - 1);
                out.add(d.id);
            } else {
                rest.add(d);
            }
        }

        // 5. 其余由近到远向仍有空位的目标走一步；最多重算三次（目标满了再找下一个）
        for (int pass = 0; pass < 3 && !rest.isEmpty(); pass++) {
            Map<Integer, Integer> dist = new HashMap<Integer, Integer>();
            Map<Integer, Integer> next = new HashMap<Integer, Integer>();
            Map<Integer, Integer> src = new HashMap<Integer, Integer>();
            ArrayDeque<Integer> q = new ArrayDeque<Integer>();
            for (Map.Entry<Integer, Integer> e : capacity.entrySet()) {
                if (e.getValue() <= 0) continue;
                dist.put(e.getKey(), 0);
                src.put(e.getKey(), e.getKey());
                q.add(e.getKey());
            }
            if (q.isEmpty()) break;
            while (!q.isEmpty()) {
                int cur = q.removeFirst();
                Province p = FrontlineRules.province(cur);
                if (p == null) continue;
                for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                    int nb = p.getNeighboringProvinces(k);
                    if (dist.containsKey(nb) || !ownLand(nb, civ)) continue;
                    dist.put(nb, dist.get(cur) + 1);
                    next.put(nb, cur);
                    src.put(nb, src.get(cur));
                    q.add(nb);
                }
            }
            final Map<Integer, Integer> dd = dist;
            List<DivisionModel$Division> todo = new ArrayList<DivisionModel$Division>();
            for (DivisionModel$Division d : rest) if (dd.containsKey(d.province)) todo.add(d);
            Collections.sort(todo, new Comparator<DivisionModel$Division>() {
                public int compare(DivisionModel$Division a, DivisionModel$Division b) {
                    return dd.get(a.province) - dd.get(b.province);
                }
            });
            List<DivisionModel$Division> still = new ArrayList<DivisionModel$Division>();
            boolean full = false;
            for (DivisionModel$Division d : todo) {
                int target = src.get(d.province);
                Integer cap = capacity.get(target);
                if (cap == null || cap <= 0) {
                    still.add(d);
                    full = true;
                    continue;
                }
                if (d.moving) {
                    // 已在行军中的不打断，只占位
                    capacity.put(target, cap - 1);
                    out.add(d.id);
                    continue;
                }
                if (!BattlePlans.ready(civ, d, false)) continue;
                Integer step = next.get(d.province);
                if (step == null) continue;
                List ids = new ArrayList();
                ids.add(d.id);
                if (BattlePlans.issue(civ, d.province, step, ids)) {
                    capacity.put(target, cap - 1);
                    out.add(d.id);
                }
            }
            rest = still;
            if (!full) break;
        }
    }
}
