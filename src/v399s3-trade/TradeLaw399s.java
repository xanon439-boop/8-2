package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

final class TradeLaw399s {
    // PoliticalPower 以 0.1 政治点为单位存储。
    static final int COST = 1500;

    private TradeLaw399s() {}

    private static String unavailable(int civ, int law) {
        if (law == 2 || law == 3) {
            Civilization country = CFG.game.getCiv(civ);
            int economy = EconomyRules.law(country);
            if (law == 3 && !country.isAtWar()) return "需要处于战争";
            if (law == 3 && economy < 2) return "需要战时动员或总动员";
            if (law == 2 && economy < 1) return "需要部分动员、战时动员或总动员";
        }
        if (!PoliticalPower.canAfford(civ, COST)) return "政治点数不足，需要 150 PP";
        return null;
    }

    static synchronized boolean enact(int civ, int law) {
        if (law < 0 || law >= Law341.TRADE.length) throw new IllegalArgumentException("贸易法 " + law);
        IndustryRules$Country country = Equipment.ensure(civ);
        if (country.tradeLaw341 == law || unavailable(civ, law) != null) return false;
        if (!PoliticalPower.spend(civ, COST)) return false;
        country.tradeLaw341 = law;
        country.tradeLawTurn341 = Game_Calendar.TURN_ID;
        Occ340.version++;
        CampaignTrade.invalidateMarketPolicy399s();
        return true;
    }

    static List<String> rows(int civ) {
        int current = Law341.trade(civ);
        List<String> rows = new ArrayList<String>();
        rows.add("当前：" + Law341.TRADE[current] + " · 更换 150 PP · 持有 "
                + PoliticalPower.fmt(PoliticalPower.get(civ)) + " PP");
        rows.add("每种国产原料按法律预留出口，未售份额也留在市场。实际发货才能换得民工。");
        for (int law = 0; law < Law341.TRADE.length; law++) {
            String reason = law == current ? null : unavailable(civ, law);
            String prefix = law == current ? Hi341.KEY + "✓ " : reason == null ? "" : "【不可选】";
            rows.add(prefix + Law341.TRADE[law] + (reason == null ? "" : " · " + reason)
                    + "\n法定出口 " + TradeMarket399s.exportPercent(civ, law)
                    + " · 军工、船坞、建设 " + Law341.pct(Law341.FACTORY[law])
                    + " · 科研 " + Law341.pct(Law341.RESEARCH[law]));
        }
        return rows;
    }

    /** 供菜单和整屏面板共用：返回 null 表示这部法律现在可以颁布。 */
    static String reason(int civ, int law) {
        return law == Law341.trade(civ) ? null : unavailable(civ, law);
    }

    /** 菜单和整屏面板共用的换法入口：成功返回 null，否则返回拒绝原因，状态保持不变。 */
    static String trySet(int civ, int law) {
        if (law < 0 || law >= Law341.TRADE.length) throw new IllegalArgumentException("贸易法 " + law);
        if (law == Law341.trade(civ)) return "已是当前贸易法";
        String reason = unavailable(civ, law);
        if (reason != null) return reason;
        return enact(civ, law) ? null : "政治点数不足，需要 150 PP";
    }

    static void choose(int civ, int row, Runnable back) {
        int law = row - 2;
        if (law < 0 || law >= Law341.TRADE.length || law == Law341.trade(civ)) {
            Law341.tradeMenu(civ, back);
            return;
        }
        String reason = trySet(civ, law);
        if (reason != null) {
            Law341.toast(reason);
            Law341.tradeMenu(civ, back);
        } else if (back != null) {
            back.run();
        }
    }
}
