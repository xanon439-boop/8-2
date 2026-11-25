package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.HashMap;
import java.util.Map;

/**
 * v296：将领经验与升级（参考钢铁雄心4）。
 * 将领指挥的师每参加一次战斗结算获得 1 点经验，每回合每名将领最多 12 点。
 * 等级 1~5：经验达到 60、160、320、560 时升级；每升一级攻防各 +2%。
 * 3 级获得特质：进攻经验多则“进攻专家”（攻击 +5%），否则“防守专家”（防御 +5%）；
 * 5 级获得“百战老将”（攻防再 +3%）。经验按国家存入存档，解雇后重新任命仍保留。
 * 以上数值都可在 generals.json 的 "experience" 里修改；每名将领可用 "level" 设置初始等级（1~5）。
 * 读取顺序与将领名单相同：外部 AoC2_Frontline/generals.json → 本地 → 安装包 frontline/generals.json。
 */
final class GeneralXp292 {
    private GeneralXp292() {}

    static int[] LEVELS = {0, 60, 160, 320, 560};
    static int PER_TURN = 12;
    static double LEVEL_BONUS = 0.02;
    static double SPECIALIST_BONUS = 0.05;
    static double VETERAN_BONUS = 0.03;
    private static final Map<String, Integer> START_LEVEL = new HashMap<String, Integer>();
    private static boolean loaded;

    private static String readFile() {
        try {
            if (Gdx.files == null) return null;
            FileHandle f = Gdx.files.external("AoC2_Frontline/generals.json");
            if (f != null && f.exists()) return f.readString("UTF-8");
        } catch (RuntimeException ex) {
            // 继续尝试下一个位置
        }
        try {
            FileHandle f = Gdx.files.local("frontline/generals.json");
            if (f != null && f.exists()) return f.readString("UTF-8");
        } catch (RuntimeException ex) {
            // 继续尝试下一个位置
        }
        try {
            FileHandle f = Gdx.files.internal("frontline/generals.json");
            if (f != null && f.exists()) return f.readString("UTF-8");
        } catch (RuntimeException ex) {
            // 使用默认值
        }
        return null;
    }

    /** 读取 generals.json 中的经验设置；缺失或写错的项保留默认值。 */
    static synchronized void load() {
        if (loaded) return;
        loaded = true;
        String text = readFile();
        if (text == null) return;
        try {
            JsonValue root = new JsonReader().parse(text);
            if (root == null || !root.isObject()) return;
            JsonValue e = root.get("experience");
            if (e != null && e.isObject()) {
                JsonValue t = e.get("thresholds");
                if (t != null && t.isArray() && t.size == 4) {
                    int[] l = new int[] {0, t.getInt(0), t.getInt(1), t.getInt(2), t.getInt(3)};
                    boolean ok = l[1] > 0;
                    for (int i = 2; i < 5; i++) ok &= l[i] > l[i - 1];
                    if (ok) LEVELS = l;
                }
                PER_TURN = Math.max(1, Math.min(1000, e.getInt("maxPerTurn", PER_TURN)));
                LEVEL_BONUS = bounded(e.getDouble("levelBonus", LEVEL_BONUS));
                SPECIALIST_BONUS = bounded(e.getDouble("specialistBonus", SPECIALIST_BONUS));
                VETERAN_BONUS = bounded(e.getDouble("veteranBonus", VETERAN_BONUS));
            }
            JsonValue list = root.get("generals");
            if (list != null && list.isArray()) {
                for (JsonValue g = list.child(); g != null; g = g.next()) {
                    if (!g.isObject()) continue;
                    String id = g.getString("id", null);
                    if (id == null) continue;
                    int lv = Math.max(1, Math.min(5, g.getInt("level", 1)));
                    if (lv > 1) START_LEVEL.put(id, Integer.valueOf(lv));
                }
            }
        } catch (RuntimeException ex) {
            try {
                SystemEvents.log("generals.json \u7684\u7ecf\u9a8c\u8bbe\u7f6e\u8bfb\u53d6\u5931\u8d25\uff0c\u5df2\u7528\u9ed8\u8ba4\u503c\u3002" + ex.getMessage());
            } catch (RuntimeException ignored) {
                // 忽略
            }
        }
    }

    private static double bounded(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.0;
        return Math.max(-0.5, Math.min(1.0, v));
    }

    // 记录：0 总经验，1 进攻经验，2 防守经验，3 最近记经验的回合，4 该回合已得经验
    static int level(double xp) {
        int l = 1;
        for (int i = 1; i < LEVELS.length; i++) if (xp >= LEVELS[i]) l = i + 1;
        return l;
    }

    /** 纯计算：等级与特质带来的倍率。 */
    static double factor(double xp, double attackXp, double defenseXp, boolean attacking) {
        int l = level(xp);
        double f = 1.0 + LEVEL_BONUS * (l - 1);
        if (l >= 3) {
            boolean offensive = attackXp >= defenseXp;
            if (offensive == attacking) f += SPECIALIST_BONUS;
        }
        if (l >= 5) f += VETERAN_BONUS;
        return f;
    }

    static String traits(double xp, double attackXp, double defenseXp) {
        int l = level(xp);
        StringBuilder b = new StringBuilder();
        if (l >= 3) b.append(attackXp >= defenseXp ? "\u8fdb\u653b\u4e13\u5bb6" : "\u9632\u5b88\u4e13\u5bb6");
        if (l >= 5) b.append(b.length() > 0 ? "\u3001" : "").append("\u767e\u6218\u8001\u5c06");
        return b.toString();
    }

    private static double[] record(int civ, String gid, boolean create) {
        if (gid == null || gid.length() == 0) return null;
        IndustryRules$Country c = IndustryRules.country(civ);
        if (c == null) return null;
        if (c.generalXp292 == null) {
            if (!create) return null;
            c.generalXp292 = new HashMap();
        }
        Object o = c.generalXp292.get(gid);
        if (o instanceof double[] && ((double[]) o).length >= 5) return (double[]) o;
        if (!create) return null;
        double[] r = new double[5];
        // 初始等级：按 generals.json 的 "level" 给予对应门槛的经验，进攻/防守方向按将领加成
        load();
        Integer lv = START_LEVEL.get(gid);
        if (lv != null && lv.intValue() > 1) {
            double xp = LEVELS[lv.intValue() - 1];
            r[0] = xp;
            Generals$General g = Generals.get(gid);
            if (g != null && g.defense > g.attack) r[2] = xp; else r[1] = xp;
        }
        c.generalXp292.put(gid, r);
        return r;
    }

    static String generalOf(int civ, DivisionModel$Division div) {
        if (div == null) return null;
        BattlePlans$Plan p = Generals.planFor(civ, div.id);
        if (p != null) return p.generalId;
        if (CountryControl.player(civ) < 0) {
            Object g = Generals.AI_GENERAL.get(Integer.valueOf(civ));
            return g instanceof String ? (String) g : null;
        }
        return null;
    }

    /** 代替战斗结算中的 Generals.combatMultiplier：计入经验并叠加等级与特质。 */
    /**
     * v300：AI 估算用的将领倍率，计入等级与特质，但不增加经验
     * （ArmyAutomation、BattleLineRepair 的战前估算原来只用基础倍率，和实际结算不一致）。
     */
    static double estimate(int civ, DivisionModel$Division div, boolean attacking) {
        double m = Generals.combatMultiplier(civ, div, attacking);
        try {
            double[] r = record(civ, generalOf(civ, div), true);
            if (r == null) return m;
            return Math.max(0.5, m * factor(r[0], r[1], r[2], attacking));
        } catch (RuntimeException ex) {
            return m;
        }
    }

    static double combat(int civ, DivisionModel$Division div, boolean attacking) {
        double m = Generals.combatMultiplier(civ, div, attacking);
        try {
            String gid = generalOf(civ, div);
            double[] r = record(civ, gid, true);
            if (r == null) return m;
            int turn = Game_Calendar.currentTurn();
            if ((int) r[3] != turn) {
                r[3] = turn;
                r[4] = 0;
            }
            if (r[4] < PER_TURN) {
                r[4] += 1;
                r[0] += 1;
                if (attacking) r[1] += 1; else r[2] += 1;
            }
            return Math.max(0.5, m * factor(r[0], r[1], r[2], attacking));
        } catch (RuntimeException ex) {
            return m;
        }
    }

    /** 作战计划里的将领说明后面附上等级、经验和特质。 */
    static String summary(BattlePlans$Plan plan) {
        String base = Generals.summary(plan);
        try {
            if (plan == null || plan.generalId == null || CFG.game == null) return base;
            int civ = CFG.game.getPlayer(CFG.PLAYER_TURNID).getCivID();
            double[] r = record(civ, plan.generalId, false);
            load();
            Integer start = START_LEVEL.get(plan.generalId);
            double xp = r != null ? r[0] : (start == null ? 0 : LEVELS[start.intValue() - 1]);
            int l = level(xp);
            StringBuilder b = new StringBuilder(base == null ? "" : base);
            b.append(" · 等级 ").append(l);
            if (l < 5) b.append("（经验 ").append((int) xp).append('/').append(LEVELS[l]).append('）');
            else b.append("（满级）");
            String t;
            if (r != null) t = traits(r[0], r[1], r[2]);
            else {
                Generals$General g = Generals.get(plan.generalId);
                boolean def = g != null && g.defense > g.attack;
                t = traits(xp, def ? 0 : xp, def ? xp : 0);
            }
            if (t.length() > 0) b.append(" · ").append(t);
            return b.toString();
        } catch (RuntimeException ex) {
            return base;
        }
    }
}
