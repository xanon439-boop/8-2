package age.of.civilizations2.jakowski.lukasz;

/**
 * v399s6f：手动合同专用评分（仅 static 方法，不改动 SubjectTrade399s.score 与自动贸易行为）。
 */
final class TradeScore400s6f {
    static final double ZERO_WORK_BONUS = 1e9;

    private TradeScore400s6f() {}

    static double score(double gain, int work) {
        if (work > 0) return gain / work;
        return gain > 1e-8 ? ZERO_WORK_BONUS + gain : gain;
    }
}
