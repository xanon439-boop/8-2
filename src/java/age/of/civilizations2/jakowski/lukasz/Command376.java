package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * v376：底部集团军栏按 HOI4 排布。
 *  · 集团军卡片上方是一排“集团军群”标签：元帅头像、群名、集团军数，点一下打开该集团军群；最后一格“+ 集团军群”。
 *  · 每张集团军卡片加 HOI4 的信息：顶部集团军群色带、右上“师数/24”（超编变红）、底部命令状态
 *    （无命令 / 前线 / 进攻线 / 执行中）和进攻倾向。
 *  · 命令按钮（前线、进攻线、执行、进攻倾向）沿用点卡片后出现的命令栏。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Command376 {
    private Command376() {}

    static final Color[] GROUP = {
        new Color(0.80f, 0.62f, 0.25f, 1f), new Color(0.35f, 0.62f, 0.85f, 1f), new Color(0.75f, 0.35f, 0.35f, 1f),
        new Color(0.45f, 0.72f, 0.40f, 1f), new Color(0.65f, 0.45f, 0.80f, 1f), new Color(0.85f, 0.55f, 0.30f, 1f)};
    static final Color TAB = new Color(0.10f, 0.10f, 0.09f, 0.92f);
    static final Color EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
    static final Color TEXT = new Color(0.92f, 0.90f, 0.84f, 1f);
    static final Color SUB = new Color(0.72f, 0.70f, 0.64f, 1f);
    static final Color RED = new Color(0.95f, 0.35f, 0.30f, 1f);
    static final Color FRONT = new Color(0.40f, 0.70f, 0.95f, 1f);
    static final Color ATTACK = new Color(0.95f, 0.55f, 0.25f, 1f);
    static final Color RUN = new Color(0.45f, 0.85f, 0.40f, 1f);

    // 群编号自 1 起；0 只用作群目录按钮。
    private static final long DIRECTORY = 0;
    private static final Map<Long,BattlePlans$Plan> plans = new HashMap<Long,BattlePlans$Plan>();
    private static final Map<Long,Command375.Group> groups = new HashMap<Long,Command375.Group>();
    private static final List<TabHit> hits = new ArrayList<TabHit>();
    private static int hitCount;
    private static FormationDockUi$Bounds drawn, pressed;
    private static long pressId;
    private static int pressX, pressY;
    private static boolean cancelled;

    private static final class TabHit {
        int x, y, w, h;
        long id;
        boolean overlaps(int left, int top, int width, int height) {
            return width > 0 && height > 0 && left < x + w && left + width > x &&
                    top < y + h && top + height > y;
        }
        boolean covered() {
            return FormationDockUi.selectionRequested && overlaps(FieldTouch.barLeft, FieldTouch.barTop,
                    FieldTouch.barWidth, FieldTouch.barHeight) ||
                    Outline340.shown && overlaps(Outline340.x, Outline340.y, Outline340.w, Outline340.h) ||
                    FormationDockUi.railCovered(x, y, w, h);
        }
        boolean contains(int px, int py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private static int pad() { return Math.max(3, CFG.PADDING); }

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        if (w > 0) UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    static Color groupColor(long id) {
        return GROUP[(int)((id % GROUP.length + GROUP.length - 1) % GROUP.length)];
    }

    private static Command375.State state() {
        DivisionModel$State st = ArmyDesk.s;
        return st != null && st.command375 instanceof Command375.State ? (Command375.State)st.command375 : null;
    }

    static void prepareCards() {
        plans.clear();
        groups.clear();
        DivisionModel$State st = ArmyDesk.s;
        if (st == null) return;
        try {
            if (st.battlePlans != null) for (Object o : st.battlePlans) {
                if (!(o instanceof BattlePlans$Plan)) continue;
                BattlePlans$Plan pl = (BattlePlans$Plan)o;
                if (pl.marine) continue;
                BattlePlans$Plan old = plans.get(pl.armySlot);
                if (old == null || !old.enabled) plans.put(pl.armySlot, pl);
            }
            Command375.State cs = state();
            if (cs != null && cs.groups != null) for (Command375.Group g : cs.groups) {
                if (g != null && g.armies != null) for (Long slot : g.armies)
                    if (slot != null && !groups.containsKey(slot)) groups.put(slot, g);
            }
        } catch (java.util.ConcurrentModificationException ex) {
            // 本帧不用半份快照；下一帧重取。
            plans.clear();
            groups.clear();
        }
    }

    static void drawCard(SpriteBatch b, long slot, int x, int y, int h) {
        int w = FormationDockUi.cardWidth(), p = pad(), font = CFG.TEXT_HEIGHT;
        if (w < 2 || h < 2) return;
        ArmyDesk.box(b, x, y, w, h, ArmyDesk.slot == slot ? ArmyDesk.bar : ArmyDesk.base, "");
        Command375.Group group = groups.get(slot);
        Color stripe = group != null ? groupColor(group.id) : slot >= 0 ? ArmyDesk.color(slot) : SUB;
        rect(b, x + 1, y + 1, w - 2, 2, stripe);
        int contentH = h - 5;
        if (contentH < 1) return;
        int ph = contentH, pw = Math.min(w / 4, Math.max(1, ph * 232 / 308));
        DivisionModel$State st = ArmyDesk.s;
        Generals$General general = st == null || st.armySlots == null ? null : ArmyDesk.general(slot);
        ArmySlotPortraits.drawPortrait(b, general, x + 2, y + 3, pw, ph);
        int left = x + 2 + pw + p, area = x + w - p - left;
        String title = general == null || general.name == null || general.name.isEmpty() ?
                (slot == 0 || st != null && st.armyNumbers != null && st.armyNumbers.containsKey(slot) ? ArmyDesk.group(slot) : "待编组") : general.name;
        int units = CommandStrength376a.count(st, slot);
        String number = units + "/" + Command375.ARMY_LIMIT;
        int cw = Math.min(area, CFG.frontTextWidth(number));
        int top = y + 3;
        boolean twoLines = contentH >= 2 * font;
        if (!twoLines) top += (contentH - font) / 2;
        text(b, title, left, top, area - cw - p, TEXT, false);
        text(b, number, x + w - p - cw, top, cw, units > Command375.ARMY_LIMIT ? RED : TEXT, true);
        if (twoLines) {
            BattlePlans$Plan plan = plans.get(slot);
            String status;
            Color color;
            if (plan == null || plan.front == null || plan.front.isEmpty()) { status = "无命令"; color = SUB; }
            else if (plan.enabled) { status = "执行中"; color = RUN; }
            else if (plan.goals != null && !plan.goals.isEmpty()) { status = "进攻线"; color = ATTACK; }
            else { status = "前线"; color = FRONT; }
            if (plan != null && plan.front != null && !plan.front.isEmpty() && BattlePlans.STANCES != null &&
                    plan.stance >= 0 && plan.stance < BattlePlans.STANCES.length)
                status += " · " + BattlePlans.STANCES[plan.stance];
            text(b, status, left, y + h - font - 2, area, color, false);
        }
        b.setColor(Color.WHITE);
    }

    private static FormationDockUi$Bounds dock() {
        FormationDockUi$Bounds bo = FormationDockUi.shown;
        if (bo == null || !bo.current() || ArmyDesk.panel != null || bo.country <= 0 || DivisionStackPopup.showing274()) return null;
        return bo;
    }

    private static void remember(int x, int y, int w, int h, long id) {
        if (hitCount == hits.size()) hits.add(new TabHit());
        TabHit t = hits.get(hitCount++);
        t.x=x; t.y=y; t.w=w; t.h=h; t.id=id;
    }

    // obstacles 按左边缘排序，只取标签高度内最长一段连续空间。
    static long gap(int lo, int hi, int top, int bottom, List obstacles) {
        int x = lo, best = lo, width = 0;
        for (Object o : obstacles) {
            FormationDockUi$Obstacle ob = (FormationDockUi$Obstacle)o;
            if (ob.bottom <= top || ob.top >= bottom || ob.right <= x) continue;
            if (ob.left >= hi) break;
            if (ob.left - x > width) { best = x; width = ob.left - x; }
            x = Math.min(hi, Math.max(x, ob.right));
            if (x == hi) break;
        }
        if (hi - x > width) { best = x; width = hi - x; }
        return ((long)best << 32) | (width & 0xffffffffL);
    }

    private static void addHudRect(List<FormationDockUi$Obstacle> blocked, int top, int bottom,
            int x, int y, int w, int h) {
        if (w <= 0 || h <= 0 || y >= bottom || y + h <= top) return;
        int i = 0;
        while (i < blocked.size() && blocked.get(i).left <= x) i++;
        blocked.add(i, new FormationDockUi$Obstacle(x,x+w,y,y+h));
    }

    static void draw(SpriteBatch b) {
        hitCount = 0;
        drawn = null;
        FormationDockUi$Bounds bo = dock();
        if (bo == null) return;
        int p = pad(), th = Math.max(CFG.TEXT_HEIGHT + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
        int y = bo.y - th - p;
        int lo = Math.max(bo.x, Math.max(0, AoCGame.LEFT) + p);
        int hi = Math.min(CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p,
                lo + Math.max(bo.rowWidth(), CFG.GAME_WIDTH / 2));
        if (y < CFG.BUTTON_HEIGHT || hi <= lo) return;
        try {
            List<FormationDockUi$Obstacle> blocked = FormationDockUi.obstacles(y, y + th, false);
            if (FormationDockUi.selectionRequested)
                addHudRect(blocked,y,y+th,FieldTouch.barLeft,FieldTouch.barTop,FieldTouch.barWidth,FieldTouch.barHeight);
            if (Outline340.shown)
                addHudRect(blocked,y,y+th,Outline340.x,Outline340.y,Outline340.w,Outline340.h);
            long span = gap(lo, hi, y, y + th, blocked);
            int x = (int)(span >> 32), room = (int)span;
            int addW = Math.max(th, CFG.frontTextWidth("+") + 2*p);
            if (room < addW) return;
            Command375.State s = state();
            int end = x + room;
            if (s != null && s.groups != null) for (Command375.Group g : s.groups) {
                if (g == null || g.id <= 0) continue;
                int live = CommandStrength376a.liveArmies(ArmyDesk.s, g);
                String label = g.name + " · " + live + " 军";
                int tw = th + CFG.frontTextWidth(label) + p * 4;
                if (x + tw + p + addW > end) break;
                rect(b, x, y, tw, th, EDGE);
                rect(b, x + 1, y + 1, tw - 2, th - 2, TAB);
                rect(b, x + 1, y + 1, p, th - 2, groupColor(g.id));
                Generals$General m = g.marshal == null ? null : Generals.get(g.marshal);
                int px = x + p + 2;
                if (m == null) text(b, "帅", px, y + (th-CFG.TEXT_HEIGHT)/2, th-4, SUB, true);
                else ArmySlotPortraits.drawPortrait(b, m, px, y+2, th-4, th-4);
                text(b, label, px + th, y+(th-CFG.TEXT_HEIGHT)/2, tw-th-2*p, TEXT, false);
                remember(x,y,tw,th,g.id);
                x += tw+p;
            }
            String add = hitCount == 0 && (s == null || s.groups == null || s.groups.isEmpty()) ? "+ 集团军群（元帅）" : "+";
            int aw = Math.max(addW, CFG.frontTextWidth(add) + p * 3);
            if (aw > end-x) { add = "+"; aw = addW; }
            rect(b,x,y,aw,th,EDGE);
            rect(b,x+1,y+1,aw-2,th-2,TAB);
            text(b,add,x,y+(th-CFG.TEXT_HEIGHT)/2,aw,TEXT,true);
            remember(x,y,aw,th,DIRECTORY);
            drawn = bo;
        } catch (RuntimeException ex) {
            hitCount = 0;
        } finally {
            b.setColor(Color.WHITE);
        }
    }

    private static TabHit at(int x, int y) {
        for (int i = 0; i < hitCount; i++) if (hits.get(i).contains(x,y)) return hits.get(i);
        return null;
    }

    static boolean down(int x, int y, int ptr) {
        if (Pick368.down(x,y,ptr)) return true;
        if (pressed != null) {
            if (ptr != 0) { cancelled = true; return true; }
            // 系统取消后可能没有 up；新的主指按下替代旧手势。
            pressed = null;
        }
        if (ptr != 0 || drawn == null || drawn != dock()) return false;
        TabHit hit = at(x,y);
        if (hit == null || !FormationDockUi.mapAvailable() ||
                hit.covered()) return false;
        pressed = drawn;
        pressId = hit.id;
        pressX = x; pressY = y;
        cancelled = false;
        return true;
    }

    static boolean pinch() {
        if (Pick368.pinch()) return true;
        if (pressed == null) return false;
        cancelled = true;
        return true;
    }

    static boolean move(int x, int y, int ptr) {
        if (Pick368.move(x,y,ptr)) return true;
        if (pressed == null) return false;
        if (ptr != 0 || Math.abs(x-pressX) > pad()*3 || Math.abs(y-pressY) > pad()*3) cancelled = true;
        return true;
    }

    static boolean up(int x, int y, int ptr) {
        if (Pick368.up(x,y,ptr)) return true;
        if (pressed == null) return false;
        if (ptr != 0) { cancelled = true; return true; }
        FormationDockUi$Bounds owner = pressed;
        pressed = null;
        TabHit hit = at(x,y);
        if (cancelled || owner != drawn || owner != dock() || hit == null || hit.id != pressId ||
                Math.abs(x-pressX) > pad()*3 || Math.abs(y-pressY) > pad()*3 ||
                !FormationDockUi.mapAvailable() || hit.covered()) return true;
        if (pressId == DIRECTORY) Command375Ui.groups();
        else {
            Command375.State s = state();
            if (s != null && s.groups != null) for (Command375.Group g : s.groups)
                if (g != null && g.id == pressId) { Command375Ui.group(pressId); break; }
        }
        return true;
    }
}
