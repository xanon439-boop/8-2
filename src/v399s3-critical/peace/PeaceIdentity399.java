package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@SuppressWarnings("unchecked")
final class PeaceIdentity399 {
    private static PeaceTreaty_GameData_MessageData answering;
    private static boolean nativeStarted;
    private static boolean nativeSucceeded;

    private PeaceIdentity399() {}

    private static List<PeaceTreaty_GameData_MessageData> rows(Game game) {
        return game.lPeaceTreaties;
    }

    private static List<PeaceTreaty_Demands> aggressors(PeaceTreaty_GameData treaty) {
        return treaty.lCivsDemands_Aggressors;
    }

    private static List<PeaceTreaty_Demands> defenders(PeaceTreaty_GameData treaty) {
        return treaty.lCivsDemands_Defenders;
    }

    private static <T> List<T> entries(List<?> list) {
        return (List<T>) list;
    }


    private static int warIndex(Game game, String tag) {
        if (game == null || tag == null || tag.length() == 0) return -1;
        int found = -1;
        for (int index = 0; index < game.getWarsSize(); index++) {
            War_GameData war = game.getWar(index);
            if (war != null && tag.equals(war.WAR_TAG)) {
                if (found >= 0) return -1;
                found = index;
            }
        }
        return found;
    }

    private static int refresh(Game game, PeaceTreaty_GameData treaty) {
        if (treaty == null) return -1;
        treaty.iWarID = warIndex(game, treaty.WAR_TAG);
        return treaty.iWarID;
    }

    static synchronized void removeWar(Game game, int index) {
        game.removeWarNative399(index);
    }

    static synchronized boolean validToQueue(PeaceTreaty_GameData treaty) {
        Game game = CFG.game;
        int active = refresh(game, treaty);
        return active >= 0 && valid(game, game.getWar(active), treaty);
    }

    static synchronized void refreshIndexes(Game game) {
        if (game == null) return;
        if (rows(game) != null) {
            for (PeaceTreaty_GameData_MessageData row : rows(game)) {
                if (row != null) refresh(game, row.peaceTreaty_GameData);
            }
        }
        if (game == CFG.game && CFG.peaceTreatyData != null) {
            refresh(game, CFG.peaceTreatyData.peaceTreatyGameData);
        }
    }

    static synchronized boolean pending(int warIndex) {
        Game game = CFG.game;
        if (game == null || rows(game) == null || warIndex < 0 || warIndex >= game.getWarsSize()) return false;
        War_GameData war = game.getWar(warIndex);
        if (war == null || war.WAR_TAG == null) return false;
        for (PeaceTreaty_GameData_MessageData row : rows(game)) {
            if (row != null && row.peaceTreaty_GameData != null
                    && war.WAR_TAG.equals(row.peaceTreaty_GameData.WAR_TAG)
                    && warIndex(game, war.WAR_TAG) == warIndex
                    && valid(game, war, row.peaceTreaty_GameData)) return true;
        }
        return false;
    }

    private static int index(Game game, String proposal) {
        if (game == null || rows(game) == null || proposal == null || proposal.length() == 0) return -1;
        int found = -1;
        for (int i = 0; i < rows(game).size(); i++) {
            PeaceTreaty_GameData_MessageData row = rows(game).get(i);
            if (row != null && proposal.equals(row.PEACE_TREATY_TAG)) {
                if (found >= 0) return -1;
                found = i;
            }
        }
        return found;
    }

    private static PeaceTreaty_GameData_MessageData queued(Game game, PeaceTreaty_GameData treaty) {
        if (game == null || rows(game) == null || treaty == null) return null;
        PeaceTreaty_GameData_MessageData found = null;
        for (PeaceTreaty_GameData_MessageData row : rows(game)) {
            if (row != null && row.peaceTreaty_GameData == treaty) {
                if (found != null) return null;
                found = row;
            }
        }
        if (found == null || index(game, found.PEACE_TREATY_TAG) < 0) return null;
        return found;
    }

    static synchronized boolean prepareQueued(PeaceTreaty_GameData treaty) {
        Game game = CFG.game;
        if (queued(game, treaty) == null) return false;
        int war = refresh(game, treaty);
        return war >= 0 && valid(game, game.getWar(war), treaty);
    }

    static synchronized int viewIndex(String proposal) {
        Game game = CFG.game;
        int row = index(game, proposal);
        if (row < 0) return -1;
        PeaceTreaty_GameData treaty = rows(game).get(row).peaceTreaty_GameData;
        int war = refresh(game, treaty);
        return war >= 0 && valid(game, game.getWar(war), treaty) ? row : -1;
    }

    static synchronized boolean alreadySent(Game game, int warIndex, int first, int second) {
        if (game == null || rows(game) == null || warIndex < 0 || warIndex >= game.getWarsSize()) return false;
        War_GameData war = game.getWar(warIndex);
        if (war == null || war.WAR_TAG == null || warIndex(game, war.WAR_TAG) != warIndex) return false;
        for (PeaceTreaty_GameData_MessageData row : rows(game)) {
            if (row == null || row.peaceTreaty_GameData == null) continue;
            PeaceTreaty_GameData treaty = row.peaceTreaty_GameData;
            if (war.WAR_TAG.equals(treaty.WAR_TAG) && demand(treaty, first) != null
                    && demand(treaty, second) != null && valid(game, war, treaty)) return true;
        }
        return false;
    }

    static synchronized void send(boolean ignoredAggressor, int civ, PeaceTreaty_GameData treaty) {
        Game game = CFG.game;
        if (answering != null || CFG.peaceTreatyData == null
                || CFG.peaceTreatyData.peaceTreatyGameData != treaty || queued(game, treaty) != null) return;
        int warIndex = refresh(game, treaty);
        if (warIndex < 0 || demand(treaty, civ) == null) return;
        War_GameData war = game.getWar(warIndex);
        if (!validSeats(game, war, treaty)
                || (ready(aggressors(treaty), -1) && ready(defenders(treaty), -1))) return;
        DiplomacyManager.sendPeaceNative399(war.getIsAggressor(civ), civ, treaty);
    }

    static synchronized void accept(int civ, String proposal) {
        Game game = CFG.game;
        if (answering != null) return;
        int index = index(game, proposal);
        if (index < 0) return;
        PeaceTreaty_GameData_MessageData row = rows(game).get(index);
        PeaceTreaty_GameData treaty = row.peaceTreaty_GameData;
        PeaceTreaty_Demands demand = demand(treaty, civ);
        if (demand == null || demand.peaceTreatyAccepted) return;
        int war = refresh(game, treaty);
        if (war < 0 || !valid(game, game.getWar(war), treaty)) {
            rows(game).remove(index);
            return;
        }
        boolean finalAnswer = ready(aggressors(treaty), civ)
                && ready(defenders(treaty), civ);
        beginAnswer(row);
        boolean returned = false;
        try {
            DiplomacyManager.acceptPeaceNative399(civ, index);
            returned = true;
            if (finalAnswer && !nativeStarted) reportFailure(new IllegalStateException("Native settlement declined to start"));
        } catch (RuntimeException failure) {
            reportFailure(failure);
        } finally {
            if (nativeSucceeded) rows(game).remove(row);
            if (!nativeStarted && (finalAnswer || !returned)) demand.peaceTreatyAccepted = false;
            endAnswer();
        }
    }

    static synchronized void decline(int civ, String proposal) {
        Game game = CFG.game;
        if (answering != null) return;
        int index = index(game, proposal);
        if (index < 0) return;
        PeaceTreaty_GameData_MessageData row = rows(game).get(index);
        PeaceTreaty_GameData treaty = row.peaceTreaty_GameData;
        PeaceTreaty_Demands demand = demand(treaty, civ);
        if (demand == null || demand.peaceTreatyAccepted) return;
        int war = refresh(game, treaty);
        if (war < 0 || !valid(game, game.getWar(war), treaty)) {
            rows(game).remove(index);
            return;
        }
        answering = row;
        try {
            DiplomacyManager.declinePeaceNative399(civ, index);
        } finally {
            answering = null;
        }
    }

    static synchronized void force(PeaceTreaty_GameData treaty) {
        Game game = CFG.game;
        if (answering != null) return;
        PeaceTreaty_GameData_MessageData row = queued(game, treaty);
        if (row == null) return;
        if (ready(aggressors(treaty), -1) && ready(defenders(treaty), -1)) return;
        int index = index(game, row.PEACE_TREATY_TAG);
        int war = refresh(game, treaty);
        if (war < 0 || !valid(game, game.getWar(war), treaty)) {
            rows(game).remove(index);
            return;
        }
        List<PeaceTreaty_Demands> approvals = new ArrayList<>();
        beginAnswer(row);
        try {
            approve(aggressors(treaty), approvals);
            approve(defenders(treaty), approvals);
            DiplomacyManager.acceptPeaceNative399(aggressors(treaty).get(0).iCivID, index);
            if (!nativeStarted) reportFailure(new IllegalStateException("Native settlement declined to start"));
            if (nativeSucceeded) {
                rows(game).remove(row);
                WarDiplomacyRules.transferEquipmentReparations(treaty);
                WarDiplomacyRules.applyTreatyDmz(treaty);
                WarDiplomacyRules.syncPersistence();
            }
        } catch (RuntimeException failure) {
            reportFailure(failure);
        } finally {
            if (!nativeStarted) {
                for (PeaceTreaty_Demands demand : approvals) demand.peaceTreatyAccepted = false;
            }
            endAnswer();
        }
    }

    private static void approve(List<PeaceTreaty_Demands> demands, List<PeaceTreaty_Demands> approvals) {
        for (PeaceTreaty_Demands demand : demands) {
            if (!demand.peaceTreatyAccepted) {
                approvals.add(demand);
                demand.peaceTreatyAccepted = true;
            }
        }
    }

    private static void beginAnswer(PeaceTreaty_GameData_MessageData row) {
        answering = row;
        nativeStarted = false;
        nativeSucceeded = false;
    }

    private static void endAnswer() {
        answering = null;
        nativeStarted = false;
        nativeSucceeded = false;
    }

    static void nativeStarted() {
        nativeStarted = true;
    }

    static void nativeSucceeded() {
        nativeSucceeded = true;
    }

    static void reportFailure(Throwable failure) {
        String stage = nativeSucceeded ? "Peace treaty post-settlement effects failed"
                : nativeStarted ? "Peace treaty settlement interrupted; automatic replay disabled"
                : "Peace treaty not started; approval restored";
        String proposal = answering == null ? "" : answering.PEACE_TREATY_TAG;
        CFG.exceptionStack(new IllegalStateException(stage + " (" + proposal + ")", failure));
        if (answering == null || CFG.SPECTATOR_MODE || CFG.toast == null || CFG.game == null) return;
        int playerIndex = CFG.PLAYER_TURNID;
        if (playerIndex < 0 || playerIndex >= CFG.game.getPlayersSize()) return;
        Player player = CFG.game.getPlayer(playerIndex);
        if (player == null || demand(answering.peaceTreaty_GameData, player.getCivID()) == null) return;
        String notice = nativeSucceeded ? "和约已执行，后续赔款或非军事区处理失败。"
                : nativeStarted ? "和约执行已中断，系统不会自动重试。"
                : "和约尚未执行，可以重试。";
        CFG.toast.setInView(notice);
        CFG.toast.setTimeInView(3500);
    }

    private static boolean ready(List<PeaceTreaty_Demands> demands, int civ) {
        for (PeaceTreaty_Demands demand : demands) {
            if (demand.iCivID != civ && !demand.peaceTreatyAccepted) return false;
        }
        return true;
    }

    private static PeaceTreaty_Demands demand(PeaceTreaty_GameData treaty, int civ) {
        if (treaty == null || aggressors(treaty) == null || defenders(treaty) == null) return null;
        for (PeaceTreaty_Demands demand : aggressors(treaty)) {
            if (demand != null && demand.iCivID == civ) return demand;
        }
        for (PeaceTreaty_Demands demand : defenders(treaty)) {
            if (demand != null && demand.iCivID == civ) return demand;
        }
        return null;
    }

    private static boolean civExists(Game game, int civ) {
        return civ > 0 && civ < game.getCivsSize() && game.getCiv(civ) != null;
    }

    private static int side(War_GameData war, int civ) {
        return war.getIsAggressor(civ) ? 1 : war.getIsInDefenders(civ) ? 2 : 0;
    }

    private static boolean validSeats(Game game, War_GameData war, PeaceTreaty_GameData treaty) {
        if (war == null || treaty == null) return false;
        Set<Integer> civs = new HashSet<>();
        if (!validSide(game, war, aggressors(treaty), 1, civs)
                || !validSide(game, war, defenders(treaty), 2, civs)) return false;
        for (PeaceTreaty_Demands attacker : aggressors(treaty)) {
            for (PeaceTreaty_Demands defender : defenders(treaty)) {
                if (game.getCivsAtWar(attacker.iCivID, defender.iCivID)
                        || game.getCivsAtWar(defender.iCivID, attacker.iCivID)) return true;
            }
        }
        return false;
    }

    private static boolean validSide(Game game, War_GameData war, List<PeaceTreaty_Demands> demands,
            int expectedSide, Set<Integer> civs) {
        if (demands == null || demands.isEmpty()) return false;
        for (PeaceTreaty_Demands demand : demands) {
            if (demand == null || !civExists(game, demand.iCivID)
                    || side(war, demand.iCivID) != expectedSide || !civs.add(demand.iCivID)) return false;
        }
        return true;
    }

    private static boolean valid(Game game, War_GameData war, PeaceTreaty_GameData treaty) {
        if (!validSeats(game, war, treaty)) return false;
        Map<Integer, Integer> source = new HashMap<>();
        if (!sources(treaty.lCivsData_Aggressors, war, 1, source)
                || !sources(treaty.lCivsData_Defenders, war, 2, source)) return false;
        Set<Integer> transferred = new HashSet<>();
        return terms(game, war, treaty, aggressors(treaty), source, transferred)
                && terms(game, war, treaty, defenders(treaty), source, transferred);
    }

    private static boolean sources(List<PeaceTreaty_Civs> sides, War_GameData war, int expectedSide,
            Map<Integer, Integer> source) {
        if (sides == null) return false;
        for (PeaceTreaty_Civs civ : sides) {
            if (civ == null || civ.lProvincesLost == null || side(war, civ.iCivID) != expectedSide) return false;
            for (Integer province : PeaceIdentity399.<Integer>entries(civ.lProvincesLost)) {
                if (province == null) return false;
                Integer previous = source.put(province, civ.iCivID);
                if (previous != null && previous != civ.iCivID) return false;
            }
        }
        return true;
    }

    private static boolean terms(Game game, War_GameData war, PeaceTreaty_GameData treaty,
            List<PeaceTreaty_Demands> demands, Map<Integer, Integer> source, Set<Integer> transferred) {
        for (PeaceTreaty_Demands demand : demands) {
            int recipient = demand.iCivID;
            if (demand.lDemands == null || demand.lReleasableCivs == null || demand.lReleasableCivs_TakeControl == null
                    || demand.lWarReparationsFromCivsID == null || demand.lWillVassalizeCivsID == null) return false;
            for (Integer province : PeaceIdentity399.<Integer>entries(demand.lDemands)) {
                if (province == null) return false;
                Integer owner = source.get(province);
                if (owner == null || !heldBy(game, war, province, owner)
                        || (owner != recipient && !opposed(war, recipient, owner))
                        || !transferred.add(province)) return false;
            }
            for (Integer from : PeaceIdentity399.<Integer>entries(demand.lWarReparationsFromCivsID)) {
                if (from == null || !opposed(war, recipient, from) || demand(treaty, from) == null) return false;
            }
            for (Integer from : PeaceIdentity399.<Integer>entries(demand.lWillVassalizeCivsID)) {
                if (from == null || !opposed(war, recipient, from) || demand(treaty, from) == null) return false;
                int currentMaster = game.getCiv(from).getPuppetOfCivID();
                if (currentMaster > 0 && currentMaster != from && currentMaster != recipient
                        && !opposed(war, recipient, currentMaster)) return false;
            }
            if (demand.iPaysWarReparationsToCivID > 0 && !opposed(war, recipient, demand.iPaysWarReparationsToCivID)) return false;
            if (demand.iWillBecomeVassalOfCivID > 0 && !opposed(war, recipient, demand.iWillBecomeVassalOfCivID)) return false;
            for (PeaceTreaty_ReleaseableVassals_TakeConrol term : PeaceIdentity399.<PeaceTreaty_ReleaseableVassals_TakeConrol>entries(demand.lReleasableCivs_TakeControl)) {
                if (term == null || !opposed(war, recipient, term.iFromCivID) || !civExists(game, term.iVassalCivID)) return false;
                PeaceTreaty_Demands from = demand(treaty, term.iFromCivID);
                if (from == null) return false;
                PeaceTreaty_ReleaseableVassals release = release(from, term.iVassalCivID);
                if (release == null || release.iReleasesToCivID != recipient || release.lProvinces == null) return false;
                if (game.getCiv(term.iVassalCivID).getNumOfProvinces() > 0
                        && game.getCiv(term.iVassalCivID).getPuppetOfCivID() != term.iFromCivID) return false;
                for (Integer province : PeaceIdentity399.<Integer>entries(release.lProvinces)) {
                    if (province == null || !heldBy(game, war, province, term.iFromCivID)
                            || !transferred.add(province)) return false;
                }
            }
        }
        return true;
    }

    private static PeaceTreaty_ReleaseableVassals release(PeaceTreaty_Demands from, int civ) {
        if (from.lReleasableCivs == null) return null;
        for (PeaceTreaty_ReleaseableVassals release : PeaceIdentity399.<PeaceTreaty_ReleaseableVassals>entries(from.lReleasableCivs)) {
            if (release != null && release.iCivID == civ) return release;
        }
        return null;
    }

    private static boolean heldBy(Game game, War_GameData war, int index, int expectedOwner) {
        if (index < 0 || index >= game.getProvincesSize()) return false;
        Province province = game.getProvince(index);
        if (province == null || province.getTrueOwnerOfProvince() != expectedOwner) return false;
        int controller = province.getCivID();
        return controller == expectedOwner || side(war, controller) != 0;
    }

    private static boolean opposed(War_GameData war, int first, int second) {
        int firstSide = side(war, first);
        int secondSide = side(war, second);
        return firstSide != 0 && secondSide != 0 && firstSide != secondSide;
    }
}
