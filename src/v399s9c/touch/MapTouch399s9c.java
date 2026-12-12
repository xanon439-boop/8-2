package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.Viewport;

final class MapTouch399s9c {
    private static int startX, startY;
    private static boolean tracking, moved;

    private MapTouch399s9c() {}

    // HudInput 已分配主指归属。移动照常交给原滚动逻辑，仅在越界后拦截这次点击。
    static boolean finishDrag(MenuManager manager, int action, int x, int y, boolean outside) {
        if (action == 0) {
            tracking = !manager.getDialogMenu().getVisible() && !manager.getKeyboard().getVisible();
            startX = x;
            startY = y;
            moved = false;
            return false;
        }
        if (!tracking) return false;
        int slop = Touch399s6b.slop(FieldTouch.slop());
        moved |= Math.abs(x - startX) > slop || Math.abs(y - startY) > slop;
        if (action != 2) return false;
        tracking = false;
        if (!moved) return false;
        if (!outside) {
            Hit397p.clear();
            if (manager.getSliderMenuMode()) manager.getInGame_MapModes().scrollTheMenu();
            Touch.resetAllModes();
        }
        return true;
    }

    static Pixmap minimap(int y, int w, int h) {
        Viewport view = AoCGame.viewport;
        if (!CFG.isAndroid()) {
            return minimap(view.getScreenX(), view.getScreenY(),
                    view.getScreenWidth(), CFG.GAME_WIDTH, y, w, h);
        }
        // 热切换窗口后两个轴可独立变化。与剪裁使用相同的端点取整，包含挖孔偏移。
        Rectangle box = new Rectangle(0, y, w, h);
        MenuSurface.project(box);
        return read((int)box.x, (int)box.y, (int)box.width, (int)box.height, w, h);
    }

    // 等比视口的既有七参数接口。
    static Pixmap minimap(int x, int bottom, int width, int logical, int y, int w, int h) {
        float scale = width > 0 && logical > 0 ? (float)width / logical : 1;
        return read(x, bottom + Math.round(y * scale),
                Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), w, h);
    }

    private static Pixmap read(int x, int y, int rw, int rh, int w, int h) {
        Pixmap source = Touch399s6b.frame.read(x, y, rw, rh);
        if (rw == w && rh == h || source == null) return source;
        Pixmap scaled = null;
        boolean complete = false;
        try {
            scaled = new Pixmap(w, h, source.getFormat());
            scaled.drawPixmap(source, 0, 0, rw, rh, 0, 0, w, h);
            complete = true;
            return scaled;
        } finally {
            source.dispose();
            if (!complete && scaled != null) scaled.dispose();
        }
    }
}
