package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * v323/v324：按钢铁雄心4简化的贸易界面。
 * 自动贸易（默认开）时，玩家国家和电脑一样每回合按缺口自动购买，每种资源可单独关闭自动购买；
 * 关掉总开关后沿用原来的手动工单，在资源页里直接加减批数。
 * 所有国家最多出口本国产量的一半（钢铁雄心4的出口导向贸易法）。
 */
final class Trade323 {
    private Trade323() {}

    static final double EXPORT_SHARE = 0.5;

    static boolean auto(IndustryRules$Country c) {
        return c == null || !c.tradeManual323;
    }

    static boolean autoRes(IndustryRules$Country c, int m) {
        return c == null || (c.tradeNoAuto324 & (1 << m)) == 0;
    }

    /** Market.allocate 判断“由电脑代办”的地方：自动贸易开着时把玩家当作电脑处理。 */
    static int control(int civ, int player) {
        if (player < 0) return player;
        try {
            return auto(CampaignTrade.getCountry(civ)) ? -1 : player;
        } catch (RuntimeException ex) {
            return player;
        }
    }

    /** 自动购买的卖家列表：玩家关掉这种资源的自动购买时给空表。 */
    @SuppressWarnings("rawtypes")
    static List offers(int buyer, int m, List list) {
        try {
            if (CountryControl.player(buyer) < 0) return list;
            if (!autoRes(CampaignTrade.getCountry(buyer), m)) return Collections.emptyList();
        } catch (RuntimeException ignored) {
            // 出错时照常购买
        }
        return list;
    }

    /** 出口上限：本国这种资源产量的一半，减去已经出口的部分。 */
    static int capExport(CampaignTrade$Market mk, int seller, int m, int raw) {
        try {
            CampaignTrade$Result r = mk.results[seller];
            if (r == null || r.domestic == null || m >= r.domestic.length) return raw;
            int limit = (int) Math.floor(r.domestic[m] * EXPORT_SHARE) - (r.exports != null && m < r.exports.length ? r.exports[m] : 0);
            return Math.min(raw, Math.max(0, limit));
        } catch (RuntimeException ex) {
            return raw;
        }
    }

    private static String sign(int v) {
        return v > 0 ? "+" + v : String.valueOf(v);
    }

    private static int at(int[] a, int i) {
        return a != null && i < a.length ? a[i] : 0;
    }

    private static void invalidate(CampaignTrade$Desk d) {
        try {
            CampaignTrade.invalidateCountryPreview(d.civ);
        } catch (RuntimeException ignored) {
            // 预览会在下回合重算
        }
    }

    static void main(final CampaignTrade$Desk d) {
        try {
            d.refresh();
            final IndustryRules$Country c = d.country;
            CampaignTrade$Result r = CampaignTrade.current323(d.civ);
            List<String> items = new ArrayList<String>();
            final boolean on = auto(c);
            items.add(on ? "自动贸易：开 · 每回合按缺口自动购买 · 点按改为手动"
                    : "自动贸易：关 · 按手动工单进口 · 点按改为自动");
            for (int i = 0; i < Res322.N; i++) {
                StringBuilder sb = new StringBuilder();
                sb.append(CampaignTrade.NAMES[i]);
                if (r != null) {
                    int bal = r.balance(i);
                    sb.append(bal < 0 ? " · 缺 " + (-bal) : " · 结余 " + sign(bal));
                }
                if (on) sb.append(autoRes(c, i) ? " · 自动" : " · 不自动购买");
                if (r != null) {
                    sb.append("\n产 ").append(at(r.domestic, i))
                            .append(" · 需 ").append(at(r.demand, i))
                            .append(" · 进 ").append(at(r.imports, i))
                            .append(" · 出 ").append(at(r.exports, i));
                }
                items.add(ResourceUi.row(i, sb.toString()));
            }
            items.add("高级：航线、港口与工单 ›");
            final int advanced = items.size() - 1;
            String title = "贸易";
            if (r != null) title = "贸易 · 进口占用民工 " + r.importFactories + " 座";
            OrderMenu.show(title, items, new OrderMenu$Pick() {
                @Override
                public void choose(int k) {
                    if (k == 0) {
                        if (c != null) c.tradeManual323 = !c.tradeManual323;
                        invalidate(d);
                        main(d);
                    } else if (k == advanced) {
                        d.overview();
                    } else if (k >= 1 && k <= Res322.N) {
                        detail(d, k - 1);
                    }
                }
            }, null);
        } catch (RuntimeException ex) {
            d.overview();
        }
    }

    static void detail(final CampaignTrade$Desk d, final int m) {
        final IndustryRules$Country c = d.country;
        final boolean on = auto(c);
        List<String> items = new ArrayList<String>();
        final List<Integer> sellerAt = new ArrayList<Integer>();
        CampaignTrade$Result r = CampaignTrade.current323(d.civ);
        if (r != null) {
            int bal = r.balance(m);
            items.add((bal < 0 ? "缺 " + (-bal) : "结余 " + sign(bal)) + "\n产 " + at(r.domestic, m) + " · 需 "
                    + at(r.demand, m) + " · 进 " + at(r.imports, m) + " · 出 " + at(r.exports, m));
            sellerAt.add(-1);
        }
        final int toggle = items.size();
        if (on) items.add(autoRes(c, m) ? "自动购买" + CampaignTrade.NAMES[m] + "：开 · 点按关闭"
                : "自动购买" + CampaignTrade.NAMES[m] + "：关 · 点按打开");
        else items.add("自动贸易已关 · 点下面的国家加减批数（1 批 = 8 单位，占 1 座民工）");
        sellerAt.add(-1);
        try {
            CampaignTrade$Market mk = d.market != null ? d.market : CampaignTrade.preview(d.game, d.civ);
            List<int[]> rows = new ArrayList<int[]>();
            if (mk != null) {
                for (Object o : mk.sellers(d.civ, m)) {
                    int s = ((Integer) o).intValue();
                    int left = mk.surplus(s, m);
                    int[] mine = null;
                    try {
                        mine = d.existing(mk.key(s));
                    } catch (RuntimeException ignored) {
                        mine = null;
                    }
                    int lots = mine != null && m < mine.length ? Math.abs(mine[m]) : 0;
                    if (left > 0 || lots > 0) rows.add(new int[] {s, left, lots});
                }
            }
            Collections.sort(rows, (a, b) -> b[1] - a[1]);
            if (rows.isEmpty()) {
                items.add("目前没有国家能出口" + CampaignTrade.NAMES[m]);
                sellerAt.add(-1);
            }
            for (int k = 0; k < rows.size() && k < 12; k++) {
                int[] row = rows.get(k);
                String name;
                try {
                    name = d.game.getCiv(row[0]).getCivName();
                } catch (RuntimeException ex) {
                    name = "#" + row[0];
                }
                String line = name + " · 可出口 " + row[1];
                if (!on || row[2] > 0) line += " · 手动工单 " + row[2] + " 批";
                items.add(line);
                sellerAt.add(row[0]);
            }
        } catch (RuntimeException ex) {
            items.add("卖家列表暂时无法计算");
            sellerAt.add(-1);
        }
        items.add("高级：航线、港口与工单 ›");
        final int advanced = items.size() - 1;
        final Runnable back = new Runnable() {
            @Override
            public void run() {
                detail(d, m);
            }
        };
        OrderMenu.show(CampaignTrade.NAMES[m] + " · 卖家（每国最多出口产量的一半）", items, new OrderMenu$Pick() {
            @Override
            public void choose(int k) {
                if (k == advanced) {
                    d.overview();
                } else if (k == toggle && on) {
                    if (c != null) c.tradeNoAuto324 ^= (1 << m);
                    invalidate(d);
                    detail(d, m);
                } else if (!on && k >= 0 && k < sellerAt.size() && sellerAt.get(k) >= 0) {
                    lots(d, m, sellerAt.get(k).intValue(), back);
                } else {
                    detail(d, m);
                }
            }
        }, new Runnable() {
            @Override
            public void run() {
                main(d);
            }
        });
    }

    /** 手动模式：对某个卖家加减 1 批。 */
    static void lots(final CampaignTrade$Desk d, final int m, final int seller, final Runnable back) {
        try {
            d.refresh();
            CampaignTrade$Market mk = d.market;
            final String key = mk.key(seller);
            int[] mine = d.existing(key);
            final int cur = mine != null && m < mine.length ? mine[m] : 0;
            final int abs = Math.abs(cur);
            String name;
            try {
                name = d.game.getCiv(seller).getCivName();
            } catch (RuntimeException ex) {
                name = "#" + seller;
            }
            List<String> items = new ArrayList<String>();
            items.add("增加 1 批（+8 单位）");
            items.add(abs > 0 ? "减少 1 批" : "减少 1 批（当前为 0）");
            items.add(abs > 0 ? "取消这项进口" : "返回");
            OrderMenu.show(name + " · " + CampaignTrade.NAMES[m] + " · 当前 " + abs + " 批", items, new OrderMenu$Pick() {
                @Override
                public void choose(int k) {
                    if (k == 0) d.setQuantity323(m, key, cur, abs + 1, back);
                    else if (k == 1 && abs > 0) d.setQuantity323(m, key, cur, abs - 1, back);
                    else if (k == 2 && abs > 0) d.setQuantity323(m, key, cur, 0, back);
                    else back.run();
                }
            }, back);
        } catch (RuntimeException ex) {
            back.run();
        }
    }
}
