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

    private static String amount(IndustryRules$Country country) {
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
            IndustryRules$Country country = desk.country;
            int setting = country.autoImportBudgetPlusOne399s;
            // 从“不限”调低时，以本国当期能投入进口的民工为起点。
            int current = setting == 0 ? desk.market.initialFactories[desk.civ] : setting - 1;
            int next;
            switch (row) {
                case 1: next = current + 1; break;
                case 2: next = current + 5; break;
                case 3: next = Math.max(0, current - 1); break;
                case 4: next = Math.max(0, current - 5); break;
                case 5: next = 0; break;
                case 6: next = -1; break;
                default: edit(desk); return;
            }
            country.autoImportBudgetPlusOne399s = next + 1;
            CampaignTrade.invalidateMarketPolicy399s();
            Trade339.main(desk);
        }, () -> Trade339.main(desk));
    }
}
