package age.of.civilizations2.jakowski.lukasz;

final class ScenarioStudioCountryOpening {
    private ScenarioStudioCountryOpening() {}

    static void applyDiplomacy(ScenarioSetup$Data opening, Civilization civilization) {
        if (opening != null && opening.initialDiplomacyPoints != null) {
            civilization.setForceDiplomacyPoints(opening.initialDiplomacyPoints);
        }
    }

    static void startDiplomacy(Civilization civilization, int defaultPoints) {
        ScenarioSetup$Data opening = civilization.civGameData.scenarioInitialSetup;
        if (opening == null || opening.initialDiplomacyPoints == null) {
            civilization.setDiplomacyPoints(defaultPoints);
        } else {
            applyDiplomacy(opening, civilization);
        }
    }

    static void editDiplomacy(Civilization civilization, int points, boolean editor) {
        if (editor) {
            int amount = Math.max(0, points);
            ScenarioSetup.data(civilization).initialDiplomacyPoints = amount;
            civilization.setForceDiplomacyPoints(amount);
        } else {
            civilization.setDiplomacyPoints(points);
        }
    }
}
