package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * v399s7：国家总览里的“民族精神栏”改成钢铁雄心4 风格（整类覆盖 v399s6l 的 CountrySpirits 与 CountrySpirits$View）。
 *
 * 外部入口保持不变：anchor(SliderMenu, int, int)、belowStrip(int)、listHeight(int)、sync(boolean)、stripHeight()；
 * View 是 SliderMenu，不是存档对象。布局状态由 SpiritLayout400s7 管理，悬停缓存状态由 View 管理。
 *
 * 新版式：栏头在图标上方（金色“民族精神  n” + 1px 分隔线），下面是边长 T 的方块（T = 52 dp，限制 48~64 dp），
 * 从左到右排列、换行；栏头画在 View 之外（View 本身只是方块区），所以滚动只在方块区内，不会盖住栏头。
 * 画面放不下新版式（栏总高超过 GAME_HEIGHT*0.3）或栏被外交菜单挤矮时，整体回退旧版式（左侧标题列 + 单行图标，与 v399s6l 相同）。
 */
final class CountrySpirits {
    private static final String TITLE = "民族精神";
    private static final Color LABEL = ShellSkin327.text(new Color(0.85f, 0.78f, 0.61f, 1f));
    private static final Color SURFACE = ShellSkin327.row(new Color(0.075f, 0.105f, 0.107f, 1f));
    private static final Color BORDER = ShellSkin327.edge(new Color(0.34f, 0.31f, 0.22f, 1f));
    private static final Color TRACK = ShellSkin327.panel(new Color(0.19f, 0.24f, 0.23f, 1f));
    private static final Color THUMB = ShellSkin327.gold(new Color(0.57f, 0.51f, 0.36f, 1f));
    private static View current;

    private static long hoverFingerprint(CivBonus_GameData bonus) {
        long hash = 1;
        hash = 31 * hash + Objects.hashCode(bonus.sTag);
        hash = 31 * hash + Objects.hashCode(bonus.sName);
        hash = 31 * hash + Objects.hashCode(bonus.sIconName);
        hash = 31 * hash + Objects.hashCode(bonus.sDescription);
        hash = 31 * hash + Objects.hashCode(bonus.systemSpiritSource);
        hash = 31 * hash + bonus.iTurnsLeft;
        hash = 31 * hash + bonus.iEndYear;
        hash = 31 * hash + (bonus.systemSpiritInactive ? 1 : 0);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_PopGrowth);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_EconomyGrowth);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_IncomeTaxation);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_IncomeProduction);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_Research);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_MilitaryUpkeep);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_AttackBonus);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_DefenseBonus);
        hash = 31 * hash + Float.floatToIntBits(bonus.fModifier_MovementPoints);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemConsumerGoods);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemFactorySpeed);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemMilitaryOutput);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemSupplyUse);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemTrainingSpeed);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemWarSupport);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemStability);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemExportShare);
        hash = 31 * hash + Float.floatToIntBits(bonus.systemCapitulationLimit);
        // Zero marks a tile whose cached hover has not been sampled.
        return hash == 0 ? 1 : hash;
    }

    private CountrySpirits() {}

    static int inset() {
        return SpiritLayout400s7.inset();
    }

    /** 栏总高（新版式或回退的旧公式）。 */
    static int stripHeight() {
        return SpiritLayout400s7.stripHeight();
    }

    static int belowStrip(int height) {
        return height + stripHeight();
    }

    static int listHeight(int height) {
        return Math.max(Math.min(height, CFG.BUTTON_HEIGHT * 2), height - stripHeight());
    }

    static void sync(boolean forceOrder) {
        MenuManager manager = CFG.menuManager;
        if (manager == null || manager.getViewID() != manager.INGAME || CFG.game == null) return;
        SliderMenu root = manager.getInGame_CivInfo();
        SliderMenu stats = manager.getInGame_CivInfo_Stats();
        List<?> menus = manager.getActiveMenu();
        if (root == null || stats == null || !root.getVisible() || menus == null) return;
        if (current == null || !menus.contains(current)) {
            current = new View();
            manager.pbufAddPanel(manager.INGAME, current);
            forceOrder = true;
        }
        if (current.parent != stats || current.root != root) {
            current.anchored = false;
            current.parent = stats;
            current.root = root;
        }
        if (forceOrder) {
            int index = menus.indexOf(current);
            if (index >= 0) manager.setOrderOfMenu(index);
        }
    }

    /** 由 PartyChart.draw 每帧调用：算出栏的位置并 fit。 */
    static void anchor(SliderMenu menu, int dx, int dy) {
        View view = current;
        if (view == null || view.parent != menu || CFG.menuManager == null) return;
        view.anchored = false;
        int active = CFG.getActiveCivInfo();
        if (!FrontlineRules.valid(active) || CFG.game == null) return;
        int inset = inset();
        int top = menu.getPosY() + dy + menu.getHeight() - stripHeight() + inset;
        int bottom = menu.getPosY() + dy + menu.getHeight() - inset;
        MenuManager manager = CFG.menuManager;
        int diplomacy = manager.INGAME_CIV_INFO_DIPLOMACY;
        List<?> menus = manager.getActiveMenu();
        if (menus != null && diplomacy >= 0 && diplomacy < menus.size()) {
            Object other = menus.get(diplomacy);
            if (other instanceof SliderMenu) {
                bottom = Math.min(bottom, ((SliderMenu) other).getPosY() + dy - inset);
            }
        }
        int width = menu.getWidth() - 2 * inset;
        int height = bottom - top;
        if (height < 22 || width < 64) return;
        view.fit(CFG.game.getCiv(active), menu.getPosX() + dx + inset, top, width, height);
    }

    static final class View extends SliderMenu {
        boolean anchored;
        private final List<CivBonus_GameData> bonuses = new ArrayList<CivBonus_GameData>();
        private int columnCount;
        private int contentHeight;
        private final List<MenuElement> controls = new ArrayList<MenuElement>();
        private Civilization country;
        private int hoverTurn;
        private final List<String> names = new ArrayList<String>();
        SliderMenu parent;
        SliderMenu root;
        private final List<String> tags = new ArrayList<String>();
        private long[] hoverFingerprints;
        private int titleWidth;

        View() {
            setVisible(false);
        }

        private static boolean isSpirit(CivBonus_GameData bonus) {
            return bonus != null && bonus.BONUS_TYPE == CivBonus_Type.BONUS;
        }

        private static int countSpirits(Civilization civ) {
            int count = 0;
            int size = civ.getBonusesSize();
            for (int i = 0; i < size; i++) {
                if (isSpirit(civ.getBonus(i))) count++;
            }
            return count;
        }

        private boolean sameBonuses(Civilization civ) {
            int matched = 0;
            int size = civ.getBonusesSize();
            for (int i = 0; i < size; i++) {
                CivBonus_GameData bonus = civ.getBonus(i);
                if (!isSpirit(bonus)) continue;
                if (matched >= bonuses.size() || bonuses.get(matched) != bonus
                        || !Objects.equals(names.get(matched), bonus.sIconName)
                        || !Objects.equals(tags.get(matched), bonus.sTag)) {
                    return false;
                }
                matched++;
            }
            return matched == bonuses.size();
        }

        @Override
        protected void actionElement(int index) {
            if (getVisible() && index >= 0 && index < getMenuElementsSize() && getMenuElement(index).getIsInView()) {
                CFG.menuManager.showNationalSpirits(CFG.getActiveCivInfo());
            }
        }

        /** 栏的方块区与栏头：x、y、w、h 是整栏（含栏头）的位置与大小。 */
        void fit(Civilization civ, int x, int y, int w, int h) {
            int count = countSpirits(civ);
            SpiritLayout400s7.Layout l = SpiritLayout400s7.get(w, h, count);
            int viewY = y + l.header;
            int viewH = l.areaHeight;
            if (civ != country || l != SpiritLayout400s7.shown || !sameBonuses(civ)) {
                int scroll = civ == country ? getMenuPosY() - getPosY() : 0;
                country = civ;
                SpiritLayout400s7.shown = l;
                titleWidth = l.titleWidth;
                columnCount = l.cols;
                bonuses.clear();
                names.clear();
                tags.clear();
                hoverFingerprints = new long[count];
                controls.clear();
                SpiritLayout400s7.clearCells();
                int size = civ.getBonusesSize();
                int step = l.step();
                int rightGap = l.modern ? l.gap : 3;
                for (int i = 0; i < size; i++) {
                    CivBonus_GameData bonus = civ.getBonus(i);
                    if (!isSpirit(bonus)) continue;
                    int n = bonuses.size();
                    int ex = l.padX + (n % l.cols) * step;
                    int ey = l.padY + (n / l.cols) * step;
                    if (l.modern) {
                        // 判定区扩展到间距中线：元素是 (T+gap) 见方的格子，方块画在格子中央。
                        int lo = l.gap / 2;
                        AdaptiveUi$SpiritIcon cell = new AdaptiveUi$SpiritIcon(bonus, ex - lo, ey - lo, l.tile + l.gap,
                                l.tile + l.gap);
                        SpiritLayout400s7.register(cell, lo, l.tile);
                        controls.add(cell);
                    } else {
                        controls.add(new AdaptiveUi$SpiritIcon(bonus, ex, ey, Math.min(l.tile, w - ex - rightGap), l.tile));
                    }
                    bonuses.add(bonus);
                    names.add(bonus.sIconName);
                    tags.add(bonus.sTag);
                }
                contentHeight = l.contentHeight;
                stopScrolling();
                initMenu(null, x, viewY, w, viewH, controls, true, false, false);
                if (getScrollableY() && scroll < 0) setMenuPosY(viewY + scroll);
                hoverTurn = Game_Calendar.TURN_ID;
            } else {
                int scroll = getMenuPosY() - getPosY();
                if (x != getPosX()) setPosX(x);
                if (viewY != getPosY()) {
                    if (getScrollableY()) {
                        setPosY(viewY);
                        if (scroll < 0) setMenuPosY(viewY + scroll);
                    } else {
                        initMenu(null, x, viewY, w, viewH, controls, true, false, false);
                    }
                    updateMenuElements_IsInView();
                }
                boolean turnChanged = hoverTurn != Game_Calendar.TURN_ID;
                for (int i = 0; i < bonuses.size(); i++) {
                    MenuElement tile = getMenuElement(i);
                    if (tile.menuElementHover == null || turnChanged) {
                        tile.menuElementHover = null;
                        hoverFingerprints[i] = 0;
                        continue;
                    }
                    long fingerprint = hoverFingerprint(bonuses.get(i));
                    long previous = hoverFingerprints[i];
                    if (previous != 0 && previous != fingerprint) {
                        tile.menuElementHover = null;
                        hoverFingerprints[i] = 0;
                    } else {
                        hoverFingerprints[i] = fingerprint;
                    }
                }
                hoverTurn = Game_Calendar.TURN_ID;
            }
            anchored = true;
        }

        @Override
        protected boolean getVisible() {
            MenuManager manager = CFG.menuManager;
            if (super.getVisible() && anchored && root != null && root.getVisible() && parent != null
                    && parent.getVisible() && manager != null && manager.getViewID() == manager.INGAME
                    && manager.getInGame_CivInfo_Stats() == parent && CFG.game != null
                    && FrontlineRules.valid(CFG.getActiveCivInfo())
                    && CFG.game.getCiv(CFG.getActiveCivInfo()) == country) {
                return true;
            }
            return false;
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int oy, boolean active) {
            if (!getVisible()) return;
            SpiritLayout400s7.Layout l = SpiritLayout400s7.shown;
            if (l == null) return;
            int x = getPosX() + ox;
            int y = getPosY() + oy;
            int inset = inset();
            int h = getHeight();
            int w = getWidth();
            // 栏的外框与底（新版式的栏头在 View 之上，整框从栏头顶端开始）。
            int boxY = y - l.header;
            int boxH = h + l.header;
            AdaptiveUi$Theme.rect(batch, x, boxY, w, boxH, BORDER);
            AdaptiveUi$Theme.rect(batch, x + 1, boxY + 1, w - 2, boxH - 2, SURFACE);
            if (!bonuses.isEmpty()) {
                batch.flush();
                Rectangle clip = new Rectangle(x + titleWidth, CFG.GAME_HEIGHT - y - h + 1, w - titleWidth - 4, h - 2);
                if (ScissorStack.pushGame(clip)) {
                    try {
                        drawMenuElements(batch, ox, oy, active);
                        batch.flush();
                    } finally {
                        ScissorStack.popScissors();
                    }
                }
            }
            if (l.modern) {
                drawHeader(batch, x, boxY, w, l);
                if (bonuses.isEmpty()) {
                    UiLayout.text(batch, "暂无", x + l.gap, y, w - 2 * l.gap, h, LABEL, false);
                }
            } else {
                UiLayout.text(batch, TITLE, x + inset, y, titleWidth - 2 * inset, h, LABEL, true);
                if (bonuses.isEmpty()) {
                    UiLayout.text(batch, "暂无", x + titleWidth, y, w - titleWidth - inset, h, LABEL, false);
                }
            }
            if (getScrollableY()) drawScrollBar(batch, x, y, w, h, inset);
        }

        /** 栏头：金色“民族精神  n” + 1px 金色分隔线。 */
        private void drawHeader(SpriteBatch batch, int x, int boxY, int w, SpiritLayout400s7.Layout l) {
            String title = TITLE + "  " + bonuses.size();
            UiLayout.text(batch, title, x + l.gap, boxY + 1, w - 2 * l.gap, l.header - 2, SpiritTile400s7.HEAD, false);
            AdaptiveUi$Theme.rect(batch, x + l.gap, boxY + l.header - 1, w - 2 * l.gap, SpiritLayout400s7.border(),
                    SpiritTile400s7.EDGE);
        }

        private void drawScrollBar(SpriteBatch batch, int x, int y, int w, int h, int inset) {
            int span = h - 2 * inset;
            int total = Math.max(1, contentHeight);
            int thumb = Math.max(5, span * h / total);
            int range = Math.max(1, contentHeight - h);
            int pos = Math.max(0, Math.min(contentHeight - h, getPosY() - getMenuPosY()));
            int offset = (span - thumb) * pos / range;
            int bx = x + w - 3;
            int by = y + inset;
            AdaptiveUi$Theme.rect(batch, bx, by, 2, span, TRACK);
            AdaptiveUi$Theme.rect(batch, bx, by + offset, 2, thumb, THUMB);
        }
    }
}
