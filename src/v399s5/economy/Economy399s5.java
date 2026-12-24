package age.of.civilizations2.jakowski.lukasz;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class Economy399s5 {
    // Steel and rubber already alternate by turn. Oil keeps its own fractional stock.
    private static final int MINERAL_HALVES = (1 << 3) | (1 << 4) | (1 << 5);
    private static final int LIMITED_EXPORTS = 2;
    private static final int CLOSED_ECONOMY = 3;

    private Economy399s5() {}

    static void seed(CampaignTrade$Market market, int civ) {
        seed(market.results[civ], market.countries[civ]);
    }

    static void seed(CampaignTrade$Result result, IndustryRules$Country country) {
        result.domesticHalfMask390 |= country.materialHalfCarry399s5 & MINERAL_HALVES;
    }

    static void publish(IndustryRules$Country country, CampaignTrade$Result result, boolean locked) {
        // Preview never publishes; an already-settled seller can be reused to serve outstanding buyers.
        if (!locked) country.materialHalfCarry399s5 = result.domesticHalfMask390 & MINERAL_HALVES;
    }

    static void exactFigures(TradePanels399s$Figures figures, CampaignTrade$Result result, int raw) {
        double oilHalf = raw == 1 && (result.domesticHalfMask390 & (1 << 1)) != 0 ? 0.5 : 0;
        figures.domesticExact399s5 = figures.domestic + oilHalf;
        figures.netExact399s5 = TradeMarket399s.deliveredSupply(result, raw) + result.opening(raw)
                - result.required(raw);
    }

    static String exactNumber(double value) {
        return BigDecimal.valueOf(value).setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    static String headerBalance(TradeDeskData400$Snap snap, int raw) {
        if (snap.result == null) return "-";
        double net = snap.figures[raw].netExact399s5;
        String amount = exactNumber(net);
        return net > 0 && !"0".equals(amount) ? "+" + amount : amount;
    }

    static void chooseTradeLaw(int civ, int preferred) {
        if (TradeLaw399s.enact(civ, preferred) || preferred != CLOSED_ECONOMY
                || Law341.trade(civ) >= LIMITED_EXPORTS) return;
        CampaignTrade$Result result = CampaignTrade.current323(civ);
        if (result == null || result.broken) return;
        long share = Math.round(Law341.exportShareFor(civ, LIMITED_EXPORTS) * 1_000_000);
        for (int raw = 0; raw < result.domestic.length; raw++) {
            long limitedReserve = (long) result.domestic[raw] * share / 1_000_000;
            if (result.balance(raw) < 0 && limitedReserve < result.marketReserve399s(raw)) {
                TradeLaw399s.enact(civ, LIMITED_EXPORTS);
                return;
            }
        }
    }
}
