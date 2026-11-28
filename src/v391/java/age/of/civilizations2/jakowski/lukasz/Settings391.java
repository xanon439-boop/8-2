package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonValue;
import java.util.Map;

final class Settings391 {
    static final int ECONOMY_COOLDOWN = 20;
    private static final String PROPAGANDA = "propaganda";
    private static final String DETENTE = "detente";

    private Settings391() {}

    static int cooldown(Civilization civ, String key, int previous, int minimum, int maximum) {
        Map<?, ?> defaults = PartyGovernment.map(PartyGovernment.rules().get("defaults"));
        boolean threeDayUnits = PartyGovernment.number(defaults.get("cooldownUnitDays"), 6, 3, 6) == 3;
        int scale = threeDayUnits ? 1 : 2;
        return scale * PartyGovernment.option(civ, key, previous * 2 / scale,
                minimum * 2 / scale, maximum * 2 / scale);
    }

    static int experience(JsonValue rules, int previousSixDayBudget) {
        int scale = rules.getInt("turnDays", 6) == 3 ? 2 : 1;
        int budget = rules.getInt("maxPerTurn", previousSixDayBudget / scale);
        return Math.max(0, Math.min(1000, budget)) * scale;
    }

    static int experienceLimit(int sixDayBudget) {
        return (sixDayBudget + (Game_Calendar.currentTurn() & 1)) / 2;
    }

    private static int remainingDeadline(int deadline, int anchor) {
        if (deadline <= anchor) return deadline;
        return (int) Math.min(Integer.MAX_VALUE, anchor + 2L * (deadline - (long) anchor));
    }

    private static int economyStart(int start, int anchor) {
        long elapsed = Math.max(0, (long) anchor - start);
        return elapsed < ECONOMY_COOLDOWN / 2
                ? anchor - 2 * (int) elapsed : Math.min(start, anchor - ECONOMY_COOLDOWN);
    }

    static int savedAnchor() {
        Game game = CFG.game;
        int saved = game == null ? 0 : game.settings391Anchor;
        return saved > 0 ? saved : Math.max(1, Game_Calendar.currentTurn());
    }

    static void loaded(Game game) {
        if (game.settings391Anchor <= 0) {
            int anchor = Math.max(0, Game_Calendar.currentTurn());
            for (int civ = 1; civ < game.getCivsSize(); civ++) {
                Civilization nation = game.getCiv(civ);
                if (nation == null || nation.civGameData == null) continue;
                migrate(nation.civGameData, anchor);
            }
            game.settings391Anchor = Math.max(1, anchor);
        }
        DecisionsUi.sessionGame = null;
    }

    private static void migrate(Save_Civ_GameData data, int anchor) {
        PartyPolitics$State party = data.partyPolitics184;
        if (party != null) {
            party.nextBan = remainingDeadline(party.nextBan, anchor);
            party.nextDecision = remainingDeadline(party.nextDecision, anchor);
            PartyGovernment$Ledger government = party.government;
            if (government != null) {
                government.routeUntil = remainingDeadline(government.routeUntil, anchor);
                government.civilWarUntil = remainingDeadline(government.civilWarUntil, anchor);
            }
        }
        if (data.economyChangeInitialized) data.economyChangeTurn = economyStart(data.economyChangeTurn, anchor);
        IndustryRules$Country industry = data.industry;
        if (industry == null || industry.persistedDecisionCooldowns == null) return;
        Map<String, Integer> cooldowns = industry.persistedDecisionCooldowns;
        migrateDecision(cooldowns, PROPAGANDA, anchor);
        migrateDecision(cooldowns, DETENTE, anchor);
    }

    private static void migrateDecision(Map<String, Integer> cooldowns, String key, int anchor) {
        Integer deadline = cooldowns.get(key);
        if (deadline != null && deadline > anchor) cooldowns.put(key, remainingDeadline(deadline, anchor));
    }

    static boolean repair(NavalRules$Fleet fleet, int organizationSkill, int hullSkill) {
        synchronized (fleet) {
            long turn = (long) PhaseClock.turn() + 1;
            if (turn <= fleet.repairTurn391) return SeaBattle.repairAmount391(fleet, 0, 0);
            long hull = Math.max(0, 15L + hullSkill) + (fleet.repairCarry391 & 1);
            long organization = Math.max(0, 20L + organizationSkill) + ((fleet.repairCarry391 >> 1) & 1);
            boolean complete = SeaBattle.repairAmount391(fleet, (int) Math.min(100, organization / 2),
                    (int) Math.min(100, hull / 2));
            fleet.repairCarry391 = (int) ((hull & 1) | ((organization & 1) << 1));
            fleet.repairTurn391 = turn;
            return complete;
        }
    }
}
