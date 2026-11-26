package age.of.civilizations2.jakowski.lukasz;

/**
 * v357：非核心领土靠顺从度变核心的速度改为按天计算，最好的情况（宽松占领法、驻军满员、抵抗度 0）也要 2 年。
 *  - 只影响“已归本国、但不是核心”的省份；战时占领区的顺从度涨速不变。
 *  - 开局的非核心领土顺从度起点也和平时一样为 50（原来开局是 75）。
 */
final class Occ357 {
    private Occ357() {}

    /** 50 → 80 共 30 点，最快系数 1.5（宽松占领法、抵抗度 0）时需要 730 天。 */
    static final double PER_DAY = 30.0 / (730.0 * 1.5);

    static double rate(double delta, boolean warOccupied) {
        if (warOccupied || !(delta > 0)) return delta;
        int days = 6;
        try {
            days = Math.max(1, CFG.gameAges.getAge_TurnDays(Game_Calendar.CURRENT_AGEID));
        } catch (RuntimeException ex) {
            days = 6;
        }
        return delta * days * PER_DAY;
    }
}
