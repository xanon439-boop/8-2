package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** v375：集团军群、元帅、将领名册的菜单（沿用游戏的 OrderMenu 列表样式）。 */
final class Command375Ui {
    private Command375Ui() {}

    private static int civ() {
        try {
            return FrontRoster.country();
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    private static DivisionModel$State st(int civ) {
        try {
            return DivisionRuntime.active(civ) ? DivisionRuntime.state(civ) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static Generals$General slotGeneral(long slot) {
        Generals$General assigned = ArmyDesk.general(slot);
        return assigned == null ? null : Gen378.general(ArmyDesk.c, assigned.id);
    }

    private static void menu(final String title, final List<String> labels, final List<Runnable> acts, final Runnable back) {
        OrderMenu.show(title, labels, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i >= 0 && i < acts.size() && acts.get(i) == null) {
                    menu(title, labels, acts, back); // 说明行：点了不关闭
                    return;
                }
                if (i >= 0 && i < acts.size() && acts.get(i) != null) {
                    try {
                        acts.get(i).run();
                    } catch (RuntimeException ex) {
                        FieldTouch.note("操作失败：" + ex.getClass().getSimpleName());
                    }
                }
            }
        }, back);
    }

    // ------------------------------------------------------------------ 集团军群一览

    static void groups() {
        final int civ = civ();
        final DivisionModel$State st = st(civ);
        final Command375.State s = Command375.state(civ);
        if (st == null || s == null) {
            FieldTouch.note("陆军正在加载，请稍后再试");
            return;
        }
        Command375.inject();
        List<String> labels = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        for (final Command375.Group g : new ArrayList<Command375.Group>(s.groups)) {
            if (g == null) continue;
            int divs = 0;
            for (Long a : listedArmies(st, g)) divs += Command375.armyDivisions(st, a);
            int armies = CommandStrength376a.liveArmies(st, g);
            String m = Command375.generalName(g.marshal);
            int lim = Command375.groupLimit(g);
            labels.add(g.name + "\n元帅 " + (m.isEmpty() ? "空缺" : m) + " · " + armies + "/" + lim + " 个集团军 · " + divs + " 个师"
                    + (armies > lim ? " · 超编" : ""));
            acts.add(new Runnable() {
                public void run() {
                    group(g.id);
                }
            });
        }
        labels.add("+ 新建集团军群");
        acts.add(new Runnable() {
            public void run() {
                Command375.Group g = new Command375.Group();
                synchronized (s) {
                    g.id = s.next++;
                    g.name = "第 " + ordinal(s) + " 集团军群";
                    s.groups.add(g);
                }
                group(g.id);
            }
        });
        labels.add("将领名册 ›");
        acts.add(new Runnable() {
            public void run() {
                roster(0);
            }
        });
        String title = "集团军群 · 每个最多 " + Command375.GROUP_LIMIT + " 个集团军，集团军满编 " + Command375.ARMY_LIMIT + " 个师";
        menu(title, labels, acts, null);
    }

    private static int ordinal(Command375.State s) {
        int n = 1;
        for (;;) {
            boolean used = false;
            for (Command375.Group g : s.groups) if (g.name != null && g.name.equals("第 " + n + " 集团军群")) used = true;
            if (!used) return n;
            n++;
        }
    }

    private static Command375.Group find(Command375.State s, long id) {
        if (s == null) return null;
        for (Command375.Group g : s.groups) if (g != null && g.id == id) return g;
        return null;
    }

    // 兼容旧档中残留或重复的集团军编号，只在真正解散时修改存档数据。
    private static List<Long> listedArmies(DivisionModel$State st, Command375.Group g) {
        LinkedHashSet<Long> live = new LinkedHashSet<Long>();
        if (g.armies != null && st.armySlots != null) {
            for (Long slot : g.armies)
                if (slot != null && st.armySlots.containsKey(slot)) live.add(slot);
        }
        return new ArrayList<Long>(live);
    }

    static void removeArmy(DivisionModel$State st, long slot) {
        if (st == null || !(st.command375 instanceof Command375.State)) return;
        Command375.State s = (Command375.State) st.command375;
        synchronized (s) {
            if (s.groups == null) return;
            for (Command375.Group g : s.groups)
                if (g != null && g.armies != null) g.armies.removeAll(Collections.singleton(slot));
        }
    }

    static boolean actingMarshal(int civ, String id) {
        DivisionModel$State st = st(civ);
        if (st == null || !(st.command375 instanceof Command375.State) || id == null || id.isEmpty()) return false;
        Command375.State s = (Command375.State) st.command375;
        return s.groups != null && Command375.groupOfMarshal(s, id) != null;
    }

    // ------------------------------------------------------------------ 单个集团军群

    static void group(final long id) {
        final int civ = civ();
        final DivisionModel$State st = st(civ);
        final Command375.State s = Command375.state(civ);
        final Command375.Group g = find(s, id);
        if (st == null || g == null) {
            groups();
            return;
        }
        List<String> labels = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        Command375.Cmd m = Gen378.command(civ, g.marshal);
        String mn = Command375.generalName(g.marshal);
        labels.add("任命元帅 ›\n" + (mn.isEmpty() ? "元帅空缺 · 群内各师没有元帅加成" : mn + (m == null ? "" : " · " + Command375.skills(m))));
        acts.add(new Runnable() {
            public void run() {
                pickMarshal(id);
            }
        });
        for (final Long a : listedArmies(st, g)) {
            Object gid = st.armySlots.get(a);
            String gen = Command375.generalName(gid instanceof String ? (String) gid : null);
            int n = Command375.armyDivisions(st, a);
            labels.add(Command375.armyName(st, a) + " · 移出 ›\n将领 " + (gen.isEmpty() ? "空缺" : gen) + " · " + n + "/" + Command375.ARMY_LIMIT + " 个师" + (n > Command375.ARMY_LIMIT ? " · 超编" : ""));
            acts.add(new Runnable() {
                public void run() {
                    synchronized (s) {
                        g.armies.removeAll(Collections.singleton(a));
                    }
                    FieldTouch.note("已移出 " + Command375.armyName(st, a));
                    group(id);
                }
            });
        }
        labels.add("+ 编入集团军");
        acts.add(new Runnable() {
            public void run() {
                pickArmy(id);
            }
        });
        labels.add("解散集团军群");
        acts.add(new Runnable() {
            public void run() {
                synchronized (s) {
                    s.groups.remove(g);
                }
                FieldTouch.note("已解散 " + g.name + "，集团军保留");
                groups();
            }
        });
        menu(g.name + " · " + CommandStrength376a.liveArmies(st, g) + "/" + Command375.groupLimit(g) + " 个集团军", labels, acts, new Runnable() {
            public void run() {
                groups();
            }
        });
    }

    private static void pickMarshal(final long id) {
        final int civ = civ();
        final DivisionModel$State st = st(civ);
        final Command375.State s = Command375.state(civ);
        final Command375.Group g = find(s, id);
        if (g == null) return;
        List<String> labels = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        for (final Command375.Cmd m : Command375.sorted(Command375.roster(civ, 'F'))) {
            Command375.Group other = Command375.groupOfMarshal(s, m.id);
            String post = other == null ? "" : other == g ? " · 现任" : " · 现统领 " + other.name;
            String army = armyOf(st, m.id);
            if (!army.isEmpty()) post += " · 正指挥 " + army;
            labels.add(m.name + post + "\n" + Command375.skills(m) + (m.traitText.isEmpty() ? "" : " · " + m.traitText));
            acts.add(new Runnable() {
                public void run() {
                    String post = armyOf(st, m.id);
                    if (!post.isEmpty()) {
                        FieldTouch.note(m.name + " 正指挥" + post + "，请先卸任");
                        pickMarshal(id);
                        return;
                    }
                    synchronized (s) {
                        Command375.Group other = Command375.groupOfMarshal(s, m.id);
                        if (other != null && other != g) other.marshal = null;
                        g.marshal = m.id;
                    }
                    FieldTouch.note(m.name + " 出任 " + g.name + " 元帅");
                    group(id);
                }
            });
        }
        if (labels.isEmpty()) {
            labels.add("本国没有元帅\nKR 开局名单里这个国家没有元帅级将领");
            acts.add(null);
        }
        if (g.marshal != null) {
            labels.add("卸任元帅");
            acts.add(new Runnable() {
                public void run() {
                    synchronized (s) {
                        g.marshal = null;
                    }
                    group(id);
                }
            });
        }
        menu("任命元帅 · " + g.name, labels, acts, new Runnable() {
            public void run() {
                group(id);
            }
        });
    }

    private static String armyOf(DivisionModel$State st, String gid) {
        if (st == null || gid == null || gid.isEmpty()) return "";
        if (st.armySlots != null) {
            for (Object k : st.armySlots.keySet())
                if (k instanceof Long && gid.equals(st.armySlots.get(k))) return Command375.armyName(st, (Long) k);
        }
        if (st.battlePlans != null) {
            for (Object o : st.battlePlans)
                if (o instanceof BattlePlans$Plan && gid.equals(((BattlePlans$Plan) o).generalId)) return "战线计划";
        }
        return "";
    }

    private static void pickArmy(final long id) {
        final int civ = civ();
        final DivisionModel$State st = st(civ);
        final Command375.State s = Command375.state(civ);
        final Command375.Group g = find(s, id);
        if (g == null || st == null) return;
        List<String> labels = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        for (final Long a : Command375.armies(st)) {
            if (g.armies.contains(a)) continue;
            Command375.Group other = Command375.groupOfArmy(s, a);
            Object gid = st.armySlots.get(a);
            String gen = Command375.generalName(gid instanceof String ? (String) gid : null);
            labels.add(Command375.armyName(st, a) + (other == null ? "" : " · 现属 " + other.name) + "\n将领 " + (gen.isEmpty() ? "空缺" : gen) + " · " + Command375.armyDivisions(st, a) + " 个师");
            acts.add(new Runnable() {
                public void run() {
                    if (st.armySlots == null || !st.armySlots.containsKey(a) || g.armies.contains(a)) {
                        pickArmy(id);
                        return;
                    }
                    synchronized (s) {
                        Command375.Group other = Command375.groupOfArmy(s, a);
                        if (other != null) other.armies.removeAll(Collections.singleton(a));
                        g.armies.add(a);
                    }
                    if (CommandStrength376a.liveArmies(st, g) > Command375.groupLimit(g))
                        FieldTouch.note("超过 " + Command375.groupLimit(g) + " 个集团军，元帅加成会按比例下降");
                    pickArmy(id);
                }
            });
        }
        if (labels.isEmpty()) {
            labels.add("没有可编入的集团军\n先在集团军卡片里点“+ 新集团军”组建");
            acts.add(null);
        }
        labels.add("完成");
        acts.add(new Runnable() {
            public void run() {
                group(id);
            }
        });
        menu("编入集团军 · " + g.name + " · " + CommandStrength376a.liveArmies(st, g) + "/" + Command375.groupLimit(g), labels, acts, new Runnable() {
            public void run() {
                group(id);
            }
        });
    }

    // ------------------------------------------------------------------ 将领名册

    static void roster(final int filter) {
        final int civ = civ();
        final DivisionModel$State st = st(civ);
        final Command375.State s = Command375.state(civ);
        Command375.inject();
        char type = filter == 1 ? 'F' : filter == 2 ? 'G' : filter == 3 ? 'A' : 0;
        List<Command375.Cmd> all = Command375.sorted(Command375.roster(civ, type));
        List<String> labels = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        final String[] tabs = {"全部", "元帅", "将领", "海军将领"};
        StringBuilder tb = new StringBuilder();
        for (int i = 0; i < tabs.length; i++) {
            if (i > 0) tb.append(" · ");
            tb.append(i == filter ? "【" + tabs[i] + "】" : tabs[i]);
        }
        labels.add("筛选：" + tb + " ›");
        acts.add(new Runnable() {
            public void run() {
                roster((filter + 1) % tabs.length);
            }
        });
        for (final Command375.Cmd m : all) {
            String post = "待命";
            Command375.Group g = Command375.groupOfMarshal(s, m.id);
            if (g != null) post = "统领 " + g.name;
            String army = armyOf(st, m.id);
            if (!army.isEmpty()) post = (g == null ? "" : post + " · ") + "指挥 " + army;
            labels.add(m.name + " · " + Command375.typeName(m) + " · " + post + "\n" + Command375.skills(m) + (m.traitText.isEmpty() ? "" : " · " + m.traitText));
            acts.add(new Runnable() {
                public void run() {
                    detail(m.id, filter);
                }
            });
        }
        if (all.isEmpty()) {
            labels.add("没有 KR 将领名单\n剧本文件夹里缺少 _COMMANDERS.json，或本国在 KR 开局没有在任将领");
            acts.add(null);
        }
        menu("将领名册 · " + all.size() + " 人", labels, acts, null);
    }

    private static void detail(String id, final int filter) {
        int civ = civ();
        Command375.Cmd m = Gen378.command(civ, id);
        if (m == null || !Command375.mine(m, civ)) {
            roster(filter);
            return;
        }
        List<String> labels = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        Generals$General g = Gen378.general(civ, id);
        labels.add(Command375.typeName(m) + " · " + Command375.skills(m));
        acts.add(null);
        if (g != null) {
            labels.add("实际加成\n进攻 " + pct(g.attack) + " · 防御 " + pct(g.defense) + " · 登陆准备速度 " + pct(g.planningSpeed) + " · 行军军需 " + pct(g.supplyUse));
            acts.add(null);
        }
        for (String t : m.traits) {
            String[] v = Command375.TRAITS.get(t);
            if (v == null) continue;
            StringBuilder sb = new StringBuilder();
            add(sb, "进攻", v[1]);
            add(sb, "防御", v[2]);
            add(sb, "登陆准备", v[3]);
            add(sb, "军需", v[4]);
            if (m.type == 'F' && "expert_delegator".equals(t)) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append("集团军群指挥上限 +2");
            }
            labels.add("特质 · " + v[0] + (sb.length() == 0 ? "\n不影响战斗数值" : "\n" + sb));
            acts.add(null);
        }
        if (m.type == 'F') {
            labels.add("元帅的进攻、防御、后勤以一半效果作用于所统领集团军群的全部师");
            acts.add(null);
        } else if (m.type == 'G') {
            labels.add("在集团军卡片里给集团军任命将领；满编 " + Command375.ARMY_LIMIT + " 个师，超编会削减加成");
            acts.add(null);
        } else {
            labels.add("海军将领在下一版海军系统中启用");
            acts.add(null);
        }
        labels.add("返回名册");
        acts.add(new Runnable() {
            public void run() {
                roster(filter);
            }
        });
        menu(m.name, labels, acts, new Runnable() {
            public void run() {
                roster(filter);
            }
        });
    }

    private static void add(StringBuilder sb, String k, String v) {
        double d;
        try {
            d = Double.parseDouble(v);
        } catch (RuntimeException ex) {
            return;
        }
        if (Math.abs(d) < 0.0005) return;
        if (sb.length() > 0) sb.append(" · ");
        sb.append(k).append(' ').append(pct(d));
    }

    static String pct(double d) {
        long r = Math.round(d * 1000);
        String s = (r / 10.0) + "%";
        if (s.endsWith(".0%")) s = s.substring(0, s.length() - 3) + "%";
        return (d > 0 ? "+" : "") + s;
    }
}
