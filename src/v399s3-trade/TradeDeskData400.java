package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v400：贸易整屏面板的取数。只读游戏状态，不写任何字段；写入都在 TradeDesk400 里走原有的订单、预算和换法入口。
 */
final class TradeDeskData400 {
    static final String[] CONDITIONS = {
        "无额外条件", "无额外条件", "需部分动员或更高", "需处于战争，且战时动员或更高"
    };

    private TradeDeskData400() {}

    /** 卖家表格的一行。 */
    static final class Seller {
        int civ;
        String name;
        int influence;
        int offered;
        int mine;
        int unitsPerFactory;
        /** 0 无路线，1 陆路，2 海运。 */
        int route;
        boolean war;
        boolean embargo;
        boolean tradable;
        boolean canPlus;
        String reason;
    }

    static final class Law {
        int id;
        String name;
        int share;
        String factory;
        String research;
        String condition;
        String reason;
        boolean current;
    }

    static final class Snap {
        int civ;
        CampaignTrade$Result result;
        final int[] net = new int[Res322.N];
        final TradePanels399s.Figures[] figures = new TradePanels399s.Figures[Res322.N];
        boolean auto;
        final boolean[] autoResource = new boolean[Res322.N];
        /** -1 表示不限，否则为预算座数。 */
        int budget;
        int budgetMax;
        int importFactories;
        int exportFactories;
        final List<Law> laws = new ArrayList<Law>();
        String lawHead = "";
        String lawNote = "";
    }

    static Snap build(CampaignTrade$Desk d) {
        Snap s = new Snap();
        s.civ = d.civ;
        CampaignTrade$Result r = null;
        try {
            r = TradePanels399s.ledger(d);
        } catch (RuntimeException ex) {
            r = null;
        }
        s.result = r;
        IndustryRules$Country c = d.country;
        s.auto = Trade323.auto(c);
        for (int i = 0; i < Res322.N; i++) {
            s.autoResource[i] = Trade323.autoRes(c, i);
            if (r != null) {
                try {
                    s.net[i] = r.balance(i);
                    s.figures[i] = TradePanels399s.figures(d, r, i);
                } catch (RuntimeException ex) {
                    s.figures[i] = null;
                }
            }
        }
        if (r != null) {
            s.importFactories = r.importFactories;
            s.exportFactories = r.exportFactories;
        }
        int setting = c.autoImportBudgetPlusOne399s;
        s.budget = setting == 0 ? -1 : setting - 1;
        int max = 20;
        try {
            max = Math.max(1, d.market.initialFactories[d.civ]);
        } catch (RuntimeException ex) {
            max = 20;
        }
        s.budgetMax = Math.max(max, s.budget);
        int current = Law341.trade(d.civ);
        for (int law = 0; law < Law341.TRADE.length; law++) {
            Law l = new Law();
            l.id = law;
            l.name = Law341.TRADE[law];
            l.share = (int) Math.round(100 * Law341.exportShareFor(d.civ, law));
            l.factory = Law341.pct(Law341.FACTORY[law]);
            l.research = Law341.pct(Law341.RESEARCH[law]);
            l.condition = CONDITIONS[Math.min(law, CONDITIONS.length - 1)];
            l.current = law == current;
            try {
                l.reason = TradeLaw399s.reason(d.civ, law);
            } catch (RuntimeException ex) {
                l.reason = "暂时无法确认条件";
            }
            s.laws.add(l);
        }
        try {
            List<String> rows = TradeLaw399s.rows(d.civ);
            s.lawHead = rows.get(0);
            s.lawNote = rows.get(1);
        } catch (RuntimeException ex) {
            s.lawHead = "当前：" + Law341.TRADE[current];
        }
        return s;
    }

    private static int surplus(CampaignTrade$Market mk, int seller, int raw) {
        try {
            return mk.surplus(seller, raw);
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    static int bought(CampaignTrade$Desk d, CampaignTrade$Market mk, int seller, int raw) {
        try {
            int[] mine = d.existing(mk.key(seller));
            return mine != null && raw < mine.length ? Math.abs(mine[raw]) : 0;
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    static String nameOf(CampaignTrade$Desk d, int civ) {
        try {
            return d.game.getCiv(civ).getCivName();
        } catch (RuntimeException ex) {
            return "#" + civ;
        }
    }

    /** 某种原料的卖家表：能交易的、已有订单的，以及因战争、禁运、无运力等暂不可交易的。 */
    static List<Seller> sellers(CampaignTrade$Desk d, int raw) {
        List<Seller> out = new ArrayList<Seller>();
        CampaignTrade$Market mk = d.market;
        if (mk == null || mk.results == null) return out;
        Set<Integer> listed = new HashSet<Integer>();
        try {
            for (Object o : mk.sellers(d.civ, raw)) listed.add((Integer) o);
        } catch (RuntimeException ignored) {
            // 卖家列表算不出来时，下面按各国余量逐个判断
        }
        for (int s = 1; s < mk.results.length; s++) {
            if (s == d.civ) continue;
            int left = surplus(mk, s, raw);
            int mine = bought(d, mk, s, raw);
            if (left <= 0 && mine <= 0) continue;
            Seller row = new Seller();
            row.civ = s;
            row.name = nameOf(d, s);
            row.offered = Math.max(0, left);
            row.mine = mine;
            row.influence = TradeInfluence399s.score(d.civ, s);
            row.unitsPerFactory = SubjectTrade399s.unitsPerFactory(d.civ, s);
            fill(d, mk, row, raw, listed.contains(s));
            out.add(row);
        }
        return out;
    }

    private static void fill(CampaignTrade$Desk d, CampaignTrade$Market mk, Seller row, int raw, boolean listed) {
        int s = row.civ;
        try {
            row.war = d.game.getCivsAtWar(d.civ, s) || d.game.getCivsAtWar(s, d.civ);
            row.embargo = Dip345.blocked(d.civ, s);
        } catch (RuntimeException ex) {
            row.war = false;
        }
        try {
            TradeRoutes$Route route = mk.routeInfo(d.civ, s, raw);
            row.route = route == null ? 0 : route == TradeRoutes.LAND ? 1 : 2;
        } catch (RuntimeException ex) {
            row.route = 0;
        }
        row.tradable = listed && !row.war && !row.embargo;
        boolean allowed = false;
        try {
            allowed = !row.war && !row.embargo && d.canIncrease400(mk.key(s), raw);
        } catch (RuntimeException ex) {
            allowed = false;
        }
        row.canPlus = allowed;
        if (row.tradable && allowed) return;
        if (row.war) row.reason = "战争中";
        else if (row.embargo) row.reason = "禁运中";
        else if (row.route == 0) row.reason = "无陆路或海路";
        else if (row.offered <= 0) row.reason = "已无余量";
        else if (!allowed) row.reason = "暂不可交易";
        else row.reason = "运力或港口不足";
    }

    static void sort(List<Seller> rows, final int mode, final List<Integer> memory) {
        Collections.sort(rows, new Comparator<Seller>() {
            public int compare(Seller a, Seller b) {
                if (memory != null && !memory.isEmpty()) {
                    int x = memory.indexOf(a.civ);
                    int y = memory.indexOf(b.civ);
                    if (x >= 0 && y >= 0) return x - y;
                    if (x >= 0) return -1;
                    if (y >= 0) return 1;
                }
                if (a.tradable != b.tradable) return a.tradable ? -1 : 1;
                if (mode == 1) {
                    if (a.influence != b.influence) return b.influence - a.influence;
                    if (a.offered != b.offered) return b.offered - a.offered;
                } else {
                    if (a.offered != b.offered) return b.offered - a.offered;
                    if (a.influence != b.influence) return b.influence - a.influence;
                }
                return a.civ - b.civ;
            }
        });
    }
}
