package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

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
    static final Color TABON = new Color(0.30f, 0.25f, 0.13f, 0.96f);
    static final Color EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
    static final Color TEXT = new Color(0.92f, 0.90f, 0.84f, 1f);
    static final Color SUB = new Color(0.72f, 0.70f, 0.64f, 1f);
    static final Color RED = new Color(0.95f, 0.35f, 0.30f, 1f);
    static final Color FRONT = new Color(0.40f, 0.70f, 0.95f, 1f);
    static final Color ATTACK = new Color(0.95f, 0.55f, 0.25f, 1f);
    static final Color RUN = new Color(0.45f, 0.85f, 0.40f, 1f);
    static final Color SHADE = new Color(0f, 0f, 0f, 0.62f);

    private static final List<int[]> hits = new ArrayList<int[]>(); // x,y,w,h,kind,arg(组下标)
    private static final List<Long> hitGroup = new ArrayList<Long>();
    private static boolean pressed;
    private static int pressX, pressY, pressIdx = -1;

    private static int pad() {
        return Math.max(3, CFG.PADDING);
    }

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    static Color groupColor(long id) {
        return GROUP[(int) (Math.abs(id - 1) % GROUP.length)];
    }

    private static Command375$State state() {
        try {
            DivisionModel$State st = ArmyDesk.s;
            return st != null && st.command375 instanceof Command375$State ? (Command375$State) st.command375 : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static FormationDockUi$Bounds dock() {
        try {
            FormationDockUi$Bounds bo = FormationDockUi.shown;
            if (bo == null || !bo.current() || FormationDockUi.hide() || ArmyDesk.panel != null) return null;
            if (CountryControl.player(bo.country) < 0 && bo.country != FrontRoster.country()) return null;
            return bo;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 卡片装饰（FormationDockUi.paint 画完每张卡后调用）

    static void decorate(SpriteBatch b, long slot, int x, int y, int h) {
        try {
            DivisionModel$State st = ArmyDesk.s;
            if (st == null) return;
            int w = FormationDockUi.cardWidth(), p = pad();
            Command375$Group g = Command375.groupOfArmy(state(), slot);
            if (g != null) rect(b, x + 1, y + 1, w - 2, Math.max(3, p), groupColor(g.id));
            // 右上：师数 / 24
            int n = Command375.armyDivisions(st, slot);
            String cnt = n + "/" + Command375.ARMY_LIMIT;
            int cw = CFG.frontTextWidth(cnt) + p * 2;
            int cy = y + Math.max(3, p) + 1;
            rect(b, x + w - cw - 2, cy, cw, CFG.TEXT_HEIGHT + p, SHADE);
            text(b, cnt, x + w - cw - 2, cy + p / 2, cw, n > Command375.ARMY_LIMIT ? RED : TEXT, true);
            // 底部：命令状态与进攻倾向
            BattlePlans$Plan plan = null;
            if (st.battlePlans != null)
                for (Object o : st.battlePlans) {
                    BattlePlans$Plan pl = (BattlePlans$Plan) o;
                    if (pl != null && pl.armySlot == slot && !pl.marine) {
                        plan = pl;
                        if (pl.enabled) break;
                    }
                }
            String tag;
            Color c;
            if (plan == null || plan.front == null || plan.front.isEmpty()) {
                tag = "无命令";
                c = SUB;
            } else if (plan.enabled) {
                tag = "执行中";
                c = RUN;
            } else if (plan.goals != null && !plan.goals.isEmpty()) {
                tag = "进攻线";
                c = ATTACK;
            } else {
                tag = "前线";
                c = FRONT;
            }
            String stance = "";
            try {
                if (plan != null && BattlePlans.STANCES != null && plan.stance >= 0 && plan.stance < BattlePlans.STANCES.length)
                    stance = BattlePlans.STANCES[plan.stance];
            } catch (RuntimeException ex) {
                stance = "";
            }
            String line = stance.isEmpty() || plan == null || plan.front == null || plan.front.isEmpty() ? tag : tag + " · " + stance;
            int lh = CFG.TEXT_HEIGHT + p;
            int ly = y + h - lh - 1;
            rect(b, x + 1, ly, w - 2, lh, SHADE);
            rect(b, x + 1, ly, Math.max(3, p), lh, c);
            text(b, line, x + p * 2, ly + p / 2, w - p * 3, c, false);
        } catch (RuntimeException ex) {
            // 不影响原卡片
        }
    }

    // ------------------------------------------------------------------ 集团军群标签（地图上，集团军卡片上方）

    static void draw(SpriteBatch b) {
        hits.clear();
        hitGroup.clear();
        FormationDockUi$Bounds bo = dock();
        if (bo == null) return;
        Command375$State s = state();
        try {
            int p = pad();
            int th = Math.max(CFG.TEXT_HEIGHT + p * 2, CFG.BUTTON_HEIGHT * 3 / 5);
            int y = bo.y - th - p;
            if (y < CFG.BUTTON_HEIGHT) return;
            int x = bo.x, maxX = bo.x + Math.max(bo.width, CFG.GAME_WIDTH / 2);
            List<Command375$Group> gs = s == null ? new ArrayList<Command375$Group>() : s.groups;
            for (int i = 0; i < gs.size(); i++) {
                Command375$Group g = gs.get(i);
                String mn = Command375.generalName(g.marshal);
                String label = g.name + " · " + g.armies.size() + " 军";
                int tw = th + CFG.frontTextWidth(label) + p * 4;
                if (x + tw > maxX) break;
                rect(b, x, y, tw, th, EDGE);
                rect(b, x + 1, y + 1, tw - 2, th - 2, TAB);
                rect(b, x + 1, y + 1, Math.max(3, p), th - 2, groupColor(g.id));
                Generals$General m = g.marshal == null ? null : Generals.get(g.marshal);
                int px = x + Math.max(3, p) + 2;
                if (m != null) {
                    try {
                        ArmySlotPortraits.drawPortrait(b, m, px, y + 2, th - 4, th - 4);
                    } catch (RuntimeException ex) {
                        // 忽略
                    }
                } else {
                    text(b, "帅", px, y + (th - CFG.TEXT_HEIGHT) / 2, th - 4, SUB, true);
                }
                text(b, label, px + th, y + (th - CFG.TEXT_HEIGHT) / 2, tw - th - p * 2, mn.isEmpty() ? SUB : TEXT, false);
                hits.add(new int[] {x, y, tw, th, 1, i});
                hitGroup.add(g.id);
                x += tw + p;
            }
            String add = gs.isEmpty() ? "+ 集团军群（元帅）" : "+";
            int aw = CFG.frontTextWidth(add) + p * 4;
            if (x + aw <= maxX + aw) {
                rect(b, x, y, aw, th, EDGE);
                rect(b, x + 1, y + 1, aw - 2, th - 2, TAB);
                text(b, add, x, y + (th - CFG.TEXT_HEIGHT) / 2, aw, Command375.CMDS.isEmpty() ? SUB : TEXT, true);
                hits.add(new int[] {x, y, aw, th, 2, -1});
                hitGroup.add(-1L);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        b.setColor(Color.WHITE);
    }

    private static int at(int x, int y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            int[] h = hits.get(i);
            if (x >= h[0] && y >= h[1] && x < h[0] + h[2] && y < h[1] + h[3]) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ 触摸（包在 Pick368 外面）

    static boolean down(int x, int y, int ptr) {
        if (Pick368.down(x, y, ptr)) return true;
        if (ptr != 0 || dock() == null) return false;
        int i = at(x, y);
        if (i < 0) return false;
        pressed = true;
        pressIdx = i;
        pressX = x;
        pressY = y;
        return true;
    }

    static boolean move(int x, int y, int ptr) {
        if (Pick368.move(x, y, ptr)) return true;
        if (!pressed) return false;
        if (Math.abs(x - pressX) > pad() * 3 || Math.abs(y - pressY) > pad() * 3) pressIdx = -1;
        return true;
    }

    static boolean up(int x, int y, int ptr) {
        if (Pick368.up(x, y, ptr)) return true;
        if (!pressed) return false;
        pressed = false;
        int i = at(x, y);
        if (i < 0 || i != pressIdx || i >= hits.size()) return true;
        int[] h = hits.get(i);
        long id = hitGroup.get(i);
        try {
            if (h[4] == 1) Command375Ui.group(id);
            else Command375Ui.groups();
        } catch (RuntimeException ex) {
            FieldTouch.note("操作失败：" + ex.getClass().getSimpleName());
        }
        return true;
    }
}
