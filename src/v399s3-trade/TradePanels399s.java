package age.of.civilizations2.jakowski.lukasz;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

final class TradePanels399s {
    private TradePanels399s() {}

    static CampaignTrade$Result ledger(CampaignTrade$Desk desk) {
        CampaignTrade$Result settled = CampaignTrade.current323(desk.civ);
        return settled != null ? settled : desk.market.results[desk.civ];
    }

    static void account(StringBuilder text, CampaignTrade$Desk desk, CampaignTrade$Result result, int raw) {
        Figures f = figures(desk, result, raw);
        text.append(f.forecast ? " · 预计第" : " · 第").append(result.turn).append("回合")
                .append(" · 总产 ").append(f.domestic)
                .append(" · 期初库存 ").append(number(f.opening))
                .append(" · ").append(f.forecast ? "预计到货 " : "实到 ").append(f.imports)
                .append(" · 需求 ").append(number(f.demandExact));
        split(text, result, raw, f.forecast);
        text.append(" · 净额 ").append(f.net);
    }

    static void seller(StringBuilder text, CampaignTrade$Desk desk, int seller, int raw) {
        CampaignTrade$Result result = desk.market.results[seller];
        split(text, result, raw, result.turn > desk.turn);
        text.append(" · 1 民工最多 ").append(SubjectTrade399s.unitsPerFactory(desk.civ, seller)).append(" 单位");
    }

    static String landPrice(int buyer, int seller) {
        return "陆路 · 1 民工最多 " + SubjectTrade399s.unitsPerFactory(buyer, seller) + " 单位";
    }

    /** 面板用的数值：与上面几行文案取同一份账，旧账的法定出口记为 -1。 */
    static final class Figures {
        int domestic;
        int demand;
        int imports;
        int reserved;
        int exports;
        int home;
        double homeExact;
        double opening;
        double demandExact;
        int net;
        int turn;
        boolean forecast;
        int importFactories;
        /** 本原料占用的进口民工，单位是民工座（Result.importLotsByMaterial[raw]）。 */
        int importHere;
        int exportFactories;
    }

    static Figures figures(CampaignTrade$Desk desk, CampaignTrade$Result result, int raw) {
        Figures f = new Figures();
        f.turn = result.turn;
        f.forecast = result.turn > desk.turn;
        f.domestic = result.domestic[raw];
        f.demand = result.demand[raw];
        f.imports = result.imports[raw];
        f.reserved = result.marketReserve399s(raw);
        f.exports = result.exports[raw];
        f.home = result.homeOutput399s(raw);
        double domesticHalf = fractionalOilOutput(result, raw);
        f.homeExact = TradeMarket399s.domestic(result, raw) + domesticHalf;
        f.opening = result.opening(raw) - domesticHalf;
        f.demandExact = result.required(raw);
        f.net = result.balance(raw);
        f.importFactories = result.importFactories;
        f.importHere = raw < result.importLotsByMaterial.length ? result.importLotsByMaterial[raw] : 0;
        f.exportFactories = result.exportFactories;
        return f;
    }

    static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    static void recordOrders(CampaignTrade$Market market, int buyer) {
        Map<?, ?> orders = market.countries[buyer].materialOrders;
        if (orders == null || orders.isEmpty()) {
            market.results[buyer].ordersAtOpening399s4 = Collections.emptyMap();
            return;
        }
        Map<String, int[]> snapshot = new HashMap<String, int[]>();
        for (Map.Entry<?, ?> entry : orders.entrySet()) {
            if (!(entry.getKey() instanceof String) || !(entry.getValue() instanceof int[])) continue;
            String key = (String) entry.getKey();
            int seller = market.supplier(key);
            if (seller > 0) key = market.key(seller);
            snapshot.put(key, ((int[]) entry.getValue()).clone());
        }
        market.results[buyer].ordersAtOpening399s4 = snapshot;
    }

    private static double fractionalOilOutput(CampaignTrade$Result result, int raw) {
        return raw == 1 && (result.domesticHalfMask390 & 2) != 0 ? 0.5 : 0;
    }

    private static void split(StringBuilder text, CampaignTrade$Result result, int raw, boolean forecast) {
        int reserved = result.marketReserve399s(raw);
        text.append("\n法定出口 ");
        if (reserved < 0) text.append("—（旧账）");
        else text.append(reserved);
        text.append(forecast ? " · 预计出口 " : " · 实际出口 ").append(result.exports[raw])
                .append(" · 国产可用 ").append(number(TradeMarket399s.domestic(result, raw)
                        + fractionalOilOutput(result, raw)));
    }
}
