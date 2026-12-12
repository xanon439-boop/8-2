package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market.ManualOrder;
import age.of.civilizations2.jakowski.lukasz.CampaignTrade.Market.Shipment;
import age.of.civilizations2.jakowski.lukasz.TradeRoutes.Route;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 只保留本次市场手单的实际装载记录。试算复制列表，已成交的 Shipment 本身不可变。 */
final class TradeCargo9b {
    interface Order {
        List<Shipment> loads9b();
    }

    interface Pricing {
        long carried9b(int buyer, int seller, int raw, Route route);
        Route usable9b(int buyer, int seller, int raw, Route route, int ships, Map<Integer, Integer> room);
    }

    static boolean canStock(Market market, int buyer) {
        return SubjectTrade399s.canBuy(market, buyer) || market.openOrders.containsKey(buyer);
    }

    // 已付运力只在产生它的订单、原路线使用。新增装货的 lots 为 0，原结算仍核算附庸价和海损。
    static Shipment topUp(Market market, int buyer, ManualOrder order, int need) {
        List<Shipment> loads = ((Order) (Object) order).loads9b();
        int seller = order.seller;
        int raw = order.raw;
        if (loads.isEmpty() || TradeInfluence399s.blocked(market, buyer, seller)) return null;
        int supply = TradeInfluence399s.sellerSupply(market, buyer, seller, raw);
        if (SubjectTrade399s.unitsPerFactory(buyer, seller) != 8) {
            supply = SubjectTrade399s.limit(market, buyer, seller, supply);
        }
        if (supply <= 0) return null;
        for (Shipment first : loads) {
            if (first.lots * 8 == first.packed || first.lots == 0) continue;
            Route route = first.route;
            int space = 0;
            for (Shipment load : loads) {
                if (load.route == route) space += load.lots * 8 - load.packed;
            }
            if (space <= 0) continue;
            long carry = ((Pricing) (Object) market).carried9b(buyer, seller, raw, route);
            int packed = Math.min(Math.min(supply, space), route.cargoWithCarry(carry, need));
            return new Shipment(buyer, seller, raw, 0, packed, route.arrivesWithCarry(carry, packed), route);
        }
        return null;
    }

    final int lots;
    private final int gap, arrived;

    private TradeCargo9b(int lots, int gap, int arrived) {
        this.lots = lots;
        this.gap = gap;
        this.arrived = arrived;
    }

    String label(String prefix) {
        return prefix + lots + " 批" + (arrived < gap ? " · 预计可到 " + arrived + "/" + gap : "");
    }

    static TradeCargo9b suggest(CampaignTrade.Desk desk, int raw, String key) {
        Market market = desk.market;
        int buyer = desk.civ;
        int seller = market.supplier(key);
        int gap = (int) Math.min(TradeLimit400s6f.gap(desk, raw, key), Integer.MAX_VALUE);
        if (gap == 0 || seller <= 0) return new TradeCargo9b(0, gap, 0);
        Route base = market.routeInfo(buyer, seller, raw);
        if (base == null || TradeInfluence399s.blocked(market, buyer, seller)) return new TradeCargo9b(0, gap, 0);

        // 重订先还原本单占据的运力、货物和民工。其他订单保持不动，本单的海损尾数从零重新算。
        int supply = market.surplus(seller, raw);
        int ships = market.ships[buyer];
        int funds = SubjectTrade399s.budgetUnits(market, buyer, seller, market.factories[buyer], 0);
        boolean subject = SubjectTrade399s.unitsPerFactory(buyer, seller) != 8;
        Map<Integer, Integer> room = new HashMap<>(market.routes.portRoom);
        List<ManualOrder> orders = market.openOrders.get(buyer);
        if (orders != null) {
            for (ManualOrder order : orders) {
                if (order.seller != seller || order.raw != raw) continue;
                for (Shipment load : ((Order) (Object) order).loads9b()) {
                    supply += load.packed;
                    funds += subject ? load.packed : 8 * load.lots;
                    ships += load.hulls();
                    if (load.route != TradeRoutes.LAND) {
                        room.put(load.route.from, room.get(load.route.from) + load.lots);
                        room.put(load.route.to, room.get(load.route.to) + load.lots);
                    }
                }
            }
        }

        int lots = 0, arrived = 0, empty = 0;
        long carry = 0;
        Route last = base;
        while (arrived < gap && lots < 9999 && funds > 0 && supply > 0) {
            Route route = ((Pricing) (Object) market).usable9b(buyer, seller, raw, base, ships, room);
            if (route == null || route.loss >= 1) break;
            last = route;
            int capacity = 9999 - lots;
            if (route.hulls() > 0) {
                capacity = Math.min(capacity, Math.min(ships / route.hulls(), TradeRoutes.room(route, room)));
            }
            long current = route == TradeRoutes.LAND ? 0 : carry;
            int packed = Math.min(Math.min(funds, supply), Math.min(capacity * 8, route.cargoWithCarry(current, gap - arrived)));
            if (packed <= 0) break;
            int paid = (packed + 7) / 8;
            lots += paid;
            empty = paid * 8 - packed;
            arrived += route.arrivesWithCarry(current, packed);
            supply -= packed;
            funds -= subject ? packed : paid * 8;
            ships -= route.hulls() * paid;
            if (route == TradeRoutes.LAND) break;
            carry = route.carryAfter(current, packed);
            TradeRoutes.reserve(route, paid, room);
        }
        if (arrived < gap && last.loss < 1) {
            long required = last.cargoWithCarry(last == TradeRoutes.LAND ? 0 : carry, gap - arrived);
            lots = (int) Math.min(9999L, lots + (required + 7L - empty) / 8L);
        }
        return new TradeCargo9b(lots, gap, arrived);
    }
}
