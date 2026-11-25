package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v331：
 *  1. 集团军/将领槽固定在小地图旁：只在地图干净（没开面板、没选省份）时计算一次位置并记住，
 *     之后不再跟着别的面板挪动；有面板盖到它时整块隐藏，面板永远在上层。
 *  2. 舰队徽章的组织度/耐久条加宽、颜色加亮。
 */
final class Ui331 {
    private Ui331() {}

    // ------------------------------------------------------------------ 将领槽

    private static Object cached;
    private static int cachedCount = -1;
    private static int cachedW = -1;
    private static int cachedH = -1;
    private static Object cachedGame;
    private static final Set<String> base = new HashSet<String>();

    static boolean clean(boolean modal) {
        if (modal) return false;
        try {
            return CFG.game == null || CFG.game.getActiveProvinceID() < 0;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static int slots() {
        try {
            return ArmyDesk.slots == null ? 0 : ArmyDesk.slots.size();
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    static void remember(Object p) {
        cached = p;
        cachedCount = slots();
        cachedW = CFG.GAME_WIDTH;
        cachedH = CFG.GAME_HEIGHT;
        cachedGame = CFG.game;
        base.clear();
        try {
            List l = CFG.menuManager.getActiveMenu();
            if (l == null) return;
            for (Object o : l) {
                SliderMenu m = (SliderMenu) o;
                if (m != null && m.getVisible() && m.getMenuElementsSize() > 0) base.add(m.getClass().getName());
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    static Object cached() {
        if (cached == null || cachedGame != CFG.game) return null;
        if (cachedW != CFG.GAME_WIDTH || cachedH != CFG.GAME_HEIGHT) return null;
        if (cachedCount != slots()) return null;
        return cached;
    }

    /** 固定位置被其他面板盖住时返回 true（此时不画将领槽）。 */
    static boolean covered(int x, int y, int width, int addWidth, int height, int count) {
        try {
            int w = Math.max(0, count) * width + Math.max(0, addWidth);
            if (w <= 0 || height <= 0) return false;
            List l = CFG.menuManager.getActiveMenu();
            if (l == null) return false;
            for (Object o : l) {
                SliderMenu m = (SliderMenu) o;
                if (m == null || !m.getVisible() || m.getMenuElementsSize() <= 0) continue;
                String n = m.getClass().getName();
                if (base.contains(n) || n.endsWith("TensionPill") || n.endsWith("MapRail")) continue;
                int mx = m.getPosX(), my = m.getPosY(), mw = m.getWidth(), mh = m.getHeight();
                if (mw <= 0 || mh <= 0) continue;
                if (mx < x + w && x < mx + mw && my < y + height && y < my + mh) return true;
            }
        } catch (RuntimeException ex) {
            return false;
        }
        return false;
    }

    // ------------------------------------------------------------------ 舰队条

    static int barW(int size) {
        return Math.max(5, size / 5);
    }

    static int panelW(int size) {
        return 2 * barW(size) + 3;
    }
}
