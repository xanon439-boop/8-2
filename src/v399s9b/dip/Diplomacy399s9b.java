package age.of.civilizations2.jakowski.lukasz;

final class Diplomacy399s9b {
    private Diplomacy399s9b() {}

    static boolean contacted(int sender, int host) {
        return CountryControl.player(sender) < 0 || DiplomaticIntel.known(sender, host);
    }

    /** 无领土时区分被占领、作者配置、即刻授予和普通制造。只对无地者查真实所有权。 */
    static boolean extinct(WarDiplomacyRules.ClaimState claim) {
        Civilization civ = CFG.game.getCiv(claim.claimer);
        if (civ.getNumOfProvinces() > 0 || civ.isAtWar()) return false;
        if (claim.validUntilTurn >= 0
                && claim.validUntilTurn - claim.startTurn == WarDiplomacyRules.CLAIM_VALID_TURNS) return false;
        ScenarioSetup.Data authored = civ.civGameData.scenarioInitialSetup;
        if (authored != null && authored.initialClaimTargets != null
                && authored.initialClaimTargets.contains(claim.target)) return false;
        return civ.getNumOfTrueProvinces() == 0;
    }

    static boolean active(WarDiplomacyRules.ClaimState claim) {
        return FrontlineRules.valid(claim.claimer) && CFG.game.getCiv(claim.claimer).getNumOfProvinces() > 0;
    }

    /** 提交仍由 declareWithClaim 按同一执政纲领复核。 */
    static String restriction(int me) {
        if (PartyGovernment.claim(me)) return null;
        int required = PartyGovernment.ruling(CFG.game.getCiv(me)).claimTension;
        float actual = (int)(WorldTension.get() * 10f) / 10f;
        return "（执政纲领限制 · 紧张度 " + actual + "% / 需 " + required + "%）";
    }
}
