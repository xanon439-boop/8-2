package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v333：电脑陆军部署。
 *  1. 岛国（首都所在陆块上没有别国领土）：除了参加登陆的部队，本土部队常年分散驻在沿海省份，港口加倍；
 *  2. 战前部署：正在对别国制造宣称、或被别国制造宣称时，提前把部队压到与对方接壤的边境；
 *  3. 支援盟友：开战后本国与敌国没有陆地接壤、而盟国有时，派约四成野战部队到盟国与敌国接壤的省份。
 * 只作用于电脑国家；调动数量不设上限（v334），只动空闲的师（没有命令、没在行军、没编入登陆）。
 */
final class Army333 {
    private Army333() {}

    /** v334：不设调动上限。 */
    private static final int MAX_MOVES = Integer.MAX_VALUE;

    /** BattlePlans.aiCore 开头调用。 */
    static void turn(int civ, List units) {
        try {
            if (civ <= 0 || CountryControl.player(civ) >= 0 || units == null || units.isEmpty()) return;
            if (!DivisionRuntime.active(civ)) return;
            Civilization c = CFG.game.getCiv(civ);
            if (c == null || c.getNumOfProvinces() <= 0) return;
            DivisionModel$State st = DivisionRuntime.state(civ);
            Ctx x = new Ctx(civ, st, units);
            Set<Integer> home = island(civ, c);
            if (home != null) {
                coast(x, home);
            } else if (!c.isAtWar()) {
                prewar(x);
            } else {
                allies(x);
            }
        } catch (Throwable t) {
            // 部署失败不影响其他电脑逻辑
        }
    }

    // ------------------------------------------------------------------ 公共

    private static final class Ctx {
        final int civ;
        final DivisionModel$State st;
        final List<DivisionModel$Division> idle = new ArrayList<DivisionModel$Division>();
        final List<DivisionModel$Division> all = new ArrayList<DivisionModel$Division>();
        final Map<Integer, LandMarch$Paths> paths = new HashMap<Integer, LandMarch$Paths>();
        DivisionRuntime$World world;
        int moves;

        Ctx(int civ, DivisionModel$State st, List units) {
            this.civ = civ;
            this.st = st;
            Set<Long> busy = new HashSet<Long>();
            try {
                Set s = LandingPlan.committed(st, true);
                if (s != null) for (Object o : s) busy.add((Long) o);
            } catch (RuntimeException ex) {
                // 忽略
            }
            if (st.orders != null) {
                for (Object o : st.orders) {
                    DivisionModel$Order od = (DivisionModel$Order) o;
                    if (od != null && od.divisions != null) for (Object id : od.divisions) busy.add((Long) id);
                }
            }
            for (Object o : units) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d == null || d.men <= 0) continue;
                all.add(d);
                if (busy.contains(Long.valueOf(d.id)) || d.marchTarget != 0L) continue;
                if (!BattlePlans.ready(civ, d, false)) continue;
                idle.add(d);
            }
        }

        boolean march(DivisionModel$Division d, int dest) {
            if (moves >= MAX_MOVES || d.province == dest) return false;
            try {
                if (world == null) world = new DivisionRuntime$World(civ);
                LandMarch$Paths p = paths.get(dest);
                if (p == null) {
                    p = new LandMarch$Paths(world, dest);
                    paths.put(dest, p);
                }
                List<DivisionModel$Division> one = Collections.singletonList(d);
                int[] r = p.route(d.province, one);
                if (r == null || r.length < 2) return false;
                int hop = p.hop(r, one);
                Set<Long> ids = new HashSet<Long>();
                ids.add(Long.valueOf(d.id));
                if (LandMarch.issue(st, civ, d.province, hop, dest, ids)) {
                    moves++;
                    return true;
                }
            } catch (RuntimeException ex) {
                // 这一师走不通就跳过
            }
            return false;
        }
    }

    private static boolean land(Province p) {
        return p != null && !p.getSeaProvince() && p.getWasteland() < 0;
    }

    /** 每个目标省的配额；把空闲师从配额外的地方派到缺额最多的目标省。 */
    private static void distribute(Ctx x, Map<Integer, Integer> quota, Set<Integer> keepZone) {
        Map<Integer, Integer> have = new HashMap<Integer, Integer>();
        for (DivisionModel$Division d : x.all) {
            if (quota.containsKey(d.province)) {
                Integer n = have.get(d.province);
                have.put(d.province, n == null ? 1 : n + 1);
            }
        }
        List<DivisionModel$Division> movable = new ArrayList<DivisionModel$Division>();
        Map<Integer, Integer> spare = new HashMap<Integer, Integer>();
        for (Map.Entry<Integer, Integer> e : have.entrySet()) {
            int extra = e.getValue() - quota.get(e.getKey());
            if (extra > 0) spare.put(e.getKey(), extra);
        }
        for (DivisionModel$Division d : x.idle) {
            if (quota.containsKey(d.province)) {
                Integer s = spare.get(d.province);
                if (s != null && s > 0) {
                    spare.put(d.province, s - 1);
                    movable.add(d);
                }
            } else if (keepZone == null || keepZone.contains(d.province)) {
                movable.add(d);
            }
        }
        for (DivisionModel$Division d : movable) {
            if (x.moves >= MAX_MOVES) return;
            int best = -1;
            int gap = 0;
            for (Map.Entry<Integer, Integer> e : quota.entrySet()) {
                Integer h = have.get(e.getKey());
                int g = e.getValue() - (h == null ? 0 : h);
                if (g > gap) {
                    gap = g;
                    best = e.getKey();
                }
            }
            if (best < 0) return;
            if (x.march(d, best)) {
                Integer h = have.get(best);
                have.put(best, h == null ? 1 : h + 1);
                if (quota.containsKey(d.province)) {
                    Integer h0 = have.get(d.province);
                    if (h0 != null) have.put(d.province, h0 - 1);
                }
            } else {
                // 去不了这一格，本回合不再尝试它
                quota.put(best, have.get(best) == null ? 0 : have.get(best));
            }
        }
    }

    private static Map<Integer, Integer> quota(List<Integer> cells, Map<Integer, Integer> weight, int want, int cap) {
        Map<Integer, Integer> q = new LinkedHashMap<Integer, Integer>();
        if (cells.isEmpty() || want <= 0) return q;
        int sum = 0;
        for (int p : cells) sum += weight == null ? 1 : weight.get(p);
        for (int p : cells) {
            int w = weight == null ? 1 : weight.get(p);
            int n = (int) Math.ceil((double) want * w / Math.max(1, sum));
            q.put(p, Math.max(1, Math.min(cap, n)));
        }
        return q;
    }

    // ------------------------------------------------------------------ 1. 岛国沿海驻防

    private static final Map<Integer, Set<Integer>> HOME = new HashMap<Integer, Set<Integer>>();
    private static final Map<Integer, Integer> HOME_TURN = new HashMap<Integer, Integer>();
    private static Object homeGame;

    /** 首都陆块上没有别国领土则返回本土省份集合，否则 null。每 10 回合重算一次。 */
    static Set<Integer> island(int civ, Civilization c) {
        if (homeGame != CFG.game) {
            HOME.clear();
            HOME_TURN.clear();
            homeGame = CFG.game;
        }
        Integer t = HOME_TURN.get(civ);
        int now = Game_Calendar.TURN_ID;
        if (t != null && now - t < 10 && now >= t) return HOME.get(civ);
        Set<Integer> out = null;
        try {
            int cap = c.getCapitalProvinceID();
            Province p0 = FrontlineRules.province(cap);
            if (land(p0) && p0.getCivID() == civ) {
                Set<Integer> seen = new HashSet<Integer>();
                ArrayDeque<Integer> q = new ArrayDeque<Integer>();
                seen.add(cap);
                q.add(cap);
                boolean foreign = false;
                while (!q.isEmpty() && !foreign && seen.size() < 600) {
                    Province p = FrontlineRules.province(q.poll());
                    for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                        int n = p.getNeighboringProvinces(k);
                        Province np = FrontlineRules.province(n);
                        if (!land(np) || seen.contains(n)) continue;
                        if (np.getCivID() != civ) {
                            foreign = true;
                            break;
                        }
                        seen.add(n);
                        q.add(n);
                    }
                }
                if (!foreign && seen.size() < 600) out = seen;
            }
        } catch (RuntimeException ex) {
            out = null;
        }
        HOME.put(civ, out);
        HOME_TURN.put(civ, now);
        return out;
    }

    private static void coast(Ctx x, Set<Integer> home) {
        List<Integer> cells = new ArrayList<Integer>();
        Map<Integer, Integer> weight = new HashMap<Integer, Integer>();
        for (int id : home) {
            Province p = FrontlineRules.province(id);
            if (p == null) continue;
            boolean sea = false;
            for (int k = 0; k < p.getNeighboringProvincesSize() && !sea; k++) {
                Province n = FrontlineRules.province(p.getNeighboringProvinces(k));
                sea = n != null && n.getSeaProvince();
            }
            if (!sea) continue;
            cells.add(id);
            weight.put(id, p.getLevelOfPort() > 0 ? 2 : 1);
        }
        int n = 0;
        for (DivisionModel$Division d : x.all) if (home.contains(d.province)) n++;
        if (cells.isEmpty() || n == 0) return;
        distribute(x, quota(cells, weight, n, 6), home);
    }

    // ------------------------------------------------------------------ 2. 战前部署

    private static void prewar(Ctx x) {
        Set<Integer> rivals = new HashSet<Integer>();
        boolean attacker = false;
        try {
            List l = WarDiplomacyRules.claimsFrom(x.civ);
            if (l != null) for (Object o : l) { rivals.add((Integer) o); attacker = true; }
            Set s = WarDiplomacyRules.claimThreatsOn(x.civ);
            if (s != null) for (Object o : s) rivals.add((Integer) o);
        } catch (RuntimeException ex) {
            return;
        }
        rivals.remove(x.civ);
        if (rivals.isEmpty()) return;
        List<Integer> cells = new ArrayList<Integer>();
        Civilization c = CFG.game.getCiv(x.civ);
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            int id = c.getProvinceID(i);
            Province p = FrontlineRules.province(id);
            if (!land(p) || p.getCivID() != x.civ) continue;
            for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                Province n = FrontlineRules.province(p.getNeighboringProvinces(k));
                if (land(n) && rivals.contains(n.getCivID())) {
                    cells.add(id);
                    break;
                }
            }
        }
        if (cells.isEmpty()) return;
        int want = (int) Math.round(x.all.size() * (attacker ? 0.6 : 0.5));
        distribute(x, quota(cells, null, want, 4), null);
    }

    // ------------------------------------------------------------------ 3. 支援盟友

    private static void allies(Ctx x) {
        Game g = CFG.game;
        Civilization c = g.getCiv(x.civ);
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            if (BattlePlans.border(x.civ, c.getProvinceID(i), -1)) return; // 自己有陆上战线
        }
        List<Integer> cells = new ArrayList<Integer>();
        int n = g.getCivsSize();
        for (int a = 1; a < n; a++) {
            if (a == x.civ || !g.isAlly(x.civ, a)) continue;
            Civilization ac = g.getCiv(a);
            if (ac == null || !ac.isAtWar()) continue;
            for (int i = 0; i < ac.getNumOfProvinces(); i++) {
                int id = ac.getProvinceID(i);
                Province p = FrontlineRules.province(id);
                if (!land(p)) continue;
                for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                    if (BattlePlans.enemy(x.civ, p.getNeighboringProvinces(k), -1)) {
                        cells.add(id);
                        break;
                    }
                }
            }
        }
        if (cells.isEmpty()) return;
        int want = (int) Math.round(x.all.size() * 0.4);
        int there = 0;
        Set<Integer> front = new HashSet<Integer>(cells);
        for (DivisionModel$Division d : x.all) if (front.contains(d.province)) there++;
        if (there >= want) return;
        // 只从本国领土上抽调
        Set<Integer> own = new HashSet<Integer>();
        for (int i = 0; i < c.getNumOfProvinces(); i++) own.add(c.getProvinceID(i));
        distribute(x, quota(cells, null, want, 3), own);
    }
}
