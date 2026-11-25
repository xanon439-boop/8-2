package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v339：贸易界面按钢铁雄心4 重做。
 *  - 主页：6 种原料各一行（✓ 够用 / ✗ 缺多少），顶部显示进口占用、出口换来的民工；
 *  - 点原料 → 卖家列表，任何时候都能直接加减批数（不用先关自动贸易）；
 *  - “按国家浏览”：像钢铁雄心4 的贸易页一样按国家列出能卖的原料；
 *  - 手动买的批数优先结算，自动贸易只补剩下的缺口（原来开自动时手动工单不生效）；
 *  - 港口、海陆路线、工单优先级等都自动处理，收在“高级”里。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Trade339 {
    private Trade339() {}

    // ------------------------------------------------------------------ 结算

    /** 取代 Trade323.control：玩家国家始终先结算手动工单。 */
    static int control(int civ, int player) {
        return player;
    }

    /** 第二轮结算时，开着自动贸易的玩家再按缺口自动补货。 */
    static boolean alsoAuto(int civ, int pass) {
        try {
            return pass == 1 && CountryControl.player(civ) >= 0 && Trade323.auto(CampaignTrade.getCountry(civ));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 界面

    private static int at(int[] a, int i) {
        return a != null && i < a.length ? a[i] : 0;
    }

    private static String name(CampaignTrade$Desk d, int civ) {
        try {
            return d.game.getCiv(civ).getCivName();
        } catch (RuntimeException ex) {
            return "#" + civ;
        }
    }

    private static void invalidate(CampaignTrade$Desk d) {
        try {
            CampaignTrade.invalidateCountryPreview(d.civ);
        } catch (RuntimeException ignored) {
            // 下回合重算
        }
    }

    private static CampaignTrade$Market market(CampaignTrade$Desk d) {
        try {
            return d.market != null ? d.market : CampaignTrade.preview(d.game, d.civ);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static int bought(CampaignTrade$Desk d, CampaignTrade$Market mk, int seller, int m) {
        try {
            int[] mine = d.existing(mk.key(seller));
            return mine != null && m < mine.length ? Math.abs(mine[m]) : 0;
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    private static void show(String title, List<String> rows, final List<Runnable> acts, Runnable back) {
        OrderMenu.show(title, rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i >= 0 && i < acts.size() && acts.get(i) != null) acts.get(i).run();
            }
        }, back);
    }

    /** 主页。 */
    static void main(final CampaignTrade$Desk d) {
        try {
            d.refresh();
            final IndustryRules$Country c = d.country;
            CampaignTrade$Result r = CampaignTrade.current323(d.civ);
            final boolean on = Trade323.auto(c);
            List<String> rows = new ArrayList<String>();
            List<Runnable> acts = new ArrayList<Runnable>();
            rows.add(on ? "自动贸易：开 · 自动补齐缺口（你手动买的优先）· 点按关闭"
                    : "自动贸易：关 · 只按你手动买的批数进口 · 点按打开");
            acts.add(new Runnable() {
                public void run() {
                    if (c != null) c.tradeManual323 = !c.tradeManual323;
                    invalidate(d);
                    main(d);
                }
            });
            for (int i = 0; i < Res322.N; i++) {
                final int m = i;
                StringBuilder sb = new StringBuilder(CampaignTrade.NAMES[i]);
                if (r != null) {
                    int bal = r.balance(i);
                    sb.append(bal < 0 ? " ✗ 缺 " + (-bal) : " ✓");
                    sb.append("\n产 ").append(at(r.domestic, i)).append(" · 需 ").append(at(r.demand, i))
                            .append(" · 进 ").append(at(r.imports, i)).append(" · 出 ").append(at(r.exports, i));
                }
                if (on && !Trade323.autoRes(c, i)) sb.append(" · 此项不自动");
                String row = ResourceUi.row(i, sb.toString());
                rows.add(r != null && r.balance(i) < 0 ? Hi341.warn(row) : row);
                acts.add(new Runnable() { public void run() { resource(d, m); } });
            }
            final int built = Res340.built(d.civ), queued = Res340.queued(d.civ);
            rows.add("合成炼油厂 " + built + " 座" + (queued > 0 ? "（在建 " + queued + "）" : "")
                    + " · 每座每回合产石油 " + Res340.OIL_PER + "、橡胶 " + Res340.RUBBER_PER + " ›");
            acts.add(new Runnable() { public void run() { refinery(d); } });
            final int law = Law341.trade(d.civ);
            rows.add(Hi341.KEY + "贸易法：" + Law341.TRADE[law] + " · 出口上限 " + Math.round(Law341.SHARE[law] * 100) + "% · 工厂产出 "
                    + Law341.pct(Law341.FACTORY[law]) + " ›");
            acts.add(new Runnable() {
                public void run() {
                    Law341.tradeMenu(d.civ, new Runnable() { public void run() { invalidate(d); main(d); } });
                }
            });
            rows.add("按国家浏览 · 谁有原料可卖 ›");
            acts.add(new Runnable() { public void run() { countries(d); } });
            rows.add("高级：港口、海陆路线与工单 ›");
            acts.add(new Runnable() { public void run() { d.overview(); } });
            String title = "贸易";
            if (r != null) title = "贸易 · 进口占用民工 " + r.importFactories + " · 出口换得民工 " + r.exportFactories;
            show(title, rows, acts, null);
        } catch (RuntimeException ex) {
            d.overview();
        }
    }

    /** 某种原料：卖家列表，点卖家加减批数。 */
    static void resource(final CampaignTrade$Desk d, final int m) {
        final IndustryRules$Country c = d.country;
        final boolean on = Trade323.auto(c);
        List<String> rows = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        CampaignTrade$Result r = CampaignTrade.current323(d.civ);
        if (r != null) {
            int bal = r.balance(m);
            rows.add((bal < 0 ? "✗ 缺 " + (-bal) : "✓ 够用") + " · 产 " + at(r.domestic, m) + " · 需 "
                    + at(r.demand, m) + " · 进 " + at(r.imports, m));
            acts.add(null);
        }
        if (on) {
            rows.add(Trade323.autoRes(c, m) ? "自动购买" + CampaignTrade.NAMES[m] + "：开 · 点按关闭"
                    : "自动购买" + CampaignTrade.NAMES[m] + "：关 · 点按打开");
            acts.add(new Runnable() {
                public void run() {
                    if (c != null) c.tradeNoAuto324 ^= (1 << m);
                    invalidate(d);
                    resource(d, m);
                }
            });
        }
        final Runnable back = new Runnable() { public void run() { resource(d, m); } };
        CampaignTrade$Market mk = market(d);
        List<int[]> list = new ArrayList<int[]>();
        if (mk != null) {
            try {
                for (Object o : mk.sellers(d.civ, m)) {
                    int s = ((Integer) o).intValue();
                    int left = mk.surplus(s, m);
                    int mine = bought(d, mk, s, m);
                    if (left > 0 || mine > 0) list.add(new int[] {s, left, mine});
                }
            } catch (RuntimeException ignored) {
                // 卖家列表算不出来时显示为空
            }
        }
        Collections.sort(list, new java.util.Comparator<int[]>() {
            public int compare(int[] a, int[] b) { return (b[2] * 10000 + b[1]) - (a[2] * 10000 + a[1]); }
        });
        if (list.isEmpty()) {
            rows.add("目前没有国家能卖" + CampaignTrade.NAMES[m]);
            acts.add(null);
        }
        for (int k = 0; k < list.size() && k < 15; k++) {
            final int[] row = list.get(k);
            rows.add(name(d, row[0]) + " · 可卖 " + row[1] + (row[2] > 0 ? " · 已买 " + row[2] + " 批" : "") + " ›");
            acts.add(new Runnable() { public void run() { lots(d, m, row[0], back); } });
        }
        rows.add("1 批 = 8 单位，每批每回合占用 1 名民工；手动买的优先，自动只补剩下的缺口");
        acts.add(null);
        show(CampaignTrade.NAMES[m] + " · 卖家", rows, acts, new Runnable() { public void run() { main(d); } });
    }

    /** 加减批数。 */
    static void lots(final CampaignTrade$Desk d, final int m, final int seller, final Runnable back) {
        try {
            d.refresh();
            CampaignTrade$Market mk = d.market;
            final String key = mk.key(seller);
            int[] mine = d.existing(key);
            final int cur = mine != null && m < mine.length ? mine[m] : 0;
            final int abs = Math.abs(cur);
            List<String> rows = new ArrayList<String>();
            List<Runnable> acts = new ArrayList<Runnable>();
            rows.add("+1 批");
            acts.add(new Runnable() { public void run() { d.setQuantity323(m, key, cur, abs + 1, back); } });
            rows.add("+5 批");
            acts.add(new Runnable() { public void run() { d.setQuantity323(m, key, cur, abs + 5, back); } });
            if (abs > 0) {
                rows.add("−1 批");
                acts.add(new Runnable() { public void run() { d.setQuantity323(m, key, cur, abs - 1, back); } });
                rows.add("全部取消");
                acts.add(new Runnable() { public void run() { d.setQuantity323(m, key, cur, 0, back); } });
            }
            show(name(d, seller) + " · " + CampaignTrade.NAMES[m] + " · 已买 " + abs + " 批", rows, acts, back);
        } catch (RuntimeException ex) {
            back.run();
        }
    }

    /** 按国家浏览：谁有原料可卖。 */
    static void countries(final CampaignTrade$Desk d) {
        CampaignTrade$Market mk = market(d);
        final Map<Integer, int[]> stock = new LinkedHashMap<Integer, int[]>();
        if (mk != null) {
            for (int m = 0; m < Res322.N; m++) {
                try {
                    for (Object o : mk.sellers(d.civ, m)) {
                        int s = ((Integer) o).intValue();
                        int left = mk.surplus(s, m);
                        int mine = bought(d, mk, s, m);
                        if (left <= 0 && mine <= 0) continue;
                        int[] a = stock.get(s);
                        if (a == null) { a = new int[Res322.N * 2]; stock.put(s, a); }
                        a[m] = left;
                        a[Res322.N + m] = mine;
                    }
                } catch (RuntimeException ignored) {
                    // 跳过这种原料
                }
            }
        }
        List<Integer> order = new ArrayList<Integer>(stock.keySet());
        Collections.sort(order, new java.util.Comparator<Integer>() {
            public int compare(Integer a, Integer b) { return sum(stock.get(b)) - sum(stock.get(a)); }
        });
        List<String> rows = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        if (order.isEmpty()) {
            rows.add("目前没有国家有原料可卖");
            acts.add(null);
        }
        final Runnable self = new Runnable() { public void run() { countries(d); } };
        for (int k = 0; k < order.size() && k < 20; k++) {
            final int s = order.get(k);
            final int[] a = stock.get(s);
            StringBuilder sb = new StringBuilder(name(d, s)).append(" ·");
            for (int m = 0; m < Res322.N; m++) {
                if (a[m] > 0 || a[Res322.N + m] > 0) {
                    sb.append(' ').append(CampaignTrade.NAMES[m]).append(a[m]);
                    if (a[Res322.N + m] > 0) sb.append("(已买").append(a[Res322.N + m]).append(")");
                }
            }
            rows.add(sb.append(" ›").toString());
            acts.add(new Runnable() {
                public void run() {
                    List<String> r2 = new ArrayList<String>();
                    List<Runnable> a2 = new ArrayList<Runnable>();
                    for (int m = 0; m < Res322.N; m++) {
                        if (a[m] <= 0 && a[Res322.N + m] <= 0) continue;
                        final int mm = m;
                        r2.add(CampaignTrade.NAMES[m] + " · 可卖 " + a[m] + (a[Res322.N + m] > 0 ? " · 已买 " + a[Res322.N + m] + " 批" : "") + " ›");
                        a2.add(new Runnable() { public void run() { lots(d, mm, s, self); } });
                    }
                    show(name(d, s) + " · 可卖原料", r2, a2, self);
                }
            });
        }
        show("按国家浏览", rows, acts, new Runnable() { public void run() { main(d); } });
    }

    /** v340：合成炼油厂。 */
    static void refinery(final CampaignTrade$Desk d) {
        final int civ = d.civ;
        List<String> rows = new ArrayList<String>();
        List<Runnable> acts = new ArrayList<Runnable>();
        final Runnable self = new Runnable() { public void run() { refinery(d); } };
        rows.add("已建 " + Res340.built(civ) + " 座 · 在建 " + Res340.queued(civ) + " 座 · 上限 " + Res340.cap(civ)
                + " 座（民用工厂数的 1/4）");
        acts.add(null);
        rows.add("建造 1 座（" + Res340.BUILD_TURNS + " 回合建成，建造期间占 1 名民工，建成后不占）");
        acts.add(new Runnable() {
            public void run() {
                FieldTouch.note(Res340.queue(civ) ? "已开工" : "已达上限");
                invalidate(d);
                refinery(d);
            }
        });
        if (Res340.queued(civ) > 0) {
            rows.add("取消 1 座在建");
            acts.add(new Runnable() { public void run() { Res340.cancel(civ); invalidate(d); refinery(d); } });
        }
        if (Res340.built(civ) > 0) {
            rows.add("拆除 1 座");
            acts.add(new Runnable() { public void run() { Res340.demolish(civ); invalidate(d); refinery(d); } });
        }
        show("合成炼油厂", rows, acts, new Runnable() { public void run() { main(d); } });
    }

    private static int sum(int[] a) {
        int t = 0;
        for (int m = 0; m < Res322.N; m++) t += a[m];
        return t;
    }
}
