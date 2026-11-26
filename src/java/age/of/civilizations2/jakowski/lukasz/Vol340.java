package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v340：志愿军（钢铁雄心4）。
 *  - 可以给正在打仗、而本国没参与那场战争的国家派志愿军（v341 起按钢铁雄心4：本国至少 30 个师，每 20 个师可派 1 个；
 *    对方每 7 个省份可接收 1 个）。
 *  - 派出的师交给受援国指挥，出现在受援国首都，名字前加“志愿·”；
 *    v341 起按钢铁雄心4：补充兵员和装备由派出国承担，志愿军的人数也算在派出国的已部署人力里。
 *  - 受援国停战、亡国，或本国与受援国开战时，志愿军自动回国（回到本国首都）；也可手动召回。
 *  - v343c：派出和召回都有 3 回合在途期，到达时组织度为 0；不能帮别人打自己的盟友 / 附庸 / 宗主；
 *    首都失守时落脚在受援国主力所在的省。
 *  - 电脑：和平时期、世界紧张度 ≥ 25%、意识形态相同的国家在打仗时，派志愿军。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Vol340 {
    private Vol340() {}

    /** 至少 REQUIRED 个师才能派；每 20 个师可派 1 个（钢铁雄心4）。 */
    /** 钢铁雄心4 是 30；本剧本开局只有 5 国超过 30 个师（英法约 20），按师的规模折算为 20。 */
    static final int REQUIRED = 20;

    static int divisions(int civ) {
        try {
            int n = 0;
            for (Object o : DivisionRuntime.state(civ).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.men > 0 && d.volunteerFrom340 == 0) n++;
            }
            return n;
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    static int limit(int civ) {
        int n = divisions(civ) + abroad(civ);
        return n < REQUIRED ? 0 : n / 20;
    }

    /** 受援国容量：对方每 7 个省份可接收 1 个（本地图的省份约为钢铁雄心4 的 3 倍大，对应其“每 20 省 1 个”）。 */
    static int capacity(int target) {
        try {
            return Math.max(1, CFG.game.getCiv(target).getNumOfProvinces() / 7);
        } catch (RuntimeException ex) {
            return 1;
        }
    }

    /** 本国已在 target 的志愿军师数。 */
    static int at(int civ, int target) {
        int n = 0;
        try {
            for (Object o : DivisionRuntime.state(target).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == civ) n++;
            }
        } catch (RuntimeException ex) {
            n = 0;
        }
        return n;
    }

    static int room(int civ, int target) {
        return Math.max(0, Math.min(limit(civ) - abroad(civ), capacity(target) - at(civ, target)));
    }

    /** 本国在外的志愿军师数。 */
    static int abroad(int civ) {
        int n = 0;
        Game g = CFG.game;
        for (int c = 1; c < g.getCivsSize(); c++) {
            if (c == civ || !DivisionRuntime.active(c)) continue;
            for (Object o : DivisionRuntime.state(c).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == civ) n++;
            }
        }
        return n;
    }

    /** 本国是否已经在这场战争里（与受援国的任一敌国交战）。 */
    /** 不能派：本国与受援国交战、已参加同一场战争，或受援国的敌人是本国的盟友 / 附庸 / 宗主。 */
    static boolean involved(int civ, int target) {
        Game g = CFG.game;
        if (g.getCivsAtWar(civ, target)) return true;
        for (int e = 1; e < g.getCivsSize(); e++) {
            if (e == civ || e == target) continue;
            if (!g.getCivsAtWar(target, e)) continue;
            if (g.getCivsAtWar(civ, e)) return true;
            if (Occ340.friendly(civ, e)) return true; // 不能帮别人打自己的盟友
        }
        return false;
    }

    static final int TRANSIT = 3;

    static List<Integer> candidates(int civ) {
        List<Integer> out = new ArrayList<Integer>();
        Game g = CFG.game;
        for (int t = 1; t < g.getCivsSize(); t++) {
            if (t == civ) continue;
            Civilization c = g.getCiv(t);
            if (c == null || c.getNumOfProvinces() <= 0 || !c.isAtWar()) continue;
            if (!DivisionRuntime.active(t)) continue;
            if (involved(civ, t)) continue;
            out.add(t);
        }
        return out;
    }

    /** 志愿军落脚点：首都；首都不在手里时，选本国控制、本国部队最多的陆地省（主力所在），再不行选人口最多的省。 */
    private static int home(int civ) {
        Civilization c = CFG.game.getCiv(civ);
        if (c == null || c.getNumOfProvinces() <= 0) return -1;
        int cap = c.getCapitalProvinceID();
        Province p = CFG.game.getProvince(cap);
        if (p != null && p.getCivID() == civ && !p.getSeaProvince()) return cap;
        java.util.Map<Integer, Integer> troops = new java.util.HashMap<Integer, Integer>();
        try {
            if (DivisionRuntime.active(civ)) {
                for (Object o : DivisionRuntime.state(civ).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d == null || d.men <= 0) continue;
                    Integer n = troops.get(d.province);
                    troops.put(d.province, n == null ? 1 : n + 1);
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        int best = -1, bestTroops = -1, bestPop = -1;
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            int id = c.getProvinceID(i);
            Province q = CFG.game.getProvince(id);
            if (q == null || q.getSeaProvince() || q.getCivID() != civ) continue;
            Integer n = troops.get(id);
            int tr = n == null ? 0 : n;
            int pop = 0;
            try {
                pop = q.getPopulationData().getPopulation();
            } catch (RuntimeException ex) {
                pop = 0;
            }
            if (tr > bestTroops || tr == bestTroops && pop > bestPop) {
                best = id;
                bestTroops = tr;
                bestPop = pop;
            }
        }
        return best >= 0 ? best : c.getProvinceID(0);
    }

    private static void move(DivisionModel$Division d, int from, int to, int province) {
        DivisionModel$State a = DivisionRuntime.state(from);
        DivisionModel$State b = DivisionRuntime.state(to);
        b.ensureLists();
        a.divisions.remove(d);
        d.id = b.next();
        d.province = province;
        d.moving = false;
        d.marchTarget = 0L;
        d.entrenchment = 0.0;
        b.divisions.add(d);
        try {
            DivisionIndex280.identitiesChanged();
            DivisionRuntime.project(from);
            DivisionRuntime.project(to);
        } catch (RuntimeException ex) {
            // 地图标记下回合刷新
        }
    }

    /** 派出 n 个空闲的师，返回实际派出数。 */
    static int send(int civ, int target, int n) {
        dirty();
        n = Math.min(n, room(civ, target));
        if (n <= 0 || involved(civ, target)) return 0;
        int to = home(target);
        if (to < 0) return 0;
        DivisionModel$State st = DivisionRuntime.state(civ);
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
        List<DivisionModel$Division> pick = new ArrayList<DivisionModel$Division>();
        for (Object o : st.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.men <= 0 || d.volunteerFrom340 > 0 || busy.contains(Long.valueOf(d.id)) || d.marchTarget != 0L) continue;
            if (!BattlePlans.ready(civ, d, false)) continue;
            pick.add(d);
        }
        Collections.sort(pick, new java.util.Comparator<DivisionModel$Division>() {
            public int compare(DivisionModel$Division a, DivisionModel$Division b) { return b.men - a.men; }
        });
        int sent = 0;
        String flag = CFG.game.getCiv(civ).getCivName();
        for (DivisionModel$Division d : pick) {
            if (sent >= n) break;
            move(d, civ, target, to);
            d.volunteerFrom340 = civ;
            d.volunteerTransit343 = TRANSIT; // 在途：3 回合内不能指挥，到达时组织度为 0
            d.stability = 0.0;
            d.volunteerSelf343 = CountryControl.player(civ) >= 0; // 玩家派出的默认自己指挥
            if (d.name != null && !d.name.startsWith("志愿")) d.name = "志愿·" + flag + "·" + d.name;
            sent++;
        }
        return sent;
    }

    /** 本国在 target 的志愿军改由谁指挥（v343）。 */
    static void setSelf(int civ, int target, boolean self) {
        try {
            DivisionModel$State st = DivisionRuntime.state(target);
            Set<Long> ids = new HashSet<Long>();
            for (Object o : st.divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == civ) {
                    d.volunteerSelf343 = self;
                    ids.add(Long.valueOf(d.id));
                }
            }
            // 换手时清掉对方之前给这些师下的命令，免得换手后还被旧命令拉走
            if (st.orders != null && !ids.isEmpty()) {
                for (Object o : new ArrayList(st.orders)) {
                    DivisionModel$Order od = (DivisionModel$Order) o;
                    if (od == null || od.divisions == null) continue;
                    od.divisions.removeAll(ids);
                    if (od.divisions.isEmpty()) st.orders.remove(od);
                }
            }
            Vol343.dirty();
            if (!self && Vol343.host == target) Vol343.exit();
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    /** 召回本国在 target 的志愿军。 */
    static int recall(int civ, int target) {
        dirty();
        int back = home(civ);
        int n = 0;
        if (!DivisionRuntime.active(target)) return 0;
        for (Object o : new ArrayList(DivisionRuntime.state(target).divisions)) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.volunteerFrom340 != civ) continue;
            if (back < 0) {
                d.volunteerFrom340 = 0;
                continue;
            }
            move(d, target, civ, back);
            d.volunteerFrom340 = 0;
            d.volunteerTransit343 = TRANSIT;
            d.stability = 0.0;
            d.volunteerSelf343 = false;
            if (d.name != null && d.name.startsWith("志愿·")) {
                int k = d.name.indexOf('·', 3);
                if (k > 0 && k + 1 < d.name.length()) d.name = d.name.substring(k + 1);
            }
            n++;
        }
        return n;
    }

    /** 每回合：该回国的回国；电脑派志愿军。 */
    static void advance(Game g) {
        dirty();
        // 在途倒计时
        try {
            for (int t = 1; t < g.getCivsSize(); t++) {
                if (!DivisionRuntime.active(t)) continue;
                for (Object o : DivisionRuntime.state(t).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && d.volunteerTransit343 > 0) d.volunteerTransit343--;
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        supplyLast = supplyNow;
        supplyNow = new java.util.HashMap<Integer, double[]>();
        int size = g.getCivsSize();
        for (int t = 1; t < size; t++) {
            if (!DivisionRuntime.active(t)) continue;
            Civilization tc = g.getCiv(t);
            Set<Integer> senders = new HashSet<Integer>();
            for (Object o : DivisionRuntime.state(t).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 > 0) senders.add(d.volunteerFrom340);
            }
            for (int s : senders) {
                boolean end = tc == null || tc.getNumOfProvinces() <= 0 || !tc.isAtWar() || g.getCivsAtWar(s, t);
                if (end) recall(s, t);
            }
        }
        if (WorldTension.get() < 25f) return;
        int turn = Game_Calendar.TURN_ID;
        for (int civ = 1; civ < size; civ++) {
            if ((turn + civ) % 10 != 0) continue;
            try {
                if (CountryControl.player(civ) >= 0 || !DivisionRuntime.active(civ)) continue;
                Civilization c = g.getCiv(civ);
                if (c == null || c.getNumOfProvinces() <= 0 || c.isAtWar()) continue;
                if (abroad(civ) >= limit(civ)) continue;
                for (int t : candidates(civ)) {
                    Civilization tc = g.getCiv(t);
                    if (tc.getIdeologyID() != c.getIdeologyID()) continue;
                    if (send(civ, t, room(civ, t)) > 0) break;
                }
            } catch (RuntimeException ex) {
                // 跳过这个国家
            }
        }
    }

    // ------------------------------------------------------------------ 外交页

    /** 取代 Dept314.diplomacy：原有内容 + 志愿军。 */
    static void diplomacy(final int civ) {
        final List<String> rows = new ArrayList<String>();
        final List<Runnable> acts = new ArrayList<Runnable>();
        try {
            rows.add("世界紧张度 " + Math.round(WorldTension.get()) + "% · " + WorldTension.shortLabel() + " ›");
            acts.add(new Runnable() { public void run() { WorldTension.open(); } });
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            for (Object o : Dept314.claimTargets(civ)) {
                final int t = ((Integer) o).intValue();
                rows.add("宣称就绪 · 对 " + Dept314.name(t) + " 宣战 ›");
                acts.add(new Runnable() { public void run() { Dept314.declare(t); } });
            }
        } catch (RuntimeException ex) {
            // 跳过
        }
        Civilization c = CFG.game.getCiv(civ);
        if (c != null && c.isAtWar()) {
            rows.add("当前处于战争中 · 点敌国查看战况与议和");
            acts.add(null);
        }
        int out = abroad(civ);
        rows.add(limit(civ) == 0 ? "派遣志愿军 · 需要至少 " + REQUIRED + " 个师（现有 " + divisions(civ) + "）"
                : Hi341.key("派遣志愿军 · 已派 " + out + " / 上限 " + limit(civ) + " 个师（每 20 个师可派 1 个）›"));
        acts.add(new Runnable() { public void run() { pickTarget(civ); } });
        final List<int[]> mine = new ArrayList<int[]>();
        for (int t = 1; t < CFG.game.getCivsSize(); t++) {
            if (t == civ || !DivisionRuntime.active(t)) continue;
            int n = 0;
            for (Object o : DivisionRuntime.state(t).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == civ) n++;
            }
            if (n > 0) mine.add(new int[] {t, n});
        }
        double[] last = lastSupply(civ);
        if (!mine.isEmpty()) {
            rows.add(Hi341.key("志愿军由本国补充 · 上回合补充人力 " + (last == null ? 0 : Math.round(last[0]))
                    + " · 装备 " + (last == null ? 0 : Math.round(last[1]))));
            acts.add(null);
        }
        for (final int[] m : mine) {
            int moving = 0;
            for (Object o : DivisionRuntime.state(m[0]).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == civ && d.volunteerTransit343 > 0) moving++;
            }
            if (moving > 0) {
                rows.add(Hi341.warn("在途：" + moving + " 个师正在前往 " + Dept314.name(m[0]) + "（派出后 " + TRANSIT + " 回合才能指挥）"));
                acts.add(null);
            }
            final int self = Vol343.count(civ, m[0]);
            if (self > 0) {
                rows.add(Hi341.key("在地图上指挥在 " + Dept314.name(m[0]) + " 的志愿军 · " + self + " 个师 ›"));
                acts.add(new Runnable() { public void run() { Vol343.enter(m[0]); } });
            }
            rows.add(self > 0 ? "交给 " + Dept314.name(m[0]) + " 指挥（对方电脑会调动他们）"
                    : Hi341.good("收回指挥权（由本国在地图上指挥）"));
            acts.add(new Runnable() {
                public void run() {
                    setSelf(civ, m[0], self == 0);
                    diplomacy(civ);
                }
            });
            rows.add("召回在 " + Dept314.name(m[0]) + " 的志愿军 · " + m[1] + " 个师");
            acts.add(new Runnable() {
                public void run() {
                    int n = recall(civ, m[0]);
                    FieldTouch.note("已召回 " + n + " 个师");
                    diplomacy(civ);
                }
            });
        }
        rows.add("对某国的外交行动：在地图上点该国领土");
        acts.add(null);
        OrderMenu.show("外交", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= acts.size()) return;
                Runnable r = acts.get(i);
                if (r != null) r.run();
                else FieldTouch.note("在地图上点一个国家，再选“外交行动”");
            }
        }, null);
    }

    static void pickTarget(final int civ) {
        final List<Integer> list = candidates(civ);
        List<String> rows = new ArrayList<String>();
        if (list.isEmpty()) rows.add("目前没有可以支援的交战国（本国已参战的战争除外）");
        for (int t : list) {
            int r = room(civ, t);
            rows.add(r > 0 ? Hi341.good(Dept314.name(t) + " · 可接收 " + r + " 个师 ›") : Dept314.name(t) + " · 已满 ›");
        }
        OrderMenu.show("派遣志愿军 · 选择受援国", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= list.size()) return;
                pickCount(civ, list.get(i));
            }
        }, new Runnable() { public void run() { diplomacy(civ); } });
    }

    static void pickCount(final int civ, final int target) {
        pickCount(civ, target, null);
    }

    /** done 不为空时（从左侧国家栏进来）：派完 / 返回都回到国家栏，不跳到外交部门页。 */
    static void pickCount(final int civ, final int target, final Runnable done) {
        final int room = room(civ, target);
        final List<Integer> counts = new ArrayList<Integer>();
        for (int n : new int[] {1, 2, 3, 5, room}) if (n > 0 && n <= room && !counts.contains(n)) counts.add(n);
        List<String> rows = new ArrayList<String>();
        if (counts.isEmpty()) rows.add(limit(civ) == 0 ? "本国不足 " + REQUIRED + " 个师，不能派志愿军"
                : "已达上限：本国每 20 个师可派 1 个，对方每 7 个省可接收 1 个");
        for (int n : counts) rows.add("派 " + n + " 个师");
        OrderMenu.show("向 " + Dept314.name(target) + " 派遣志愿军", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= counts.size()) return;
                int sent = send(civ, target, counts.get(i));
                FieldTouch.note(sent > 0 ? "已派出 " + sent + " 个师，" + TRANSIT + " 回合后到达" : "没有空闲的师可派");
                if (done != null) done.run();
                else diplomacy(civ);
            }
        }, done != null ? done : new Runnable() { public void run() { pickTarget(civ); } });
    }

    // ------------------------------------------------------------------ v341 派出国负责补充

    /** 本回合 / 上回合派出国为志愿军补充的 {人力, 装备}。 */
    private static java.util.Map<Integer, double[]> supplyNow = new java.util.HashMap<Integer, double[]>();
    private static java.util.Map<Integer, double[]> supplyLast = new java.util.HashMap<Integer, double[]>();

    static double[] lastSupply(int civ) {
        double[] a = supplyLast.get(civ);
        double[] b = supplyNow.get(civ);
        if (a == null) return b;
        if (b == null) return a;
        return new double[] {Math.max(a[0], b[0]), Math.max(a[1], b[1])};
    }

    private static void count(int civ, double men, double gear) {
        double[] a = supplyNow.get(civ);
        if (a == null) supplyNow.put(civ, a = new double[2]);
        a[0] += men;
        a[1] += gear;
    }

    /** 本国在外的志愿军 {师数, 人数}。 */
    static int[] outgoing(int civ) {
        int[] r = new int[2];
        try {
            for (int t : hosts()) {
                if (t == civ || !DivisionRuntime.active(t)) continue;
                for (Object o : DivisionRuntime.state(t).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && d.volunteerFrom340 == civ) {
                        r[0]++;
                        r[1] += Math.max(0, d.men);
                    }
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return r;
    }

    /** 驻在本国的外国志愿军 {师数}。 */
    static int[] incoming(int civ) {
        int[] r = new int[1];
        try {
            if (DivisionRuntime.active(civ)) {
                for (Object o : DivisionRuntime.state(civ).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && d.volunteerFrom340 > 0 && d.volunteerFrom340 != civ) r[0]++;
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return r;
    }

    /** 有本国志愿军驻扎的国家（null = 需要重算）。 */
    private static Set<Integer> hosts;

    static void dirty() {
        hosts = null;
        Vol343.dirty();
    }

    private static Set<Integer> hosts() {
        Set<Integer> h = hosts;
        if (h != null) return h;
        h = new HashSet<Integer>();
        try {
            int size = CFG.game.getCivsSize();
            for (int t = 1; t < size; t++) {
                if (!DivisionRuntime.active(t)) continue;
                for (Object o : DivisionRuntime.state(t).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && d.volunteerFrom340 > 0) {
                        h.add(t);
                        break;
                    }
                }
            }
        } catch (RuntimeException ex) {
            return h;
        }
        hosts = h;
        return h;
    }

    /** ManpowerSupport.deployed 的修正：去掉驻在本国的外国志愿军，加上本国派出的志愿军。 */
    static long deployed(Civilization c, long base) {
        if (c == null) return base;
        try {
            int civ = c.getCivID();
            long v = base;
            if (DivisionRuntime.active(civ)) {
                for (Object o : DivisionRuntime.state(civ).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && d.volunteerFrom340 > 0 && d.volunteerFrom340 != civ) v -= Math.max(0, d.men);
                }
            }
            for (int t : hosts()) {
                if (t == civ || !DivisionRuntime.active(t)) continue;
                for (Object o : DivisionRuntime.state(t).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && d.volunteerFrom340 == civ) v += Math.max(0, d.men);
                }
            }
            return Math.max(0, v);
        } catch (RuntimeException ex) {
            return base;
        }
    }

    /** 取代 DivisionModel.replenish 里对 Equipment.replenish 的调用：志愿军的兵员和装备从派出国扣。 */
    static void replenish(DivisionModel$Division d, DivisionModel$Resources res) {
        int s = d == null ? 0 : d.volunteerFrom340;
        if (s <= 0 || !(res instanceof DivisionRuntime$World)) {
            Equipment.replenish(d, res);
            return;
        }
        int r = ((DivisionRuntime$World) res).c;
        Civilization sc, rc;
        try {
            sc = CFG.game.getCiv(s);
            rc = CFG.game.getCiv(r);
        } catch (RuntimeException ex) {
            sc = null;
            rc = null;
        }
        if (sc == null || rc == null || sc.getNumOfProvinces() <= 0 || rc.civGameData == null) {
            Equipment.replenish(d, res);
            return;
        }
        Save_Civ_GameData rd = rc.civGameData;
        long committed0 = rd.mpCommitted;
        int men0 = d.men;
        IndustryRules$Country rk = Equipment.ensure(r);
        double[] st0 = rk.equipmentStock == null ? null : rk.equipmentStock.clone();
        Equipment.replenish(d, res);
        try {
            // 受援国为这次补兵记的账 = 已投入人力的增量，且不超过这个师实际补上的人数
            long charged = Math.min(rd.mpCommitted - committed0, (long) Math.max(0, d.men - men0));
            if (charged > 0) {
                long take = Math.min(charged, Math.max(0, ManpowerSupport.available(sc)));
                if (take > 0) {
                    ManpowerSupport.change(rc, -take);
                    ManpowerSupport.change(sc, take);
                    count(s, take, 0);
                }
            }
            if (st0 != null && rk.equipmentStock != null) {
                IndustryRules$Country sk = Equipment.ensure(s);
                for (int k = 0; k < Equipment.SUPPLY && k < st0.length && k < rk.equipmentStock.length; k++) {
                    double used = st0[k] - rk.equipmentStock[k];
                    if (used <= 1e-9 || sk.equipmentStock == null || k >= sk.equipmentStock.length) continue;
                    double take;
                    synchronized (sk) {
                        take = Math.min(used, Math.max(0, sk.equipmentStock[k]));
                        sk.equipmentStock[k] -= take;
                    }
                    if (take > 0) {
                        Equipment.add(r, k, take);
                        count(s, 0, take);
                    }
                }
            }
        } catch (RuntimeException ex) {
            // 结算失败时由受援国承担
        }
    }
}
