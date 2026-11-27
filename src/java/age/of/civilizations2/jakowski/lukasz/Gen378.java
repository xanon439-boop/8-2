package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Random;

/** 玩家陆军指挥官的经验在参战时入账。剧本名册只提供基准，成长属于国家存档。 */
final class Gen378 {
    private Gen378() {}

    static final int MAX_SKILL = 9;
    private static final Random RNG = new Random();

    static final class Day implements Serializable {
        private static final long serialVersionUID = 1L;
        final HashSet<Long> seen = new HashSet<Long>();
        final HashMap<String, int[]> totals = new HashMap<String, int[]>();
    }

    /** 只有升过级才建缓存，随国家状态销毁，不进入存档。 */
    static final class View {
        final Command375.Cmd base, cmd;
        final Generals$General baseGeneral, general;
        final int levels;

        View(Command375.Cmd b, Generals$General g, int[] r) {
            base = b;
            baseGeneral = g;
            levels = r[1];
            cmd = new Command375.Cmd();
            cmd.id = b.id; cmd.name = b.name; cmd.country = b.country; cmd.type = b.type;
            cmd.traitText = b.traitText; cmd.traits = b.traits; cmd.delegator = b.delegator;
            cmd.skill = Math.min(MAX_SKILL, b.skill + levels);
            cmd.atk = b.atk + r[2]; cmd.dfn = b.dfn + r[3]; cmd.plan = b.plan + r[4]; cmd.log = b.log + r[5];
            general = new Generals$General();
            general.id = g.id; general.name = g.name; general.country = g.country;
            general.costPP = g.costPP; general.portrait = g.portrait;
            general.attack = clamp(g.attack + .05 * r[2], -.2, .6);
            general.defense = clamp(g.defense + .05 * r[3], -.2, .6);
            general.planningSpeed = clamp(g.planningSpeed + .075 * r[4], -.3, .8);
            general.supplyUse = clamp(g.supplyUse - .05 * r[5], -.5, .2);
            general.trait = (b.type == 'F' ? "元帅" : "将领") + " · 技能 " + cmd.skill
                    + (b.traitText == null || b.traitText.isEmpty() ? "" : " · " + b.traitText);
        }
    }

    static int need(int skill) { return 50 + 50 * Math.max(0, skill); }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static Command375.State peek(int civ) {
        Game game = CFG.game;
        if (civ <= 0 || game == null || civ >= game.getCivsSize()) return null;
        Civilization c = game.getCiv(civ);
        Save_Civ_GameData data = c == null ? null : c.civGameData;
        DivisionModel$State st = data == null ? null : data.divisionState;
        if (st == null) return null;
        synchronized (st) {
            return st.command375 instanceof Command375.State ? (Command375.State) st.command375 : null;
        }
    }

    private static boolean land(Command375.Cmd m) { return m != null && (m.type == 'G' || m.type == 'F'); }

    static boolean managed(int civ, String id) {
        if (civ <= 0 || id == null || CFG.SPECTATOR_MODE || CountryControl.player(civ) < 0) return false;
        Command375.inject();
        return land(Command375.CMDS.get(id));
    }

    private static View view(int civ, Command375.Cmd base, Generals$General g) {
        if (!land(base) || g == null || CFG.SPECTATOR_MODE || CountryControl.player(civ) < 0) return null;
        Command375.State cs = peek(civ);
        if (cs == null) return null;
        synchronized (cs) {
            int[] r = cs.xp378 == null ? null : cs.xp378.get(base.id);
            if (r == null || r.length < 6 || r[1] <= 0) return null;
            if (cs.views378a == null) cs.views378a = new HashMap<String, View>();
            View v = cs.views378a.get(base.id);
            if (v == null || v.base != base || v.baseGeneral != g || v.levels != r[1]) {
                v = new View(base, g, r);
                cs.views378a.put(base.id, v);
            }
            return v;
        }
    }

    static Command375.Cmd command(int civ, String id) {
        Command375.inject();
        return effective(civ, Command375.CMDS.get(id));
    }

    static Command375.Cmd effective(int civ, Command375.Cmd base) {
        if (base == null) return null;
        View v = view(civ, base, Command375.catalogEntry(base.id));
        return v == null ? base : v.cmd;
    }

    static Generals$General general(int civ, String id) {
        return id == null || id.isEmpty() ? null : effective(civ, Generals.get(id));
    }

    static Generals$General effective(int civ, Generals$General base) {
        if (base == null) return null;
        View v = view(civ, Command375.CMDS.get(base.id), base);
        return v == null ? base : v.general;
    }

    static int effectiveSkill(int civ, String id) {
        Command375.Cmd m = command(civ, id);
        return m == null ? 0 : m.skill;
    }

    static String progress(int civ, String id) {
        Command375.inject();
        Command375.Cmd base = Command375.CMDS.get(id);
        if (!land(base) || CFG.SPECTATOR_MODE || CountryControl.player(civ) < 0) return "";
        Command375.State cs = peek(civ);
        int skill = base.skill, xp = 0;
        if (cs != null) synchronized (cs) {
            int[] r = cs.xp378 == null ? null : cs.xp378.get(id);
            if (r != null && r.length >= 6) {
                skill += r[1];
                xp = r[0];
            }
        }
        return skill >= MAX_SKILL ? "经验 已满级" : "经验 " + xp + "/" + need(skill);
    }

    /** 不依赖画面刷新；同师同国家同回合只认首次参战时的任命。 */
    static void landCombat(DivisionCombat$Force force, int turn) {
        if (force != null && force.initial > 0) combat(force.c, force.d, turn);
    }

    static void combat(int civ, DivisionModel$Division d, int turn) {
        try {
            if (d == null || turn <= 0 || civ <= 0 || CFG.SPECTATOR_MODE || CountryControl.player(civ) < 0) return;
            Command375.inject();
            if (Command375.CMDS.isEmpty()) return;
            DivisionModel$State st = DivisionRuntime.state(civ);
            Command375.State cs = Command375.state(civ);
            if (st == null || cs == null) return;
            String noteG = null, noteF = null;
            synchronized (st) {
                if (st.command375 != cs || DivisionModel.find(st, d.id) != d) return;
                Long slot = CommandStrength376a.slot(st, null, d.id);
                BattlePlans$Plan plan = slot == null ? Generals.planFor(civ, d.id) : null;
                if (slot == null) slot = CommandStrength376a.slot(st, plan, d.id);
                String id = CommandStrength376a.generalId(civ, st, slot, plan);
                Command375.Cmd g = id == null ? null : Command375.CMDS.get(id);
                synchronized (cs) {
                    Command375.Group group = slot == null ? null : Command375.groupOfArmy(cs, slot);
                    Command375.Cmd m = group == null || group.marshal == null ? null : Command375.CMDS.get(group.marshal);
                    Day day = day(cs, turn);
                    if (day == null || !day.seen.add(d.id)) return;
                    if (land(g)) noteG = gain(cs, day, g, false);
                    if (m != null && m.type == 'F' && m != g) noteF = gain(cs, day, m, true);
                }
            }
            notify(civ, cs, noteG);
            notify(civ, cs, noteF);
        } catch (RuntimeException ignored) {
            // 经验无法记入时仍让原有战斗继续结算。
        }
    }

    /** 保留当前、上一回合及引擎尚未补结的回合，既可重试又不积累全局战史。 */
    private static Day day(Command375.State cs, int turn) {
        if (cs.combat378a == null) cs.combat378a = new HashMap<Integer, Day>();
        if (turn > cs.latest378a) {
            int earliest = turn - 1;
            ReleaseState release = ReleaseState.read(CFG.game);
            if (release != null && release.pending != null) {
                for (Object o : release.pending.toArray())
                    if (o instanceof ReleaseState$Work) earliest = Math.min(earliest, ((ReleaseState$Work) o).turn);
            }
            cs.earliest378a = Math.max(cs.earliest378a, earliest);
            cs.latest378a = turn;
            Iterator<Integer> i = cs.combat378a.keySet().iterator();
            while (i.hasNext()) if (i.next() < cs.earliest378a) i.remove();
        }
        if (turn < cs.earliest378a) return null;
        Day day = cs.combat378a.get(turn);
        if (day == null) { day = new Day(); cs.combat378a.put(turn, day); }
        return day;
    }

    /** 每将领最多 30，每元帅最多 20，换职也不能把两个上限相加。 */
    private static String gain(Command375.State cs, Day day, Command375.Cmd m, boolean marshal) {
        int[] n = day.totals.get(m.id);
        if (n == null) { n = new int[3]; day.totals.put(m.id, n); }
        if (marshal) n[1] = Math.min(40, n[1] + 1);
        else n[0] = Math.min(15, n[0] + 1);
        int total = Math.min(n[0] == 0 ? 20 : 30, 2 * n[0] + (n[1] == 0 ? 0 : Math.max(1, n[1] / 2)));
        int add = total - n[2];
        n[2] = total;
        if (add <= 0 || m.skill >= MAX_SKILL) return null;
        if (cs.xp378 == null) cs.xp378 = new HashMap<String, int[]>();
        int[] r = cs.xp378.get(m.id);
        if (r == null || r.length < 6) { r = new int[6]; cs.xp378.put(m.id, r); }
        int skill = m.skill + r[1];
        if (skill >= MAX_SKILL) return null;
        r[0] += add;
        String note = null;
        while (skill < MAX_SKILL && r[0] >= need(skill)) {
            r[0] -= need(skill++);
            r[1]++;
            int roll = RNG.nextInt(10);
            int k = roll < 3 ? 2 : roll < 6 ? 3 : roll < 8 ? 4 : 5;
            r[k]++;
            String what = k == 2 ? "进攻" : k == 3 ? "防御" : k == 4 ? "计划" : "后勤";
            note = m.name + " 升至技能 " + skill + " 级 · " + what + " +1";
        }
        if (skill >= MAX_SKILL) r[0] = 0;
        return note;
    }

    private static void notify(final int civ, final Command375.State cs, final String text) {
        if (text == null || Gdx.app == null) return;
        Gdx.app.postRunnable(new Runnable() {
            public void run() {
                try {
                    if (peek(civ) == cs && !CFG.SPECTATOR_MODE && CFG.game.getCurrentCiv().getCivID() == civ)
                        FieldTouch.note(text);
                } catch (RuntimeException ignored) {}
            }
        });
    }
}
