package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.List;

/** 三天制的存档边界、日期换算和半回合余数。 */
final class Tempo390 {
    private Tempo390() {}

    private static int cutover;
    private static boolean legacyLoad;

    static void newWorld() {
        cutover = 0;
        legacyLoad = false;
    }

    static int saveClock() {
        return cutover + 1;
    }

    static void loadClock(int saved) {
        legacyLoad = saved == 0;
        cutover = legacyLoad ? Math.min(Integer.MAX_VALUE - 1, Math.max(0, Game_Calendar.TURN_ID)) : Math.max(0, saved - 1);
    }

    static int backwardDays(Game_Ages ages, int age, int offset) {
        if (cutover > 0 && (long) Game_Calendar.TURN_ID - offset <= cutover)
            return Math.max(1, ages.legacyTurnDays390(age));
        return 3;
    }

    @SuppressWarnings("unchecked")
    static Calendar historicalDate(int turn) {
        if (cutover <= 0 || turn >= cutover || turn >= Game_Calendar.TURN_ID) return null;
        List<Integer> date = new ArrayList<>(Arrays.asList(Game_Calendar.currentDay,
                Game_Calendar.currentMonth, Game_Calendar.currentYear, Game_Calendar.CURRENT_AGEID));
        long distance = (long) Game_Calendar.TURN_ID - turn;
        while (distance > 0) {
            int steps = (int) Math.min(Integer.MAX_VALUE, distance);
            date = Game_Calendar.backwardsDays(date, steps);
            distance -= steps;
        }
        return new GregorianCalendar(date.get(2), date.get(1) - 1, date.get(0));
    }

    static int doubleTurns(int turns) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, 2L * turns));
    }

    static int oldGuarantee(int remaining) {
        return legacyLoad ? doubleTurns(remaining) : remaining;
    }

    /** 旧存档的剩余期限只在安装边界换算，即使头一次查看较晚也不会延期。 */
    static int deadline(int old) {
        int from = cutover > 0 ? cutover : Game_Calendar.TURN_ID;
        return old <= from ? old : (int) Math.min(Integer.MAX_VALUE, from + 2L * (old - (long) from));
    }

    static int coreEnd(Save_Provinces_GameData data) {
        if (!data.coreClock390 && data.coreEnd357 > 0) {
            data.coreEnd357 = deadline(data.coreEnd357);
            data.coreClock390 = true;
        }
        return data.coreEnd357;
    }

    static void startCore(Save_Provinces_GameData data, int end) {
        data.coreEnd357 = end;
        data.coreClock390 = true;
    }

    static int recruitEnd(DivisionModel$Recruit recruit) {
        synchronized (recruit) {
            if (recruit.duration390 == 0) {
                long span = 2L * (recruit.due - (long) recruit.created);
                recruit.duration390 = (int) Math.min(Integer.MAX_VALUE, Math.max(1, span));
                recruit.due = deadline(recruit.due);
            }
            return recruit.due;
        }
    }

    static void bookRecruit(DivisionModel$Recruit recruit, int due) {
        recruit.due = due;
        recruit.duration390 = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, due - (long) recruit.created));
    }

    static int[] packClaim(int start, int required, int progress, int validUntil) {
        return new int[]{start, required, progress, validUntil, 3};
    }

    static int[] readClaim(int[] row) {
        if (row == null || row.length != 4) return row;
        return packClaim(row[0], doubleTurns(row[1]), doubleTurns(row[2]), deadline(row[3]));
    }

    static void updateRules(ScenarioSetup$GlobalRules rules) {
        if (!rules.clock390) {
            rules.claimBaseTurns = doubleTurns(rules.claimBaseTurns);
            rules.claimValidTurns = doubleTurns(rules.claimValidTurns);
            rules.stalemateTurns = doubleTurns(rules.stalemateTurns);
            rules.clock390 = true;
        }
    }

    static int focusTurns(FocusTrees$Panel panel) {
        FocusTrees$CountryState focus = panel.st;
        int turns = doubleTurns(focus.progress);
        IndustryRules$Country country = IndustryRules.country(panel.cid);
        if (country != null && focus.activeId != null && focus.activeId.equals(country.focusClock148)
                && country.focusDayCarry148 >= 3 && turns < Integer.MAX_VALUE) turns++;
        return turns;
    }

    @SuppressWarnings("unchecked")
    static void pauseFocus(int civ, FocusTrees$CountryState focus) {
        IndustryRules$Country country = IndustryRules.country(civ);
        String id = focus.activeId;
        if (id == null || !id.equals(country.focusClock148) || country.focusDayCarry148 <= 0) return;
        if (country.pausedFocusDays390 == null) country.pausedFocusDays390 = new HashMap<String, Integer>();
        country.pausedFocusDays390.put(id, country.focusDayCarry148);
    }

    static void resumeFocus(int civ, String id) {
        IndustryRules$Country country = IndustryRules.country(civ);
        Integer carry = country.pausedFocusDays390 == null ? null : (Integer) country.pausedFocusDays390.remove(id);
        country.focusClock148 = id;
        country.focusDayCarry148 = carry == null ? 0 : carry;
    }

    static double research(int civ, Research$State state, Research$Project project) {
        return 0.5 * Research.speed(civ, state, project);
    }

    static double half(double value) {
        return value * 0.5;
    }

    static float halfSpeed(float speed) {
        return speed * 0.5f;
    }

    static int political(int civ, boolean settle) {
        int gain = PoliticalPower.baseGain390(civ);
        if (gain <= 0) return 0;
        IndustryRules$Country country = IndustryRules.country(civ);
        int stamp = Game_Calendar.TURN_ID + 1;
        if (settle && country.ppTurn390 == stamp) return 0;
        long amount = (long) gain + (country.ppCarry390 & 1);
        if (settle) {
            country.ppCarry390 = (int) (amount % 2);
            country.ppTurn390 = stamp;
        }
        return (int) (amount / 2);
    }
}
