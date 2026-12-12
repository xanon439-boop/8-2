package age.of.civilizations2.jakowski.lukasz;

import java.lang.ref.WeakReference;

/** 沿用 s9b 调用入口。宣称的存在、能否推进、玩家可否对外操作是三种条件。 */
final class Diplomacy399s9b {
    private Diplomacy399s9b() {}

    static boolean contacted(int sender, int host) {
        return CountryControl.player(sender) < 0 || DiplomaticIntel.known(sender, host);
    }

    private static boolean extinct(Civilization civ) {
        return civ.getNumOfProvinces() == 0 && !civ.isAtWar() && civ.getNumOfTrueProvinces() == 0;
    }

    /** 失地期间保留剧本与即时授予的记录，但不激活其威胁或宣战权限。 */
    static boolean extinct(WarDiplomacyRules.ClaimState claim) {
        if (!FrontlineRules.valid(claim.claimer) || !FrontlineRules.valid(claim.target)) return true;
        if (claim.validUntilTurn >= 0
                && claim.validUntilTurn - claim.startTurn == WarDiplomacyRules.CLAIM_VALID_TURNS) return false;
        Civilization civ = CFG.game.getCiv(claim.claimer);
        if (!extinct(civ) && !extinct(CFG.game.getCiv(claim.target))) return false;
        ScenarioSetup.Data authored = civ.civGameData.scenarioInitialSetup;
        return authored == null || authored.initialClaimTargets == null
                || !authored.initialClaimTargets.contains(claim.target);
    }

    static boolean active(int from, int target) {
        return FrontlineRules.valid(from) && FrontlineRules.valid(target)
                && CFG.game.getCiv(from).getNumOfProvinces() > 0
                && CFG.game.getCiv(target).getNumOfProvinces() > 0;
    }

    static boolean active(WarDiplomacyRules.ClaimState claim) {
        return active(claim.claimer, claim.target);
    }

    /** 仅用于玩家发起的新动作。解除禁运、召回和 AI 不经此入口。 */
    static boolean selectable(int me, int target) {
        return !CFG.SPECTATOR_MODE && me == Dip400.me() && Dip400.valid(me, target)
                && DiplomaticIntel.known(me, target);
    }

    // 不持有上局游戏。换局、换操作国或失去接触后由外交桌从当前可见名单重选。
    private static WeakReference<Game> session;
    private static int owner;

    static void remember(int me, int target) {
        owner = me;
        session = new WeakReference<>(CFG.game);
        DipDesk400.last400 = target;
    }

    static int remembered(int me) {
        int target = DipDesk400.last400;
        return owner == me && session != null && session.get() == CFG.game && selectable(me, target)
                ? target : 0;
    }

    /** 提交仍由 declareWithClaim 按同一执政纲领复核。 */
    static String restriction(int me) {
        if (PartyGovernment.claim(me)) return null;
        int required = PartyGovernment.ruling(CFG.game.getCiv(me)).claimTension;
        float actual = (int)(WorldTension.get() * 10f) / 10f;
        return "（执政纲领限制 · 紧张度 " + actual + "% / 需 " + required + "%）";
    }
}
