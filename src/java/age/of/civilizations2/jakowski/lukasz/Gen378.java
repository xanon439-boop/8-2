package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * v378：将领经验与升级（照 HOI4）。
 *
 *  · 每回合结算：集团军里本回合参战（lastCombat）的师，每个给本军将领 2 点经验（每回合最多 30）；
 *    集团军群元帅按群内参战师数的一半拿经验（每回合最多 20）。
 *  · 经验满 50 + 50×技能等级 升一级（技能最高 9），同时四项能力随机一项 +1：进攻、防御各 30%，计划、后勤各 20%。
 *    能力加成按 v375 的换算立即生效（进攻/防御每级 +5%，计划每级 +7.5% 登陆准备速度，后勤每级 −5% 行军军需）。
 *  · 存在 Command375.State.xp378，随存档保存；只结算玩家国家。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Gen378 {
    private Gen378() {}

    static final int MAX_SKILL = 9;
    private static final Random RNG = new Random();
    /** 每个 KR 指挥官对象已经加上的增量（名单重读后对象换新，会重新加一遍）。 */
    private static final WeakHashMap<Command375.Cmd, int[]> APPLIED = new WeakHashMap<Command375.Cmd, int[]>();
    private static final WeakHashMap<DivisionModel$State, Integer> SEEN = new WeakHashMap<DivisionModel$State, Integer>();

    static int need(int skill) {
        return 50 + 50 * Math.max(0, skill);
    }

    static int[] rec(Command375.State cs, String id, boolean create) {
        if (cs == null || id == null) return null;
        if (cs.xp378 == null) {
            if (!create) return null;
            cs.xp378 = new HashMap<String, int[]>();
        }
        int[] r = cs.xp378.get(id);
        if (r == null && create) {
            r = new int[6];
            cs.xp378.put(id, r);
        }
        return r;
    }

    /** 每帧调用（玩家国家）：先把存档里的升级补到名单上，换回合时结算经验。 */
    static void tick(int civ, DivisionModel$State st) {
        Command375.State cs = Command375.state(civ);
        if (cs == null) return;
        apply(cs);
        int turn = Game_Calendar.TURN_ID;
        Integer prev = SEEN.get(st);
        SEEN.put(st, turn);
        if (prev == null || turn <= prev) return;
        award(civ, st, cs, prev);
    }

    static void apply(Command375.State cs) {
        if (cs.xp378 == null || cs.xp378.isEmpty()) return;
        for (Map.Entry<String, int[]> e : cs.xp378.entrySet()) {
            Object o = Command375.CMDS.get(e.getKey());
            if (!(o instanceof Command375.Cmd)) continue;
            Command375.Cmd m = (Command375.Cmd) o;
            int[] want = e.getValue();
            int[] had = APPLIED.get(m);
            if (had == null) {
                had = new int[6];
                APPLIED.put(m, had);
            }
            if (want[1] == had[1] && want[2] == had[2] && want[3] == had[3] && want[4] == had[4] && want[5] == had[5]) continue;
            m.skill += want[1] - had[1];
            m.atk += want[2] - had[2];
            m.dfn += want[3] - had[3];
            m.plan += want[4] - had[4];
            m.log += want[5] - had[5];
            Generals$General g = Command375.catalogEntry(m.id);
            if (g != null) {
                g.attack = clamp(g.attack + 0.05 * (want[2] - had[2]), -0.2, 0.6);
                g.defense = clamp(g.defense + 0.05 * (want[3] - had[3]), -0.2, 0.6);
                g.planningSpeed = clamp(g.planningSpeed + 0.075 * (want[4] - had[4]), -0.3, 0.8);
                g.supplyUse = clamp(g.supplyUse - 0.05 * (want[5] - had[5]), -0.5, 0.2);
                g.trait = (m.type == 'F' ? "元帅" : "将领") + " · 技能 " + m.skill
                        + (m.traitText == null || m.traitText.isEmpty() ? "" : " · " + m.traitText);
            }
            System.arraycopy(want, 1, had, 1, 5);
        }
    }

    private static void award(int civ, DivisionModel$State st, Command375.State cs, int prev) {
        if (st.armySlots == null || st.armyMembers == null || st.divisions == null) return;
        Map<Long, Integer> fought = new HashMap<Long, Integer>();
        for (Object o : st.divisions) {
            if (!(o instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d.lastCombat <= 0 || d.lastCombat < prev) continue;
            Object a = st.armyMembers.get(d.id);
            if (!(a instanceof Long)) continue;
            Integer n = fought.get(a);
            fought.put((Long) a, n == null ? 1 : n + 1);
        }
        if (fought.isEmpty()) return;
        for (Map.Entry<Long, Integer> e : fought.entrySet()) {
            Object gid = st.armySlots.get(e.getKey());
            if (gid instanceof String && !((String) gid).isEmpty()) gain(cs, (String) gid, Math.min(30, e.getValue() * 2));
        }
        if (cs.groups != null) for (Command375.Group g : cs.groups) {
            if (g == null || g.marshal == null || g.armies == null) continue;
            int n = 0;
            for (Long a : g.armies) {
                Integer k = fought.get(a);
                if (k != null) n += k;
            }
            if (n > 0) gain(cs, g.marshal, Math.min(20, Math.max(1, n / 2)));
        }
        apply(cs);
    }

    private static void gain(Command375.State cs, String id, int xp) {
        Object o = Command375.CMDS.get(id);
        if (!(o instanceof Command375.Cmd)) return;
        Command375.Cmd m = (Command375.Cmd) o;
        if (m.skill >= MAX_SKILL) return;
        int[] r = rec(cs, id, true);
        r[0] += xp;
        int skill = m.skill + (r[1] - appliedSkill(m));
        while (skill < MAX_SKILL && r[0] >= need(skill)) {
            r[0] -= need(skill);
            r[1]++;
            skill++;
            int roll = RNG.nextInt(10);
            int k = roll < 3 ? 2 : roll < 6 ? 3 : roll < 8 ? 4 : 5;
            r[k]++;
            String what = k == 2 ? "进攻" : k == 3 ? "防御" : k == 4 ? "计划" : "后勤";
            try {
                FieldTouch.note(m.name + " 升至技能 " + skill + " 级 · " + what + " +1");
            } catch (RuntimeException ignored) {}
        }
        if (skill >= MAX_SKILL) r[0] = 0;
    }

    private static int appliedSkill(Command375.Cmd m) {
        int[] had = APPLIED.get(m);
        return had == null ? 0 : had[1];
    }

    /** 详情面板用：当前经验 / 升级所需。 */
    static String progress(int civ, String id) {
        Object o = Command375.CMDS.get(id);
        if (!(o instanceof Command375.Cmd)) return "";
        Command375.Cmd m = (Command375.Cmd) o;
        if (m.skill >= MAX_SKILL) return "经验 已满级";
        int[] r = rec(Command375.state(civ), id, false);
        return "经验 " + (r == null ? 0 : r[0]) + "/" + need(m.skill);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
