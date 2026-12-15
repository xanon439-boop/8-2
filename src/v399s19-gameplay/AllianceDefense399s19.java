package age.of.civilizations2.jakowski.lukasz;

/** Offer independent AI members the defense of the original target only. */
public final class AllianceDefense399s19 {
    private AllianceDefense399s19() {}

    // Native joins notify both sides and refresh all war histories. Rotate scan
    // order so a crowded scenario can resume next turn without saved cursors.
    private static final int MAX_WARS = 128;
    private static final int MAX_PAIRS = 8192;
    private static final int MAX_JOINS = 16;

    private static boolean active(Game game, int id, WarDiplomacyRules$WarLedger ledger) {
        if (!FrontlineRules.valid(id) || (ledger != null && ledger.capitulated.contains(id))) return false;
        Civilization civ = game.getCiv(id);
        return civ.getNumOfProvinces() > 0 && civ.getIdeologyID() != CFG.ideologiesManager.REBELS_ID
                && !PartyRoutes.managedRebel(id);
    }

    // Game.joinWar may override the supplied war with the first matching ally's
    // war. Eligible candidates are at peace with every attacker, so none can
    // be this match. A newly added ally can match only this same war.
    private static boolean routesTo(Game game, Alliance roster, War_GameData war,
                                    int wi, int defender, int attacker) {
        boolean found = false, matched = false;
        for (int i = 0; i < roster.getCivilizationsSize(); i++) {
            int member = roster.getCivilization(i);
            if (!FrontlineRules.valid(member)) return false;
            if (member == defender) found = true;
            if (matched || game.getCiv(member).getNumOfProvinces() <= 0
                    || !game.getCivsAtWar(attacker, member)) continue;
            int selected = game.getWarID(member, attacker);
            if (selected < 0) continue;
            if (selected != wi || !war.getIsDefender(member)) return false;
            matched = true;
        }
        return found && matched;
    }

    private static boolean hasCall(Civilization civ, War_GameData war) {
        Civilization_Diplomacy_GameData diplomacy = civ.getCivilization_Diplomacy_GameData();
        if (diplomacy == null || diplomacy.messageBox == null) return true;
        MessageBox_GameData box = diplomacy.messageBox;
        for (int i = 0; i < box.getMessagesSize(); i++) {
            Message call = box.getMessage(i);
            if (!(call instanceof Message_CallToArms)) continue;
            // acceptCallToArms awards relations even for an existing enemy.
            // Leave a pending request involving that enemy to the native AI.
            if (war.getIsAggressor(call.iValue)
                    || (war.getIsAggressor(call.iFromCivID) && war.getIsDefender(call.iValue))) return true;
        }
        return false;
    }

    private static boolean hostile(Game game, int ai, int other) {
        return game.getCivsAtWar(ai, other) || game.getCivsAtWar(other, ai)
                || game.getWarID(ai, other) >= 0;
    }

    private static boolean compatible(Game game, War_GameData war, int ai) {
        for (int i = 0; i < war.getDefendersSize(); i++) {
            int ally = war.getDefenderID(i).getCivID();
            if (!FrontlineRules.valid(ally) || hostile(game, ai, ally)) return false;
        }
        // addDefender makes every aggressor hostile. Truces and pacts use
        // symmetric storage in Game. joinWar clears military access in both
        // directions only with the first aggressor passed to joinAWar.
        for (int i = 0; i < war.getAggressorsSize(); i++) {
            int enemy = war.getAggressorID(i).getCivID();
            if (!FrontlineRules.valid(enemy) || game.getCivsAreAllied(ai, enemy)
                    || game.getCiv(enemy).getPuppetOfCivID() == ai
                    || (i > 0 && (game.getMilitaryAccess(ai, enemy) > 0
                            || game.getMilitaryAccess(enemy, ai) > 0))
                    || game.getCivTruce(ai, enemy) > 0 || game.getCivNonAggressionPact(ai, enemy) > 0
                    || game.getDefensivePact(ai, enemy) > 0 || game.getGuarantee(ai, enemy) > 0
                    || game.getGuarantee(enemy, ai) > 0 || hostile(game, ai, enemy)) return false;
        }
        return true;
    }

    public static void tick() {
        Game game = CFG.game;
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.landEnabled || game == null || CFG.ideologiesManager == null
                || WarRepair195.conferenceOpen()) return;
        int wars = game.getWarsSize(), pairs = MAX_PAIRS, slots = MAX_JOINS;
        int turn = Game_Calendar.TURN_ID & Integer.MAX_VALUE;
        for (int n = 0; n < wars && n < MAX_WARS; n++) {
            int wi = (turn % wars + n) % wars;
            War_GameData war = game.getWar(wi);
            if (war == null || war.WAR_TAG == null || war.getDefendersSize() <= 0
                    || war.getAggressorsSize() <= 0 || WarRepair195.pendingTreaty(wi)) continue;
            WarDiplomacyRules$WarLedger ledger =
                    (WarDiplomacyRules$WarLedger) WarDiplomacyRules.LEDGERS.get(war.WAR_TAG);
            if (ledger != null && ledger.peaceTriggered) continue;
            int defender = war.getDefenderID(0).getCivID();
            int attacker = war.getAggressorID(0).getCivID();
            if (defender == attacker || !active(game, defender, ledger) || !active(game, attacker, ledger)) continue;
            int alliance = game.getCiv(defender).getAllianceID();
            if (alliance <= 0 || alliance >= game.getAlliancesSize()) continue;
            Alliance roster = game.getAlliance(alliance);
            if (roster == null || roster.getCivilizationsSize() < 2
                    || !game.getCivsAtWar(defender, attacker) || !game.getCivsAtWar(attacker, defender)
                    || game.getWarID(defender, attacker) != wi
                    || !routesTo(game, roster, war, wi, defender, attacker)) continue;

            int size = roster.getCivilizationsSize();
            for (int i = 0; i < size; i++) {
                int ai = roster.getCivilization((turn % size + i) % size);
                if (war.getIsDefender(ai) || war.getIsAggressor(ai) || !active(game, ai, ledger)) continue;
                Civilization civ = game.getCiv(ai);
                if (civ.getAllianceID() != alliance || civ.getPuppetOfCivID() != ai
                        || civ.getControlledByPlayer() || CountryControl.human(ai)
                        || game.getPlayerID_ByCivID(ai) >= 0 || hasCall(civ, war)) continue;
                pairs -= war.getAggressorsSize() + war.getDefendersSize();
                if (pairs < 0) return;
                if (!compatible(game, war, ai)) continue;
                DiplomacyManager.joinAWar(ai, defender, attacker);
                if (--slots == 0) return;
            }
        }
    }
}
