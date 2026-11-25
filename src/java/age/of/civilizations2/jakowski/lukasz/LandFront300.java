package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v302/v303：陆军前线（参照钢铁雄心4）。
 *
 *  - v303 画前线：在“前线”画线模式下，第一下点在敌国领土上，直接预览与该国接壤的整段边境（相当于原来
 *    “点边境 → 预览整段”两步）；按住继续拖动则只取拖过的一段。仍需点“保存前线”确认。
 *  - 进攻目标线全部拿下（且没有后续阶段）：不再停用，转为守备，前线移到新边境。
 *  - v302 曾加入“自动生成前线”，用户反馈会布到不想要的地方，v303 已删除（原版 ArmySlots.followFront 仍会让已画的前线跟随边境）。
 */
final class LandFront300 {
    private LandFront300() {}

    /** 从原前线或师团位置向外搜索边境的最大步数。 */
    static final int SEARCH_DEPTH = 4;
    static final int MAX_FRONT = 128;

    static final String STATUS_ADJUSTED = "前线已随边境自动调整";
    static final String STATUS_CREATED = "已自动沿边境生成前线";

    // ------------------------------------------------------------------ 纯图算法（便于隔离测试）

    /** 省份邻接查询。 */
    interface Graph {
        int[] neighbors(int p);
        /** 陆地省份（可经过）。 */
        boolean land(int p);
    }

    /** 多源广度优先：返回从 seeds 出发、只经过陆地、步数不超过 depth 的省份及步数。 */
    static Map<Integer, Integer> distances(Graph g, Set<Integer> seeds, int depth) {
        Map<Integer, Integer> d = new HashMap<Integer, Integer>();
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        for (Integer s : seeds) {
            if (s == null || s.intValue() < 0) continue;
            if (d.put(s, 0) == null) q.add(s);
        }
        while (!q.isEmpty()) {
            int p = q.remove();
            int dp = d.get(p);
            if (dp >= depth) continue;
            int[] ns = g.neighbors(p);
            if (ns == null) continue;
            for (int n : ns) {
                if (n < 0 || d.containsKey(n) || !g.land(n)) continue;
                d.put(n, dp + 1);
                q.add(n);
            }
        }
        return d;
    }

    /** 在边境集合 border 中，取与 start 相连（只走 border 内部）的一段，按离 start 由近到远，最多 limit 格。 */
    static List<Integer> segment(Graph g, Set<Integer> border, int start, int limit) {
        List<Integer> out = new ArrayList<Integer>();
        if (!border.contains(start)) return out;
        Set<Integer> seen = new HashSet<Integer>();
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        q.add(start);
        seen.add(start);
        while (!q.isEmpty() && out.size() < limit) {
            int p = q.remove();
            out.add(p);
            int[] ns = g.neighbors(p);
            if (ns == null) continue;
            for (int n : ns) {
                if (border.contains(n) && seen.add(n)) q.add(n);
            }
        }
        return out;
    }

    /**
     * 选出新前线：从 seeds（原前线或师团所在省）出发，在 depth 步内找最近的边境省，
     * 取它所在的连续边境段，并优先保留离 seeds 近的部分。找不到时返回空表。
     */
    static List<Integer> choose(Graph g, Set<Integer> border, Set<Integer> seeds, Set<Integer> taken, int limit) {
        List<Integer> none = new ArrayList<Integer>();
        if (border.isEmpty() || seeds.isEmpty()) return none;
        Set<Integer> free = new HashSet<Integer>(border);
        if (taken != null) free.removeAll(taken);
        if (free.isEmpty()) free = new HashSet<Integer>(border);
        Map<Integer, Integer> d = distances(g, seeds, SEARCH_DEPTH);
        int best = -1;
        int bestD = Integer.MAX_VALUE;
        for (Map.Entry<Integer, Integer> e : d.entrySet()) {
            int p = e.getKey();
            if (!free.contains(p)) continue;
            int v = e.getValue();
            if (v < bestD || (v == bestD && p < best)) { bestD = v; best = p; }
        }
        if (best < 0) return none;
        List<Integer> seg = segment(g, free, best, Math.max(1, Math.min(MAX_FRONT, limit)));
        return seg;
    }

    // ------------------------------------------------------------------ 游戏接入

    static final Graph GAME = new Graph() {
        public int[] neighbors(int p) {
            Province pr = FrontlineRules.province(p);
            if (pr == null) return null;
            int n = pr.getNeighboringProvincesSize();
            int[] out = new int[n];
            for (int i = 0; i < n; i++) out[i] = pr.getNeighboringProvinces(i);
            return out;
        }
        public boolean land(int p) {
            Province pr = FrontlineRules.province(p);
            return pr != null && !pr.getSeaProvince();
        }
    };

    /** 本国与敌方接壤的省份；没开战且选了目标国时，用与目标国接壤的省份。 */
    static Set<Integer> borderSet(int civ, int enemy) {
        Set<Integer> out = new HashSet<Integer>();
        Civilization c = CFG.game.getCiv(civ);
        int n = c.getNumOfProvinces();
        for (int i = 0; i < n; i++) {
            int p = c.getProvinceID(i);
            if (BattlePlans.border(civ, p, -1)) out.add(p);
        }
        if (!out.isEmpty() || enemy <= 0) return out;
        for (int i = 0; i < n; i++) {
            int p = c.getProvinceID(i);
            if (!BattlePlans.own(civ, p)) continue;
            Province pr = FrontlineRules.province(p);
            if (pr == null) continue;
            for (int k = 0; k < pr.getNeighboringProvincesSize(); k++) {
                Province q = FrontlineRules.province(pr.getNeighboringProvinces(k));
                if (q != null && !q.getSeaProvince() && q.getCivID() == enemy) { out.add(p); break; }
            }
        }
        return out;
    }

    static boolean skip(BattlePlans$Plan plan) {
        return plan == null || plan.marine || plan.aiLanding || plan.fallback
                || (plan.goals != null && !plan.goals.isEmpty());
    }

    /** 画前线时第一下点在敌国领土：预览整段边境。由 ArmyDesk.sample 调用。 */
    static void tapEnemy(int owner) {
        try {
            if (ArmyDesk.mode != 1) return;
            if (owner <= 0 || owner == ArmyDesk.c) return;
            if (ArmyDesk.stroke == null || ArmyDesk.stroke.size() != 1) return;
            LandPlanTouch273.previewWholeBorder();
        } catch (RuntimeException ex) {
            // 预览失败时保留点选结果
        }
    }

    /** 重新生成前线；force 时即使原前线完好也重算。返回是否改动。 */
    static boolean rebuild(int civ, BattlePlans$Plan plan, boolean created, boolean force) {
        Set<Integer> seeds = new HashSet<Integer>();
        if (plan.goals != null) for (Object o : plan.goals) seeds.add((Integer) o);
        for (Object o : plan.front) seeds.add((Integer) o);
        Set<Long> ids = new HashSet<Long>();
        if (plan.units != null) for (Object o : plan.units) ids.add((Long) o);
        DivisionModel$State st = DivisionRuntime.state(civ);
        Set<Integer> taken = new HashSet<Integer>();
        if (st != null) {
            if (st.divisions != null) {
                for (Object o : st.divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && ids.contains(d.id) && d.province >= 0 && (seeds.isEmpty() || created)) seeds.add(d.province);
                }
            }
            if (st.battlePlans != null) {
                for (Object o : st.battlePlans) {
                    BattlePlans$Plan other = (BattlePlans$Plan) o;
                    if (other == null || other == plan || other.front == null) continue;
                    for (Object p : other.front) taken.add((Integer) p);
                }
            }
        }
        Set<Integer> border = borderSet(civ, plan.enemy);
        int units = plan.units == null ? 0 : plan.units.size();
        int limit = Math.max(plan.front.size() + 4, Math.max(6, units * 2));
        List<Integer> chosen = choose(GAME, border, seeds, taken, limit);
        if (chosen.isEmpty()) return false;
        Set<Integer> set = new java.util.LinkedHashSet<Integer>(chosen);
        List chain = BattlePlans.orderChain(set);
        if (!force && chain.equals(plan.front)) return false;
        plan.front.clear();
        plan.front.addAll(chain);
        plan.status = created ? STATUS_CREATED : STATUS_ADJUSTED;
        return true;
    }

    /**
     * 进攻目标线全部拿下时调用（替代原来的“目标线已达成 · 请重绘目标线”并停用）。
     * 有后续阶段时返回 false，沿用原逻辑。
     */
    static boolean reached(int civ, BattlePlans$Plan plan) {
        try {
            if (plan == null || plan.marine || plan.aiLanding) return false;
            if (plan.stages != null && !plan.stages.isEmpty()) return false;
            if (!CountryControl.human(civ)) return false;
            List<Integer> oldGoals = new ArrayList<Integer>();
            for (Object o : plan.goals) oldGoals.add((Integer) o);
            plan.goals.clear();
            plan.holdUntilWar = false;
            plan.enabled = false;
            // 以拿下的目标线为起点，移到新边境
            plan.front.clear();
            plan.front.addAll(oldGoals);
            boolean moved = rebuild(civ, plan, false, true);
            if (!moved) {
                plan.front.clear();
                for (Integer p : oldGoals) if (BattlePlans.own(civ, p)) plan.front.add(p);
            }
            plan.status = "目标线已达成 · 已转为守备，前线随新边境布防";
            PBEditSafety.toast("战线 #" + plan.id + " 已拿下目标线，转为守备新边境；可再画进攻线继续推进");
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }
}
