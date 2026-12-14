package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CountryPanelTabs399s9 {
    private static final String[] OWN_LABELS = {"国情与外交", "国家管理"};
    private static final String[] FOREIGN_LABELS = {"国情", "外交行动", "关系"};
    private static final Color DARK_BRASS = new Color(0.42f, 0.34f, 0.22f, 1f);
    private static final Color BRASS = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color GOLD = new Color(1f, 0.84f, 0.45f, 1f);
    private static final Color IVORY = new Color(1f, 0.97f, 0.87f, 1f);
    private static final Color BEVEL_SHADOW = new Color(0.18f, 0.12f, 0.06f, 1f);
    private static final Color PAPER = new Color(0.94f, 0.89f, 0.77f, 1f);
    private static final Color IDLE = new Color(24 / 255f, 33 / 255f, 41 / 255f, 1f);
    private static final Color IDLE_HOVER = new Color(0.13f, 0.15f, 0.17f, 1f);
    private static final Color SELECTED = new Color(89 / 255f, 67 / 255f, 34 / 255f, 1f);
    private static final Color SELECTED_HOVER = new Color(0.40f, 0.30f, 0.16f, 1f);

    private static final Map<Long, MenuElement_Hover_v2[]> TAB_HOVERS = new HashMap<>();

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

    public static void buildTabHover(MenuElement element, int slot) {
        try {
            int civId = CFG.getActiveCivInfo();
            buildTabHover(element, slot, civId, CountryPanelChrome399s9.isPlayerCiv(civId));
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void buildTabHover(MenuElement element, int slot, int civId, boolean own) {
        try {
            String[] labels = own ? OWN_LABELS : FOREIGN_LABELS;
            if (slot < 0 || slot >= labels.length) {
                element.menuElementHover = null;
                return;
            }
            long key = ((long) civId << 1) | (own ? 1L : 0L);
            MenuElement_Hover_v2[] hovers = TAB_HOVERS.get(key);
            if (hovers == null) {
                hovers = new MenuElement_Hover_v2[labels.length];
                TAB_HOVERS.put(key, hovers);
            }
            if (hovers[slot] == null) {
                List line = new ArrayList();
                line.add(new MenuElement_Hover_v2_Element_Type_Text(labels[slot]));
                List rows = new ArrayList();
                rows.add(new MenuElement_Hover_v2_Element2(line));
                hovers[slot] = new MenuElement_Hover_v2(rows);
            }
            element.menuElementHover = hovers[slot];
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
            int activeCiv = CFG.getActiveCivInfo();
            boolean own = CountryPanelChrome399s9.isPlayerCiv(activeCiv);

            if (!own && foreignTab == 2 && lastOpinionsCiv != activeCiv) {
                rebuildOpinions(mm, activeCiv);
                opinions = menuAt(inGameMenus(mm), mm.INGAME_CIV_INFO_OPINIONS);
            }

            SliderMenu activeBody = own ? (ownTab == 1 ? decisions : diplomacy)
                    : (foreignTab == 0 ? diplomacy : (foreignTab == 1 ? actions : opinions));
            int tabX = stats.getPosX();
            int tabW = stats.getWidth();
            int limit = CountryPanelLive399s9.minimapLimit();
            int spiritMin = Math.max(0, CountrySpirits.stripHeight());
            int polMin = CountryPanelLive399s9.minPoliticsHeight();
            int wantPolH = CountryPanelLive399s9.fixedPoliticsHeight();
            int totalAvail = Math.max(0, limit - stats.getPosY());
            int preferredTabH = Math.max(Touch399s6b.dp(40), CFG.TEXT_HEIGHT + CFG.PADDING * 2);
            int compactTabFloor = Math.max(Touch399s6b.dp(24), CFG.TEXT_HEIGHT + CFG.PADDING);
            int minBodyH = Math.max(Touch399s6b.dp(48), CFG.TEXT_HEIGHT * 2 + CFG.PADDING * 2);
            int sectionGap = 2;
            int minStatsFloor = Math.max(Touch399s6b.dp(112), polMin + spiritMin);
            int wantStatsH = Math.max(minStatsFloor, wantPolH + spiritMin);
            // Reserve the tabs and a row first. Omit stats if their controls cannot fit.
            int lowerFloor = compactTabFloor + minBodyH;
            boolean showLower = activeBody != null && totalAvail >= lowerFloor;
            int statsBudget = showLower ? totalAvail - lowerFloor - sectionGap * 2 : totalAvail;
            int statsH = statsBudget >= polMin + spiritMin ? Math.min(wantStatsH, statsBudget) : 0;
            if (stats.getVisible() != (statsH > 0)) stats.setVisible(statsH > 0);
            if (statsH > 0 && stats.getHeight() != statsH) {
                stats.setHeight(statsH);
                stats.updateMenuElements_IsInView();
            }
            int tabY = stats.getPosY() + (statsH > 0 ? stats.getHeight() + sectionGap : 0);
            int avail = limit - tabY;
            if (!showLower || avail < lowerFloor) {
                tabBar.actionClose();
                closeInactive(diplomacy, null);
                closeInactive(decisions, null);
                closeInactive(actions, null);
                closeInactive(opinions, null);
                mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = false;
                return;
            }
            sectionGap = Math.min(sectionGap, avail - lowerFloor);
            int tabH = Math.min(preferredTabH, avail - sectionGap - minBodyH);
            int bodyY = tabY + tabH + sectionGap;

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
            if (!placeBody(activeBody, tabX, bodyY, tabW, limit, minBodyH)) {
                tabBar.actionClose();
                mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = false;
                return;
            }
            if (tabBar.getPosX() != tabX) tabBar.setPosX(tabX);
            if (tabBar.getPosY() != tabY) tabBar.setPosY(tabY);
            if (tabBar.getWidth() != tabW) tabBar.setWidth(tabW);
            if (tabBar.getHeight() != tabH) tabBar.setHeight(tabH);
            if (!tabBar.getVisible()) tabBar.setVisible(true);

            layoutTabs(tabBar, activeCiv, own, tabW, tabH);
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

    private static void layoutTabs(SliderMenu tabBar, int civId, boolean own, int width, int height) {
        int count = own ? OWN_LABELS.length : FOREIGN_LABELS.length;
        int slotW = width / count;
        for (int i = 0; i < tabBar.getMenuElementsSize(); i++) {
            MenuElement e = tabBar.getMenuElement(i);
            if (e == null) continue;
            e.setVisible(i < count);
            buildTabHover(e, i, civId, own);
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

    private static boolean placeBody(SliderMenu menu, int x, int bodyY, int width, int limit, int bodyReserve) {
        int avail = limit - bodyY;
        if (avail < bodyReserve) {
            menu.actionClose();
            return false;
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
        int targetH = Math.min(avail, Math.max(bodyReserve, contentH));
        if (menu.getVisible() && menu.getPosX() == x && menu.getPosY() == bodyY
                && menu.getWidth() == width && menu.getHeight() == targetH) return true;

        int scrollOffset = menu.getMenuPosY() - menu.getPosY();
        menu.setPosX(x);
        menu.setWidth(width);
        // setPosY can clamp on short screens and can also reset the height.
        menu.setPosY(bodyY);
        int actualAvail = limit - menu.getPosY();
        if (menu.getPosY() < bodyY || actualAvail < bodyReserve) {
            menu.actionClose();
            return false;
        }
        targetH = Math.min(actualAvail, targetH);
        menu.setHeight(targetH);
        menu.setVisible(true);
        int finalScrollRange = Math.max(0, menu.iMaxSliderPositionY - menu.getHeight());
        int clampedOffset = Math.max(-finalScrollRange, Math.min(0, scrollOffset));
        menu.setMenuPosYNow399s9(menu.getPosY() + clampedOffset);
        return true;
    }

    private static void drawTab(SpriteBatch batch, String label, int x, int y, int w, int h,
                                boolean selected, boolean lit) {
        if (w <= 0 || h <= 0) return;
        rect(batch, x, y, w, h, selected ? BRASS : DARK_BRASS);
        Color fill = selected ? (lit ? SELECTED_HOVER : SELECTED) : (lit ? IDLE_HOVER : IDLE);
        rect(batch, x + 1, y + 1, w - 2, h - (selected ? 1 : 2), fill);
        if (selected) {
            rect(batch, x, y, w, Math.min(2, h), GOLD);
            if (w > 4 && h > 4) {
                rect(batch, x + 1, y + 2, w - 2, 1, BRASS);
                rect(batch, x + 1, y + 3, 1, h - 4, BRASS);
                rect(batch, x + w - 2, y + 3, 1, h - 4, BEVEL_SHADOW);
                rect(batch, x + 1, y + h - 1, w - 2, 1, BEVEL_SHADOW);
            }
        } else {
            rect(batch, x, y + h - 1, w, 1, BRASS);
        }

        int safeW = w - 4, safeH = h - 4;
        if (safeW <= 0 || safeH <= 0) return;
        int textH = Math.max(1, CFG.TEXT_HEIGHT);
        int textW = Math.max(1, CFG.frontTextWidth(label));
        float scale = Math.min(0.86f, Math.min(safeW / (float) textW, safeH / (float) textH));
        String fitted = UiLayout.fit(label, safeW, scale);
        int labelW = Math.round(CFG.frontTextWidth(fitted) * scale);
        int labelH = Math.round(textH * scale);
        UiLayout.label(batch, fitted, x + (w - labelW) / 2, y + (h - labelH) / 2,
                selected ? IVORY : PAPER, scale);
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        if (w > 0 && h > 0) AdaptiveUi$Theme.rect(batch, x, y, w, h, color);
    }
}
