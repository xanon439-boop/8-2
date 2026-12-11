package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

public final class CountryPanelTabs399s9 {
    private static final String[] OWN_LABELS = {"国情与外交", "国家管理"};
    private static final String[] FOREIGN_LABELS = {"国情与盟友", "外交行动", "关系评价"};
    private static final Color DARK_BRASS = new Color(0.42f, 0.34f, 0.22f, 1f);
    private static final Color BRASS = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color GOLD = new Color(0.93f, 0.77f, 0.42f, 1f);
    private static final Color PAPER = new Color(0.94f, 0.89f, 0.77f, 1f);
    private static final Color IDLE = new Color(0.10f, 0.12f, 0.14f, 1f);
    private static final Color IDLE_HOVER = new Color(0.13f, 0.15f, 0.17f, 1f);
    private static final Color SELECTED = new Color(0.19f, 0.23f, 0.27f, 1f);
    private static final Color SELECTED_HOVER = new Color(0.22f, 0.26f, 0.30f, 1f);

    private static int ownTab = 0;
    private static int foreignTab = 0;
    private static boolean syncing = false;
    private static int lastOpinionsCiv = -1;

    private CountryPanelTabs399s9() {}

    public static boolean shouldAdaptiveShift(String simpleName) {
        return "Menu_InGame_CivInfo".equals(simpleName) || "Menu_InGame_CivInfo_Stats".equals(simpleName);
    }

    public static int civInfoTopGap() {
        return Math.max(3, Touch399s6b.dp(3));
    }

    public static int adaptiveTargetY(int baseY, int shift, String simpleName) {
        return shouldAdaptiveShift(simpleName) ? baseY + shift + civInfoTopGap() : baseY + shift;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void buildTabHover(MenuElement element, int slot) {
        try {
            String[] labels = CountryPanelChrome399s9.isPlayerCiv(CFG.getActiveCivInfo())
                    ? OWN_LABELS : FOREIGN_LABELS;
            if (slot < 0 || slot >= labels.length) {
                element.menuElementHover = null;
                return;
            }
            List line = new ArrayList();
            line.add(new MenuElement_Hover_v2_Element_Type_Text(labels[slot]));
            List rows = new ArrayList();
            rows.add(new MenuElement_Hover_v2_Element2(line));
            element.menuElementHover = new MenuElement_Hover_v2(rows);
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void initTabElements(ArrayList elements, int width, int height) {
        try {
            if (elements != null && elements.size() < 3) {
                elements.add(new Button_Transparent(0, 0, Math.max(1, width / 3), Math.max(1, height), true));
            }
        } catch (Throwable ignored) {}
    }

    public static void onTabClick(int index) {
        try {
            MenuManager mm = CFG.menuManager;
            if (!isPanelOpen(mm)) return;
            int activeCiv = CFG.getActiveCivInfo();
            if (CountryPanelChrome399s9.isPlayerCiv(activeCiv)) {
                if (index != 0 && index != 1) return;
                ownTab = index;
                if (ownTab == 1) {
                    SliderMenu decisions = menuAt(inGameMenus(mm), mm.INGAME_CIV_INFO_DECISIONS);
                    if (decisions != null && decisions.getMenuElementsSize() == 0) {
                        mm.rebuildInGame_Civ_Info_Decisions();
                    }
                }
            } else {
                if (index < 0 || index > 2) return;
                foreignTab = index;
                mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = foreignTab != 2;
                if (foreignTab == 2 && lastOpinionsCiv != activeCiv) rebuildOpinions(mm, activeCiv);
            }
            syncLowerPanel(mm);
            mm.setOrderOfMenu_InGame_CivInfo();
        } catch (Throwable ignored) {}
    }

    public static void onLegacyOpinionsToggle(MenuManager mm, boolean showOpinions) {
        try {
            if (!isPanelOpen(mm)) return;
            foreignTab = showOpinions ? 2 : 1;
            syncLowerPanel(mm);
        } catch (Throwable ignored) {}
    }

    public static void syncLowerPanel(MenuManager mm) {
        if (mm == null || syncing) return;
        syncing = true;
        try {
            List<?> menus = inGameMenus(mm);
            SliderMenu civInfo = menuAt(menus, mm.INGAME_CIV_INFO);
            SliderMenu stats = menuAt(menus, mm.INGAME_CIV_INFO2);
            SliderMenu tabBar = menuAt(menus, mm.INGAME_CIV_INFO_DIPLO_ACTIONS);
            if (civInfo == null || stats == null || tabBar == null || !civInfo.getVisible()
                    || Menu_InGame_CivInfo.hideAnimation) return;

            SliderMenu diplomacy = menuAt(menus, mm.INGAME_CIV_INFO_DIPLOMACY);
            SliderMenu decisions = menuAt(menus, mm.INGAME_CIV_INFO_DECISIONS);
            SliderMenu actions = menuAt(menus, mm.INGAME_CIV_INFO_ACTIONS);
            SliderMenu opinions = menuAt(menus, mm.INGAME_CIV_INFO_OPINIONS);
            int tabX = stats.getPosX();
            int tabW = stats.getWidth();
            int limit = CountryPanelLive399s9.minimapLimit();
            int stripH = Math.max(0, CountrySpirits.stripHeight());
            int wantPolH = CountryPanelLive399s9.fixedPoliticsHeight();
            int totalAvail = Math.max(0, limit - stats.getPosY());
            int minTabH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 2, Touch399s6b.dp(24));
            int minBodyH = Math.max(CFG.TEXT_HEIGHT * 3 + CFG.PADDING * 5, Touch399s6b.dp(68));
            int minLowerReserve = minTabH + minBodyH + 8;
            int maxForReserve = totalAvail - minLowerReserve;
            int hardMaxStats = Math.max(0, totalAvail - minTabH - 6);
            int minPolFloor = stripH + Touch399s6b.dp(88);
            int maxStatsH = maxForReserve >= minPolFloor
                    ? maxForReserve
                    : Math.min(hardMaxStats, Math.max(minPolFloor, maxForReserve));
            int wantStatsH = Math.min(maxStatsH, wantPolH + stripH);
            if (wantStatsH <= 0) {
                if (stats.getVisible()) stats.setVisible(false);
                tabBar.actionClose();
                closeInactive(diplomacy, null);
                closeInactive(decisions, null);
                closeInactive(actions, null);
                closeInactive(opinions, null);
                mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = false;
                return;
            }
            if (!stats.getVisible()) stats.setVisible(true);
            if (stats.getHeight() != wantStatsH) {
                stats.setHeight(wantStatsH);
                stats.updateMenuElements_IsInView();
            }
            int tabY = stats.getPosY() + stats.getHeight() + 2;
            int tabH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(30));
            if (limit - (tabY + tabH + 2) < CFG.BUTTON_HEIGHT + CFG.PADDING) {
                tabH = minTabH;
            }
            tabH = Math.min(tabH, Math.max(0, limit - tabY - 2));
            if (tabH < minTabH || tabY + tabH > limit) {
                tabBar.actionClose();
                closeInactive(diplomacy, null);
                closeInactive(decisions, null);
                closeInactive(actions, null);
                closeInactive(opinions, null);
                mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = false;
                return;
            }
            if (tabBar.getPosX() != tabX) tabBar.setPosX(tabX);
            if (tabBar.getPosY() != tabY) tabBar.setPosY(tabY);
            if (tabBar.getWidth() != tabW) tabBar.setWidth(tabW);
            if (tabBar.getHeight() != tabH) tabBar.setHeight(tabH);
            if (!tabBar.getVisible()) tabBar.setVisible(true);

            int activeCiv = CFG.getActiveCivInfo();
            boolean own = CountryPanelChrome399s9.isPlayerCiv(activeCiv);
            layoutTabs(tabBar, own ? 2 : 3, tabW, tabH);
            int bodyY = tabY + tabH + 2;

            if (!own && foreignTab == 2 && lastOpinionsCiv != activeCiv) {
                rebuildOpinions(mm, activeCiv);
                opinions = menuAt(inGameMenus(mm), mm.INGAME_CIV_INFO_OPINIONS);
            }

            SliderMenu activeBody = own ? (ownTab == 1 ? decisions : diplomacy)
                    : (foreignTab == 0 ? diplomacy : (foreignTab == 1 ? actions : opinions));
            if (diplomacy != null && diplomacy != activeBody && diplomacy.getPosY() < bodyY) {
                diplomacy.setPosY(bodyY);
            }
            closeInactive(diplomacy, activeBody);
            closeInactive(decisions, activeBody);
            closeInactive(actions, activeBody);
            closeInactive(opinions, activeBody);
            if (decisions != null && activeBody == decisions) {
                for (int i = 0; i < decisions.getMenuElementsSize(); i++) {
                    MenuElement e = decisions.getMenuElement(i);
                    if (e != null) e.setVisible(true);
                }
            }
            placeBody(activeBody, tabX, bodyY, tabW, limit);
            mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = !own && foreignTab != 2;
        } catch (Throwable ignored) {
        } finally {
            syncing = false;
        }
    }

    public static void drawTabBar(SliderMenu menu, SpriteBatch batch, int ox, int oy, boolean active) {
        try {
            if (menu == null || batch == null || !batch.isDrawing()) return;
            float packed = batch.getPackedColor();
            try {
                boolean own = CountryPanelChrome399s9.isPlayerCiv(CFG.getActiveCivInfo());
                String[] labels = own ? OWN_LABELS : FOREIGN_LABELS;
                int selected = own ? ownTab : foreignTab;
                int x = menu.getMenuPosX() + ox;
                int y = menu.getMenuPosY() + oy;
                int count = Math.min(labels.length, menu.getMenuElementsSize());
                for (int i = 0; i < count; i++) {
                    MenuElement e = menu.getMenuElement(i);
                    if (e == null || !e.getVisible()) continue;
                    boolean lit = e.getIsHovered() || menu.getMenuElementIsActive(active, i);
                    drawTab(batch, labels[i], x + e.getPosX(), y + e.getPosY(),
                            e.getWidth(), e.getHeight(), i == selected, lit);
                }
            } finally {
                batch.setPackedColor(packed);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isPanelOpen(MenuManager mm) {
        if (mm == null || Menu_InGame_CivInfo.hideAnimation) return false;
        SliderMenu civInfo = menuAt(inGameMenus(mm), mm.INGAME_CIV_INFO);
        return civInfo != null && civInfo.getVisible();
    }

    private static List<?> inGameMenus(MenuManager mm) {
        Object group = at(mm.menus, mm.INGAME);
        return group instanceof List<?> ? (List<?>) group : null;
    }

    private static SliderMenu menuAt(List<?> menus, int index) {
        Object menu = at(menus, index);
        return menu instanceof SliderMenu ? (SliderMenu) menu : null;
    }

    private static Object at(List<?> list, int index) {
        return list != null && index >= 0 && index < list.size() ? list.get(index) : null;
    }

    private static void rebuildOpinions(MenuManager mm, int activeCiv) {
        // A rebuild can call back into syncLowerPanel before it returns.
        lastOpinionsCiv = activeCiv;
        try {
            mm.rebuildInGame_Civ_Info_Opinions();
        } catch (Throwable failure) {
            lastOpinionsCiv = -1;
            throw failure;
        }
    }

    private static void layoutTabs(SliderMenu tabBar, int count, int width, int height) {
        int slotW = width / count;
        for (int i = 0; i < tabBar.getMenuElementsSize(); i++) {
            MenuElement e = tabBar.getMenuElement(i);
            if (e == null) continue;
            e.setVisible(i < count);
            buildTabHover(e, i);
            if (i >= count) continue;
            int x = i * slotW;
            e.setPosX(x);
            e.setPosY(0);
            e.setWidth(i == count - 1 ? width - x : slotW);
            e.setHeight(height);
            e.setClickable(true);
        }
        tabBar.updateMenuElements_IsInView();
    }

    private static void closeInactive(SliderMenu menu, SliderMenu active) {
        if (menu != null && menu != active) menu.actionClose();
    }

    private static void placeBody(SliderMenu menu, int x, int bodyY, int width, int limit) {
        if (menu == null) return;
        int avail = limit - bodyY;
        int minH = menu.getMinHeight();
        if (avail <= 4 || avail < minH) {
            menu.actionClose();
            return;
        }
        int contentH = menu.iMaxSliderPositionY > 0 ? menu.iMaxSliderPositionY : menu.getHeight();
        if (menu instanceof Menu_InGame_CivInfo_Stats_Diplomacy) {
            for (int i = 0; i < menu.getMenuElementsSize(); i++) {
                MenuElement e = menu.getMenuElement(i);
                if (e != null && e.getVisible()) {
                    contentH = Math.max(contentH, e.getPosY() + e.getHeight() + CFG.PADDING);
                }
            }
        }
        int targetH = Math.min(avail, Math.max(minH, contentH));
        if (menu.getVisible() && menu.getPosX() == x && menu.getPosY() == bodyY
                && menu.getWidth() == width && menu.getHeight() == targetH) return;

        int scrollOffset = menu.getMenuPosY() - menu.getPosY();
        menu.setPosX(x);
        menu.setWidth(width);
        // setPosY can clamp on short screens and can also reset the height.
        menu.setPosY(bodyY);
        int actualAvail = limit - menu.getPosY();
        if (menu.getPosY() < bodyY || actualAvail <= 4 || actualAvail < minH) {
            menu.actionClose();
            return;
        }
        targetH = Math.min(actualAvail, targetH);
        menu.setHeight(targetH);
        menu.setVisible(true);
        int finalScrollRange = Math.max(0, menu.iMaxSliderPositionY - menu.getHeight());
        int clampedOffset = Math.max(-finalScrollRange, Math.min(0, scrollOffset));
        menu.setMenuPosYNow399s9(menu.getPosY() + clampedOffset);
    }

    private static void drawTab(SpriteBatch batch, String label, int x, int y, int w, int h,
                                boolean selected, boolean lit) {
        if (w <= 0 || h <= 0) return;
        rect(batch, x, y, w, h, selected ? BRASS : DARK_BRASS);
        Color fill = selected ? (lit ? SELECTED_HOVER : SELECTED) : (lit ? IDLE_HOVER : IDLE);
        rect(batch, x + 1, y + 1, w - 2, h - (selected ? 1 : 2), fill);
        if (selected) {
            rect(batch, x, y, w, Math.min(2, h), GOLD);
        } else {
            rect(batch, x, y + h - 1, w, 1, BRASS);
        }

        int safeW = w - 4, safeH = h - 4;
        if (safeW <= 0 || safeH <= 0) return;
        int textH = Math.max(1, CFG.TEXT_HEIGHT);
        int textW = Math.max(1, CFG.frontTextWidth(label));
        float scale = Math.min(0.78f, Math.min(safeW / (float) textW, safeH / (float) textH));
        String fitted = UiLayout.fit(label, safeW, scale);
        int labelW = Math.round(CFG.frontTextWidth(fitted) * scale);
        int labelH = Math.round(textH * scale);
        UiLayout.label(batch, fitted, x + (w - labelW) / 2, y + (h - labelH) / 2,
                selected ? GOLD : PAPER, scale);
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        if (w > 0 && h > 0) AdaptiveUi$Theme.rect(batch, x, y, w, h, color);
    }
}
