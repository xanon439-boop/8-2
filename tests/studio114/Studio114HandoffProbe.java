package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonReader;
import java.nio.file.Path;
import java.nio.file.Paths;

import static age.of.civilizations2.jakowski.lukasz.AuthorExchange114.*;

public final class Studio114HandoffProbe {
    private static final String TARGET = "offline-authored";

    private static void verifyFocus() {
        expect(ScenarioFocusAuthority.refreshSelection() && ScenarioFocusAuthority.load(), "cannot load handed-off focus file");
        var focus = new JsonReader().parse(ScenarioFocusAuthority.read()).get("trees").get("ger").child;
        expect(focus.getString("id").equals("handoff_focus") && focus.getString("name").equals("交接后国策"),
                "second author's focus missing");
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]), internal = root.resolve("internal");
        prepare(root.resolve("handoff-installed"), internal);
        expect(apply(root.resolve("new-edited.zip"), "1440").equals(TARGET), "first author could not publish");
        expect(apply(root.resolve("existing-after-handoff.zip"), TARGET, false).equals(TARGET), "v1 update failed");
        select(TARGET);
        verifyFocus();
        System.out.println("PASS second author updates the installed version with the v1 focus edit");

        prepare(root.resolve("handoff-fresh"), internal);
        expect(apply(root.resolve("new-edited-after-handoff.zip"), "1440").equals(TARGET), "handed-off creation failed");
        select(TARGET);
        verifyFocus();
        var opening = ScenarioMapFiles.loadStartupSelected(CFG.game, CFG.game.getGameScenarios());
        expect(((int[]) opening.main.resourceEdits148.get(13))[0] == -8, "second author's resource edit missing");
        expect(opening.main.getCivSize() == 2 && opening.owners.get(11) == 1 && opening.owners.get(13) == 2,
                "handed-off original country slots or owners changed");
        System.out.println("PASS second author publishes a new game scenario with both nations, edited resource and focus");
    }
}
