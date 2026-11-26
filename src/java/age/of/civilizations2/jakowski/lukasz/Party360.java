package age.of.civilizations2.jakowski.lukasz;

/**
 * v360：
 *  - 电脑不操作政党系统：不用政党决议、不废除封禁、不支持别国政党、不举行选举、傀儡不自动跟随宗主路线；
 *    电脑国家的执政党只随国策和事件改变。
 *  - 改变政党支持度的决议（宣传拉支持 / 削弱支持度）花费 ×2。
 *  - v360b：任何国家都不再按任期自动举行选举；玩家只能用“提前换届”主动换届。
 */
final class Party360 {
    private Party360() {}

    static final int SUPPORT_PRICE_MULT = 2;

    static boolean player(int civ) {
        try {
            return WarDiplomacyRules.isPlayerCiv(civ);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** PartyElections.allowed：电脑国家不举行选举。 */
    static boolean elections(Civilization c) {
        try {
            return c != null && player(c.getCivID());
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** PartyElections.advanceCountry 里的定期选举开关：一律关闭。 */
    static boolean scheduled(Civilization c) {
        return false;
    }

    /** PartyDecisions$Action.basePrice 结果：改支持度的两项 ×2。 */
    static int price(PartyDecisions$Action a, int base) {
        if (a == PartyDecisions$Action.CAMPAIGN || a == PartyDecisions$Action.OPPOSE) return base * SUPPORT_PRICE_MULT;
        return base;
    }
}
