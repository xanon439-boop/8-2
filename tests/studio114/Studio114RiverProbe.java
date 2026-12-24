package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import static age.of.civilizations2.jakowski.lukasz.AuthorExchange114.*;

public final class Studio114RiverProbe {
    private static JsonValue readFocus() {
        ScenarioFocusAuthority.refreshSelection();
        expect(ScenarioFocusAuthority.load(), "unable to load the scenario focus");
        return new JsonReader().parse(ScenarioFocusAuthority.read()).get("trees").get("ger").child;
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        prepare(root.resolve("river-local"), root.resolve("internal"));
        Path input = root.resolve("River-1440-Game.zip");
        expect(apply(input,"1440").equals("river-workshop"), "wrong target");
        select("river-workshop");
        Game_Scenarios rows = CFG.game.getGameScenarios();
        var opening = ScenarioMapFiles.loadStartupSelected(CFG.game, rows);
        expect(opening.main.getCivSize() == 1 && opening.main.getCivTag(0).equals("GER")
                && opening.main.getCivCapital(0) == 11, "wrong country or capital");
        expect(opening.owners.get(11) == 1 && opening.owners.get(12) == 1 && opening.owners.get(13) == 1
                && Collections.frequency(opening.owners, 1) == 3, "wrong three occupied provinces");
        expect(((int[]) opening.main.resourceEdits148.get(12))[0] == -5, "wrong authored steel");
        expect(rows.getScenarioYear(CFG.game.getScenarioID()) == 1440, "wrong opening year");
        var focus = readFocus();
        expect(focus.getString("id").equals("restore_bridges") && focus.getInt("krDays") == 9, "wrong opening focus");
        var hook = focus.get("onComplete").child;
        expect(hook.getString(0).equals("nativeEvent"), "wrong completion hook");
        ScenarioEvents399s.load(rows);
        var events = CFG.eventsManager.eventsGD.lEvents;
        expect(events.size() == 1 && events.get(0).getEventName().equals("桥梁通行")
                && events.get(0).getEventTag().equals(hook.getString(1)), "hook did not resolve to supplied native event");
        var choices = events.get(0).lDecisions;
        expect(choices.size() == 2 && choices.get(0).sTitle.equals("先运粮食")
                && choices.get(1).sTitle.equals("优先通学"), "wrong event choices");
        try (var output = Files.newOutputStream(root.resolve("River-1440-NativeReadback.zip"))) {
            ScenarioStudioExport.write(Gdx.files.local(DIR + "river-workshop"), DIR, "river-workshop", output);
        }
        System.out.println("PASS River-1440 " + opening.main.depositsMapKey
                + " · GER capital #11 and three provinces · #12 steel=4"
                + " · 1440 · restore_bridges/9 days -> " + events.get(0).getEventTag() + " · 2 authored decisions");
        Path update = root.resolve("River-1440-Update.zip");
        if (Files.isRegularFile(update)) {
            expect(apply(update, "river-workshop", false).equals("river-workshop"), "second author v1 update failed");
            select("river-workshop");
            expect(readFocus().getString("name").equals("修复河岸渡桥"), "updated focus title missing");
            System.out.println("PASS River-1440 · second author v1 update on the installed scenario");
        }
        Path creation = root.resolve("River-1440-Create.zip");
        if (Files.isRegularFile(creation)) {
            prepare(root.resolve("river-handoff-fresh"), root.resolve("internal"));
            expect(apply(creation, "1440").equals("river-workshop"), "second author v2 creation failed");
            select("river-workshop");
            expect(readFocus().getString("name").equals("修复河岸渡桥"), "handed-off focus title missing");
            System.out.println("PASS River-1440 · second author v2 creation from the original 1440 template");
        }
    }
}
