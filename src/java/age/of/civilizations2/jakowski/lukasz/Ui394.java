package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * v394：美化第二批。
 *  3. 战线与箭头：所有计划线（前线、进攻箭头、行军线）改成 HOI4 式粗线：深色描边 + 本色主体 + 中线高光。
 *  6. 兵牌：每个兵牌加深色外框和底部投影，像一张立起来的牌。
 *  5. 界面皮肤：模组面板改成深钢灰底、暗金高亮，按钮带上亮下暗的斜面和暗金描边。
 *  7. 通知栏：屏幕右侧一列提醒卡片（底部提示同时进这里），12 秒后淡出，点一下关掉。
 * 11. 主菜单：四周压暗的暗角，左下角“文明时代2 · 1936 钢铁年代”标题。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Ui394 {
    private Ui394() {}

    static final Color DARK = new Color(0.05f, 0.05f, 0.04f, 0.62f);
    static final Color GOLD = new Color(0.78f, 0.62f, 0.28f, 0.95f);
    static final Color HI = new Color(1f, 1f, 1f, 0.14f);
    static final Color LO = new Color(0f, 0f, 0f, 0.38f);
    private static final Color tmp1 = new Color(), tmp2 = new Color();
    private static boolean skinned;

    // ------------------------------------------------------------ 3：计划线

    /** 替代 BattlePlans.segment（原方法改名 segment0）。 */
    static void segment(SpriteBatch b, int x1, int y1, int x2, int y2, int w, Color c) {
        try {
            int ww = Math.max(1, w);
            tmp1.set(0.04f, 0.04f, 0.03f, (c == null ? 1f : c.a) * 0.62f);
            BattlePlans.segment0(b, x1, y1, x2, y2, ww + 4, tmp1);
            BattlePlans.segment0(b, x1, y1, x2, y2, ww + 1, c);
            if (c != null && ww >= 3) {
                tmp2.set(Math.min(1f, c.r * 0.5f + 0.5f), Math.min(1f, c.g * 0.5f + 0.5f), Math.min(1f, c.b * 0.5f + 0.5f), c.a * 0.55f);
                BattlePlans.segment0(b, x1, y1, x2, y2, Math.max(1, ww / 3), tmp2);
            }
        } catch (RuntimeException ex) {
            BattlePlans.segment0(b, x1, y1, x2, y2, w, c);
        }
    }

    // ------------------------------------------------------------ 6：兵牌外框（地图叠加层里调用，投影为透视）

    static void counters(SpriteBatch b) {
        try {
            if (CFG.menuManager == null || !CFG.menuManager.getInGameView()) return;
            int[] box = FrontRoster.unitBoxes;
            int n = Math.min(FrontRoster.unitCount, box == null ? 0 : box.length);
            if (n <= 0) return;
            BitSet screen = UprightCounters.screenBoxes;
            boolean flat = false;
            Color keep = new Color(b.getColor());
            for (int i = 0; i + 5 < n; i += 6) {
                boolean s = screen != null && screen.get(i / 6);
                if (s != flat) {
                    if (s) Tilt381.off(b);
                    else Tilt381.on(b);
                    flat = s;
                }
                int x = box[i], y = box[i + 1], w = box[i + 2], h = box[i + 3];
                if (w <= 0 || h <= 0) continue;
                // 底部投影（相机 y 朝下：y+h 是下沿）
                IndustryUi$StockCard.rect(b, x + 2, y + h, w, 3, LO);
                // 深色外框
                IndustryUi$StockCard.rect(b, x - 1, y - 1, w + 2, 1, DARK);
                IndustryUi$StockCard.rect(b, x - 1, y + h, w + 2, 1, DARK);
                IndustryUi$StockCard.rect(b, x - 1, y, 1, h, DARK);
                IndustryUi$StockCard.rect(b, x + w, y, 1, h, DARK);
            }
            if (flat) Tilt381.on(b);
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }

    // ------------------------------------------------------------ 5：界面皮肤

    /** 每帧调用一次：把模组面板配色换成深钢灰 / 暗金（这些是共享的颜色对象）。 */
    static void skin() {
        if (skinned) return;
        skinned = true;
        try {
            ArmyDesk.base.set(0.115f, 0.118f, 0.112f, 0.95f);
            ArmyDesk.bar.set(0.30f, 0.245f, 0.13f, 0.97f);
            ArmyDesk.gold.set(0.93f, 0.78f, 0.42f, 1f);
            Army378.BTN.set(0.13f, 0.135f, 0.125f, 0.95f);
            Army378.BTN_ON.set(0.36f, 0.29f, 0.14f, 0.97f);
            Army378.EDGE.set(0.66f, 0.54f, 0.27f, 0.95f);
        } catch (RuntimeException ignored) {}
    }

    /** ArmyDesk.box 画完后调用：上亮下暗的斜面 + 暗金描边。 */
    static void bevel(SpriteBatch b, int x, int y, int w, int h) {
        if (w < 4 || h < 4) return;
        try {
            IndustryUi$StockCard.rect(b, x + 1, y + 1, w - 2, 1, HI);
            IndustryUi$StockCard.rect(b, x + 1, y + h - 2, w - 2, 1, LO);
            IndustryUi$StockCard.rect(b, x, y, w, 1, GOLD);
            IndustryUi$StockCard.rect(b, x, y + h - 1, w, 1, GOLD);
            IndustryUi$StockCard.rect(b, x, y, 1, h, GOLD);
            IndustryUi$StockCard.rect(b, x + w - 1, y, 1, h, GOLD);
        } catch (RuntimeException ignored) {}
    }

    // ------------------------------------------------------------ 7：右侧通知栏

    private static final class Item {
        String text;
        long at;
        int x, y, w, h;
    }

    private static final List<Item> feed = new ArrayList<Item>();
    private static final long LIFE = 12000L, FADE = 1500L;
    private static Item pressedItem;

    /** FieldTouch.note 开头调用：提示同时进右侧通知栏。 */
    static void push(String s) {
        if (s == null || s.trim().isEmpty()) return;
        synchronized (feed) {
            if (!feed.isEmpty() && s.equals(feed.get(0).text)) {
                feed.get(0).at = System.currentTimeMillis();
                return;
            }
            Item it = new Item();
            it.text = s.length() > 40 ? s.substring(0, 39) + "…" : s;
            it.at = System.currentTimeMillis();
            feed.add(0, it);
            while (feed.size() > 5) feed.remove(feed.size() - 1);
        }
        try {
            CFG.setRender_3(true);
        } catch (RuntimeException ignored) {}
    }

    static void drawFeed(SpriteBatch b) {
        try {
            if (CFG.menuManager == null || !CFG.menuManager.getInGameView()) {
                synchronized (feed) { feed.clear(); }
                return;
            }
            long now = System.currentTimeMillis();
            int p = Math.max(3, CFG.PADDING);
            int h = CFG.TEXT_HEIGHT + p * 3;
            int right = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - p;
            int y = Math.max(CFG.BUTTON_HEIGHT * 2, CFG.GAME_HEIGHT / 6);
            Color keep = new Color(b.getColor());
            boolean alive = false;
            synchronized (feed) {
                for (int i = feed.size() - 1; i >= 0; i--) if (now - feed.get(i).at > LIFE) feed.remove(i);
                for (Item it : feed) {
                    float a = Math.min(1f, (LIFE - (now - it.at)) / (float) FADE);
                    int w = Math.min(CFG.GAME_WIDTH / 3, CFG.frontTextWidth(it.text) + p * 6);
                    it.x = right - w;
                    it.y = y;
                    it.w = w;
                    it.h = h;
                    tmp1.set(0.10f, 0.105f, 0.10f, 0.90f * a);
                    IndustryUi$StockCard.rect(b, it.x, it.y, w, h, tmp1);
                    tmp2.set(GOLD.r, GOLD.g, GOLD.b, a);
                    IndustryUi$StockCard.rect(b, it.x, it.y, p, h, tmp2);
                    IndustryUi$StockCard.rect(b, it.x, it.y + h - 1, w, 1, tmp2);
                    tmp1.set(0.93f, 0.89f, 0.78f, a);
                    UiLayout.text(b, it.text, it.x + p * 3, it.y + (h - CFG.TEXT_HEIGHT) / 2, w - p * 4, CFG.TEXT_HEIGHT, tmp1, false);
                    y += h + p;
                    alive = true;
                }
            }
            b.setColor(keep);
            if (alive) CFG.setRender_3(true); // 淡出动画
        } catch (RuntimeException ignored) {}
    }

    private static Item itemAt(int x, int y) {
        synchronized (feed) {
            for (Item it : feed) if (x >= it.x && x < it.x + it.w && y >= it.y && y < it.y + it.h) return it;
        }
        return null;
    }

    static boolean down(int x, int y, int ptr) {
        pressedItem = ptr == 0 ? itemAt(x, y) : null;
        if (pressedItem != null) return true;
        return Army382.down(x, y, ptr);
    }

    static boolean move(int x, int y, int ptr) {
        if (pressedItem != null) return true;
        return Army382.move(x, y, ptr);
    }

    static boolean up(int x, int y, int ptr) {
        if (pressedItem != null) {
            Item it = pressedItem;
            pressedItem = null;
            if (itemAt(x, y) == it) synchronized (feed) { feed.remove(it); }
            return true;
        }
        return Army382.up(x, y, ptr);
    }

    // ------------------------------------------------------------ 11：主菜单

    private static final Color VIG = new Color();

    static void mainMenu(SpriteBatch b) {
        try {
            if (CFG.menuManager == null || !CFG.menuManager.getInMainMenu()) return;
            int w = CFG.GAME_WIDTH, h = CFG.GAME_HEIGHT;
            Color keep = new Color(b.getColor());
            int band = Math.max(8, h / 40);
            for (int i = 0; i < 6; i++) { // 暗角：四边逐层压暗
                float a = 0.10f * (6 - i) / 6f;
                VIG.set(0f, 0f, 0f, a);
                int o = i * band;
                IndustryUi$StockCard.rect(b, 0, o, w, band, VIG);
                IndustryUi$StockCard.rect(b, 0, h - o - band, w, band, VIG);
                IndustryUi$StockCard.rect(b, o, 0, band, h, VIG);
                IndustryUi$StockCard.rect(b, w - o - band, 0, band, h, VIG);
            }
            int p = Math.max(3, CFG.PADDING);
            int x = Math.max(0, AoCGame.LEFT) + p * 6, y = h - CFG.TEXT_HEIGHT * 5 - p * 4;
            UiLayout.label(b, "文明时代2", x, y, GOLD, 2.0f);
            UiLayout.label(b, "1936 · 钢铁年代", x + p, y + CFG.TEXT_HEIGHT * 2 + p * 3, Army378.TEXT, 1.0f);
            b.setColor(keep);
        } catch (RuntimeException ignored) {}
    }
}
