package age.of.civilizations2.jakowski.lukasz;

final class TradeMarket399s {
    private TradeMarket399s() {}

    static void reserve(CampaignTrade$Result result, int civ) {
        if (result.reservedExport399s != null) return;
        double share = exportShare(civ);
        int[] reserved = new int[CampaignTrade.NAMES.length];
        for (int raw = 0; raw < reserved.length; raw++) {
            reserved[raw] = reserved(result, raw, share);
        }
        result.reservedExport399s = reserved;
    }

    static int marketReserve(CampaignTrade$Result result, int raw) {
        return result.reservedExport399s == null ? -1 : ResourceDeposits.at(result.reservedExport399s, raw);
    }

    static int homeOutput(CampaignTrade$Result result, int raw) {
        return Math.max(0, domestic(result, raw));
    }

    static int domestic(CampaignTrade$Result result, int raw) {
        int reserve = marketReserve(result, raw);
        int deduction = reserve >= 0 ? reserve : ResourceDeposits.at(result.exports, raw);
        return ResourceDeposits.at(result.domestic, raw) - deduction;
    }

    static double deliveredSupply(CampaignTrade$Result result, int raw) {
        return (double) domestic(result, raw) + ResourceDeposits.at(result.imports, raw);
    }

    static int available(CampaignTrade$Market market, int seller, int raw) {
        if (seller <= 0 || seller >= market.results.length || raw < 0 || raw >= CampaignTrade.NAMES.length) return 0;
        CampaignTrade$Result result = market.results[seller];
        if (result == null || result.broken || market.countries[seller] == null) return 0;
        int reserve = marketReserve(result, raw);
        if (reserve < 0) {
            if (!market.locked.get(seller)) {
                throw new IllegalStateException("本期资源账缺少出口预留，国家 " + seller + "，回合 " + result.turn);
            }
            // 续算更新前已结算的国家时，保留该期生成库存所用的旧规则。
            reserve = reserved(result, raw, exportShare(seller));
        }
        return Math.max(0, reserve - ResourceDeposits.at(result.exports, raw));
    }

    static boolean fitsSupply(CampaignTrade$Market market, Iterable<?> plan, CampaignTrade$Market$Shipment next) {
        int free = available(market, next.seller, next.raw);
        for (Object item : plan) {
            CampaignTrade$Market$Shipment prior = (CampaignTrade$Market$Shipment) item;
            if (prior.seller == next.seller && prior.raw == next.raw) free -= prior.packed;
        }
        return next.packed <= free;
    }

    static void requireSupply(CampaignTrade$Market market, CampaignTrade$Market$Shipment shipment) {
        int free = available(market, shipment.seller, shipment.raw);
        if (shipment.packed <= 0 || shipment.packed > free) {
            throw new IllegalStateException("发运超过本期出口预留，国家 " + shipment.seller
                    + "，资源 " + shipment.raw + "，发运 " + shipment.packed + "，剩余 " + free);
        }
    }

    static boolean spiritAdded(Civilization civ, CivBonus_GameData spirit) {
        double before = SpiritRules.extra(civ, 6);
        boolean added = SpiritRules.addBeforeMarket399s(civ, spirit);
        if (before != SpiritRules.extra(civ, 6)) CampaignTrade.invalidateMarketPolicy399s();
        return added;
    }

    static void spiritPolicyChanged(CivBonus_GameData spirit) {
        if (spirit.BONUS_TYPE == CivBonus_Type.BONUS && spirit.systemExportShare != 0f) {
            CampaignTrade.invalidateMarketPolicy399s();
        }
    }

    private static int reserved(CampaignTrade$Result result, int raw, double share) {
        return (int) Math.floor(Math.max(0, ResourceDeposits.at(result.domestic, raw)) * share);
    }

    private static double exportShare(int civ) {
        double share = Law341.exportShare(civ);
        if (!(share >= 0 && share <= 1)) {
            throw new IllegalStateException("出口比例无效，国家 " + civ + "，出口比例 " + share);
        }
        return share;
    }
}
