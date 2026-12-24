package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/** v399s6a：旧档剩余期限按存档所在时代的实际旧日长换算，而不是固定两倍。 */
public final class LegacyDeadlineProbe {
    private static void require(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        System.out.println("ok " + label);
    }

    private static Age age(int start, int end, int days) throws Exception {
        Age rule = TradeFixture.allocate(Age.class);
        TradeFixture.set(rule, "iAgeBeginningYear", start);
        TradeFixture.set(rule, "iAgeEndYear", end);
        TradeFixture.set(rule, "GAME_DAYS_PER_TURN", days);
        return rule;
    }

    private static void load(int year, int month, int day, int turn, float speed) {
        Game_Calendar.currentYear = year;
        Game_Calendar.currentMonth = month;
        Game_Calendar.currentDay = day;
        Game_Calendar.TURN_ID = turn;
        Game_Calendar.GAME_SPEED = speed;
        Tempo390.loadClock(0);
    }

    public static void main(String[] args) throws Exception {
        CFG.gameAges = TradeFixture.allocate(Game_Ages.class);
        TradeFixture.set(CFG.gameAges, "lAges", List.of(age(1861, 1918, 21), age(1919, 1956, 6)));
        TradeFixture.set(CFG.gameAges, "iAgesSize", 2);

        // 1936 的 KR 存档：整段都是 6 天回合，结果与旧的固定两倍规则完全一致。
        load(1936, 3, 1, 100, 1f);
        require(Tempo390.deadline(130) == 160, "1936：截止期 130 → 160（2 倍）");
        require(Tempo390.deadline(100) == 100 && Tempo390.deadline(90) == 90, "1936：已到期的截止期不变");
        require(Tempo390.oldGuarantee(10) == 20 && Tempo390.oldGuarantee(0) == 0, "1936：剩余 10 回合 → 20");
        require(Tempo390.deadline(100 + 1000) == 100 + 2000, "1936：1000 回合仍为 2 倍");

        // 1918-12-30 载入旧档：第一回合是 21 天，再跨入 1919 年的 6 天回合。
        load(1918, 12, 30, 100, 1f);
        require(Tempo390.oldGuarantee(1) == 7, "1918-12-30：1 个旧回合 = 21 天 = 7 个新回合");
        require(Tempo390.oldGuarantee(10) == 25, "1918-12-30：剩余 10 回合 = 21+54 天 = 25（固定两倍会给 20）");
        require(Tempo390.deadline(110) == 125, "1918-12-30：截止期 110 → 125");

        // 1919 年前整段 21 天回合：每个旧回合 7 个新回合。
        load(1900, 1, 1, 50, 1f);
        require(Tempo390.deadline(60) == 50 + 10 * 7, "1900：10 个旧回合 → 70 个新回合");
        // 速度 0.5：21 → 10 天、6 → 3 天。
        load(1936, 3, 1, 100, 0.5f);
        require(Tempo390.deadline(130) == 130, "1936，速度 0.5：每回合 3 天，期限不变");
        System.out.println("PASS LegacyDeadlineProbe");
    }
}
