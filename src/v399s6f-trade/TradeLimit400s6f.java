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
        if (!hasOrder) return "";
        // 预测和上期足额到货只消除历史瓶颈，不能掩盖下期订单的暂停状态。
        if (!tradable && hardBlock) return forecast || fullyArrived || reason == null ? "" : reason;
        if (importsPaused) return "进口已暂停";
        if (orderPaused) return "本单已暂停";
        if (forecast || fullyArrived) return "";
        if (!hasRecord && !settledLastTurn) return tradable ? "待下次结算" : (reason == null ? "" : reason);
        if (offered <= 0) return "现：出口不足";
        if (gapFull) return "~现：缺口已满";
        if (shipsShort) return "现：船位不足";
        if (!affordable) return "现：民工用尽";
        if (!hasRecord) return "~上回合未成交";
        return "";
    }

    /** 与 Result.purchaseGap 一致。重订时只扣其他生效的手动订单，诊断时用全市场预计到货。 */
    static long gap(CampaignTrade$Desk d, int raw, String exclude) {
        CampaignTrade$Result r = d.market.results[d.civ];
        int imports = exclude == null ? r.imports[raw] : d.queued(raw, exclude);
        double need = r.required(raw) + CampaignTrade.stockTarget(d.country, raw);
        double supply = (double) TradeMarket399s.domestic(r, raw) + imports + r.opening(raw);
        return MaterialAllocation.rounds(Math.max(0.0, need - supply));
    }

    static void limit(CampaignTrade$Desk d, CampaignTrade$Market mk, TradeDeskData400$Seller row, int raw, int[] got) {
        row.limit = null;
        row.limitSoft = false;
        boolean hasOrder = row.mine > 0;
        boolean fullyArrived = (long) row.arrived >= (long) row.mine * 8L;
        boolean hardBlock = row.war || row.embargo || row.route == 0 || row.offered > 0;
        boolean importsPaused = d.country.materialPaused;
        boolean orderPaused = hasOrder && d.existing(row.key)[raw] < 0;
        boolean settledLastTurn = row.ordered > 0;
        if (settledLastTurn) {
            int[] opened = (int[]) TradePanels399s.ledger(d).ordersAtOpening399s4.get(row.key);
            settledLastTurn = opened[raw] > 0;
        }
        boolean hasRecord = got != null && raw < got.length && got[raw] > 0;
        boolean shipsShort = false;
        boolean affordable = true;
        boolean gapFull = false;
        if (hasOrder && !row.forecast && !fullyArrived && row.tradable && !importsPaused && !orderPaused
                && (hasRecord || settledLastTurn) && row.offered > 0) {
            TradeRoutes$Route route = mk.routeInfo(d.civ, row.civ, raw);
            TradeRoutes$Route usable = mk.usableRoute(d.civ, row.civ, raw, route);
            if (usable == null) {
                shipsShort = route != null && route != TradeRoutes.LAND && !mk.supplyUnavailable
                        && (mk.ships[d.civ] < route.hulls() || mk.routes.room(route) <= 0);
            }
            affordable = SubjectTrade399s.canAfford(mk, d.civ, row.civ, mk.factories[d.civ]);
            gapFull = gap(d, raw, null) == 0;
        }
        String text = diagnose(hasOrder, row.forecast, fullyArrived, row.tradable, hardBlock, row.reason,
                importsPaused, orderPaused, settledLastTurn, hasRecord, row.offered,
                shipsShort, affordable, gapFull);
        if (!text.isEmpty()) {
            row.limitSoft = text.charAt(0) == '~';
            row.limit = row.limitSoft ? text.substring(1) : text;
        }
    }
}
