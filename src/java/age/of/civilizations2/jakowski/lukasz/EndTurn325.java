package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * v326：“新的回合”按钮移到右上角日期框正下方（钢铁雄心4的时间控制区），宽度与日期框一致。
 * 新按钮放好后才隐藏右下角原来的按钮；新按钮出问题时原按钮照常显示。
 */
final class EndTurn325 extends AdaptiveUi$Frame {
    static EndTurn325 panel;
    static int view = -1;
    static boolean placed;

    private int lx = -1, ly = -1, lw = -1, lh = -1;

    static void press() {
        try {
            if (CFG.gameAction != null
                    && CFG.gameAction.getActiveTurnState() == Game_Action$TurnStates.INPUT_ORDERS) {
                if (!RTS.PAUSE) RTS.PAUSED_BY_NEXT_TURN = true;
                RTS.PAUSE = true;
                RTS.resetTime();
            }
        } catch (RuntimeException ignored) {
            // 与原按钮一致，出错时仍结束回合
        }
        Menu_InGame_ProvinceInfo.clickEndTurn();
    }

    void place(int x, int y, int w, int h) {
        if (x == lx && y == ly && w == lw && h == lh) return;
        lx = x;
        ly = y;
        lw = w;
        lh = h;
        List<MenuElement> list = new ArrayList<MenuElement>();
        list.add(new EventEditorUi$Row("", 0, 0, Math.max(1, w), Math.max(1, h), new Runnable() {
            @Override
            public void run() {
                press();
            }
        }) {
            @Override
            protected void drawButtonBG(SpriteBatch b, int ix, int iy, boolean active) {
            }

            @Override
            protected void drawText(SpriteBatch b, int ix, int iy, boolean active) {
            }
        });
        initMenu(null, x, y, w, h, list, true, false);
    }

    private static final Color FILL = new Color(0.16f, 0.19f, 0.15f, 0.96f);
    private static final String LABEL = "新的回合";

    /** 画成和日期框一样的深色按钮，文字居中，不画面板边框。 */
    @Override
    protected void draw(SpriteBatch b, int ix, int iy, boolean active) {
        int x = getPosX() + ix, y = getPosY() + iy, w = getWidth(), h = getHeight();
        CampaignSkin.button(b, x, y, w - 1, h - 1, FILL);
        int tw;
        try {
            tw = CFG.frontTextWidth(LABEL);
        } catch (RuntimeException ex) {
            tw = w / 2;
        }
        UiLayout.label(b, LABEL, x + Math.max(0, (w - tw) / 2), y + Math.max(0, (h - CFG.TEXT_HEIGHT) / 2), Color.WHITE, 1f);
    }

    /** 左上横排部门按钮的高度：和“新的回合”、日期框一致。 */
    static int railHeight() {
        return CFG.TEXT_HEIGHT + Math.max(2, CFG.PADDING) * 4;
    }

    private static final Color TAB = new Color(0.16f, 0.19f, 0.15f, 0.96f);
    private static final Color TAB_ON = new Color(0.42f, 0.36f, 0.16f, 0.98f);

    /** 左上部门按钮：深色底、文字居中；选中的按钮用金色底。替代 ArmyDesk.box。 */
    static void tab(SpriteBatch b, int x, int y, int w, int h, Color c, String text) {
        boolean on = c == ArmyDesk.gold;
        CampaignSkin.button(b, x, y, w - 1, h - 1, on ? TAB_ON : TAB);
        int tw;
        try {
            tw = CFG.frontTextWidth(text);
        } catch (RuntimeException ex) {
            tw = w / 2;
        }
        UiLayout.label(b, text, x + Math.max(0, (w - tw) / 2), y + Math.max(0, (h - CFG.TEXT_HEIGHT) / 2), Color.WHITE, 1f);
    }

    static void hide() {
        try {
            if (panel != null) panel.setVisible(false);
            if (CFG.menuManager != null) hideOriginal(CFG.menuManager, true);
        } catch (RuntimeException ignored) {
            // 忽略
        }
        placed = false;
    }

    /** 找到顶栏日期框（Menu_InGame 第 10–12 个元素：日期、减速、加速）的范围。 */
    private static int[] dateBox(MenuManager mm) {
        List<?> menus = mm.getActiveMenu();
        if (menus == null) return null;
        for (Object o : menus) {
            if (!(o instanceof Menu_InGame)) continue;
            SliderMenu m = (SliderMenu) o;
            if (m.getMenuElementsSize() < 13) return null;
            int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
            for (int i = 10; i <= 12; i++) {
                MenuElement e = m.getMenuElement(i);
                if (e == null) continue;
                left = Math.min(left, e.getPosX());
                right = Math.max(right, e.getPosX() + e.getWidth());
                bottom = Math.max(bottom, e.getPosY() + e.getHeight());
            }
            if (right <= left) return null;
            return new int[] {m.getPosX() + left, m.getPosY() + bottom, right - left};
        }
        return null;
    }

    static void sync(MenuManager mm) {
        try {
            int w, x, y;
            int pad = Math.max(2, CFG.PADDING);
            int h = CFG.TEXT_HEIGHT + pad * 4;
            int[] box = dateBox(mm);
            int right = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT);
            w = Math.max(CFG.GAME_WIDTH * 16 / 100, h * 3);
            x = right - w;
            y = box != null ? box[1] + pad : Math.max(0, AoCGame.TOP) + h + pad;
            if (x + w > right) x = right - w;
            if (x < 0 || y < 0 || w <= 0) {
                hide();
                return;
            }
            List<?> menus = mm.getActiveMenu();
            boolean create = panel == null || view != mm.getViewID() || (menus != null && !menus.contains(panel));
            if (create) {
                panel = new EndTurn325();
                view = mm.getViewID();
                mm.pbufAddPanel(view, panel);
            }
            panel.place(x, y, w, h);
            panel.setVisible(true);
            placed = true;
            hideOriginal(mm, false);
        } catch (RuntimeException ex) {
            placed = false;
            try {
                hideOriginal(mm, true);
            } catch (RuntimeException ignored) {
                // 忽略
            }
        }
    }

    /** 右下角原来的“新的回合”是 Menu_InGame_ProvinceInfo 的第 0 个元素。 */
    private static void hideOriginal(MenuManager mm, boolean show) {
        List<?> menus = mm.getActiveMenu();
        if (menus == null) return;
        for (Object o : menus) {
            if (o instanceof Menu_InGame_ProvinceInfo) {
                SliderMenu m = (SliderMenu) o;
                if (m.getMenuElementsSize() > 0) {
                    MenuElement e = m.getMenuElement(0);
                    if (e != null && e.getVisible() != show) e.setVisible(show);
                }
            }
        }
    }
}
