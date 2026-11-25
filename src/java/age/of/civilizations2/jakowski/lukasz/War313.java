package age.of.civilizations2.jakowski.lukasz;

/**
 * v313：剧本禁战年份内，事件和国策仍能发动战争。
 * - 事件的“宣战”结果本来就不受禁战限制（直接 Game.declareWar）。
 * - 禁战期内不能“制造”宣战理由，但已经到手的宣战理由（国策 claimTag、剧本开局宣称）可以直接用来宣战，玩家与电脑相同。
 * - 国策的 claimTag 写成 "war:标签" 时，完成国策立即对该国宣战（例如 "war:FRA"）；只写标签仍只给宣战理由。
 */
final class War313 {
    private War313() {}

    static final String WAR_PREFIX = "war:";

    /** 代替 isWarBannedByYear：禁战期且没有现成宣战理由时才禁止。 */
    static boolean banned(int attacker, int target) {
        if (!WarDiplomacyRules.isWarBannedByYear()) return false;
        try {
            return !WarDiplomacyRules.hasValidClaim(attacker, target);
        } catch (RuntimeException ex) {
            return true;
        }
    }

    /** 国策标签去掉 "war:" 前缀后用于匹配国家。 */
    static String tagOf(String claimTag) {
        if (claimTag == null) return null;
        String s = claimTag.trim();
        if (s.regionMatches(true, 0, WAR_PREFIX, 0, WAR_PREFIX.length())) s = s.substring(WAR_PREFIX.length()).trim();
        return s;
    }

    /** 代替国策奖励里的 grantReadyClaim：先给宣战理由，带 "war:" 前缀时再直接宣战。 */
    static void fromFocus(int civ, int target, FocusTrees$Node node) {
        WarDiplomacyRules.grantReadyClaim(civ, target);
        try {
            if (node == null || node.claimTag == null) return;
            String s = node.claimTag.trim();
            if (!s.regionMatches(true, 0, WAR_PREFIX, 0, WAR_PREFIX.length())) return;
            Game g = CFG.game;
            if (g == null || civ == target || g.getCivsAtWar(civ, target)) return;
            g.declareWar(civ, target, true);
        } catch (RuntimeException ex) {
            // 宣战失败时保留宣战理由
        }
    }
}
