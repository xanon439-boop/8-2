package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Probe {
    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }

    private static Game reset(boolean yearBan) {
        CFG.game = new Game();
        WarState.yearBan = yearBan;
        WarState.bypass = false;
        WarState.claims.clear();
        WarState.consumed = 0;
        PartyGovernment.canClaim = true;
        return CFG.game;
    }

    private static AI_WarPreparations queue(int from, int target, int turns) {
        CivPlans plans = CFG.game.getCiv(from).civGameData.civPlans;
        AI_WarPreparations row = new AI_WarPreparations(target, turns);
        plans.warPreparations.add(row);
        plans.iWarPreparationsSize++;
        return row;
    }

    private static CivPlans plans(int from) {
        return CFG.game.getCiv(from).civGameData.civPlans;
    }

    private static int notices(int civ) {
        return CFG.game.getCiv(civ).civGameData.civilization_Diplomacy_GameData
                .messageBox.messages.size();
    }

    private static void validClaim(int from, int target) {
        WarState.claims.add(Game.pair(from, target));
    }

    public static void main(String[] args) {
        Game game = reset(true);
        queue(1, 3, 1);
        Turn_NewTurn.tick(1);
        if (args.length == 1 && args[0].equals("baseline")) {
            check(game.getCivsAtWar(1, 3) && notices(1) == 1, "stock ban bypass was reproduced");
            game = reset(false);
            queue(1, 3, 1);
            queue(1, 4, 2);
            Turn_NewTurn.tick(1);
            check(plans(1).warPreparations.isEmpty(), "stock wrong-index deletion was reproduced");
            System.out.println("BASELINE reproduced ban bypass and unrelated row deletion");
            return;
        }
        check(game.attempts == 0 && notices(1) == 0 && plans(1).warPreparations.isEmpty(),
                "no claim during ban");

        game = reset(false);
        queue(1, 3, 1);
        Turn_NewTurn.tick(1);
        check(game.attempts == 0 && notices(1) == 0 && plans(1).warPreparations.isEmpty(),
                "expired or missing claim after ban");

        game = reset(true);
        validClaim(1, 3);
        queue(1, 3, 1);
        Turn_NewTurn.tick(1);
        check(game.getCivsAtWar(1, 3) && WarState.consumed == 1 && notices(1) == 1,
                "ban-year valid-claim exception");

        game = reset(false);
        validClaim(1, 3);
        queue(1, 3, 1);
        PartyGovernment.canClaim = false;
        Turn_NewTurn.tick(1);
        check(game.attempts == 0 && WarState.consumed == 0 && notices(1) == 0,
                "government restriction");

        game = reset(false);
        validClaim(1, 3);
        queue(1, 3, 1);
        game.truceOrOtherCoreRejection = true;
        Turn_NewTurn.tick(1);
        check(game.attempts == 1 && WarState.consumed == 0 && notices(1) == 0
                && plans(1).warPreparations.isEmpty(), "rejection in common engine");

        game = reset(false);
        validClaim(1, 3);
        validClaim(3, 1);
        queue(1, 3, 0);
        AI_WarPreparations lower = queue(1, 4, 4);
        queue(1, 3, 1);
        AI_WarPreparations higher = queue(1, 5, 4);
        queue(3, 1, 1);
        Turn_NewTurn.tick(1);
        Turn_NewTurn.tick(3);
        Turn_NewTurn.tick(1);
        check(game.attempts == 1 && game.tensionWrites == 1 && WarState.consumed == 1,
                "duplicate and reentry effects");
        check(notices(1) == 1 && notices(3) == 1, "one message per party");
        check(WarState.claims.contains(Game.pair(3, 1)), "defender claim retained");
        check(plans(1).iWarPreparationsSize == 2 && lower.iNumOfTurnsLeft == 2
                && higher.iNumOfTurnsLeft == 2 && plans(3).iWarPreparationsSize == 0,
                "both unrelated rows tick once per turn, opposing rows removed");

        game = reset(false);
        validClaim(1, 3);
        queue(1, 3, 1);
        queue(2, 3, 1);
        Turn_NewTurn.tick(1);
        Turn_NewTurn.tick(2);
        check(game.getCivsAtWar(1, 3) && !game.getCivsAtWar(2, 3)
                && WarState.consumed == 1 && notices(2) == 0, "joint preparation checks each claim");

        game = reset(false);
        queue(1, 3, 1);
        WarState.bypass = true;
        Turn_NewTurn.tick(1);
        check(game.attempts == 0 && notices(1) == 0, "queued action cannot inherit script exemption");
        check(WarDiplomacyRules.declareWithClaim(game, 1, 3, false)
                && WarState.consumed == 0, "common entry still supports deliberate exemption");

        System.out.println("PATCHED passed 8 queue cases");
    }
}

final class CFG {
    static Game game;
}

final class WarState {
    static final Set<Integer> claims = new HashSet<>();
    static boolean yearBan, bypass;
    static int consumed;

    static boolean isWarBannedByYear() { return yearBan; }
    static boolean isBypassingClaim() { return bypass; }
    static boolean hasValidClaim(int a, int b) { return bypass || claims.contains(Game.pair(a, b)); }
    static void consumeClaim(int a, int b) {
        if (!claims.remove(Game.pair(a, b))) throw new AssertionError("duplicate claim consumption");
        consumed++;
    }
}

final class PartyGovernment {
    static boolean canClaim;
    static boolean claim(int civ) { return canClaim; }
}

final class Game {
    final Civilization[] civs = new Civilization[6];
    final Set<Integer> wars = new HashSet<>();
    boolean truceOrOtherCoreRejection;
    int attempts, tensionWrites;

    Game() {
        for (int i = 0; i < civs.length; i++) civs[i] = new Civilization();
    }

    static int pair(int a, int b) { return a * 100 + b; }
    Player getPlayer(int id) { return new Player(id); }
    Civilization getCiv(int id) { return civs[id]; }
    boolean getCivsAtWar(int a, int b) { return wars.contains(pair(a, b)); }

    void declareWar(int a, int b, boolean bypassBorder) {
        if (bypassBorder) throw new AssertionError("player queue requested border exemption");
        attempts++;
        if (truceOrOtherCoreRejection || getCivsAtWar(a, b)) return;
        wars.add(pair(a, b));
        wars.add(pair(b, a));
        tensionWrites++;
        clearAgainst(a, b);
        clearAgainst(b, a);
        getCiv(b).civGameData.civilization_Diplomacy_GameData.messageBox.addMessage(new Message_War(a, b));
    }

    private void clearAgainst(int from, int target) {
        CivPlans plans = getCiv(from).civGameData.civPlans;
        plans.warPreparations.removeIf(entry -> entry.onCivID == target);
        plans.iWarPreparationsSize = plans.warPreparations.size();
    }
}

final class Player {
    final int id;
    Player(int id) { this.id = id; }
    int getCivID() { return id; }
}

final class Civilization {
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
}

final class Save_Civ_GameData {
    final CivPlans civPlans = new CivPlans();
    final Civilization_Diplomacy_GameData civilization_Diplomacy_GameData = new Civilization_Diplomacy_GameData();
}

final class CivPlans {
    final List<AI_WarPreparations> warPreparations = new ArrayList<>();
    int iWarPreparationsSize;
}

final class AI_WarPreparations {
    final int onCivID;
    int iNumOfTurnsLeft;

    AI_WarPreparations(int target, int turns) {
        onCivID = target;
        iNumOfTurnsLeft = turns;
    }
}

final class Civilization_Diplomacy_GameData {
    final MessageBox_GameData messageBox = new MessageBox_GameData();
}

final class MessageBox_GameData {
    final List<Message> messages = new ArrayList<>();
    void addMessage(Message message) { messages.add(message); }
}

class Message {}
final class Message_War extends Message {
    Message_War(int from, int to) {}
}
