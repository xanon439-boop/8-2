package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * v399s8 JVM 探针：真实 SpiritRules / Kr398g / CampaignRules / CivBonus_GameData / Event_Outcome*（来自候选 DEX 转出的 JAR）
 * 配合 host/Host.java 的离线宿主（-Xverify:all）。用法：SpiritRulesProbe 工程根目录 [模式]
 * 模式 "baseline"：对 v399s7 基线只跑“开局复制路径”快照，供与候选逐行比较（不做 v399s8 新行为的断言）。
 */
public final class SpiritRulesProbe {
    static final double EPS = 1e-6;
    static int checks;
    static Path root;

    static void check(boolean ok, String label) {
        checks++;
        if (!ok) throw new AssertionError(label);
    }

    static void near(double a, double b, String label) {
        check(Math.abs(a - b) <= EPS, label + "：期望 " + b + "，实际 " + a);
    }

    // ------------------------------------------------------------ 构造辅助
    static void reset() {
        CFG.game = new Game();
        Game_Calendar.TURN_ID = 100;
        Game_Calendar.currentYear = 1920;
        SpiritRules.pending = null;
        SystemEvents.lines.clear();
    }

    static CivBonus_GameData bonus(String tag, String name) {
        CivBonus_GameData b = new CivBonus_GameData();
        b.BONUS_TYPE = CivBonus_Type.BONUS;
        b.sTag = tag;
        b.sName = name;
        b.sDescription = name;
        b.sIconName = "";
        b.fModifier_PopGrowth = 0.011f;
        b.fModifier_EconomyGrowth = 0.012f;
        b.fModifier_IncomeTaxation = -0.013f;
        b.fModifier_IncomeProduction = 0.014f;
        b.fModifier_Research = 0.015f;
        b.fModifier_MilitaryUpkeep = -0.016f;
        b.fModifier_AttackBonus = 0.017f;
        b.fModifier_DefenseBonus = 0.018f;
        b.fModifier_MovementPoints = 0.019f;
        b.systemStability = 0.021f;
        b.systemWarSupport = 0.022f;
        b.systemFactorySpeed = 0.023f;
        b.systemMilitaryOutput = 0.024f;
        b.systemConsumerGoods = 0.025f;
        b.systemSupplyUse = 0.026f;
        b.systemTrainingSpeed = 0.027f;
        b.systemCapitulationLimit = 0.028f;
        return b;
    }

    /** 一个“添加民族精神”结果，数值取自 b（开局/原生事件的复制来源），规则与组另给。 */
    static Event_Outcome_AddNationalSpirit outcome(CivBonus_GameData b, int rule, String group) {
        Event_Outcome_AddNationalSpirit o = new Event_Outcome_AddNationalSpirit();
        o.systemStability = b.systemStability;
        o.systemWarSupport = b.systemWarSupport;
        o.systemFactorySpeed = b.systemFactorySpeed;
        o.systemMilitaryOutput = b.systemMilitaryOutput;
        o.systemConsumerGoods = b.systemConsumerGoods;
        o.systemSupplyUse = b.systemSupplyUse;
        o.systemTrainingSpeed = b.systemTrainingSpeed;
        o.systemCapitulationLimit = b.systemCapitulationLimit;
        o.systemExportShare = 0.031f;
        o.systemSpiritRule = rule;
        o.systemSpiritGroup = group;
        o.statAura = "aura";
        return o;
    }

    static double[] acc(Civilization civ) {
        Save_Civ_GameData d = civ.civGameData;
        return new double[] {d.fModifier_PopGrowth, d.fModifier_EconomyGrowth, d.fModifier_IncomeTaxation,
                d.fModifier_IncomeProduction, d.fModifier_Research, d.fModifier_MilitaryUpkeep, d.fModifier_AttackBonus,
                d.fModifier_DefenseBonus, d.fModifier_MovementPoints};
    }

    static void allNear(double[] got, double[] want, String label) {
        for (int i = 0; i < want.length; i++) near(got[i], want[i], label + "[" + i + "]");
    }

    static double[] times(CivBonus_GameData b, double k) {
        return new double[] {b.fModifier_PopGrowth * k, b.fModifier_EconomyGrowth * k, b.fModifier_IncomeTaxation * k,
                b.fModifier_IncomeProduction * k, b.fModifier_Research * k, b.fModifier_MilitaryUpkeep * k,
                b.fModifier_AttackBonus * k, b.fModifier_DefenseBonus * k, b.fModifier_MovementPoints * k};
    }

    static double[] zero() {
        return new double[9];
    }

    /** 全部精神 8 个 system* 字段之和（SpiritRules.extra 实时求和的来源）。 */
    static double[] system(Civilization civ) {
        double[] sum = new double[8];
        for (int i = 0; i < civ.getBonusesSize(); i++) {
            CivBonus_GameData b = civ.getBonus(i);
            double[] v = {b.systemStability, b.systemWarSupport, b.systemFactorySpeed, b.systemMilitaryOutput,
                    b.systemConsumerGoods, b.systemSupplyUse, b.systemTrainingSpeed, b.systemCapitulationLimit};
            for (int k = 0; k < 8; k++) sum[k] += v[k];
        }
        return sum;
    }

    static CivBonus_GameData find(Civilization civ, String tag) {
        for (int i = 0; i < civ.getBonusesSize(); i++) if (tag.equals(civ.getBonus(i).sTag)) return civ.getBonus(i);
        return null;
    }

    /** 走原生事件路径：pending 设为添加结果，再 addNewBonus。 */
    static boolean addVia(Civilization civ, CivBonus_GameData b, int rule, String group) {
        SpiritRules.pending = outcome(b, rule, group);
        try {
            return civ.addNewBonus(b);
        } finally {
            SpiritRules.pending = null;
        }
    }

    // ------------------------------------------------------------ KR 定义表
    static final String TABLE = "{\"focuses\":true,\"ideas\":{"
            + "\"T_all\":[\"全数值\",{\"stability\":0.01,\"support\":0.02,\"construction\":0.03,\"output\":0.04,\"goods\":0.05,"
            + "\"supply\":0.06,\"training\":0.07,\"surrender\":0.08,\"attack\":0.09,\"defense\":0.1,\"research\":0.11}],"
            + "\"L_1\":[\"梯一\",{\"attack\":0.1,\"group\":\"L\"}],\"L_2\":[\"梯二\",{\"attack\":0.2,\"group\":\"L\"}],"
            + "\"L_3\":[\"梯三\",{\"attack\":0.3,\"group\":\"L\"}],\"S_a\":[\"叠加甲\",{\"defense\":0.2}],"
            + "\"S_b\":[\"叠加乙\",{\"defense\":0.4}],\"P_1\":[\"永久\",{\"research\":0.05}],\"P_2\":[\"限时\",{\"research\":0.07}]}}";

    static int tables;

    /** 装入一份 CONTENT.json 作为当前剧本的定义表；每次换一个剧本标签，使 KrIdeas400s8 重新读取。 */
    static void useTable(String json) throws Exception {
        String tag = "tbl" + (++tables);
        Path file = root.resolve("Internal/map/Earth/scenarios/" + tag + "/" + tag + "_CONTENT.json");
        Files.createDirectories(file.getParent());
        Files.write(file, json.getBytes("UTF-8"));
        selectScenario(tag, true);
    }

    static void selectScenario(String tag, boolean internal) {
        Game_Scenarios s = CFG.game.scenarios;
        s.lScenarios_TagsList.clear();
        s.isInternal.clear();
        s.lScenarios_TagsList.add(tag);
        s.isInternal.add(internal);
        CFG.game.scenarioId = 0;
    }

    // ------------------------------------------------------------ 测试
    /** 规则 0..3：加后删能还原全部修饰值；再各验证规则本身的去重/叠加/刷新/同组替换。 */
    static void rules(boolean viaOutcome) {
        String how = viaOutcome ? "原生结果" : "直接";
        for (int rule = 0; rule <= 3; rule++) {
            reset();
            Civilization civ = CFG.game.getCiv(1);
            CivBonus_GameData one = bonus("tag_a", "甲");
            check(viaOutcome ? addVia(civ, one, rule, "G") : addBare(civ, one, rule, "G"), how + " 规则" + rule + " 加入");
            allNear(acc(civ), times(one, 1), how + " 规则" + rule + " 单次累加");
            // 第二次：同 tag 的新对象
            CivBonus_GameData two = bonus("tag_a", "甲");
            if (viaOutcome) addVia(civ, two, rule, "G"); else addBare(civ, two, rule, "G");
            int size = civ.getBonusesSize();
            if (rule == 1) {
                check(size == 2, how + " 规则1 不去重，应叠加两条");
                allNear(acc(civ), times(one, 2), how + " 规则1 叠加两次");
            } else if (rule == 2) {
                check(size == 1 && civ.getBonus(0) == one, how + " 规则2 同 tag 只刷新旧条目");
                allNear(acc(civ), times(one, 1), how + " 规则2 不重复累加");
            } else {
                check(size == 1 && civ.getBonus(0) == two, how + " 规则" + rule + " 同 tag 替换为新条目");
                allNear(acc(civ), times(two, 1), how + " 规则" + rule + " 替换后只剩一份");
            }
            if (rule == 3) {
                CivBonus_GameData other = bonus("tag_b", "乙");
                if (viaOutcome) addVia(civ, other, 3, "G"); else addBare(civ, other, 3, "G");
                check(civ.getBonusesSize() == 1 && civ.getBonus(0) == other, how + " 规则3 同组不同 tag 也被替换");
                allNear(acc(civ), times(other, 1), how + " 规则3 同组替换后累加");
            }
            // 全部删掉应还原
            SpiritRules.removeName(civ, "甲");
            SpiritRules.removeName(civ, "乙");
            check(civ.getBonusesSize() == 0, how + " 规则" + rule + " 删净后列表为空");
            allNear(acc(civ), zero(), how + " 规则" + rule + " 加后删还原");
            double[] sys = system(civ);
            for (double v : sys) near(v, 0, how + " 规则" + rule + " system 还原");
        }
    }

    static boolean addBare(Civilization civ, CivBonus_GameData b, int rule, String group) {
        b.systemSpiritRule = rule;
        b.systemSpiritGroup = group;
        return civ.addNewBonus(b);
    }

    /** P1：事件期间（pending 为非添加结果、带 0）调 Kr398g.spirit，8 个 system* 保留；开局复制路径不变。 */
    static void p1() throws Exception {
        useTable(TABLE);
        reset();
        selectScenario("tbl" + tables, true);
        Civilization civ = CFG.game.getCiv(1);
        Event_Outcome_RemoveNationalSpirit foreign = new Event_Outcome_RemoveNationalSpirit();
        foreign.systemSpiritRule = 0;
        foreign.systemSpiritGroup = null;
        SpiritRules.pending = foreign; // 全 0 数值、规则 0、组空，与事件执行期间的 pending 相同
        Kr398g.spirit(1, "T_all", 0, false);
        SpiritRules.pending = null;
        CivBonus_GameData b = find(civ, "kr171g/T_all");
        check(b != null, "P1 精神已添加");
        near(b.systemStability, 0.01, "P1 stability");
        near(b.systemWarSupport, 0.02, "P1 support");
        near(b.systemFactorySpeed, 0.03, "P1 construction");
        near(b.systemMilitaryOutput, 0.04, "P1 output");
        near(b.systemConsumerGoods, 0.05, "P1 goods");
        near(b.systemSupplyUse, 0.06, "P1 supply");
        near(b.systemTrainingSpeed, -0.07, "P1 training（取负）");
        near(b.systemCapitulationLimit, 0.08, "P1 surrender");
        near(b.fModifier_AttackBonus, 0.09, "P1 attack");
        near(b.fModifier_DefenseBonus, 0.1, "P1 defense");
        near(b.fModifier_Research, 0.11, "P1 research");
        check(b.systemSpiritRule == 0 && "".equals(b.systemSpiritGroup), "P1 未设置时规则 0、组空");
        // 调用方设了规则与组，pending 为非添加结果：保留调用方的值（含越界规则夹取）
        CivBonus_GameData keep = bonus("keep", "保留");
        keep.systemSpiritRule = 3;
        keep.systemSpiritGroup = " Z ";
        SpiritRules.pending = foreign;
        civ.addNewBonus(keep);
        SpiritRules.pending = null;
        check(keep.systemSpiritRule == 3 && "Z".equals(keep.systemSpiritGroup), "P1 保留调用方的规则 3 与组（去空白）");
        near(keep.systemStability, 0.021, "P1 保留调用方 systemStability");
        CivBonus_GameData clamp = bonus("clamp", "夹取");
        clamp.systemSpiritRule = 9;
        civ.addNewBonus(clamp);
        check(clamp.systemSpiritRule == 3, "P1 规则夹到 3");
        clamp = bonus("clamp2", "夹取2");
        clamp.systemSpiritRule = -4;
        civ.addNewBonus(clamp);
        check(clamp.systemSpiritRule == 0, "P1 规则夹到 0");
        // 开局复制路径：pending 是添加结果，数值/规则/组以结果为准，覆盖调用方
        reset();
        civ = CFG.game.getCiv(1);
        CivBonus_GameData opening = bonus("kr_open", "开局");
        CivBonus_GameData source = bonus("src", "来源");
        source.systemStability = 0.5f;
        source.systemTrainingSpeed = -0.4f;
        Event_Outcome_AddNationalSpirit out = outcome(source, 2, "OG");
        opening.systemStability = 0.0f;
        opening.systemSpiritRule = 3;
        opening.systemSpiritGroup = "other";
        SpiritRules.pending = out;
        civ.addNewBonus(opening);
        SpiritRules.pending = null;
        near(opening.systemStability, 0.5, "开局复制 stability");
        near(opening.systemTrainingSpeed, -0.4, "开局复制 training");
        near(opening.systemExportShare, 0.031, "开局复制 exportShare");
        check(opening.systemSpiritRule == 2 && "OG".equals(opening.systemSpiritGroup), "开局复制 规则与组以结果为准");
        check("aura".equals(opening.statAura), "开局复制 statAura");
    }

    /** 开局复制路径的稳定快照（候选与基线逐行比较，必须一致）。 */
    static void openingSnapshot() {
        reset();
        Civilization civ = CFG.game.getCiv(1);
        for (int rule = 0; rule <= 3; rule++) {
            CivBonus_GameData b = bonus("kr_open" + rule, "开局" + rule);
            CivBonus_GameData src = bonus("s", "s");
            src.systemStability = 0.1f * (rule + 1);
            src.systemSupplyUse = -0.05f * rule;
            SpiritRules.pending = outcome(src, rule, rule % 2 == 0 ? "grp" : null);
            civ.addNewBonus(b);
            SpiritRules.pending = null;
            System.out.println("snapshot rule=" + rule + " rule'=" + b.systemSpiritRule + " group=" + b.systemSpiritGroup
                    + " stab=" + b.systemStability + " sup=" + b.systemSupplyUse + " export=" + b.systemExportShare
                    + " aura=" + b.statAura + " turns=" + b.iTurnsLeft + " tick=" + b.systemSpiritTickTurn
                    + " n=" + civ.getBonusesSize());
        }
        System.out.println("snapshot acc=" + java.util.Arrays.toString(acc(civ)));
    }

    /** 序列化往返后再 update 不重复累加。 */
    static void serialization() throws Exception {
        reset();
        Civilization civ = CFG.game.getCiv(1);
        CivBonus_GameData forever = bonus("kr_forever", "永久");
        CivBonus_GameData timed = bonus("timed", "限时");
        timed.iTurnsLeft = 3;
        CivBonus_GameData stacked = bonus("kr_stack", "叠加");
        civ.addNewBonus(forever);
        addBare(civ, timed, 0, "");
        addBare(civ, stacked, 1, "");
        double[] before = acc(civ);
        allNear(before, times(forever, 3), "序列化前累加");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(new ArrayList<CivBonus_GameData>(civ.civGameData.lBonuses));
            out.writeObject(before);
        }
        List<CivBonus_GameData> loaded;
        double[] loadedAcc;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            @SuppressWarnings("unchecked") List<CivBonus_GameData> list = (List<CivBonus_GameData>) in.readObject();
            loaded = list;
            loadedAcc = (double[]) in.readObject();
        }
        // 读档：新 Civilization，列表与累加器随档恢复（读档本身不再经过 sysAddNewBonusOriginal）
        Civilization again = new Civilization(1, "RUS");
        again.civGameData.lBonuses = new java.util.concurrent.CopyOnWriteArrayList<CivBonus_GameData>(loaded);
        Save_Civ_GameData d = again.civGameData;
        d.fModifier_PopGrowth = (float) loadedAcc[0];
        d.fModifier_EconomyGrowth = (float) loadedAcc[1];
        d.fModifier_IncomeTaxation = (float) loadedAcc[2];
        d.fModifier_IncomeProduction = (float) loadedAcc[3];
        d.fModifier_Research = (float) loadedAcc[4];
        d.fModifier_MilitaryUpkeep = (float) loadedAcc[5];
        d.fModifier_AttackBonus = (float) loadedAcc[6];
        d.fModifier_DefenseBonus = (float) loadedAcc[7];
        d.fModifier_MovementPoints = (float) loadedAcc[8];
        CFG.game.civs[1] = again;
        Game_Calendar.TURN_ID = 100;
        again.updateBonuses();
        again.updateBonuses();
        allNear(acc(again), before, "往返后同回合 update 不重复累加");
        check(again.getBonusesSize() == 3, "往返后三条精神仍在");
        Game_Calendar.TURN_ID = 101;
        again.updateBonuses();
        Game_Calendar.TURN_ID = 102;
        again.updateBonuses();
        allNear(acc(again), before, "往返后跨回合 update 不重复累加（限时精神还剩 1 回合）");
        Game_Calendar.TURN_ID = 103;
        again.updateBonuses();
        check(again.getBonusesSize() == 2, "往返后限时精神恰好在第 3 回合到期");
        double[] want = times(forever, 2);
        allNear(acc(again), want, "到期后只扣一次");
    }

    /** removeName：同名两条、找不到、tag: 前缀。 */
    static void removeName() {
        reset();
        Civilization civ = CFG.game.getCiv(1);
        civ.addNewBonus(bonus("t1", "同名"));
        civ.addNewBonus(bonus("t2", "同名"));
        civ.addNewBonus(bonus("t3", "别名"));
        civ.addNewBonus(bonus("", "无标签"));
        SpiritRules.removeName(civ, "同名");
        check(civ.getBonusesSize() == 2 && find(civ, "t3") != null, "同名两条全部删除");
        check(SystemEvents.lines.isEmpty(), "命中时不写日志");
        SpiritRules.removeName(civ, "不存在");
        check(civ.getBonusesSize() == 2, "找不到时无操作");
        check(SystemEvents.lines.size() == 1 && SystemEvents.lines.get(0).contains("不存在")
                && SystemEvents.lines.get(0).contains("RUS"), "找不到时写一行日志（含名称与国家）：" + SystemEvents.lines);
        SpiritRules.removeName(civ, "  ");
        SpiritRules.removeName(civ, null);
        check(SystemEvents.lines.size() == 1, "空名称静默无操作，行为不变");
        civ.addNewBonus(bonus("kr_x", "同名甲"));
        civ.addNewBonus(bonus("kr_x", "同名乙"));
        civ.addNewBonus(bonus("kr_xy", "前缀不算"));
        SpiritRules.removeName(civ, "tag:kr_x");
        check(find(civ, "kr_x") == null && find(civ, "kr_xy") != null && find(civ, "t3") != null, "tag: 精确匹配，同 tag 全删，前缀相近的不动");
        check(SystemEvents.lines.size() == 1, "tag: 命中不写日志");
        SpiritRules.removeName(civ, "tag:kr_nope");
        check(SystemEvents.lines.size() == 2, "tag: 找不到写日志");
        int before = civ.getBonusesSize();
        SpiritRules.removeName(civ, "tag:");
        SpiritRules.removeName(civ, "tag:  ");
        check(civ.getBonusesSize() == before && SystemEvents.lines.size() == 4, "tag: 后为空不匹配任何精神（含无标签精神）");
        SpiritRules.removeName(civ, "tag:t3");
        check(find(civ, "t3") == null, "tag:t3 删除");
        double[] sum = acc(civ);
        check(civ.getBonusesSize() == 2, "剩余两条");
        allNear(sum, new double[] {0.011 * 2, 0.012 * 2, -0.013 * 2, 0.014 * 2, 0.015 * 2, -0.016 * 2, 0.017 * 2, 0.018 * 2, 0.019 * 2},
                "删除后累加器只剩剩余两条");
        // 规则 0 同 tag 替换后 tag: 也能一次删净
        reset();
        civ = CFG.game.getCiv(2);
        civ.addNewBonus(bonus("dupe", "甲"));
        SpiritRules.removeName(civ, "tag:dupe");
        check(civ.getBonusesSize() == 0, "AI 国同样适用");
        allNear(acc(civ), zero(), "AI 国删除后还原");
    }

    /** P3：开局 kr_<id> 能被 KR remove 删掉；已有 kr_ 精神不会被重复添加。 */
    static void p3() throws Exception {
        useTable(TABLE);
        reset();
        selectScenario("tbl" + tables, true);
        Civilization civ = CFG.game.getCiv(1);
        CivBonus_GameData opening = bonus("kr_RUS_popular_anger", "民众的愤怒");
        civ.addNewBonus(opening);
        allNear(acc(civ), times(opening, 1), "P3 开局精神累加");
        Kr398g.spirit(1, "RUS_popular_anger", 0, true);
        check(civ.getBonusesSize() == 0, "P3 KR remove 删掉了开局 kr_ 精神");
        allNear(acc(civ), zero(), "P3 删除后还原");
        check(Double.valueOf(0.0).equals(Kr398g.state(1).values.get("idea/RUS_popular_anger")), "P3 状态镜像 idea/<id> = 0");
        // 同 id 同时存在 kr_ 与 kr171g/ 两条：remove 删净
        civ.addNewBonus(bonus("kr_Both", "甲"));
        civ.addNewBonus(bonus("kr171g/Both", "乙"));
        Kr398g.spirit(1, "Both", 0, true);
        check(civ.getBonusesSize() == 0, "P3 两种 tag 同时命中时 remove 全部删净");
        allNear(acc(civ), zero(), "P3 两条删净后还原");
        // 已有开局 kr_T_all：重加不新增（匹配到已有），数值不重复累加
        CivBonus_GameData exist = bonus("kr_T_all", "开局全数值");
        civ.addNewBonus(exist);
        double[] before = acc(civ);
        Kr398g.spirit(1, "T_all", 0, false);
        check(civ.getBonusesSize() == 1 && civ.getBonus(0) == exist, "P3 已有开局 kr_ 精神时重加不新建");
        allNear(acc(civ), before, "P3 重加不重复累加");
        check(Double.valueOf(1.0).equals(Kr398g.state(1).values.get("idea/T_all")), "P3 重加后状态镜像为 1");
        // 删除不存在的 id：静默（不写日志、不弹窗）
        SystemEvents.lines.clear();
        Kr398g.spirit(1, "never_added", 0, true);
        check(SystemEvents.lines.isEmpty(), "P3 删除不存在的 id 保持静默（与原行为一致）");
    }

    /** P2：定义表缺 id 写日志不弹窗；表来自剧本 CONTENT.json；无 ideas 时回到空配置。 */
    static void p2() throws Exception {
        reset();
        // 没有 ideas：沿用旧的空配置
        String empty = "{\"focuses\":true}";
        useTable(empty);
        check(ScenarioContent398j.get().contains("\"ideas\":{}"), "P2 无 ideas 回到空配置");
        Kr398g.spirit(1, "T_all", 0, false);
        check(CFG.game.getCiv(1).getBonusesSize() == 0, "P2 无定义时不添加");
        check(SystemEvents.lines.size() == 1 && SystemEvents.lines.get(0).contains("T_all")
                && SystemEvents.lines.get(0).contains("RUS"), "P2 缺定义写一行日志（含 id 与国家）：" + SystemEvents.lines);
        // 有 ideas：同一份配置每次返回同一个 String 对象（Kr398g.data 靠同一性判断重解析）
        useTable(TABLE);
        String a = ScenarioContent398j.get();
        String b = ScenarioContent398j.get();
        check(a == b && a.contains("\"T_all\""), "P2 有 ideas 时返回缓存的同一个字符串");
        check(Kr398g.table("ideas").get("T_all") != null && Kr398g.table("seed") != null && Kr398g.table("spec") != null,
                "P2 配置骨架里其余表仍存在（避免空指针）");
        // 不可读 JSON、ideas 不是对象：回到空配置
        useTable("{");
        check(ScenarioContent398j.get().contains("\"ideas\":{}"), "P2 JSON 损坏回到空配置");
        useTable("{\"ideas\":[1]}");
        check(ScenarioContent398j.get().contains("\"ideas\":{}"), "P2 ideas 不是对象回到空配置");
        useTable("{\"ideas\":{}}");
        check(ScenarioContent398j.get().contains("\"ideas\":{}"), "P2 ideas 为空对象回到空配置");
        // 缺少文件
        selectScenario("no_such_scenario", true);
        check(ScenarioContent398j.get().contains("\"ideas\":{}"), "P2 缺少 CONTENT.json 回到空配置");
        // 旧读取方：focuses 仍为布尔值，带 ideas 的文件结构合法
        String raw = new String(Files.readAllBytes(root.resolve("Internal/map/Earth/scenarios/tbl2/tbl2_CONTENT.json")), "UTF-8");
        check(new com.badlogic.gdx.utils.JsonReader().parse(raw).get("focuses").isBoolean(), "P2 旧读取方仍能读到 focuses 布尔值");
    }

    /** P2：仓库里随包的 CONTENT.json：RUS_popular_anger / RUS_military_anger 可加可删，数值与开局一致。 */
    static void shipped(Path repo) throws Exception {
        reset();
        Path src = repo.resolve("assets/map/Earth/scenarios/kaissreich/kaissreich_CONTENT.json");
        Path dst = root.resolve("Internal/map/Earth/scenarios/kaissreich/kaissreich_CONTENT.json");
        Files.createDirectories(dst.getParent());
        Files.copy(src, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        selectScenario("kaissreich", true);
        Civilization civ = CFG.game.getCiv(1);
        Kr398g.spirit(1, "RUS_popular_anger", 0, false);
        Kr398g.spirit(1, "RUS_military_anger", 0, false);
        CivBonus_GameData popular = find(civ, "kr171g/RUS_popular_anger");
        CivBonus_GameData military = find(civ, "kr171g/RUS_military_anger");
        check(popular != null && military != null, "随包定义表可添加两个精神");
        near(popular.systemStability, -0.06, "随包 RUS_popular_anger stability");
        near(military.systemWarSupport, -0.06, "随包 RUS_military_anger support");
        check("民众的愤怒".equals(popular.sName) && "军队的愤怒".equals(military.sName), "随包名称为开局中文名");
        Kr398g.spirit(1, "RUS_popular_anger", 0, true);
        Kr398g.spirit(1, "RUS_military_anger", 0, true);
        check(civ.getBonusesSize() == 0, "随包精神可被 KR remove 删掉");
    }

    /** P4：梯子 1->2->3 只剩最高级，修饰值等于单级；叠加型不分组；开局同组旧级被替换。 */
    static void p4() throws Exception {
        useTable(TABLE);
        reset();
        selectScenario("tbl" + tables, true);
        Civilization civ = CFG.game.getCiv(1);
        Kr398g.spirit(1, "L_1", 0, false);
        check(civ.getBonusesSize() == 1, "P4 一级加入");
        Kr398g.spirit(1, "L_2", 0, false);
        check(civ.getBonusesSize() == 1 && find(civ, "kr171g/L_2") != null, "P4 二级原子替换一级");
        Kr398g.spirit(1, "L_3", 0, false);
        check(civ.getBonusesSize() == 1 && find(civ, "kr171g/L_3") != null, "P4 三级原子替换二级");
        CivBonus_GameData top = find(civ, "kr171g/L_3");
        check("L".equals(top.systemSpiritGroup) && top.systemSpiritRule == 3, "P4 新精神写组并令规则 3");
        near(acc(civ)[6], 0.3, "P4 修饰值等于单级（attack 0.3）");
        near(system(civ)[0], 0, "P4 无其它精神残留");
        Kr398g.spirit(1, "L_3", 0, true);
        check(civ.getBonusesSize() == 0, "P4 删除后清空");
        allNear(acc(civ), zero(), "P4 删除后还原");
        // 叠加型：不分组，可并存
        Kr398g.spirit(1, "S_a", 0, false);
        Kr398g.spirit(1, "S_b", 0, false);
        check(civ.getBonusesSize() == 2, "P4 叠加型不分组，并存");
        near(acc(civ)[7], 0.6, "P4 叠加型数值相加");
        check(find(civ, "kr171g/S_a").systemSpiritRule == 0 && "".equals(find(civ, "kr171g/S_a").systemSpiritGroup), "P4 叠加型规则 0、组空");
        Kr398g.spirit(1, "S_a", 0, true);
        Kr398g.spirit(1, "S_b", 0, true);
        // 开局 kr_L_1（未写组，不属于事件添加）+ 事件加 L_2：补写组后被替换
        CivBonus_GameData opening = bonus("kr_L_1", "开局梯一");
        opening.fModifier_AttackBonus = 0.1f;
        civ.addNewBonus(opening);
        Kr398g.spirit(1, "L_2", 0, false);
        check(civ.getBonusesSize() == 1 && find(civ, "kr171g/L_2") != null && find(civ, "kr_L_1") == null, "P4 开局同组旧级被替换");
        near(acc(civ)[6], 0.2, "P4 开局旧级替换后修饰值等于单级");
        // 开局同国无重复：无同组旧级时不影响
        reset();
        selectScenario("tbl" + tables, true);
        civ = CFG.game.getCiv(1);
        civ.addNewBonus(bonus("kr_unrelated", "无关"));
        Kr398g.spirit(1, "L_1", 0, false);
        check(civ.getBonusesSize() == 2, "P4 与同组无关的开局精神不受影响");
    }

    /** P6：永久精神重加 days>0 仍永久；限时精神重加 days=0 不变永久；days>0 取 max；数值不重复累加。 */
    static void p6() throws Exception {
        useTable(TABLE);
        reset();
        selectScenario("tbl" + tables, true);
        Civilization civ = CFG.game.getCiv(1);
        Kr398g.spirit(1, "P_1", 0, false);
        CivBonus_GameData forever = find(civ, "kr171g/P_1");
        check(forever.iTurnsLeft <= 0, "P6 days=0 新建为永久");
        double[] before = acc(civ);
        Kr398g.spirit(1, "P_1", 30, false);
        check(forever.iTurnsLeft <= 0, "P6 永久精神重加 days>0 仍永久，iTurnsLeft=" + forever.iTurnsLeft);
        check(civ.getBonusesSize() == 1, "P6 不新增");
        allNear(acc(civ), before, "P6 永久精神重加不重复累加");
        Kr398g.spirit(1, "P_2", 30, false);
        CivBonus_GameData timed = find(civ, "kr171g/P_2");
        check(timed.iTurnsLeft == 10, "P6 days=30 -> 10 回合");
        timed.iEndYear = 1925;
        double[] mid = acc(civ);
        Kr398g.spirit(1, "P_2", 0, false);
        check(timed.iTurnsLeft == 10 && timed.iEndYear == 1925, "P6 限时精神重加 days=0 不改 iTurnsLeft / iEndYear");
        Kr398g.spirit(1, "P_2", 6, false);
        check(timed.iTurnsLeft == 10, "P6 days>0 取 max(现有, 新值)：新值更小则不变");
        Kr398g.spirit(1, "P_2", 60, false);
        check(timed.iTurnsLeft == 20, "P6 days=60 -> 20 回合，刷新为较大值，iTurnsLeft=" + timed.iTurnsLeft);
        check(timed.iEndYear == 1925, "P6 刷新不动 iEndYear");
        allNear(acc(civ), mid, "P6 限时精神重加不重复累加");
        check(civ.getBonusesSize() == 2, "P6 始终两条");
        check(Double.valueOf(1.0).equals(Kr398g.state(1).values.get("idea/P_2")), "P6 状态镜像 1");
    }

    /** 计时边界（P7）：玩家国与 AI 国用同一夹具；同回合添加不多活一回合。 */
    static void timing() {
        for (int civId = 1; civId <= 2; civId++) {
            String who = civId == 1 ? "玩家国" : "AI 国";
            for (int turns = 1; turns <= 2; turns++) {
                reset();
                Civilization civ = CFG.game.getCiv(civId);
                CivBonus_GameData b = bonus("timed", "限时");
                b.iTurnsLeft = turns;
                civ.addNewBonus(b);
                check(b.systemSpiritTickTurn == 100, who + " 添加时记录当回合");
                int t0 = 100;
                // 添加后同回合 update（elapsed=0）不计时
                civ.updateBonuses();
                check(civ.getBonusesSize() == 1 && b.iTurnsLeft == turns, who + " iTurnsLeft=" + turns + " 同回合 update 不计时");
                for (int k = 1; k <= turns; k++) {
                    Game_Calendar.TURN_ID = t0 + k;
                    civ.updateBonuses();
                    boolean gone = civ.getBonusesSize() == 0;
                    check(gone == (k == turns), who + " iTurnsLeft=" + turns + " 在第 " + k + " 次回合推进后" + (gone ? "已到期" : "仍在"));
                }
                allNear(acc(civ), zero(), who + " 到期后累加器还原");
            }
            // iEndYear：当年不删，次年删
            for (int ahead = 0; ahead <= 1; ahead++) {
                reset();
                Civilization civ = CFG.game.getCiv(civId);
                CivBonus_GameData b = bonus("year", "限年");
                b.iEndYear = 1920 + ahead;
                civ.addNewBonus(b);
                Game_Calendar.currentYear = 1920;
                civ.updateBonuses();
                check(civ.getBonusesSize() == 1, who + " iEndYear=" + (1920 + ahead) + " 在 1920 年仍在");
                Game_Calendar.currentYear = 1920 + ahead;
                Game_Calendar.TURN_ID = 101;
                civ.updateBonuses();
                check(civ.getBonusesSize() == 1, who + " iEndYear 当年仍在");
                Game_Calendar.currentYear = 1921 + ahead;
                Game_Calendar.TURN_ID = 102;
                civ.updateBonuses();
                check(civ.getBonusesSize() == 0, who + " iEndYear 次年被删");
            }
            // P8：跳过若干回合没有 update（elapsed>1）按实际回合数扣减，到期不会晚
            reset();
            Civilization civ = CFG.game.getCiv(civId);
            CivBonus_GameData b = bonus("skip", "跳回合");
            b.iTurnsLeft = 5;
            civ.addNewBonus(b);
            Game_Calendar.TURN_ID = 103;
            civ.updateBonuses();
            check(b.iTurnsLeft == 2, who + " 跳 3 回合后 iTurnsLeft 5 -> 2");
            Game_Calendar.TURN_ID = 110;
            civ.updateBonuses();
            check(civ.getBonusesSize() == 0, who + " 跳过多于剩余回合时直接到期");
        }
    }

    public static void main(String[] args) throws Exception {
        root = Files.createTempDirectory("aoc2-v399s8-files");
        Gdx.files = new HostFiles(root);
        if (args.length > 1 && args[1].equals("baseline")) {
            openingSnapshot();
            return;
        }
        Path repo = Path.of(args[0]);
        rules(false);
        rules(true);
        p1();
        serialization();
        removeName();
        p2();
        shipped(repo);
        p3();
        p4();
        p6();
        timing();
        openingSnapshot();
        System.out.println("OK checks=" + checks);
    }
}
