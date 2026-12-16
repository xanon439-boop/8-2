package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;

public final class ScenarioProbe {
    private static final String ROOT = "map/Earth/scenarios/kaissreich/";

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        String source = args[0];
        Gdx.files = new HostFiles();
        CFG.expectedEvent = Files.readAllBytes(Paths.get(source, ROOT, "events/kaissreich_E"));

        // Positive control: prove the shared definitions can load and populate both caches.
        FocusTrees.ensureLoaded();
        check(FocusTrees.TREES.containsKey("any") && ScenarioFocusAuthority.legacyNodes().containsKey("legacy"),
                "shared focus control failed");

        Game_Scenarios scenarios = CFG.game.getGameScenarios();
        scenarios.loadGame_Scenarios(false);
        int id = CFG.game.getScenarioID();
        check(id >= 0 && "kaissreich".equals(scenarios.getScenarioTag(id)), "scenario index");
        check(scenarios.getScenarioIsInternal(id) == source.equals("internal"), "scenario storage");
        check(scenarios.getScenarioEvents(id) == 0, "event count from INFO");
        check(scenarios.getScenarioYear(id) == 1936 && scenarios.getScenarioMonth(id) == 1
                && scenarios.getScenarioDay(id) == 1, "opening date from INFO");

        FocusTrees.ensureLoaded();
        check(ScenarioFocusAuthority.authoritative(), "shared focus fallback");
        check(ScenarioFocusAuthority.focusFile().file().equals(new File(source, ROOT + "kaissreich_FOCUSES.json")),
                "selected focus path");
        check(FocusSource399s.warning == null, FocusSource399s.warning);
        check(FocusTrees.TREES.isEmpty() && ScenarioFocusAuthority.legacyNodes().isEmpty(), "stale focus trees");

        CFG.decoded = null;
        scenarios.loadEventsData();
        Events_GameData data = CFG.eventsManager.eventsGD;
        check(data != null && data == CFG.decoded, "expected decoded _E, not a fresh empty object");
        ScenarioEvents399s.requireWritable();
        check(data.iEventsSize == 0 && data.lEvents.isEmpty(), "native events");
        Record399e.editor();
        check(CFG.eventsManager.eventsGD == data && data.iEventsSize == 0 && data.lEvents.isEmpty(),
                "editor repopulated events");
        check(Kr398g.table("events").isEmpty(), "scripted events");
        System.out.println("PASS " + source + " KR index, opening date, empty focuses and events");
    }
}
