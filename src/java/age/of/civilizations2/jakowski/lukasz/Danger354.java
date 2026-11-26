package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v354：战线危险提示（参照钢铁雄心4）。每回合下令阶段为玩家算一次：
 *  - 被包围：有我方师所在的省，沿本国 / 盟友 / 有通行权的陆地连不回首都；
 *  - 濒临包围：有我方师的省，接壤的陆地里友方只剩 1 个、交战敌方至少 2 个；
 *  - 弱势战线：我方控制、与交战敌国接壤的省，敌方相邻部队对它的进攻优势 ≥ 1.3（与电脑判断进攻用同一套算法），
 *    只算我方看得见的敌方省份。
 *  结果放进消息栏（红色，点按跳到第一个地点），并在地图上的省份中心画标记：红 = 包围，橙 = 濒临包围 / 弱势。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Danger354 {
    private Danger354() {}

    static final class Spot {
        final int province;
        final int kind; // 0 包围 1 濒临包围 2 弱势
        int divisions;
        double ratio;
        int enemy;

        Spot(int province, int kind) {
            this.province = province;
            this.kind = kind;
        }
    }

    private static Object game;
    private static int civ = -1;
    private static int turn = -1;
    private static List<Spot> spots = new ArrayList<Spot>();
    private static final Map<Integer, Spot> BY_PROVINCE = new HashMap<Integer, Spot>();

    static List<Spot> spots(int who) {
        if (who != civ || game != CFG.game) return new ArrayList<Spot>();
        return spots;
    }

    /** Alert352.collect 调用：每回合（下令阶段）重算一次。 */
    static void refresh(int who) {
        if (game == CFG.game && civ == who && turn == Game_Calendar.TURN_ID) return;
        if (!Alert352.orders()) {
            if (game != CFG.game || civ != who) clear();
            return;
        }
        List<Spot> out = new ArrayList<Spot>();
        try {
            compute(who, out);
        } catch (RuntimeException ex) {
            out.clear();
        }
        game = CFG.game;
        civ = who;
        turn = Game_Calendar.TURN_ID;
        spots = out;
        BY_PROVINCE.clear();
        for (Spot s : out) {
            Spot was = BY_PROVINCE.get(s.province);
            if (was == null || s.kind < was.kind) BY_PROVINCE.put(s.province, s);
        }
    }

    private static void clear() {
        spots = new ArrayList<Spot>();
        BY_PROVINCE.clear();
        civ = -1;
    }

    private static boolean land(Province p) {
        return p != null && !p.getSeaProvince() && p.getWasteland() < 0;
    }

    private static boolean friendly(int me, Province p) {
        if (!land(p)) return false;
        int o = p.getCivID();
        if (o == me) return true;
        return o > 0 && FrontlineRules.safe(me, p.getProvinceID());
    }

    private static boolean enemy(int me, Province p) {
        if (!land(p)) return false;
        int o = p.getCivID();
        return o > 0 && o != me && CFG.game.getCivsAtWar(me, o);
    }

    private static void compute(int me, List<Spot> out) {
        Game g = CFG.game;
        Civilization c = g.getCiv(me);
        if (c == null || !c.isAtWar() || !DivisionRuntime.active(me)) return;
        DivisionModel$State st = DivisionRuntime.state(me);
        if (st == null || st.divisions == null) return;

        // 我方师按省份计数
        Map<Integer, Integer> troops = new LinkedHashMap<Integer, Integer>();
        for (Object o : st.divisions.toArray()) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.men <= 0) continue;
            Integer was = troops.get(d.province);
            troops.put(d.province, was == null ? 1 : was + 1);
        }

        // 1. 包围：从首都沿友方陆地连通
        int cap = c.getCapitalProvinceID();
        Province capital = cap >= 0 ? FrontlineRules.province(cap) : null;
        if (capital != null && capital.getCivID() == me) {
            Set<Integer> reach = new HashSet<Integer>();
            ArrayDeque<Integer> q = new ArrayDeque<Integer>();
            reach.add(cap);
            q.add(cap);
            while (!q.isEmpty()) {
                Province p = FrontlineRules.province(q.removeFirst());
                if (p == null) continue;
                for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                    int nb = p.getNeighboringProvinces(k);
                    if (reach.contains(nb)) continue;
                    if (!friendly(me, FrontlineRules.province(nb))) continue;
                    reach.add(nb);
                    q.add(nb);
                }
            }
            for (Map.Entry<Integer, Integer> e : troops.entrySet()) {
                Province p = FrontlineRules.province(e.getKey());
                if (!land(p) || reach.contains(e.getKey())) continue;
                Spot s = new Spot(e.getKey(), 0);
                s.divisions = e.getValue();
                out.add(s);
            }
        }

        // 2. 濒临包围
        for (Map.Entry<Integer, Integer> e : troops.entrySet()) {
            Province p = FrontlineRules.province(e.getKey());
            if (!land(p)) continue;
            int fr = 0, en = 0;
            for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                Province q = FrontlineRules.province(p.getNeighboringProvinces(k));
                if (friendly(me, q)) fr++;
                else if (enemy(me, q)) en++;
            }
            if (fr <= 1 && en >= 2 && !contains(out, e.getKey())) {
                Spot s = new Spot(e.getKey(), 1);
                s.divisions = e.getValue();
                out.add(s);
            }
        }

        // 3. 弱势战线
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            int id = c.getProvinceID(i);
            Province p = FrontlineRules.province(id);
            if (!land(p) || p.getCivID() != me) continue;
            double worst = 0;
            int who = 0;
            Set<Integer> seen = new HashSet<Integer>();
            for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                int nb = p.getNeighboringProvinces(k);
                Province q = FrontlineRules.province(nb);
                if (!enemy(me, q) || !FrontlineRules.visible(nb)) continue;
                int e = q.getCivID();
                if (!seen.add(e) || !DivisionRuntime.active(e)) continue;
                double r;
                try {
                    r = DivisionAi.sectorRating(e, p);
                } catch (RuntimeException ex) {
                    r = 0;
                }
                if (r > worst) {
                    worst = r;
                    who = e;
                }
            }
            if (worst >= 1.3 && !contains(out, id)) {
                Spot s = new Spot(id, 2);
                Integer n = troops.get(id);
                s.divisions = n == null ? 0 : n;
                s.ratio = worst;
                s.enemy = who;
                out.add(s);
            }
        }
    }

    private static boolean contains(List<Spot> list, int prov) {
        for (Spot s : list) if (s.province == prov) return true;
        return false;
    }

    static String name(int prov) {
        try {
            return CFG.game.getProvince(prov).getName();
        } catch (RuntimeException ex) {
            return "#" + prov;
        }
    }

    static void focus(int prov) {
        try {
            CFG.game.setActiveProvinceID(prov);
            CFG.map.getMapCoordinates().centerToProvinceID(prov);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    // ------------------------------------------------------------------ 地图标记

    private static final Color RED = new Color(0.92f, 0.20f, 0.18f, 0.95f);
    private static final Color ORANGE = new Color(0.98f, 0.60f, 0.12f, 0.95f);
    private static final Color CORE = new Color(1f, 1f, 1f, 0.95f);

    /** FieldTouch.draw 调用（地图坐标已按当前缩放换算）。 */
    static void draw(SpriteBatch b) {
        if (BY_PROVINCE.isEmpty() || game != CFG.game || civ != FrontRoster.country()) return;
        if (OccMap340.active() || ResourceMap.active() || Stance354.active()) return;
        Color keep = b.getColor();
        float r = keep.r, gg = keep.g, bb = keep.b, a = keep.a;
        try {
            float scale = CFG.map.getMapScale().getCurrentScale();
            int rad = Math.max(4, Math.round(CFG.PADDING * 1.2f));
            boolean blink = (System.currentTimeMillis() / 600) % 2 == 0;
            for (Spot s : BY_PROVINCE.values()) {
                Province p = FrontlineRules.province(s.province);
                if (p == null) continue;
                int x = SeaMap.x(p, scale);
                int y = SeaMap.y(p, scale) - rad * 3;
                Color col = s.kind == 0 ? RED : ORANGE;
                FrontlineRules.circle(b, x, y, rad + (blink && s.kind == 0 ? 1 : 0), col);
                FrontlineRules.circle(b, x, y, Math.max(1, rad / 3), CORE);
            }
        } catch (RuntimeException ex) {
            // 忽略
        } finally {
            b.setColor(r, gg, bb, a);
        }
    }

    // ------------------------------------------------------------------ 进攻预测（v354 第二项）

    /**
     * FieldTouch.command 里“向此省调动 X / Y 师”这一行：目标是交战敌方省份时，在下面加一行预测。
     * 只用已经和目标接壤（或在目标省内）的选中师；看不见的省份只提示敌情不明。
     */
    static String predict(String label, int target) {
        try {
            int me = Vol343.fieldCiv();
            Province t = FrontlineRules.province(target);
            if (me <= 0 || !enemy(me, t)) return label;
            if (!FrontlineRules.visible(target)) return label + "\n预测：敌情不明，无法估算";
            DivisionModel$State st = DivisionRuntime.state(me);
            if (st == null) return label;
            List forces = new ArrayList();
            for (Object o : FieldTouch.units.toArray()) {
                if (!(o instanceof Long)) continue;
                DivisionModel$Division d = DivisionModel.find(st, ((Long) o).longValue());
                if (d == null || d.men <= 0) continue;
                if (d.province != target && !adjacent(d.province, target)) continue;
                forces.add(new DivisionCombat$Force(me, d));
            }
            if (forces.isEmpty()) return label + "\n预测：所选师还没有和该省接壤，到达后再估算";
            List defenders = new ArrayList();
            DivisionCombat.collectDefenders(defenders, me, target);
            if (defenders.isEmpty()) return label + "\n预测：该省没有守军，可以直接占领";
            int width = CombatWidth.battleWidth(forces, target);
            List front = CombatWidth.defendingFront(defenders, target, width);
            long ac = Math.max(1L, DivisionCombat.count(forces));
            long dc = Math.max(1L, DivisionCombat.count(front));
            double as = DivisionCombat.strength(forces, true, target) / ac;
            double ds = DivisionCombat.strength(front, false, target) / dc;
            DivisionCombat$CombatEstimate est = DivisionCombat.widthEstimate(forces, front, target, as, ds);
            double ratio = DivisionAi.organizationRatio(me, forces, target);
            String verdict = ratio >= 1.5 ? "优势明显" : ratio >= 1.1 ? "略占优势" : ratio >= 0.9 ? "势均力敌" : ratio >= 0.6 ? "处于劣势" : "明显劣势";
            return label + "\n预测：" + verdict + "（" + String.format(java.util.Locale.ROOT, "%.2f", ratio) + "）· 我方 " + forces.size()
                    + " 师 对 守军 " + defenders.size() + " 师 · 宽度 " + Math.round(CombatWidth.total(forces)) + " / " + width
                    + "\n每回合预计伤亡：我方约 " + est.aLoss + " 人，敌方约 " + est.dLoss + " 人";
        } catch (RuntimeException ex) {
            return label;
        }
    }

    private static boolean adjacent(int a, int b) {
        Province p = FrontlineRules.province(a);
        if (p == null) return false;
        for (int k = 0; k < p.getNeighboringProvincesSize(); k++) if (p.getNeighboringProvinces(k) == b) return true;
        return false;
    }
}
