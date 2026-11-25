package age.of.civilizations2.jakowski.lukasz;

/** v341：出口上限按贸易法（取代 Trade323.capExport 里固定的 50%）。 */
final class Trade341 {
    private Trade341() {}

    static int capExport(CampaignTrade$Market m, int civ, int res, int want) {
        try {
            CampaignTrade$Result r = m.results[civ];
            if (r == null || r.domestic == null || res >= r.domestic.length) return want;
            int cap = (int) Math.floor(r.domestic[res] * Law341.exportShare(civ));
            int ex = r.exports != null && res < r.exports.length ? r.exports[res] : 0;
            return Math.min(want, Math.max(0, cap - ex));
        } catch (RuntimeException ex) {
            return want;
        }
    }
}
