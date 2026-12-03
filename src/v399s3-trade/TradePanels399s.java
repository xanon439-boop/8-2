package age.of.civilizations2.jakowski.lukasz;

final class TradePanels399s {
    private TradePanels399s() {}

    static CampaignTrade$Result ledger(CampaignTrade$Desk desk) {
        CampaignTrade$Result settled = CampaignTrade.current323(desk.civ);
        return settled != null ? settled : desk.market.results[desk.civ];
    }

    static void account(StringBuilder text, CampaignTrade$Desk desk, CampaignTrade$Result result, int raw) {
        if (result.turn > desk.turn) text.append(" · 预计");
        text.append(" · 总产 ").append(result.domestic[raw])
                .append(" · 需 ").append(result.demand[raw])
                .append(" · 进口 ").append(result.imports[raw]);
        split(text, result, raw, result.turn > desk.turn);
    }

    static void seller(StringBuilder text, CampaignTrade$Desk desk, int seller, int raw) {
        CampaignTrade$Result result = desk.market.results[seller];
        split(text, result, raw, result.turn > desk.turn);
        text.append(" · 1 民工最多 ").append(SubjectTrade399s.unitsPerFactory(desk.civ, seller)).append(" 单位");
    }

    static String landPrice(int buyer, int seller) {
        return "陆路 · 1 民工最多 " + SubjectTrade399s.unitsPerFactory(buyer, seller) + " 单位";
    }

    private static void split(StringBuilder text, CampaignTrade$Result result, int raw, boolean forecast) {
        int reserved = result.marketReserve399s(raw);
        text.append("\n法定出口 ");
        if (reserved < 0) text.append("—（旧账）");
        else text.append(reserved);
        text.append(forecast ? " · 预计出口 " : " · 实际出口 ").append(result.exports[raw])
                .append(" · 国产可用 ").append(result.homeOutput399s(raw));
    }
}
