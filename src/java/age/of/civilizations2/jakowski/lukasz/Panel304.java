package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * v304：国家统计页左侧空白区（原预算面板，金钱退役后只剩空白）改为“工业与军备概览”。
 * 上半部分是当前查看国家的工厂、在建、民工、建厂阶段、陆海军；下半部分是全世界工厂排行与增长，
 * 便于判断各国 AI 工业涨得快慢。数据每回合重算一次，绘制时只读缓存。
 */
final class Panel304 {
    private Panel304() {}

    static final class Row {
        int civ;
        String name;
        int civil;
        int military;
        int baseTotal = -1;
        int baseTurn;
        int rank;
    }

    private static Game game;
    private static int turn = Integer.MIN_VALUE;
    private static int viewed = -1;
    private static final List<String> header = new ArrayList<String>();
    private static final List<Color> headerColor = new ArrayList<Color>();
    private static final List<Row> ranking = new ArrayList<Row>();
    private static long drawnFrame = -1;

    /** v317 起关闭；工业排行改做成统计图表页签（待做）。 */
    static final boolean OVERVIEW = false;

    static boolean target(SliderMenu menu) {
        String n = menu.getClass().getName();
        return n.endsWith(".Menu_InGame_FlagAction_Budget") || n.endsWith(".Menu_InGame_FlagAction_Bot_Left");
    }

    /** SliderMenu.drawMenuElements 结尾调用。 */
    static void draw(SliderMenu menu, SpriteBatch batch, int tx, int ty) {
        try {
            if (menu == null || batch == null || !target(menu)) return;
            Panel307.sync(menu);
            if (!OVERVIEW) return; // v317：这块空间留给更重要的内容，概览不再绘制
            long frame = com.badlogic.gdx.Gdx.graphics == null ? 0 : com.badlogic.gdx.Gdx.graphics.getFrameId();
            if (frame == drawnFrame) return;
            int x0 = menu.getMenuPosX() + tx;
            int y0 = menu.getMenuPosY() + ty;
            int w = menu.getWidth();
            int h = menu.getHeight();
            // 从仍可见的原生元素下方开始
            int top = 0;
            for (int i = 0; i < menu.getMenuElementsSize(); i++) {
                MenuElement e = menu.getMenuElement(i);
                if (e == null || !e.getVisible()) continue;
                // 透明按钮与铺满整块的背景不算内容
                if (e instanceof Button_Transparent || e.getHeight() > h / 2) continue;
                top = Math.max(top, e.getPosY() + e.getHeight());
            }
            int line = Math.max(8, CFG.TEXT_HEIGHT + CFG.PADDING * 2);
            int pad = Math.max(4, CFG.PADDING * 2);
            int free = h - top;
            if (free < line * 4 || w < line * 6) return;
            drawnFrame = frame;
            refresh();
            int x = x0 + pad;
            int y = y0 + top + pad;
            int bottom = y0 + h - pad;
            int maxChars = Math.max(6, (w - pad * 2) / Math.max(1, CFG.TEXT_HEIGHT));
            for (int i = 0; i < header.size() && y + line <= bottom; i++) {
                for (String part : wrap(header.get(i), maxChars)) {
                    if (y + line > bottom) break;
                    CFG.drawText(batch, part, x, y, headerColor.get(i));
                    y += line;
                }
            }
            if (y + line * 2 > bottom || ranking.isEmpty()) return;
            y += line / 2;
            CFG.drawText(batch, "世界工业排行（民工 / 军工 · 自记录起增长）", x, y, title());
            y += line;
            int colName = x;
            int colNum = x + (w - pad * 2) * 55 / 100;
            int colGrowth = x + (w - pad * 2) * 80 / 100;
            for (int i = 0; i < ranking.size() && y + line <= bottom; i++) {
                Row r = ranking.get(i);
                Color c = r.civ == viewed ? title() : text();
                String name = r.rank + ". " + clip(r.name, Math.max(4, (colNum - colName) / Math.max(1, CFG.TEXT_HEIGHT) - 2));
                CFG.drawText(batch, name, colName, y, c);
                CFG.drawText(batch, r.civil + " / " + r.military, colNum, y, c);
                CFG.drawText(batch, growth(r), colGrowth, y, growthColor(r));
                y += line;
            }
        } catch (RuntimeException ex) {
            // 概览失败不影响原菜单
        }
    }

    static Color text() {
        return CFG.COLOR_TEXT_MODIFIER_NEUTRAL != null ? CFG.COLOR_TEXT_MODIFIER_NEUTRAL : Color.WHITE;
    }

    static Color title() {
        return CFG.COLOR_TEXT_NUM_OF_PROVINCES != null ? CFG.COLOR_TEXT_NUM_OF_PROVINCES : Color.GOLD;
    }

    static String growth(Row r) {
        if (r.baseTotal <= 0) return "—";
        int now = r.civil + r.military;
        int pct = (int) Math.round(100.0 * (now - r.baseTotal) / r.baseTotal);
        return (pct >= 0 ? "+" : "") + pct + "%";
    }

    static Color growthColor(Row r) {
        if (r.baseTotal <= 0) return text();
        int now = r.civil + r.military;
        if (now > r.baseTotal && CFG.COLOR_TEXT_MODIFIER_POSITIVE != null) return CFG.COLOR_TEXT_MODIFIER_POSITIVE;
        if (now < r.baseTotal && CFG.COLOR_TEXT_MODIFIER_NEGATIVE != null) return CFG.COLOR_TEXT_MODIFIER_NEGATIVE;
        return text();
    }

    static String clip(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, Math.max(1, n - 1)) + "…";
    }

    /** 按字数折行（中文字宽约等于字高）。 */
    static List<String> wrap(String s, int max) {
        List<String> out = new ArrayList<String>();
        if (s == null) return out;
        for (String para : s.split("\n")) {
            int i = 0;
            while (i < para.length()) {
                int end = Math.min(para.length(), i + max);
                out.add(para.substring(i, end));
                i = end;
            }
            if (para.length() == 0) out.add("");
        }
        return out;
    }

    // ------------------------------------------------------------------ 数据

    private static void refresh() {
        int civ = CFG.getActiveCivInfo();
        int t = Game_Calendar.TURN_ID;
        if (game == CFG.game && turn == t && viewed == civ) return;
        game = CFG.game;
        turn = t;
        viewed = civ;
        header.clear();
        headerColor.clear();
        ranking.clear();
        if (civ <= 0) return;
        Civilization c = CFG.game.getCiv(civ);
        if (c == null) return;
        add("工业与军备概览 · " + c.getCivName(), title());
        int civil = (int) Math.round(IndustryRules.factories(civ, false));
        int mil = (int) Math.round(IndustryRules.factories(civ, true));
        int docks = 0;
        int ships = 0;
        try {
            NavalRules$SavedState ns = NavalRules.state(civ);
            docks = ns.dockyards;
            ships = NavalHome300.reserveCount(ns.reserve);
            List trips = SeaMap.trips(ns);
            java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());
            if (ns.fleets != null) for (Object f : ns.fleets.values()) if (f != null && seen.add(f)) ships += ((NavalRules$Fleet) f).total();
            if (trips != null) for (Object o : trips) {
                SeaMap$Voyage v = (SeaMap$Voyage) o;
                if (v != null && v.fleet != null && seen.add(v.fleet)) ships += v.fleet.total();
            }
        } catch (RuntimeException ex) {
            // 没有海军数据
        }
        int buildCivil = 0;
        int buildMil = 0;
        int freeSlots = 0;
        for (Object o : IndustryRules.controlled(civ)) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            if (s.job != null && s.job.controller == civ) {
                if (s.job.kind == 0) buildCivil++; else if (s.job.kind == 1) buildMil++;
            }
            if (s.job == null) freeSlots += Math.max(0, s.slots - s.factories.size());
        }
        add("民用工厂 " + civil + " · 军用工厂 " + mil + " · 船坞 " + docks, text());
        add("在建 民工 " + buildCivil + " / 军工 " + buildMil + " · 空闲槽位 " + freeSlots
                + " · 闲置民工 " + (int) Math.floor(IndustryRules.freeWorkers(civ)), text());
        String status = IndustrialPlan291.statusFor(civ);
        if (status != null && status.length() > 0) add(status.replace("\n", "；"), text());
        int divisions = 0;
        int inPlans = 0;
        try {
            if (DivisionRuntime.active(civ)) {
                DivisionModel$State st = DivisionRuntime.state(civ);
                java.util.Set<Long> assigned = new java.util.HashSet<Long>();
                if (st.battlePlans != null) for (Object o : st.battlePlans) {
                    BattlePlans$Plan p = (BattlePlans$Plan) o;
                    if (p != null && p.units != null) for (Object u : p.units) assigned.add((Long) u);
                }
                if (st.divisions != null) for (Object o : st.divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d == null || d.men <= 0) continue;
                    divisions++;
                    if (assigned.contains(d.id)) inPlans++;
                }
            }
        } catch (RuntimeException ex) {
            // 没有陆军数据
        }
        add("陆军 " + divisions + " 师（编入战线 " + inPlans + "）· 海军舰船 " + ships + " 艘", text());

        int n = CFG.game.getCivsSize();
        for (int i = 1; i < n; i++) {
            Civilization k = CFG.game.getCiv(i);
            if (k == null || k.getNumOfProvinces() <= 0) continue;
            Row r = new Row();
            r.civ = i;
            r.name = k.getCivName();
            r.civil = (int) Math.round(IndustryRules.factories(i, false));
            r.military = (int) Math.round(IndustryRules.factories(i, true));
            if (r.civil + r.military <= 0) continue;
            try {
                IndustrialPlan291.State ps = IndustryRules.country(i).industrialPlan291;
                if (ps != null) {
                    r.baseTotal = (int) Math.round(ps.baseCivil + ps.baseMilitary);
                    r.baseTurn = ps.startTurn;
                }
            } catch (RuntimeException ex) {
                // 没有规划记录
            }
            ranking.add(r);
        }
        Collections.sort(ranking, new Comparator<Row>() {
            public int compare(Row a, Row b) {
                return (b.civil + b.military) - (a.civil + a.military);
            }
        });
        for (int i = 0; i < ranking.size(); i++) ranking.get(i).rank = i + 1;
        // 前 12 名；当前查看的国家不在其中时补在最后
        boolean has = false;
        for (int i = 0; i < Math.min(12, ranking.size()); i++) if (ranking.get(i).civ == civ) has = true;
        Row self = null;
        if (!has) for (Row r : ranking) if (r.civ == civ) self = r;
        while (ranking.size() > 12) ranking.remove(ranking.size() - 1);
        if (self != null) ranking.add(self);
    }

    private static void add(String s, Color c) {
        header.add(s);
        headerColor.add(c);
    }
}
