package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * v368：钢铁雄心4（KR）式开局选国界面，盖在原版“新游戏”地图上。
 *
 *  第一步 开局卡片：剧本名、日期、背景介绍；“选择国家 ›”进入下一步，“更换剧本”打开原版选项。
 *  第二步 选国家：
 *    - 屏幕下方一排推荐大国（国旗 + 国名），点一下即选中并把地图移过去；
 *    - 地图上点任何国家也能选；
 *    - 右侧信息栏：国旗、领袖头像和名字、难度标签（按工厂数）、政体、首都、领土/人口/排名、
 *      工厂数、政党支持度饼图（执政党标出）、民族精神、开局国策、国家介绍（v368b）；
 *    - 右下“开始游戏”，旁边“游戏规则”（原版选项）和“经典界面”（切回原版选国）。
 *  推荐名单、介绍、领袖等写在剧本文件夹的 <剧本>_BOOKMARK.json，可按国家标签或国名填写，
 *  一项里可用“|”写多个别名（按顺序找第一个存在的）。推荐国家按 KR 的八大国，不自动补位
 *  （"autofill": true 才按领土补满）。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Pick368 {
    private Pick368() {}

    static boolean classic;
    private static boolean inside, bookmark, pressed;
    private static int scenarioLoaded = -1;
    private static JsonValue cfg;
    private static final List<Integer> featured = new ArrayList<Integer>();
    private static final List<int[]> hits = new ArrayList<int[]>(); // x,y,w,h,action,arg
    private static final Map<Integer, Integer> tileCiv = new HashMap<Integer, Integer>();

    static final Color DIM = new Color(0f, 0f, 0f, 0.55f);
    static final Color BAR = new Color(0.07f, 0.07f, 0.06f, 0.88f);
    static final Color CARD = new Color(0.12f, 0.12f, 0.10f, 0.93f);
    static final Color EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
    static final Color TEXT = new Color(0.92f, 0.90f, 0.84f, 1f);
    static final Color SUB = new Color(0.70f, 0.68f, 0.62f, 1f);
    static final Color GOLD = new Color(0.95f, 0.80f, 0.42f, 1f);
    static final Color BTN = new Color(0.22f, 0.20f, 0.15f, 1f);
    static final Color GO = new Color(0.36f, 0.30f, 0.14f, 1f);

    private static final int A_CHOOSE = 1, A_SCENARIO = 2, A_PICK = 3, A_START = 4, A_RULES = 5, A_CLASSIC = 6,
            A_MODERN = 7, A_BACK = 8, A_EAT = 9, A_CLOSE_OPTIONS = 10;

    static boolean active() {
        try {
            return CFG.menuManager != null && CFG.menuManager.getInCreateNewGame() && CFG.game != null;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** 原版新游戏底栏是否隐藏。 */
    static boolean hideClassic() {
        return active() && !classic;
    }

    // ------------------------------------------------------------------ 配置

    private static void load() {
        int sc = -1;
        try {
            sc = CFG.game.getScenarioID();
        } catch (RuntimeException ex) {
            sc = -1;
        }
        if (sc == scenarioLoaded && cfg != null) return;
        scenarioLoaded = sc;
        cfg = null;
        featured.clear();
        try {
            String tag = CFG.game.getGameScenarios().getScenarioTag(sc);
            String path = "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/" + tag + "/" + tag + "_BOOKMARK.json";
            FileHandle f = Gdx.files.internal(path);
            if (!f.exists()) f = Gdx.files.local(path);
            if (f.exists()) cfg = new JsonReader().parse(f.readString("UTF-8"));
        } catch (RuntimeException ex) {
            cfg = null;
        }
        Game g = CFG.game;
        List<Integer> chosen = new ArrayList<Integer>();
        if (cfg != null && cfg.get("featured") != null) {
            for (JsonValue v = cfg.get("featured").child; v != null; v = v.next) {
                int id = find(v.asString());
                if (id > 0 && !chosen.contains(id)) chosen.add(id);
            }
        }
        // 推荐国家严格按 KR：只用配置里的名单；没有配置文件时才按领土补 8 个
        boolean autofill = cfg == null || cfg.getBoolean("autofill", false);
        int want = cfg == null ? 8 : cfg.getInt("featuredCount", chosen.size());
        if (autofill && chosen.size() < want) {
            List<Integer> all = new ArrayList<Integer>();
            for (int i = 1; i < g.getCivsSize(); i++) {
                try {
                    if (g.getCiv(i).getNumOfProvinces() > 0 && !chosen.contains(i)) all.add(i);
                } catch (RuntimeException ex) {
                    // 跳过
                }
            }
            final Game gg = g;
            Collections.sort(all, new Comparator<Integer>() {
                public int compare(Integer a, Integer b) {
                    return gg.getCiv(b).getNumOfProvinces() - gg.getCiv(a).getNumOfProvinces();
                }
            });
            for (int i = 0; i < all.size() && chosen.size() < want; i++) chosen.add(all.get(i));
        }
        featured.addAll(chosen);
    }

    /** 按标签（不分大小写）或国名找国家。 */
    private static int find(String keys) {
        if (keys == null) return -1;
        for (String k : keys.split("\\|")) {
            int id = find1(k.trim());
            if (id > 0) return id;
        }
        return -1;
    }

    private static int find1(String key) {
        if (key == null || key.isEmpty()) return -1;
        Game g = CFG.game;
        for (int i = 1; i < g.getCivsSize(); i++) {
            try {
                Civilization c = g.getCiv(i);
                if (c.getNumOfProvinces() <= 0) continue;
                if (key.equalsIgnoreCase(c.getCivTag()) || key.equals(c.getCivName())) return i;
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
        return -1;
    }

    private static JsonValue country(int civ) {
        if (cfg == null || cfg.get("countries") == null) return null;
        try {
            Civilization c = CFG.game.getCiv(civ);
            JsonValue cs = cfg.get("countries");
            JsonValue v = cs.get(c.getCivTag());
            if (v == null) v = cs.get(c.getCivTag().toLowerCase());
            if (v == null) v = cs.get(c.getCivName());
            return v;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static String str(JsonValue v, String k, String d) {
        try {
            if (v != null && v.get(k) != null) return v.getString(k);
        } catch (RuntimeException ex) {
            // 忽略
        }
        return d;
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        boolean now = active();
        if (!now) {
            inside = false;
            pressed = false;
            return;
        }
        if (!inside) {
            inside = true;
            bookmark = true;
            scenarioLoaded = -2;
        }
        try {
            load();
            hits.clear();
            boolean options = false;
            try {
                options = CFG.menuManager.getVisible_CreateNewGame_Options();
            } catch (RuntimeException ex) {
                options = false;
            }
            if (options) {
                // 打开原版选项（游戏规则 / 更换剧本）时让出屏幕，只留一个“完成”按钮关掉选项
                if (!classic) drawOptionsClose(b);
            } else if (classic) {
                drawModernTab(b);
            } else {
                hideCivInfo();
                if (bookmark) drawBookmark(b);
                else drawSelect(b);
            }
        } catch (RuntimeException ex) {
            // 不影响原版界面
        }
        b.setColor(Color.WHITE);
    }

    private static void hideCivInfo() {
        try {
            SliderMenu m = CFG.menuManager.getCreate_NewGame_Civ_Info();
            if (m != null && m.getVisible()) m.setVisible(false);
            SliderMenu s = CFG.menuManager.getCreate_NewGame_Civ_Info_Stats();
            if (s != null && s.getVisible()) s.setVisible(false);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    private static int pad() {
        return Math.max(4, CFG.PADDING);
    }

    /** 一行的高度：汉字比 TEXT_HEIGHT 高，留足行距免得挤在一起。 */
    private static int lineH() {
        return CFG.TEXT_HEIGHT * 3 / 2 + pad() / 2;
    }

    private static List<String> wrapAll(String s, int w) {
        List<String> out = new ArrayList<String>();
        if (s == null) return out;
        for (String para : s.split("\n")) {
            try {
                out.addAll(OrderMenu.wrap(para, w));
            } catch (RuntimeException ex) {
                out.add(para);
            }
        }
        return out;
    }

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color fill) {
        rect(b, x, y, w, h, EDGE);
        rect(b, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, int h, Color c, boolean center) {
        UiLayout.text(b, s, x, y, w, h, c, center);
    }

    private static void button(SpriteBatch b, String s, int x, int y, int w, int h, Color fill, int action, int arg) {
        frame(b, x, y, w, h, fill);
        text(b, s, x + pad(), y + (h - CFG.TEXT_HEIGHT) / 2, w - pad() * 2, CFG.TEXT_HEIGHT, TEXT, true);
        hits.add(new int[] {x, y, w, h, action, arg});
    }

    private static int lines(SpriteBatch b, String s, int x, int y, int w, int maxLines, Color c) {
        int lh = lineH(), n = 0;
        for (String l : wrapAll(s, w)) {
            if (n++ >= maxLines) return y;
            text(b, l, x, y + (lh - CFG.TEXT_HEIGHT) / 2, w, CFG.TEXT_HEIGHT, c, false);
            y += lh;
        }
        return y;
    }

    private static void drawBookmark(SpriteBatch b) {
        int W = CFG.GAME_WIDTH, H = CFG.GAME_HEIGHT, p = pad();
        rect(b, 0, 0, W, H, DIM);
        hits.add(new int[] {0, 0, W, H, A_EAT, 0});
        int left = Math.max(0, AoCGame.LEFT) + p * 6;
        int w = Math.min(W * 38 / 100, CFG.BUTTON_HEIGHT * 9);
        int lh = lineH();
        String name = scenarioName();
        String date = str(cfg, "date", "");
        String desc = str(cfg, "desc", "选择一个国家，开始这场战争。");
        int tw = w - p * 6;
        List<String> body = wrapAll(desc, tw);
        int bodyLines = Math.min(14, body.size());
        int bh = Math.max(CFG.TEXT_HEIGHT + p * 3, CFG.BUTTON_HEIGHT * 3 / 4);
        int h = p * 3 + lh * 2 + p * 2 + bodyLines * lh + p * 3 + bh + p * 3;
        int y = Math.max(p * 4, (H - h) / 2);
        frame(b, left, y, w, h, CARD);
        rect(b, left + 1, y + 1, p, h - 2, EDGE);
        int x = left + p * 3, cy = y + p * 3;
        text(b, str(cfg, "title", name), x, cy, tw, CFG.TEXT_HEIGHT * 3 / 2, GOLD, false);
        cy += lh;
        text(b, date.isEmpty() ? name : date, x, cy + (lh - CFG.TEXT_HEIGHT) / 2, tw, CFG.TEXT_HEIGHT, SUB, false);
        cy += lh + p;
        rect(b, x, cy, tw, 1, EDGE);
        cy += p;
        for (int i = 0; i < bodyLines; i++) {
            text(b, body.get(i), x, cy + (lh - CFG.TEXT_HEIGHT) / 2, tw, CFG.TEXT_HEIGHT, TEXT, false);
            cy += lh;
        }
        cy += p * 3;
        int bw = (tw - p * 2) / 2;
        button(b, "选择国家 ›", x, cy, bw, bh, GO, A_CHOOSE, 0);
        button(b, "更换剧本", x + bw + p * 2, cy, bw, bh, BTN, A_SCENARIO, 0);
    }

    private static String scenarioName() {
        try {
            String n = CFG.game.getGameScenarios().getScenarioName(CFG.game.getScenarioID());
            String t = CFG.langManager.get(n);
            return t == null || t.isEmpty() ? n : t;
        } catch (RuntimeException ex) {
            return "";
        }
    }

    private static void drawSelect(SpriteBatch b) {
        int W = CFG.GAME_WIDTH, H = CFG.GAME_HEIGHT, p = pad(), bh = CFG.BUTTON_HEIGHT;
        int L = Math.max(0, AoCGame.LEFT), R = Math.max(0, AoCGame.RIGHT);
        // 底部推荐大国（国旗保持 3:2，不拉伸）
        int nameH = CFG.TEXT_HEIGHT;
        int flagH = Math.max(bh, bh * 5 / 4);
        int barH = flagH + nameH + p * 5;
        int barY = H - barH;
        rect(b, 0, barY, W, barH, BAR);
        rect(b, 0, barY, W, 1, EDGE);
        hits.add(new int[] {0, barY, W, barH, A_EAT, 0});
        int n = featured.size();
        int areaX = L + p * 2, areaW = W - L - R - p * 4;
        int hintW = Math.min(areaW / 5, bh * 4);
        text(b, "推荐国家", areaX, barY + p * 2, hintW, CFG.TEXT_HEIGHT, GOLD, false);
        text(b, "地图上点任意国家也能选", areaX, barY + p * 3 + CFG.TEXT_HEIGHT, hintW, CFG.TEXT_HEIGHT, SUB, false);
        int tilesX = areaX + hintW + p * 2, tilesW = areaW - hintW - p * 2;
        int sel = CFG.getActiveCivInfo();
        // 每格宽度：按国旗 3:2 计算，放不下时整体缩小
        int fh = flagH, fw = fh * 3 / 2;
        int tileW = fw + p * 2;
        if (n > 0 && tileW * n > tilesW) {
            tileW = tilesW / n;
            fw = tileW - p * 2;
            fh = fw * 2 / 3;
        }
        int startX = tilesX + (tilesW - tileW * n) / 2;
        for (int i = 0; i < n; i++) {
            int civ = featured.get(i);
            int x = startX + i * tileW, y = barY + p;
            int w = tileW - p, h = barH - p * 2;
            boolean on = civ == sel;
            frame(b, x, y, w, h, on ? GO : BTN);
            int ffw = Math.min(fw, w - p * 2), ffh = ffw * 2 / 3;
            int fy = y + p + (flagH - ffh) / 2;
            try {
                Civilization c = CFG.game.getCiv(civ);
                if (c.getFlag_IsNull()) c.loadFlag();
                Image f = c.getFlag();
                if (f != null) {
                    rect(b, x + (w - ffw) / 2 - 1, fy - 1, ffw + 2, ffh + 2, on ? GOLD : EDGE);
                    b.setColor(Color.WHITE);
                    f.draw(b, x + (w - ffw) / 2, fy, ffw, ffh);
                }
                text(b, c.getCivName(), x + p / 2, y + p * 2 + flagH, w - p, nameH, on ? GOLD : TEXT, true);
            } catch (RuntimeException ex) {
                // 忽略
            }
            hits.add(new int[] {x, y, w, h, A_PICK, civ});
        }
        // 右侧信息栏
        int pw = Math.min(W * 30 / 100, bh * 8);
        int px = W - R - pw - p * 2, py = bh + p * 4, ph = barY - py - p * 2;
        frame(b, px, py, pw, ph, CARD);
        hits.add(new int[] {px, py, pw, ph, A_EAT, 0});
        int x = px + p * 2, w = pw - p * 4, y = py + p * 2;
        int sbh = Math.max(CFG.TEXT_HEIGHT + p * 2, bh * 3 / 4);
        int btnY = py + ph - p * 2 - bh;
        int smallY = btnY - p - sbh;
        if (sel <= 0) {
            text(b, "选择一个国家", x, y, w, CFG.TEXT_HEIGHT * 3 / 2, GOLD, false);
            y += CFG.TEXT_HEIGHT * 2;
            lines(b, "点下方的推荐国家，或者在地图上点任意国家的领土。", x, y, w, 6, SUB);
        } else {
            drawInfo(b, sel, x, y, w, smallY - p - y);
            button(b, "开始游戏", x, btnY, w, bh, GO, A_START, 0);
        }
        int gap = p;
        int sw = (w - gap * 2) / 3;
        button(b, "游戏规则", x, smallY, sw, sbh, BTN, A_RULES, 0);
        button(b, "经典界面", x + sw + gap, smallY, sw, sbh, BTN, A_CLASSIC, 0);
        button(b, "‹ 开局", x + (sw + gap) * 2, smallY, w - (sw + gap) * 2, sbh, BTN, A_BACK, 0);
    }

    private static void drawInfo(SpriteBatch b, int civ, int x, int y, int w, int h) {
        Game g = CFG.game;
        Civilization c = g.getCiv(civ);
        JsonValue info = country(civ);
        int p = pad(), lh = lineH(), bottom = y + h;
        // 国旗 + 头像
        int fh = CFG.BUTTON_HEIGHT * 3 / 2, fw = fh * 3 / 2;
        try {
            Image f = CFG.getActiveCivFlag();
            if (f == null) {
                if (c.getFlag_IsNull()) c.loadFlag();
                f = c.getFlag();
            }
            if (f != null) {
                b.setColor(Color.WHITE);
                f.draw(b, x, y, fw, fh);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        int portrait = 0;
        try {
            Image l = CFG.activeCivLeader;
            if (l != null) {
                int lhgt = fh + CFG.TEXT_HEIGHT * 2, lw = lhgt * 3 / 4;
                b.setColor(Color.WHITE);
                l.draw(b, x + w - lw, y, lw, lhgt);
                portrait = lw + p;
            }
        } catch (RuntimeException ex) {
            portrait = 0;
        }
        int hx = x + fw + p, hw = w - fw - p - portrait;
        text(b, c.getCivName(), hx, y, hw, CFG.TEXT_HEIGHT * 3 / 2, GOLD, false);
        String leader = str(info, "leader", leaderName(c));
        if (leader != null && !leader.isEmpty())
            text(b, leader, hx, y + lh + (lh - CFG.TEXT_HEIGHT) / 2, hw, CFG.TEXT_HEIGHT, SUB, false);
        text(b, tier(c), hx, y + lh * 2 + (lh - CFG.TEXT_HEIGHT) / 2, hw, CFG.TEXT_HEIGHT, EDGE, false);
        y += Math.max(fh, lh * 3) + p * 2;
        if (portrait > 0) y = Math.max(y, y + CFG.TEXT_HEIGHT - p);
        rect(b, x, y, w, 1, EDGE);
        y += p;
        String ideo = "";
        try {
            ideo = CFG.ideologiesManager.getIdeology(c.getIdeologyID()).getName();
        } catch (RuntimeException ex) {
            ideo = "";
        }
        String cap = "";
        try {
            cap = g.getProvince(c.getCapitalProvinceID()).getName();
        } catch (RuntimeException ex) {
            cap = "";
        }
        int[] fac = factories(civ);
        String[] rows = {
            "政体：" + (ideo.isEmpty() ? "—" : ideo) + " · 首都：" + (cap.isEmpty() ? "—" : cap),
            "领土：" + c.getNumOfProvinces() + " 省 · 人口 " + people(c) + " · 第 " + Math.max(1, c.getRankPosition()) + " 位",
            "工厂：民用 " + fac[0] + " · 军用 " + fac[1]
        };
        for (String r : rows) {
            if (y + lh > bottom) return;
            text(b, r, x, y + (lh - CFG.TEXT_HEIGHT) / 2, w, CFG.TEXT_HEIGHT, TEXT, false);
            y += lh;
        }
        y += p / 2;
        y = drawParties(b, c, x, y, w, bottom);
        String sp = spirits(c);
        if (!sp.isEmpty() && y + lh <= bottom) y = lines(b, "民族精神：" + sp, x, y, w, 2, TEXT);
        String fo = focuses(civ);
        if (!fo.isEmpty() && y + lh <= bottom) y = lines(b, "开局国策：" + fo, x, y, w, 2, TEXT);
        y += p / 2;
        if (y + lh > bottom) return;
        rect(b, x, y, w, 1, EDGE);
        y += p;
        String desc = str(info, "desc", null);
        if (desc == null) desc = "这个国家还没有介绍。可以在剧本文件夹的 BOOKMARK 文件里按国名填写。";
        lines(b, desc, x, y, w, Math.max(0, (bottom - y) / lh), desc.startsWith("这个国家还没有") ? SUB : TEXT);
    }

    /** [民用, 军用] 工厂。 */
    private static int cacheCiv = -1, cacheScenario = -3;
    private static int[] cacheFac;
    private static PartyPolitics$State cacheParty;

    private static void cache(int civ) {
        if (civ == cacheCiv && cacheScenario == scenarioLoaded) return;
        cacheCiv = civ;
        cacheScenario = scenarioLoaded;
        cacheFac = factories0(civ);
        cacheParty = null;
        try {
            Civilization c = CFG.game.getCiv(civ);
            cacheParty = PartyPolitics.existing(c);
            if (cacheParty == null) cacheParty = PartyPolitics.opening(c);
        } catch (RuntimeException ex) {
            cacheParty = null;
        }
    }

    private static int[] factories(int civ) {
        cache(civ);
        return cacheFac;
    }

    private static int[] factories0(int civ) {
        int a = 0, m = 0;
        try {
            a = IndustryRules.physical(civ, false);
            m = IndustryRules.physical(civ, true);
        } catch (RuntimeException ex) {
            // 忽略
        }
        return new int[] {Math.max(0, a), Math.max(0, m)};
    }

    private static com.badlogic.gdx.graphics.Texture pix;

    /** 政党支持度饼图 + 图例。返回新的 y。 */
    private static int drawParties(SpriteBatch b, Civilization c, int x, int y, int w, int bottom) {
        cache(c.getCivID());
        PartyPolitics$State s = cacheParty;
        if (s == null || s.parties == null || s.shares == null) return y;
        int p = pad(), lh = lineH();
        int n = Math.min(s.parties.length, s.shares.length);
        int shown = 0;
        for (int i = 0; i < n; i++) if (s.shares[i] > 0) shown++;
        if (shown == 0) return y;
        int d = Math.max(lh * Math.min(shown, 4), CFG.BUTTON_HEIGHT * 3 / 2);
        if (y + d > bottom) return y;
        int inc = -1;
        try {
            inc = PartyPolitics.incumbent(s);
        } catch (RuntimeException ex) {
            inc = -1;
        }
        int total = 0;
        for (int i = 0; i < n; i++) total += Math.max(0, s.shares[i]);
        if (total <= 0) return y;
        Color[] cols = new Color[n];
        for (int i = 0; i < n; i++) {
            try {
                cols[i] = new Color(PartyPolitics.party(s, i).rgba);
                cols[i].a = 1f;
            } catch (RuntimeException ex) {
                cols[i] = new Color(0.5f, 0.5f, 0.5f, 1f);
            }
        }
        // 饼图：一度一条半径线拼成
        try {
            if (pix == null) pix = ImageManager.getImage(Images.pix255_255_255).getTexture();
            float cx = x + d / 2f, cy = y + d / 2f, r = d / 2f;
            float acc = 0f;
            for (int i = 0; i < n; i++) {
                if (s.shares[i] <= 0) continue;
                float span = 360f * s.shares[i] / total;
                b.setColor(cols[i]);
                for (float a = acc; a < acc + span; a += 0.8f)
                    b.draw(pix, cx, -cy, 0f, 0.75f, r, 1.5f, 1f, 1f, a + 90f, 0, 0, 1, 1, false, false);
                acc += span;
            }
            b.setColor(Color.WHITE);
        } catch (RuntimeException ex) {
            // 忽略
        }
        int lx = x + d + p * 2, lw = w - d - p * 2, ly = y + (d - lh * Math.min(shown, 4)) / 2;
        int k = 0;
        for (int i = 0; i < n && k < 4; i++) {
            if (s.shares[i] <= 0) continue;
            rect(b, lx, ly + (lh - p * 2) / 2, p * 2, p * 2, cols[i]);
            String name;
            try {
                name = PartyPolitics.displayName(s, i);
            } catch (RuntimeException ex) {
                name = s.parties[i];
            }
            String pct = Math.round(s.shares[i] * 1000f / total) / 10f + "%";
            text(b, name + " " + pct + (i == inc ? "（执政）" : ""), lx + p * 3, ly + (lh - CFG.TEXT_HEIGHT) / 2, lw - p * 3, CFG.TEXT_HEIGHT, i == inc ? GOLD : TEXT, false);
            ly += lh;
            k++;
        }
        return y + d + p;
    }

    private static String spirits(Civilization c) {
        StringBuilder sb = new StringBuilder();
        try {
            int n = c.getBonusesSize(), k = 0;
            for (int i = 0; i < n && k < 4; i++) {
                CivBonus_GameData bo = c.getBonus(i);
                if (bo == null || bo.BONUS_TYPE != CivBonus_Type.BONUS || bo.sName == null || bo.sName.isEmpty()) continue;
                String nm = bo.sName;
                try {
                    String tr = CFG.langManager.get(nm);
                    if (tr != null && !tr.isEmpty()) nm = tr;
                } catch (RuntimeException ex) {
                    // 忽略
                }
                if (sb.length() > 0) sb.append("、");
                sb.append(nm);
                k++;
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return sb.toString();
    }

    /** 国策树里没有前置的头几项。 */
    private static String focuses(int civ) {
        StringBuilder sb = new StringBuilder();
        try {
            List nodes = FocusTrees.treeFor(civ);
            List<FocusTrees$Node> roots = new ArrayList<FocusTrees$Node>();
            for (Object o : nodes) {
                FocusTrees$Node nd = (FocusTrees$Node) o;
                if (nd == null || nd.name == null) continue;
                boolean root = (nd.prereq == null || nd.prereq.isEmpty()) && (nd.prereqAny321 == null || nd.prereqAny321.isEmpty());
                if (root) roots.add(nd);
            }
            Collections.sort(roots, new Comparator<FocusTrees$Node>() {
                public int compare(FocusTrees$Node a, FocusTrees$Node b2) {
                    return a.row != b2.row ? a.row - b2.row : a.col - b2.col;
                }
            });
            for (int i = 0; i < roots.size() && i < 4; i++) {
                if (sb.length() > 0) sb.append("、");
                sb.append(roots.get(i).name);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return sb.toString();
    }

    private static String leaderName(Civilization c) {
        try {
            if (c.civGameData != null && c.civGameData.leaderData != null) return c.civGameData.leaderData.getName();
        } catch (RuntimeException ex) {
            // 忽略
        }
        return "";
    }

    private static String people(Civilization c) {
        try {
            long n = c.countPopulation();
            if (n >= 1000000) return Math.round(n / 100000.0) / 10.0 + "M";
            if (n >= 1000) return Math.round(n / 1000.0) + "K";
            return String.valueOf(n);
        } catch (RuntimeException ex) {
            return "—";
        }
    }

    private static String tier(Civilization c) {
        int[] f = factories(c.getCivID());
        int total = f[0] + f[1];
        int r = c.getRankPosition();
        if (total >= 40 || (total == 0 && r > 0 && r <= 8)) return "列强";
        if (total >= 12 || (total == 0 && r > 0 && r <= 25)) return "地区强国";
        return "小国";
    }

    private static void drawOptionsClose(SpriteBatch b) {
        int p = pad(), bh = CFG.BUTTON_HEIGHT;
        int w = Math.max(CFG.frontTextWidth("完成 · 返回选国") + p * 6, bh * 4);
        int x = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - w - p * 2;
        int y = CFG.GAME_HEIGHT - bh - p * 3;
        button(b, "完成 · 返回选国", x, y, w, bh, GO, A_CLOSE_OPTIONS, 0);
    }

    private static void drawModernTab(SpriteBatch b) {
        int p = pad(), bh = CFG.BUTTON_HEIGHT;
        int w = Math.max(CFG.frontTextWidth("钢铁雄心式选国") + p * 4, bh * 3);
        int x = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - w - p * 2, y = bh + p * 4;
        button(b, "钢铁雄心式选国", x, y, w, bh, GO, A_MODERN, 0);
    }

    // ------------------------------------------------------------------ 触摸

    private static int[] at(int x, int y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            int[] h = hits.get(i);
            if (x >= h[0] && y >= h[1] && x < h[0] + h[2] && y < h[1] + h[3]) return h;
        }
        return null;
    }

    static boolean down(int x, int y, int pointer) {
        if (!active() || pointer != 0) return false;
        if (at(x, y) == null) return false;
        pressed = true;
        return true;
    }

    static boolean move() {
        return pressed && active();
    }

    static boolean up(int x, int y, int pointer) {
        if (!pressed) return false;
        pressed = false;
        if (!active()) return true;
        int[] h = at(x, y);
        if (h == null) return true;
        try {
            act(h[4], h[5]);
        } catch (RuntimeException ex) {
            FieldTouch.note("操作失败：" + ex.getClass().getSimpleName());
        }
        return true;
    }

    private static void act(int a, int arg) {
        switch (a) {
            case A_CHOOSE:
                bookmark = false;
                break;
            case A_SCENARIO:
                bookmark = false;
                Menu_CreateNewGame.clickOptions();
                break;
            case A_RULES:
                Menu_CreateNewGame.clickOptions();
                break;
            case A_PICK:
                select(arg);
                break;
            case A_START:
                start();
                break;
            case A_CLASSIC:
                classic = true;
                try {
                    CFG.menuManager.setVisible_CreateNewGame_CivInfo(CFG.getActiveCivInfo() > 0);
                } catch (RuntimeException ex) {
                    // 忽略
                }
                break;
            case A_MODERN:
                classic = false;
                break;
            case A_BACK:
                bookmark = true;
                break;
            case A_CLOSE_OPTIONS:
                try {
                    if (CFG.menuManager.getVisible_CreateNewGame_Options()) Menu_CreateNewGame.clickOptions();
                } catch (RuntimeException ex) {
                    // 忽略
                }
                break;
            default:
                break;
        }
    }

    /** 选中一个国家：和原版“随机国家”按钮的流程一致。 */
    static void select(int civ) {
        Game g = CFG.game;
        if (civ <= 0 || civ >= g.getCivsSize()) return;
        Civilization c = g.getCiv(civ);
        int prev = CFG.getActiveCivInfo();
        try {
            if (prev > 0 && prev != civ && !g.getCiv(prev).getControlledByPlayer()) g.disableDrawCivilizationRegions(prev);
        } catch (RuntimeException ex) {
            // 忽略
        }
        int cap = c.getCapitalProvinceID();
        if (cap < 0 && c.getNumOfProvinces() > 0) cap = c.getProvinceID(0);
        if (cap >= 0) {
            g.setActiveProvinceID(cap);
            try {
                CFG.map.getMapCoordinates().centerToProvinceID(cap);
            } catch (RuntimeException ex) {
                // 忽略
            }
        }
        CFG.setActiveCivInfo(civ);
        CFG.updateActiveCivInfo_CreateNewGame();
        try {
            g.enableDrawCivilizationRegions(civ, 1);
        } catch (RuntimeException ex) {
            // 忽略
        }
        assign(civ);
    }

    private static void assign(int civ) {
        Game g = CFG.game;
        try {
            if (g.getPlayersSize() == 1) {
                g.getPlayer(0).setCivID(civ);
                CFG.menuManager.rebuildCivilizations_Info_Players();
            }
            g.enableDrawCivlizationsRegions_Players();
            g.enableDrawCivilizationRegions_ActiveProvince();
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    private static void start() {
        int civ = CFG.getActiveCivInfo();
        if (civ <= 0) {
            FieldTouch.note("先选择一个国家");
            return;
        }
        assign(civ);
        Menu_CreateNewGame.newGame();
    }
}
