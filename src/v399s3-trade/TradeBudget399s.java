package age.of.civilizations2.jakowski.lukasz;

final class TradeBudget399s {
    private TradeBudget399s() {}

    static void buy(CampaignTrade$Market market, int buyer) {
        int setting = market.countries[buyer].autoImportBudgetPlusOne399s;
        if (setting == 0) {
            market.autoBeforeBudget399s(buyer);
            return;
        }
        int free = market.factories[buyer];
        int room = Math.max(0, setting - 1 - market.results[buyer].importFactories);
        int withheld = free - Math.min(free, room);
        if (withheld == free && !SubjectTrade399s.hasPaidSpace(market, buyer)) return;
        market.factories[buyer] -= withheld;
        try {
            market.autoBeforeBudget399s(buyer);
        } finally {
            market.factories[buyer] += withheld;
        }
    }

    static final int NONE = Integer.MIN_VALUE;
    static final int MAX_BUDGET = Integer.MAX_VALUE - 1;

    /** 菜单行对应的新预算（-1 为不限）；行号不认识时返回 NONE。整屏面板的步进按钮也走这里。 */
    static int step(CampaignTrade$Desk desk, int row) {
        // 从“不限”调低时，以本国当期能投入进口的民工为起点。
        int current = current(desk);
        switch (row) {
            case 1: return current < MAX_BUDGET ? current + 1 : MAX_BUDGET;
            case 2: return (int) Math.min(MAX_BUDGET, current + 5L);
            case 3: return Math.max(0, current - 1);
            case 4: return Math.max(0, current - 5);
            case 5: return 0;
            case 6: return -1;
            default: return NONE;
        }
    }

    static int current(CampaignTrade$Desk desk) {
        int setting = desk.country.autoImportBudgetPlusOne399s;
        return setting == 0 ? Math.min(MAX_BUDGET, desk.market.initialFactories[desk.civ]) : setting - 1;
    }

    static boolean saveSetting(CampaignTrade$Desk desk, int next) {
        if (next < -1 || next > MAX_BUDGET) throw new IllegalArgumentException("自动进口预算超出范围：" + next);
        if (!desk.valid() || desk.country.autoImportBudgetPlusOne399s == next + 1) return false;
        desk.country.autoImportBudgetPlusOne399s = next + 1;
        return true;
    }
}
