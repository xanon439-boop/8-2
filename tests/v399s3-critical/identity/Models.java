package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import java.io.*;

class CFG {
    static boolean LOGS;
    static Game game;
    static AoCMap map = new AoCMap("Earth/");
    static void exceptionStack(Throwable error) { throw new AssertionError(error); }
    static boolean readLocalFiles() { return true; }
    static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        try (var stream = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return stream.readObject();
        }
    }
}
class AoCMap {
    private final String path;
    AoCMap(String path) { this.path = path; }
    public String getFile_ActiveMap_Path() { return path; }
}
class Game {
    private final Game_Scenarios gameScenarios = new Game_Scenarios();
    private int scenarioID;
    CampaignIdentity399s.Identity campaignIdentity399s;
    TensionBalance.Snapshot campaignTension;
    public int getScenarioID() { throw new AssertionError(); }
    public void setScenarioID(int row) { throw new AssertionError(); }
    public Game_Scenarios getGameScenarios() { throw new AssertionError(); }
    public void observeLegacy(Save_GameData data) { throw new AssertionError(); }
    public void observeModern(Save_GameData_1 data) { throw new AssertionError(); }
}
class Game_Scenarios {
    List<String> lScenarios_TagsList = List.of("kaissreich", "ordinary", "local-only");
    List<Integer> date = List.of(19360102, 14441111, 17500708);
    List<Boolean> internal = List.of(false, true, false);
    String sActiveScenarioTag = "";
    public String getScenarioTag(int row) { return lScenarios_TagsList.get(row); }
    public boolean getScenarioIsInternal(int row) { return internal.get(row); }
    public int getScenarioYear(int row) { return date.get(row) / 10000; }
    public int getScenarioMonth(int row) { return date.get(row) / 100 % 100; }
    public int getScenarioDay(int row) { return date.get(row) % 100; }
}
class Pick368 {
    static boolean loaded = true;
    static int cacheCiv = 7;
}
class Game_Calendar {
    static int currentTurn() { return 1; }
}
class Kr398g {
    static Map<String, Map<String, Object>> table(String key) {
        if (!key.equals("guardResearchProjects")) throw new AssertionError(key);
        if (IdentityRegression.fileAuthority) return IdentityRegression.selectedGuardTable(key);
        return Map.of("kr_test_recipe", Map.of("name", "KR only"));
    }
}
class Checks398n {
    static Map<String, List<String>> table(String key) { return Map.of(); }
}
class ResearchSettlement {
    static int reloadCount;
    static List<?> projects;
    static int openingAtReload;

    static void reloadCatalog() {
        reloadCount++;
        projects = GuardResearch398n.extend(List.of());
        openingAtReload = IdentityRegression.electionOpening(CFG.game, 19600101);
    }
    static Calendar date(int turn) { throw new AssertionError("fixture is turn 1"); }
}

class SaveManager {
    static String saveTag;
}
