package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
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
 *    能力换算：进攻每级 +5% 进攻，防御每级 +5% 防御，计划每级 +7.5% 登陆准备速度，后勤每级 −5% 行军军需。
 *  · 集团军：沿用原有集团军（一名将领），满编 24 个师（HOI4），超编按原规则削减将领加成并惩罚战力。
 *  · 集团军群：新增一层，由元帅统领最多 5 个集团军（“授权专家”特质 +2）。元帅的进攻、防御加成以一半效果
 *    叠加到群内所有师，行军军需同理；超过上限时元帅加成按比例下降。AI 国家按每 24 个师折算一个集团军，采用相同的元帅指挥上限。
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
        /** v378：将领经验与升级。id → {经验, 技能+, 进攻+, 防御+, 计划+, 后勤+}；旧存档读出来是 null。 */
        HashMap<String, int[]> xp378;
        HashMap<Integer, Gen378.Day> combat378a;
        int latest378a;
        int earliest378a;
        transient HashMap<String, Gen378.View> views378a;

        private synchronized void writeObject(ObjectOutputStream out) throws IOException {
            out.defaultWriteObject();
        }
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
    static volatile Map<String, Cmd> CMDS = Collections.emptyMap();
    static volatile Map<String, String[]> TRAITS = Collections.emptyMap();
    static volatile long catalogGeneration;

    private static final class Catalog {
        final Object game, map;
        final int scenario;
        final Map<String, Cmd> commands = new LinkedHashMap<String, Cmd>();
        final Map<String, String[]> traits = new HashMap<String, String[]>();
        final Map<String, Generals$General> byId = new HashMap<String, Generals$General>();
        final Map<String, List<Generals$General>> byCountry = new HashMap<String, List<Generals$General>>();
        final Set<String> ids = new HashSet<String>();

        Catalog(Object game, Object map, int scenario) {
            this.game = game;
            this.map = map;
            this.scenario = scenario;
        }

        boolean matches(Game g, Object activeMap, int sc) {
            return g == game && map == activeMap && scenario == sc;
        }
    }

    private static volatile Catalog current;

    private static int scenarioOf(Game game) {
        try {
            return game == null ? -1 : game.getScenarioID();
        } catch (RuntimeException loading) {
            return -1;
        }
    }

    static void inject() {
        Game g = CFG.game;
        Object map = CFG.map;
        int sc = scenarioOf(g);
        Catalog previous = current;
        if (previous != null && previous.matches(g, map, sc)) return;
        synchronized (Generals.class) {
            g = CFG.game;
            map = CFG.map;
            sc = scenarioOf(g);
            previous = current;
            if (previous != null && previous.matches(g, map, sc)) return;
            Catalog next = new Catalog(g, map, sc);
            if (g != null && map != null && sc >= 0) {
                try {
                    JsonValue root = read(g, sc);
                    if (root != null) parse(next, root);
                } catch (RuntimeException invalid) {
                    // 整份名单验证通过才发布，基础游戏的目录始终保留。
                    next = new Catalog(g, map, sc);
                    try {
                        SystemEvents.log("开局将领配置有误，已使用基础名册");
                    } catch (RuntimeException ignored) {}
                }
            }
            TRAITS = Collections.unmodifiableMap(next.traits);
            CMDS = Collections.unmodifiableMap(next.commands);
            current = next;
            catalogGeneration++;
        }
    }

    private static void parse(Catalog next, JsonValue root) {
        JsonValue tr = root.get("traits");
        if (!root.isObject() || (tr != null && !tr.isObject())) throw new IllegalArgumentException("traits");
        if (tr != null) for (JsonValue t = tr.child; t != null; t = t.next) {
            if (!t.isArray() || t.size != 5) throw new IllegalArgumentException(t.name);
            String[] values = new String[5];
            values[0] = t.getString(0);
            for (int k = 1; k < 5; k++) {
                double value = t.get(k).asDouble();
                if (Double.isNaN(value) || Double.isInfinite(value)) throw new IllegalArgumentException(t.name);
                values[k] = Double.toString(value);
            }
            next.traits.put(t.name, values);
        }
        loadCountries(next, root.get("countries"), true);
        if (root.get("retired") != null) loadCountries(next, root.get("retired"), false);
    }

    private static void loadCountries(Catalog next, JsonValue countries, boolean active) {
        if (countries == null || !countries.isObject()) throw new IllegalArgumentException("countries");
        for (JsonValue c = countries.child; c != null; c = c.next) {
            if (!c.isArray() || c.name == null || c.name.isEmpty()) throw new IllegalArgumentException("country");
            String country = c.name.toLowerCase(Locale.ROOT);
            for (JsonValue e = c.child; e != null; e = e.next) {
                if (!e.isArray() || e.size < 8 || !e.get(0).isString() || e.getString(0).isEmpty() ||
                        !e.get(1).isString() || e.getString(1).isEmpty()) throw new IllegalArgumentException(country);
                Cmd m = new Cmd();
                m.id = PREFIX + e.getString(0);
                if (!next.ids.add(m.id)) throw new IllegalArgumentException(m.id);
                m.name = e.getString(1);
                String type = e.getString(2);
                if (type.length() != 1 || "FGA".indexOf(type) < 0) throw new IllegalArgumentException(type);
                m.type = type.charAt(0);
                for (int k = 3; k <= 7; k++) {
                    JsonValue field = e.get(k);
                    if (!field.isLong() || field.asLong() < 0 || field.asLong() > Integer.MAX_VALUE)
                        throw new IllegalArgumentException(m.id);
                }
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
                    String[] v = next.traits.get(t);
                    if (v == null) continue;
                    if (tt.length() > 0) tt.append("、");
                    tt.append(v[0]);
                    a += num(v[1]); d += num(v[2]); p += num(v[3]); s += num(v[4]);
                    if ("expert_delegator".equals(t)) m.delegator = true;
                }
                m.traitText = tt.toString();
                if (active) next.commands.put(m.id, m);
                if (m.type == 'A') continue;
                Generals$General gg = new Generals$General();
                gg.id = m.id; gg.name = m.name; gg.country = country; gg.costPP = 0;
                gg.trait = (m.type == 'F' ? "元帅" : "将领") + " · 技能 " + m.skill
                        + (m.traitText.isEmpty() ? "" : " · " + m.traitText);
                gg.attack = clamp(a, -0.2, 0.45);
                gg.defense = clamp(d, -0.2, 0.45);
                gg.planningSpeed = clamp(p, -0.3, 0.6);
                gg.supplyUse = clamp(s, -0.4, 0.2);
                gg.portrait = "command_0" + (1 + Math.abs(m.id.hashCode() % 3)) + ".png";
                next.byId.put(gg.id, gg);
                if (!active) continue;
                List<Generals$General> list = next.byCountry.get(country);
                if (list == null) {
                    list = new ArrayList<Generals$General>();
                    next.byCountry.put(country, list);
                }
                list.add(gg);
            }
        }
    }

    static Generals$General catalogEntry(String id) {
        Catalog c = current;
        return c == null ? null : c.byId.get(id);
    }

    static List available(int civ, List nativeList) {
        Catalog c = current;
        if (c == null) return nativeList;
        String key = tag(civ);
        List<Generals$General> local = c.byCountry.get(key);
        while (local == null && key.lastIndexOf('_') >= 0) {
            key = key.substring(0, key.lastIndexOf('_'));
            local = c.byCountry.get(key);
        }
        if (local == null) return nativeList;
        List result = new ArrayList(local.size() + nativeList.size());
        for (Generals$General g : local) result.add(Gen378.effective(civ, g));
        for (Object item : nativeList) {
            Generals$General g = (Generals$General) item;
            if ("any".equals(g.country)) result.add(g);
        }
        return result;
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
            throw ex;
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
            synchronized (st) {
                if (!(st.command375 instanceof State)) st.command375 = new State();
                State s = (State) st.command375;
                if (s.groups == null) s.groups = new ArrayList<Group>();
                return s;
            }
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
        for (Cmd m : CMDS.values()) if ((type == 0 || m.type == type) && mine(m, civ)) out.add(Gen378.effective(civ, m));
        return out;
    }

    static Group groupOfArmy(State s, long slot) {
        if (s == null) return null;
        synchronized (s) {
            if (s.groups != null) for (Group g : s.groups)
                if (g != null && g.armies != null && g.armies.contains(slot)) return g;
            return null;
        }
    }

    static Group groupOfMarshal(State s, String id) {
        if (s == null || id == null) return null;
        synchronized (s) {
            if (s.groups != null) for (Group g : s.groups)
                if (g != null && id.equals(g.marshal)) return g;
            return null;
        }
    }

    static int groupLimit(Group g) {
        Cmd m = g == null || g.marshal == null ? null : CMDS.get(g.marshal);
        return GROUP_LIMIT + (m != null && m.delegator ? 2 : 0);
    }

    // ------------------------------------------------------------------ 战斗与军需

    private static Generals$General marshalFor(int civ, DivisionModel$State st, Long slot) {
        return CommandStrength376a.marshal(civ, st, slot);
    }



    /** 行军军需：将领、元帅的后勤能力降低消耗。 */
    static double marchCost(DivisionModel$Division d, int civ) {
        double c = MobileReserve.marchCost(d);
        try {
            if (c <= 0 || d == null || civ <= 0 || !DivisionRuntime.active(civ)) return c;
            DivisionModel$State st = DivisionRuntime.state(civ);
            double f = 1.0;
            Long slot = CommandStrength376a.slot(st, null, d.id);
            BattlePlans$Plan plan = null;
            if (slot == null) {
                plan = Generals.planFor(civ, d.id);
                slot = CommandStrength376a.slot(st, plan, d.id);
            }
            String id = CommandStrength376a.generalId(civ, st, slot, plan);
            Generals$General g = id == null || id.isEmpty() ? null : Gen378.general(civ, id);
            if (g != null) f *= 1.0 + g.supplyUse;
            Generals$General m = marshalFor(civ, st, slot);
            if (m != null && !CommandStrength376a.sameGeneral(g, m))
                f *= 1.0 + 0.5 * m.supplyUse * CommandStrength376a.efficiency(civ, st, slot, m);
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
        return CommandStrength376a.count(st, slot);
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
