package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.List;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;

// One country and one province. No game renderer, event engine, laws or occupation.
class CFG {
    static Game game = new Game();
    static AoCMap map = new AoCMap();
    static EventsManager eventsManager;
    static boolean SPECTATOR_MODE;
}
class Game {
    Civilization civ = new Civilization();
    ReleaseState releaseState162;
    CampaignIdentity399s.Identity campaignIdentity399s;
    boolean human = true;
    int getCivsSize() { return 2; }
    Civilization getCiv(int i) { return civ; }
    Province getProvince(int i) { return new Province(); }
    int getPlayerID_ByCivID(int i) { return human ? 0 : -1; }
    Game_Scenarios getGameScenarios() { return new Game_Scenarios(); }
    int getScenarioID() { return 0; }
}
class AoCMap { String getFile_ActiveMap_Path() { return "Earth/"; } }
class Game_Scenarios {
    static String tag = "kaissreich";
    List<String> lScenarios_TagsList = Arrays.asList(tag);
    String getScenarioTag(int i) { return lScenarios_TagsList.get(i); }
    boolean getScenarioIsInternal(int i) { return true; }
}
class AssetFiles implements Files {
    public FileHandle internal(String path) {
        boolean research = path.endsWith("_RESEARCH.json") || path.equals("frontline/research.json");
        String root = research ? System.getProperty("industry.catalogs", "assets") : "assets";
        return new FileHandle(root + "/" + path);
    }
    public FileHandle external(String path) { throw new AssertionError(path); }
    public FileHandle local(String path) { throw new AssertionError(path); }
    public FileHandle absolute(String path) { throw new AssertionError(path); }
    public FileHandle classpath(String path) { throw new AssertionError(path); }
    public FileHandle getFileHandle(String path, FileType type) { throw new AssertionError(path); }
    public String getExternalStoragePath() { return null; }
    public boolean isExternalStorageAvailable() { return false; }
    public String getLocalStoragePath() { return null; }
    public boolean isLocalStorageAvailable() { return false; }
}
class Civilization {
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    float getStability() { return 1; }
    float getModifier_IncomeProduction() { return 0; }
}
class Province {
    int getCivID() { return 1; }
    String getName() { return "Test"; }
}
class FrontRoster { static int country() { return CFG.game.human ? 1 : 0; } }
class Save_Civ_GameData {
    IndustryRules.Country industry;
    Research.State researchProjects;
}
class Game_Calendar {
    static int turn = 1;
    static int currentTurn() { return turn; }
}
class EventData { static void syncCatalog399s9c() {} }
class SlotRules292 { static int defaultSlots(int a, int b) { return 8; } }
class Law341 { static double factoryBonus(int i) { return 1; } }
class EconomyRules { static int law(Civilization c) { return 0; } }
class SpiritRules { static double extra(Civilization c, int i) { return 0; } }
class Advisors { static double militaryOutputBonus(int i) { return 0; } }
class ConscriptionRules { static float penalty(Civilization c) { return 0; } }
class TradeForecast9b { static boolean playerPreview(int i) { return false; } }
class Occ340 { static double factory(IndustryRules.Site s, int c) { return 1; } }
class AiForceProd399s15 {
    static void injectPlannedEquipmentDemand(int a, double[][] b, double[] d) {}
}
class IndustryUi$Panel {
    int country = 1, productionSource = -1;
    boolean editor, productionHub = true, productionView = true;
    IndustryEvent event;
}
class OrderMenu {
    interface Pick { void choose(int index); }
    static String title;
    static Pick action;
    static List<String> rows;
    static void show(String t, List<String> r, Pick pick, Runnable back) {
        title = t;
        action = pick;
        rows = r;
    }
}
