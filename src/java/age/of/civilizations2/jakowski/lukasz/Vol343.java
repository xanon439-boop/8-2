package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * v343：派遣国在地图上直接指挥志愿军（钢铁雄心4）。
 *
 *  志愿军仍挂在受援国名下（这样才能合法参加受援国的战争），但：
 *  - “志愿军指挥模式”：地图上的选兵 / 下令系统（FieldTouch）临时以受援国身份工作，
 *    而选择集合只接受“本国派出、由本国指挥”的志愿师；所以只能选、只能指挥自己的志愿军。
 *    调动、进攻走游戏原来的 FieldTouch.march → LandMarch.issue，命令记在受援国名下按它的战争关系执行。
 *  - 模式里点省份弹出精简指令菜单（调动 / 进攻、清除选择、结束指挥），
 *    不提供建军团、装备生产、战线、补给中心、海军等会动到受援国其他东西的操作；画战线也禁用。
 *  - 由派遣国指挥的志愿师：受援国电脑调兵时看不到它们（BattlePlans.ai 前后临时移出），
 *    受援国玩家也选不中它们。可在外交页改成“交给受援国指挥”。
 *  - 入口：右侧“大纲”下方的“志愿军”标签；外交页 → 志愿军；模式中屏幕顶部有横条，点一下结束。
 *  - v343c：派出 / 召回有 3 回合在途期（不能指挥、电脑也不动），到达时组织度为 0；电脑改编看不到任何志愿师。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Vol343 {
    private Vol343() {}

    /** 正在指挥哪个受援国境内的志愿军（0 = 未在模式中）。 */
    static int host;
    private static int owner;

    private static final Color BAR = new Color(0.55f, 0.38f, 0.10f, 0.95f);
    private static final Color CHIP = new Color(0.30f, 0.24f, 0.10f, 0.95f);
    private static int bx, by, bw, bh, cx, cy, cw, ch;
    private static boolean barShown, chipShown;

    // ------------------------------------------------------------------ 判定

    static boolean commanded(DivisionModel$Division d) {
        return d != null && d.volunteerFrom340 > 0 && d.volunteerSelf343;
    }

    private static java.util.Map<Long, Integer> countCache = new java.util.HashMap<Long, Integer>();
    private static int countTurn = Integer.MIN_VALUE;

    /** host 境内由 civ 指挥的志愿师数量（每回合缓存，派出/召回/换手时清空）。 */
    static int count(int civ, int host) {
        if (countTurn != Game_Calendar.TURN_ID) {
            countCache.clear();
            countTurn = Game_Calendar.TURN_ID;
        }
        Long key = Long.valueOf(((long) civ << 32) | (host & 0xffffffffL));
        Integer c = countCache.get(key);
        if (c != null) return c.intValue();
        int n = count0(civ, host);
        countCache.put(key, n);
        return n;
    }

    private static int count0(int civ, int host) {
        int n = 0;
        try {
            if (civ <= 0 || host <= 0 || !DivisionRuntime.active(host)) return 0;
            for (Object o : DivisionRuntime.state(host).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (commanded(d) && d.volunteerFrom340 == civ && d.men > 0) n++;
            }
        } catch (RuntimeException ex) {
            return 0;
        }
        return n;
    }

    /** 本国可以指挥志愿军的受援国列表。 */
    static List<Integer> hosts(int civ) {
        List<Integer> out = new ArrayList<Integer>();
        try {
            for (int t = 1; t < CFG.game.getCivsSize(); t++) {
                if (t != civ && count(civ, t) > 0) out.add(t);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return out;
    }

    private static int anyTurn = Integer.MIN_VALUE, anyCiv = -1;
    private static boolean any;

    /** 本国有没有可指挥的志愿军（每回合缓存，派出/召回/换手时清空）。 */
    static boolean hasAny(int me) {
        if (anyTurn != Game_Calendar.TURN_ID || anyCiv != me) {
            any = !hosts(me).isEmpty();
            anyTurn = Game_Calendar.TURN_ID;
            anyCiv = me;
        }
        return any;
    }

    static boolean active() {
        if (host <= 0) return false;
        int me = FrontRoster.country();
        if (me <= 0) return false; // 回合结算中：暂时按本国处理，模式保留到下次输入
        if (me != owner || count(me, host) <= 0) {
            host = 0;
            return false;
        }
        return true;
    }

    /** FieldTouch 里取代 FrontRoster.country()：指挥模式中返回受援国。 */
    static int fieldCiv() {
        return active() ? host : FrontRoster.country();
    }

    static void enter(int h) {
        int me = FrontRoster.country();
        if (me <= 0 || count(me, h) <= 0) {
            FieldTouch.note("在该国没有由本国指挥的志愿军");
            return;
        }
        try {
            ArmyDesk.clearMode();
            ArmyDesk.cancelTouch();
            FrontStatus.move = null; // 未完成的“战线调动返回”会在模式里打开本国军团面板
        } catch (RuntimeException ex) {
            // 忽略
        }
        owner = me;
        host = h;
        try {
            FieldTouch.clear();
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            for (Object o : DivisionRuntime.state(h).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (commanded(d) && d.volunteerFrom340 == me) {
                    CFG.map.getMapCoordinates().centerToProvinceID(d.province);
                    break;
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        FieldTouch.note("志愿军指挥：只能选中本国志愿军 · 点顶部横条结束");
    }

    static void exit() {
        host = 0;
        seen = null;
        try {
            FieldTouch.clear();
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    // ------------------------------------------------------------------ 选择过滤

    private static DivisionModel$Division find(int civ, Object id) {
        if (!(id instanceof Long) || civ <= 0) return null;
        try {
            if (!DivisionRuntime.active(civ)) return null;
            long v = ((Long) id).longValue();
            for (Object o : DivisionRuntime.state(civ).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.id == v) return d;
            }
        } catch (RuntimeException ex) {
            return null;
        }
        return null;
    }

    /** 选兵集合能否加入这个编号。 */
    static boolean allowed(Object id) {
        int civ = FieldTouch.civ;
        DivisionModel$Division d = find(civ, id);
        if (d == null) return !active(); // 指挥模式下只接受找得到的本国志愿师
        if (d.volunteerTransit343 > 0) return false; // 在途：谁也不能指挥
        if (active()) return commanded(d) && d.volunteerFrom340 == owner;
        // 平时：别国指挥的志愿师不能被受援国选中
        return !(commanded(d) && d.volunteerFrom340 != civ);
    }

    /** FieldTouch.units / ArmyDesk.picks 用的集合。 */
    static final class Units extends LinkedHashSet {
        private static final long serialVersionUID = 1L;

        public boolean add(Object o) {
            try {
                if (!allowed(o)) return false;
            } catch (RuntimeException ex) {
                // 判断失败时照常加入
            }
            return super.add(o);
        }
    }

    /** FieldTouch.fleets：指挥模式中不能选受援国的舰队。 */
    static final class Fleets extends LinkedHashSet {
        private static final long serialVersionUID = 1L;

        public boolean add(Object o) {
            if (active()) return false;
            return super.add(o);
        }
    }

    // ------------------------------------------------------------------ 指令菜单

    /** FieldTouch.command 开头：指挥模式中换成精简菜单，返回 true 表示已处理。 */
    static boolean command() {
        if (!active()) return false;
        final int prov = FieldTouch.point();
        if (prov < 0) return true;
        final int n = FieldTouch.units.size();
        List<String> rows = new ArrayList<String>();
        final List<Runnable> acts = new ArrayList<Runnable>();
        String name;
        try {
            name = CFG.game.getProvince(prov).getName();
        } catch (RuntimeException ex) {
            name = "此省";
        }
        if (n > 0) {
            rows.add(Hi341.key("向 " + name + " 调动 / 进攻 · 已选 " + n + " 个志愿师"));
            acts.add(new Runnable() {
                public void run() {
                    FieldTouch.march(prov);
                }
            });
            rows.add("清除选择");
            acts.add(new Runnable() { public void run() { FieldTouch.deselect(); } });
        } else {
            rows.add("先点志愿军所在的省份选中他们（只能选本国志愿师）");
            acts.add(null);
        }
        rows.add(Hi341.warn("结束志愿军指挥"));
        acts.add(new Runnable() { public void run() { exit(); } });
        OrderMenu.show("志愿军指挥 · 在 " + Dept314.name(host), rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i >= 0 && i < acts.size() && acts.get(i) != null) acts.get(i).run();
            }
        }, null);
        return true;
    }

    // ------------------------------------------------------------------ 受援国电脑不动它们

    /** 取代 ArmyAutomation.landingTurn：电脑登陆计划也看不到由派遣国指挥的志愿师。 */
    static void landing(int civ, int arg) {
        run(civ, 1, arg);
    }

    /** 取代 BattlePlans.ai：电脑调兵期间把“由派遣国指挥”的志愿师和只含它们的命令临时移出。 */
    static void ai(int civ) {
        run(civ, 0, 0);
    }

    /** 取代 Ai318.refit：电脑改编时看不到任何志愿师（不能用受援国的装备改编别国的兵）。 */
    static int refit(int civ) {
        return run(civ, 2, 0);
    }

    /** 电脑看不到的师：由派遣国指挥的、在途的；改编时所有志愿师都看不到。 */
    private static boolean hideFromAi(DivisionModel$Division d, int civ, int kind) {
        if (d == null) return false;
        if (d.volunteerTransit343 > 0) return true;
        if (d.volunteerFrom340 <= 0 || d.volunteerFrom340 == civ) return false;
        return kind == 2 || d.volunteerSelf343;
    }

    private static int call(int kind, int civ, int arg) {
        if (kind == 0) {
            BattlePlans.ai0(civ);
            return 0;
        }
        if (kind == 1) {
            ArmyAutomation.landingTurn0(civ, arg);
            return 0;
        }
        return Ai318.refit0(civ);
    }

    /** 本国自己的已部署人数（不含驻在本国的外国志愿军）：用于招兵判断和电脑囤装备。 */
    static long deployedOwn(DivisionModel$State st) {
        long n = DivisionModel.deployed(st);
        try {
            if (st != null && st.divisions != null) {
                for (Object o : st.divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d != null && d.volunteerFrom340 > 0) n -= Math.max(0, d.men);
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return Math.max(0, n);
    }

    private static int run(int civ, int kind, int arg) {
        List hidden = new ArrayList();
        List hiddenOrders = new ArrayList();
        DivisionModel$State st = null;
        try {
            if (civ > 0 && DivisionRuntime.active(civ)) {
                st = DivisionRuntime.state(civ);
                Set<Long> ids = new HashSet<Long>();
                for (Object o : st.divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (hideFromAi(d, civ, kind)) {
                        hidden.add(d);
                        ids.add(Long.valueOf(d.id));
                    }
                }
                if (!hidden.isEmpty()) {
                    st.divisions.removeAll(hidden);
                    if (st.orders != null) {
                        for (Object o : st.orders) {
                            DivisionModel$Order od = (DivisionModel$Order) o;
                            if (od == null || od.divisions == null || od.divisions.isEmpty()) continue;
                            boolean all = true;
                            for (Object id : od.divisions) {
                                if (!ids.contains(id)) {
                                    all = false;
                                    break;
                                }
                            }
                            if (all) hiddenOrders.add(od);
                        }
                        st.orders.removeAll(hiddenOrders);
                    }
                }
            }
        } catch (RuntimeException ex) {
            // 移出失败：照常运行
        }
        int result = 0;
        try {
            result = call(kind, civ, arg);
        } finally {
            if (st != null) {
                try {
                    for (Object d : hidden) if (!st.divisions.contains(d)) st.divisions.add(d);
                    if (!hiddenOrders.isEmpty()) {
                        st.ensureLists();
                        for (Object od : hiddenOrders) if (!st.orders.contains(od)) st.orders.add(od);
                    }
                    if (!hidden.isEmpty()) {
                        // 电脑期间若重算过地图投影，志愿师会从省份兵力里消失：放回后再投影一次
                        DivisionIndex280.identitiesChanged();
                        DivisionRuntime.project(civ);
                    }
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ 战争迷雾：看得见自己的志愿军

    private static Set<Integer> seen;
    private static int seenTurn = Integer.MIN_VALUE, seenCiv = -1;

    static void dirty() {
        seen = null;
        countCache.clear();
        anyTurn = Integer.MIN_VALUE;
    }

    /** 本国志愿军所在省份及相邻省份，对本国可见。 */
    static boolean sees(int province) {
        int me = FrontRoster.country();
        if (me <= 0) return false;
        Set<Integer> s = seen;
        if (s == null || seenTurn != Game_Calendar.TURN_ID || seenCiv != me) {
            s = new HashSet<Integer>();
            try {
                Set<Integer> hostsSet = new HashSet<Integer>();
                for (int t = 1; t < CFG.game.getCivsSize(); t++) {
                    if (t == me || !DivisionRuntime.active(t)) continue;
                    for (Object o : DivisionRuntime.state(t).divisions) {
                        DivisionModel$Division d = (DivisionModel$Division) o;
                        if (d == null || d.volunteerFrom340 != me || d.men <= 0) continue;
                        s.add(d.province);
                        Province p = CFG.game.getProvince(d.province);
                        if (p == null) continue;
                        for (int k = 0; k < p.getNeighboringProvincesSize(); k++) s.add(p.getNeighboringProvinces(k));
                    }
                }
            } catch (RuntimeException ex) {
                // 忽略
            }
            seen = s;
            seenTurn = Game_Calendar.TURN_ID;
            seenCiv = me;
        }
        return s.contains(province);
    }

    // ------------------------------------------------------------------ 屏幕上的入口

    static void draw(SpriteBatch b, int ox, int oy, int ow, int oh) {
        barShown = false;
        chipShown = false;
        try {
            int me = FrontRoster.country();
            if (me <= 0) return;
            int pad = Math.max(4, CFG.PADDING);
            if (active()) {
                String s = "志愿军指挥：在 " + Dept314.name(host) + " · " + count(me, host) + " 个师 · 点此结束";
                bw = CFG.frontTextWidth(s) + pad * 4;
                bh = Math.max(CFG.BUTTON_HEIGHT * 3 / 4, CFG.TEXT_HEIGHT + pad * 2);
                bx = (CFG.GAME_WIDTH - bw) / 2;
                by = CFG.BUTTON_HEIGHT * 2 + pad * 3; // 让开顶部资源栏
                CommandHud326.tab(b, bx, by, bw, bh, BAR, s);
                barShown = true;
            }
            if (hasAny(me)) {
                String s = active() ? "本国" : "志愿军";
                cw = Math.max(ow, CFG.frontTextWidth(s) + pad * 3);
                ch = oh;
                cx = ox + ow - cw;
                cy = oy + oh + pad;
                CommandHud326.tab(b, cx, cy, cw, ch, CHIP, s);
                chipShown = true;
            }
        } catch (RuntimeException ex) {
            barShown = false;
            chipShown = false;
        }
    }

    static boolean press(int px, int py) {
        if (barShown && px >= bx && px <= bx + bw && py >= by && py <= by + bh) {
            exit();
            return true;
        }
        if (chipShown && px >= cx && px <= cx + cw && py >= cy && py <= cy + ch) {
            if (active()) {
                exit();
                return true;
            }
            pick();
            return true;
        }
        return false;
    }

    static void pick() {
        final int me = FrontRoster.country();
        final List<Integer> list = hosts(me);
        if (list.isEmpty()) return;
        if (list.size() == 1) {
            enter(list.get(0));
            return;
        }
        List<String> rows = new ArrayList<String>();
        for (int t : list) rows.add(Hi341.key("指挥在 " + Dept314.name(t) + " 的志愿军 · " + count(me, t) + " 个师 ›"));
        OrderMenu.show("志愿军指挥", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i >= 0 && i < list.size()) enter(list.get(i));
            }
        }, null);
    }
}
