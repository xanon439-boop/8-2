package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

final class OrdinaryEventWindow399 {
    private OrdinaryEventWindow399() {}

    static synchronized void opening() {
        Events_GameData data = data(CFG.eventsManager);
        if (data != null) {
            data.ordinaryEventsCheckedThrough = today() - 1L;
        }
    }

    static synchronized void beforeAdvance() {
        Events_GameData data = data(CFG.eventsManager);
        if (data != null && data.ordinaryEventsCheckedThrough == null) {
            // An existing save has already handled its current turn.
            data.ordinaryEventsCheckedThrough = today();
        }
    }

    static synchronized void scan(EventsManager manager) {
        Events_GameData data = data(manager);
        if (data == null || data.lEvents == null) {
            return;
        }
        long current = today();
        Long previous = data.ordinaryEventsCheckedThrough;
        if (previous == null) {
            // The normal caller seeds old saves before moving the calendar.
            data.ordinaryEventsCheckedThrough = current;
            return;
        }
        if (current <= previous) {
            return;
        }
        manager.cleanUselessEvents();
        List<Event_GameData> events = data.lEvents;
        for (int index = 0; index < events.size(); index++) {
            try {
                Event_GameData event = events.get(index);
                if (event == null || Record399e.template(event) || event.getWasFired()
                        || !intersects(event, previous, current)) {
                    continue;
                }
                if (!event.getWasTriedToRunOnce()) {
                    event.setWasTriedToRunOnce(true);
                }
                manager.checkCondtsitionsAndTryRun(index);
            } catch (RuntimeException failure) {
                CFG.exceptionStack(new IllegalStateException("日历事件 #" + index, failure));
            }
        }
        data.ordinaryEventsCheckedThrough = current;
    }

    private static Events_GameData data(EventsManager manager) {
        return manager == null ? null : manager.eventsGD;
    }

    private static long today() {
        return day(Game_Calendar.currentYear, Game_Calendar.currentMonth, Game_Calendar.currentDay);
    }

    private static long day(int year, int month, int day) {
        return 365L * year + EventClock399s.day(0, month, day);
    }

    private static boolean intersects(Event_GameData event, long previous, long current) {
        Event_Date since = event.getEventDate_Since();
        Event_Date until = event.getEventDate_Until();
        if (!Calendar398k.valid(since) || !Calendar398k.valid(until)
                || since.iEventYear == Event_Date.NOT_SET_UPED) {
            return false;
        }
        long first = boundary(since, true);
        if (first > current) {
            return false;
        }
        if (until.iEventYear == Event_Date.NOT_SET_UPED) {
            return true;
        }
        long last = boundary(until, false);
        return first <= last && last > previous;
    }

    private static long boundary(Event_Date date, boolean first) {
        int days = Game_Calendar.getNumOfDaysInMonth(date.iEventMonth);
        // Dates beyond a month's last day sort between that month and the next.
        int day = Math.min(date.iEventDay, days + (first ? 1 : 0));
        return day(date.iEventYear, date.iEventMonth, day);
    }
}
