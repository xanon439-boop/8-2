package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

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

    /** 菜单行对应的新预算（-1 为不限）；行号不认识时返回 NONE。整屏面板的步进按钮也走这里。 */
    static int step(CampaignTrade$Desk desk, int row) {
        // 从“不限”调低时，以本国当期能投入进口的民工为起点。
        int current = current(desk);
        switch (row) {
            case 1: return current + 1;
            case 2: return current + 5;
            case 3: return Math.max(0, current - 1);
            case 4: return Math.max(0, current - 5);
            case 5: return 0;
            case 6: return -1;
            default: return NONE;
        }
    }

    static int current(CampaignTrade$Desk desk) {
        int setting = desk.country.autoImportBudgetPlusOne399s;
        return setting == 0 ? desk.market.initialFactories[desk.civ] : setting - 1;
    }

    /** 写入预算并让预测失效；值 -1 表示不限。 */
    static void store(CampaignTrade$Desk desk, int next) {
        desk.country.autoImportBudgetPlusOne399s = next + 1;
        CampaignTrade.invalidateMarketPolicy399s();
    }

    static String amount(IndustryRules$Country country) {
        int setting = country.autoImportBudgetPlusOne399s;
        return setting == 0 ? "不限" : (setting - 1) + " 座民工";
    }

    static void row(CampaignTrade$Desk desk, List<String> rows, List<Runnable> actions) {
        rows.add("自动进口预算 · " + amount(desk.country) + " ›");
        actions.add(() -> edit(desk));
    }

    private static void edit(CampaignTrade$Desk desk) {
        List<String> rows = new ArrayList<String>();
        rows.add("当前预算 · " + amount(desk.country)
                + "\n手动订单优先，自动补货只花预算中剩余的民工。");
        rows.add("增加 1 座");
        rows.add("增加 5 座");
        rows.add("减少 1 座");
        rows.add("减少 5 座");
        rows.add("设为 0 座");
        rows.add("不限");
        OrderMenu.show("自动进口预算", rows, row -> {
            int next = step(desk, row);
            if (next == NONE) {
                edit(desk);
                return;
            }
            store(desk, next);
            Trade339.main(desk);
        }, () -> Trade339.main(desk));
    }
}
