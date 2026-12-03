package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TensionProjectCases {
    private static final int ACTOR = 1;
    private static final Map<String, List<?>> EVENTS = new HashMap<>();
    private static final Map<String, List<?>> PROJECTS = new HashMap<>();
    private static final Map<String, Object> TABLES = new HashMap<>();
    private static final List<?> TRUE = List.of("always", true);
    private static boolean baseline;

    private static void inject(Class<?> owner, String name, Object value) throws Exception {
        inject(owner, null, name, value);
    }

    private static void inject(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static TensionBalance.Snapshot fresh() {
        TensionBalance.Snapshot snapshot = new TensionBalance.Snapshot();
        snapshot.turn = Game_Calendar.currentTurn();
        snapshot.value = WorldTension.value = 30f;
        snapshot.sourcesMigrated392 = true;
        CFG.game.campaignTension = snapshot;
        WorldTension.sessionGame = CFG.game;
        return snapshot;
    }

    private static void eq(double expected, double actual, String what) {
        if (Math.abs(expected - actual) > 0.00001 || !Double.isFinite(actual)) {
            throw new AssertionError(what + " expected " + expected + ", got " + actual);
        }
    }

    private static void yes(boolean pass, String what) {
        if (!pass) throw new AssertionError(what);
    }

    private static List<?> stat(double amount) {
        return List.of("stat", "world.tension", amount);
    }

    private static List<?> formula(String key, double amount) {
        return List.of("formula399f", key, "add", List.of(List.of("value", amount)));
    }

    private static void buy(String id, int days, int reservation, List<?> immediate, List<?> reward) {
        PROJECTS.put(id, Arrays.asList(id, days, immediate, reward, 0.0, reservation, TRUE,
                TRUE, "ROOT", "", true));
        Kr398g.State state = Kr398g.state(ACTOR);
        state.projects.add(id);
        yes(Kr398g.canProject(ACTOR, PROJECTS.get(id)), "project available " + id);
        Kr398g.purchase(ACTOR, id);
        yes(state.started.contains("project:" + id), "actual purchase " + id);
    }

    private static void checkLedger(TensionBalance.Snapshot data, double total, double delta) {
        eq(total, data.value, "snapshot world tension");
        eq(total, WorldTension.value, "published world tension");
        eq(delta, data.event, "applied script delta");
        eq(Math.abs(delta), data.eventSpent, "script budget consumed");
        if (delta > 0) {
            yes(data.entries359e != null && data.entries359e.containsKey(ACTOR), "ledger contains actor");
        }
        if (delta != 0) eq(ACTOR, data.targetActor359e, "script attribution");
        else yes(data.targetSource == null, "blocked reward created a target");
    }

    private static void testBuyAndTick() {
        TensionBalance.Snapshot data = fresh();
        Game_Calendar.currentDay = 1;
        Kr398g.State state = Kr398g.state(ACTOR);
        buy("same-id-as-event", 0, 0, List.of(stat(8d), formula("immediate", 5d)),
                List.of(stat(2d), formula("zero-reward", 7d)));
        checkLedger(data, baseline ? 40 : 30, baseline ? 10 : 0);
        eq(5, Kr398g.get(ACTOR, "var", "immediate"), "immediate formula reward");
        eq(7, Kr398g.get(ACTOR, "var", "zero-reward"), "zero-day formula reward");
        System.out.println("purchase immediate and zero-day completion");

        data = fresh();
        buy("delayed", 6, 2, List.of(formula("booked", 9d)),
                List.of(stat(8d), formula("settled", 11d)));
        yes(state.jobs.size() == 1 && state.reserved == 2, "project job and reservation");
        Game_Calendar.currentDay += 3;
        Projects398k.tick(ACTOR, state);
        yes(state.jobs.size() == 1 && state.reserved == 2, "project outstanding before due");
        Game_Calendar.currentDay += 3;
        Projects398k.tick(ACTOR, state);
        checkLedger(data, baseline ? 38 : 30, baseline ? 8 : 0);
        yes(state.jobs.isEmpty() && state.reserved == 0, "project reservation released");
        eq(9, Kr398g.get(ACTOR, "var", "booked"), "timed project's purchase reward");
        eq(11, Kr398g.get(ACTOR, "var", "settled"), "timed project's completion reward");
        System.out.println("real project tick and reservation");
    }

    private static void testLowerings() {
        TensionBalance.Snapshot data = fresh();
        buy("lower", 0, 0, List.of(stat(-5d)), List.of());
        checkLedger(data, 25, -5);
        yes(data.targetSource.startsWith(baseline ? "剧本" : "项目脚本"), "decrease ledger source");
        System.out.println("legal negative project reward and actor attribution");
    }

    private static Event_Decision decision(Runnable action) {
        Event_Decision decision = new Event_Decision();
        decision.sTitle = "fixture event";
        decision.lOutcomes.add(new Event_Outcome() {
            @Override protected void outcomeAction() { action.run(); }
        });
        return decision;
    }

    private static void testCalendarAndRecord() throws Exception {
        String id = "same-id-as-event";
        EVENTS.put(id, List.of(id, "", TRUE, List.of(stat(4d)), List.of(), List.of(stat(3d)), false));
        for (boolean nativeRecord : List.of(false, true)) {
            TensionBalance.Snapshot data = fresh();
            KrCalendar398i event = new KrCalendar398i();
            event.setCivID(ACTOR);
            inject(KrCalendar398i.class, event, "scriptId", id);
            inject(KrCalendar398i.class, event, "nativeRecord", nativeRecord);
            inject(KrCalendar398i.class, event, "allOptions", List.of());
            yes(!KrCalendar398i.allow(event), "no-options calendar event consumed");
            checkLedger(data, 37, 7);
        }

        TensionBalance.Snapshot data = fresh();
        List<?> reference = List.of("stat", "krx.e399e." + id + "!-2!0", 1d);
        buy("ref-and-branch", 0, 0, List.of(List.of("branch",
                List.of(List.of(TRUE, List.of(reference, formula("branch", 12d)))))), List.of());
        checkLedger(data, baseline ? 34 : 30, baseline ? 4 : 0);
        eq(12, Kr398g.get(ACTOR, "var", "branch"), "nested branch and formula");
        data = fresh();
        decision(() -> Kr398g.run(ACTOR, List.of(reference), "borrowed payload")).executeDecision();
        checkLedger(data, 34, 4);
        data = fresh();
        String aiId = "ai-script";
        List<?> aiOption = List.of("AI option", TRUE, List.of(stat(6d)), 1d,
                "krx.e399e." + aiId + "!0!0");
        EVENTS.put(aiId, List.of(aiId, "", TRUE, List.of(), List.of(aiOption), List.of(), true));
        KrCalendar398i ai = new KrCalendar398i();
        ai.setCivID(ACTOR);
        inject(KrCalendar398i.class, ai, "scriptId", aiId);
        yes(!KrCalendar398i.allow(ai) && ai.getWasFired(), "AI follows its only option");
        checkLedger(data, 36, 6);

        data = fresh();
        buy("real-event-followup", 0, 0, List.of(List.of("event", id, 3, 0)), List.of());
        checkLedger(data, 30, 0);
        yes(CFG.eventsManager.getEventsSize() == 1, "project really registered a calendar event");
        Event_GameData deferred = CFG.eventsManager.getEvent(0);
        yes(deferred.getEventDate_Since().iEventDay == Game_Calendar.currentDay + 3,
                "event retains its requested date");
        Game_Calendar.currentDay += 3;
        Game_Calendar.TURN_ID++;
        data.turn = Game_Calendar.currentTurn();
        yes(!KrCalendar398i.allow(deferred) && deferred.getWasFired(), "registered event dispatched");
        checkLedger(data, 37, 7);
        System.out.println("calendar event paths, AI option, project follow-up, and Record399e provenance");
    }

    private static void testFormalWarLedger() {
        TensionBalance.Snapshot data = fresh();
        CFG.game.war = new War_GameData(ACTOR, 2);
        TensionBalance.war(ACTOR, 2);
        boolean hasWarSource = false;
        for (Object source : data.tensionSources390) {
            hasWarSource |= source.toString().startsWith("war:");
        }
        yes(hasWarSource, "formal war kept its source");
        yes(data.wars > 0 || (data.tensionPending390 != null && !data.tensionPending390.isEmpty()),
                "formal declaration recognized as positive");
        eq(0, data.event, "war remains separate from script delta");
        CFG.game.war = null;
        System.out.println("formal declaration ledger callback preserved");
    }

    private static void testEventAndFocus() {
        TensionBalance.Snapshot data = fresh();
        decision(() -> {
            buy("purchased-from-event", 0, 0, List.of(stat(13d)), List.of());
            Kr398g.run(ACTOR, List.of(stat(8d)), "same-id-as-event");
        }).executeDecision();
        checkLedger(data, baseline ? 51 : 38, baseline ? 21 : 8);
        data = fresh();
        Research.focusReward(ACTOR, "world.tension add 9");
        checkLedger(data, 39, 9);
        yes(data.targetSource.startsWith(baseline ? "剧本" : "国策脚本"), "focus ledger reason");
        System.out.println("event option, nested purchase, restored event, focus completion reward");
    }

    private static void testExceptions() throws Exception {
        TensionBalance.Snapshot data = fresh();
        try {
            buy("malformed", 0, 0, List.of("bad list"), List.of());
            throw new AssertionError("malformed project did not throw");
        } catch (ClassCastException expected) {
            // Source must be restored while the actual interpreter error propagates.
        }
        Kr398g.run(ACTOR, List.of(stat(8d)), "generic");
        checkLedger(data, baseline ? 38 : 30, baseline ? 8 : 0);
        data = fresh();
        String id = "broken_calendar";
        EVENTS.put(id, List.of(id, "", TRUE, List.of("bad list"), List.of(), List.of(), false));
        KrCalendar398i event = new KrCalendar398i();
        event.setCivID(ACTOR);
        inject(KrCalendar398i.class, event, "scriptId", id);
        try {
            KrCalendar398i.allow(event);
            throw new AssertionError("malformed event did not throw");
        } catch (ClassCastException expected) {
            // Event scope must not leak after the interpreter fails.
        }
        Kr398g.run(ACTOR, List.of(stat(8d)), "generic");
        checkLedger(data, baseline ? 38 : 30, baseline ? 8 : 0);
        System.out.println("project and event sources restored after interpreter exceptions");
    }

    public static void main(String[] args) throws Exception {
        baseline = args.length == 1 && args[0].equals("baseline");
        TABLES.put("projects", PROJECTS);
        TABLES.put("events", EVENTS);
        TABLES.put("initial", Map.of());
        TABLES.put("spec", Map.of());
        inject(Kr398g.class, "source398j", ScenarioContent398j.SOURCE);
        inject(Kr398g.class, "rules", TABLES);
        testBuyAndTick();
        testLowerings();
        testEventAndFocus();
        testExceptions();
        testCalendarAndRecord();
        testFormalWarLedger();
        System.out.println(baseline ? "baseline reproduced" : "P1-12 fixture passed");
    }
}
