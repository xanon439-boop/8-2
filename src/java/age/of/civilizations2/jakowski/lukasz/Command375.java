package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * v375：按 HOI4（KR）重做陆军指挥体系。
 *
 *  · 将领名单：剧本文件夹里的 <剧本>_COMMANDERS.json（从 KR 导出），每国开局就已在任的元帅、将领、海军将领，
 *    带技能等级、进攻、防御、计划、后勤四项能力和 KR 特质。导入后进入原有将领名单（id 以 kr_ 开头，免费任用）。
 *    能力换算：进攻每级 +5% 进攻，防御每级 +5% 防御，计划每级 +7.5% 计划速度，后勤每级 −5% 行军军需。
 *  · 集团军：沿用原有集团军（一名将领），满编 24 个师（HOI4），超编按原规则削减将领加成并惩罚战力。
 *  · 集团军群：新增一层，由元帅统领最多 5 个集团军（“授权专家”特质 +2）。元帅的进攻、防御加成以一半效果
 *    叠加到群内所有师，行军军需同理；超过上限时元帅加成按比例下降。AI 国家默认由本国技能最高的元帅统领全军。
 *  · 不在战线计划里的师，也按所属集团军的将领吃加成（HOI4 里加成跟着集团军走）。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Command375 {
    private Command375() {}

    /** 存在 DivisionModel$State.command375 里，随存档保存。 */
    static final class State implements Serializable {
        private static final long serialVersionUID = 1L;
        ArrayList<Group> groups = new ArrayList<Group>();
        long next = 1;
    }

    static final class Group implements Serializable {
        private static final long serialVersionUID = 1L;
        long id;
        String name;
        String marshal;
        ArrayList<Long> armies = new ArrayList<Long>();
    }

    /** KR 指挥官（内存中，不存档）。 */
    static final class Cmd {
        String id, name, country, traitText;
        char type; // F 元帅 G 将领 A 海军将领
        int skill, atk, dfn, plan, log;
        String[] traits;
        boolean delegator;
    }

    static final String PREFIX = "kr_";
    static final int ARMY_LIMIT = 24, GROUP_LIMIT = 5;
    static final Map<String, Cmd> CMDS = new LinkedHashMap<String, Cmd>();
    static final Map<String, String[]> TRAITS = new HashMap<String, String[]>();
    private static Object loadedGame;
    private static int loadedScenario = -9;
    private static String marker;

    // ------------------------------------------------------------------ 载入（Generals.get / availableFor 时调用）

    static void inject() {
        try {
            Game g = CFG.game;
            int sc = -1;
            try {
                sc = g == null ? -1 : g.getScenarioID();
            } catch (RuntimeException ex) {
                sc = -1;
            }
            Generals.maxDivisions = ARMY_LIMIT;
            if (g == loadedGame && sc == loadedScenario && (marker == null || Generals.BY_ID.containsKey(marker))) return;
            loadedGame = g;
            loadedScenario = sc;
            marker = null;
            for (Iterator it = Generals.CATALOG.iterator(); it.hasNext(); ) {
                Generals$General x = (Generals$General) it.next();
                if (x != null && x.id != null && x.id.startsWith(PREFIX)) it.remove();
            }
            for (Iterator it = Generals.BY_ID.keySet().iterator(); it.hasNext(); ) {
                Object k = it.next();
                if (k instanceof String && ((String) k).startsWith(PREFIX)) it.remove();
            }
            CMDS.clear();
            TRAITS.clear();
            if (g == null || sc < 0) return;
            JsonValue root = read(g, sc);
            if (root == null) return;
            JsonValue tr = root.get("traits");
            if (tr != null)
                for (JsonValue t = tr.child; t != null; t = t.next) {
                    String[] v = new String[5];
                    for (int i = 0; i < 5; i++) v[i] = t.get(i) == null ? "0" : t.get(i).asString();
                    TRAITS.put(t.name, v);
                }
            JsonValue cs = root.get("countries");
            if (cs == null) return;
            int n = 0;
            for (JsonValue c = cs.child; c != null; c = c.next) {
                String country = c.name.toLowerCase(Locale.ROOT);
                for (JsonValue e = c.child; e != null; e = e.next) {
                    Cmd m = new Cmd();
                    m.id = PREFIX + e.getString(0);
                    m.name = e.getString(1);
                    m.type = e.getString(2).isEmpty() ? 'G' : e.getString(2).charAt(0);
                    m.skill = e.getInt(3);
                    m.atk = e.getInt(4);
                    m.dfn = e.getInt(5);
                    m.plan = e.getInt(6);
                    m.log = e.getInt(7);
                    String ts = e.size > 8 ? e.getString(8) : "";
                    m.traits = ts.isEmpty() ? new String[0] : ts.split(",");
                    m.country = country;
                    StringBuilder tt = new StringBuilder();
                    double a = 0.05 * m.atk, d = 0.05 * m.dfn, p = 0.075 * m.plan, s = -0.05 * m.log;
                    for (String t : m.traits) {
                        String[] v = TRAITS.get(t);
                        if (v == null) continue;
                        if (tt.length() > 0) tt.append("、");
                        tt.append(v[0]);
                        a += num(v[1]);
                        d += num(v[2]);
                        p += num(v[3]);
                        s += num(v[4]);
                        if ("expert_delegator".equals(t)) m.delegator = true;
                    }
                    m.traitText = tt.toString();
                    CMDS.put(m.id, m);
                    if (m.type == 'A') continue; // 海军将领留给海军系统
                    Generals$General gg = new Generals$General();
                    gg.id = m.id;
                    gg.name = m.name;
                    gg.country = country;
                    gg.costPP = 0;
                    gg.trait = (m.type == 'F' ? "元帅" : "将领") + " · 技能 " + m.skill
                            + (m.traitText.isEmpty() ? "" : " · " + m.traitText);
                    gg.attack = clamp(a, -0.2, 0.45);
                    gg.defense = clamp(d, -0.2, 0.45);
                    gg.planningSpeed = clamp(p, -0.3, 0.6);
                    gg.supplyUse = clamp(s, -0.4, 0.2);
                    gg.portrait = "command_0" + (1 + (Math.abs(m.id.hashCode()) % 3)) + ".png";
                    Generals.CATALOG.add(gg);
                    Generals.BY_ID.put(gg.id, gg);
                    if (marker == null) marker = gg.id;
                    n++;
                }
            }
            // 有 KR 名单时，原来按国家写死的几位将领（古德里安、朱可夫等）不再出现在可选名单里；通用将领仍可花政治点数招募
            if (n > 0)
                for (Iterator it = Generals.CATALOG.iterator(); it.hasNext(); ) {
                    Generals$General x = (Generals$General) it.next();
                    if (x != null && x.id != null && !x.id.startsWith(PREFIX) && x.country != null && !"any".equals(x.country)) it.remove();
                }
        } catch (RuntimeException ex) {
            // 名单读不出来时沿用原有将领
        }
    }

    private static JsonValue read(Game g, int sc) {
        try {
            String tag = g.getGameScenarios().getScenarioTag(sc);
            String path = "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/" + tag + "/" + tag + "_COMMANDERS.json";
            FileHandle f = Gdx.files.internal(path);
            if (!f.exists()) f = Gdx.files.local(path);
            if (!f.exists()) return null;
            return new JsonReader().parse(f.readString("UTF-8"));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static double num(String s) {
        try {
            return Double.parseDouble(s);
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ------------------------------------------------------------------ 状态

    static State state(int civ) {
        try {
            if (!DivisionRuntime.active(civ)) return null;
            DivisionModel$State st = DivisionRuntime.state(civ);
            if (st == null) return null;
            if (!(st.command375 instanceof State)) st.command375 = new State();
            State s = (State) st.command375;
            if (s.groups == null) s.groups = new ArrayList<Group>();
            return s;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static String tag(int civ) {
        try {
            String t = CFG.game.getCiv(civ).getCivTag();
            return t == null ? "" : t.toLowerCase(Locale.ROOT);
        } catch (RuntimeException ex) {
            return "";
        }
    }

    static boolean mine(Cmd m, int civ) {
        if (m == null) return false;
        String t = tag(civ);
        return !t.isEmpty() && (t.equals(m.country) || t.startsWith(m.country + "_"));
    }

    static List<Cmd> roster(int civ, char type) {
        inject();
        List<Cmd> out = new ArrayList<Cmd>();
        for (Cmd m : CMDS.values()) if ((type == 0 || m.type == type) && mine(m, civ)) out.add(m);
        return out;
    }

    static Group groupOfArmy(State s, long slot) {
        if (s == null) return null;
        for (Group g : s.groups) if (g != null && g.armies != null && g.armies.contains(slot)) return g;
        return null;
    }

    static Group groupOfMarshal(State s, String id) {
        if (s == null || id == null) return null;
        for (Group g : s.groups) if (g != null && id.equals(g.marshal)) return g;
        return null;
    }

    static int groupLimit(Group g) {
        Cmd m = g == null || g.marshal == null ? null : CMDS.get(g.marshal);
        return GROUP_LIMIT + (m != null && m.delegator ? 2 : 0);
    }

    // ------------------------------------------------------------------ 战斗与军需

    private static int countTurn = Integer.MIN_VALUE;
    private static Object countState;
    private static final Map<Long, Integer> armySize = new HashMap<Long, Integer>();
    private static final Map<Integer, String> aiMarshal = new HashMap<Integer, String>();
    private static int aiTurn = Integer.MIN_VALUE;

    private static int sizeOf(DivisionModel$State st, long slot) {
        int turn = Game_Calendar.TURN_ID;
        if (turn != countTurn || countState != st) {
            countTurn = turn;
            countState = st;
            armySize.clear();
            if (st.armyMembers != null)
                for (Object v : st.armyMembers.values()) {
                    if (!(v instanceof Long)) continue;
                    Integer k = armySize.get(v);
                    armySize.put((Long) v, k == null ? 1 : k + 1);
                }
        }
        Integer k = armySize.get(slot);
        return k == null ? 0 : k;
    }

    /** Generals.combatMultiplier 的外层：base 是原有（战线计划将领）的倍率。 */
    static double combat(int civ, DivisionModel$Division d, boolean attack, double base) {
        double f = base;
        try {
            if (d == null || !DivisionRuntime.active(civ)) return f;
            DivisionModel$State st = DivisionRuntime.state(civ);
            Long slot = st.armyMembers == null ? null : (Long) st.armyMembers.get(d.id);
            // 不在战线计划里：按所属集团军的将领
            if (slot != null && Generals.planFor(civ, d.id) == null && st.armySlots != null) {
                Object gid = st.armySlots.get(slot);
                Generals$General g = gid instanceof String ? Generals.get((String) gid) : null;
                if (g != null) {
                    int n = sizeOf(st, slot);
                    double e = Generals.bonusEfficiency(n);
                    f = Math.max(0.5, (1.0 + (attack ? g.attack : g.defense) * e) * Generals.overCommandPenalty(n));
                }
            }
            Generals$General m = marshalFor(civ, st, slot);
            if (m != null) {
                double e = marshalEfficiency(civ, st, slot);
                f *= 1.0 + 0.5 * (attack ? m.attack : m.defense) * e;
            }
        } catch (RuntimeException ex) {
            return base;
        }
        return Math.max(0.5, f);
    }

    private static Generals$General marshalFor(int civ, DivisionModel$State st, Long slot) {
        if (CountryControl.player(civ) >= 0) {
            if (slot == null) return null;
            State s = st.command375 instanceof State ? (State) st.command375 : null;
            Group g = groupOfArmy(s, slot);
            return g == null || g.marshal == null ? null : Generals.get(g.marshal);
        }
        int turn = Game_Calendar.TURN_ID;
        if (turn != aiTurn) {
            aiTurn = turn;
            aiMarshal.clear();
        }
        String id = aiMarshal.get(civ);
        if (id == null) {
            id = "";
            int best = -1;
            for (Cmd c : roster(civ, 'F')) {
                int sc = c.skill * 10 + c.atk + c.dfn;
                if (sc > best) {
                    best = sc;
                    id = c.id;
                }
            }
            aiMarshal.put(civ, id);
        }
        return id.isEmpty() ? null : Generals.get(id);
    }

    private static double marshalEfficiency(int civ, DivisionModel$State st, Long slot) {
        if (CountryControl.player(civ) < 0 || slot == null) return 1.0;
        State s = st.command375 instanceof State ? (State) st.command375 : null;
        Group g = groupOfArmy(s, slot);
        if (g == null) return 0;
        int lim = groupLimit(g), n = g.armies.size();
        if (n <= lim) return 1.0;
        return Math.max(0, 1.0 - (n - lim) / (double) lim);
    }

    private static int marchCiv = -1;

    static void marchCiv(int civ) {
        marchCiv = civ;
    }

    /** 行军军需：将领、元帅的后勤能力降低消耗。 */
    static double marchCost(DivisionModel$Division d) {
        double c = MobileReserve.marchCost(d);
        try {
            int civ = marchCiv;
            if (c <= 0 || d == null || civ <= 0 || !DivisionRuntime.active(civ)) return c;
            DivisionModel$State st = DivisionRuntime.state(civ);
            double f = 1.0;
            BattlePlans$Plan plan = Generals.planFor(civ, d.id);
            Long slot = st.armyMembers == null ? null : (Long) st.armyMembers.get(d.id);
            Generals$General g = null;
            if (plan != null && plan.generalId != null) g = Generals.get(plan.generalId);
            else if (slot != null && st.armySlots != null && st.armySlots.get(slot) instanceof String)
                g = Generals.get((String) st.armySlots.get(slot));
            if (g != null) f *= 1.0 + g.supplyUse;
            Generals$General m = marshalFor(civ, st, slot);
            if (m != null) f *= 1.0 + 0.5 * m.supplyUse * marshalEfficiency(civ, st, slot);
            return c * Math.max(0.5, f);
        } catch (RuntimeException ex) {
            return c;
        }
    }

    // ------------------------------------------------------------------ 界面

    /** 集团军卡片菜单里加两项。 */
    static void dock(List labels, List actions) {
        try {
            int at = Math.min(1, Math.min(labels.size(), actions.size()));
            labels.add(at, "集团军群与元帅 ›");
            actions.add(at, new Runnable() {
                public void run() {
                    Command375Ui.groups();
                }
            });
            labels.add(at + 1, "将领名册 ›");
            actions.add(at + 1, new Runnable() {
                public void run() {
                    Command375Ui.roster(0);
                }
            });
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    static String skills(Cmd m) {
        if (m == null) return "";
        if (m.type == 'A') return "技能 " + m.skill + " · 攻 " + m.atk + " 防 " + m.dfn + " 机动 " + m.plan + " 协同 " + m.log;
        return "技能 " + m.skill + " · 攻 " + m.atk + " 防 " + m.dfn + " 计划 " + m.plan + " 后勤 " + m.log;
    }

    static String typeName(Cmd m) {
        return m == null ? "" : m.type == 'F' ? "元帅" : m.type == 'A' ? "海军将领" : "将领";
    }

    static List<Long> armies(DivisionModel$State st) {
        List<Long> out = new ArrayList<Long>();
        if (st == null || st.armySlots == null) return out;
        for (Object k : st.armySlots.keySet()) if (k instanceof Long) out.add((Long) k);
        return out;
    }

    static String armyName(DivisionModel$State st, long slot) {
        int no = -1;
        try {
            Object n = st.armyNumbers == null ? null : st.armyNumbers.get(slot);
            if (n instanceof Number) no = ((Number) n).intValue();
        } catch (RuntimeException ex) {
            no = -1;
        }
        if (no <= 0) no = armies(st).indexOf(slot) + 1;
        return "第 " + no + " 集团军";
    }

    static int armyDivisions(DivisionModel$State st, long slot) {
        int n = 0;
        if (st != null && st.armyMembers != null)
            for (Object v : st.armyMembers.values()) if (v instanceof Long && ((Long) v) == slot) n++;
        return n;
    }

    static String generalName(String id) {
        if (id == null || id.isEmpty()) return "";
        Cmd m = CMDS.get(id);
        if (m != null) return m.name;
        Generals$General g = Generals.get(id);
        return g == null ? "" : g.name;
    }

    static List<Cmd> sorted(List<Cmd> l) {
        Collections.sort(l, new Comparator<Cmd>() {
            public int compare(Cmd a, Cmd b) {
                if (a.type != b.type) return order(a.type) - order(b.type);
                if (a.skill != b.skill) return b.skill - a.skill;
                return (b.atk + b.dfn + b.plan + b.log) - (a.atk + a.dfn + a.plan + a.log);
            }
        });
        return l;
    }

    private static int order(char t) {
        return t == 'F' ? 0 : t == 'G' ? 1 : 2;
    }
}
