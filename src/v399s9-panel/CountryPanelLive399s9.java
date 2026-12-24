package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class CountryPanelLive399s9 {
    private static final Color PORTRAIT = new Color(0.16f, 0.16f, 0.17f, 1f);
    private static final Color BRASS = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color DARK_BRASS = new Color(0.42f, 0.34f, 0.22f, 1f);
    private static final Color GOLD = new Color(0.93f, 0.77f, 0.42f, 1f);
    private static final Color WHITE = new Color(1f, 1f, 1f, 1f);
    private static final Color MUTED = new Color(0.62f, 0.62f, 0.62f, 1f);
    private static final Color GREEN = new Color(0.35f, 0.69f, 0.38f, 1f);
    private static final Color AMBER = new Color(0.91f, 0.55f, 0.24f, 1f);
    private static final Color STEEL = new Color(0.15f, 0.19f, 0.23f, 1f);
    private static final Color STEEL_LIT = new Color(0.23f, 0.29f, 0.34f, 1f);
    private static final Color RED_DARK = new Color(48 / 255f, 30 / 255f, 32 / 255f, 1f);
    private static final Color RED_LIT = new Color(0.30f, 0.16f, 0.17f, 1f);
    private static final Color RED_EDGE = new Color(210 / 255f, 76 / 255f, 66 / 255f, 1f);
    private static final Color RED_EDGE_MUTED = new Color(0.53f, 0.28f, 0.29f, 1f);
    private static final Color RED_TEXT = new Color(1f, 122 / 255f, 112 / 255f, 1f);
    private static final Color RED_TEXT_MUTED = new Color(0.78f, 0.45f, 0.42f, 1f);
    private static final Color PAPER = new Color(240 / 255f, 232 / 255f, 212 / 255f, 1f);
    private static final String[] PERCENT = new String[101];
    private static final String LAND_MANAGEMENT = "领土管理";
    private static int lastCiv = -1, lastRoster = -1;
    private static int basePoliticsHeight = -1;
    private static int basePoliticsOrig = -1, basePoliticsGameH = -1, basePoliticsTextH = -1, basePoliticsPad = -1;
    private static int[] sourceShares, displayedShares;

    static {
        for (int i = 0; i < PERCENT.length; i++) PERCENT[i] = i + "%";
    }

    private CountryPanelLive399s9() {}

    public static void openFocusTree(int civId) {
        if (CountryPanelChrome399s9.isPlayerCiv(civId)) {
            FocusTrees.open();
            return;
        }
        Game game = CFG.game;
        MenuManager manager = CFG.menuManager;
        if (game == null || manager == null) return;
        List<?> tree = FocusTrees.treeFor(civId);
        if (tree == null || tree.isEmpty()) return;

        Civilization civ = game.getCiv(civId);
        if (civ == null) return;
        // The build's smali-generated API stubs omit generic signatures.
        @SuppressWarnings("unchecked")
        Map<MenuManager, FocusTrees$Panel> panels = FocusTrees.PANELS;
        FocusTrees$Panel panel = panels.get(manager);
        List<?> active = manager.getActiveMenu();
        if (panel == null || active == null || !active.contains(panel)) {
            panel = new FocusTrees$Panel();
            panels.put(manager, panel);
            manager.pbufAddPanel(manager.getViewID(), panel);
        }
        if (panel.cid != civId) panel.selectedId = null;
        panel.c = civ;
        UiControls397p.restore(panel);
        panel.rebuild();
        panel.setVisible(true);
        active = manager.getActiveMenu();
        if (active != null) {
            int index = active.indexOf(panel);
            if (index >= 0) manager.setOrderOfMenu(index);
        }
    }

    public static FocusTrees$CountryState panelFocusState(int civId) {
        return CountryPanelChrome399s9.isPlayerCiv(civId) ? FocusTrees.state(civId) : new FocusTrees$CountryState();
    }

    public static boolean panelCanStart(int civId, FocusTrees$Node node) {
        return CountryPanelChrome399s9.isPlayerCiv(civId) && FocusTrees.canStart(civId, node);
    }

    public static boolean panelIsCompleted(int civId, String id) {
        return CountryPanelChrome399s9.isPlayerCiv(civId) && FocusTrees.isCompleted(civId, id);
    }

    public static boolean panelIsExcluded(int civId, FocusTrees$Node node) {
        return CountryPanelChrome399s9.isPlayerCiv(civId) && FocusTrees.isExcluded(civId, node);
    }

    public static String panelActionLabel(int civId, String original) {
        return CountryPanelChrome399s9.isPlayerCiv(civId) ? original : "情报保密 · 仅可查看国策";
    }

    public static boolean allowFocusStart(int civId) {
        return CountryPanelChrome399s9.isPlayerCiv(civId);
    }

    public static void maskForeignFocusModel(FocusTrees$Panel panel, Focus398f$Model model) {
        if (panel == null || model == null || CountryPanelChrome399s9.isPlayerCiv(panel.cid)) return;
        for (Object entry : model.items) {
            Focus398f$Item item = (Focus398f$Item) entry;
            item.state = 1;
            item.count = null;
            item.countBase = 0;
            item.elapsed = 0;
            item.total = 0;
        }
        model.reason = "仅可浏览他国国策内容（进度与选择已保密）";
    }

    public static int politicsHeight(int originalHeight) {
        basePoliticsOrig = originalHeight;
        basePoliticsGameH = CFG.GAME_HEIGHT;
        basePoliticsTextH = CFG.TEXT_HEIGHT;
        basePoliticsPad = CFG.PADDING;
        int want = Math.max(CFG.TEXT_HEIGHT * 5 + CFG.PADDING * 8, Touch399s6b.dp(150));
        int cap = Math.max(originalHeight, CFG.GAME_HEIGHT * 29 / 100);
        basePoliticsHeight = Math.max(originalHeight, Math.min(want, cap));
        return basePoliticsHeight;
    }

    public static int fixedPoliticsHeight() {
        if (basePoliticsHeight > 0 && basePoliticsGameH == CFG.GAME_HEIGHT
                && basePoliticsTextH == CFG.TEXT_HEIGHT && basePoliticsPad == CFG.PADDING) {
            return basePoliticsHeight;
        }
        return politicsHeight(basePoliticsOrig > 0 ? basePoliticsOrig
                : Math.max(CFG.TEXT_HEIGHT * 5 + CFG.PADDING * 8, Touch399s6b.dp(140)));
    }

    static int minPoliticsHeight() {
        return Math.max(Touch399s6b.dp(56),
                politicsPadding() * 2 + politicsUpperFloor() + politicsGap() + focusBadgeMinHeight());
    }

    private static int politicsPadding() {
        return Math.max(Touch399s6b.dp(4), CFG.PADDING);
    }

    private static int politicsGap() {
        return Math.max(Touch399s6b.dp(4), CFG.PADDING / 2);
    }

    private static int politicsUpperFloor() {
        return Math.max(Touch399s6b.dp(28), CFG.TEXT_HEIGHT + Touch399s6b.dp(4));
    }

    private static int focusBadgeMinHeight() {
        return Math.max(Touch399s6b.dp(20), Math.round(CFG.TEXT_HEIGHT * 0.65f) + 4);
    }

    /** Content layer for the existing drawStatsChrome/beginClip entry point. */
    public static void drawPoliticsCard(SliderMenu menu, SpriteBatch batch, int ox, int oy, boolean active) {
        try {
            CountrySpirits.anchor(menu, ox, oy);
            MenuElement focus = null, details = null, deputy = null;
            for (int i = 0; i < menu.getMenuElementsSize(); i++) {
                MenuElement e = menu.getMenuElement(i);
                if (e instanceof PartyChart$FocusButton) focus = e;
                else if (e instanceof PartyChart$DetailsButton) details = e;
                else if (e instanceof DeputyButton) deputy = e;
                else if (e != null) e.setVisible(false);
            }

            int mx = menu.getPosX() + ox, my = menu.getPosY() + oy, mw = menu.getWidth();
            int polH = Math.max(0, menu.getHeight() - CountrySpirits.stripHeight());
            if (mw <= 16 || polH <= 24 || batch == null || !batch.isDrawing()) {
                clearPoliticsControl(focus);
                clearPoliticsControl(details);
                clearPoliticsControl(deputy);
                return;
            }

            int pad = politicsPadding(), gap = politicsGap();
            int upperFloor = politicsUpperFloor();
            int badgeMin = focusBadgeMinHeight();
            int badgeWanted = Math.max(badgeMin, Touch399s6b.dp(54));
            int innerH = Math.max(0, polH - pad * 2);
            int badgeBudget = innerH - gap - upperFloor;
            int badgeH = 0;
            if (badgeBudget >= badgeMin) {
                badgeH = Math.min(badgeBudget, Math.min(badgeWanted, Math.max(badgeMin, innerH * 38 / 100)));
            }
            int badgeGap = badgeH > 0 ? gap : 0;
            int upperH = Math.max(0, innerH - badgeH - badgeGap);
            int uy = my + Math.min(pad, polH);
            int badgeY = Math.min(uy + upperH + badgeGap, my + polH);
            badgeH = Math.min(badgeH, my + polH - badgeY);
            int columnsW = Math.max(0, mw - 2 * pad - 2 * gap);
            int rightReserve = Math.min(mw * 43 / 100, Math.max(114, columnsW - 88));
            int portraitBudget = Math.max(mw * 22 / 100, columnsW - rightReserve - 88);
            int pw = Math.min(columnsW, Math.min(portraitBudget,
                    Math.min(mw * 28 / 100, Math.max(24, upperH * 72 / 100))));
            int px = mx + pad;
            int rightW = Math.min(columnsW - pw,
                    Math.min(mw * 43 / 100, Math.max(114, mw - pw - 3 * pad - 88)));
            int rx = mx + mw - pad - rightW;
            int midX = Math.min(rx, px + pw + gap);
            int midW = Math.max(0, rx - gap - midX);
            int menuX = menu.getMenuPosX() + ox, menuY = menu.getMenuPosY() + oy;
            int civId = CFG.getActiveCivInfo();

            if (details != null) {
                place(details, midX - menuX, uy - menuY, mx + mw - pad - midX, upperH);
                details.setVisible(true);
                details.setClickable(true);
            }
            if (focus != null && badgeH > 0) {
                place(focus, (mx + pad) - menuX, badgeY - menuY, mw - 2 * pad, badgeH);
                focus.setVisible(true);
                focus.setClickable(true);
            } else {
                clearPoliticsControl(focus);
            }

            boolean showDeputy = hasDeputy();
            if (!showDeputy) clearPoliticsControl(deputy);

            float oldColor = batch.getPackedColor();
            try {
                drawPortrait(batch, px, uy, pw, upperH);
                if (deputy != null && showDeputy) {
                    int target = Math.max(Touch399s6b.dp(32), Math.min(pw / 2, CFG.TEXT_HEIGHT + 6));
                    int bw = Math.min(pw, target);
                    int bh = Math.min(upperH, target);
                    place(deputy, (px + pw - bw) - menuX, (uy + upperH - bh) - menuY, bw, bh);
                    deputy.setVisible(true);
                    deputy.setClickable(true);
                    deputy.draw(batch, menuX, menuY, active, false);
                }
                if (focus != null && badgeH > 0) {
                    CountryPanelChrome399s9.drawFocusBadge(focus, batch, mx + pad, badgeY, civId);
                }

                Game game = CFG.game;
                if (game == null || civId < 0) return;
                Civilization civ = game.getCiv(civId);
                if (civ == null) return;
                PartyPolitics$State state = PartyPolitics.state(civId);
                int rowH = upperH / 4;
                int rowPad = Math.max(1, rowH / 10);
                int rowTextH = Math.max(1, rowH - 2 * rowPad);
                drawLabel(batch, "执政内阁", midX, uy + rowPad, midW, rowTextH, MUTED, 0.60f, 0);
                if (state != null) {
                    int inc = PartyPolitics.incumbent(state);
                    String family = PartyChart.familyName(civ, state, inc);
                    String name = PartyPolitics.displayName(state, inc);
                    if (name != null && family != null && !family.isEmpty()) {
                        name = name.trim();
                        String suffix = name.endsWith("）") ? "（" + family + "）" : "(" + family + ")";
                        if (name.endsWith(suffix)) name = name.substring(0, name.length() - suffix.length()).trim();
                    }
                    drawLabel(batch, name,
                            midX, uy + rowH + rowPad, midW, rowTextH, GOLD, 0.88f, 0, true);
                    drawLabel(batch, family,
                            midX, uy + 2 * rowH + rowPad, midW, rowTextH, WHITE, 0.76f, 0);
                }
                drawLabel(batch, "政党详情 >", midX, uy + 3 * rowH + rowPad, midW, rowTextH, BRASS, 0.58f, 0);

                if (rightW <= 0) return;
                rect(batch, rx, uy, 1, upperH, DARK_BRASS);
                int pieD = rightW <= 44 ? 0
                        : Math.min(rightW - 28, Math.max(30, Math.min(upperH - 6, rightW * 44 / 100)));
                int pieX = rx + 4, pieY = uy + (upperH - pieD) / 2;
                if (state != null && pieD > 0) drawPie(batch, civId, state, pieX, pieY, pieD);
                int sx = pieD > 0 ? pieX + pieD + 8 : rx + Math.min(4, rightW - 1);
                int sw = rx + rightW - sx;
                float stab = civ.getStability();
                if (Float.isNaN(stab) || stab <= 0f) stab = NationalStability370.base(civ);
                if (Float.isNaN(stab) || stab <= 0f) stab = civ.getHappiness() / 100f;
                drawMeter(batch, "稳定度", stab, sx, uy, sw, upperH / 2, GREEN);
                drawMeter(batch, "战争支持", WarSupportRules.value(civ) / 100f,
                        sx, uy + upperH / 2, sw, upperH - upperH / 2, AMBER);
            } finally {
                batch.setPackedColor(oldColor);
            }
        } catch (Throwable ignored) {
            // Game resources can disappear during a menu transition.
        }
    }

    public static int fitDiplomacyHeight(ArrayList<?> elements, int originalHeight) {
        if (elements == null) return originalHeight;
        MenuElement intelCard = null, diploBtn = null, transparent = null;
        for (Object item : elements) {
            if (item instanceof DiplomaticIntel$IntelCard) intelCard = (MenuElement) item;
            else if (item instanceof CampaignWindow$PageButton) diploBtn = (MenuElement) item;
            else if (item instanceof Button_Transparent) transparent = (MenuElement) item;
        }
        if (intelCard == null) return originalHeight;

        int pad = Math.max(4, CFG.PADDING);
        int cardH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(32));
        intelCard.setPosY(pad);
        intelCard.setHeight(cardH);
        int cursorY = pad + cardH + pad;
        if (diploBtn != null) {
            diploBtn.setPosY(cursorY);
            diploBtn.setHeight(Math.min(diploBtn.getHeight(),
                    Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(32))));
            cursorY += diploBtn.getHeight() + pad;
        }

        int minOtherY = Integer.MAX_VALUE;
        for (Object item : elements) {
            if (item instanceof Button_Diplomacy_Wiki_Civ) {
                MenuElement wiki = (MenuElement) item;
                wiki.setVisible(false);
                wiki.setPosY(0);
                wiki.setHeight(0);
            } else if (item instanceof MenuElement && item != intelCard && item != diploBtn && item != transparent) {
                minOtherY = Math.min(minOtherY, ((MenuElement) item).getPosY());
            }
        }
        int maxBottom = cursorY - pad;
        if (minOtherY != Integer.MAX_VALUE) {
            int delta = cursorY - minOtherY;
            for (Object item : elements) {
                if (!(item instanceof MenuElement) || item == intelCard || item == diploBtn
                        || item == transparent || item instanceof Button_Diplomacy_Wiki_Civ) continue;
                MenuElement e = (MenuElement) item;
                e.setPosY(e.getPosY() + delta);
                maxBottom = Math.max(maxBottom, e.getPosY() + e.getHeight());
            }
        }
        int contentH = Math.max(cardH + 2 * pad, maxBottom + pad);
        if (transparent != null) {
            transparent.setPosY(0);
            transparent.setHeight(contentH);
        }
        return contentH;
    }

    public static void syncDiplomacyTitle(SliderMenu menu) {
        SliderMenuTitle title = menu.getTitle();
        if (title != null) {
            int count = 0;
            for (int i = 0; i < menu.getMenuElementsSize(); i++) {
                MenuElement e = menu.getMenuElement(i);
                if (e != null && e.getVisible() && !(e instanceof DiplomaticIntel$IntelCard)
                        && !(e instanceof Button_Transparent) && !(e instanceof Button_Diplomacy_Wiki_Civ)) count++;
            }
            String text = count == 0 ? "国情概览" : "国情与外交";
            if (!text.equals(title.getText())) title.setText(text);
        }
    }

    public static void layoutDecisions(ArrayList<?> elements, int menuWidth) {
        if (elements == null) return;
        int count = 0;
        for (int i = 0; i < elements.size(); i++) {
            if (elements.get(i) instanceof MenuElement) count++;
        }
        int pad = Math.max(6, CFG.PADDING + 2), gap = Math.max(5, CFG.PADDING);
        int preferredH = Touch399s6b.dp(40);
        if (CFG.GAME_HEIGHT <= Touch399s6b.dp(480)) {
            // Fit one padded row in the compact tab body's 48dp reserve.
            preferredH = Math.min(preferredH, Math.max(Touch399s6b.dp(32), Touch399s6b.dp(48) - 2 * pad));
        }
        int cardH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, preferredH);
        int fullW = Math.max(0, menuWidth - 2 * pad), colW = Math.max(0, (fullW - gap) / 2);
        int first = count % 2, index = 0;
        for (int i = 0; i < elements.size(); i++) {
            Object item = elements.get(i);
            if (!(item instanceof MenuElement)) continue;
            MenuElement e = (MenuElement) item;
            int paired = index - first;
            if (paired < 0) place(e, pad, pad, fullW, cardH);
            else place(e, pad + paired % 2 * (colW + gap),
                    pad + (first + paired / 2) * (cardH + gap), colW, cardH);
            index++;
        }
    }

    public static void padDecisionsMenu(SliderMenu menu) {
        if (menu != null && menu.iMaxSliderPositionY > 0) {
            menu.iMaxSliderPositionY += Math.max(6, CFG.PADDING + 2);
        }
    }

    public static int minimapLimit() {
        int miniH = 0;
        try {
            if (CFG.map != null && CFG.map.getMapBG() != null) miniH = CFG.map.getMapBG().getMinimapHeight();
        } catch (Throwable ignored) {}
        return Math.max(0, CFG.GAME_HEIGHT - miniH - Math.max(4, CFG.PADDING));
    }

    public static int clampPosYAboveMinimap(SliderMenu menu, int y) {
        int limit = minimapLimit();
        int minH = menu != null ? menu.getMinHeight() : CFG.BUTTON_HEIGHT + CFG.PADDING;
        int maxY = Math.max(0, limit - minH);
        return y > maxY ? maxY : y;
    }

    public static void clampAboveMinimap(SliderMenu menu) {
        if (menu == null) return;
        int limit = minimapLimit();
        int maxH = Math.max(0, limit - menu.getPosY());
        if (menu.getHeight() > maxH) {
            menu.setHeight(maxH);
            if (menu instanceof Menu_InGame_CivInfo_Stats_Decisions) {
                padDecisionsMenu(menu);
            }
        }
    }

    public static void drawDecisionsGrid(SliderMenu menu, SpriteBatch batch, int ox, int oy, boolean active) {
        try {
            if (menu == null || batch == null || !batch.isDrawing()) return;
            int menuX = menu.getMenuPosX() + ox, menuY = menu.getMenuPosY() + oy;
            float oldColor = batch.getPackedColor();
            try {
                for (int i = 0; i < menu.getMenuElementsSize(); i++) {
                    MenuElement e = menu.getMenuElement(i);
                    if (e == null || !e.getVisible() || !e.getIsInView()) continue;
                    int x = menuX + e.getPosX(), y = menuY + e.getPosY();
                    int w = e.getWidth(), h = e.getHeight();
                    String label = e.getText();
                    if (label == null || label.isEmpty()) {
                        e.draw(batch, menuX, menuY, active, false);
                        continue;
                    }
                    boolean danger = label.contains("迁都");
                    boolean enabled = e.getClickable();
                    boolean lit = enabled && (e.getIsHovered() || menu.getMenuElementIsActive(active, i));
                    Color edge = danger ? RED_EDGE : BRASS;
                    Color text = enabled ? (danger ? RED_TEXT : PAPER) : MUTED;
                    if (danger && !enabled) {
                        edge = RED_EDGE_MUTED;
                        text = RED_TEXT_MUTED;
                    }
                    rect(batch, x, y, w, h, edge);
                    rect(batch, x + 2, y + 2, w - 4, h - 4,
                            danger ? (lit ? RED_LIT : RED_DARK) : (lit ? STEEL_LIT : STEEL));
                    rect(batch, x + 2, y + 2, Math.min(3, w - 4), h - 4, danger ? edge : GOLD);
                    if (label.startsWith(LAND_MANAGEMENT) && CFG.frontTextWidth(label) * 0.82f > w - 14) {
                        label = LAND_MANAGEMENT;
                    }
                    drawLabel(batch, label, x + 7, y + 2, w - 14, h - 4, text, 0.88f, 1);
                }
            } finally {
                batch.setPackedColor(oldColor);
            }
        } catch (Throwable ignored) {
            // The game can invalidate a menu while drawing it.
        }
    }

    private static boolean hasDeputy() {
        Save_Civ_GameData data = DeputySupport.active();
        if (data == null) return false;
        String name = DeputySupport.name(data);
        return name != null && !name.isEmpty();
    }

    private static void clearPoliticsControl(MenuElement control) {
        if (control == null) return;
        place(control, 0, 0, 0, 0);
        control.setVisible(false);
        control.setClickable(false);
    }

    private static void place(MenuElement e, int x, int y, int w, int h) {
        e.setPosX(x);
        e.setPosY(y);
        e.setWidth(Math.max(0, w));
        e.setHeight(h);
    }

    private static void drawPortrait(SpriteBatch batch, int x, int y, int w, int h) {
        try {
            rect(batch, x, y, w, h, BRASS);
            rect(batch, x + 2, y + 2, w - 4, h - 4, PORTRAIT);
            Image image = CFG.activeCivLeader;
            if (image == null || w <= 4 || h <= 4 || image.getWidth() <= 0 || image.getHeight() <= 0) return;
            float scale = Math.min((w - 4f) / image.getWidth(), (h - 4f) / image.getHeight());
            int dw = Math.round(image.getWidth() * scale), dh = Math.round(image.getHeight() * scale);
            batch.setColor(WHITE);
            image.draw(batch, x + (w - dw) / 2, y + (h - dh) / 2 - image.getHeight(), dw, dh);
        } catch (Throwable ignored) {}
    }

    private static void drawPie(SpriteBatch batch, int civId, PartyPolitics$State state, int x, int y, int size) {
        try {
            int roster = FrontRoster.country();
            if (lastCiv != civId || lastRoster != roster
                    || (civId == roster ? displayedShares != state.shares : !Arrays.equals(sourceShares, state.shares))) {
                displayedShares = PartyChart.displayShares(civId, state);
                if (civId != roster) {
                    if (sourceShares == null || sourceShares.length != state.shares.length) {
                        sourceShares = new int[state.shares.length];
                    }
                    System.arraycopy(state.shares, 0, sourceShares, 0, sourceShares.length);
                }
                lastCiv = civId;
                lastRoster = roster;
            }
            Texture texture = PartyChart.texture(batch, state, displayedShares);
            if (texture != null) {
                float oldColor = batch.getPackedColor();
                try {
                    batch.setColor(WHITE);
                    batch.draw(texture, (float) x, (float) (-y - size), (float) size, (float) size);
                } finally {
                    batch.setPackedColor(oldColor);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void drawMeter(SpriteBatch batch, String label, float value, int x, int y, int w, int h, Color fill) {
        try {
            if (w <= 0 || h <= 7) return;
            value = Float.isNaN(value) ? 0f : Math.max(0f, Math.min(1f, value));
            int textH = h - 7, valueW = w * 43 / 100;
            int labelW = w - valueW - 2;
            if (labelW < CFG.frontTextWidth(label) * 0.56f) {
                if ("稳定度".equals(label)) label = "稳定";
                else if ("战争支持".equals(label)) label = "战支";
            }
            drawLabel(batch, label, x, y, labelW, textH, BRASS, 0.66f, 0);
            drawLabel(batch, PERCENT[Math.round(value * 100)], x + w - valueW, y, valueW, textH, WHITE, 0.78f, 2);
            CountryPanelChrome399s9.drawGauge(batch, x, y + textH, w, value, fill);
        } catch (Throwable ignored) {}
    }

    private static void drawLabel(SpriteBatch batch, String text, int x, int y, int w, int h,
                                  Color color, float cap, int align) {
        drawLabel(batch, text, x, y, w, h, color, cap, align, false);
    }

    private static void drawLabel(SpriteBatch batch, String text, int x, int y, int w, int h,
                                  Color color, float cap, int align, boolean bold) {
        try {
            if (bold) w--;
            if (text == null || text.isEmpty() || w <= 0 || h <= 0) return;
            int tw = Math.max(1, CFG.frontTextWidth(text)), th = Math.max(1, CFG.TEXT_HEIGHT);
            float scale = Math.min(cap, Math.min(w / (float) tw, h / (float) th));
            int spare = w - Math.round(tw * scale);
            int offset = align == 2 ? spare : align == 1 ? spare / 2 : 0;
            int textY = y + (h - Math.round(th * scale)) / 2;
            UiLayout.label(batch, text, x + offset, textY, color, scale);
            if (bold) UiLayout.label(batch, text, x + offset + 1, textY, color, scale);
        } catch (Throwable ignored) {}
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        try {
            if (w > 0 && h > 0) AdaptiveUi$Theme.rect(batch, x, y, w, h, color);
        } catch (Throwable ignored) {}
    }
}
