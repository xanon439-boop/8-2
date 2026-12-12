package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market.ManualOrder;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market.Shipment;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Result;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 只读手单重订试算。取消本单及后结算的自动单，其他手单、其他买方不动。 */
final class TradeQuote9c {
    int gap, supply, ships, funds;
    boolean subject;
    final Map<Integer, Integer> room;

    TradeQuote9c(CampaignTrade.Desk desk, int raw, int seller, List<Shipment> actual) {
        Market market = desk.market;
        int buyer = desk.civ;
        Result result = market.results[buyer];
        room = new HashMap<>(market.routes.portRoom);
        ships = market.ships[buyer];
        supply = market.surplus(seller, raw);
        int factories = market.factories[buyer] + result.importFactories;
        for (Shipment load : actual) {
            if (load.buyer != buyer) continue;
            if (load.seller == seller && load.raw == raw) supply += load.packed;
            ships += load.hulls();
            ports(load, 1);
        }
        int reserved = 0;
        Map<Integer, Integer> tribute = new HashMap<>();
        List<ManualOrder> orders = market.openOrders.get(buyer);
        if (orders != null) {
            for (ManualOrder order : orders) {
                if (order.seller == seller && order.raw == raw) continue;
                for (Shipment load : ((TradeCargo9b.Order) (Object) order).loads9b()) {
                    if (order.raw == raw) reserved += load.arrived;
                    ships -= load.hulls();
                    ports(load, -1);
                    if (SubjectTrade399s.unitsPerFactory(buyer, load.seller) == 8) factories -= load.lots;
                    else tribute.put(load.seller, tribute.getOrDefault(load.seller, 0) + load.packed);
                }
            }
        }
        int price = SubjectTrade399s.unitsPerFactory(buyer, seller);
        subject = price != 8;
        int spare = 0;
        for (Map.Entry<Integer, Integer> e : tribute.entrySet()) {
            int used = e.getValue();
            int blocks = (used + 39) / 40;
            factories -= blocks;
            if (e.getKey() == seller) spare = blocks * 40 - used;
        }
        funds = (int) Math.min(Integer.MAX_VALUE, (long) Math.max(0, factories) * price + spare);
        double goal = result.required(raw) + CampaignTrade.stockTarget(desk.country, raw);
        double available = result.opening(raw) + TradeMarket399s.domestic(result, raw) + reserved;
        gap = MaterialAllocation.rounds(Math.max(0, goal - available));
    }

    private void ports(Shipment load, int sign) {
        if (load.route != TradeRoutes.LAND) {
            int a = load.route.from, b = load.route.to;
            room.put(a, room.get(a) + sign * load.lots);
            room.put(b, room.get(b) + sign * load.lots);
        }
    }

    // 有多个同优先级卖家时，新的一批必须重新比较收益；单一卖家仍可走批量成交。
    static boolean competing(List<ManualOrder> orders, ManualOrder selected) {
        for (ManualOrder other : orders) {
            if (other.left > 0 && other.priority == selected.priority
                && other.raw == selected.raw && other.seller != selected.seller) return true;
        }
        return false;
    }

    // 即期生产收益打平时，优先给能用同一批运力填补更多目标库存的卖家。
    static void rank(Market market, int buyer, List<ManualOrder> orders) {
        if (orders.size() < 2) return;
        Result r = market.results[buyer];
        int[] delivered = new int[orders.size()];
        for (int i = 0; i < orders.size(); ++i) {
            ManualOrder order = orders.get(i);
            int raw = order.raw;
            int target = CampaignTrade.stockTarget(market.countries[buyer], raw);
            if (target <= 0 || !competing(orders, order)) continue;
            int seller = order.seller;
            if (TradeInfluence399s.blocked(market, buyer, seller)) continue;
            int supply = TradeInfluence399s.sellerSupply(market, buyer, seller, raw);
            int packed = Math.min(8, SubjectTrade399s.limit(market, buyer, seller, supply));
            if (packed <= 0) continue;
            TradeRoutes.Route route = market.usableRoute(buyer, seller, raw, market.routeInfo(buyer, seller, raw));
            if (route == null) continue;
            long carry = ((TradeCargo9b.Pricing) (Object) market).carried9b(buyer, seller, raw, route);
            double available = r.opening(raw) + TradeMarket399s.domestic(r, raw) + r.imports[raw];
            int missing = MaterialAllocation.rounds(Math.max(0, target + r.required(raw) - available));
            delivered[i] = Math.min(route.arrivesWithCarry(carry, packed), missing);
            for (int j = i; j > 0;) {
                int k = j - 1;
                while (k >= 0 && (orders.get(k).priority != order.priority || orders.get(k).raw != raw)) --k;
                if (k < 0 || delivered[k] >= delivered[j]) break;
                int higher = delivered[j];
                orders.set(j, orders.get(k));
                delivered[j] = delivered[k];
                orders.set(k, order);
                delivered[k] = higher;
                j = k;
            }
        }
    }

    static void oilOrders(Result result, IndustryRules.Country country) {
        boolean active = false, paused = false;
        if (country.materialOrders != null) {
            for (Object value : country.materialOrders.values()) {
                if (value instanceof int[] && ((int[]) value).length > 1) {
                    int lots = ((int[]) value)[1];
                    active |= lots > 0;
                    paused |= lots < 0;
                }
            }
        }
        result.oilOrder = active || paused;
        result.oilImportPaused = country.materialPaused || (paused && !active);
    }

    static String gross(Result result, int raw) {
        double half = raw == 1 && (result.domesticHalfMask390 & 2) != 0 ? 0.5 : 0;
        return Economy399s5.exactNumber(result.domestic[raw] + half);
    }
}
