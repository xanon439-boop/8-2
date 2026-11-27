package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/**
 * v378：HOI4 集团军详情面板（左侧）。
 *  顶部：集团军名、所属集团军群；将领头像、姓名、技能与四项能力、特质。
 *  中间：师列表（名称、编制、人员、稳固度条），可上下拖动；点一个师可移出或调往别的集团军。
 *  底部：任命将领、编入已选（框选了师时）、关闭。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army378Detail {
    private Army378Detail() {}

    static final Color BG = new Color(0.09f, 0.10f, 0.09f, 0.94f);
    static final Color HEAD = new Color(0.20f, 0.18f, 0.11f, 0.97f);
    static final Color ROW = new Color(0.14f, 0.15f, 0.13f, 0.95f);
    static final Color GOLD = new Color(0.95f, 0.80f, 0.42f, 1f);
    static final Color DIM = new Color(0.72f, 0.70f, 0.62f, 1f);
    static final Color GOOD = new Color(0.45f, 0.70f, 0.32f, 1f);
    static final Color LOW = new Color(0.75f, 0.30f, 0.22f, 1f);
    static final Color TRACK = new Color(0.25f, 0.25f, 0.22f, 1f);

    private static int px, py, pw, ph, listTop, listBottom, rowH, btnY, btnH;
    private static int scroll, maxScroll, dragY, dragScroll, picked, nb, bwid;
    private static List<DivisionModel$Division> shown = new ArrayList<DivisionModel$Division>();
    private static long shownSlot;
    private static boolean dragged;
    private static int downX, downY;

    private static int pad() {
        return Math.max(3, CFG.PADDING);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        if (w > 0 && s != null) UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    static void draw(SpriteBatch b, long slot, int bottomLimit) {
        DivisionModel$State st = ArmyDesk.s;
        if (st == null) return;
        int p = pad(), th = CFG.TEXT_HEIGHT;
        px = Math.max(0, AoCGame.LEFT) + p;
        py = Math.max(CFG.BUTTON_HEIGHT * 2, CFG.GAME_HEIGHT / 7);
        pw = Math.min(Math.max(CFG.GAME_WIDTH * 3 / 10, th * 16), CFG.GAME_WIDTH / 2);
        ph = bottomLimit - p * 2 - th - p * 3 - py;
        if (ph < th * 8) return;
        IndustryUi$StockCard.rect(b, px, py, pw, ph, Army378.EDGE);
        IndustryUi$StockCard.rect(b, px + 1, py + 1, pw - 2, ph - 2, BG);
        int y = py + p;
        int iw = pw - p * 4, ix = px + p * 2;

        // 标题
        IndustryUi$StockCard.rect(b, px + 1, py + 1, pw - 2, th + p * 2, HEAD);
        String name = Command375.armyName(st, slot);
        Command375.Group g = Command375.groupOfArmy(st.command375 instanceof Command375.State ? (Command375.State) st.command375 : null, slot);
        text(b, name + (g != null && g.name != null ? " · " + g.name : ""), ix, y, iw, GOLD, false);
        y += th + p * 3;

        // 将领
        Object gid = st.armySlots == null ? null : st.armySlots.get(slot);
        String id = gid instanceof String ? (String) gid : "";
        int ps = th * 3 + p * 2;
        Generals$General gen = id.isEmpty() ? null : Generals.get(id);
        IndustryUi$StockCard.rect(b, ix, y, ps * 3 / 4, ps, TRACK);
        if (gen != null) {
            try {
                ArmySlotPortraits.drawPortrait(b, gen, ix, y, ps * 3 / 4, ps);
            } catch (RuntimeException ignored) {}
        }
        int tx = ix + ps * 3 / 4 + p * 2, tw = ix + iw - tx;
        if (id.isEmpty()) {
            text(b, "将领空缺", tx, y, tw, DIM, false);
            text(b, "点下方“任命将领”", tx, y + th + p, tw, DIM, false);
        } else {
            Command375.Cmd m = (Command375.Cmd) Command375.CMDS.get(id);
            text(b, Command375.generalName(id) + (m != null ? " · " + Command375.typeName(m) : ""), tx, y, tw, GOLD, false);
            if (m != null) {
                text(b, Command375.skills(m), tx, y + th + p, tw, Army378.TEXT, false);
                String tr = m.traitText == null || m.traitText.isEmpty() ? "无特质" : m.traitText;
                text(b, Gen378.progress(ArmyDesk.c, id) + " · " + tr, tx, y + (th + p) * 2, tw, DIM, false);
            } else if (gen != null) {
                text(b, "进攻 " + pct(gen.attack) + " · 防御 " + pct(gen.defense), tx, y + th + p, tw, Army378.TEXT, false);
                text(b, gen.trait == null ? "" : gen.trait, tx, y + (th + p) * 2, tw, DIM, false);
            }
        }
        y += ps + p * 2;

        // 师列表
        List<DivisionModel$Division> divs = members(st, slot);
        shown = divs;
        shownSlot = slot;
        long men = 0, max = 0;
        for (DivisionModel$Division d : divs) {
            men += d.men;
            try {
                max += d.maximum();
            } catch (RuntimeException ignored) {}
        }
        IndustryUi$StockCard.rect(b, px + 1, y, pw - 2, th + p * 2, HEAD);
        text(b, "师团 " + divs.size() + "/" + Command375.ARMY_LIMIT + (divs.size() > Command375.ARMY_LIMIT ? " 超编" : "")
                + " · 人员 " + ManpowerSupport.fmt(men) + " / " + ManpowerSupport.fmt(max), ix, y + p, iw, GOLD, false);
        y += th + p * 3;

        btnH = Math.max(th + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
        btnY = py + ph - p - btnH;
        listTop = y;
        listBottom = btnY - p;
        rowH = th * 2 + p * 3;
        int visible = Math.max(0, (listBottom - listTop) / rowH);
        maxScroll = Math.max(0, divs.size() - visible);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        if (divs.isEmpty()) {
            text(b, "没有师。框选师团后点下方“编入已选”。", ix, y + p, iw, DIM, false);
        }
        for (int i = 0; i < visible && scroll + i < divs.size(); i++) {
            DivisionModel$Division d = divs.get(scroll + i);
            int ry = listTop + i * rowH;
            IndustryUi$StockCard.rect(b, ix, ry, iw, rowH - p, ROW);
            String dn = d.name == null || d.name.isEmpty() ? "师 #" + d.id : d.name;
            String tn = d.template == null || d.template.name == null ? "" : d.template.name;
            text(b, dn, ix + p, ry + p, iw * 3 / 5, Army378.TEXT, false);
            text(b, tn, ix + iw * 3 / 5, ry + p, iw * 2 / 5 - p, DIM, false);
            int mx = 0;
            try {
                mx = d.maximum();
            } catch (RuntimeException ignored) {}
            double str = mx > 0 ? Math.min(1.0, d.men / (double) mx) : 0;
            double org = Math.max(0, Math.min(100, d.stability)) / 100.0;
            int barY = ry + p + th + p / 2, barH = Math.max(3, th / 3), half = (iw - p * 3) / 2;
            bar(b, ix + p, barY, half, barH, str, GOOD);
            bar(b, ix + p * 2 + half, barY, half, barH, org, org < 0.4 ? LOW : GOLD);
        }
        if (maxScroll > 0) {
            text(b, (scroll + 1) + "-" + Math.min(divs.size(), scroll + visible) + " / " + divs.size(), ix, listBottom - th, iw, DIM, true);
        }

        // 按钮：任命将领 / 编入已选（框选了师时）/ 关闭
        picked = Army378Ops.selected(st).size();
        nb = picked > 0 ? 3 : 2;
        bwid = (iw - p * (nb - 1)) / nb;
        button(b, ix, btnY, bwid, btnH, "任命将领");
        if (nb == 3) button(b, ix + bwid + p, btnY, bwid, btnH, "编入已选 " + picked);
        button(b, ix + (bwid + p) * (nb - 1), btnY, bwid, btnH, "关闭");
    }

    private static String pct(double v) {
        return (v >= 0 ? "+" : "") + Math.round(v * 100) + "%";
    }

    private static void bar(SpriteBatch b, int x, int y, int w, int h, double v, Color c) {
        if (w <= 0) return;
        IndustryUi$StockCard.rect(b, x, y, w, h, TRACK);
        int f = (int) Math.round(w * v);
        if (f > 0) IndustryUi$StockCard.rect(b, x, y, f, h, c);
    }

    private static void button(SpriteBatch b, int x, int y, int w, int h, String s) {
        IndustryUi$StockCard.rect(b, x, y, w, h, Army378.EDGE);
        IndustryUi$StockCard.rect(b, x + 1, y + 1, w - 2, h - 2, Army378.BTN);
        UiLayout.text(b, s, x, y + (h - CFG.TEXT_HEIGHT) / 2, w, CFG.TEXT_HEIGHT, Army378.TEXT, true);
    }

    static List<DivisionModel$Division> members(DivisionModel$State st, long slot) {
        List<DivisionModel$Division> out = new ArrayList<DivisionModel$Division>();
        if (st.divisions == null || st.armyMembers == null) return out;
        for (Object o : st.divisions) {
            if (!(o instanceof DivisionModel$Division)) continue;
            DivisionModel$Division d = (DivisionModel$Division) o;
            Object a = st.armyMembers.get(d.id);
            if (a instanceof Long && (Long) a == slot) out.add(d);
        }
        return out;
    }

    private static boolean inside(int x, int y) {
        return pw > 0 && x >= px && x < px + pw && y >= py && y < py + ph;
    }

    static boolean down(int x, int y) {
        if (!inside(x, y)) return false;
        downX = x;
        downY = y;
        dragY = y;
        dragScroll = scroll;
        dragged = false;
        return true;
    }

    static void move(int x, int y) {
        if (Math.abs(y - downY) > CFG.TEXT_HEIGHT / 2) dragged = true;
        if (dragged && rowH > 0 && downY >= listTop && downY < listBottom) {
            scroll = Math.max(0, Math.min(maxScroll, dragScroll - (y - dragY) / rowH));
        }
    }

    static void up(int x, int y) {
        if (dragged) return;
        int p = pad(), ix = px + p * 2, iw = pw - p * 4;
        DivisionModel$State st = ArmyDesk.s;
        if (y >= listTop && y < listBottom && rowH > 0 && x >= ix && x < ix + iw) {
            int i = scroll + (y - listTop) / rowH;
            if (st != null && i >= 0 && i < shown.size()) Army378Ops.divisionMenu(st, shownSlot, shown.get(i));
            return;
        }
        if (y < btnY || y >= btnY + btnH || bwid <= 0) return;
        int k = (x - ix) / (bwid + p);
        if (x < ix || k < 0 || k >= nb) return;
        if (k == 0) {
            ArmyDesk.generals();
        } else if (k == nb - 1) {
            Army378.detail = 0;
        } else if (st != null) {
            Army378Ops.move(st, Army378Ops.selected(st), shownSlot);
        }
    }
}
