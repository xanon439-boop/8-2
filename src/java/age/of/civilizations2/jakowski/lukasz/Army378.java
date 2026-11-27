package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

/** 地图底栏和打开的集团军操作台各自提供本帧实际使用的卡片坐标。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Army378 {
    private Army378() {}

    static final Color BTN = new Color(0.16f, 0.17f, 0.14f, 0.94f);
    static final Color BTN_ON = new Color(0.34f, 0.29f, 0.15f, 0.97f);
    static final Color EDGE = new Color(0.62f, 0.53f, 0.30f, 0.95f);
    static final Color TEXT = new Color(0.93f, 0.89f, 0.76f, 1f);
    static final Color SHADE = new Color(0f, 0f, 0f, 0.66f);

    static int dockLeft, dockRight, dockTop;
    private static int selectedX, bn, bh, extra, detailBottom, tipX, tipY, tipW;
    private static final int[] bx = new int[16], by = new int[16], bw = new int[16];
    private static final String[] labels = new String[16], actions = new String[16];
    private static String hint;
    static int pressed = -1;
    static long detail;
    private static boolean selectionPainted, published;
    private static DivisionUi$Panel owner;
    private static DivisionModel$State state;
    private static Object game;
    private static long slot;
    private static int turn, mode;
    private static boolean idle, roster;

    private static int pad() { return Math.max(3, CFG.PADDING); }
    static int rowH() { return Math.max(CFG.TEXT_HEIGHT + pad() * 2, CFG.BUTTON_HEIGHT * 3 / 5); }

    static void beginFrame() {
        if (owner != ArmyDesk.panel || state != ArmyDesk.s || game != CFG.game) {
            owner = null;
            state = null;
            game = null;
            detail = 0;
        }
        Army378Detail.invalidateFrame();
        selectedX = dockLeft = dockRight = dockTop = -1;
        selectionPainted = published = false;
        bn = 0;
        hint = null;
    }

    static void mapBounds(FormationDockUi$Placement p) {
        if (p == null) return;
        dockLeft = p.x;
        dockRight = p.x + p.width * p.count + p.addWidth;
        dockTop = p.y;
    }

    // 原地图绘制挂钩。mapBounds 同时包含“新建”按钮和没有集团军的空栏。
    static void card(SpriteBatch b, long id, int x, int y, int h) {
        Army379.card(b, id, x, y, h);
        if (id == ArmyDesk.slot) selectedX = x;
    }

    // 操作台自己的卡片。画线时原生会隐藏这些卡片，命令行使用操作台底边定位。
    static void deskCard(SpriteBatch b, long id, int x, int y, int h) {
        if (dockLeft < 0 || x < dockLeft) dockLeft = x;
        dockRight = Math.max(dockRight, x + ArmyDesk.cardW());
        if (dockTop < 0 || y < dockTop) dockTop = y;
        if (id == ArmyDesk.slot) selectedX = x;
    }

    static boolean owns() {
        try {
            return ArmyDesk.panel != null && ArmyDesk.split == null && !DivisionStackPopup.showing274()
                    && (OrderMenu.active == null || !OrderMenu.active.open) && ArmyDesk.active()
                    && CFG.menuManager != null && !FormationDockUi.modalExcept378(CFG.menuManager, ArmyDesk.panel);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    static boolean commandView() {
        return ArmyDesk.mode == 0 && !ArmyDesk.idle && !ArmyDesk.roster && ArmyDesk.slot != 0;
    }

    static boolean sameView() {
        return owner != null && owner == ArmyDesk.panel && state == ArmyDesk.s && game == CFG.game
                && slot == ArmyDesk.slot && turn == Game_Calendar.TURN_ID && mode == ArmyDesk.mode
                && idle == ArmyDesk.idle && roster == ArmyDesk.roster;
    }

    static boolean inputReady() { return published && bn > 0 && sameView() && owns(); }
    static boolean detailVisible() { return detail != 0 && inputReady() && Army378Detail.visible(); }
    static boolean detailTouchAt(int x, int y) {
        return detailVisible() && pointAvailable(x, y);
    }
    static int toolY(int nativeY) { return bn > 0 && sameView() ? -100000 : nativeY; }

    private static void block(List<FormationDockUi$Obstacle> list, int x, int y, int w, int h, int top, int bottom) {
        if (w <= 0 || h <= 0 || y >= bottom || y + h <= top) return;
        int i = 0;
        while (i < list.size() && list.get(i).left <= x) i++;
        list.add(i, new FormationDockUi$Obstacle(x, x+w, y, y+h));
    }

    private static long gap(int top, int bottom, boolean avoidSelection) {
        int left = Math.max(0, AoCGame.LEFT) + pad(), right = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - pad();
        if (top < CFG.BUTTON_HEIGHT || right <= left) return 0;
        List<FormationDockUi$Obstacle> obstacles =
                FormationDockUi.obstaclesExcept378(top, bottom, false, ArmyDesk.panel);
        if (selectionPainted && avoidSelection)
            block(obstacles, FieldTouch.barLeft, FieldTouch.barTop, FieldTouch.barWidth, FieldTouch.barHeight, top, bottom);
        if (Outline340.shown) block(obstacles, Outline340.x, Outline340.y, Outline340.w, Outline340.h, top, bottom);
        return Command376.gap(left, right, top, bottom, obstacles);
    }

    // 整行放不下时换到两行。两行也容不下就交还给原生工具栏。
    private static boolean layout(int bottom, int total, int rows) {
        int p = pad(), top = bottom - bh * rows - p * (rows-1);
        long room = gap(top, bottom, true);
        int left = (int)(room >> 32), width = (int)room;
        if (width <= 0) return false;
        int row = 0, start = 0, used = 0;
        for (int i = 0; i <= total; i++) {
            if (i < total && bw[i] > width) return false;
            if (i == total || i > start && used + p + bw[i] > width) {
                if (row >= rows) return false;
                int anchor = selectedX >= 0 ? selectedX : left + (width - used) / 2;
                int x = Math.max(left, Math.min(anchor, left + width - used));
                for (int j = start; j < i; j++) {
                    bx[j] = x; by[j] = top + row * (bh + p);
                    x += bw[j] + p;
                }
                start = i; used = 0; row++;
            }
            if (i < total) used += (i > start ? p : 0) + bw[i];
        }
        detailBottom = top;
        return true;
    }

    static void prepareDesk() {
        Army379.publishDesk();
        bn = 0;
        if (!owns()) { detail = 0; return; }
        try {
            if (owner != ArmyDesk.panel || state != ArmyDesk.s || game != CFG.game ||
                    detail != ArmyDesk.slot || !commandView()) detail = 0;
            owner = ArmyDesk.panel; state = ArmyDesk.s; game = CFG.game; slot = ArmyDesk.slot;
            mode = ArmyDesk.mode; turn = Game_Calendar.TURN_ID; idle = ArmyDesk.idle; roster = ArmyDesk.roster;
            extra = commandView() ? 1 : 0;
            int total = ArmyDesk.buttons() + extra;
            if (total < 1 || total > bx.length) return;
            bh = rowH();
            for (int i = 0; i < total; i++) {
                String raw = i < extra ? "详情" : ArmyDesk.action(i - extra);
                actions[i] = raw;
                String s = raw == null ? "" : raw;
                if (s.equals("返回地图")) s = "返回";
                else if (s.equals("解散集团军")) s = "解散";
                else if (s.startsWith("撤销 #")) s = "撤销";
                labels[i] = s;
                bw[i] = Math.max(bh, CFG.frontTextWidth(s) + pad()*4);
            }
            int bottom = (dockTop >= 0 ? dockTop : ArmyDesk.bottom()) - pad();
            if (!layout(bottom, total, 1) && !layout(bottom, total, 2)) return;
            hint = tip();
            if (hint != null && !hint.isEmpty()) {
                int y = detailBottom - bh - pad();
                long span = gap(y, y + bh, true);
                int x = (int)(span >> 32), width = (int)span;
                if (width < CFG.frontTextWidth(hint) + 4*pad()) {
                    if (ArmyDesk.drawing()) return;
                    hint = null;
                } else {
                    tipW = CFG.frontTextWidth(hint) + 4*pad();
                    tipX = Math.max(x, Math.min(bx[0], x + width - tipW));
                    tipY = y;
                    detailBottom = y;
                }
            }
            if (selectionPainted && FieldTouch.barTop >= CFG.BUTTON_HEIGHT)
                detailBottom = Math.min(detailBottom, FieldTouch.barTop);
            bn = total;
        } catch (RuntimeException ex) { bn = 0; }
    }

    static void draw(SpriteBatch b) {
        if (bn == 0 || !sameView() || !owns()) {
            bn = 0; published = false; detail = 0;
            return;
        }
        try {
            for (int i=0; i < bn; i++) {
                IndustryUi$StockCard.rect(b,bx[i],by[i],bw[i],bh,EDGE);
                IndustryUi$StockCard.rect(b,bx[i]+1,by[i]+1,bw[i]-2,bh-2,i==pressed || lit(i) ? BTN_ON : BTN);
                UiLayout.text(b,labels[i],bx[i],by[i]+(bh-CFG.TEXT_HEIGHT)/2,bw[i],CFG.TEXT_HEIGHT,TEXT,true);
            }
            if (hint != null && !hint.isEmpty()) {
                IndustryUi$StockCard.rect(b,tipX,tipY,tipW,bh,SHADE);
                UiLayout.text(b,hint,tipX+2*pad(),tipY+(bh-CFG.TEXT_HEIGHT)/2,tipW-4*pad(),CFG.TEXT_HEIGHT,TEXT,false);
            }
            if (detail != 0) Army378Detail.draw(b, detail, detailBottom);
            published = true;
        } catch (RuntimeException ex) { bn = 0; published = false; detail = 0; }
        finally { b.setColor(Color.WHITE); }
    }

    private static boolean lit(int i) {
        int k = i - extra;
        if (k < 0) return detail != 0;
        return k == 3 && (ArmyDesk.idle || ArmyDesk.pan) || k == 2 && ArmyDesk.drawing();
    }

    private static String tip() {
        if (ArmyDesk.mode == 0 && ArmyDesk.roster) return null;
        if (ArmyDesk.mode == 0) return TouchCommand.status();
        return TouchCommand.hint(ArmyDesk.pan ? "拖动地图 · 点继续划线接着画" : ArmyDesk.instruction());
    }

    static int hit(int x, int y) {
        if (!inputReady()) return -1;
        for (int i=0; i<bn; i++)
            if (inside(x,y,bx[i],by[i],bw[i],bh)) return pointAvailable(x,y) ? i : -1;
        return -1;
    }

    private static boolean pointAvailable(int x, int y) {
        if (Outline340.shown && inside(x,y,Outline340.x,Outline340.y,Outline340.w,Outline340.h)) return false;
        if (selectionPainted && inside(x,y,FieldTouch.barLeft,FieldTouch.barTop,FieldTouch.barWidth,FieldTouch.barHeight)) return false;
        List<FormationDockUi$Obstacle> obstacles = FormationDockUi.obstaclesExcept378(y,y+1,false,ArmyDesk.panel);
        for (FormationDockUi$Obstacle o : obstacles)
            if (x >= o.left && x < o.right && y >= o.top && y < o.bottom) return false;
        return true;
    }

    private static boolean inside(int x,int y,int left,int top,int w,int h) {
        return x>=left && x<left+w && y>=top && y<top+h;
    }

    static int actionKey(int i) { return i - extra; }
    static String actionLabel(int i) {
        if (i < 0 || i >= bn) return null;
        if (i < extra) return commandView() ? "详情" : null;
        return i-extra < ArmyDesk.buttons() ? ArmyDesk.action(i-extra) : null;
    }
    static String paintedLabel(int i) { return i >= 0 && i < bn ? actions[i] : null; }

    static void tap(int i) {
        if (i < extra) {
            if (detail == 0 && !Army378Detail.fits(detailBottom)) {
                FieldTouch.note("可用高度不足，无法展开集团军详情");
                return;
            }
            detail = detail != 0 ? 0 : ArmyDesk.slot;
        } else ArmyDesk.actionTap(i - extra);
    }

    static boolean down(int x, int y, int p) { return Army379.down(x,y,p) || Army378Input.down(x,y,p); }
    static boolean move(int x, int y, int p) { return Army379.move(x,y,p) || Army378Input.move(x,y,p); }
    static boolean up(int x, int y, int p) { return Army379.up(x,y,p) || Army378Input.up(x,y,p); }
    static boolean pinch() { return Army378Input.pinch(); }

    static void placeBar() {
        selectionPainted = FieldTouch.barWidth > 0 && FieldTouch.barHeight > 0;
        if (selectionPainted) Army379.barSeen();
        if (!selectionPainted) return;
        try {
            int p=pad(), w=FieldTouch.barWidth, h=FieldTouch.barHeight;
            boolean desk = ArmyDesk.panel != null && owns();
            int top = dockTop;
            if (desk) top = ArmyDesk.bottom() - ArmyDesk.h();
            if (top < 0) return;
            int y = top - rowH() - p*2 - h;
            if (desk) y -= 2*(rowH()+p);
            long room = gap(y,y+h,false);
            if ((int)room < w) return;
            int left=(int)(room>>32), width=(int)room;
            int preferred = !desk && dockRight-dockLeft >= w ? (dockLeft+dockRight-w)/2 : left+(width-w)/2;
            FieldTouch.barLeft=Math.max(left,Math.min(preferred,left+width-w));
            FieldTouch.barTop=y;
        } catch (RuntimeException ignored) {}
    }
}
