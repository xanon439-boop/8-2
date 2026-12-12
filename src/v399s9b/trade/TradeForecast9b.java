package age.of.civilizations2.jakowski.lukasz;

/** 内部生成生产计划时只读取输入，外部玩家预测复用本回合唯一的完整市场试算。 */
final class TradeForecast9b {
    private static final ThreadLocal<Boolean> building = new ThreadLocal<>();

    private TradeForecast9b() {}

    static boolean playerPreview(int civ) {
        return building.get() == null && CountryControl.player(civ) >= 0;
    }

    static CampaignTrade.Market market(Game game, int turn, boolean settle) {
        building.set(Boolean.TRUE);
        try {
            CampaignTrade.Market market = new CampaignTrade.Market(game, turn, settle);
            if (settle) market.migrateContracts();
            market.allocate();
            return market;
        } finally {
            building.remove();
        }
    }
}
