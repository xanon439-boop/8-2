package age.of.civilizations2.jakowski.lukasz;

final class LegacyEconomyClock399s5 {
    private static long savedDay;
    private static float savedSpeed;

    private LegacyEconomyClock399s5() {}

    static void reset() {
        savedDay = 0;
        savedSpeed = 0;
    }

    static void loaded(int anchor, long day, float speed, boolean legacy) {
        if (anchor <= 0 && day == 0 && !legacy) {
            reset();
            return;
        }
        // Save a nonzero, signed encoding because zero is the default for older save headers.
        savedSpeed = requireSpeed(day == 0 ? Game_Calendar.GAME_SPEED : speed);
        savedDay = day != 0 ? day : startDay(anchor) * 2 + 1;
    }

    static long savedDay() { return savedDay; }
    static float savedSpeed() { return savedSpeed; }
    static boolean hasAnchor() { return savedDay != 0; }

    static int deadline(int deadline, int anchor) {
        if (deadline <= anchor) return deadline;
        return (int) Math.min(Integer.MAX_VALUE, anchor + newTurns((long) deadline - anchor, anchor));
    }

    static int guarantee(int remaining, int anchor) {
        return (int) Math.min(Integer.MAX_VALUE, newTurns(Math.max(0, remaining), anchor));
    }

    static int trainingDuration(int created, int due, int anchor) {
        long whole = Math.max(1L, (long) due - created);
        long remaining = (long) due - anchor;
        if (remaining <= 0) return (int) Math.min(Integer.MAX_VALUE, whole * 2);
        long migratedRemaining = deadline(due, anchor) - (long) Math.max(anchor, created);
        if (created >= anchor) return (int) Math.max(1, migratedRemaining);
        // The refund compares remaining against duration. Preserve the old work fraction.
        long duration = (whole * migratedRemaining + remaining - 1) / remaining;
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1, duration));
    }

    private static long newTurns(long turns, int anchor) {
        if (turns == 0) return 0;
        Game_Ages ages = CFG.gameAges;
        if (ages == null || ages.getAgesSize() <= 0) {
            throw new IllegalStateException("旧档期限换算需要已加载的时代日历");
        }
        long origin = savedDay == 0 ? startDay(anchor) : (savedDay - 1) / 2;
        long day = origin;
        float speed = requireSpeed(savedDay == 0 ? Game_Calendar.GAME_SPEED : savedSpeed);

        while (turns > 0) {
            long year = day >= 0 ? day / 365 : (day - 364) / 365;
            if (year > Integer.MAX_VALUE) return Integer.MAX_VALUE;
            int age = ages.getAgeOfYear((int) year);
            int span = (int) (ages.getAge(age).GAME_DAYS_PER_TURN * speed);
            if (span <= 0) throw new IllegalStateException("旧档时代 " + age + " 的每回合天数无效 · " + span);
            long boundary = nextAgeBoundary(ages, year);
            long step = boundary == Long.MAX_VALUE ? turns : Math.min(turns, (boundary - day + span - 1) / span);
            day += step * span;
            turns -= step;
            if (day - origin >= 3L * Integer.MAX_VALUE) return Integer.MAX_VALUE;
        }
        return (day - origin + 2) / 3;
    }

    private static float requireSpeed(float speed) {
        if (!(speed > 0) || Float.isInfinite(speed)) throw new IllegalStateException("旧档日期速度无效 · " + speed);
        return speed;
    }

    private static long startDay(int anchor) {
        int currentMonth = Game_Calendar.currentMonth;
        int currentDay = Game_Calendar.currentDay;
        if (currentMonth < 1 || currentMonth > 12 || currentDay < 1
                || currentDay > Game_Calendar.getNumOfDaysInMonth(currentMonth)) {
            throw new IllegalStateException("旧档期限换算需要已恢复的游戏日期");
        }
        long day = 365L * Game_Calendar.currentYear + currentDay - 1;
        for (int month = 1; month < currentMonth; month++) {
            day += Game_Calendar.getNumOfDaysInMonth(month);
        }
        return day - 3L * Math.max(0L, (long) Game_Calendar.TURN_ID - anchor);
    }

    private static long nextAgeBoundary(Game_Ages ages, long year) {
        long boundary = Long.MAX_VALUE;
        for (int i = 0; i < ages.getAgesSize(); i++) {
            Age age = ages.getAge(i);
            long beginning = age.getBeginningYear();
            long after = (long) age.getEndYear() + 1;
            if (beginning > year) boundary = Math.min(boundary, beginning);
            if (after > year) boundary = Math.min(boundary, after);
        }
        return boundary == Long.MAX_VALUE ? boundary : boundary * 365;
    }
}
