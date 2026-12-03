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
        String key;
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
        boolean paused;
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
        CampaignTrade$Result r = TradePanels399s.ledger(d);
        s.result = r;
        IndustryRules$Country c = d.country;
        s.auto = Trade323.auto(c);
        s.paused = c.materialPaused;
        for (int i = 0; i < Res322.N; i++) {
            s.autoResource[i] = Trade323.autoRes(c, i);
            if (r != null) {
                s.net[i] = r.balance(i);
                s.figures[i] = TradePanels399s.figures(d, r, i);
            }
        }
        if (r != null) {
            s.importFactories = r.importFactories;
            s.exportFactories = r.exportFactories;
        }
        int setting = c.autoImportBudgetPlusOne399s;
        s.budget = setting == 0 ? -1 : setting - 1;
        int max = Math.max(1, Math.min(TradeBudget399s.MAX_BUDGET, d.market.initialFactories[d.civ]));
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
            l.reason = TradeLaw399s.reason(d.civ, law);
            s.laws.add(l);
        }
        List<String> rows = TradeLaw399s.rows(d.civ);
        s.lawHead = rows.get(0);
        s.lawNote = rows.get(1);
        return s;
    }

    static int bought(CampaignTrade$Desk d, CampaignTrade$Market mk, int seller, int raw) {
        int[] mine = d.existing(mk.key(seller));
        return mine != null && raw < mine.length ? (int) Math.min(Integer.MAX_VALUE, Math.abs((long) mine[raw])) : 0;
    }

    static String nameOf(CampaignTrade$Desk d, int civ) {
        return d.game.getCiv(civ).getCivName();
    }

    /** 某种原料的卖家表：能交易的、已有订单的，以及因战争、禁运、无运力等暂不可交易的。 */
    static List<Seller> sellers(CampaignTrade$Desk d, int raw) {
        List<Seller> out = new ArrayList<Seller>();
        CampaignTrade$Market mk = d.market;
        Set<Integer> listed = new HashSet<Integer>();
        for (Object o : mk.sellers(d.civ, raw)) listed.add((Integer) o);
        for (int s = 1; s < mk.results.length; s++) {
            if (s == d.civ) continue;
            CampaignTrade$Result seller = mk.results[s];
            boolean active = seller != null && !seller.broken;
            int left = active ? mk.surplus(s, raw) : 0;
            int mine = bought(d, mk, s, raw);
            if (left <= 0 && mine <= 0) continue;
            Seller row = new Seller();
            row.civ = s;
            row.key = mk.key(s);
            row.name = nameOf(d, s);
            row.offered = Math.max(0, left);
            row.mine = mine;
            row.influence = TradeInfluence399s.score(d.civ, s);
            row.unitsPerFactory = SubjectTrade399s.unitsPerFactory(d.civ, s);
            fill(d, mk, row, raw, active, listed.contains(s));
            out.add(row);
        }
        return out;
    }

    private static boolean atWar(CampaignTrade$Desk d, int seller) {
        return d.game.getCivsAtWar(d.civ, seller) || d.game.getCivsAtWar(seller, d.civ);
    }

    static boolean canIncrease(CampaignTrade$Desk d, int seller, String key, int raw) {
        return seller > 0 && seller != d.civ && !atWar(d, seller) && !Dip345.blocked(d.civ, seller)
                && d.canIncrease400(key, raw);
    }

    private static void fill(CampaignTrade$Desk d, CampaignTrade$Market mk, Seller row, int raw,
                             boolean active, boolean listed) {
        int s = row.civ;
        row.war = atWar(d, s);
        row.embargo = Dip345.blocked(d.civ, s);
        TradeRoutes$Route route = active ? mk.routeInfo(d.civ, s, raw) : null;
        row.route = route == null ? 0 : route == TradeRoutes.LAND ? 1 : 2;
        row.tradable = listed && !row.war && !row.embargo;
        boolean allowed = active && canIncrease(d, s, row.key, raw);
        row.canPlus = allowed;
        if (row.tradable && allowed) return;
        if (row.war) row.reason = "战争中";
        else if (row.embargo) row.reason = "禁运中";
        else if (!active) row.reason = "供应国暂不可交易";
        else if (row.route == 0) row.reason = "无陆路或海路";
        else if (row.offered <= 0 && allowed) row.reason = "可预约 · 预计到货 0";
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
