package age.of.civilizations2.jakowski.lukasz;

/**
 * v292：工业规划的纯计算部分（不依赖游戏类，便于隔离测试）。
 */
final class PlanMath292 {
    private PlanMath292() {}

    static final int WAR_YEAR = 1940;
    static final int PROGRAM_START_YEAR = 1936;

    /** 用游戏自身的月天数数组（无闰年）计算某日期的序号天数。 */
    static long dayIndex(int year, int month, int day, int[] monthDays) {
        int m = Math.max(1, Math.min(12, month));
        long total = 0;
        for (int i = 0; i < 12; i++) total += monthDays[i];
        long d = (long) year * total;
        for (int i = 0; i < m - 1; i++) d += monthDays[i];
        int maxDay = monthDays[m - 1];
        d += Math.max(1, Math.min(maxDay, day)) - 1;
        return d;
    }

    /** 从当前日期到 1940-01-01 还剩多少回合（按每回合天数向上取整）。 */
    static int turnsUntil(int year, int month, int day, int toYear, int turnDays, int[] monthDays) {
        int td = Math.max(1, turnDays);
        long now = dayIndex(year, month, day, monthDays);
        long target = dayIndex(toYear, 1, 1, monthDays);
        long days = target - now;
        if (days <= 0) return 0;
        long t = (days + td - 1) / td;
        return (int) Math.min(10000L, t);
    }

    /** 1936-01-01 到 1940-01-01 的完整备战回合数。 */
    static int programTurns(int turnDays, int[] monthDays) {
        return Math.max(1, turnsUntil(PROGRAM_START_YEAR, 1, 1, WAR_YEAR, turnDays, monthDays));
    }

    /**
     * 计划开始时还剩多少比例的备战期。新开局（1936 年初）为 1；1939 年旧档约 0.25；1940 年后为 0。
     */
    static double programFraction(int turnsLeftAtStart, int programTurns) {
        if (programTurns <= 0) return 0.0;
        return Math.max(0.0, Math.min(1.0, turnsLeftAtStart / (double) programTurns));
    }

    /** 民工目标：完整备战期翻倍；剩余比例越小，增长幅度越小。 */
    static int goalCivil(double base, double fraction) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        int minAdd = f <= 0.0 ? 0 : Math.max(1, (int) Math.round(2.0 * f));
        return Math.max((int) Math.ceil(base) + minAdd, (int) Math.ceil(base * (1.0 + f)));
    }

    /** 军工目标：完整备战期三倍。 */
    static int goalMilitary(double base, double fraction) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        int minAdd = f <= 0.0 ? 0 : Math.max(1, (int) Math.round(2.0 * f));
        return Math.max((int) Math.ceil(base) + minAdd, (int) Math.ceil(base * (1.0 + 2.0 * f)));
    }

    /**
     * 单项工程的完工回合估计。
     * rem：剩余工作量；crew：该工程最多可用民工；cum：排在它之前（含它）的总剩余工作量；
     * capacity：工厂工程可用民工总数；perWorker：每名民工每回合的进度。
     */
    static double finishTurns(double rem, double crew, double cum, double capacity, double perWorker) {
        double u = Math.max(1.0e-7, perWorker);
        double own = rem / Math.max(1.0e-7, Math.max(1.0, crew) * u);
        double shared = cum / Math.max(1.0e-7, Math.max(1.0, capacity) * u);
        return Math.max(own, shared);
    }

    /** v299：和平时期各经济法案（民用经济、部分动员、战时动员、总动员）允许的军工比例上限。 */
    static final double[] PEACE_MIL_CAP = {0.25, 0.55, 0.70, 0.80};
    /** v299：参战后各经济法案的军工目标比例。 */
    static final double[] WAR_MIL_SHARE = {0.50, 0.60, 0.68, 0.75};
    /** v299：扩张阶段军工保底比例比年度比例低多少。 */
    static final double FLOOR_GAP = 0.15;
    /** v311：转产阶段允许超出经济法案上限的军工比例。 */
    static final double ARM_EXTRA = 0.15;

    static final int PHASE_WAR = 0;
    static final int PHASE_EXPAND = 1;
    static final int PHASE_ARM = 2;
    static final int PHASE_PEACE = 3;

    private static int law(int law) {
        return Math.max(0, Math.min(3, law));
    }

    /** 当前所处阶段：参战、扩张（优先民工）、转产（优先军工）、1940 年后仍未参战。 */
    static int phase(int turnsToWar, boolean war, double payback) {
        if (war) return PHASE_WAR;
        if (turnsToWar <= 0) return PHASE_PEACE;
        return turnsToWar > payback ? PHASE_EXPAND : PHASE_ARM;
    }

    /** 该阶段的军工目标比例。 */
    static double milShare(int phase, int law, double yearTarget) {
        int l = law(law);
        double cap = PEACE_MIL_CAP[l];
        switch (phase) {
            case PHASE_WAR: return WAR_MIL_SHARE[l];
            // v311：转产阶段即使法案没升，也可补到年度目标（最多比法案上限高 0.15）
            case PHASE_ARM: return Math.max(cap, Math.min(yearTarget, cap + ARM_EXTRA));
            case PHASE_PEACE: return Math.min(cap, yearTarget);
            default: return Math.max(0.0, Math.min(cap, yearTarget) - FLOOR_GAP);
        }
    }

    /**
     * v299：参照钢铁雄心4 的建厂思路选择下一项工程（0 民工，1 军工）。
     * 剩余时间足够让新民工“回本”时优先民工（只保留军工保底）；不够时转产军工，直到达到经济法案允许的比例。
     */
    static int choose(double projCivil, double projMilitary, int turnsToWar, boolean war, double payback, int law,
            double yearTarget) {
        double share = milShare(phase(turnsToWar, war, payback), law, yearTarget);
        return projMilitary + 0.5 < (projCivil + projMilitary + 1.0) * share ? 1 : 0;
    }

    /**
     * 一座新民工从开工到“回本”所需回合：建成时间 + 它新增的施工能力补回自身工程量的时间。
     */
    static double payback(double civilWork, double consumerRate, double perWorker, int crew) {
        double u = Math.max(1.0e-7, perWorker);
        return civilWork / (Math.max(0.1, 1.0 - consumerRate) * u) + civilWork / (u * Math.max(1, crew));
    }

    /** v306：钢铁雄心4 的常见做法——开战前约两年半转产军工。 */
    static final int ARM_DAYS = 913;

    /** v306：距 1940 年还剩多少回合时转产（与施工速度无关，所有国家相同）。 */
    static int armTurns(int turnDays) {
        int td = Math.max(1, turnDays);
        return (ARM_DAYS + td - 1) / td;
    }

    /**
     * 无新项目可建时放宽维修上限：在保证在建工程、原生建筑、船坞已占用民工的前提下，
     * 把其余能力交给维修。返回新的维修份额上限（0..1）。
     */
    static double repairCap(boolean canExpand, boolean war, double pool, double committed) {
        double base = war ? 0.35 : 0.2;
        if (canExpand || pool <= 0.0) return base;
        double free = Math.max(0.0, pool - Math.max(0.0, committed)) / pool;
        return Math.max(base, Math.min(1.0, free));
    }
}
