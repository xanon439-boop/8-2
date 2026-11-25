package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * AI 工业规划（v291 建立，v292 重写）。类名、State 的序列化字段与 serialVersionUID 保持不变，旧档可直接读取。
 *
 * v292 修正：
 *  - 船坞、储油罐先于工厂排单，避免工厂把空闲民工抢光；
 *  - 完工预测使用实际的工厂可用民工（labor 的 factoryBuild + idle）与每项工程自身的人数上限；
 *  - 备战倒计时使用游戏自身的每回合天数与月天数；
 *  - 预测新增工厂时按占领区 0.4 权重计；
 *  - 无新项目可建时按剩余能力放宽维修上限；
 *  - 旧档首次升级时按剩余备战期折算目标，不再一律“民工翻倍、军工三倍”；
 *  - 排单时候选地点只排序一次、民工只结算一次，减少大国的重复扫描；
 *  - 本回合开工数不会被同回合第二次规划覆盖，并通过 autoStatus 显示。
 *
 * v299：开工类型改为钢铁雄心4 式两阶段（先民工后军工），军工比例随经济法案变化；
 *       goalCivil/goalMilitary 仅为兼容旧档保留，不再参与决策。
 */
final class IndustrialPlan291 {
    private IndustrialPlan291() {}

    static final class State implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        double baseCivil;
        double baseMilitary;
        int goalCivil;
        int goalMilitary;
        String lastNotice = "";
        int policyTurn = -1;
        int preparedTurn = -1;
        int startTurn;
        String status = "";
        /** v292 新增：0 表示 v291 建立的旧状态 */
        int planVersion;
        int startedTurn;
        int startedThisTurn;
        int startedCivil;
        int startedMilitary;
    }

    static final int VERSION = 292;
    private static final double ONE_WORKER = 0.9999999;
    private static final int CREW = 15;

    static void beforeWork(int civ) {
        beforeWork(civ, IndustryRules.controlled(civ));
    }

    static void beforeWork(int civ, List sites) {
        try {
            SlotRules292.update(civ, sites);
        } catch (RuntimeException ex) {
            // 槽位增长失败不影响施工结算
        }
        try {
            Autonomy292.update(civ);
        } catch (RuntimeException ex) {
            // 自治度计算失败不影响施工结算
        }
        if (IndustrySettlement.workTurn() == Game_Calendar.currentTurn()) plan(civ, sites, false);
    }

    static void run(int civ, List sites) {
        plan(civ, sites, true);
    }

    // ------------------------------------------------------------------ 日历

    private static int[] monthDays() {
        int[] d = new int[12];
        for (int m = 1; m <= 12; m++) {
            int v;
            try {
                v = Game_Calendar.getNumOfDaysInMonth(m);
            } catch (RuntimeException ex) {
                v = 30;
            }
            d[m - 1] = v <= 0 ? 30 : v;
        }
        return d;
    }

    private static int turnDays() {
        try {
            if (CFG.gameAges != null) return Math.max(1, CFG.gameAges.getAge_TurnDays(Game_Calendar.CURRENT_AGEID));
        } catch (RuntimeException ex) {
            // 使用默认值
        }
        return 6;
    }

    /** 距 1940-01-01 还剩多少回合（按游戏自身日历）。 */
    static int turnsToWar() {
        return PlanMath292.turnsUntil(Game_Calendar.currentYear, Game_Calendar.currentMonth, Game_Calendar.currentDay,
                PlanMath292.WAR_YEAR, turnDays(), monthDays());
    }

    // ------------------------------------------------------------------ 状态

    static State state(int civ) {
        IndustryRules$Country country = IndustryRules.country(civ);
        State s = country.industrialPlan291;
        int turn = Game_Calendar.currentTurn();
        if (s == null) {
            s = new State();
            s.baseCivil = IndustryRules.factories(civ, false);
            s.baseMilitary = IndustryRules.factories(civ, true);
            s.startTurn = turn;
            setGoals(s, turnsToWar());
            s.planVersion = VERSION;
            country.industrialPlan291 = s;
        } else if (s.planVersion < VERSION) {
            // v291 旧状态：按建立时剩余的备战期重新折算目标（基线保留）
            int leftAtStart = turnsToWar() + Math.max(0, turn - s.startTurn);
            setGoals(s, leftAtStart);
            if (s.status == null) s.status = "";
            if (s.lastNotice == null) s.lastNotice = "";
            s.planVersion = VERSION;
        }
        return s;
    }

    private static void setGoals(State s, int turnsLeftAtStart) {
        double f = PlanMath292.programFraction(turnsLeftAtStart, PlanMath292.programTurns(turnDays(), monthDays()));
        s.goalCivil = PlanMath292.goalCivil(s.baseCivil, f);
        s.goalMilitary = PlanMath292.goalMilitary(s.baseMilitary, f);
    }

    static void notice(int civ, State s, String text) {
        s.status = text;
        s.lastNotice = text;
    }

    /** 供工业面板显示：AI 国家返回本回合规划状态；玩家国家返回建厂建议 + 原状态原因。 */
    static String statusFor(int civ) {
        try {
            if (!AiIndustrialGrowth285.computer(civ)) return playerStatus(civ);
            State s = IndustryRules.country(civ).industrialPlan291;
            if (s == null || s.status == null || s.status.length() == 0) return null;
            return "AI规划：" + s.status;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 玩家（v300）

    /** 玩家国家的简化预测：现有工厂加上在建工程（不估完工时间）。 */
    private static Forecast playerForecast(int civ) {
        Forecast f = new Forecast();
        f.strength = ConstructionCalendar.strength(civ);
        f.perWorker = ConstructionCalendar.industrialOutput(civ, f.strength, 1.0);
        f.turnsToWar = turnsToWar();
        f.war = CFG.game.getCiv(civ).isAtWar();
        f.civil = IndustryRules.factories(civ, false);
        f.military = IndustryRules.factories(civ, true);
        f.projCivil = f.civil;
        f.projMilitary = f.military;
        for (Object o : IndustryRules.controlled(civ)) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            if (s.job == null || s.job.controller != civ) continue;
            if (s.job.kind == 0) f.projCivil += 1; else if (s.job.kind == 1) f.projMilitary += 1;
        }
        f.law = law(civ);
        f.payback = Ai311.armTurns(civ, f.turnsToWar, PlanMath292.armTurns(turnDays()));
        f.yearTarget = IndustrialMobilization289.militaryTarget(Game_Calendar.currentYear, Game_Calendar.currentMonth, false);
        return f;
    }

    /**
     * 玩家同时勾选“自动民工”“自动军工”时，下一项建什么（0 民工，1 军工）。
     * 原来是民工、军工严格轮流；现在按与 AI 相同的两阶段规则。出错时退回轮流。
     */
    static int playerNext(int civ) {
        try {
            if (IndustryRules.factories(civ, false) < 1.0) return 0;
            Forecast f = playerForecast(civ);
            return PlanMath292.choose(f.projCivil, f.projMilitary, f.turnsToWar, f.war, f.payback, f.law, f.yearTarget);
        } catch (RuntimeException ex) {
            return IndustryRules.country(civ).autoNext & 1;
        }
    }

    /** 原版状态原因（与 IndustryRules.autoStatus 的原生分支一致）。 */
    private static String nativeReason(int civ) {
        if (IndustryRules.factorySpeed(civ) <= 0.0) return "施工速度为0，等待解除修正";
        if (IndustryRules.freeWorkers(civ) < ONE_WORKER) return "无空闲民工";
        for (Object o : IndustryRules.controlled(civ)) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            if (s.job == null && s.factories.size() < s.slots) return "等待可用民工或自动排单";
        }
        return "等待空闲槽位或现有工程完工";
    }

    private static String playerStatus(int civ) {
        try {
            IndustryRules$Country c = IndustryRules.country(civ);
            Forecast f = playerForecast(civ);
            String head = phaseText(f);
            if (c.autoCivil && c.autoMilitary) head = "自动建造按阶段排单 · " + head;
            else head = "建议 · " + head;
            return head + "\n" + nativeReason(civ);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 预测

    /** 一次规划内复用的预测数据。 */
    private static final class Forecast {
        double perWorker;
        double capacity;
        double strength;
        int turnsToWar;
        boolean war;
        double civil;
        double military;
        double projCivil;
        double projMilitary;
        double cumWork;
        double payback;
        int law;
        double yearTarget;

        void add(int civ, IndustryRules$Job job, double weight) {
            double rem = Math.max(0.0, ConstructionCalendar.required(job) - job.progress);
            cumWork += rem;
            double crew = Math.max(1, Math.min(CREW, job.workers));
            double t = PlanMath292.finishTurns(rem, crew, cumWork, capacity, perWorker);
            if (turnsToWar == 0 || t <= turnsToWar) {
                if (job.kind == 0) projCivil += weight; else projMilitary += weight;
            }
        }
    }

    private static Forecast forecast(int civ, Civilization c, List sites, IndustryRules$Labor labor) {
        Forecast f = new Forecast();
        f.strength = ConstructionCalendar.strength(civ);
        f.perWorker = ConstructionCalendar.industrialOutput(civ, f.strength, 1.0);
        f.capacity = Math.max(1.0, labor.factoryBuild + labor.idle);
        f.turnsToWar = turnsToWar();
        f.war = c.isAtWar();
        f.civil = IndustryRules.factories(civ, false);
        f.military = IndustryRules.factories(civ, true);
        f.law = law(civ);
        f.payback = Ai311.armTurns(civ, f.turnsToWar, PlanMath292.armTurns(turnDays()));
        f.yearTarget = IndustrialMobilization289.militaryTarget(Game_Calendar.currentYear, Game_Calendar.currentMonth, false);
        f.projCivil = f.civil;
        f.projMilitary = f.military;
        List<IndustryRules$Site> active = new ArrayList<IndustryRules$Site>();
        for (Object o : sites) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            if (s.job != null && s.job.controller == civ && s.job.kind < 2) active.add(s);
        }
        Collections.sort(active, new java.util.Comparator<IndustryRules$Site>() {
            public int compare(IndustryRules$Site a, IndustryRules$Site b) {
                return a.job.order < b.job.order ? -1 : (a.job.order == b.job.order ? 0 : 1);
            }
        });
        for (IndustryRules$Site s : active) f.add(civ, s.job, IndustryRules.occupation(s, civ));
        return f;
    }

    /**
     * 选择下一项开工的类型：0 民工，1 军工。
     * v299 改为钢铁雄心4 式两阶段：先扩民工（保留军工保底），剩余时间不足以让民工回本时转产军工；
     * 军工比例上限随经济法案变化，参战后按战时比例。原“军工工程量超过预算七成就只建军工”的规则已删除。
     */
    static int next(int civ, State st, Forecast f) {
        if (f.civil < 1.0 || IndustryRules.available(civ) < 3.0) return 0;
        return PlanMath292.choose(f.projCivil, f.projMilitary, f.turnsToWar, f.war, f.payback, f.law, f.yearTarget);
    }

    private static int law(int civ) {
        try {
            return EconomyRules.law(CFG.game.getCiv(civ));
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    private static String phaseText(Forecast f) {
        int p = PlanMath292.phase(f.turnsToWar, f.war, f.payback);
        int pct = (int) Math.round(100.0 * PlanMath292.milShare(p, f.law, f.yearTarget));
        String head;
        switch (p) {
            case PlanMath292.PHASE_WAR: head = "战时：军工目标占 " + pct + "%"; break;
            case PlanMath292.PHASE_ARM: head = "转产阶段：优先军工，至多占 " + pct + "%"; break;
            case PlanMath292.PHASE_PEACE: head = "和平维持：军工约占 " + pct + "%"; break;
            default:
                int left = (int) Math.ceil(Math.max(0.0, f.turnsToWar - f.payback));
                head = "扩张阶段：优先民工（军工保底 " + pct + "%），约 " + left + " 回合后转产";
        }
        return head + "；现有民工 " + (int) Math.round(f.civil) + " / 军工 " + (int) Math.round(f.military);
    }

    // ------------------------------------------------------------------ 排单

    private static final class Candidates {
        final List<IndustrialMobilization289$Candidate> list = new ArrayList<IndustrialMobilization289$Candidate>();
        final Set<IndustryRules$Site> rejectedCivil = new HashSet<IndustryRules$Site>();
        final Set<IndustryRules$Site> rejectedMilitary = new HashSet<IndustryRules$Site>();
    }

    private static Candidates candidates(int civ, List sites) {
        Candidates c = new Candidates();
        for (Object o : sites) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            if (s.job == null && s.factories.size() < s.slots) c.list.add(new IndustrialMobilization289$Candidate(civ, s));
        }
        Collections.sort(c.list, new IndustrialMobilization289$1());
        return c;
    }

    private static final int FAIL_NEXT = 0;
    private static final int FAIL_STOP = -1;

    /** 等同 IndustrialMobilization289.order，但候选地点只排序一次。成功返回地点，否则返回 null。 */
    private static IndustryRules$Site start(int civ, Candidates cands, int kind, boolean[] stop) {
        Set<IndustryRules$Site> rejected = kind == 0 ? cands.rejectedCivil : cands.rejectedMilitary;
        Iterator<IndustrialMobilization289$Candidate> it = cands.list.iterator();
        while (it.hasNext()) {
            IndustryRules$Site s = it.next().site;
            if (s.job != null || s.factories.size() >= s.slots) { it.remove(); continue; }
            if (rejected.contains(s)) continue;
            String r = IndustryRules.start(civ, s.province, kind, CREW);
            if (r == null) r = "";
            if (r.startsWith("已安排")) {
                if (s.job != null) s.job.automatic = Boolean.TRUE;
                it.remove();
                return s;
            }
            if (r.startsWith("资金不足") || r.startsWith("没有多余")) {
                stop[0] = true;
                return null;
            }
            rejected.add(s);
        }
        return null;
    }

    private static boolean freeSlot(List sites) {
        for (Object o : sites) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            if (s.job == null && s.factories.size() < s.slots) return true;
        }
        return false;
    }

    static void plan(int civ, List sites, boolean full) {
        if (!AiIndustrialGrowth285.computer(civ)) return;
        State st = state(civ);
        int turn = Game_Calendar.currentTurn();
        Civilization c = CFG.game.getCiv(civ);
        if (full && st.policyTurn != turn) {
            EconomyRules.ai(c);
            Advisors.ai(civ);
            DecisionsUi.ai(civ);
            st.policyTurn = turn;
        }
        boolean war = c.isAtWar();
        IndustryRules$Country country = IndustryRules.country(civ);

        for (Object o : sites) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            if (s.job != null && s.job.controller == civ && s.job.kind < 2) {
                s.job.automatic = Boolean.TRUE;
                s.job.workers = Math.max(1, Math.min(CREW, s.job.workers));
            }
        }

        if (ConstructionCalendar.industrialOutput(civ, ConstructionCalendar.strength(civ), 1.0) <= 0.0) {
            notice(civ, st, "施工速度为零：等待解除施工修正");
            return;
        }

        // 维修份额：有新项目可建时按 v291 上限；没有时把在建工程以外的能力交给维修
        double share = AiFactoryRepair.share(civ, sites, war);
        boolean canExpand = freeSlot(sites);
        country.repairShare = Math.min(share, war ? 0.35 : 0.2);
        if (!canExpand) {
            IndustryRules$Labor l = IndustryRules.labor(civ);
            double pool = l.repair + l.nativeBuild + l.factoryBuild + l.dockBuild + l.idle;
            double committed = l.nativeBuild + l.factoryBuild + l.dockBuild;
            country.repairShare = Math.min(share, PlanMath292.repairCap(false, war, pool, committed));
        }

        // 船坞与储油罐先排，避免工厂先把空闲民工占满（二者都要求至少 1 名空闲民工）
        if (full) {
            NavalRules.automaticDockyard(civ);
            FuelStorage.aiBuild(civ);
        }

        AiFactoryWork.assign(civ, sites);
        IndustryRules$Labor labor = IndustryRules.labor(civ);
        double idle = labor.idle;
        int started = 0;
        int civil = 0;
        int military = 0;
        Forecast f = forecast(civ, c, sites, labor);
        if (idle >= ONE_WORKER && canExpand) {
            Candidates cands = candidates(civ, sites);
            boolean[] stop = new boolean[1];
            while (idle >= ONE_WORKER && started < sites.size() && !cands.list.isEmpty()) {
                int kind = next(civ, st, f);
                IndustryRules$Site s = start(civ, cands, kind, stop);
                if (s == null && !stop[0]) {
                    kind = 1 - kind;
                    s = start(civ, cands, kind, stop);
                }
                if (s == null) break;
                started++;
                if (kind == 0) civil++; else military++;
                IndustryRules$Job job = s.job;
                if (job != null) {
                    double crew = ConstructionCalendar.factoryCrew(civ, f.strength, job);
                    idle -= Math.max(1.0, crew);
                    f.add(civ, job, IndustryRules.occupation(s, civ));
                } else {
                    idle -= CREW;
                }
            }
            if (started > 0) AiFactoryWork.assign(civ, sites);
        }
        st.preparedTurn = turn;

        if (st.startedTurn != turn) {
            st.startedTurn = turn;
            st.startedThisTurn = 0;
            st.startedCivil = 0;
            st.startedMilitary = 0;
        }
        st.startedThisTurn += started;
        st.startedCivil += civil;
        st.startedMilitary += military;
        Spectator.add(turn, started, civil, military);

        String reason;
        if (!freeSlot(sites)) {
            reason = "无空闲工业槽位或省份正在施工";
        } else if (IndustryRules.freeWorkers(civ) < ONE_WORKER) {
            reason = "民工已分配：工厂、消费品、修复、船坞或其他工程占用";
        } else {
            reason = "暂未开工：检查省份控制、施工条件和队列";
        }
        String goals = phaseText(f);
        String text;
        if (st.startedThisTurn > 0) {
            text = "本轮新开工 " + st.startedThisTurn + " 项（民工 " + st.startedCivil
                    + "、军工 " + st.startedMilitary + "）；" + goals
                    + (started == 0 ? "；之后：" + reason : "");
        } else {
            text = reason + "；" + goals;
        }
        notice(civ, st, text);
    }

    /** 看海模式下，每回合在系统日志写一行 AI 建厂汇总，方便观察；普通模式不写，避免刷屏。 */
    private static final class Spectator {
        static int turn = Integer.MIN_VALUE;
        static int game;
        static int countries;
        static int total;
        static int civil;
        static int military;

        static void add(int t, int started, int c, int m) {
            int g = System.identityHashCode(CFG.game);
            if (t != turn || g != game) {
                flush();
                turn = t;
                game = g;
                countries = 0;
                total = 0;
                civil = 0;
                military = 0;
            }
            if (started > 0) countries++;
            total += started;
            civil += c;
            military += m;
        }

        static void flush() {
            if (turn == Integer.MIN_VALUE || total <= 0 || !CFG.SPECTATOR_MODE) return;
            if (game != System.identityHashCode(CFG.game)) return;
            try {
                SystemEvents.log("AI 工业：第 " + turn + " 回合共 " + countries + " 国新开工 " + total
                        + " 项（民工 " + civil + "、军工 " + military + "）");
            } catch (RuntimeException ex) {
                // 忽略
            }
        }
    }
}
