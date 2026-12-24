package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

class CFG {
    static Game game;
    static AoCMap map;
    static MenuManager menuManager;
    static Toast toast;
}

class AoCMap {
    String path = "Earth/";

    int getActiveMapID() {
        return 0;
    }

    int getNumOfMaps() {
        return 1;
    }

    String getFile_ActiveMap_Path() {
        return path;
    }
}

class Game {
    int scenarioId;
    CampaignIdentity399s.Identity campaignIdentity399s;
    final Game_Scenarios scenarios = new Game_Scenarios();
    final Civilization civ = new Civilization();

    int getScenarioID() {
        return scenarioId;
    }

    Game_Scenarios getGameScenarios() {
        return scenarios;
    }

    int getCivsSize() {
        return 2;
    }

    Civilization getCiv(int id) {
        return civ;
    }
}

class Game_Scenarios {
    final List<String> lScenarios_TagsList = new ArrayList<>();
    final List<Boolean> isInternal = new ArrayList<>();

    String getScenarioTag(int index) {
        return lScenarios_TagsList.get(index);
    }

    boolean getScenarioIsInternal(int index) {
        return isInternal.get(index);
    }
}

class Civilization {
    String tag = "jap";
    boolean subject = true;
    Save_Civ_GameData civGameData;

    String getCivTag() {
        return tag;
    }

    boolean isVassal() {
        return subject;
    }
}

class CivilConflictIdentity281 {
    static String focusTag(int civ, String tag) {
        return tag;
    }
}

class ScenarioReview {
    static boolean beforeSave() {
        return false;
    }
}

class SeaMap {
    static String notice;

    static void note(String value) {
        notice = value;
    }
}
