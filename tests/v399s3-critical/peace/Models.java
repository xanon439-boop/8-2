package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class CFG {
    static Game game;
    static PeaceTreaty_Data peaceTreatyData;
    static Toast toast = new Toast();
    static int PLAYER_TURNID;
    static boolean SPECTATOR_MODE;
    static void exceptionStack(Throwable failure) { Fixture.failures.add(failure.getMessage()); }
}

class Toast {
    void setInView(String message) { Fixture.notices.add(message); }
    void setTimeInView(int ms) { Fixture.noticeTime = ms; }
}

class Player {
    int civ = 3;
    int getCivID() { return civ; }
}

class Game {
    final Player activePlayer = new Player();
    int getPlayersSize() { return 1; }
    Player getPlayer(int index) { return activePlayer; }
    public final List<PeaceTreaty_GameData_MessageData> lPeaceTreaties = new ArrayList<>();
    final List<War_GameData> wars = new ArrayList<>();
    final List<Province> provinces = new ArrayList<>();
    final Civilization[] civs = new Civilization[30];
    final Set<String> endedPairs = new HashSet<>();

    Game() {
        for (int i = 0; i < civs.length; i++) civs[i] = new Civilization();
    }

    int getWarsSize() { return wars.size(); }
    War_GameData getWar(int index) { return wars.get(index); }
    int getCivsSize() { return civs.length; }
    Civilization getCiv(int civ) { return civs[civ]; }
    int getProvincesSize() { return provinces.size(); }
    Province getProvince(int province) { return provinces.get(province); }
    int getPeaceTreaty_GameDataID(String tag) {
        for (int i = 0; i < lPeaceTreaties.size(); ++i) {
            if (tag.equals(lPeaceTreaties.get(i).PEACE_TREATY_TAG)) return i;
        }
        return -1;
    }

    boolean getCivsAtWar(int first, int second) {
        String pair = Math.min(first, second) + ":" + Math.max(first, second);
        if (endedPairs.contains(pair)) return false;
        return wars.stream().anyMatch(war -> war.getIsAggressor(first) && war.getIsInDefenders(second)
                || war.getIsInDefenders(first) && war.getIsAggressor(second));
    }

    void removeWarData(int index) { throw new AssertionError("replace"); }

    void removeWarNative399(int index) {
        wars.remove(index);
        PeaceIdentity399.refreshIndexes(this);
    }
}

class War_GameData {
    String WAR_TAG;
    final Set<Integer> attackers = new HashSet<>();
    final Set<Integer> defenders = new HashSet<>();

    War_GameData(String tag, List<Integer> attackers, List<Integer> defenders) {
        WAR_TAG = tag;
        this.attackers.addAll(attackers);
        this.defenders.addAll(defenders);
    }
    boolean getIsAggressor(int civ) { return attackers.contains(civ); }
    boolean getIsInDefenders(int civ) { return defenders.contains(civ); }
}

class Civilization {
    int provinces;
    int puppetOf;
    int getPuppetOfCivID() { return puppetOf; }
    int getNumOfProvinces() { return provinces; }
}

class Province {
    int owner;
    int controller;
    Province(int owner, int controller) { this.owner = owner; this.controller = controller; }
    int getTrueOwnerOfProvince() { return owner; }
    int getCivID() { return controller; }
}

class PeaceTreaty_GameData {
    int iWarID;
    String WAR_TAG;
    boolean pending359e;
    final List<PeaceTreaty_Demands> lCivsDemands_Aggressors = new ArrayList<>();
    final List<PeaceTreaty_Demands> lCivsDemands_Defenders = new ArrayList<>();
    final List<PeaceTreaty_Civs> lCivsData_Aggressors = new ArrayList<>();
    final List<PeaceTreaty_Civs> lCivsData_Defenders = new ArrayList<>();
}

class PeaceTreaty_GameData_MessageData {
    String PEACE_TREATY_TAG;
    PeaceTreaty_GameData peaceTreaty_GameData;
    PeaceTreaty_GameData_MessageData(String tag, PeaceTreaty_GameData peace) {
        PEACE_TREATY_TAG = tag;
        peaceTreaty_GameData = peace;
    }
}

class PeaceTreaty_Civs {
    int iCivID;
    final List<Integer> lProvincesLost = new ArrayList<>();
    PeaceTreaty_Civs(int civ, Integer... lost) {
        iCivID = civ;
        lProvincesLost.addAll(Arrays.asList(lost));
    }
}

class PeaceTreaty_Demands {
    int iCivID;
    boolean peaceTreatyAccepted;
    int iPaysWarReparationsToCivID;
    int iWillBecomeVassalOfCivID;
    final List<Integer> lDemands = new ArrayList<>();
    final List<Integer> lWarReparationsFromCivsID = new ArrayList<>();
    final List<Integer> lWillVassalizeCivsID = new ArrayList<>();
    final List<PeaceTreaty_ReleaseableVassals> lReleasableCivs = new ArrayList<>();
    final List<PeaceTreaty_ReleaseableVassals_TakeConrol> lReleasableCivs_TakeControl = new ArrayList<>();
    PeaceTreaty_Demands(int civ) { iCivID = civ; }
}

class PeaceTreaty_ReleaseableVassals {
    int iCivID;
    int iReleasesToCivID;
    final List<Integer> lProvinces = new ArrayList<>();
}

class PeaceTreaty_ReleaseableVassals_TakeConrol {
    int iFromCivID;
    int iVassalCivID;
}

class PeaceTreaty_Data {
    PeaceTreaty_GameData peaceTreatyGameData;
    PeaceTreaty_Data(PeaceTreaty_GameData peace) { peaceTreatyGameData = peace; }
    void preparePeaceTreatyToSend(int civ) {
        for (PeaceTreaty_Demands demand : peaceTreatyGameData.lCivsDemands_Aggressors) {
            if (demand.iCivID == civ) demand.peaceTreatyAccepted = true;
        }
        for (PeaceTreaty_Demands demand : peaceTreatyGameData.lCivsDemands_Defenders) {
            if (demand.iCivID == civ) demand.peaceTreatyAccepted = true;
        }
    }
}

class WarDiplomacyRules {
    static final Map<String, WarLedger> LEDGERS = new HashMap<>();
    static final ThreadLocal<Boolean> FORCED_PEACE = new ThreadLocal<>();
    static final class WarLedger { boolean peaceTriggered; }
    static boolean allMajorsCapitulated(War_GameData war, boolean side, WarLedger ledger) { return false; }
    static boolean isForcedWar(int index) { return false; }
    static void onPeaceTreatySent(PeaceTreaty_GameData peace) { throw new AssertionError("replace"); }
    static void transferEquipmentReparations(PeaceTreaty_GameData peace) {
        Fixture.equipment++;
        if (Fixture.fault == 4) throw new IllegalStateException("equipment failure");
    }
    static void applyTreatyDmz(PeaceTreaty_GameData peace) { Fixture.dmz++; }
    static void syncPersistence() { Fixture.sync++; }
}

class DiplomacyManager {
    static void acceptPeaceTreaty(int civ, String tag) { throw new AssertionError("replace"); }
    static void acceptPeaceNative399(int civ, int index) { throw new AssertionError("replace"); }
    static void declinePeaceTreaty(int civ, String tag) { throw new AssertionError("replace"); }
    static void declinePeaceNative399(int civ, int index) { CFG.game.lPeaceTreaties.remove(index); }
    static void sendPeaceTreaty(boolean aggressor, int civ, PeaceTreaty_GameData peace) { throw new AssertionError("replace"); }
    static void sendPeaceNative399(boolean aggressor, int civ, PeaceTreaty_GameData peace) { throw new AssertionError("replace"); }
}

class WarRepair195 {
    static boolean pendingTreaty(int index) { throw new AssertionError("replace"); }
}

class Message {
    String TAG;
}

class Message_PeaceTreaty extends Message {
    Message_PeaceTreaty(String tag) { TAG = tag; }
    void onAccept(int civ) { throw new AssertionError("replace"); }
    void onAction(int messageIndex) { throw new AssertionError("replace"); }
}

class Fixture {
    static final List<String> failures = new ArrayList<>();
    static final List<String> notices = new ArrayList<>();
    static int noticeTime;
    static int fault;
    static int viewed;
    static boolean rejectNative() { return fault == 1; }
    static void cleanup() {
        if (fault == 3) throw new IllegalStateException("native callback failure");
    }
    static int queued;

    static void view(int index) { viewed = index; }

    static void queue(PeaceTreaty_GameData peace) {
        ++queued;
        CFG.game.lPeaceTreaties.add(new PeaceTreaty_GameData_MessageData("sent-" + peace.WAR_TAG, peace));
        WarDiplomacyRules.onPeaceTreatySent(peace);
    }

    static int settlements;
    static int equipment;
    static int dmz;
    static int sync;
    static boolean reenter;
    static String lastWar;

    static void commit(int index) {
        PeaceTreaty_GameData_MessageData message = CFG.game.lPeaceTreaties.get(index);
        PeaceTreaty_GameData treaty = message.peaceTreaty_GameData;
        settlements++;
        lastWar = treaty.WAR_TAG;
        for (PeaceTreaty_Demands demand : treaty.lCivsDemands_Aggressors) {
            for (int province : demand.lDemands) {
                CFG.game.getProvince(province).owner = demand.iCivID;
                CFG.game.getProvince(province).controller = demand.iCivID;
            }
            for (int vassal : demand.lWillVassalizeCivsID) {
                CFG.game.getCiv(vassal).puppetOf = demand.iCivID;
            }
            for (PeaceTreaty_ReleaseableVassals_TakeConrol take : demand.lReleasableCivs_TakeControl) {
                CFG.game.getCiv(take.iVassalCivID).puppetOf = demand.iCivID;
                for (PeaceTreaty_Demands donor : treaty.lCivsDemands_Defenders) {
                    if (donor.iCivID != take.iFromCivID) continue;
                    for (PeaceTreaty_ReleaseableVassals release : donor.lReleasableCivs) {
                        if (release.iCivID != take.iVassalCivID) continue;
                        for (int province : release.lProvinces) {
                            CFG.game.getProvince(province).owner = take.iVassalCivID;
                        }
                    }
                }
            }
        }
        if (reenter) DiplomacyManager.acceptPeaceTreaty(treaty.lCivsDemands_Defenders.get(0).iCivID, message.PEACE_TREATY_TAG);
        if (fault == 2) throw new IndexOutOfBoundsException("native settlement fault");
    }
}
