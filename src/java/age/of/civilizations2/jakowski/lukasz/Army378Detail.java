package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.IdentityHashMap;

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

    private static int px, py, pw, ph, listTop, rowH, btnY, btnH, rows, firstRow, scroll, maxScroll, nb, bwid;
    private static int downX, downY, dragScroll, downButton;
    private static boolean painted, dragged, listDrag;
    private static long shownSlot, downSlot;
    private static Object shownGame;
    private static DivisionModel$State shownState, downState;
    private static DivisionModel$Division downDivision;
    private static Object downSelection;
    private static Map bindings;
    private static int revision;
    private static final List<Long> memberIds = new ArrayList<Long>();
    private static final List<DivisionModel$Division> shown = new ArrayList<DivisionModel$Division>();
    private static final Map<DivisionModel$Template,Integer> capacities = new IdentityHashMap<DivisionModel$Template,Integer>();

    static void invalidateFrame() {
        painted = false;
        if (shownState != null && (Army378.detail == 0 || shownGame != CFG.game || shownState != ArmyDesk.s)) {
            shownState = null;
            shownGame = null;
            bindings = null;
            downState = null;
            downDivision = null;
            downSelection = null;
            memberIds.clear();
            shown.clear();
            capacities.clear();
        }
    }

    static boolean visible() {
        return painted && shownGame == CFG.game && shownState == ArmyDesk.s
                && shownSlot == ArmyDesk.slot && shownSlot == Army378.detail;
    }

    static boolean fits(int bottomLimit) {
        int p = pad(), th = CFG.TEXT_HEIGHT;
        int top = Math.max(CFG.BUTTON_HEIGHT * 2, CFG.GAME_HEIGHT / 7);
        int button = Math.max(th + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
        int height = bottomLimit - th - p * 5 - top;
        return height >= (th + p * 3) * 2 + th * 2 + p * 6 + button;
    }

    private static int pad() {
        return Math.max(3, CFG.PADDING);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        if (w > 0 && s != null) UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    static void draw(SpriteBatch b, long slot, int bottomLimit) {
        DivisionModel$State st = ArmyDesk.s;
        painted = false;
        if (st == null || st.armySlots == null || !st.armySlots.containsKey(slot) || !fits(bottomLimit)) return;
        int p = pad(), th = CFG.TEXT_HEIGHT;
        px = Math.max(0, AoCGame.LEFT) + p;
        py = Math.max(CFG.BUTTON_HEIGHT * 2, CFG.GAME_HEIGHT / 7);
        pw = Math.min(Math.max(CFG.GAME_WIDTH * 3 / 10, th * 16), CFG.GAME_WIDTH / 2);
        ph = bottomLimit - p * 2 - th - p * 3 - py;
        btnH = Math.max(th + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
        btnY = py + ph - p - btnH;
        rowH = th * 2 + p * 3;
        updateMembers(st, slot);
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
        int ps = th * 3 + p * 2;
        if (btnY - p - y >= ps + p * 2 + th + p * 3 + rowH) {
            Object gid = st.armySlots.get(slot);
            String id = gid instanceof String ? (String) gid : "";
            Generals$General gen = id.isEmpty() ? null : Gen378.general(ArmyDesk.c, id);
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
                Command375.Cmd m = Gen378.command(ArmyDesk.c, id);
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
        }
        // 师列表
        long men = 0, max = 0;
        capacities.clear();
        for (int i = 0; i < shown.size(); i++) {
            DivisionModel$Division d = shown.get(i);
            men += d.men;
            max += maximum(d);
        }
        IndustryUi$StockCard.rect(b, px + 1, y, pw - 2, th + p * 2, HEAD);
        text(b, "师团 " + shown.size() + "/" + Command375.ARMY_LIMIT + (shown.size() > Command375.ARMY_LIMIT ? " 超编" : "")
                + " · 人员 " + ManpowerSupport.fmt(men) + " / " + ManpowerSupport.fmt(max), ix, y + p, iw, GOLD, false);
        y += th + p * 3;

        listTop = y;
        int listBottom = btnY - p;
        int height = listBottom - listTop;
        int visibleRows = height / rowH;
        boolean footer = shown.size() > visibleRows && height >= rowH + th + p;
        if (footer) visibleRows = (height - th - p) / rowH;
        maxScroll = Math.max(0, shown.size() - visibleRows);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        firstRow = scroll;
        rows = Math.min(visibleRows, shown.size() - firstRow);
        if (shown.isEmpty()) {
            text(b, "没有师。框选师团后点下方“编入已选”。", ix, y + p, iw, DIM, false);
        }
        for (int i = 0; i < rows; i++) {
            DivisionModel$Division d = shown.get(scroll + i);
            int ry = listTop + i * rowH;
            IndustryUi$StockCard.rect(b, ix, ry, iw, rowH - p, ROW);
            String dn = d.name == null || d.name.isEmpty() ? "师 #" + d.id : d.name;
            String tn = d.template == null || d.template.name == null ? "" : d.template.name;
            text(b, dn, ix + p, ry + p, iw * 3 / 5, Army378.TEXT, false);
            text(b, tn, ix + iw * 3 / 5, ry + p, iw * 2 / 5 - p, DIM, false);
            int mx = maximum(d);
            double str = mx > 0 ? Math.min(1.0, d.men / (double) mx) : 0;
            double cap = d.template == null ? 0 : d.cap();
            double org = cap > 0 ? Math.max(0, Math.min(1, d.stability / cap)) : 0;
            int barY = ry + p + th + p / 2, barH = Math.max(3, th / 3), half = (iw - p * 3) / 2;
            bar(b, ix + p, barY, half, barH, str, GOOD);
            bar(b, ix + p * 2 + half, barY, half, barH, org, org < 0.4 ? LOW : GOLD);
        }
        if (footer) {
            text(b, (scroll + 1) + "-" + Math.min(shown.size(), scroll + rows) + " / " + shown.size(), ix, listBottom - th, iw, DIM, true);
        }

        // 按钮：任命将领 / 编入已选（框选了师时）/ 关闭
        int picked = Army378Ops.selectedCount(st, slot);
        nb = picked > 0 ? 3 : 2;
        bwid = (iw - p * (nb - 1)) / nb;
        button(b, ix, btnY, bwid, btnH, "任命将领");
        if (nb == 3) button(b, ix + bwid + p, btnY, bwid, btnH, "编入已选 " + picked);
        button(b, ix + (bwid + p) * (nb - 1), btnY, bwid, btnH, "关闭");
        painted = true;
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

    private static int maximum(DivisionModel$Division d) {
        if (d.template == null) return 0;
        Integer cached = capacities.get(d.template);
        if (cached != null) return cached;
        int n = d.maximum();
        capacities.put(d.template, n);
        return n;
    }

    private static void updateMembers(DivisionModel$State st, long slot) {
        boolean changed = shownGame != CFG.game || st != shownState || shownSlot != slot;
        if (changed) scroll = 0;
        shownGame = CFG.game;
        shownState = st;
        shownSlot = slot;
        CommandStrength376a.upgrade(st);
        Map map = st.armyMembers;
        CommandStrength376a$Members tracked = map instanceof CommandStrength376a$Members ? (CommandStrength376a$Members) map : null;
        if (changed || map != bindings || (map != null && (tracked == null || revision != tracked.revision378a))) {
            memberIds.clear();
            if (map != null) {
                synchronized (map) {
                    for (Object o : map.entrySet()) {
                        Map.Entry e = (Map.Entry) o;
                        if (e.getKey() instanceof Long && e.getValue() instanceof Long
                                && ((Long) e.getValue()).longValue() == slot) memberIds.add((Long) e.getKey());
                    }
                    if (tracked != null) revision = tracked.revision378a;
                }
                Collections.sort(memberIds);
            }
            bindings = map;
        }
        shown.clear();
        for (int i = 0; i < memberIds.size(); i++) {
            DivisionModel$Division d = DivisionModel.find(st, memberIds.get(i));
            if (d != null) shown.add(d);
        }
    }

    private static DivisionModel$Division rowAt(int x, int y) {
        int p = pad();
        if (x < px + p * 2 || x >= px + pw - p * 2 || y < listTop || y >= listTop + rows * rowH) return null;
        int offset = y - listTop;
        if (offset % rowH >= rowH - p) return null;
        return shown.get(firstRow + offset / rowH);
    }

    private static int buttonAt(int x, int y) {
        if (y < btnY || y >= btnY + btnH) return -1;
        int p = pad(), offset = x - px - p * 2;
        if (offset < 0 || bwid <= 0) return -1;
        int i = offset / (bwid + p);
        if (i >= nb || offset % (bwid + p) >= bwid) return -1;
        return i == 0 ? 0 : i == nb - 1 ? 2 : 1;
    }

    static boolean down(int x, int y) {
        if (!visible() || x < px || x >= px + pw || y < py || y >= py + ph) return false;
        downX = x;
        downY = y;
        dragScroll = scroll;
        dragged = false;
        listDrag = y >= listTop && y < btnY - pad();
        downState = shownState;
        downSlot = shownSlot;
        downDivision = rowAt(x, y);
        downButton = buttonAt(x, y);
        downSelection = downButton == 1 ? Army378Ops.fromDesk() : null;
        return true;
    }

    static void move(int x, int y) {
        int slop = Math.max(3, Math.max(pad() * 2, CFG.TEXT_HEIGHT / 2));
        if (Math.abs(x - downX) > slop || Math.abs(y - downY) > slop) dragged = true;
        if (dragged && listDrag && rowH > 0 && Math.abs(y - downY) > slop) {
            scroll = Math.max(0, Math.min(maxScroll, dragScroll - (y - downY) / rowH));
        }
    }

    static void up(int x, int y) {
        move(x, y);
        if (dragged || !visible() || downState != shownState || downSlot != shownSlot) return;
        DivisionModel$State st = shownState;
        if (downDivision != null && rowAt(x, y) == downDivision
                && DivisionModel.find(st, downDivision.id) == downDivision
                && Long.valueOf(shownSlot).equals(st.armyMembers.get(downDivision.id))) {
            Army378Ops.divisionMenu(st, shownSlot, downDivision);
        } else if (downButton >= 0 && downButton == buttonAt(x, y)) {
            if (downButton == 0) ArmyDesk.generals();
            else if (downButton == 2) Army378.detail = 0;
            else if (downSelection != null && downSelection == Army378Ops.fromDesk()) Army378Ops.moveSelected(st, shownSlot);
        }
    }
}
