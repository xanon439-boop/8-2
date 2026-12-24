package age.of.civilizations2.jakowski.lukasz;

/**
 * v399s6f：贸易面板卖家行瓶颈诊断（纯静态方法，不新增任何字段）。
 * 上期已参加结算却 0 到货（deliveries 无该卖家记录）时，不再被“待下次结算”遮住，
 * 依次诊断当前真实瓶颈，均正常时再以软提示显示“上回合未成交”。
 */
final class TradeLimit400s6f {
    private TradeLimit400s6f() {}

    /**
     * 纯判定函数：返回 "" 表示不显示瓶颈；返回以 "~" 开头的文案表示软提示（调用方去 "~" 并设 limitSoft=true）。
     */
    static String diagnose(boolean hasOrder, boolean forecast, boolean fullyArrived, boolean tradable, boolean hardBlock,
                           String reason, boolean importsPaused, boolean orderPaused, boolean settledLastTurn,
                           boolean hasRecord, int offered, boolean shipsShort,
                           boolean affordable, boolean gapFull) {
        if (!hasOrder || forecast || fullyArrived) return "";
        if (!tradable && hardBlock) return reason == null ? "" : reason;
        if (importsPaused) return "进口已暂停";
        if (orderPaused) return "本单已暂停";
        if (!hasRecord && !settledLastTurn) return tradable ? "待下次结算" : (reason == null ? "" : reason);
        if (offered <= 0) return "现：出口不足";
        if (gapFull) return "~现：缺口已满";
        if (shipsShort) return "现：船位不足";
        if (!affordable) return "现：民工用尽";
        if (!hasRecord) return "~上回合未成交";
        return "";
    }

    static void limit(CampaignTrade$Desk d, CampaignTrade$Market mk, TradeDeskData400$Seller row, int raw, int[] got) {
        row.limit = null;
        row.limitSoft = false;
        try {
            boolean hasOrder = row.mine > 0;
            boolean fullyArrived = (long) row.arrived >= (long) row.mine * 8L;
            boolean hardBlock = row.war || row.embargo || row.route == 0 || row.offered > 0;
            boolean importsPaused = d.country != null && d.country.materialPaused;
            boolean orderPaused = false;
            try {
                int[] order = d.existing(row.key);
                orderPaused = order != null && raw >= 0 && raw < order.length && order[raw] < 0;
            } catch (RuntimeException ignored) {
                orderPaused = false;
            }
            boolean settledLastTurn = row.ordered > 0;
            try {
                CampaignTrade$Result ledger = TradePanels399s.ledger(d);
                if (ledger != null && ledger.ordersAtOpening399s4 != null) {
                    int[] opened = (int[]) ledger.ordersAtOpening399s4.get(row.key);
                    settledLastTurn = opened != null && raw >= 0 && raw < opened.length && opened[raw] > 0;
                }
            } catch (RuntimeException ignored) {
                settledLastTurn = row.ordered > 0;
            }
            boolean hasRecord = got != null && raw >= 0 && raw < got.length && got[raw] > 0;

            boolean shipsShort = false;
            boolean affordable = true;
            boolean gapFull = false;

            boolean needCurrent = hasOrder && !row.forecast && !fullyArrived
                    && row.tradable && !importsPaused && !orderPaused
                    && (hasRecord || settledLastTurn) && row.offered > 0;
            if (needCurrent) {
                try {
                    TradeRoutes$Route route = mk.routeInfo(d.civ, row.civ, raw);
                    TradeRoutes$Route usable = mk.usableRoute(d.civ, row.civ, raw, route);
                    if (usable == null) {
                        shipsShort = route != null && route != TradeRoutes.LAND && !mk.supplyUnavailable
                                && (mk.ships[d.civ] < route.hulls() || mk.routes.room(route) <= 0);
                    }
                } catch (RuntimeException ignored) {
                    shipsShort = false;
                }
                try {
                    affordable = SubjectTrade399s.canAfford(mk, d.civ, row.civ, mk.factories[d.civ]);
                } catch (RuntimeException ignored) {
                    affordable = true;
                }
                try {
                    CampaignTrade$Result now = mk.results[d.civ];
                    gapFull = now != null && now.balance(raw) >= 0;
                } catch (RuntimeException ignored) {
                    gapFull = false;
                }
            }

            String text = diagnose(hasOrder, row.forecast, fullyArrived, row.tradable, hardBlock, row.reason,
                    importsPaused, orderPaused, settledLastTurn, hasRecord, row.offered,
                    shipsShort, affordable, gapFull);
            if (text != null && !text.isEmpty()) {
                if (text.charAt(0) == '~') {
                    row.limit = text.substring(1);
                    row.limitSoft = true;
                } else {
                    row.limit = text;
                    row.limitSoft = false;
                }
            }
        } catch (RuntimeException ignored) {
            row.limit = null;
            row.limitSoft = false;
        }
    }
}
