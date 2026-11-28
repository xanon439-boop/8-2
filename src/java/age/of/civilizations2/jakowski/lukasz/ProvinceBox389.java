package age.of.civilizations2.jakowski.lukasz;

import java.util.Collections;
import java.util.List;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** 与“更多”使用相同的原生按钮、滚动坐标与触摸路由。 */
final class ProvinceBox389 extends Button_Game {
    private static final int BOX = 7;
    private static final int[] ORDER = {0, 1, 2, BOX, 3, 4, 5, 6};
    private static Standalone fallback;

    ProvinceBox389() {
        super("框选", -1, 0, CFG.PADDING, true);
    }

    static void layout(SliderMenu menu, int start, int width) {
        int gap = CFG.PADDING;
        int available = Math.max(1, (menu.getWidth() - start - gap * 4) / 4);
        int requested = start + gap * 4;
        for (int i = 0; i < 4; i++)
            requested += Math.max(width, menu.getMenuElement(ORDER[i]).getTextWidth() + gap * 4);
        boolean narrow = requested > menu.getWidth();
        for (int i = 0; i < ORDER.length; i++) {
            int index = ORDER[i];
            int cell = menu.updateButtonWidth(index, start, width);
            if (narrow && i < 4 && cell > available) {
                cell = available;
                menu.getMenuElement(index).setWidth(cell);
            }
            start += cell + gap;
        }
        menu.updateScrollable();
    }

    static int right(SliderMenu menu) {
        int edge = 0;
        for (int i = 0; i < menu.getMenuElementsSize(); i++) {
            MenuElement el = menu.getMenuElement(i);
            if (el.getVisible()) edge = Math.max(edge, el.getPosX() + el.getWidth());
        }
        return edge;
    }

    static boolean pressedHere() {
        MenuManager m = CFG.menuManager;
        return m != null && m.getActiveSliderMenuID() >= 0 && m.getActiveMenuElementID() >= 0
                && m.getActiveMenuElement() instanceof ProvinceBox389;
    }

    static void toggle() {
        MenuManager m = CFG.menuManager;
        if (m == null) return;
        if (m.getInGame_ProvinceBuild_Visible()) m.setVisible_InGame_ProvinceBuild(false, true);
        if (!FormationDockUi.mapAvailable()) {
            FieldTouch.note("请先关闭当前操作，再框选地图上的师团");
            return;
        }
        FieldTouch.reconcile();
        boolean active = FieldTouch.boxReady || FieldTouch.boxing;
        if (!active && !FieldTouch.canBox() && !FieldTouch.fleets.isEmpty()) FieldTouch.deselect();
        if (!active && !FieldTouch.canBox()) {
            FieldTouch.note("请先关闭当前操作，再框选地图上的师团");
            return;
        }
        ArmyAllocation.cancel();
        FieldTouch.cancel();
        FieldTouch.armyTarget = false;
        FieldTouch.boxReady = !active;
        if (!active) FieldTouch.note("拖动地图框选师团");
        CFG.setRender_3(true);
    }

    @Override
    protected void drawButtonBG(SpriteBatch b, int dx, int dy, boolean pressed) {
        boolean active = FieldTouch.boxReady || FieldTouch.boxing;
        super.drawButtonBG(b, dx, dy, pressed || active);
        float alpha = pressed || active ? 1.0f : getIsHovered() ? 0.75f : 0.575f;
        b.setColor(1.0f, 1.0f, 1.0f, alpha);
        Image icon = ImageManager.getImage(active ? Images.btn_clear_checkbox_true : Images.btn_clear_checkbox_false);
        Image more = ImageManager.getImage(Images.act_more);
        int side = Math.max(1, Math.min(Math.min(more.getHeight(), more.getWidth()), getHeight() / 3));
        icon.draw(b, dx + getPosX() + getWidth() - CFG.PADDING - side,
                dy + getPosY() + getHeight() - CFG.PADDING - side, side, side);
        b.setColor(Color.WHITE);
    }

    /** 未选省份时只显示同一位置的框选键，不唤起募兵或建设动作。 */
    static void syncFallback() {
        MenuManager m = CFG.menuManager;
        SliderMenu host = m.getInGame_ProvinceAction();
        if (host == null || host.getVisible() || !FormationDockUi.mapAvailable()) {
            hideFallback();
            return;
        }
        List panels = m.getActiveMenu();
        if (panels == null || !panels.contains(host)) {
            hideFallback();
            return;
        }
        if (fallback == null || !panels.contains(fallback)) {
            hideFallback();
            fallback = null;
            for (Object panel : panels)
                if (panel instanceof Standalone) { fallback = (Standalone) panel; break; }
            if (fallback == null) {
                fallback = new Standalone();
                fallback.place(host);
                m.pbufAddPanel(m.getViewID(), fallback);
            }
        }
        fallback.place(host);
        fallback.setVisible(true);
    }

    static void hideFallback() {
        if (fallback != null && fallback.getVisible()) fallback.setVisible(false);
    }

    private static final class Standalone extends SliderMenu {
        private int left, top, width, height;
        private boolean placed;

        void place(SliderMenu host) {
            MenuElement slot = host.getMenuElement(BOX);
            int x = host.getPosX() + slot.getPosX();
            int y = host.getPosY() + slot.getPosY();
            int w = slot.getWidth(), h = slot.getHeight();
            if (placed && x == left && y == top && w == width && h == height) return;
            left = x; top = y; width = w; height = h; placed = true;
            ProvinceBox389 button = new ProvinceBox389();
            button.setPosY(0);
            button.setWidth(w);
            button.setHeight(h);
            initMenu(null, x, y, w, h, Collections.singletonList(button), true, false);
        }

        @Override
        protected void actionElement(int index) {
            SliderMenu host = CFG.menuManager.getInGame_ProvinceAction();
            if (index == 0 && getVisible() && host != null && !host.getVisible()) toggle();
        }
    }
}
