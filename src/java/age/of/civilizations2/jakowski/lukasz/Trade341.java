package age.of.civilizations2.jakowski.lukasz;

/**
 * 出口份额（钢铁雄心4）。
 *  v341：出口上限按贸易法（取代 Trade323.capExport 里固定的 50%），但仍只卖“自己用不完”的部分。
 *  v342c：完全按钢铁雄心4：本国产量 × 贸易法份额 放到市场上，别国可以买走，不管本国自己够不够用；
 *         所以出口越多，自己越可能缺原料（缺了再去进口，或者改用有限出口 / 封闭经济）。
 */
final class Trade341 {
    private Trade341() {}

    static int capExport(CampaignTrade$Market m, int civ, int res, int want) {
        try {
            CampaignTrade$Result r = m.results[civ];
            if (r == null || r.domestic == null || res >= r.domestic.length) return want;
            int cap = (int) Math.floor(Math.max(0, r.domestic[res]) * Law341.exportShare(civ));
            int ex = r.exports != null && res < r.exports.length ? r.exports[res] : 0;
            return Math.max(0, cap - ex);
        } catch (RuntimeException ex) {
            return want;
        }
    }
}
