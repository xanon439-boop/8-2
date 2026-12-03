package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TradeInfluence399s {
    private static final int BASE_INFLUENCE = 150;
    private static final int SUBJECT_INFLUENCE = 400;

    private TradeInfluence399s() {}

    static int score(int buyer, int seller) {
        return score(CFG.game, buyer, seller);
    }

    private static int score(Game game, int buyer, int seller) {
        if (game == null || buyer <= 0 || seller <= 0 || buyer == seller
                || buyer >= game.getCivsSize() || seller >= game.getCivsSize()) return 0;
        Civilization supplier = game.getCiv(seller);
        if (supplier == null || game.getCiv(buyer) == null) return 0;
        int opinion = Math.round(game.getCivRelation_OfCivB(seller, buyer));
        int subject = supplier.getPuppetOfCivID() == buyer ? SUBJECT_INFLUENCE : 0;
        return BASE_INFLUENCE + Math.max(-100, Math.min(100, opinion)) + subject;
    }

    static String label(String name, int seller) {
        int influence = score(FrontRoster.country(), seller);
        return name == null || influence <= 0 ? name : name + " · 贸易影响 " + influence;
    }

    static void allocate(CampaignTrade$Market market) {
        if (market.influence399s != null) throw new IllegalStateException("市场交易正在结算");
        Clearing clearing = new Clearing(market);
        market.influence399s = clearing;
        try {
            clearing.run();
            for (int civ = 1; civ < market.results.length; civ++) {
                if (!market.locked.get(civ) && market.activeForInfluence399s(civ)) {
                    CampaignTrade$Result result = market.results[civ];
                    result.factors = result.allocation().rate;
                }
            }
        } finally {
            market.influence399s = null;
        }
    }

    static int firstBuyer(CampaignTrade$Market market, int rotated) {
        Clearing clearing = market.influence399s;
        return clearing == null || clearing.onlyBuyer == 0 ? rotated : clearing.onlyBuyer;
    }

    static int buyerCount(CampaignTrade$Market market, int all) {
        Clearing clearing = market.influence399s;
        return clearing == null || clearing.onlyBuyer == 0 ? all : 1;
    }

    static boolean nativeFinalization(CampaignTrade$Market market) {
        return market.influence399s == null;
    }

    static boolean recordsShipping(CampaignTrade$Market market) {
        Clearing clearing = market.influence399s;
        return market.recordShipping && (clearing == null || clearing.probe == null);
    }

    static int limit(CampaignTrade$Market market, int buyer, int seller, int raw, int offered) {
        Clearing clearing = market.influence399s;
        if (clearing == null) return offered;
        Map<Integer, Integer> shares = clearing.limits.get(key(seller, raw));
        return shares == null ? offered : Math.min(offered, shares.getOrDefault(buyer, 0));
    }

    static int sellerSupply(CampaignTrade$Market market, int buyer, int seller, int raw) {
        return limit(market, buyer, seller, raw, market.surplus(seller, raw));
    }

    static boolean blocked(CampaignTrade$Market market, int buyer, int seller) {
        return market.game.getCivsAtWar(buyer, seller) || market.game.getCivsAtWar(seller, buyer)
                || Dip345.blocked(buyer, seller);
    }

    static void relationChanged(Object old, Object current) {
        if (!(old instanceof Number) || !(current instanceof Number)) {
            CampaignTrade.invalidateMarketPolicy399s();
            return;
        }
        float before = ((Number) old).floatValue();
        float after = ((Number) current).floatValue();
        if (Math.round(before) != Math.round(after) || (before <= -100f) != (after <= -100f)) {
            CampaignTrade.invalidateMarketPolicy399s();
        }
    }

    static void subjectChanged(int before, int after) {
        if (before != after) CampaignTrade.invalidateMarketPolicy399s();
    }

    static boolean fits(CampaignTrade$Market market, Iterable<?> plan, CampaignTrade$Market$Shipment next) {
        int space = limit(market, next.buyer, next.seller, next.raw, Integer.MAX_VALUE);
        if (space == Integer.MAX_VALUE) return true;
        for (Object entry : plan) {
            CampaignTrade$Market$Shipment previous = (CampaignTrade$Market$Shipment) entry;
            if (previous.buyer == next.buyer && previous.seller == next.seller && previous.raw == next.raw) {
                space -= previous.packed;
            }
        }
        return next.packed <= space;
    }

    static void beforeCommit(CampaignTrade$Market market, CampaignTrade$Market$Shipment shipment) {
        Clearing clearing = market.influence399s;
        if (clearing == null) return;
        if (clearing.probe != null) {
            clearing.probe.before(shipment);
        } else if (shipment.packed > limit(market, shipment.buyer, shipment.seller, shipment.raw, Integer.MAX_VALUE)) {
            throw new IllegalStateException("发运超出买家的贸易影响分配");
        }
    }

    static void afterCommit(CampaignTrade$Market market, CampaignTrade$Market$Shipment shipment) {
        Clearing clearing = market.influence399s;
        if (clearing == null) return;
        long material = key(shipment.seller, shipment.raw);
        if (clearing.probe != null) {
            clearing.probe.requests.merge(material, shipment.packed, Math::addExact);
            return;
        }
        clearing.shipped = true;
        clearing.delivered.computeIfAbsent(material, ignored -> new HashMap<>())
                .merge(shipment.buyer, shipment.packed, Math::addExact);
        Map<Integer, Integer> shares = clearing.limits.get(material);
        if (shares != null) shares.merge(shipment.buyer, -shipment.packed, Math::addExact);
    }

    private static long key(int seller, int raw) {
        return ((long) seller << 32) | (raw & 0xffffffffL);
    }

    private static CampaignTrade$Result workingCopy(CampaignTrade$Result result) {
        CampaignTrade$Result copy = result.copyForExports();
        copy.importLotsByMaterial = result.importLotsByMaterial.clone();
        copy.hullsByMaterial = result.hullsByMaterial.clone();
        copy.oilOrder = result.oilOrder;
        copy.oilImportPaused = result.oilImportPaused;
        copy.undeliverableOil = result.undeliverableOil;
        copy.broken = result.broken;
        return copy;
    }

    private static final class Probe {
        final CampaignTrade$Market market;
        final int buyer;
        final int factories;
        final int ships;
        final CampaignTrade$Result buyerResult;
        final Object orders;
        final Map<?, ?> forecastCharts;
        final Map<Integer, CampaignTrade$Result> sellerResults = new LinkedHashMap<>();
        final Map<Integer, Integer> ports = new HashMap<>();
        final Map<Integer, Boolean> changedSellers = new HashMap<>();
        final Map<Long, Integer> requests = new LinkedHashMap<>();
        Map<?, ?> routeCache;
        Map<?, ?> berthRoutes;
        Map<?, ?> shortestBerthRoutes;

        Probe(CampaignTrade$Market market, int buyer) {
            this.market = market;
            this.buyer = buyer;
            factories = market.factories[buyer];
            ships = market.ships[buyer];
            buyerResult = market.results[buyer];
            orders = market.openOrders.get(buyer);
            forecastCharts = market.routes.forecastCharts;
        }

        @SuppressWarnings("unchecked")
        void install() {
            market.routes.forecastCharts = new LinkedHashMap<>(forecastCharts);
            market.results[buyer] = workingCopy(buyerResult);
            if (orders != null) {
                List<CampaignTrade$Market$ManualOrder> copy = new ArrayList<>();
                for (Object entry : (List<?>) orders) {
                    CampaignTrade$Market$ManualOrder order = (CampaignTrade$Market$ManualOrder) entry;
                    copy.add(new CampaignTrade$Market$ManualOrder(order.seller, order.raw, order.left, order.priority));
                }
                market.openOrders.put(buyer, copy);
            }
        }

        void before(CampaignTrade$Market$Shipment shipment) {
            int seller = shipment.seller;
            if (shipment.buyer != buyer || seller == buyer) throw new IllegalStateException("贸易试算买家不一致");
            if (!sellerResults.containsKey(seller)) {
                sellerResults.put(seller, market.results[seller]);
                market.results[seller] = workingCopy(market.results[seller]);
                changedSellers.put(seller, market.changedSeller.get(seller));
            }
            if (shipment.route != TradeRoutes.LAND) {
                int from = rememberPort(shipment.route.from);
                int to = rememberPort(shipment.route.to);
                if (routeCache == null && Math.min(from, to) <= shipment.lots) separateBerths();
            }
        }

        private int rememberPort(int port) {
            Integer capacity = (Integer) market.routes.portRoom.get(port);
            if (capacity == null) throw new IllegalStateException("贸易航线缺少港口运力，省份 " + port);
            ports.putIfAbsent(port, capacity);
            return capacity;
        }

        private void separateBerths() {
            // 航图只关心港口是否还有泊位。归零前可复用原图，之后的缩窄只留在本次试算。
            routeCache = market.routeCache;
            berthRoutes = market.routes.berthRoutes;
            shortestBerthRoutes = market.routes.shortestBerthRoutes;
            market.routeCache = new HashMap<>(routeCache);
            market.routes.berthRoutes = new HashMap<>(berthRoutes);
            market.routes.shortestBerthRoutes = new HashMap<>(shortestBerthRoutes);
        }

        @SuppressWarnings("unchecked")
        void restore() {
            market.results[buyer] = buyerResult;
            market.factories[buyer] = factories;
            market.ships[buyer] = ships;
            if (orders == null) market.openOrders.remove(buyer);
            else market.openOrders.put(buyer, orders);
            sellerResults.forEach((seller, result) -> market.results[seller] = result);
            changedSellers.forEach((seller, changed) -> market.changedSeller.set(seller, changed));
            market.routes.portRoom.putAll(ports);
            market.routes.forecastCharts = forecastCharts;
            if (routeCache != null) {
                market.routeCache = routeCache;
                market.routes.berthRoutes = berthRoutes;
                market.routes.shortestBerthRoutes = shortestBerthRoutes;
            }
        }
    }

    static final class Clearing {
        final CampaignTrade$Market market;
        final Map<Long, Map<Integer, Integer>> delivered = new HashMap<>();
        Map<Long, Map<Integer, Integer>> limits = Collections.emptyMap();
        Probe probe;
        int onlyBuyer;
        boolean shipped;

        Clearing(CampaignTrade$Market market) {
            this.market = market;
        }

        void run() {
            while (true) {
                Map<Long, List<Bid>> requests = discover();
                if (requests.isEmpty()) return;
                limits = ration(requests);
                shipped = false;
                market.allocateBeforeInfluence399s();
                if (limits.isEmpty()) return;
                if (!shipped) {
                    // 航路损耗或多种物资必须成组发运时，整数分额有时无法完成任何一单。
                    onlyBuyer = nextBidder(requests);
                    limits = Collections.emptyMap();
                    try {
                        market.allocateBeforeInfluence399s();
                    } finally {
                        onlyBuyer = 0;
                    }
                    if (!shipped) throw new IllegalStateException("无法发运试算中已核可的贸易单");
                }
                limits = Collections.emptyMap();
            }
        }

        private Map<Long, List<Bid>> discover() {
            Map<Long, List<Bid>> requests = new LinkedHashMap<>();
            for (int buyer = 1; buyer < market.results.length; buyer++) {
                if (!market.activeForInfluence399s(buyer) || market.locked.get(buyer)
                        || !SubjectTrade399s.canBuy(market, buyer)) continue;
                Map<Long, Integer> shipments = probe(buyer);
                for (Map.Entry<Long, Integer> shipment : shipments.entrySet()) {
                    long material = shipment.getKey();
                    int seller = (int) (material >>> 32);
                    int weight = score(market.game, buyer, seller);
                    if (weight <= 0) throw new IllegalStateException("贸易试算缺少双方国家资料");
                    int prior = delivered.getOrDefault(material, Collections.emptyMap()).getOrDefault(buyer, 0);
                    requests.computeIfAbsent(material, unused -> new ArrayList<>())
                            .add(new Bid(buyer, market.key(buyer), weight, prior, shipment.getValue()));
                }
            }
            return requests;
        }

        private Map<Long, Integer> probe(int buyer) {
            Probe trial = new Probe(market, buyer);
            probe = trial;
            onlyBuyer = buyer;
            try {
                trial.install();
                market.allocateBeforeInfluence399s();
                return trial.requests;
            } finally {
                try {
                    trial.restore();
                } finally {
                    probe = null;
                    onlyBuyer = 0;
                }
            }
        }

        private Map<Long, Map<Integer, Integer>> ration(Map<Long, List<Bid>> requests) {
            Map<Long, Map<Integer, Integer>> quotas = new HashMap<>();
            for (Map.Entry<Long, List<Bid>> entry : requests.entrySet()) {
                long material = entry.getKey();
                List<Bid> buyers = entry.getValue();
                int free = market.surplus((int) (material >>> 32), (int) material);
                long total = 0;
                for (Bid buyer : buyers) total += buyer.wanted;
                if (total > free) quotas.put(material, divide(buyers, free));
            }
            return quotas;
        }

        private static int nextBidder(Map<Long, List<Bid>> requests) {
            Bid next = null;
            for (List<Bid> buyers : requests.values()) {
                for (Bid buyer : buyers) {
                    if (next == null || Bid.RECOVERY.compare(buyer, next) < 0) next = buyer;
                }
            }
            return next.buyer;
        }
    }

    private static Map<Integer, Integer> divide(List<Bid> bids, int free) {
        double low = 0;
        double high = 0;
        for (Bid bid : bids) high = Math.max(high, ((double) bid.prior + bid.wanted) / bid.weight);
        for (int step = 0; step < 56; step++) {
            double point = (low + high) / 2;
            double count = 0;
            for (Bid bid : bids) count += bid.share(point);
            if (count <= free) low = point;
            else high = point;
        }
        int remaining = free;
        for (Bid bid : bids) {
            double allotted = bid.share(low);
            bid.units = (int) Math.floor(allotted);
            bid.remainder = allotted - bid.units;
            remaining -= bid.units;
        }
        Map<Integer, Integer> decided = new HashMap<>();
        bids.sort(Bid.REMAINDER);
        for (Bid bid : bids) {
            if (remaining > 0 && bid.units < bid.wanted) {
                bid.units++;
                remaining--;
            }
            decided.put(bid.buyer, bid.units);
        }
        if (remaining != 0) throw new IllegalStateException("贸易影响分配未用完供给");
        return decided;
    }

    private static final class Bid {
        static final Comparator<Bid> REMAINDER = Bid::compareRemainder;
        static final Comparator<Bid> RECOVERY = Bid::compareRecovery;

        final int buyer;
        final String identity;
        final int weight;
        final int prior;
        final int wanted;
        int units;
        double remainder;

        Bid(int buyer, String identity, int weight, int prior, int wanted) {
            this.buyer = buyer;
            this.identity = identity;
            this.weight = weight;
            this.prior = prior;
            this.wanted = wanted;
        }

        double share(double point) {
            return Math.min(wanted, Math.max(0, point * weight - prior));
        }

        private static int compareRemainder(Bid a, Bid b) {
            int fraction = Double.compare(b.remainder, a.remainder);
            if (fraction != 0) return fraction;
            int influence = Integer.compare(b.weight, a.weight);
            return influence == 0 ? compareIdentity(a, b) : influence;
        }

        private static int compareRecovery(Bid a, Bid b) {
            long left = ((long) a.prior + 1) * b.weight;
            long right = ((long) b.prior + 1) * a.weight;
            int ratio = Long.compare(left, right);
            return ratio == 0 ? compareIdentity(a, b) : ratio;
        }

        private static int compareIdentity(Bid a, Bid b) {
            if (a.identity == null && b.identity != null) return 1;
            if (a.identity != null && b.identity == null) return -1;
            if (a.identity != null) {
                int compare = a.identity.compareTo(b.identity);
                if (compare != 0) return compare;
            }
            return Integer.compare(a.buyer, b.buyer);
        }
    }
}
