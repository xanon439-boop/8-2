package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

final class LegacyHistory399s6 {
    private static History history;

    private LegacyHistory399s6() {}

    static synchronized void reset() {
        history = null;
    }

    static synchronized boolean rewind(List<Integer> date, int distance, int cutover) {
        int current = Game_Calendar.TURN_ID;
        long target = (long) current - distance;
        if (cutover <= 1 || target < 1 || target >= cutover || current < cutover) return false;
        Game game = CFG.game;
        Game_Ages ages = CFG.gameAges;
        if (game == null || ages == null || ages.getAgesSize() == 0) return false;

        int day = Game_Calendar.currentDay;
        int month = Game_Calendar.currentMonth;
        int year = Game_Calendar.currentYear;
        if (date.get(0) != day || date.get(1) != month || date.get(2) != year) return false;
        int opening = ScenarioOpeningFiles.openingDate(game);
        if (opening == 0) return false;

        long saved = LegacyEconomyClock399s5.savedDay();
        long boundary = saved == 0
                ? ordinal(year, month, day) - 3L * (current - cutover)
                : (saved - 1) / 2;
        float speed = saved == 0 ? Game_Calendar.GAME_SPEED : LegacyEconomyClock399s5.savedSpeed();
        if (!(speed > 0) || Float.isInfinite(speed)) return false;
        if (history == null || !history.matches(game, ages, opening, cutover, boundary, speed)) {
            history = new History(game, ages, opening, cutover, boundary, speed);
        }
        if (!history.verified) return false;

        long result = history.dayOf((int) target);
        int resultYear = (int) Math.floorDiv(result, 365L);
        int resultDay = (int) Math.floorMod(result, 365L) + 1;
        int resultMonth = 1;
        for (int days = Game_Calendar.getNumOfDaysInMonth(resultMonth);
                resultMonth < 12 && resultDay > days; days = Game_Calendar.getNumOfDaysInMonth(resultMonth)) {
            resultDay -= days;
            resultMonth++;
        }
        date.set(0, resultDay);
        date.set(1, resultMonth);
        date.set(2, resultYear);
        date.set(3, ages.getAgeOfYear(resultYear));
        return true;
    }

    private static long ordinal(int year, int month, int day) {
        long result = 365L * year + day - 1;
        for (int i = 1; i < month; i++) {
            result += Game_Calendar.getNumOfDaysInMonth(i);
        }
        return result;
    }

    private static final class History {
        final Game game;
        final Game_Ages ages;
        final int opening, cutover;
        final long boundary;
        final float speed;
        final List<Segment> segments = new ArrayList<>();
        final boolean verified;

        History(Game game, Game_Ages ages, int opening, int cutover, long boundary, float speed) {
            this.game = game;
            this.ages = ages;
            this.opening = opening;
            this.cutover = cutover;
            this.boundary = boundary;
            this.speed = speed;
            verified = build();
        }

        boolean matches(Game game, Game_Ages ages, int opening, int cutover, long boundary, float speed) {
            return this.game == game && this.ages == ages && this.opening == opening && this.cutover == cutover
                    && this.boundary == boundary && this.speed == speed;
        }

        private boolean build() {
            int year = Math.floorDiv(opening, 10000);
            int month = Math.floorMod(opening, 10000) / 100;
            int date = Math.floorMod(opening, 100);
            if (month < 1 || month > 12 || date < 1 || date > Game_Calendar.getNumOfDaysInMonth(month)) return false;

            long day = ordinal(year, month, date);
            int turn = 1;
            // Reconstruct each span using the era on its starting date, as the old game did.
            while (turn < cutover && day < boundary) {
                year = (int) Math.floorDiv(day, 365L);
                int age = ages.getAgeOfYear(year);
                int span = (int) (ages.getAge(age).GAME_DAYS_PER_TURN * speed);
                if (span <= 0) return false;
                long next = nextBoundary(year);
                int steps = next == Long.MAX_VALUE ? cutover - turn
                        : (int) Math.min(cutover - turn, (next - day + span - 1) / span);
                segments.add(new Segment(turn, day, span));
                turn += steps;
                day += (long) steps * span;
            }
            return turn == cutover && day == boundary;
        }

        private long nextBoundary(int year) {
            long next = Long.MAX_VALUE;
            for (int age = 0; age < ages.getAgesSize(); age++) {
                Age rule = ages.getAge(age);
                long begin = rule.getBeginningYear();
                long after = (long) rule.getEndYear() + 1;
                if (begin > year) next = Math.min(next, 365L * begin);
                if (after > year) next = Math.min(next, 365L * after);
            }
            return next;
        }

        long dayOf(int turn) {
            int index = 0;
            while (index + 1 < segments.size() && segments.get(index + 1).turn <= turn) index++;
            Segment segment = segments.get(index);
            return segment.day + (long) (turn - segment.turn) * segment.span;
        }
    }

    private static final class Segment {
        final int turn, span;
        final long day;

        Segment(int turn, long day, int span) {
            this.turn = turn;
            this.day = day;
            this.span = span;
        }
    }
}
