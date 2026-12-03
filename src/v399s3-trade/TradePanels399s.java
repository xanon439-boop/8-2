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

    /** 面板用的数值：与上面几行文案取同一份账，旧账的法定出口记为 -1。 */
    static final class Figures {
        int domestic;
        int demand;
        int imports;
        int reserved;
        int exports;
        int home;
        boolean forecast;
        int importFactories;
        /** 本原料占用的进口民工，单位是民工座（Result.importLotsByMaterial[raw]）。 */
        int importHere;
        int exportFactories;
    }

    static Figures figures(CampaignTrade$Desk desk, CampaignTrade$Result result, int raw) {
        Figures f = new Figures();
        f.forecast = result.turn > desk.turn;
        f.domestic = result.domestic[raw];
        f.demand = result.demand[raw];
        f.imports = result.imports[raw];
        f.reserved = result.marketReserve399s(raw);
        f.exports = result.exports[raw];
        f.home = result.homeOutput399s(raw);
        f.importFactories = result.importFactories;
        f.importHere = raw < result.importLotsByMaterial.length ? result.importLotsByMaterial[raw] : 0;
        f.exportFactories = result.exportFactories;
        return f;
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
