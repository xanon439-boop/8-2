package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/**
 * v400：贸易整屏面板的绘制。所有矩形都来自 TradeDeskLayout400，与触控命中用的是同一份结果。
 */
final class TradeDeskView400 {
    private static String footerText;
    private static int footerWidth;
    private static int footerTextHeight;
    private static BitmapFont footerFont;
    private static List<String> footerLines;
    private static final Color SHADE = new Color(0.03f, 0.04f, 0.035f, 0.985f);
    private static final Color EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color HEAD = new Color(0.20f, 0.18f, 0.11f, 0.98f);
    private static final Color ROW = new Color(0.13f, 0.14f, 0.12f, 0.98f);
    private static final Color ROW_OFF = new Color(0.09f, 0.095f, 0.085f, 0.98f);
    private static final Color BTN = new Color(0.22f, 0.20f, 0.15f, 1f);
    private static final Color BTN_ON = new Color(0.27f, 0.36f, 0.19f, 1f);
    private static final Color BTN_DOWN = new Color(0.36f, 0.30f, 0.14f, 1f);
    private static final Color BTN_OFF = new Color(0.12f, 0.12f, 0.11f, 1f);
    private static final Color TEXT = new Color(0.92f, 0.90f, 0.84f, 1f);
    private static final Color DIM = new Color(0.62f, 0.60f, 0.54f, 1f);
    private static final Color GOLD = new Color(0.95f, 0.80f, 0.42f, 1f);
    private static final Color GOOD = new Color(0.50f, 0.76f, 0.36f, 1f);
    private static final Color LOW = new Color(0.86f, 0.34f, 0.26f, 1f);
    private static final Color TRACK = new Color(0.25f, 0.25f, 0.22f, 1f);
    private static final Color LOW_TINT = new Color(0.30f, 0.11f, 0.09f, 0.98f);

    private TradeDeskView400() {}

    static void clearFooter() {
        footerText = null;
        footerFont = null;
        footerLines = null;
    }

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color edge, Color fill) {
        rect(b, x, y, w, h, edge);
        rect(b, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        if (w > 0 && s != null && s.length() > 0) UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    /** 右对齐的数字：按实际字宽落位，列宽放不下时由 UiLayout 压缩。 */
    private static void right(SpriteBatch b, String s, int right, int y, int w, Color c) {
        int tw = Math.min(w, CFG.frontTextWidth(s));
        text(b, s, right - tw, y, tw, c, false);
    }

    private static boolean down(TradeDeskLayout400.Hot h) {
        TradeDeskLayout400.Hot p = TradeDesk400.pressed;
        return p != null && h != null && p.id == h.id && p.arg == h.arg;
    }

    private static TradeDeskLayout400.Hot hot(TradeDeskLayout400.Layout l, int id, int arg) {
        for (TradeDeskLayout400.Hot h : l.hots) if (h.id == id && h.arg == arg) return h;
        return null;
    }

    private static void button(SpriteBatch b, TradeDeskLayout400.Hot h, String label, boolean enabled, boolean on) {
        if (h == null) return;
        Color fill = !enabled ? BTN_OFF : down(h) ? BTN_DOWN : on ? BTN_ON : BTN;
        frame(b, h.x, h.y, h.w, h.h, enabled ? EDGE : TRACK, fill);
        if (label != null) {
            text(b, label, h.x + 2, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w - 4, enabled ? TEXT : DIM, true);
        }
    }

    private static void sign(SpriteBatch b, TradeDeskLayout400.Hot h, boolean plus, boolean enabled) {
        if (h == null) return;
        Color fill = !enabled ? BTN_OFF : down(h) ? BTN_DOWN : BTN;
        frame(b, h.x, h.y, h.w, h.h, enabled ? EDGE : TRACK, fill);
        int len = h.w / 2;
        int bar = Math.max(3, h.h / 12);
        Color c = enabled ? TEXT : DIM;
        rect(b, h.x + (h.w - len) / 2, h.y + (h.h - bar) / 2, len, bar, c);
        if (plus) rect(b, h.x + (h.w - bar) / 2, h.y + (h.h - len) / 2, bar, len, c);
    }

    private static void flag(SpriteBatch b, int civ, int x, int y, int w, int h) {
        Civilization c = CFG.game.getCiv(civ);
        if (c.getFlag_IsNull()) c.loadFlag();
        Image f = c.getFlag();
        if (f == null) return;
        rect(b, x - 1, y - 1, w + 2, h + 2, EDGE);
        b.setColor(Color.WHITE);
        f.draw(b, x, y - f.getHeight(), w, h);
        Pick368.flagFrame372(f, b, x, y - f.getHeight(), w, h);
    }

    static void draw(SpriteBatch b) {
        TradeDeskLayout400.Layout l = TradeDesk400.layout();
        TradeDeskData400.Snap snap = TradeDesk400.snap;
        if (snap == null) return;
        int tab = TradeDesk400.tab;
        // 整屏底板：盖住地图和所有底层按钮
        rect(b, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, SHADE);
        if (l.compact) {
            drawCompact(b, l, snap, tab);
            b.setColor(Color.WHITE);
            return;
        }
        drawHeader(b, l, snap, tab);
        if (tab == TradeDeskLayout400.LAW_TAB) {
            drawLaws(b, l, snap);
        } else {
            drawTable(b, l, snap, tab);
            drawCard(b, l, snap, tab);
        }
        drawFooter(b, l);
        b.setColor(Color.WHITE);
    }

    private static void drawCompact(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Snap snap, int tab) {
        int subpage = TradeDesk400.subpage;
        int tabs = TradeDeskLayout400.TABS;
        button(b, hot(l, TradeDeskLayout400.HOT_TAB, (tab + tabs - 1) % tabs), "‹", true, false);
        button(b, hot(l, TradeDeskLayout400.HOT_TAB, (tab + 1) % tabs), "›", true, false);
        button(b, hot(l, TradeDeskLayout400.HOT_CLOSE, 0), "关闭", true, false);
        String page;
        if (tab == TradeDeskLayout400.LAW_TAB) {
            page = "贸易法 " + (subpage + 1) + "/" + Law341.TRADE.length;
            drawLawCard(b, l, snap.laws.get(subpage));
        } else {
            String[] pages = {"卖家", "自动", "预算", "概况", "报价"};
            page = CampaignTrade.NAMES[tab] + " · " + pages[subpage];
            if (subpage == 0 || subpage == 4) drawCompactSellers(b, l, tab, subpage == 0);
            else if (subpage == 1) {
                drawAuto(b, l, snap, tab);
                button(b, hot(l, TradeDeskLayout400.HOT_COMPACT_SORT, 0),
                        TradeDesk400.sortMode == 0 ? "按余量" : "按影响", true, false);
            } else if (subpage == 2) {
                if (l.sliderY - l.bodyY < CFG.TEXT_HEIGHT) {
                    page = CampaignTrade.NAMES[tab] + " · " + budgetText(snap);
                }
                drawBudget(b, l, snap, l.x0, l.x1 - l.x0, l.sliderY - l.bodyY >= CFG.TEXT_HEIGHT);
            } else {
                drawCompactFigures(b, l, snap.figures[tab]);
            }
        }
        button(b, hot(l, TradeDeskLayout400.HOT_COMPACT_PAGE, 0), page + " ›", true, true);
        drawFooter(b, l);
    }

    static String arrivalText(TradeDeskData400.Seller s) {
        String head = s.forecast ? "预计到货 " : "实到 ";
        return head + s.arrived;
    }

    static boolean showArrival(TradeDeskData400.Seller s) {
        return s.mine > 0 || s.ordered > 0 || s.arrived > 0;
    }

    private static String bookedText(TradeDeskData400.Seller s) {
        if (s.ordered >= 0) return "当期订 " + s.ordered + "批";
        return s.mine > 0 ? "现订 " + s.mine + "批" : "";
    }

    static String fitOrderLine(TradeDeskData400.Seller s, int width) {
        String full = orderLine(s);
        if (CFG.frontTextWidth(full) <= width) return full;
        String units = s.unitsPerFactory != TradeDeskData400.LOT_UNITS ? " · 1民工=" + s.unitsPerFactory : "";
        String arrival = arrivalText(s) + units;
        String booked = bookedText(s);
        String detail = booked.isEmpty() ? arrival : arrival + " · " + booked;
        if (s.limit != null) detail += " · " + s.limit;
        if (CFG.frontTextWidth(detail) * 0.6 <= width) return detail;
        if (!booked.isEmpty() && CFG.frontTextWidth(arrival + " · " + booked) * 0.6 <= width) {
            return arrival + " · " + booked;
        }
        return arrival;
    }

    static String orderLine(TradeDeskData400.Seller s) {
        String ordered = bookedText(s);
        StringBuilder sb = new StringBuilder(arrivalText(s));
        if (!ordered.isEmpty()) sb.append(" · ").append(ordered);
        sb.append(" · ").append(s.route == 1 ? "陆" : s.route == 2 ? "海" : "无路");
        if (s.unitsPerFactory != TradeDeskData400.LOT_UNITS) sb.append(" · 1民工=").append(s.unitsPerFactory);
        if (s.limit != null) sb.append(" · ").append(s.limit);
        return sb.toString();
    }

    static String compactSellerLine(TradeDeskData400.Seller s, boolean orders) {
        if (!orders) return "影响力 " + s.influence + " · 1民工最多 " + s.unitsPerFactory;
        StringBuilder text = new StringBuilder();
        if (showArrival(s)) {
            text.append(arrivalText(s));
            String booked = bookedText(s);
            if (!booked.isEmpty()) text.append(" · ").append(booked);
            text.append(" · ");
        }
        text.append("可出口 ").append(s.offered);
        if (s.ordered >= 0 && s.mine != s.ordered) text.append(" · 现订 ").append(s.mine).append("批");
        if (s.limit != null) text.append(" · ").append(s.limit);
        else if (!showArrival(s) && s.reason != null) text.append(" · ").append(s.reason);
        return text.toString();
    }

    /** 概况的民工行；直属附庸按 40 单位成块摊分，本项数会出现 0 但有到货，所以只写合计。 */
    private static String workersText(TradePanels399s.Figures f, boolean narrow) {
        boolean subject = false;
        for (TradeDeskData400.Seller s : TradeDesk400.sellers) {
            if (s.mine > 0 && s.unitsPerFactory != TradeDeskData400.LOT_UNITS) subject = true;
        }
        if (subject) return (narrow ? "民工 合计 " : "占用民工 进口合计 ") + f.importFactories
                + (narrow ? " · 出口换 " : " · 出口换 ") + f.exportFactories;
        return narrow ? "民工 本项 " + f.importHere + "/合计 " + f.importFactories + " · 出口换 " + f.exportFactories
                : "占用民工 本项 " + f.importHere + " / 进口合计 " + f.importFactories + " · 出口换 " + f.exportFactories;
    }

    private static void drawCompactSellers(SpriteBatch b, TradeDeskLayout400.Layout l, int tab, boolean orders) {
        List<TradeDeskData400.Seller> rows = TradeDesk400.sellers;
        int pad = Math.max(2, CFG.PADDING);
        int th = CFG.TEXT_HEIGHT;
        int first = l.firstRow;
        int last = Math.min(rows.size(), first + l.visibleRows);
        String sort = TradeDesk400.sortMode == 0 ? "可出口" : "影响力";
        String range = first < last ? (first + 1) + "–" + last + " / " + rows.size() : "共 " + rows.size();
        button(b, hot(l, TradeDeskLayout400.HOT_COMPACT_SORT, 0), sort + " · " + range, true, false);
        if (rows.isEmpty()) text(b, "目前没有国家能卖" + CampaignTrade.NAMES[tab],
                l.nameX, l.listY, l.tableW - pad * 2, DIM, false);
        for (int i = first; i < last; i++) {
            TradeDeskData400.Seller s = rows.get(i);
            int y = l.listY + (i - first) * l.rowStep;
            rect(b, l.tableX, y, l.rowW, l.rowH, s.canPlus || s.mine > 0 ? ROW : ROW_OFF);
            String second = compactSellerLine(s, orders);
            text(b, s.name, l.nameX, y + pad, l.nameW, TEXT, false);
            if (l.rowH >= th * 2 + pad) text(b, second,
                    l.nameX, y + th + pad, l.nameW, s.canPlus && !(s.limit != null && !s.limitSoft) ? DIM : LOW, false);
            sign(b, hot(l, TradeDeskLayout400.HOT_MINUS, i), false, s.mine > 0);
            sign(b, hot(l, TradeDeskLayout400.HOT_PLUS, i), true, s.canPlus && s.mine < CampaignTrade.MAX_LOTS);
        }
        if (l.thumbH > 0) {
            rect(b, l.sbX, l.sbY, l.sbW, l.sbH, TRACK);
            rect(b, l.sbX, l.thumbY, l.sbW, l.thumbH, EDGE);
        }
    }

    private static void drawCompactFigures(SpriteBatch b, TradeDeskLayout400.Layout l, TradePanels399s.Figures f) {
        TradeDeskLayout400.Hot h = hot(l, TradeDeskLayout400.HOT_COMPACT_FIGURE, 0);
        if (h == null) return;
        if (f == null) {
            button(b, h, "本国账目待核对", false, false);
            return;
        }
        frame(b, h.x, h.y, h.w, h.h, EDGE, ROW);
        String[] names = figureNames(f);
        String[] values = figureValues(f, true);
        int pad = Math.max(2, CFG.PADDING);
        int line = CFG.TEXT_HEIGHT + pad;
        int page = TradeDesk400.figurePage % l.figurePages();
        for (int i = 0; i < l.figureRows && page * l.figureRows + i < values.length; i++) {
            int n = page * l.figureRows + i;
            String value = names[n].isEmpty() ? values[n] : names[n] + " " + values[n];
            if (i == 0) {
                value += " · " + accountPeriod(f);
                if (l.figurePages() > 1) value += " · " + (page + 1) + "/" + l.figurePages() + " ›";
            }
            text(b, value, h.x + pad, h.y + i * line + pad, h.w - pad * 2, i == 0 ? GOLD : TEXT, false);
        }
    }

    static String accountPeriod(TradePanels399s.Figures f) {
        return (f.forecast ? "预计第" : "第") + f.turn + "回合";
    }

    static String[] figureNames(TradePanels399s.Figures f) {
        return new String[]{"期初库存", "国产可用", f.forecast ? "预计到货" : "实到", "需求",
                "总产", "法定出口", f.forecast ? "预计出口" : "实际出口", "净额", ""};
    }

    private static String[] figureValues(TradePanels399s.Figures f, boolean narrow) {
        return new String[]{TradePanels399s.number(f.opening), TradePanels399s.number(f.homeExact),
                String.valueOf(f.imports), TradePanels399s.number(f.demandExact), String.valueOf(f.domestic),
                f.reserved < 0 ? "—（旧账）" : String.valueOf(f.reserved), String.valueOf(f.exports),
                String.valueOf(f.net), workersText(f, narrow)};
    }

    private static void drawHeader(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Snap snap, int tab) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        for (int i = 0; i < TradeDeskLayout400.TABS; i++) {
            TradeDeskLayout400.Hot h = hot(l, TradeDeskLayout400.HOT_TAB, i);
            if (h == null) continue;
            boolean active = i == tab;
            boolean lack = i < Res322.N && snap.net[i] < 0;
            Color fill = down(h) ? BTN_DOWN : active ? HEAD : lack ? LOW_TINT : ROW;
            frame(b, h.x, h.y, h.w, h.h, active ? GOLD : lack ? LOW : EDGE, fill);
            int y1 = h.y + pad;
            int y2 = h.y + pad * 2 + th;
            if (i < Res322.N) {
                ResourceUi.draw(b, i, h.x + pad * 2, y1, th);
                text(b, CampaignTrade.NAMES[i], h.x + pad * 3 + th, y1, h.w - pad * 4 - th, active ? GOLD : TEXT, false);
                int net = snap.net[i];
                String s = net > 0 ? "+" + net : net < 0 ? "-" + (-net) : "0";
                text(b, snap.result == null ? "-" : s, h.x + pad, y2, h.w - pad * 2, net < 0 ? LOW : GOOD, true);
            } else {
                text(b, "贸易法", h.x + pad, y1, h.w - pad * 2, active ? GOLD : TEXT, true);
                int cur = Law341.trade(snap.civ);
                text(b, Law341.TRADE[cur], h.x + pad, y2, h.w - pad * 2, DIM, true);
            }
        }
        button(b, hot(l, TradeDeskLayout400.HOT_CLOSE, 0), "关闭", true, false);
    }

    private static void drawTable(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Snap snap, int tab) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        List<TradeDeskData400.Seller> rows = TradeDesk400.sellers;
        // 表头：同时是两个排序按钮
        rect(b, l.tableX, l.tableY, l.tableW, l.tableHeadH, HEAD);
        int hy = l.tableY + (l.tableHeadH - th) / 2;
        int first = l.firstRow;
        int last = Math.min(rows.size(), first + l.visibleRows);
        int two = th * 2 + pad;
        int ty1 = l.tableY + (l.tableHeadH - two) / 2;
        text(b, CampaignTrade.NAMES[tab] + " · 卖家", l.nameX, ty1, l.nameW, GOLD, false);
        if (!rows.isEmpty()) {
            text(b, "第 " + (first + 1) + "–" + last + " / 共 " + rows.size(), l.nameX, ty1 + th + pad, l.nameW, DIM, false);
        }
        TradeDeskLayout400.Hot si = hot(l, TradeDeskLayout400.HOT_SORT_INFLUENCE, 0);
        TradeDeskLayout400.Hot sv = hot(l, TradeDeskLayout400.HOT_SORT_VOLUME, 0);
        sortCell(b, si, "影响力", TradeDesk400.sortMode == 1);
        sortCell(b, sv, "可出口", TradeDesk400.sortMode == 0);
        text(b, "现订", l.lotsX, hy, l.lotsW, DIM, true);

        if (rows.isEmpty()) {
            text(b, "目前没有国家能卖" + CampaignTrade.NAMES[tab], l.nameX, l.listY + pad, l.tableW - pad * 2, DIM, false);
        }
        for (int i = 0; i < l.visibleRows && first + i < rows.size(); i++) {
            TradeDeskData400.Seller s = rows.get(first + i);
            int ry = l.listY + i * l.rowStep;
            boolean live = s.tradable && s.canPlus;
            rect(b, l.tableX, ry, l.rowW, l.rowH, live || s.mine > 0 ? ROW : ROW_OFF);
            if (s.mine > 0) rect(b, l.tableX, ry, Math.max(3, pad), l.rowH, GOLD);
            Color main = live ? TEXT : DIM;
            int fh = l.flagW * 2 / 3;
            flag(b, s.civ, l.nameX, ry + (l.rowH - fh) / 2, l.flagW, fh);
            int tx = l.nameX + l.flagW + pad * 2;
            int tw = l.nameX + l.nameW - tx;
            text(b, s.name, tx, ry + pad, tw, main, false);
            String line2;
            Color c2 = DIM;
            if (showArrival(s)) {
                line2 = fitOrderLine(s, tw);
                if (s.limit != null && !s.limitSoft) c2 = LOW;
            } else if (live) {
                line2 = (s.route == 1 ? "陆路" : s.route == 2 ? "海运" : "无路线") + " · 1民工=" + s.unitsPerFactory;
            } else {
                line2 = s.reason == null ? "暂不可交易" : s.reason;
                c2 = LOW;
            }
            text(b, line2, tx, ry + pad * 2 + th, tw, c2, false);
            int cy = ry + (l.rowH - th) / 2;
            right(b, String.valueOf(s.influence), l.influenceX + l.influenceW, cy, l.influenceW,
                    s.influence >= 250 ? GOOD : main);
            right(b, String.valueOf(s.offered), l.volumeX + l.volumeW, cy, l.volumeW, main);
            right(b, s.mine > 0 ? s.mine + "批" : "0", l.lotsX + l.lotsW, cy, l.lotsW, s.mine > 0 ? GOLD : DIM);
            sign(b, hot(l, TradeDeskLayout400.HOT_MINUS, first + i), false, s.mine > 0);
            sign(b, hot(l, TradeDeskLayout400.HOT_PLUS, first + i), true, s.canPlus && s.mine < CampaignTrade.MAX_LOTS);
        }
        if (l.thumbH > 0) {
            // 滚动条：轨道 + 滑块，12 dp 宽，可拖动
            rect(b, l.sbX, l.sbY, l.sbW, l.sbH, TRACK);
            rect(b, l.sbX, l.thumbY, l.sbW, l.thumbH, EDGE);
        }
    }

    private static void sortCell(SpriteBatch b, TradeDeskLayout400.Hot h, String label, boolean on) {
        if (h == null) return;
        if (down(h)) rect(b, h.x, h.y, h.w, h.h, BTN_DOWN);
        text(b, label, h.x, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w, on ? GOLD : DIM, true);
        if (on) rect(b, h.x + 2, h.y + h.h - Math.max(2, h.h / 16), h.w - 4, Math.max(2, h.h / 16), GOLD);
    }

    private static void drawCard(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Snap snap, int tab) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        frame(b, l.cardX, l.cardY, l.cardW, l.cardH, EDGE, ROW);
        int cx = l.cardX + l.dp8;
        int cw = l.cardW - l.dp8 * 2;
        int ty = l.statsY;
        TradePanels399s.Figures f = snap.figures[tab];
        String title = "本国概况 · " + CampaignTrade.NAMES[tab] + (f == null ? "" : " · " + accountPeriod(f));
        text(b, title, cx, ty, cw, GOLD, false);
        int line = th + pad;
        if (f == null) {
            text(b, "本国账目待核对", cx, ty + line, cw, DIM, false);
        } else {
            String[] names = figureNames(f);
            String[] values = figureValues(f, false);
            int gap = l.dp8;
            int cellW = (cw - gap) / 2;
            for (int i = 0; i < names.length - 1; i++) {
                int x = cx + (i % 2) * (cellW + gap);
                int y = ty + line + (i / 2) * line;
                int labelW = Math.min(cellW * 3 / 5, CFG.frontTextWidth(names[i]));
                text(b, names[i], x, y, labelW, DIM, false);
                right(b, values[i], x + cellW, y, cellW - labelW - pad, TEXT);
            }
            String workers = values[values.length - 1];
            if (CFG.frontTextWidth(workers) > cw) workers = workersText(f, true);
            text(b, workers, cx, ty + line + (names.length / 2) * line, cw, DIM, false);
        }
        drawBudget(b, l, snap, cx, cw, true);
        drawAuto(b, l, snap, tab);
    }

    private static int budgetPosition(TradeDeskData400.Snap snap) {
        return TradeDesk400.sliderPos >= 0 ? TradeDesk400.sliderPos : snap.budget < 0 ? snap.budgetMax + 1 : snap.budget;
    }

    private static String budgetText(TradeDeskData400.Snap snap) {
        int pos = budgetPosition(snap);
        return pos > snap.budgetMax ? "不限" : pos + " 座民工";
    }

    private static void drawBudget(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Snap snap,
                                   int cx, int cw, boolean label) {
        int pos = budgetPosition(snap);
        boolean unlimited = pos > snap.budgetMax;
        if (label) text(b, "自动进口预算 · " + budgetText(snap), cx, l.budgetLabelY, cw, TEXT, false);
        sign(b, hot(l, TradeDeskLayout400.HOT_BUDGET_MINUS, 0), false, true);
        sign(b, hot(l, TradeDeskLayout400.HOT_BUDGET_PLUS, 0), true, true);
        int trackH = Math.max(4, l.sliderH / 8);
        int ty2 = l.sliderY + (l.sliderH - trackH) / 2;
        rect(b, l.sliderX, ty2, l.sliderW, trackH, TRACK);
        int steps = snap.budgetMax + 1;
        int kx = l.sliderCenter(pos, steps);
        if (!unlimited) rect(b, l.sliderX, ty2, kx - l.sliderX, trackH, GOLD);
        int kw = l.sliderKnobW();
        int kh = l.sliderH * 3 / 4;
        int knobX = kx - kw / 2;
        frame(b, knobX, l.sliderY + (l.sliderH - kh) / 2, kw, kh, unlimited ? GOLD : EDGE, unlimited ? BTN_ON : BTN);
    }

    private static void drawAuto(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Snap snap, int tab) {
        String auto = snap.paused ? (l.compact ? "恢复进口" : "进口已暂停 · 恢复")
                : snap.auto ? (l.compact ? "自动：开" : "自动贸易：开") : (l.compact ? "自动：关" : "自动贸易：关");
        button(b, hot(l, TradeDeskLayout400.HOT_AUTO, 0), auto, true, snap.auto && !snap.paused);
        boolean res = snap.auto && !snap.paused;
        button(b, hot(l, TradeDeskLayout400.HOT_AUTO_RESOURCE, 0),
                res ? "本项：" + (snap.autoResource[tab] ? "自动" : "手动") : "本项：—", res,
                res && snap.autoResource[tab]);
    }

    private static void drawLaws(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Snap snap) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        int w = l.x1 - l.x0;
        text(b, snap.lawHead, l.x0, l.lawInfoY, w, GOLD, false);
        text(b, snap.lawNote, l.x0, l.lawInfoY + th + pad, w, DIM, false);
        for (TradeDeskData400.Law law : snap.laws) drawLawCard(b, l, law);
    }

    private static void drawLawCard(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400.Law law) {
        int pad = Math.max(2, CFG.PADDING);
        int line = CFG.TEXT_HEIGHT + pad;
        TradeDeskLayout400.Hot h = hot(l, TradeDeskLayout400.HOT_LAW, law.id);
        if (h == null) return;
        boolean open = law.current || law.reason == null;
        boolean confirm = TradeDesk400.confirmLaw == law.id && TradeDesk400.confirmLive();
        Color fill = confirm ? BTN_ON : down(h) && open ? BTN_DOWN : law.current ? HEAD : open ? ROW : ROW_OFF;
        frame(b, h.x, h.y, h.w, h.h, law.current || confirm ? GOLD : open ? EDGE : TRACK, fill);
        int x = h.x + l.dp8;
        int tw = h.w - l.dp8 * 2;
        int y = h.y + l.dp8;
        String[] lines = {
            law.name,
            "法定出口 " + law.share,
            "军工船坞建设 " + law.factory,
            "科研 " + law.research,
            "条件：" + law.condition,
            law.current ? "当前实行" : law.reason != null ? law.reason
                    : confirm ? "再点一次颁布 · 150 政治点" : "点按颁布 · 150 政治点"
        };
        Color[] colors = {
            law.current || confirm ? GOLD : TEXT, TEXT, TEXT, TEXT, DIM,
            law.current || confirm ? GOLD : law.reason != null ? LOW : GOOD
        };
        int fit = Math.max(1, (h.h - l.dp8 * 2 + pad) / line);
        for (int i = 0; i < lines.length && i < fit; i++) {
            // 状态行优先：空间不够时把它挪到最后一格
            int k = i > 0 && i == fit - 1 && fit < lines.length ? lines.length - 1 : i;
            text(b, lines[k], x, y + i * line, tw, colors[k], false);
        }
    }

    /** 按实际字宽把文字折成若干行；先按换行符分段，单个字比行宽还宽时也至少占一格。 */
    static List<String> wrap(String s, int width) {
        List<String> out = new ArrayList<String>();
        if (s == null) return out;
        for (String para : s.split("\n")) {
            int start = 0;
            while (start < para.length()) {
                int end = start;
                while (end < para.length() && CFG.frontTextWidth(para.substring(start, end + 1)) <= width) end++;
                if (end == start) end = start + 1;
                out.add(para.substring(start, end));
                start = end;
            }
        }
        return out;
    }

    private static void drawFooter(SpriteBatch b, TradeDeskLayout400.Layout l) {
        button(b, hot(l, TradeDeskLayout400.HOT_FOOT, 0), "更多", true, false);
        String n = TradeDesk400.status();
        String s = n != null ? n : "每批 8 单位为上限（直属附庸 1 座民工=40）；实际到货受民工、船位、损耗限制";
        Color c = n != null ? GOLD : DIM;
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        int w = l.noticeW - l.dp8;
        if (w <= 0) return;
        BitmapFont font = CFG.fontMain;
        if (!s.equals(footerText) || w != footerWidth || th != footerTextHeight || font != footerFont) {
            footerText = s;
            footerWidth = w;
            footerTextHeight = th;
            footerFont = font;
            footerLines = wrap(s, w);
        }
        List<String> lines = footerLines;
        int shown = Math.min(Math.min(TradeDeskLayout400.NOTICE_LINES, lines.size()), (l.noticeH + pad) / (th + pad));
        int total = shown * th + (shown - 1) * pad;
        int y = l.noticeY + Math.max(0, (l.noticeH - total) / 2);
        for (int i = 0; i < shown; i++) {
            String line = lines.get(i);
            if (i == shown - 1) {
                // 超出两行的部分并入最后一行，由 UiLayout 压缩或截断
                StringBuilder rest = new StringBuilder(line);
                for (int k = i + 1; k < lines.size(); k++) rest.append(lines.get(k));
                line = rest.toString();
            }
            text(b, line, l.noticeX + l.dp8, y + i * (th + pad), w, c, false);
        }
    }
}
