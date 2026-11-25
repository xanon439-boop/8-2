package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * v342：高亮显示。
 *  - 菜单行：在行文字前加 WARN / KEY / GOOD 标记，OrderMenu.show 时去掉标记并记下这一行，
 *    画行背景时加一条左侧色条和淡色底：红 = 警告，金 = 重要，绿 = 良好。
 *  - 悬浮提示：用游戏自带的颜色标记 #RRGGBB/文字%stop。
 *  - 人力悬浮提示、科研速度说明里补上 v340/v341 新机制的数字。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Hi341 {
    private Hi341() {}

    static final String WARN = "\u0001";
    static final String KEY = "\u0002";
    static final String GOOD = "\u0003";

    static final String RED = "FF7A66";
    static final String GOLD = "FFD24D";
    static final String GREEN = "7FE08A";

    private static final Color[] BAR = {
        null,
        new Color(0.92f, 0.32f, 0.26f, 1f),
        new Color(0.98f, 0.78f, 0.22f, 1f),
        new Color(0.36f, 0.80f, 0.42f, 1f),
    };
    private static final Color[] TINT = {
        null,
        new Color(0.92f, 0.32f, 0.26f, 0.22f),
        new Color(0.98f, 0.78f, 0.22f, 0.18f),
        new Color(0.36f, 0.80f, 0.42f, 0.18f),
    };

    private static final Map<String, Integer> LEVEL = new HashMap<String, Integer>();

    static String warn(String s) { return WARN + s; }

    static String key(String s) { return KEY + s; }

    static String good(String s) { return GOOD + s; }

    /** 悬浮提示里的彩色文字。 */
    static String c(String hex, String s) {
        return "#" + hex + "/" + s + "%stop";
    }

    /** OrderMenu.show 开头：去掉标记，记下要高亮的行。 */
    static List prepare(List rows) {
        LEVEL.clear();
        if (rows == null) return null;
        List out = new ArrayList(rows.size());
        for (Object o : rows) {
            if (!(o instanceof String)) {
                out.add(o);
                continue;
            }
            String s = (String) o;
            int lv = s.isEmpty() ? 0 : s.charAt(0);
            if (lv >= 1 && lv <= 3) {
                s = s.substring(1);
                try {
                    LEVEL.put(ResourceUi.display(FieldTouch.firstLine(s)), lv);
                } catch (RuntimeException ex) {
                    // 不高亮
                }
            }
            out.add(s);
        }
        return out;
    }

    /** EventEditorUi$Row.drawButtonBG 里调用。 */
    static void draw(EventEditorUi$Row row, SpriteBatch b, int tx, int ty) {
        if (LEVEL.isEmpty() || row == null || row.full == null) return;
        Integer lv = LEVEL.get(row.full);
        if (lv == null) return;
        try {
            int x = tx + row.getPosX();
            int y = ty + row.getPosY();
            int w = row.getWidth();
            int h = row.getHeight();
            int bar = Math.max(3, CFG.PADDING);
            IndustryUi$StockCard.rect(b, x, y, w, h, TINT[lv]);
            IndustryUi$StockCard.rect(b, x, y, bar, h, BAR[lv]);
        } catch (RuntimeException ex) {
            // 不画
        } finally {
            b.setColor(Color.WHITE);
        }
    }

    // ------------------------------------------------------------------ 人力悬浮提示

    static String manpower(String base) {
        try {
            Civilization c = CFG.game.getCurrentCiv();
            if (c == null) return base;
            int civ = c.getCivID();
            StringBuilder sb = new StringBuilder(base);
            long occPop = Occ340.core(c, 0L);
            int men = 0, need = 0, n = 0;
            for (int i = 0; i < c.getNumOfProvinces(); i++) {
                Province p = CFG.game.getProvince(c.getProvinceID(i));
                if (p == null || !Occ340.occupied(p)) continue;
                n++;
                men += Occ340.garrison(p);
                need += Occ340.need(p, civ);
            }
            if (n > 0) {
                long occMp = (long) Math.floor(occPop * c.civGameData.mpMobilizedRate);
                sb.append("\n").append(c(GOLD, "占领区与非核心领土：折算人口 " + ManpowerSupport.fmt(occPop) + " · 已计入可动员 "
                        + ManpowerSupport.fmt(occMp) + "（按顺从 × " + Law341.OCC[Law341.occ(civ)] + "）"));
                String g = "自动驻军：" + ManpowerSupport.fmt(men) + " / 需要 " + ManpowerSupport.fmt(need) + " 人";
                sb.append("\n").append(men < need / 2 ? c(RED, g + " · 驻军不足，抵抗会上升") : g);
            }
            int[] out = Vol340.outgoing(civ);
            if (out[0] > 0) {
                sb.append("\n").append(c(GOLD, "在外志愿军：" + out[0] + " 个师 · " + ManpowerSupport.fmt(out[1])
                        + " 人（由本国补充，计入已部署）"));
            }
            double[] last = Vol340.lastSupply(civ);
            if (last != null && (last[0] > 0 || last[1] > 0)) {
                sb.append("\n").append(c(GOLD, "上回合为志愿军补充：人力 " + ManpowerSupport.fmt((long) last[0])
                        + " · 装备 " + Math.round(last[1])));
            }
            int[] in = Vol340.incoming(civ);
            if (in[0] > 0) {
                sb.append("\n外国志愿军在本国：").append(in[0]).append(" 个师（由派出国补充，不占本国人力）");
            }
            return sb.toString();
        } catch (RuntimeException ex) {
            return base;
        }
    }

    // ------------------------------------------------------------------ 科研速度说明

    static String research(String base) {
        try {
            Civilization c = CFG.game.getCurrentCiv();
            if (c == null) return base;
            int civ = c.getCivID();
            double r = Law341.research(civ);
            if (Math.abs(r) < 1e-9) return base + " · 贸易法 " + Law341.TRADE[Law341.trade(civ)] + " ±0";
            return base + " · 含贸易法 " + Law341.TRADE[Law341.trade(civ)] + " " + Law341.pct(r);
        } catch (RuntimeException ex) {
            return base;
        }
    }
}
