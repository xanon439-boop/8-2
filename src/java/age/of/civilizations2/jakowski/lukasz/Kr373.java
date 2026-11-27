package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v373：选国界面按 KR（钢铁雄心4）重排，原版新游戏界面的顶栏、随机文明、剧本箭头、地图模式、
 * 玩家列表、原版国家资料一律隐藏，也不再提供“经典界面”。
 *
 *  ┌‹ 剧本┐            [ 剧本标题 · 日期 ]                 [游戏规则]
 *  │国旗 国名  头像 │
 *  │概况|政党|军事|介绍│                地图（可拖动、缩放、点国家选择）
 *  │   内容          │
 *  │                 │  其他国家：小旗一排
 *  │ [ 开始游戏 ]    │  主要国家：大旗一排
 *  └─────────────────┘
 *
 * 数据、选国、开局流程沿用 Pick368（含 GPT 的 KR 人口、十党政党、国旗边框）；这里只负责画面和按钮。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Kr373 {
    private Kr373() {}

    static final int A_TAB = 30, A_PAGE = 31, A_MENU = 32, A_NONE = 33;
    static int tab;
    static int descPage;
    private static int descCiv = -1;
    private static int minorsFor = -9;
    private static final List<Integer> minors = new ArrayList<Integer>();
    static final String[] TABS = {"概况", "政党", "军事", "介绍"};
    static final String[] ECON = {"民用经济", "部分动员", "战时动员", "总动员"};
    static final String[] CONS = {"非军事化国家", "志愿兵役制", "有限征兵", "广泛征兵", "按需求服役", "所有成年人服役", "榨干人力"};
    static final String[] TRADE = {"出口导向", "自由贸易", "有限出口", "封闭经济"};
    static final String[] SHIPS = {"驱逐舰", "巡洋舰", "战列舰", "潜艇"};

    static final Color PANEL = new Color(0.09f, 0.09f, 0.08f, 0.94f);
    static final Color HEAD = new Color(0.16f, 0.14f, 0.10f, 0.96f);
    static final Color TABON = new Color(0.42f, 0.34f, 0.16f, 1f);
    static final Color LINE = new Color(0.55f, 0.46f, 0.28f, 1f);

    // ------------------------------------------------------------------ 入口（AoCGame.render）

    static void draw(SpriteBatch b) {
        if (!Pick368.active()) {
            Pick368.draw(b); // 让 Pick368 复位自己的状态
            return;
        }
        if (!Pick368.inside) {
            Pick368.inside = true;
            Pick368.bookmark = true;
            Pick368.scenarioLoaded = -2;
            tab = 0;
        }
        Pick368.classic = false;
        try {
            Pick368.load();
            Pick368.hits.clear();
            boolean options = false;
            try {
                options = CFG.menuManager.getVisible_CreateNewGame_Options();
            } catch (RuntimeException ex) {
                options = false;
            }
            hideOriginal();
            if (options) {
                Pick368.drawOptionsClose(b);
            } else if (Pick368.bookmark) {
                Pick368.drawBookmark(b);
                drawMenuBack(b);
            } else {
                drawScreen(b);
            }
        } catch (RuntimeException ex) {
            // 不影响地图
        }
        b.setColor(Color.WHITE);
    }

    /** 原版新游戏界面的菜单全部隐藏（游戏规则窗口除外）。 */
    private static void hideOriginal() {
        try {
            MenuManager mm = CFG.menuManager;
            List view = (List) mm.menus.get(mm.CREATE_NEW_GAME);
            int[] ids = {mm.CREATE_NEW_GAME_TOP, mm.CREATE_NEW_GAME_TOP_VIEWS, mm.CREATE_NEW_GAME_MAPMODES,
                mm.CREATE_NEW_GAME_CIV_INFO_SHOW_MENU, mm.CREATE_NEW_GAME_CIV_INFO_PLAYERS, mm.CREATE_NEW_GAME_CIV_INFO,
                mm.CREATE_NEW_GAME_CIV_INFO_STATS, mm.CREATE_NEW_GAME_CIV_INFO_DIPLOMACY};
            for (int id : ids) {
                if (id < 0 || id >= view.size()) continue;
                SliderMenu m = (SliderMenu) view.get(id);
                if (m != null && m.getVisible()) m.setVisible(false);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    // ------------------------------------------------------------------ 主界面

    private static int p() {
        return Pick368.pad();
    }

    private static void drawScreen(SpriteBatch b) {
        int W = CFG.GAME_WIDTH, H = CFG.GAME_HEIGHT, p = p(), bh = CFG.BUTTON_HEIGHT;
        int L = Math.max(0, AoCGame.LEFT), R = Math.max(0, AoCGame.RIGHT);
        int sbh = Math.max(CFG.TEXT_HEIGHT + p * 2, bh * 3 / 4);
        int sel = CFG.getActiveCivInfo();
        try {
            if (sel > 0 && CFG.game.getCiv(sel).getNumOfProvinces() <= 0) sel = -1;
        } catch (RuntimeException ex) {
            sel = -1;
        }

        // 顶部：返回、剧本标题、游戏规则
        int topY = p * 2;
        String back = "‹ 剧本";
        int backW = Math.max(CFG.frontTextWidth(back) + p * 6, bh * 2);
        Pick368.button(b, back, L + p * 2, topY, backW, sbh, Pick368.BTN, 8, 0);
        String rules = "游戏规则";
        int rulesW = Math.max(CFG.frontTextWidth(rules) + p * 6, bh * 2);
        Pick368.button(b, rules, W - R - p * 2 - rulesW, topY, rulesW, sbh, Pick368.BTN, 5, 0);
        String title = Pick368.str(Pick368.cfg, "title", Pick368.scenarioName());
        String date = Pick368.str(Pick368.cfg, "date", "");
        String head = date.isEmpty() ? title : title + " · " + date;
        int tw = Math.min(W / 2, CFG.frontTextWidth(head) + p * 12);
        int tx = (W - tw) / 2;
        Pick368.frame(b, tx, topY, tw, sbh, HEAD);
        Pick368.text(b, head, tx + p, topY + (sbh - CFG.TEXT_HEIGHT) / 2, tw - p * 2, CFG.TEXT_HEIGHT, Pick368.GOLD, true);
        Pick368.hits.add(new int[] {tx, topY, tw, sbh, 9, 0});

        // 左侧国家面板
        int px = L + p * 2, py = topY + sbh + p * 2;
        int pw = Math.min(W * 34 / 100, bh * 9);
        int ph = H - py - p * 2;
        Pick368.frame(b, px, py, pw, ph, PANEL);
        Pick368.hits.add(new int[] {px, py, pw, ph, 9, 0});
        int x = px + p * 2, w = pw - p * 4, y = py + p * 2;
        int startH = Math.max(bh, sbh + p * 2);
        int startY = py + ph - p * 2 - startH;
        if (sel <= 0) {
            Pick368.text(b, "选择一个国家", x, y, w, CFG.TEXT_HEIGHT, Pick368.GOLD, false);
            y += Pick368.lineH() * 2;
            Pick368.lines(b, "点下方的主要国家或其他国家，也可以直接在地图上点任意国家的领土。地图可以拖动和缩放。", x, y, w, 8, Pick368.SUB);
            Pick368.frame(b, x, startY, w, startH, Pick368.BTN);
            Pick368.text(b, "开始游戏", x, startY + (startH - CFG.TEXT_HEIGHT) / 2, w, CFG.TEXT_HEIGHT, Pick368.SUB, true);
        } else {
            Pick368.cache(sel);
            Civilization c = CFG.game.getCiv(sel);
            y = drawHeader(b, c, x, y, w);
            // 标签页
            int tabW = w / TABS.length;
            for (int i = 0; i < TABS.length; i++) {
                int bx = x + i * tabW, bw = i == TABS.length - 1 ? w - tabW * i : tabW - p / 2;
                Pick368.frame(b, bx, y, bw, sbh, i == tab ? TABON : Pick368.BTN);
                Pick368.text(b, TABS[i], bx, y + (sbh - CFG.TEXT_HEIGHT) / 2, bw, CFG.TEXT_HEIGHT, i == tab ? Pick368.GOLD : Pick368.TEXT, true);
                Pick368.hits.add(new int[] {bx, y, bw, sbh, A_TAB, i});
            }
            y += sbh + p * 2;
            int bottom = startY - p * 2;
            if (tab == 0) drawOverview(b, c, x, y, w, bottom);
            else if (tab == 1) drawPolitics(b, c, x, y, w, bottom);
            else if (tab == 2) drawMilitary(b, c, x, y, w, bottom);
            else drawDesc(b, sel, x, y, w, bottom);
            Pick368.button(b, "开始游戏", x, startY, w, startH, Pick368.GO, 4, 0);
        }

        // 底部：其他国家（小旗）+ 主要国家（大旗）
        int bx0 = px + pw + p * 3, bw0 = W - R - p * 2 - bx0;
        if (bw0 > bh * 3) drawNations(b, sel, bx0, bw0, H - p * 2);
    }

    private static int drawHeader(SpriteBatch b, Civilization c, int x, int y, int w) {
        int p = p(), lh = Pick368.lineH();
        int fh = CFG.BUTTON_HEIGHT * 5 / 4, fw = fh * 3 / 2;
        try {
            if (c.getFlag_IsNull()) c.loadFlag();
            Image f = c.getFlag();
            if (f != null) {
                Pick368.rect(b, x - 1, y - 1, fw + 2, fh + 2, LINE);
                b.setColor(Color.WHITE);
                f.draw(b, x, y, fw, fh);
                Pick368.flagFrame372(f, b, x, y, fw, fh);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        int portrait = 0, ph = fh + lh;
        try {
            Image l = CFG.activeCivLeader;
            if (l != null) {
                int lw = ph * 3 / 4;
                Pick368.rect(b, x + w - lw - 1, y - 1, lw + 2, ph + 2, LINE);
                b.setColor(Color.WHITE);
                l.draw(b, x + w - lw, y, lw, ph);
                portrait = lw + p;
            }
        } catch (RuntimeException ex) {
            portrait = 0;
        }
        int hx = x + fw + p * 2, hw = w - fw - p * 2 - portrait;
        Pick368.text(b, c.getCivName(), hx, y, hw, CFG.TEXT_HEIGHT, Pick368.GOLD, false);
        String leader = Pick368.str(Pick368.cacheInfo, "leader", Pick368.leaderName(c));
        if (leader != null && !leader.isEmpty())
            Pick368.text(b, leader, hx, y + lh, hw, CFG.TEXT_HEIGHT, Pick368.TEXT, false);
        String ideo = "";
        try {
            ideo = CFG.ideologiesManager.getIdeology(c.getIdeologyID()).getName();
        } catch (RuntimeException ex) {
            ideo = "";
        }
        String tag = Pick368.tier(c) + (ideo.isEmpty() ? "" : " · " + ideo);
        Pick368.text(b, tag, hx, y + lh * 2, hw, CFG.TEXT_HEIGHT, Pick368.EDGE, false);
        y += Math.max(ph, lh * 3) + p * 2;
        Pick368.rect(b, x, y, w, 1, LINE);
        return y + p * 2;
    }

    private static ScenarioSetup$Data setup(Civilization c) {
        try {
            return c.civGameData == null ? null : c.civGameData.scenarioInitialSetup;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static int section(SpriteBatch b, String s, int x, int y, int w) {
        int lh = Pick368.lineH();
        Pick368.text(b, s, x, y + (lh - CFG.TEXT_HEIGHT) / 2, w, CFG.TEXT_HEIGHT, Pick368.GOLD, false);
        return y + lh;
    }

    private static int row(SpriteBatch b, String s, int x, int y, int w, int bottom, Color c) {
        int lh = Pick368.lineH();
        if (y + lh > bottom) return y;
        Pick368.text(b, s, x, y + (lh - CFG.TEXT_HEIGHT) / 2, w, CFG.TEXT_HEIGHT, c, false);
        return y + lh;
    }

    private static void drawOverview(SpriteBatch b, Civilization c, int x, int y, int w, int bottom) {
        int p = p();
        String[] rows = Pick368.cacheRows;
        if (rows != null) for (String r : rows) y = row(b, r, x, y, w, bottom, Pick368.TEXT);
        ScenarioSetup$Data d = setup(c);
        String stab = "—", war = "—";
        try {
            if (d != null && d.initialStability370 != null) stab = Math.round(d.initialStability370 * (d.initialStability370 <= 1f ? 100f : 1f)) + "%";
        } catch (RuntimeException ex) {
            stab = "—";
        }
        try {
            war = Math.round(WarSupportRules.base(c)) + "%";
        } catch (RuntimeException ex) {
            war = "—";
        }
        y = row(b, "稳定度 " + stab + " · 战争支持度 " + war, x, y, w, bottom, Pick368.TEXT);
        y += p;
        if (y + Pick368.lineH() * 2 > bottom) return;
        y = section(b, "民族精神", x, y, w);
        List<String> sp = spiritNames(c, d);
        if (sp.isEmpty()) y = row(b, "无", x + p * 2, y, w - p * 2, bottom, Pick368.SUB);
        for (String s : sp) {
            if (y + Pick368.lineH() > bottom) return;
            y = row(b, "· " + s, x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
        }
        String fo = Pick368.cacheFocus;
        if (fo != null && !fo.isEmpty() && y + Pick368.lineH() * 2 <= bottom) {
            y += p;
            y = section(b, "开局国策", x, y, w);
            Pick368.lines(b, fo, x + p * 2, y, w - p * 2, Math.max(1, (bottom - y) / Pick368.lineH()), Pick368.TEXT);
        }
    }

    private static List<String> spiritNames(Civilization c, ScenarioSetup$Data d) {
        List<String> out = new ArrayList<String>();
        try {
            if (d != null && d.spirits != null)
                for (Object o : d.spirits) {
                    if (!(o instanceof Event_Outcome_AddNationalSpirit)) continue;
                    String n = ((Event_Outcome_AddNationalSpirit) o).sName;
                    if (n != null && !n.trim().isEmpty() && !out.contains(n.trim())) out.add(n.trim());
                }
        } catch (RuntimeException ex) {
            // 忽略
        }
        if (out.isEmpty()) {
            String s = Pick368.cacheSpirits;
            if (s != null && !s.isEmpty()) for (String n : s.split("、")) if (!n.isEmpty()) out.add(n);
        }
        return out;
    }

    private static void drawPolitics(SpriteBatch b, Civilization c, int x, int y, int w, int bottom) {
        int p = p();
        int ruling = Pick368.rulingRow;
        if (ruling >= 0 && ruling < Pick368.partyRows.size())
            y = row(b, "执政：" + Pick368.partyRows.get(ruling).toString().replace("（执政）", ""), x, y, w, bottom, Pick368.GOLD);
        y += p;
        y = Pick368.drawParties(b, c, x, y, w, bottom);
        // 饼图旁的图例只放得下几行，这里补全所有政党
        int n = Pick368.partyRows.size();
        if (n > 0 && y + Pick368.lineH() * 2 <= bottom) {
            y += p;
            y = section(b, "全部政党", x, y, w);
            for (int i = 0; i < n; i++) {
                if (y + Pick368.lineH() > bottom) break;
                int lh = Pick368.lineH();
                Color col = (Color) Pick368.partyColors.get(i);
                Pick368.rect(b, x + p * 2, y + (lh - p * 2) / 2, p * 2, p * 2, col);
                y = row(b, Pick368.partyRows.get(i).toString(), x + p * 5, y, w - p * 5, bottom, i == ruling ? Pick368.GOLD : Pick368.TEXT);
            }
        }
    }

    private static void drawMilitary(SpriteBatch b, Civilization c, int x, int y, int w, int bottom) {
        int p = p();
        ScenarioSetup$Data d = setup(c);
        IndustryRules$Country ind = d == null ? null : d.industry;
        y = section(b, "法案", x, y, w);
        if (ind != null && ind.scenarioLaws) {
            y = row(b, "经济：" + ECON[clamp(ind.initialEconomy, ECON.length)], x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
            y = row(b, "征兵：" + CONS[clamp(ind.initialConscription, CONS.length)], x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
            y = row(b, "贸易：" + TRADE[clamp(ind.tradeLaw341, TRADE.length)], x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
        } else {
            y = row(b, "按游戏默认", x + p * 2, y, w - p * 2, bottom, Pick368.SUB);
        }
        y += p;
        if (y + Pick368.lineH() * 2 > bottom) return;
        y = section(b, "陆军", x, y, w);
        List divs = null;
        try {
            DivisionModel$State st = c.civGameData != null && c.civGameData.divisionState != null ? c.civGameData.divisionState : (d == null ? null : d.divisions);
            if (st != null) divs = st.divisions;
        } catch (RuntimeException ex) {
            divs = null;
        }
        if (divs == null || divs.isEmpty()) {
            y = row(b, "没有现役师", x + p * 2, y, w - p * 2, bottom, Pick368.SUB);
        } else {
            long men = 0;
            Map<String, Integer> kinds = new LinkedHashMap<String, Integer>();
            for (Object o : divs) {
                try {
                    DivisionModel$Division dv = (DivisionModel$Division) o;
                    men += Math.max(0, dv.men);
                    String n = dv.template == null || dv.template.name == null ? "其他" : dv.template.name;
                    Integer k = kinds.get(n);
                    kinds.put(n, k == null ? 1 : k + 1);
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
            y = row(b, divs.size() + " 个师 · 兵力 " + big(men), x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
            List<Map.Entry<String, Integer>> es = new ArrayList<Map.Entry<String, Integer>>(kinds.entrySet());
            Collections.sort(es, new Comparator<Map.Entry<String, Integer>>() {
                public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b2) {
                    return b2.getValue() - a.getValue();
                }
            });
            for (int i = 0; i < es.size() && i < 4; i++)
                y = row(b, "· " + es.get(i).getKey() + " · " + es.get(i).getValue() + " 个", x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
        }
        y += p;
        if (y + Pick368.lineH() * 2 > bottom) return;
        y = section(b, "海军", x, y, w);
        NavalRules$SavedState nv = ind == null ? null : ind.persistedNaval;
        int[] r = nv == null ? null : nv.reserve;
        int dock = nv == null ? 0 : nv.dockyards;
        int total = 0;
        if (r != null) for (int v : r) total += Math.max(0, v);
        if (total == 0 && dock == 0) {
            y = row(b, "没有海军", x + p * 2, y, w - p * 2, bottom, Pick368.SUB);
        } else {
            y = row(b, "船坞 " + dock + " · 舰艇 " + total + " 艘", x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; r != null && i < r.length && i < SHIPS.length; i++) {
                if (r[i] <= 0) continue;
                if (sb.length() > 0) sb.append(" · ");
                sb.append(SHIPS[i]).append(' ').append(r[i]);
            }
            if (sb.length() > 0) y = row(b, sb.toString(), x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
        }
        try {
            Research$State rs = d == null ? null : d.researchStart;
            if (rs != null && y + Pick368.lineH() * 2 <= bottom) {
                y += p;
                y = section(b, "科研", x, y, w);
                row(b, "科研槽 " + rs.slots + " · 已掌握 " + (rs.done == null ? 0 : rs.done.size()) + " 项", x + p * 2, y, w - p * 2, bottom, Pick368.TEXT);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    private static int clamp(int v, int n) {
        return Math.max(0, Math.min(n - 1, v));
    }

    private static String big(long n) {
        if (n >= 1000000) return Math.round(n / 100000.0) / 10.0 + "M";
        if (n >= 1000) return Math.round(n / 1000.0) + "K";
        return String.valueOf(n);
    }

    private static void drawDesc(SpriteBatch b, int civ, int x, int y, int w, int bottom) {
        int p = p(), lh = Pick368.lineH(), sbh = Math.max(CFG.TEXT_HEIGHT + p * 2, CFG.BUTTON_HEIGHT * 3 / 4);
        if (descCiv != civ) {
            descCiv = civ;
            descPage = 0;
        }
        String desc = Pick368.str(Pick368.cacheInfo, "desc", null);
        boolean none = desc == null || desc.trim().isEmpty();
        if (none) desc = "这个国家还没有介绍。可以在剧本文件夹的 BOOKMARK 文件里按国名或标签填写 desc。";
        List<String> ls = Pick368.wrapAll(desc, w);
        int per = Math.max(1, (bottom - y) / lh);
        int pages = (ls.size() + per - 1) / per;
        if (pages > 1) {
            per = Math.max(1, (bottom - y - sbh - p) / lh);
            pages = (ls.size() + per - 1) / per;
        }
        descPage = Math.max(0, Math.min(descPage, pages - 1));
        for (int i = descPage * per; i < ls.size() && i < (descPage + 1) * per; i++) {
            Pick368.text(b, ls.get(i), x, y + (lh - CFG.TEXT_HEIGHT) / 2, w, CFG.TEXT_HEIGHT, none ? Pick368.SUB : Pick368.TEXT, false);
            y += lh;
        }
        if (pages > 1) {
            int by = bottom - sbh, bw = (w - p * 2) / 3;
            Pick368.button(b, "‹ 上一页", x, by, bw, sbh, Pick368.BTN, A_PAGE, -1);
            Pick368.text(b, (descPage + 1) + " / " + pages, x + bw + p, by + (sbh - CFG.TEXT_HEIGHT) / 2, bw, CFG.TEXT_HEIGHT, Pick368.SUB, true);
            Pick368.button(b, "下一页 ›", x + (bw + p) * 2, by, w - (bw + p) * 2, sbh, Pick368.BTN, A_PAGE, 1);
        }
    }

    // ------------------------------------------------------------------ 底部国家栏

    private static void buildMinors() {
        if (minorsFor == Pick368.scenarioLoaded) return;
        minorsFor = Pick368.scenarioLoaded;
        minors.clear();
        final Game g = CFG.game;
        List<Integer> chosen = new ArrayList<Integer>();
        try {
            if (Pick368.cfg != null && Pick368.cfg.get("minors") != null)
                for (JsonValue v = Pick368.cfg.get("minors").child; v != null; v = v.next) {
                    int id = Pick368.find(v.asString());
                    if (id > 0 && !chosen.contains(id) && !Pick368.featured.contains(id)) chosen.add(id);
                }
        } catch (RuntimeException ex) {
            // 忽略
        }
        if (chosen.isEmpty()) {
            final Map<Integer, Integer> score = new LinkedHashMap<Integer, Integer>();
            for (int i = 1; i < g.getCivsSize(); i++) {
                try {
                    if (g.getCiv(i).getNumOfProvinces() <= 0 || Pick368.featured.contains(i)) continue;
                    int[] f = Pick368.factories0(i);
                    score.put(i, f[0] + f[1] * 2);
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
            List<Integer> all = new ArrayList<Integer>(score.keySet());
            Collections.sort(all, new Comparator<Integer>() {
                public int compare(Integer a, Integer b2) {
                    return score.get(b2) - score.get(a);
                }
            });
            for (int i = 0; i < all.size() && chosen.size() < 16; i++) chosen.add(all.get(i));
        }
        minors.addAll(chosen);
    }

    private static void drawNations(SpriteBatch b, int sel, int x0, int w0, int bottom) {
        int p = p(), bh = CFG.BUTTON_HEIGHT, nameH = CFG.TEXT_HEIGHT;
        List<Integer> major = Pick368.featured;
        buildMinors();
        int labelW = Math.min(w0 / 6, CFG.frontTextWidth("主要国家") + p * 4);
        // 主要国家
        int flagH = bh, tileH = flagH + nameH + p * 4;
        int majorY = bottom - tileH;
        int areaX = x0 + labelW + p, areaW = w0 - labelW - p;
        int n = major.size();
        int tileW = n == 0 ? 0 : Math.min(flagH * 3 / 2 + p * 4, areaW / Math.max(1, n));
        int barY = majorY - p;
        // 其他国家（小旗）
        int mh = Math.max(CFG.TEXT_HEIGHT + p, bh * 11 / 20), mw = mh * 3 / 2;
        int minorY = majorY - mh - p * 4;
        int top = minorY - p;
        Pick368.rect(b, x0, top, w0, bottom - top, Pick368.BAR);
        Pick368.rect(b, x0, top, w0, 1, LINE);
        Pick368.hits.add(new int[] {x0, top, w0, bottom - top, 9, 0});
        Pick368.text(b, "其他国家", x0 + p, minorY + (mh - CFG.TEXT_HEIGHT) / 2, labelW - p, CFG.TEXT_HEIGHT, Pick368.SUB, false);
        Pick368.text(b, "主要国家", x0 + p, majorY + (tileH - CFG.TEXT_HEIGHT) / 2, labelW - p, CFG.TEXT_HEIGHT, Pick368.GOLD, false);
        int fitMinor = Math.max(0, areaW / (mw + p * 2));
        for (int i = 0; i < minors.size() && i < fitMinor; i++) {
            int civ = minors.get(i);
            int tx = areaX + i * (mw + p * 2);
            drawFlag(b, civ, tx, minorY, mw, mh, civ == sel);
            Pick368.hits.add(new int[] {tx - p, minorY - p, mw + p * 2, mh + p * 2, 3, civ});
        }
        for (int i = 0; i < n; i++) {
            int civ = major.get(i);
            int tx = areaX + i * tileW, tw = tileW - p;
            boolean on = civ == sel;
            Pick368.frame(b, tx, majorY, tw, tileH, on ? Pick368.GO : Pick368.BTN);
            int fw = Math.min(flagH * 3 / 2, tw - p * 2), fh = fw * 2 / 3;
            drawFlag(b, civ, tx + (tw - fw) / 2, majorY + p + (flagH - fh) / 2, fw, fh, on);
            try {
                Pick368.text(b, CFG.game.getCiv(civ).getCivName(), tx + p / 2, majorY + p * 2 + flagH, tw - p, nameH, on ? Pick368.GOLD : Pick368.TEXT, true);
            } catch (RuntimeException ex) {
                // 忽略
            }
            Pick368.hits.add(new int[] {tx, majorY, tw, tileH, 3, civ});
        }
    }

    private static void drawFlag(SpriteBatch b, int civ, int x, int y, int w, int h, boolean on) {
        try {
            Civilization c = CFG.game.getCiv(civ);
            if (c.getFlag_IsNull()) c.loadFlag();
            Image f = c.getFlag();
            if (f == null) return;
            Pick368.rect(b, x - 2, y - 2, w + 4, h + 4, on ? Pick368.GOLD : LINE);
            b.setColor(Color.WHITE);
            f.draw(b, x, y, w, h);
            Pick368.flagFrame372(f, b, x, y, w, h);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    /** 主菜单返回（开局卡片左上角）。 */
    private static void drawMenuBack(SpriteBatch b) {
        int p = p(), sbh = Math.max(CFG.TEXT_HEIGHT + p * 2, CFG.BUTTON_HEIGHT * 3 / 4);
        String s = "‹ 主菜单";
        int w = Math.max(CFG.frontTextWidth(s) + p * 6, CFG.BUTTON_HEIGHT * 2);
        Pick368.button(b, s, Math.max(0, AoCGame.LEFT) + p * 2, p * 2, w, sbh, Pick368.BTN, A_MENU, 0);
    }

    // ------------------------------------------------------------------ 按钮（Pick368.act 先问这里）

    static boolean act(int a, int arg) {
        switch (a) {
            case A_TAB:
                tab = clamp(arg, TABS.length);
                return true;
            case A_PAGE:
                descPage = Math.max(0, descPage + arg);
                return true;
            case A_MENU:
                backToMenu();
                return true;
            case A_NONE:
                return true;
            case 6: // 经典界面已取消
                FieldTouch.note("多人热座请先在游戏规则里把玩家数设为 1");
                return true;
            case 3:
                Pick368.select(arg);
                return true;
            default:
                return false;
        }
    }

    private static void backToMenu() {
        try {
            MenuManager mm = CFG.menuManager;
            List view = (List) mm.menus.get(mm.CREATE_NEW_GAME);
            for (Object o : view) {
                if (o instanceof Menu_CreateNewGame) {
                    ((Menu_CreateNewGame) o).onBackPressed();
                    return;
                }
            }
        } catch (RuntimeException ex) {
            FieldTouch.note("返回失败：" + ex.getClass().getSimpleName());
        }
    }
}
