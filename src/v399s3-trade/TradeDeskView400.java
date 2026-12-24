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
    private static final Color SHADE = new Color(0.063f, 0.078f, 0.098f, 0.985f);
    private static final Color HEAD = new Color(0.161f, 0.204f, 0.251f, 0.98f);
    private static final Color CARD = new Color(0.106f, 0.141f, 0.180f, 0.98f);
    private static final Color RECESS = new Color(0.067f, 0.094f, 0.125f, 1.0f);
    private static final Color ROW = new Color(0.137f, 0.180f, 0.224f, 0.98f);
    private static final Color ROW_OFF = new Color(0.102f, 0.133f, 0.169f, 0.98f);
    private static final Color TAB_ON = new Color(0.208f, 0.263f, 0.322f, 1.0f);
    private static final Color BTN = new Color(0.204f, 0.255f, 0.306f, 1.0f);
    private static final Color BTN_DOWN = new Color(0.275f, 0.337f, 0.396f, 1.0f);
    private static final Color BTN_OFF = new Color(0.125f, 0.161f, 0.196f, 1.0f);
    private static final Color BTN_ON = new Color(0.180f, 0.322f, 0.220f, 1.0f);
    private static final Color BTN_SURE = new Color(0.420f, 0.318f, 0.125f, 1.0f);
    private static final Color EDGE = new Color(0.337f, 0.396f, 0.455f, 1.0f);
    private static final Color BRASS = new Color(0.722f, 0.604f, 0.384f, 1.0f);
    private static final Color EMERALD = new Color(0.235f, 0.690f, 0.455f, 1.0f);
    private static final Color GOLD = new Color(0.902f, 0.773f, 0.471f, 1.0f);
    private static final Color TEXT = new Color(0.945f, 0.933f, 0.902f, 1.0f);
    private static final Color DIM = new Color(0.737f, 0.776f, 0.816f, 1.0f);
    private static final Color GOOD = new Color(0.639f, 0.812f, 0.533f, 1.0f);
    private static final Color LOW = new Color(0.961f, 0.541f, 0.506f, 1.0f);
    private static final Color WELL = new Color(14 / 255f, 20 / 255f, 28 / 255f, 1f);
    private static final Color WELL_EDGE = new Color(52 / 255f, 67 / 255f, 84 / 255f, 1f);
    private static final Color ACTIVE_EDGE = new Color(230 / 255f, 197 / 255f, 120 / 255f, 1f);
    private static final Color DEFICIT = new Color(184 / 255f, 59 / 255f, 68 / 255f, 1f);
    private static final Color SURPLUS = new Color(62 / 255f, 142 / 255f, 90 / 255f, 1f);
    private static final Color BALANCED = new Color(74 / 255f, 92 / 255f, 112 / 255f, 1f);
    private static final Color CLOSE = new Color(0.510f, 0.176f, 0.231f, 1.0f);
    private static final Color CLOSE_DOWN = new Color(0.380f, 0.125f, 0.173f, 1.0f);
    private static final Color CLOSE_EDGE = new Color(0.792f, 0.471f, 0.502f, 1.0f);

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

    static void paintRecess(SpriteBatch oSB, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        float saved = oSB.getPackedColor();
        try {
            frame(oSB, x, y, w, h, WELL_EDGE, WELL);
        } finally {
            oSB.setPackedColor(saved);
        }
    }

    static void paintActiveEdge(SpriteBatch oSB, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        float saved = oSB.getPackedColor();
        try {
            rect(oSB, x, y, w, Math.min(ACTIVE_H, h), ACTIVE_EDGE);
        } finally {
            oSB.setPackedColor(saved);
        }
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
        boolean close = h.id == TradeDeskLayout400.HOT_CLOSE;
        boolean pressed = down(h);
        boolean textured = close ? GameUiPolish399s9.drawHoi4CloseButton(b, h.x, h.y, h.w, h.h, pressed)
                : on && enabled ? GameUiPolish399s9.drawHoi4AcceptButton(b, h.x, h.y, h.w, h.h, down(h), true)
                : !on && GameUiPolish399s9.drawHoi4SteelButton(b, h.x, h.y, h.w, h.h, pressed, false, enabled);
        if (!textured) {
            Color fill = close ? (pressed ? CLOSE_DOWN : CLOSE)
                    : !enabled ? BTN_OFF : on ? BTN_ON : pressed ? BTN_DOWN : BTN;
            frame(b, h.x, h.y, h.w, h.h, close ? CLOSE_EDGE : enabled ? EDGE : RECESS, fill);
        }
        if (label != null) {
            text(b, label, h.x + 2, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w - 4, enabled ? TEXT : DIM, true);
        }
    }

    private static void sign(SpriteBatch b, TradeDeskLayout400.Hot h, boolean plus, boolean enabled) {
        if (h == null) return;
        Color fill = !enabled ? BTN_OFF : down(h) ? BTN_DOWN : BTN;
        frame(b, h.x, h.y, h.w, h.h, enabled ? EDGE : RECESS, fill);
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
        float saved = b.getPackedColor();
        try {
            TradeDeskLayout400.Layout l = TradeDesk400.layout();
            TradeDeskData400$Snap snap = TradeDesk400.snap;
            if (snap == null) return;
            int tab = TradeDesk400.tab;
            // 整屏底板：盖住地图和所有底层按钮
            rect(b, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, SHADE);
            if (l.compact) {
                drawCompact(b, l, snap, tab);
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
        } finally {
            b.setPackedColor(saved);
        }
    }

    private static final String[] COMPACT_PAGES = {"卖家", "自动", "预算", "概况", "报价"};
    private static final String[][] COMPACT_TITLES = new String[Res322.N][COMPACT_PAGES.length];
    private static final int ACTIVE_H = 2;
    private static final int BAR_H = 3;

    private static void paintGauge(SpriteBatch b, TradeDeskLayout400.Hot h, boolean active, int net) {
        paintRecess(b, h.x, h.y, h.w, h.h);
        if (active) paintActiveEdge(b, h.x, h.y, h.w, h.h);
        int barH = Math.min(BAR_H, h.h - (active ? ACTIVE_H : 0));
        if (barH > 0) rect(b, h.x, h.y + h.h - barH, h.w, barH,
                net < 0 ? DEFICIT : net > 0 ? SURPLUS : BALANCED);
    }

    private static void drawCompact(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Snap snap, int tab) {
        int subpage = TradeDesk400.subpage;
        int tabs = TradeDeskLayout400.TABS;
        button(b, hot(l, TradeDeskLayout400.HOT_TAB, (tab + tabs - 1) % tabs), "‹", true, false);
        button(b, hot(l, TradeDeskLayout400.HOT_TAB, (tab + 1) % tabs), "›", true, false);
        button(b, hot(l, TradeDeskLayout400.HOT_CLOSE, 0), "关闭", true, false);
        String page;
        if (tab == TradeDeskLayout400.LAW_TAB) {
            page = "贸易法 " + (subpage + 1) + "/" + Law341.TRADE.length;
            drawLawCard(b, l, (TradeDeskData400$Law) snap.laws.get(subpage));
        } else {
            page = COMPACT_TITLES[tab][subpage];
            if (page == null) {
                page = CampaignTrade.NAMES[tab] + " · " + COMPACT_PAGES[subpage] + " ›";
                COMPACT_TITLES[tab][subpage] = page;
            }
            if (subpage == 0 || subpage == 4) drawCompactSellers(b, l, tab, subpage == 0);
            else if (subpage == 1) {
                drawAuto(b, l, snap, tab);
                button(b, hot(l, TradeDeskLayout400.HOT_COMPACT_SORT, 0),
                        TradeDesk400.sortMode == 0 ? "按余量" : "按影响", true, false);
            } else if (subpage == 2) {
                if (l.sliderY - l.bodyY < CFG.TEXT_HEIGHT) {
                    page = CampaignTrade.NAMES[tab] + " · " + budgetText(snap) + " ›";
                }
                drawBudget(b, l, snap, l.x0, l.x1 - l.x0, l.sliderY - l.bodyY >= CFG.TEXT_HEIGHT);
            } else {
                drawCompactFigures(b, l, snap.figures[tab]);
            }
        }
        TradeDeskLayout400.Hot current = hot(l, TradeDeskLayout400.HOT_COMPACT_PAGE, 0);
        if (current != null && tab < Res322.N) {
            paintGauge(b, current, true, snap.net[tab]);
            int available = current.h - ACTIVE_H - BAR_H;
            int lineH = Math.min(CFG.TEXT_HEIGHT, available);
            if (lineH > 0 && current.w > 4) {
                UiLayout.text(b, page, current.x + 2, current.y + ACTIVE_H + (available - lineH) / 2,
                        current.w - 4, lineH, GOLD, true);
            }
        } else if (current != null) {
            int inset = Math.max(2, l.dp2);
            frame(b, current.x, current.y, current.w, current.h, GOLD, down(current) ? BTN_DOWN : TAB_ON);
            rect(b, current.x + inset, current.y + inset, current.w - inset * 2,
                    Math.min(inset, current.h - inset - 1), GOLD);
            text(b, page + " ›", current.x + 2, current.y + (current.h - CFG.TEXT_HEIGHT) / 2,
                    current.w - 4, GOLD, true);
        }
        drawFooter(b, l);
    }

    static String arrivalText(TradeDeskData400$Seller s) {
        String head = s.forecast ? "预计到货 " : "实到 ";
        return head + s.arrived;
    }

    static boolean showArrival(TradeDeskData400$Seller s) {
        return s.mine > 0 || s.ordered > 0 || s.arrived > 0;
    }

    private static String bookedText(TradeDeskData400$Seller s) {
        if (s.ordered >= 0) return "当期订 " + s.ordered + "批";
        return s.mine > 0 ? "现订 " + s.mine + "批" : "";
    }

    static String fitOrderLine(TradeDeskData400$Seller s, int width) {
        return Touch399s6b.fitLimit(s, width, fitOrderLineBase(s, width));
    }

    private static String fitOrderLineBase(TradeDeskData400$Seller s, int width) {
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

    static String orderLine(TradeDeskData400$Seller s) {
        String ordered = bookedText(s);
        StringBuilder sb = new StringBuilder(arrivalText(s));
        if (!ordered.isEmpty()) sb.append(" · ").append(ordered);
        sb.append(" · ").append(s.route == 1 ? "陆" : s.route == 2 ? "海" : "无路");
        if (s.unitsPerFactory != TradeDeskData400.LOT_UNITS) sb.append(" · 1民工=").append(s.unitsPerFactory);
        if (s.limit != null) sb.append(" · ").append(s.limit);
        return sb.toString();
    }

    static String compactSellerLine(TradeDeskData400$Seller s, boolean orders) {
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
    private static String workersText(TradePanels399s$Figures f, boolean narrow) {
        boolean subject = false;
        for (Object seller : TradeDesk400.sellers) {
            TradeDeskData400$Seller s = (TradeDeskData400$Seller) seller;
            if (s.mine > 0 && s.unitsPerFactory != TradeDeskData400.LOT_UNITS) subject = true;
        }
        if (subject) return (narrow ? "民工 合计 " : "占用民工 进口合计 ") + f.importFactories
                + (narrow ? " · 出口换 " : " · 出口换 ") + f.exportFactories;
        return narrow ? "民工 本项 " + f.importHere + "/合计 " + f.importFactories + " · 出口换 " + f.exportFactories
                : "占用民工 本项 " + f.importHere + " / 进口合计 " + f.importFactories + " · 出口换 " + f.exportFactories;
    }

    private static final Color PREVIEW_FILL = new Color(0.075f, 0.345f, 0.235f, 0.94f);
    private static final String[] PREVIEW_LABELS = new String[257];
    static {
        for (int i = 0; i < PREVIEW_LABELS.length; i++) PREVIEW_LABELS[i] = String.valueOf(i);
    }
    private static int previewLots = -1;
    private static String previewLabel;

    private static String previewLotsLabel(int preview) {
        if (preview < PREVIEW_LABELS.length) return PREVIEW_LABELS[preview];
        if (preview != previewLots) {
            previewLabel = String.valueOf(preview);
            previewLots = preview;
        }
        return previewLabel;
    }

    private static void drawSellerPreview(SpriteBatch b, TradeDeskLayout400.Layout l, int y, int lots, int preview) {
        int innerW = l.rowW - 4;
        int innerH = l.rowH - 4;
        if (innerW < 2 || innerH < 3) return;
        int denom = Math.max(10, Math.max(lots, preview));
        int width = Math.max(2, (int)((long) innerW * preview / denom));
        rect(b, l.tableX + 2, y + 2, width, innerH, PREVIEW_FILL);
        rect(b, l.tableX + 2, y + 2, width, 1, BRASS);
        rect(b, l.tableX + 2, y + 1 + innerH, width, 1, BRASS);
        rect(b, l.tableX + 2, y + 3, 1, innerH - 2, BRASS);
        rect(b, l.tableX + 1 + width, y + 3, 1, innerH - 2, BRASS);
    }

    private static void drawCompactSellers(SpriteBatch b, TradeDeskLayout400.Layout l, int tab, boolean orders) {
        List<?> rows = TradeDesk400.sellers;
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
            TradeDeskData400$Seller s = (TradeDeskData400$Seller) rows.get(i);
            int y = l.listY + (i - first) * l.rowStep;
            rect(b, l.tableX, y, l.rowW, l.rowH, s.canPlus || s.mine > 0 ? ROW : ROW_OFF);
            int preview = GameUiPolish399s9.tradeSellerDragPreview(s.civ, s.key);
            if (preview >= 0) drawSellerPreview(b, l, y, s.mine, preview);
            boolean twoLines = l.rowH >= th * 2 + pad;
            int nameW = l.nameW;
            if (preview >= 0 && !twoLines) {
                String label = previewLotsLabel(preview);
                int labelW = Math.min(l.nameW, CFG.frontTextWidth(label));
                nameW = Math.max(0, l.nameW - labelW - pad);
                text(b, label, l.nameX + l.nameW - labelW, y + pad, labelW, GOLD, false);
            }
            text(b, s.name, l.nameX, y + pad, nameW, TEXT, false);
            if (twoLines) {
                String second = preview >= 0 ? previewLotsLabel(preview) : Touch399s6b.compactLine(s, orders, l);
                text(b, second, l.nameX, y + th + pad, l.nameW, preview >= 0 ? GOLD :
                        s.canPlus && !(s.limit != null && !s.limitSoft) ? DIM : LOW, false);
            }
            sign(b, hot(l, TradeDeskLayout400.HOT_MINUS, i), false, s.mine > 0);
            sign(b, hot(l, TradeDeskLayout400.HOT_PLUS, i), true, s.canPlus && s.mine < CampaignTrade.MAX_LOTS);
        }
        if (l.thumbH > 0) {
            rect(b, l.sbX, l.sbY, l.sbW, l.sbH, RECESS);
            rect(b, l.sbX, l.thumbY, l.sbW, l.thumbH, EDGE);
        }
    }

    private static void drawCompactFigures(SpriteBatch b, TradeDeskLayout400.Layout l, TradePanels399s$Figures f) {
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

    static String accountPeriod(TradePanels399s$Figures f) {
        return (f.forecast ? "预计第" : "第") + f.turn + "回合";
    }

    static String[] figureNames(TradePanels399s$Figures f) {
        return new String[]{"期初库存", "国产可用", f.forecast ? "预计到货" : "实到", "需求",
                "总产", "法定出口", f.forecast ? "预计出口" : "实际出口", "净额", ""};
    }

    private static String[] figureValues(TradePanels399s$Figures f, boolean narrow) {
        return new String[]{TradePanels399s.number(f.opening), TradePanels399s.number(f.homeExact),
                String.valueOf(f.imports), TradePanels399s.number(f.demandExact), String.valueOf(f.domestic),
                f.reserved < 0 ? "—（旧账）" : String.valueOf(f.reserved), String.valueOf(f.exports),
                String.valueOf(f.net), workersText(f, narrow)};
    }

    private static void drawHeader(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Snap snap, int tab) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        int topY = l.bodyY;
        int topBottom = 0;
        for (TradeDeskLayout400.Hot h : l.hots) {
            if (h.id == TradeDeskLayout400.HOT_TAB || h.id == TradeDeskLayout400.HOT_CLOSE) {
                topY = Math.min(topY, h.y);
                topBottom = Math.max(topBottom, h.y + h.h);
            }
        }
        int topH = Math.min(topBottom, l.bodyY) - topY;
        if (topH > 0 && !GameUiPolish399s9.drawDeskHeaderPlate(b, l.x0, topY, l.x1 - l.x0, topH)) {
            rect(b, l.x0, topY, l.x1 - l.x0, topH, HEAD);
        }
        for (int i = 0; i < TradeDeskLayout400.TABS; i++) {
            TradeDeskLayout400.Hot h = hot(l, TradeDeskLayout400.HOT_TAB, i);
            if (h == null) continue;
            boolean active = i == tab;
            if (i < Res322.N) {
                int net = snap.net[i];
                paintGauge(b, h, active, net);
                int top = active ? ACTIVE_H : 0;
                int available = h.h - top - BAR_H;
                if (available < th) continue;
                boolean twoLines = available >= 2 * th;
                int gap = twoLines ? Math.min(pad, available - 2 * th) : 0;
                int blockH = twoLines ? 2 * th + gap : th;
                int y1 = h.y + top + (available - blockH) / 2;
                String name = CampaignTrade.NAMES[i];
                int icon = Math.min(th, Math.max(1, (h.w - pad * 2) / 2));
                int nameW = Math.min(CFG.frontTextWidth(name), Math.max(0, h.w - pad * 3 - icon));
                int x = h.x + (h.w - icon - pad - nameW) / 2;
                ResourceUi.draw(b, i, x, y1 + (th - icon) / 2, icon);
                text(b, name, x + icon + pad, y1, nameW, active ? GOLD : TEXT, true);
                if (!twoLines) continue;
                int y2 = y1 + th + gap;
                String s = net > 0 ? "+" + net : net < 0 ? "-" + (-net) : "0";
                text(b, snap.result == null ? "-" : s, h.x + pad, y2, h.w - pad * 2, net < 0 ? LOW : GOOD, true);
            } else {
                int y1 = h.y + Math.max(pad, (h.h - th * 2 - pad) / 2);
                int y2 = y1 + th + pad;
                Color fill = down(h) ? BTN_DOWN : active ? TAB_ON : ROW;
                frame(b, h.x, h.y, h.w, h.h, active ? GOLD : EDGE, fill);
                if (active) rect(b, h.x + l.dp2, h.y + l.dp2, h.w - l.dp2 * 2, l.dp2, GOLD);
                text(b, "贸易法", h.x + pad, y1, h.w - pad * 2, active ? GOLD : TEXT, true);
                int cur = Law341.trade(snap.civ);
                text(b, Law341.TRADE[cur], h.x + pad, y2, h.w - pad * 2, TEXT, true);
            }
        }
        button(b, hot(l, TradeDeskLayout400.HOT_CLOSE, 0), "关闭", true, false);
    }

    private static void drawTable(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Snap snap, int tab) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        List<?> rows = TradeDesk400.sellers;
        // 表头：同时是两个排序按钮
        if (!GameUiPolish399s9.drawDeskCardHeaderPlate(b, l.tableX, l.tableY, l.tableW, l.tableHeadH)) {
            rect(b, l.tableX, l.tableY, l.tableW, l.tableHeadH, HEAD);
        }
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
            TradeDeskData400$Seller s = (TradeDeskData400$Seller) rows.get(first + i);
            int ry = l.listY + i * l.rowStep;
            boolean live = s.tradable && s.canPlus;
            frame(b, l.tableX, ry, l.rowW, l.rowH, EDGE, live || s.mine > 0 ? ROW : ROW_OFF);
            int preview = GameUiPolish399s9.tradeSellerDragPreview(s.civ, s.key);
            if (preview >= 0) drawSellerPreview(b, l, ry, s.mine, preview);
            else if (s.mine > 0) rect(b, l.tableX + 1, ry + 1, l.dp2, l.rowH - 2, GOLD);
            Color main = live ? TEXT : DIM;
            int fh = l.flagW * 2 / 3;
            flag(b, s.civ, l.nameX, ry + (l.rowH - fh) / 2, l.flagW, fh);
            int tx = l.nameX + l.flagW + pad * 2;
            int tw = l.nameX + l.nameW - tx;
            int nameY = ry + (l.rowH - two) / 2;
            text(b, s.name, tx, nameY, tw, main, false);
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
            text(b, line2, tx, nameY + th + pad, tw, c2, false);
            int cy = ry + (l.rowH - th) / 2;
            text(b, String.valueOf(s.influence), l.influenceX, cy, l.influenceW,
                    s.influence >= 250 ? GOOD : main, true);
            text(b, String.valueOf(s.offered), l.volumeX, cy, l.volumeW, main, true);
            text(b, preview >= 0 ? previewLotsLabel(preview) : s.mine > 0 ? s.mine + "批" : "0",
                    l.lotsX, cy, l.lotsW, preview >= 0 || s.mine > 0 ? GOLD : DIM, true);
            sign(b, hot(l, TradeDeskLayout400.HOT_MINUS, first + i), false, s.mine > 0);
            sign(b, hot(l, TradeDeskLayout400.HOT_PLUS, first + i), true, s.canPlus && s.mine < CampaignTrade.MAX_LOTS);
        }
        if (l.thumbH > 0) {
            // 滚动条：轨道 + 滑块，12 dp 宽，可拖动
            rect(b, l.sbX, l.sbY, l.sbW, l.sbH, RECESS);
            rect(b, l.sbX, l.thumbY, l.sbW, l.thumbH, EDGE);
        }
    }

    private static void sortCell(SpriteBatch b, TradeDeskLayout400.Hot h, String label, boolean on) {
        if (h == null) return;
        if (down(h)) rect(b, h.x, h.y, h.w, h.h, BTN_DOWN);
        text(b, label, h.x, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w, on ? GOLD : DIM, true);
        if (on) rect(b, h.x + 2, h.y + h.h - Math.max(2, h.h / 16), h.w - 4, Math.max(2, h.h / 16), GOLD);
    }

    private static void drawCard(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Snap snap, int tab) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        frame(b, l.cardX, l.cardY, l.cardW, l.cardH, EDGE, CARD);
        int cx = l.cardX + l.dp8;
        int cw = l.cardW - l.dp8 * 2;
        int gridY = l.statsY + th;
        int bannerY = l.cardY + 1;
        if (!GameUiPolish399s9.drawDeskCardHeaderPlate(b, l.cardX + 1, bannerY, l.cardW - 2, gridY - bannerY)) {
            rect(b, l.cardX + 1, bannerY, l.cardW - 2, gridY - bannerY, HEAD);
            rect(b, l.cardX + 1, gridY - 1, l.cardW - 2, 1, BRASS);
        }
        TradePanels399s$Figures f = snap.figures[tab];
        String title = "本国概况 · " + CampaignTrade.NAMES[tab] + (f == null ? "" : " · " + accountPeriod(f));
        text(b, title, cx, l.statsY - 1, cw, GOLD, false);
        int statsBottom = l.statsY + l.statsH;
        if (f == null) {
            text(b, "本国账目待核对", cx, gridY + pad, cw, DIM, false);
        } else {
            String[] names = figureNames(f);
            String[] values = figureValues(f, false);
            int gap = l.dp8;
            int cellW = (cw - gap) / 2;
            int workerH = th + 2;
            int workerY = statsBottom - workerH;
            // Partition the grid by its row boundaries so rounding leaves no unused height.
            int gridH = workerY - gridY;
            for (int i = 0; i < names.length - 1; i++) {
                int x = cx + (i % 2) * (cellW + gap);
                int row = i / 2;
                int y = gridY + gridH * row / 4;
                int cellH = gridY + gridH * (row + 1) / 4 - y;
                paintRecess(b, x, y, cellW, cellH);
                int innerW = cellW - pad * 2;
                int labelW = Math.min(innerW * 3 / 5, CFG.frontTextWidth(names[i]));
                int textY = y + (cellH - th) / 2;
                text(b, names[i], x + pad, textY, labelW, DIM, false);
                Color valueColor = i == 7 ? (f.net < 0 ? LOW : GOOD) : TEXT;
                right(b, values[i], x + cellW - pad, textY, innerW - labelW - pad, valueColor);
            }
            paintRecess(b, cx, workerY, cw, workerH);
            String workers = values[values.length - 1];
            if (CFG.frontTextWidth(workers) > cw - pad * 2) workers = workersText(f, true);
            text(b, workers, cx + pad, workerY + 1, cw - pad * 2, DIM, false);
        }
        int dividerY = statsBottom + (l.budgetLabelY - statsBottom) / 2;
        rect(b, cx, dividerY, cw, 1, BRASS);
        if (dividerY + 1 < l.budgetLabelY) rect(b, cx, dividerY + 1, cw, 1, WELL);
        drawBudget(b, l, snap, cx, cw, true);
        drawAuto(b, l, snap, tab);
    }

    private static int budgetPosition(TradeDeskData400$Snap snap) {
        return TradeDesk400.sliderPos >= 0 ? TradeDesk400.sliderPos : snap.budget < 0 ? snap.budgetMax + 1 : snap.budget;
    }

    private static String budgetText(TradeDeskData400$Snap snap) {
        int pos = budgetPosition(snap);
        return pos > snap.budgetMax ? "不限" : pos + " 座民工";
    }

    private static void drawBudget(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Snap snap,
                                   int cx, int cw, boolean label) {
        int pos = budgetPosition(snap);
        boolean unlimited = pos > snap.budgetMax;
        if (label) text(b, "自动进口预算 · " + budgetText(snap), cx, l.budgetLabelY, cw, TEXT, false);
        sign(b, hot(l, TradeDeskLayout400.HOT_BUDGET_MINUS, 0), false, true);
        sign(b, hot(l, TradeDeskLayout400.HOT_BUDGET_PLUS, 0), true, true);
        int trackH = Math.max(6, l.sliderH / 6);
        int ty2 = l.sliderY + (l.sliderH - trackH) / 2;
        frame(b, l.sliderX, ty2, l.sliderW, trackH, BRASS, RECESS);
        int steps = snap.budgetMax + 1;
        int kx = l.sliderCenter(pos, steps);
        if (!unlimited) rect(b, l.sliderX + 1, ty2 + 1, kx - l.sliderX - 1, trackH - 2, EMERALD);
        int kw = l.sliderKnobW();
        int kh = l.sliderH * 3 / 4;
        int knobX = kx - kw / 2;
        int knobY = l.sliderY + (l.sliderH - kh) / 2;
        frame(b, knobX, knobY, kw, kh, RECESS, BRASS);
        rect(b, knobX + 1, knobY + 1, kw - 2, 1, GOLD);
        rect(b, knobX + 1, knobY + kh - 2, kw - 2, 1, BTN_SURE);
        rect(b, kx, knobY + kh / 4, 1, kh / 2, BTN_SURE);
    }

    private static void drawAuto(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Snap snap, int tab) {
        String auto = snap.paused ? (l.compact ? "恢复进口" : "进口已暂停 · 恢复")
                : snap.auto ? (l.compact ? "自动：开" : "自动贸易：开") : (l.compact ? "自动：关" : "自动贸易：关");
        button(b, hot(l, TradeDeskLayout400.HOT_AUTO, 0), auto, true, snap.auto && !snap.paused);
        boolean res = snap.auto && !snap.paused;
        button(b, hot(l, TradeDeskLayout400.HOT_AUTO_RESOURCE, 0),
                res ? "本项：" + (snap.autoResource[tab] ? "自动" : "手动") : "本项：—", res,
                res && snap.autoResource[tab]);
    }

    private static void drawLaws(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Snap snap) {
        int th = CFG.TEXT_HEIGHT;
        int pad = Math.max(2, CFG.PADDING);
        int w = l.x1 - l.x0;
        text(b, snap.lawHead, l.x0, l.lawInfoY, w, GOLD, false);
        text(b, snap.lawNote, l.x0, l.lawInfoY + th + pad, w, DIM, false);
        for (Object law : snap.laws) drawLawCard(b, l, (TradeDeskData400$Law) law);
    }

    private static void drawLawCard(SpriteBatch b, TradeDeskLayout400.Layout l, TradeDeskData400$Law law) {
        int pad = Math.max(2, CFG.PADDING);
        int line = CFG.TEXT_HEIGHT + pad;
        TradeDeskLayout400.Hot h = hot(l, TradeDeskLayout400.HOT_LAW, law.id);
        if (h == null) return;
        boolean open = law.current || law.reason == null;
        boolean confirm = TradeDesk400.confirmLaw == law.id && TradeDesk400.confirmLive();
        Color fill = confirm ? BTN_SURE : down(h) && open ? BTN_DOWN : law.current ? HEAD : open ? ROW : ROW_OFF;
        frame(b, h.x, h.y, h.w, h.h, law.current || confirm ? GOLD : open ? EDGE : RECESS, fill);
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
