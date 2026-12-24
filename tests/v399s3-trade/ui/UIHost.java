package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

final class CFG {
    static final Game game = new Game();
    static final Toast toast = new Toast();
}
final class Game {
    final Civilization[] nations = {
        null, new Civilization("买方"), new Civilization("卖方")
    };
    Civilization getCiv(int id) { return nations[id]; }
    int getCivsSize() { return nations.length; }
    boolean getCivsAtWar(int first, int second) { return false; }
    float getCivRelation_OfCivB(int first, int second) { return 0; }
}
final class Civilization {
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    final String name;
    boolean war;
    int puppetOf;
    Civilization(String name) { this.name = name; }
    boolean isAtWar() { return war; }
    String getCivName() { return name; }
    int getNumOfProvinces() { return 1; }
    int getAllianceID() { return 0; }
    int getPuppetOfCivID() { return puppetOf; }
    int legacyPointBalance() { return 0; }
}
final class Save_Civ_GameData {
    IndustryRules.Country industry = new IndustryRules.Country();
    int iEconomyLaw;
    final List<CivBonus_GameData> lBonuses = new ArrayList<>();
}
final class Equipment {
    static IndustryRules.Country ensure(int id) { return IndustryRules.country(id); }
}
final class FrontlineRules {
    static boolean valid(int nation) { return nation > 0 && nation < CFG.game.getCivsSize(); }
}
final class FrontRoster {
    static int country() { return 1; }
}
final class Game_Calendar {
    static int TURN_ID = 100;
    static int currentTurn() { return TURN_ID; }
}
final class EventData {
    static Civilization civ(int id) { return CFG.game.getCiv(id); }
}
final class PartyGovernment {
    static int effectiveLaw(Civilization nation, int selected) { return selected; }
}
final class Toast {
    String message;
    void setInView(String text) { message = text; }
}
final class OrderMenu {
    interface Pick { void choose(int entry); }
    static OrderMenu active;
    boolean open;
    static Pick onPick;
    static String title;
    static List<String> rows;
    static List<Boolean> clickable;
    static Runnable back;
    static void show(String title, List<String> rows, Pick choose, Runnable back) {
        active = new OrderMenu();
        active.open = true;
        OrderMenu.title = title;
        OrderMenu.rows = List.copyOf(Hi341.prepare(rows));
        OrderMenu.clickable = OrderMenu.rows.stream().map(FieldTouch::firstLine)
                .map(NavalCommand::enabledRow).toList();
        OrderMenu.onPick = choose;
        OrderMenu.back = back;
        System.out.printf("menu «%s»%n", title);
        for (int i = 0; i < OrderMenu.rows.size(); i++) {
            System.out.printf("  %d %s: %s%n", i, OrderMenu.clickable.get(i) ? "enabled" : "disabled",
                    OrderMenu.rows.get(i).replace("\n", " / "));
        }
    }

}
