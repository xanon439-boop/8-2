package age.of.civilizations2.jakowski.lukasz;

import java.util.Map;

final class EmergencyFuel399 {
    private static final int FUEL = 5;
    private static final double AMOUNT = 250.0;

    private EmergencyFuel399() {}

    static boolean hasRoom(int country) {
        return FuelStorage.amountToTransfer(country, AMOUNT) == AMOUNT;
    }

    static boolean purchase(int country, Civilization civ) {
        synchronized (PhaseSettlement.class) {
            Game game = CFG.game;
            if (!FuelStorage.countryExists(game, country) || game.getCiv(country) != civ) {
                return false;
            }
            IndustryRules$Country industry = Equipment.ensure(country);
            synchronized (industry) {
                DecisionDesk$Decision order = DecisionDesk$Decision.SUPPLY;
                if (DecisionsUi.cooldownLeft(country, order.key) != 0
                        || !PoliticalPower.canAfford(country, order.pp) || !hasRoom(country)) {
                    return false;
                }
                double before = industry.equipmentStock[FUEL];
                double legacyBefore = industry.stock;
                double after = before + AMOUNT;
                int points = PoliticalPower.get(country);
                String cooldownKey = country + ":" + order.key;
                Integer cooldown = (Integer) DecisionsUi.COOLDOWNS.get(cooldownKey);
                Map saved = industry.persistedDecisionCooldowns;
                Integer savedCooldown = saved == null ? null : (Integer) saved.get(order.key);
                boolean adopting = false;
                boolean committed = false;
                try {
                    // The normal storage path owns the mirrored fuel balance and preview updates.
                    FuelStorage.post(country, industry, before, after);
                    if (industry.equipmentStock[FUEL] != after) return false;
                    adopting = true;
                    if (!DecisionsUi.adoptDecision(country, order.key, order.pp, order.cooldown)) {
                        adopting = false;
                        return false;
                    }
                    committed = true;
                    return true;
                } finally {
                    if (!committed) {
                        industry.equipmentStock[FUEL] = before;
                        industry.stock = legacyBefore;
                        if (adopting) {
                            PoliticalPower.set(country, points);
                            restore(DecisionsUi.COOLDOWNS, cooldownKey, cooldown);
                            industry.persistedDecisionCooldowns = saved;
                            if (saved != null) restore(saved, order.key, savedCooldown);
                        }
                    }
                }
            }
        }
    }

    private static void restore(Map map, String key, Integer oldValue) {
        if (oldValue == null) map.remove(key);
        else map.put(key, oldValue);
    }
}
