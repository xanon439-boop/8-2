package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Probe {
    private static final int UNSET = Event_Date.NOT_SET_UPED;
    private static final int YEAR = 1936;

    private static void same(Object actual, Object expected, String label) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + " expected " + expected + " but got " + actual);
        }
    }

    private static void date(int year, int month, int day) {
        Game_Calendar.currentYear = year;
        Game_Calendar.currentMonth = month;
        Game_Calendar.currentDay = day;
    }

    private static List<Integer> today() {
        return List.of(Game_Calendar.currentYear, Game_Calendar.currentMonth, Game_Calendar.currentDay);
    }

    private static Event_GameData event(String tag,
            int startYear, int startMonth, int startDay,
            int endYear, int endMonth, int endDay, boolean repeat) {
        Event_GameData event = new Event_GameData();
        event.setEventTag(tag);
        event.setEventDate_Since(startDay, startMonth, startYear);
        event.setEventDate_Until(endDay, endMonth, endYear);
        event.setRepeatable(repeat);
        return event;
    }

    private static Event_GameData day(String tag, int year, int month, int day) {
        return event(tag, year, month, day, year, month, day, false);
    }

    private static EventsManager campaign(Event_GameData... events) {
        EventsManager manager = new EventsManager();
        manager.eventsGD.lEvents.addAll(List.of(events));
        manager.eventsGD.iEventsSize = events.length;
        CFG.eventsManager = manager;
        return manager;
    }

    private static void turn(EventsManager manager) {
        Game_Calendar.updateDateNextTurn();
        manager.scan();
    }

    private static byte[] save() throws Exception {
        Save_GameData_11 shard = new Save_GameData_11();
        shard.buildData();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(shard);
        }
        return bytes.toByteArray();
    }

    private static EventsManager load(byte[] bytes) throws Exception {
        EventsManager manager = campaign();
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            manager.eventsGD = ((Save_GameData_11) in.readObject()).eventsGameData;
        }
        return manager;
    }

    private static void baseline(Path old) throws Exception {
        date(YEAR, 1, 1);
        EventsManager manager = campaign(day("missed", YEAR, 1, 2), day("sampled", YEAR, 1, 4));
        Game_NewGame.startFixture();
        turn(manager);
        same(manager.queued, List.of("sampled"), "stock misses the skipped day");

        date(YEAR, 1, 4);
        manager = campaign(event("old-current-repeat", YEAR, 1, 4, YEAR, 1, 4, true),
                day("old-future-single", YEAR, 1, 5), day("old-expired-single", YEAR, 1, 3));
        manager.scan();
        same(manager.queued, List.of("old-current-repeat"), "old save current event already handled");
        Files.write(old, save());
        same(ObjectStreamClass.lookup(Events_GameData.class).getSerialVersionUID(), 0L, "old event UID");
        System.out.println("BASELINE skipped Jan 2 and wrote a genuine pre-patch _11 stream");
    }

    private static void firstTurn() {
        date(YEAR, 1, 1);
        EventsManager manager = campaign(day("opening", YEAR, 1, 1), day("skipped", YEAR, 1, 2),
                day("today", YEAR, 1, 4), day("future", YEAR, 1, 5), day("before", 1935, 12, 31),
                day("krdef:dedicated", YEAR, 1, 3),
                event("reverse", YEAR, 1, 4, YEAR, 1, 2, false));
        Game_NewGame.startFixture();
        turn(manager);
        same(manager.queued, List.of("opening", "skipped", "today"), "normal opening/skip/endpoint");
        same(today(), List.of(YEAR, 1, 4), "calendar remains at the actual turn date");
        manager.scan();
        same(manager.attempts, manager.queued, "same day is not scanned twice");
        same(manager.cleanups, 1, "cleanup once");
        same(manager.eventsGD.lEvents.get(5).getWasTriedToRunOnce(), false, "krdef untouched");
    }

    private static void boundaries() {
        date(YEAR, 12, 30);
        EventsManager manager = campaign(day("dec31", YEAR, 12, 31),
                day("jan1", YEAR + 1, 1, 1));
        Game_NewGame.startFixture();
        turn(manager);
        same(manager.queued, List.of("dec31", "jan1"), "cross year skips neither date");
        same(today(), List.of(YEAR + 1, 1, 2), "cross year endpoint");

        date(YEAR, 2, 27);
        manager = campaign(day("feb28", YEAR, 2, 28), day("mar1", YEAR, 3, 1),
                day("nonexistent", YEAR, 2, 29),
                event("invalid-end", YEAR, 2, 28, YEAR, 2, 31, false),
                event("invalid-start", YEAR, 2, 29, YEAR, 3, 1, false));
        Game_NewGame.startFixture();
        turn(manager);
        same(manager.queued, List.of("feb28", "mar1", "invalid-end", "invalid-start"),
                "28-day February and effective edges for out-of-month endpoints");
        same(today(), List.of(YEAR, 3, 2), "cross month endpoint without leap day");

        date(-2, 12, 30);
        manager = campaign(day("negative-year", -1, 1, 1));
        Game_NewGame.startFixture();
        turn(manager);
        same(manager.queued, List.of("negative-year"), "negative scenario year");
    }

    private static void repeatAndReload() throws Exception {
        date(YEAR, 1, 1);
        EventsManager manager = campaign(
                event("late", YEAR, 1, 2, YEAR, 1, 8, false),
                event("repeat", YEAR, 1, 2, UNSET, 1, 1, true),
                event("closed", YEAR, 1, 2, YEAR, 1, 3, false),
                event("disabled-start", UNSET, 1, 1, UNSET, 1, 1, true));
        manager.conditions = false;
        Game_NewGame.startFixture();
        turn(manager);
        same(manager.attempts, List.of("late", "repeat", "closed"), "one condition run per interval");
        same(manager.queued, List.of(), "conditions initially false");
        same(manager.eventsGD.lEvents.get(0).getWasTriedToRunOnce(), true, "try bit stored");

        manager = load(save());
        manager.scan();
        same(manager.attempts, List.of(), "same-turn _11 reload retains cursor");
        turn(manager);
        same(manager.attempts, List.of("late", "repeat"), "expired window cannot catch up");
        same(manager.queued, List.of("late", "repeat"), "late condition and first repeat");
        manager.scan();
        same(manager.queued, List.of("late", "repeat"), "no reroll when scanning twice");

        turn(manager);
        same(manager.queued, List.of("late", "repeat", "repeat"), "repeat once each later turn");
        same(manager.eventsGD.lEvents.get(0).getWasFired(), true, "one-off consumed");
        same(manager.eventsGD.lEvents.get(1).getWasFired(), false, "repeat not consumed");

        date(YEAR, 1, 1);
        manager = campaign(day("reopened", YEAR, 1, 1));
        Game_NewGame.startFixture();
        manager = load(save());
        turn(manager);
        same(manager.queued, List.of("reopened"), "new campaign save before first turn retains opening");
    }

    private static void legacy(Path old) throws Exception {
        date(YEAR, 1, 4);
        EventsManager manager = load(Files.readAllBytes(old));
        eitherLegacyPath(manager);
        same(ObjectStreamClass.lookup(Events_GameData.class).getSerialVersionUID(), 0L, "new event UID");
        manager = load(Files.readAllBytes(old));
        date(YEAR, 1, 4);
        manager.scan();
        same(manager.queued, List.of(), "same-date explicit scan of legacy archive cannot replay");
        eitherLegacyPath(manager);
    }

    private static void eitherLegacyPath(EventsManager manager) {
        turn(manager);
        same(manager.queued, List.of("old-future-single"),
                "old _11 migrates at restored date and handles next interval");
        manager.scan();
        same(manager.queued, List.of("old-future-single"), "migrated day still idempotent");
    }

    public static void main(String[] args) throws Exception {
        Path old = Path.of(args[1]);
        if (args[0].equals("baseline")) {
            baseline(old);
        } else {
            firstTurn();
            boundaries();
            repeatAndReload();
            legacy(old);
            same(CFG.failures, List.of(), "fixture did not report underlying runtime failures");
            System.out.println("PATCHED opening, skipped dates, month/year/negative era, late conditions, repeat and dedup, new/old save, krdef separation all passed");
        }
    }
}

final class CFG {
    static EventsManager eventsManager;
    static final Game_Ages gameAges = new Game_Ages();
    static final List<Throwable> failures = new ArrayList<>();
    static String extraRandomTag() { return "test"; }
    static void exceptionStack(Throwable failure) { failures.add(failure); }
}

final class Game_Ages {
    int getAge_TurnDays(int age) { return 3; }
}

final class EventsManager {
    Events_GameData eventsGD = new Events_GameData();
    final List<String> attempts = new ArrayList<>();
    final List<String> queued = new ArrayList<>();
    boolean conditions = true;
    int cleanups;

    void scan() { Calendar398k.scan(this); }
    void cleanUselessEvents() { cleanups++; }

    void checkCondtsitionsAndTryRun(int index) {
        Event_GameData event = eventsGD.lEvents.get(index);
        attempts.add(event.getEventTag());
        if (conditions) {
            queued.add(event.getEventTag());
            event.setWasFired(!event.getRepeatable());
        }
    }
}
