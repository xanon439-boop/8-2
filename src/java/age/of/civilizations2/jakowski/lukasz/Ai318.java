package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v318：电脑陆军。
 *  1. 主攻方向：开战后每回合按胜算挑出少数几个突破口，进攻集中在那里；
 *     其余地段只在胜算明显占优时才进攻（原来每个组织度够的师都会对相邻敌省发起进攻，不看胜算）。
 *  2. 补给：出发省补给差时不选为主攻方向，次要进攻的门槛再提高。
 *  3. 包围圈：被孤立或断了补给的敌省作为进攻目标时加分，进攻门槛放宽。
 *  4. 改编：和平时期（或战时远离前线的师）装备、人力够用时，把开局的纯步兵师逐步改编为“AI·炮兵步兵师”。
 * 只作用于电脑国家，玩家国家不受影响。
 */
final class Ai318 {
    private Ai318() {}

    /** 默认值，实际取 GrowthRules292。 */
    static final double MAIN = 1.0;
    static final double SECONDARY = 1.6;
    static final double POCKET = 0.7;
    static final double POOR_SUPPLY = 2.0;
    /** 进攻目标评分加成（AiAssault288$Target.score，原有范围约 0~7）。 */
    static final double MAIN_BONUS = 4.0;
    static final double POCKET_BONUS = 2.0;

    static final class Plan {
        int turn;
        Object game;
        final Set<Integer> main = new HashSet<Integer>();
        final Map<Integer, Boolean> pockets = new HashMap<Integer, Boolean>();
        int asked;
        int refused;
    }

    private static final Map<Integer, Plan> PLANS = new HashMap<Integer, Plan>();
    /** 正在执行 AiAssault288.attack 的国家，供 Target 评分使用。 */
    static int current = -1;

    static boolean ai(int civ) {
        try {
            return civ > 0 && CountryControl.player(civ) < 0;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static Plan plan(int civ) {
        Plan p = PLANS.get(civ);
        if (p == null || p.game != CFG.game || p.turn != Game_Calendar.TURN_ID) return null;
        return p;
    }

    // ------------------------------------------------------------------ 主攻方向

    /** BattlePlans.aiCore：在 AiAssault288.attack 之前调用。 */
    static void prepare(int civ, List units) {
        current = civ;
        try {
            if (!ai(civ) || units == null || units.isEmpty()) return;
            Civilization c = CFG.game.getCiv(civ);
            if (c == null || !c.isAtWar()) return;
            Plan p = new Plan();
            p.turn = Game_Calendar.TURN_ID;
            p.game = CFG.game;
            PLANS.put(civ, p);

            Map<Integer, List<DivisionModel$Division>> byProvince = new LinkedHashMap<Integer, List<DivisionModel$Division>>();
            int ready = 0;
            for (Object o : units) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d == null || !AiAssault288.ready(civ, d) || !BattlePlans.land(d.province)) continue;
                List<DivisionModel$Division> l = byProvince.get(d.province);
                if (l == null) {
                    l = new ArrayList<DivisionModel$Division>();
                    byProvince.put(d.province, l);
                }
                l.add(d);
                ready++;
            }
            if (ready == 0) return;

            final Map<Integer, Double> value = new HashMap<Integer, Double>();
            final Map<Integer, Double> ratio = new HashMap<Integer, Double>();
            for (Map.Entry<Integer, List<DivisionModel$Division>> e : byProvince.entrySet()) {
                int from = e.getKey();
                Province fp = FrontlineRules.province(from);
                if (fp == null) continue;
                double supply = supply(from);
                for (int i = 0; i < fp.getNeighboringProvincesSize(); i++) {
                    int to = fp.getNeighboringProvinces(i);
                    if (!BattlePlans.enemy(civ, to, -1) || WarDiplomacyRules.isDmzFor(civ, to)) continue;
                    List forces = forces(civ, to, e.getValue());
                    double r = DivisionAi.organizationRatio(civ, forces, to);
                    if (Double.isNaN(r)) continue;
                    boolean pocket = pocket(p, civ, to);
                    double v = Math.min(r, 3.0) * (0.5 + 0.5 * supply) * (pocket ? 1.5 : 1.0);
                    if (supply < 0.5 && !pocket) v *= 0.3;
                    Double old = value.get(to);
                    if (old == null || v > old) {
                        value.put(to, v);
                        ratio.put(to, r);
                    }
                }
            }
            List<Integer> targets = new ArrayList<Integer>(value.keySet());
            Collections.sort(targets, new Comparator<Integer>() {
                public int compare(Integer a, Integer b) {
                    return Double.compare(value.get(b), value.get(a));
                }
            });
            int k = Math.max(1, Math.min(GrowthRules292.aiMaxAxes(), ready / GrowthRules292.aiDivisionsPerAxis()));
            for (Integer t : targets) {
                if (p.main.size() >= k) break;
                double r = ratio.get(t);
                boolean pocket = pocket(p, civ, t);
                if (r >= GrowthRules292.aiMain() * 0.9 || (pocket && r >= GrowthRules292.aiPocket())) p.main.add(t);
            }
        } catch (RuntimeException ex) {
            PLANS.remove(civ);
        }
    }

    /** AiAssault288$Target 构造末尾：主攻方向、包围圈加分。 */
    static double bonus(int province) {
        try {
            Plan p = plan(current);
            if (p == null) return 0.0;
            double b = 0.0;
            if (p.main.contains(province)) b += MAIN_BONUS;
            if (pocket(p, current, province)) b += POCKET_BONUS;
            return b;
        } catch (RuntimeException ex) {
            return 0.0;
        }
    }

    /** 代替 AiAssault288.attack 中的 BattlePlans.issue：胜算不够的进攻不下令。 */
    static boolean issue(int civ, int from, int to, List ids) {
        Plan p = plan(civ);
        if (p == null || !ai(civ)) return BattlePlans.issue(civ, from, to, ids);
        try {
            p.asked++;
            List<DivisionModel$Division> divs = new ArrayList<DivisionModel$Division>();
            DivisionModel$State st = DivisionRuntime.state(civ);
            for (Object o : ids) {
                DivisionModel$Division d = DivisionModel.find(st, ((Long) o).longValue());
                if (d != null) divs.add(d);
            }
            double r = DivisionAi.organizationRatio(civ, forces(civ, to, divs), to);
            if (!(r >= need(p, civ, from, to))) {
                p.refused++;
                return false;
            }
        } catch (RuntimeException ex) {
            // 估算失败时沿用原逻辑
        }
        return BattlePlans.issue(civ, from, to, ids);
    }

    static double need(Plan p, int civ, int from, int to) {
        boolean main = p.main.contains(to);
        boolean pocket = pocket(p, civ, to);
        double need = main ? GrowthRules292.aiMain() : GrowthRules292.aiSecondary();
        if (!main && !pocket && supply(from) < 0.5) need = GrowthRules292.aiPoorSupply();
        if (pocket) need = Math.min(need, GrowthRules292.aiPocket());
        return need;
    }

    static List forces(int civ, int to, List<DivisionModel$Division> divs) {
        List out = new ArrayList();
        List queued = DivisionAi.queuedForces(civ, to);
        if (queued != null) out.addAll(queued);
        for (DivisionModel$Division d : divs) out.add(new DivisionCombat$Force(civ, d));
        return out;
    }

    /** 0~1，1 为补给充足。 */
    static double supply(int province) {
        try {
            double f = CombatSupply.factor(province);
            if (Double.isNaN(f)) return 1.0;
            return Math.max(0.0, Math.min(1.0, f));
        } catch (RuntimeException ex) {
            return 1.0;
        }
    }

    /** 敌省被孤立（陆上邻省没有其所属国或其盟国的领土）或断了补给。 */
    static boolean pocket(Plan p, int civ, int province) {
        Boolean cached = p == null ? null : p.pockets.get(province);
        if (cached != null) return cached.booleanValue();
        boolean r = false;
        try {
            Province pr = FrontlineRules.province(province);
            if (pr != null && !pr.getSeaProvince()) {
                int owner = pr.getCivID();
                if (owner > 0 && owner != civ) {
                    boolean linked = false;
                    for (int i = 0; i < pr.getNeighboringProvincesSize() && !linked; i++) {
                        Province n = FrontlineRules.province(pr.getNeighboringProvinces(i));
                        if (n == null || n.getSeaProvince() || n.getWasteland() >= 0) continue;
                        int o = n.getCivID();
                        if (o == owner || (o > 0 && CFG.game.isAlly(owner, o))) linked = true;
                    }
                    r = !linked || !SupplyRules.isSupplied(pr);
                }
            }
        } catch (RuntimeException ex) {
            r = false;
        }
        if (p != null) p.pockets.put(province, r);
        return r;
    }

    /** 看海/日志用：本回合主攻方向数、被否决的进攻数。 */
    static String summary(int civ) {
        Plan p = plan(civ);
        if (p == null) return "";
        return "主攻方向 " + p.main.size() + " · 进攻请求 " + p.asked + " · 胜算不足取消 " + p.refused;
    }

    // ------------------------------------------------------------------ 改编

    static final String TARGET = "AI·炮兵步兵师";

    /** BattlePlans.aiCore 末尾调用。 */
    static int refit(int civ) {
        if (!ai(civ)) return 0;
        int done = 0;
        try {
            done = refitBody(civ);
        } finally {
            Plan p = plan(civ);
            Log.add(p == null ? 0 : p.main.size(), p == null ? 0 : p.asked,
                    p == null ? 0 : p.refused, done);
        }
        return done;
    }

    private static int refitBody(int civ) {
        int done = 0;
        try {
            if (!DivisionAi.enabled(civ)) return 0;
            if (!GrowthRules292.aiRefit()) return 0;
            Civilization c = CFG.game.getCiv(civ);
            if (c == null) return 0;
            boolean war = c.isAtWar();
            DivisionAi.prepare(civ);
            DivisionModel$State st = DivisionRuntime.state(civ);
            if (st == null || st.divisions == null || st.templates == null) return 0;
            DivisionModel$Template target = null;
            for (Object o : st.templates) {
                DivisionModel$Template t = (DivisionModel$Template) o;
                if (t != null && TARGET.equals(t.name)) target = t;
            }
            if (target == null) return 0;
            int limit = war ? 1 : Math.max(1, Math.min(4, st.divisions.size() / 25));
            Set<Long> busy = new HashSet<Long>();
            if (st.orders != null) for (Object o : st.orders) {
                DivisionModel$Order od = (DivisionModel$Order) o;
                if (od != null && od.divisions != null) for (Object id : od.divisions) busy.add((Long) id);
            }
            DivisionRuntime$World world = new DivisionRuntime$World(civ);
            for (Object o : new ArrayList(st.divisions)) {
                if (done >= limit) break;
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (!candidate(d, target) || busy.contains(d.id)) continue;
                if (war && nearEnemy(civ, d.province)) continue;
                if (!affordable(civ, d, target, world)) continue;
                try {
                    DivisionModel.convert(st, d.id, target, world);
                    done++;
                } catch (RuntimeException ex) {
                    // 不满足改编条件（移动中、刚交战、未连通、特种营上限等），下回合再试
                }
            }
        } catch (RuntimeException ex) {
            // 改编失败不影响其他电脑逻辑
        }
        return done;
    }

    /** 纯步兵（主战营全是步兵营，没有特种营）且不是电脑自己的编制。 */
    static boolean candidate(DivisionModel$Division d, DivisionModel$Template target) {
        if (d == null || d.template == null || d.men <= 0 || d.moving) return false;
        DivisionModel$Template t = d.template;
        if (t.name != null && t.name.startsWith("AI·")) return false;
        if (t.specialists201 != 0) return false;
        // line：每个主战营的兵种编号（0 步兵、1 骑兵、2 炮兵、3 摩托化、4 装甲，负数为空格）
        int[] line = t.line;
        if (line == null) return false;
        int infantry = 0;
        for (int type : line) {
            if (type < 0) continue;
            if (type != 0) return false;
            infantry++;
        }
        return infantry >= 4;
    }

    static boolean nearEnemy(int civ, int province) {
        Province p = FrontlineRules.province(province);
        if (p == null) return true;
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int n = p.getNeighboringProvinces(i);
            if (BattlePlans.enemy(civ, n, -1)) return true;
            Province q = FrontlineRules.province(n);
            if (q == null) continue;
            for (int j = 0; j < q.getNeighboringProvincesSize(); j++) {
                if (BattlePlans.enemy(civ, q.getNeighboringProvinces(j), -1)) return true;
            }
        }
        return false;
    }

    /** 新增装备每一类库存都够 1.25 倍、人力够补满两次差额。 */
    static boolean affordable(int civ, DivisionModel$Division d, DivisionModel$Template target, DivisionRuntime$World world) {
        Equipment.sync(d);
        double[] want = Equipment.recipe(target, (double) target.manpower());
        double[] have = d.equipment;
        if (want == null) return false;
        for (int k = 0; k < want.length; k++) {
            double h = have != null && k < have.length ? have[k] : 0.0;
            double miss = want[k] - h;
            if (miss <= 1e-6) continue;
            if (Equipment.stock(civ, k) < miss * 1.25) return false;
        }
        long men = Math.max(0, target.manpower() - d.men);
        return world.manpower() >= men * 2L;
    }

    /** 看海模式下，每回合在系统日志写一行电脑陆军汇总。 */
    static final class Log {
        static int turn = Integer.MIN_VALUE;
        static int game;
        static int countries;
        static int axes;
        static int asked;
        static int refused;
        static int refits;

        static void add(int axes, int asked, int refused, int refits) {
            try {
                int g = System.identityHashCode(CFG.game);
                int t = Game_Calendar.TURN_ID;
                if (t != turn || g != game) {
                    flush();
                    turn = t;
                    game = g;
                    countries = 0;
                    Log.axes = 0;
                    Log.asked = 0;
                    Log.refused = 0;
                    Log.refits = 0;
                }
                if (axes > 0 || asked > 0 || refused > 0 || refits > 0) countries++;
                Log.axes += axes;
                Log.asked += asked;
                Log.refused += refused;
                Log.refits += refits;
            } catch (RuntimeException ignored) {
                // 日志失败不影响电脑逻辑
            }
        }

        static void flush() {
            try {
                if (turn == Integer.MIN_VALUE || !CFG.SPECTATOR_MODE
                        || game != System.identityHashCode(CFG.game) || countries == 0) return;
                SystemEvents.log("电脑陆军：第 " + turn + " 回合 " + countries + " 国 · 主攻方向 " + axes
                        + " · 进攻请求 " + asked + " · 胜算不足取消 " + refused + " · 改编 " + refits + " 个师");
            } catch (RuntimeException ignored) {
                // 忽略
            }
        }
    }
}
