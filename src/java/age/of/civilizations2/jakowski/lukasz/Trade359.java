package age.of.civilizations2.jakowski.lukasz;

/**
 * v359：资源贸易看两国关系。
 *  卖方愿意卖给买方的份额（占卖方可出口量）：
 *    同一同盟 / 宗主与傀儡 / 关系 ≥ 50：全额
 *    关系 20 ~ 50：八成
 *    关系 0 ~ 20：六成
 *    关系 −25 ~ 0：四成
 *    关系 −50 ~ −25：两成
 *    关系 < −50：不卖（v359d 放宽，原来 −25 就不卖）
 *  （战争、禁运仍按原规则直接不卖。）电脑之间的贸易也一样。
 *  卖家列表的国名后面标出关系档位，不卖的直接写“不卖”。
 */
final class Trade359 {
    private Trade359() {}

    static float factor(int buyer, int seller) {
        try {
            if (buyer <= 0 || seller <= 0 || buyer == seller) return 1f;
            Game g = CFG.game;
            Civilization b = g.getCiv(buyer), s = g.getCiv(seller);
            if (b == null || s == null) return 1f;
            if (b.getAllianceID() > 0 && b.getAllianceID() == s.getAllianceID()) return 1f;
            if (b.getPuppetOfCivID() == seller || s.getPuppetOfCivID() == buyer) return 1f;
            float r = g.getCivRelation_OfCivB(seller, buyer);
            if (r >= 50f) return 1f;
            if (r >= 20f) return 0.8f;
            if (r >= 0f) return 0.6f;
            if (r >= -25f) return 0.4f;
            if (r >= -50f) return 0.2f;
            return 0f;
        } catch (RuntimeException ex) {
            return 1f;
        }
    }

    /** CampaignTrade$Market.quoteCargo 之前：卖方可出口量按关系打折；返回 0 表示不卖。 */
    static int share(int buyer, int seller, int surplus) {
        if (surplus <= 0) return surplus;
        float f = factor(buyer, seller);
        if (f >= 0.999f) return surplus;
        if (f <= 0f) return 0;
        return Math.max(1, (int) Math.floor(surplus * f));
    }

    /** 卖家列表里的国名：后面标关系档位（以玩家为买方）。 */
    static String label(String name, int seller) {
        try {
            int me = FrontRoster.country();
            if (me <= 0 || seller <= 0 || seller == me || name == null) return name;
            float f = factor(me, seller);
            String t;
            if (f >= 0.999f) t = "友好·全额";
            else if (f >= 0.79f) t = "良好·八成";
            else if (f >= 0.59f) t = "中立·六成";
            else if (f >= 0.39f) t = "冷淡·四成";
            else if (f > 0f) t = "敌对·两成";
            else t = "敌视·不卖";
            return name + "（" + t + "）";
        } catch (RuntimeException ex) {
            return name;
        }
    }
}
