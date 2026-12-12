package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market.ManualOrder;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market.Shipment;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Result;
import age.of.civilizations2.jakowski.lukasz.IndustryRules.Country;
import age.of.civilizations2.jakowski.lukasz.TradeRoutes.Route;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class Trade9d {
    interface Engine extends TradeCargo9b.Pricing {
        Shipment quote9d(int buyer, int seller, int raw, Route route, int lots, int ships, int supply,
                         int need, Map<Integer, Integer> room, long carry);
        void commit9d(Shipment shipment);
    }

    // 按同一资源、同一优先级结算。每次先检查已付运力，再用原市场的计价和扣费。
    static void stock(Market market, int buyer, boolean priority, List<ManualOrder> orders) {
        Engine engine = (Engine) (Object) market;
        Result r = market.results[buyer];
        int seen = 0;
        for (ManualOrder first : orders) {
            int raw = first.raw;
            if (first.priority != priority || (seen & (1 << raw)) != 0) continue;
            seen |= 1 << raw;
            int target = CampaignTrade.stockTarget(market.countries[buyer], raw);
            if (target <= 0) continue;
            double goal = r.required(raw) + target;
            while (true) {
                int need = MaterialAllocation.rounds(Math.max(0, goal -
                    (TradeMarket399s.deliveredSupply(r, raw) + r.opening(raw))));
                if (need <= 0) break;
                ManualOrder selected = null;
                Shipment best = null;
                int work = 0;
                for (ManualOrder order : orders) {
                    if (order.priority != priority || order.raw != raw) continue;
                    Shipment load = TradeCargo9b.topUp(market, buyer, order, need);
                    if (load != null) {
                        selected = order;
                        best = load;
                        break;
                    }
                    if (order.left <= 0 || !SubjectTrade399s.canBuy(market, buyer)) continue;
                    int seller = order.seller;
                    Route route = market.usableRoute(buyer, seller, raw, market.routeInfo(buyer, seller, raw));
                    if (route == null) continue;
                    int cap = TradeQuote9c.competing(orders, order) ? 1 : order.left;
                    int lots = SubjectTrade399s.budgetedLots(market, buyer, seller, market.factories[buyer], cap);
                    load = engine.quote9d(buyer, seller, raw, route, lots, market.ships[buyer],
                        market.surplus(seller, raw), need, market.routes.portRoom,
                        engine.carried9b(buyer, seller, raw, route));
                    if (load == null) continue;
                    int cost = SubjectTrade399s.work(market, load);
                    if (best == null || cost < work || (cost == work && (load.arrived > best.arrived
                        || (load.arrived == best.arrived && load.hulls() < best.hulls())))) {
                        selected = order;
                        best = load;
                        work = cost;
                    }
                }
                if (best == null) break;
                engine.commit9d(best);
                ((TradeCargo9b.Order) (Object) selected).loads9b().add(best);
                selected.left -= best.lots;
            }
        }
    }

    // 仅替换试算买家的订单表。国家其余经济数据不进入分配器，真实订单、库存和成交不动。
    @SuppressWarnings("unchecked")
    static int replay(Market trial, int buyer, int raw, String key, int lots) {
        Country c = trial.countries[buyer];
        Country draft = new Country();
        draft.materialPaused = c.materialPaused;
        draft.materialPriority = c.materialPriority;
        draft.materialStockTargets148 = c.materialStockTargets148;
        draft.tradeIdentity = c.tradeIdentity;
        draft.tradeManual323 = c.tradeManual323;
        draft.tradeNoAuto324 = c.tradeNoAuto324;
        draft.autoImportBudgetPlusOne399s = c.autoImportBudgetPlusOne399s;
        draft.materialOrders = new LinkedHashMap<>();
        if (c.materialOrders != null) draft.materialOrders.putAll(c.materialOrders);
        int[] old = (int[]) draft.materialOrders.get(key);
        int width = trial.results[buyer].imports.length;
        int[] row = old == null ? new int[width] : java.util.Arrays.copyOf(old, width);
        row[raw] = lots;
        draft.materialOrders.put(key, row);
        trial.countries[buyer] = draft;
        int seller = trial.supplier(key);
        TradeInfluence399s.allocate(trial);
        int total = 0;
        List<ManualOrder> orders = trial.openOrders.get(buyer);
        if (orders != null) {
            for (ManualOrder order : orders) {
                if (order.seller == seller && order.raw == raw) {
                    for (Shipment load : ((TradeCargo9b.Order) (Object) order).loads9b()) total += load.arrived;
                }
            }
        }
        return total;
    }
}
