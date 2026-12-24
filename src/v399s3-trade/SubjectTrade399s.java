package age.of.civilizations2.jakowski.lukasz;

import java.io.InvalidObjectException;
import java.util.HashMap;
import java.util.Map;

final class SubjectTrade399s {
    private static final int TRANSPORT_LOT = 8;
    private static final int SUBJECT_LOT = 40;

    private SubjectTrade399s() {}

    static int unitsPerFactory(int buyer, int seller) {
        Game game = CFG.game;
        return validPair(game, buyer, seller) ? unitsPerFactory(game, buyer, seller) : 0;
    }

    private static boolean validPair(Game game, int buyer, int seller) {
        return game != null && buyer > 0 && seller > 0 && buyer != seller
                && buyer < game.getCivsSize() && seller < game.getCivsSize();
    }

    private static int unitsPerFactory(Game game, int buyer, int seller) {
        if (!validPair(game, buyer, seller)) {
            throw new IllegalStateException("贸易结算的国家编号无效 " + buyer + " / " + seller);
        }
        Civilization subject = game.getCiv(seller);
        return subject.getPuppetOfCivID() == buyer ? SUBJECT_LOT : TRANSPORT_LOT;
    }

    static boolean hasPaidSpace(CampaignTrade$Market market, int buyer) {
        Map<String, Long> packed = ledger(market.results[buyer]);
        if (packed == null) return false;
        for (Map.Entry<String, Long> entry : packed.entrySet()) {
            if (entry.getValue() % SUBJECT_LOT == 0) continue;
            int seller = market.supplier(entry.getKey());
            // 已退出的旧供应方不再提供优惠。
            if (seller <= 0 || seller == buyer) continue;
            if (unitsPerFactory(market.game, buyer, seller) == SUBJECT_LOT) {
                return true;
            }
        }
        return false;
    }

    static boolean canBuy(CampaignTrade$Market market, int buyer) {
        return market.factories[buyer] > 0 || hasPaidSpace(market, buyer);
    }

    static boolean canAfford(CampaignTrade$Market market, int buyer, int seller, int factories) {
        return budgetUnits(market, buyer, seller, factories, 0) > 0;
    }

    static int budgetUnits(CampaignTrade$Market market, int buyer, int seller, int factories, int planned) {
        int units = unitsPerFactory(market.game, buyer, seller);
        long paid = 0;
        if (units == SUBJECT_LOT) {
            long total = packed(market, buyer, seller) + planned;
            paid = blocks(total) * SUBJECT_LOT - total;
        }
        return (int) Math.min(Integer.MAX_VALUE, (long) Math.max(0, factories) * units + paid);
    }

    static int budgetedLots(CampaignTrade$Market market, int buyer, int seller, int factories, int maxLots) {
        return Math.min(Math.max(0, maxLots), lots(budgetUnits(market, buyer, seller, factories, 0)));
    }

    static int lots(int units) {
        return (int) Math.min(CampaignTrade.MAX_LOTS, ((long) units + TRANSPORT_LOT - 1) / TRANSPORT_LOT);
    }

    static int limit(CampaignTrade$Market market, int buyer, int seller, int offered) {
        return Math.min(offered, budgetUnits(market, buyer, seller, market.factories[buyer], 0));
    }

    static int work(CampaignTrade$Market market, CampaignTrade$Market$Shipment next, int planned) {
        if (unitsPerFactory(market.game, next.buyer, next.seller) == TRANSPORT_LOT) return next.lots;
        long before = packed(market, next.buyer, next.seller) + planned;
        return (int) (blocks(before + next.packed) - blocks(before));
    }

    static int work(CampaignTrade$Market market, CampaignTrade$Market$Shipment next) {
        return work(market, next, 0);
    }

    static int planWork(CampaignTrade$Market market, Iterable<?> plan, CampaignTrade$Market$Shipment next) {
        if (unitsPerFactory(market.game, next.buyer, next.seller) == TRANSPORT_LOT) return next.lots;
        int packed = 0;
        for (Object entry : plan) {
            CampaignTrade$Market$Shipment prior = entry instanceof CampaignTrade$Market$ContractPart
                    ? ((CampaignTrade$Market$ContractPart) entry).shipment : (CampaignTrade$Market$Shipment) entry;
            if (prior == next) break;
            if (prior.buyer == next.buyer && prior.seller == next.seller) packed += prior.packed;
        }
        return work(market, next, packed);
    }

    static void record(CampaignTrade$Market market, CampaignTrade$Market$Shipment shipment) {
        if (unitsPerFactory(market.game, shipment.buyer, shipment.seller) != SUBJECT_LOT) return;
        CampaignTrade$Result receipt = market.results[shipment.buyer];
        if (receipt.subjectPacked399s == null) receipt.subjectPacked399s = new HashMap<>();
        long total = packed(market, shipment.buyer, shipment.seller) + shipment.packed;
        ledger(receipt).put(sellerKey(market, shipment.seller), total);
    }

    static void copy(CampaignTrade$Result from, CampaignTrade$Result to) {
        Map<String, Long> packed = ledger(from);
        if (packed != null) to.subjectPacked399s = new HashMap<>(packed);
    }

    static void validateLedger(CampaignTrade$Result receipt) throws InvalidObjectException {
        Map<?, ?> entries = receipt.subjectPacked399s;
        if (entries == null) return;
        for (Map.Entry<?, ?> entry : entries.entrySet()) {
            if (!(entry.getKey() instanceof String) || ((String) entry.getKey()).isEmpty()
                    || !(entry.getValue() instanceof Long) || (Long) entry.getValue() <= 0L
                    || (Long) entry.getValue() > CampaignTrade.NAMES.length * (long) Integer.MAX_VALUE) {
                throw new InvalidObjectException("附庸贸易收据含无效的供应方或装运量");
            }
        }
    }

    static double score(double gain, int factories) {
        if (factories > 0) return gain / factories;
        return gain > 0 ? Double.POSITIVE_INFINITY : gain;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Long> ledger(CampaignTrade$Result receipt) {
        return receipt.subjectPacked399s;
    }

    private static long packed(CampaignTrade$Market market, int buyer, int seller) {
        Map<String, Long> packed = ledger(market.results[buyer]);
        if (packed == null) return 0;
        Long value = packed.get(sellerKey(market, seller));
        return value == null ? 0 : value;
    }

    private static String sellerKey(CampaignTrade$Market market, int seller) {
        String key = market.key(seller);
        if (key == null || key.isEmpty()) throw new IllegalStateException("贸易结算缺少供应方标识 " + seller);
        return key;
    }

    private static long blocks(long units) {
        return (units + SUBJECT_LOT - 1) / SUBJECT_LOT;
    }
}
