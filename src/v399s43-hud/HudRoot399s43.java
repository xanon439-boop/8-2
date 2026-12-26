package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;

import static age.of.civilizations2.jakowski.lukasz.HudSkin399s43.*;
public final class HudRoot399s43 {
    private HudRoot399s43() {}
    private static final String[] MODES = {"政治", "外交", "补给", "地形", "铺轨"};
    private static final Color hudColor = new Color(1f, 1f, 1f, 1f);
    private static final int TACTICAL = Integer.MIN_VALUE;
    private static final int COMBAT_CARD = Integer.MIN_VALUE + 1;
    private static final int STATE_CARD = Integer.MIN_VALUE + 2;
    static boolean drawingTactical;
    private static int pressed;

    public static boolean isLegacyMessageType(Message_Type type) {
        if (type == null) return false;
        String n = type.name();
        return "BULIT_FARM".equals(n)
                || "BULIT_LIBRARY".equals(n)
                || "BULIT_TOWER".equals(n)
                || "BUILT_WORKSHOP".equals(n)
                || "BUILT_ARMOURY".equals(n)
                || "BUDGET".equals(n)
                || "GOODS_LOW".equals(n)
                || "HIGH_INFLATION".equals(n)
                || "INVESTMENTS_LOW".equals(n)
                || "INVEST_IS_OVER".equals(n)
                || "INVEST_IS_OVER_DEVELOPMENT".equals(n)
                || "LOAN_REPAID".equals(n)
                || "WAR_REPARATIONS_REPAID".equals(n)
                || "DISEASE".equals(n)
                || "FESTIVAL_IS_OVER".equals(n)
                || "ASSMILIATION_IS_OVER".equals(n)
                || "LOW_HAPPINESS".equals(n)
                || "LOW_STABILITY".equals(n)
                || "PLUNDER_REPROT".equals(n)
                || "PLUNDER_REPROT_PLUNDRED".equals(n)
                || "TECHNOLOGY_POINTS".equals(n)
                || "TECHNOLOGY_RESEARCHED".equals(n)
                || "NEW_AGE".equals(n)
                || "GOLDEN_AGE".equals(n)
                || "GOLDEN_AGE_MILITARY".equals(n)
                || "GOLDEN_AGE_SCIENCE".equals(n)
                || "HRE_ELECTIONS_IN_NEXT_TURN".equals(n)
                || "HRE_NEW_EMPEROR".equals(n)
                || "UNCIVILIZED".equals(n)
                || "REBELS_SUPPORTED".equals(n)
                || "GIFT".equals(n)
                || "GIFT_ACCEPTED".equals(n)
                || "GIFT_REFUSED".equals(n)
                || "RELATIONS_INSULT".equals(n);
    }

    public static boolean isLegacyMapModeView(int viewId) {
        if (viewId < 0) return false;
        return viewId == ViewsManager.VIEW_INCOME_MODE
                || viewId == ViewsManager.VIEW_TECHNOLOGY_MODE
                || viewId == ViewsManager.VIEW_ECONOMY_MODE
                || viewId == ViewsManager.VIEW_DEVELOPMENT_MODE
                || viewId == ViewsManager.VIEW_PROVINCE_STABILITY_MODE
                || viewId == ViewsManager.VIEW_DISEASES_MODE
                || viewId == ViewsManager.VIEW_BUILDINGS_MODE
                || viewId == ViewsManager.VIEW_DISTANCE_MODE
                || viewId == ViewsManager.VIEW_GROWTH_RATE_MODE
                || viewId == ViewsManager.VIEW_HAPPINESS_MODE
                || viewId == ViewsManager.VIEW_REVOLUTION_MODE
                || viewId == ViewsManager.VIEW_IMPERIAL_MODE
                || viewId == ViewsManager.VIEW_PROVINCE_VALUE_MODE
                || viewId == ViewsManager.VIEW_LEVEL_OF_WATCH_TOWER_MODE
                || viewId == ViewsManager.VIEW_CONTINENT_MODE
                || viewId == ViewsManager.VIEW_BALANCE_MODE;
    }

    private static void hideCombatCard() {
        Hoi4MobileCmd517.clearCombatCardBounds();
        if (pressed == COMBAT_CARD) pressed = 0;
    }

    private static boolean isCombatDetailOpen() {
        MenuManager manager = CFG.menuManager;
        if (manager == null || !HudPlacement.visibleHere(CombatPanel397q.active)) return false;
        // A combat detail may remain mounted behind another drawer.
        return !HudPlacement.visibleHere((SliderMenu) IndustryUi.PANELS.get(manager))
                && !HudPlacement.visibleHere((SliderMenu) DecisionsUi.PANELS.get(manager))
                && !HudPlacement.visibleHere((SliderMenu) FocusTrees.PANELS.get(manager))
                && !HudPlacement.visibleHere((SliderMenu) Advisors.PANELS.get(manager))
                && !HudPlacement.visibleHere((SliderMenu) NavalUi.PANELS.get(manager))
                && !HudPlacement.visibleHere((SliderMenu) WorldTension.PANELS.get(manager))
                && !HudPlacement.visibleHere((SliderMenu) DivisionUi.PANELS.get(manager))
                && !HudPlacement.visibleHere((SliderMenu) BattleReportLog.DRAWERS.get(manager))
                && !TechView.visible() && !DivisionUi.picking && BattlePlans.picking == 0;
    }

    private static boolean combatCardVisible() {
        return Clock399s43.hudVisible() && combatCardPanelsClear();
    }

    private static boolean combatCardPanelsClear() {
        return mapPanelsClear()
                && (!Hoi4Hud.panelBlocking() || isCombatDetailOpen())
                && !Hoi4TacticalHud517.hit(-1, -1);
    }
    private static boolean gestureSuppressed, primaryConsumed;
    private static final MenuElement[] hiddenDate = new MenuElement[5];
    private static final boolean[] dateVisible = new boolean[5];

    public static void syncLegacyDate(MenuElement element, int index, boolean suppress) {
        // Keep the native date slots 10..12 separate from InGame[8] and ProvinceInfo[0].
        if (element == null || (index != 0 && index != 8 && (index < 10 || index > 12))) return;
        int slot = index == 8 ? 3 : index == 0 ? 4 : index - 10;
        if (suppress) {
            if (hiddenDate[slot] != element) {
                dateVisible[slot] = element.getVisible();
                hiddenDate[slot] = element;
            }
            element.setVisible(false);
        } else if (hiddenDate[slot] == element) {
            element.setVisible(dateVisible[slot]);
            hiddenDate[slot] = null;
        }
    }

    public static boolean suppressLegacyResourceBox() {
        boolean visible = suppressLegacyTurnButton();
        if (!visible) clearTopHudReport();
        return visible;
    }

    public static boolean suppressLegacyTensionGlobe() {
        return Clock399s43.hudVisible();
    }

    public static boolean suppressLegacyTurnButton() {
        return Clock399s43.hudVisible();
    }

    public static void draw(SpriteBatch oSB) {
        final boolean visible = Clock399s43.hudVisible();
        if (visible) Clock399s43.pumpBackgroundTurn();
        cancelMultiTouch();
        if (!visible) {
            clearTopHudReport();
            hideCombatCard();
            Hoi4TacticalHud517.hide();
            pressed = 0;
            return;
        }
        if (oSB == null) { hideCombatCard(); return; }
        update(MODES.length, -1);
        hudColor.set(oSB.getColor());
        try {
            oSB.setColor(Color.WHITE);
            drawHud(oSB);
        } finally {
            oSB.setColor(hudColor);
        }
    }

    private static final Color gold = new Color(1f, .84f, .52f, 1f);
    private static final Color silver = new Color(.84f, .87f, .89f, 1f);
    private static final Color frameColor = new Color(1f, 1f, 1f, 1f);

    private static void highlight(SpriteBatch sb, int x, int y, int w, int h) {
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        if (pixel == null) return;
        frameColor.set(sb.getColor());
        try {
            sb.setColor(gold);
            pixel.draw(sb, x, y, w, 1);
            pixel.draw(sb, x, y + h - 1, w, 1);
            pixel.draw(sb, x, y + 1, 1, h - 2);
            pixel.draw(sb, x + w - 1, y + 1, 1, h - 2);
        } finally {
            sb.setColor(frameColor);
        }
    }

    private static int panelX, panelY, cellSize = -1, cellHeight, textHeight;
    private static final int[] buttonX = new int[MODES.length];
    private static int buttonY, buttonW, buttonH, captionY, captionH, iconPad, iconRoom;
    private static float labelScale;

    // Each normal/selected pair can have different source dimensions.
    private static final int[] sourceW = new int[2 * MODES.length], sourceH = new int[2 * MODES.length];
    private static final int[] iconX = new int[2 * MODES.length], iconY = new int[2 * MODES.length];
    private static final int[] iconW = new int[2 * MODES.length], iconH = new int[2 * MODES.length];

    private static void updateModeGeometry() {
        if (panelX == modesX && panelY == modesY && cellSize == modeSize
                && cellHeight == modeHeight && textHeight == CFG.TEXT_HEIGHT) return;
        panelX = modesX;
        panelY = modesY;
        cellSize = modeSize;
        cellHeight = modeHeight;
        textHeight = CFG.TEXT_HEIGHT;
        buttonW = modeW();
        buttonH = modeH();
        buttonY = modeY(0);
        for (int i = 0; i < MODES.length; i++) buttonX[i] = modeX(i);
        labelScale = Math.max(.55f, Math.min(.85f, .55f + (modeHeight - 60) * .30f / 60f));
        captionH = Math.min(buttonH / 2, Math.max(12, Math.round(textHeight * labelScale) + 4));
        captionY = buttonY + buttonH - captionH - 1;
        iconPad = Math.max(2, Math.min(buttonW, buttonH) / 26);
        iconRoom = buttonH - captionH - iconPad - 1;
        java.util.Arrays.fill(sourceW, 0);
    }

    private static boolean drawModeIcon(SpriteBatch sb, int slot, Texture icon, int x) {
        if (icon == null || iconRoom <= 0 || buttonW <= 2 * iconPad) return false;
        int tw = icon.getWidth(), th = icon.getHeight();
        if (tw <= 0 || th <= 0) return false;
        int k = slot - MM_POL_OFF;
        if (sourceW[k] != tw || sourceH[k] != th) {
            sourceW[k] = tw;
            sourceH[k] = th;
            float scale = Math.min((buttonW - 2f * iconPad) / tw, (float)iconRoom / th);
            iconW[k] = Math.max(1, Math.round(tw * scale));
            iconH[k] = Math.max(1, Math.round(th * scale));
            iconX[k] = x + (buttonW - iconW[k]) / 2;
            iconY[k] = buttonY + iconPad + (iconRoom - iconH[k]) / 2;
        }
        return HudSkin399s43.draw(sb, slot, iconX[k], iconY[k], iconW[k], iconH[k]);
    }

    private static boolean nativeMapMenuClosed() {
        return !CFG.menuManager.getVisible_InGame_MapModes();
    }

    // Both callers already checked Clock399s43.hudVisible(), including ModalGuard and dialogs.
    private static boolean mapPanelsClear() {
        return nativeMapMenuClosed()
                && (OrderMenu.active == null || !OrderMenu.active.open)
                && ArmyDesk.panel == null && !Hoi4Hud.sideExpanded
                && !Board400.open && !ArmyDesk400.open && !TradeDesk400.open
                && !DipDesk400.open && !LawDesk400.open
                && !CFG.menuManager.getVisible_InGame_FlagAction()
                && !CFG.menuManager.getVisible_InGame_FlagAction_Console()
                && !CommanderLedger399s15.isLedgerOpen();
    }

    private static boolean stateCardPanelsClear() {
        return mapPanelsClear() && !Hoi4Hud.panelBlocking();
    }

    private static boolean tacticalVisible() {
        return stateCardPanelsClear() && Hoi4MobileCmd517.canShowTacticalHud();
    }

    private static void drawHud(SpriteBatch sb) {
        if (nativeMapMenuClosed()) {
            HudClock399s43.draw(sb);
            drawModes(sb);
        } else {
            pressed = 0; // Keep primaryConsumed until release.
        }
        if (stateCardPanelsClear()) Hoi4StateCard539.draw(sb);
        else if (pressed == STATE_CARD) pressed = 0;
        if (tacticalVisible()) {
            // Suppress the nested legacy card call. The root draws it once below.
            drawingTactical = true;
            try { Hoi4TacticalHud517.draw(sb); }
            finally { drawingTactical = false; }
        } else {
            if (pressed == TACTICAL) pressed = 0;
            Hoi4TacticalHud517.hide();
        }
        if (combatCardPanelsClear()) Hoi4MobileCmd517.drawCombatModifierCard(sb);
        else hideCombatCard();
    }

    private static final Color labelInk = new Color(1f, 1f, 1f, 1f), labelBatch = new Color(1f, 1f, 1f, 1f);
    private static final GlyphLayout[] modeLabels = new GlyphLayout[2 * MODES.length];
    private static final float[] baseW = new float[MODES.length], baseH = new float[MODES.length];
    private static final float[] modeScales = new float[MODES.length];
    private static final int[] labelHeights = new int[MODES.length];
    private static BitmapFont labelFont;
    private static int labelWidth;
    private static float labelLimit;
    static {
        for (int i = 0; i < modeLabels.length; i++) modeLabels[i] = new GlyphLayout();
    }

    private static void drawModeLabel(SpriteBatch sb, int i, int x, int y, int w, int h, boolean active) {
        BitmapFont font = CFG.fontMain;
        if (font == null || w <= 4 || h <= 4) return;
        if (labelFont != font || labelWidth != w || labelLimit != labelScale) {
            if (labelFont != font || labelWidth != w) java.util.Arrays.fill(baseW, -1f);
            java.util.Arrays.fill(labelHeights, 0);
            labelFont = font;
            labelWidth = w;
            labelLimit = labelScale;
        }
        float sx = font.getScaleX(), sy = font.getScaleY();
        labelInk.set(font.getColor());
        labelBatch.set(sb.getColor());
        try {
            // GlyphLayout retains the run color, so keep both button states.
            GlyphLayout normal = modeLabels[2 * i], selected = modeLabels[2 * i + 1];
            if (labelHeights[i] != h) {
                labelHeights[i] = 0;
                if (baseW[i] < 0f) {
                    font.getData().setScale(1f);
                    normal.setText(font, MODES[i]);
                    baseW[i] = normal.width;
                    baseH[i] = normal.height;
                }
                modeScales[i] = Math.min(labelScale, Math.min((w - 4) / Math.max(1f, baseW[i]),
                                                             (h - 4) / Math.max(1f, baseH[i])));
                font.getData().setScale(modeScales[i]);
                font.setColor(silver);
                normal.setText(font, MODES[i]);
                font.setColor(gold);
                selected.setText(font, MODES[i]);
                labelHeights[i] = h;
            } else {
                font.getData().setScale(modeScales[i]);
            }
            font.setColor(active ? gold : silver);
            GlyphLayout layout = active ? selected : normal;
            font.draw(sb, layout, x + (int)((w - layout.width) / 2),
                      -y - (int)((h - layout.height) / 2));
        } finally {
            font.getData().setScale(sx, sy);
            font.setColor(labelInk);
            sb.setColor(labelBatch);
        }
    }

    private static void drawModes(SpriteBatch sb) {
        updateModeGeometry();
        int w = buttonW, h = buttonH;
        if (w <= 4 || h <= 4) return;
        HudSkin399s43.draw(sb, PANEL_MAPMODE_BG, modesX, modesY, modesW, modesH);
        int selected = selectedMode();
        for (int i = 0; i < MODES.length; i++) {
            int x = buttonX[i], y = buttonY;
            boolean active = selected == i || pressed == -1-i;
            HudSkin399s43.draw(sb, active ? ACTION_SELECTED : ACTION_NORMAL, x, y, w, h);
            int slot = MM_POL_OFF + 2*i + (active ? 1 : 0);
            Texture icon = tex(slot);
            if (icon == null) {
                slot ^= 1;
                icon = tex(slot);
            }
            boolean hasIcon = drawModeIcon(sb, slot, icon, x);
            drawModeLabel(sb, i, x, hasIcon ? captionY : y, w, hasIcon ? captionH : h - 1, active);
            if (active) highlight(sb, x, y, w, h);
        }
    }

    private static int target(int x, int y, boolean down) {
        // Clock availability includes ModalGuard for every HUD target.
        if (!suppressLegacyTurnButton() || !nativeMapMenuClosed()) {
            hideCombatCard();
            Hoi4TacticalHud517.hide();
            return 0;
        }
        update(MODES.length, -1);
        if (!combatCardVisible()) hideCombatCard();
        else if (down && Hoi4MobileCmd517.handleCombatCardTouch(x, y, true)) return COMBAT_CARD;
        if (tacticalVisible()) {
            if (down ? Hoi4TacticalHud517.touchDown(x, y) : Hoi4TacticalHud517.hit(x, y))
                return TACTICAL;
        } else Hoi4TacticalHud517.hide();
        if (down && stateCardPanelsClear() && Hoi4StateCard539.onTouchDown(x, y)) return STATE_CARD;
        int w = modeW(), h = modeH();
        if (w > 4 && h > 4) {
            for (int i = 0; i < MODES.length; i++) {
                int left = modeX(i), top = modeY(i);
                if (x >= left && x < left + w && y >= top && y < top + h) return -1 - i;
            }
        }
        return HudClock399s43.hit(x, y);
    }

    public static void cancelGesture() {
        Hoi4MobileCmd517.cancelGesture();
        Hoi4TacticalHud517.cancelGesture();
        hideCombatCard();
        pressed = 0;
        gestureSuppressed = true;
    }

    private static boolean cancelMultiTouch() {
        com.badlogic.gdx.Input input = com.badlogic.gdx.Gdx.input;
        if (input == null) return gestureSuppressed;
        if (!input.isTouched()) {
            gestureSuppressed = false;
            return false;
        }
        if (!gestureSuppressed) {
            for (int i = 1, n = input.getMaxPointers(); i < n; i++) {
                if (input.isTouched(i)) {
                    cancelGesture();
                    break;
                }
            }
        }
        return gestureSuppressed;
    }

    public static boolean touchDown(int x, int y) {
        if (cancelMultiTouch()) return false;
        pressed = target(x, y, true);
        primaryConsumed = pressed != 0;
        return primaryConsumed;
    }

    public static boolean touchUp(int x, int y) {
        // Cancellation clears the action, but the HUD still owns this release.
        boolean consumed = primaryConsumed;
        primaryConsumed = false;
        if (cancelMultiTouch()) return consumed;
        int id = pressed;
        pressed = 0;
        if (!combatCardVisible()) {
            hideCombatCard();
            if (id == COMBAT_CARD) return consumed;
        }
        if (id == COMBAT_CARD) {
            Hoi4MobileCmd517.handleCombatCardTouch(x, y, false);
            return true;
        }
        if (id == 0) return consumed;
        if (id == TACTICAL) {
            // The popup may already have closed on down. Never retarget this release.
            if (suppressLegacyTurnButton() && tacticalVisible()) {
                update(MODES.length, -1);
                Hoi4TacticalHud517.touchUp(x, y);
            } else Hoi4TacticalHud517.hide();
            return true;
        }
        if (id == STATE_CARD) {
            if (Clock399s43.hudVisible() && stateCardPanelsClear())
                Hoi4StateCard539.onTouchUp(x, y);
            return true;
        }
        if (target(x, y, false) != id) return true;
        switch (id) {
            case HudClock399s43.GLOBE:
                if (Clock399s43.hudVisible()) WorldTension.open();
                break;
            case -1: case -2: case -3: case -4: case -5:
                selectMode(-1-id);
                break;
            default: HudClock399s43.activate(id);
        }
        return true;
    }

    private static boolean isIgnoredTopBarSlot(int idx, MenuElement e) {
        if (idx == 1 || (idx >= 4 && idx <= 6) || (idx >= 8 && idx <= 12)) return true;
        if (idx < 13 || idx > 15) return false;
        return isBlankOrZero(e.getText());
    }

    private static boolean isBlankOrZero(String s) {
        if (s == null) return true;
        int i = 0, n = s.length();
        while (i < n && s.charAt(i) <= ' ') i++;
        if (i == n) return true;
        if (s.charAt(i) != '0') return false;
        i++;
        while (i < n && s.charAt(i) <= ' ') i++;
        return i == n;
    }

    // Slot 20 is the map legend. Only resource stats can extend the fuel edge.
    private static final int[] TOP_STATS = {19, 2, 3, 16, 17, 18, 21};

    private static int topStatRight(SliderMenu menu) {
        int rowH = AdaptiveUi.rowHeight > 0 ? AdaptiveUi.rowHeight : Math.max(40, CFG.TEXT_HEIGHT * 2);
        int maxRight = 0;
        int n = menu.getMenuElementsSize();
        for (int i : TOP_STATS) {
            if (i >= n) continue;
            MenuElement e = menu.getMenuElement(i);
            if (e == null || !e.getVisible() || e.getWidth() <= 0 || e.getPosY() >= rowH) continue;
            maxRight = Math.max(maxRight, e.getPosX() + e.getWidth());
        }
        return maxRight;
    }

    public static int trimLegacyTopLeftWidth(SliderMenu menu, int origW) {
        if (!Clock399s43.hudVisible() || menu == null || origW <= 0) return origW;
        int maxRight = topStatRight(menu);
        return Math.min(maxRight > 0 ? maxRight : origW, CFG.GAME_WIDTH);
    }

    public static int trimTopBarWidth(SliderMenu menu, int screenStartX, int origW) {
        if (!Clock399s43.hudVisible() || menu == null || origW <= 0) return origW;
        int maxRight = topStatRight(menu);
        int width = menu.getPosX() + maxRight - screenStartX;
        if (maxRight <= 0 || width <= 0) return Math.min(origW, CFG.GAME_WIDTH);
        return Math.min(origW, width);
    }

    public static int trimOverflowBarWidth(SliderMenu menu, int screenStartX, int screenStartY, int origW) {
        if (!Clock399s43.hudVisible() || menu == null || origW <= 0) return origW;
        int baseX = menu.getPosX();
        int baseY = menu.getPosY();
        int bottomLimit = AdaptiveUi.bottom > 0 ? baseY + AdaptiveUi.bottom + 4
                : screenStartY + Math.max(48, CFG.TEXT_HEIGHT * 3);
        int limitRight = screenStartX + origW + 4;
        int maxRight = screenStartX;
        for (int i = 0, n = menu.getMenuElementsSize(); i < n; i++) {
            MenuElement e = menu.getMenuElement(i);
            if (e == null || !e.getVisible() || e.getWidth() <= 0 || e.getHeight() <= 0) continue;
            if (isIgnoredTopBarSlot(i, e)) continue;
            int top = baseY + e.getPosY();
            int left = baseX + e.getPosX();
            int right = left + e.getWidth();
            if (top >= screenStartY - 2 && top < bottomLimit && left >= screenStartX - 4 && right <= limitRight) {
                maxRight = Math.max(maxRight, right);
            }
        }
        if (maxRight <= screenStartX) return 0;
        int pad = Math.max(8, CFG.PADDING * 2);
        return Math.min(origW, (maxRight - screenStartX) + pad);
    }

    private static int selectedMode() {
        if (CFG.viewsManager == null) return -1;
        if (RailConstruction399s38.drawing()) return 4;
        int view = CFG.viewsManager.getActiveViewID();
        if (view < 0) return 0;
        if (view == ViewsManager.VIEW_DIPLOMACY_MODE) return 1;
        if (view == ViewsManager.VIEW_SUPPLIES_MODE) return 2;
        return view == ViewsManager.VIEW_TERRAIN_TYPE_MODE ? 3 : -1;
    }

    private static void selectMode(int mode) {
        if (!Clock399s43.hudVisible()) return;
        if (CFG.viewsManager == null || CFG.game == null || OrderMenu.active != null) return;
        if (mode == 4 && (CFG.SPECTATOR_MODE || SeaMap.specialPicking())) return;
        if (RailConstruction399s38.drawing()) {
            SupplyMap399s36.reset();
            CFG.setRender_3(true);
            if (mode == 4) return;
        }
        int prevView = CFG.viewsManager.getActiveViewID();
        if (mode == 1) {
            SliderMenu inGame = CFG.menuManager.getInGame();
            if (inGame != null) {
                inGame.actionElement(8);
            }
            CFG.setRender_3(true);
            return;
        }
        int next = mode == 0 ? -1 : mode == 3 ? ViewsManager.VIEW_TERRAIN_TYPE_MODE
                : ViewsManager.VIEW_SUPPLIES_MODE;
        if (prevView != next && (mode == 0 || next >= 0)) {
            CFG.viewsManager.setActiveViewID(mode == 0 ? prevView : next, false);
            CFG.setRender_3(true);
        }
        if (prevView == ViewsManager.VIEW_DIPLOMACY_MODE
                && CFG.viewsManager.getActiveViewID() != ViewsManager.VIEW_DIPLOMACY_MODE) {
            CFG.menuManager.setVisible_InGame_CivInfo(false);
        }
        if (mode != 4 || !HubSupply.mode() || !RailDesk399s37.ready()) return;
        int country = SupplyMap399s36.builder;
        int[] job = IndustryRules.country(country).railJob36;
        if (job != null) {
            RailDesk399s37.confirmJob(job, true);
            return;
        }
        int[] origin = RailWorks399s36.extend(country, null, CFG.game.getActiveProvinceID(),
                Game_Calendar.TURN_ID);
        if (origin == null) {
            SupplyMap399s36.note("请先选择己方陆地");
            return;
        }
        CampaignFix.selectHub(-1);
        SupplyMap399s36.draft = origin;
        SupplyMap399s36.editing = true;
        CFG.setRender_3(true);
    }

    public static boolean isLegacyProvinceStatIndex(int idx) {
        return (idx >= 7 && idx <= 13) || (idx >= 15 && idx <= 18) || idx == 21 || idx == 22;
    }

    public static void hideLegacyProvinceStats(SliderMenu menu) {
        if (menu == null) return;
        int size = menu.getMenuElementsSize();
        for (int idx = 7; idx <= 22 && idx < size; idx++) {
            if (!isLegacyProvinceStatIndex(idx)) continue;
            MenuElement el = menu.getMenuElement(idx);
            if (el == null) continue;
            // Keep the geometry of slot 9 for the province card gradient.
            el.setVisible(false);
            el.setClickable(false);
        }
    }

    public static void cleanFlagActionBar(SliderMenu menu) {
        if (menu == null) return;
        int size = menu.getMenuElementsSize();
        if (size > 1) {
            MenuElement chat = menu.getMenuElement(1);
            if (chat != null) {
                chat.setVisible(false);
                chat.setClickable(false);
            }
        }
        if (size > 3) {
            MenuElement save = menu.getMenuElement(3);
            if (save != null) {
                MenuElement flag = menu.getMenuElement(0);
                int minX = Math.max(0, (flag != null && flag.getVisible())
                        ? flag.getPosX() + flag.getWidth() + CFG.PADDING : CFG.PADDING);
                MenuElement opts = menu.getMenuElement(2);
                if (opts != null && opts.getVisible()) {
                    int maxRight = opts.getPosX() - CFG.PADDING;
                    int avail = maxRight - minX;
                    if (avail >= save.getWidth()) {
                        save.setPosX(Math.max(minX, maxRight - save.getWidth()));
                        save.setVisible(true);
                        save.setClickable(true);
                    } else if (avail >= 24) {
                        save.setWidth(avail);
                        save.setPosX(minX);
                        save.setVisible(true);
                        save.setClickable(true);
                    } else {
                        save.setPosX(minX);
                        save.setVisible(false);
                        save.setClickable(false);
                    }
                } else {
                    save.setPosX(Math.max(minX, save.getPosX()));
                    save.setVisible(true);
                    save.setClickable(true);
                }
            }
        }
        if (size > 4) {
            MenuElement stats = menu.getMenuElement(4);
            if (stats != null) {
                stats.setVisible(false);
                stats.setClickable(false);
            }
        }
    }

    public static boolean isLegacyDecisionElement(MenuElement el) {
        if (el == null) return false;
        String name = el.getClass().getName();
        return name.equals("age.of.civilizations2.jakowski.lukasz.Menu_InGame_CivInfo_Stats_Decisions$2")
                || name.equals("age.of.civilizations2.jakowski.lukasz.Menu_InGame_CivInfo_Stats_Decisions$5")
                || name.equals("age.of.civilizations2.jakowski.lukasz.Menu_InGame_CivInfo_Stats_Decisions$6")
                || name.equals("age.of.civilizations2.jakowski.lukasz.Menu_InGame_CivInfo_Stats_Decisions$9")
                || name.equals("age.of.civilizations2.jakowski.lukasz.Menu_InGame_CivInfo_Stats_Decisions$11")
                || name.equals("age.of.civilizations2.jakowski.lukasz.Menu_InGame_CivInfo_Stats_Decisions$12");
    }

    public static void pruneLegacyDecisionsList(java.util.List elements) {
        if (elements == null) return;
        for (int i = elements.size() - 1; i >= 0; i--) {
            Object el = elements.get(i);
            if (el instanceof MenuElement && isLegacyDecisionElement((MenuElement) el)) {
                elements.remove(i);
            }
        }
    }

    public static boolean shouldBlockDecisionClick(MenuElement el) {
        return el == null || !el.getVisible() || isLegacyDecisionElement(el);
    }

    public static void recompactProvinceActionBar(SliderMenu menu) {
        if (menu == null) return;
        int size = menu.getMenuElementsSize();
        for (int i = 1; i <= 6 && i < size; i++) {
            if (i == 2) continue;
            MenuElement el = menu.getMenuElement(i);
            if (el == null) continue;
            el.setVisible(false);
            el.setClickable(false);
        }
        int x = CFG.PADDING;
        for (int i = 0; i < size; i++) {
            MenuElement el = menu.getMenuElement(i);
            if (el != null && el.getVisible()) {
                el.setPosX(x);
                x += el.getWidth() + CFG.PADDING;
            }
        }
    }

    public static boolean shouldBlockBuildClick(MenuElement el) {
        return el == null || !el.getVisible() || isLegacyBuildElement(el);
    }

    public static boolean isLegacyBuildElement(MenuElement el) {
        if (el == null) return false;
        String name = el.getClass().getName();
        return name.endsWith("Menu_InGame_Build$1")
                || name.endsWith("Menu_InGame_Build$4")
                || name.endsWith("Menu_InGame_Build$5")
                || name.endsWith("Menu_InGame_Build$8")
                || name.endsWith("Menu_InGame_Build$9")
                || name.endsWith("Menu_InGame_Build$10")
                || name.endsWith("Menu_InGame_Build$11")
                || name.endsWith("Menu_InGame_Build$12")
                || name.endsWith("Menu_InGame_Build$13")
                || name.endsWith("Menu_InGame_Build$14")
                || name.endsWith("Menu_InGame_Build$15")
                || name.endsWith("Menu_InGame_Build$23")
                || name.endsWith("Menu_InGame_Build$24")
                || name.endsWith("Menu_InGame_Build$25")
                || name.endsWith("Menu_InGame_Build$26")
                || name.endsWith("Menu_InGame_Build$28")
                || name.endsWith("Menu_InGame_Build$29")
                || name.endsWith("Menu_InGame_Build$30")
                || name.endsWith("Menu_InGame_Build$31")
                || name.endsWith("Menu_InGame_Build$32")
                || name.endsWith("Menu_InGame_Build$33");
    }

    private static volatile int reportedTopHudBottom = 0;
    private static volatile long reportedTopHudMs = 0L;

    private static void clearTopHudReport() {
        reportedTopHudBottom = 0;
        reportedTopHudMs = 0L;
    }

    public static void reportTopHudBottom(SliderMenu messagesMenu, int railBottom) {
        if (!suppressLegacyResourceBox()) return;
        int b = Math.max(AdaptiveUi.bottom, railBottom);
        if (messagesMenu != null && messagesMenu.getVisible()) {
            int y = messagesMenu.getPosY();
            for (int i = 0, n = messagesMenu.getMenuElementsSize(); i < n; i++) {
                MenuElement e = messagesMenu.getMenuElement(i);
                if (e != null && e.getVisible()) {
                    b = Math.max(b, y + e.getPosY() + e.getHeight());
                }
            }
        }
        reportedTopHudBottom = Math.min(b, CFG.GAME_HEIGHT / 2);
        reportedTopHudMs = System.currentTimeMillis();
    }

    public static int topHudSafeBottom() {
        int halfHeight = CFG.GAME_HEIGHT / 2;
        if (halfHeight <= 0) return 0;
        int bottom = AdaptiveUi.bottom;
        if (suppressLegacyResourceBox()) {
            bottom = Math.max(bottom, HudLayout399s43.alertsY + HudLayout399s43.alertsH);
            bottom = Math.max(bottom, HudLayout399s43.clockY + HudLayout399s43.clockH);
            if (reportedTopHudBottom > 0 && System.currentTimeMillis() - reportedTopHudMs <= 400L) {
                bottom = Math.max(bottom, reportedTopHudBottom);
            } else {
                clearTopHudReport();
            }
        }
        return Math.max(0, Math.min(halfHeight, bottom));
    }

    public static boolean isAboveTopHud(float topY) {
        return !Float.isNaN(topY) && topY < topHudSafeBottom();
    }

    private static final Color ARMY_MEMBER_MINT = new Color(0.55f, 0.88f, 0.80f, 1f);
    private static final Color CREATE_DISABLED_TEXT = new Color(0.62f, 0.66f, 0.70f, 0.92f);
    private static final Color SILHOUETTE_LIGHT = new Color(0.58f, 0.63f, 0.68f, 0.72f);
    private static final Color SILHOUETTE_CAP = new Color(0.42f, 0.47f, 0.52f, 0.88f);
    private static final Color silhouetteBatch = new Color(1f, 1f, 1f, 1f);

    public static Color armyTransferColor(boolean unauthorized, int incoming, Color hilite, Color full) {
        if (unauthorized) return full;
        if (incoming <= 0) return ARMY_MEMBER_MINT;
        return hilite;
    }

    public static void drawVacantGeneralSilhouette(SpriteBatch sb, int x, int y, int w, int h) {
        if (sb == null || w < 14 || h < 14) return;
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        if (pixel == null) return;
        int size = Math.min(w, h) - 6;
        int left = x + (w - size) / 2, top = y + (h - size) / 2;
        int unit = size / 8;
        int head = size / 3, neck = Math.max(2, size / 5);
        int crown = size / 2, visor = crown + 2 * unit;
        int chin = size / 2, shoulders = chin + unit;
        silhouetteBatch.set(sb.getColor());
        try {
            sb.setColor(0.58f, 0.63f, 0.68f, 0.32f);
            pixel.draw(sb, x + 1, y + 1, w - 2, 1);
            pixel.draw(sb, x + 1, y + h - 2, w - 2, 1);
            pixel.draw(sb, x + 1, y + 2, 1, h - 4);
            pixel.draw(sb, x + w - 2, y + 2, 1, h - 4);
            sb.setColor(SILHOUETTE_CAP);
            pixel.draw(sb, left + (size - crown) / 2, top, crown, unit);
            pixel.draw(sb, left + (size - visor) / 2, top + unit, visor, unit);
            sb.setColor(SILHOUETTE_LIGHT);
            pixel.draw(sb, left + (size - head) / 2, top + 2 * unit, head, chin - 2 * unit);
            pixel.draw(sb, left + (size - neck) / 2, top + chin, neck, unit);
            pixel.draw(sb, left + 2 * unit, top + shoulders, size - 4 * unit, unit);
            pixel.draw(sb, left + unit, top + shoulders + unit, size - 2 * unit, unit);
            pixel.draw(sb, left, top + shoulders + 2 * unit, size, size - shoulders - 2 * unit);
            sb.setColor(Color.WHITE);
        } finally {
            sb.setColor(silhouetteBatch);
        }
    }

    private static boolean isCreateBlockedSubtitle(String sub) {
        return "已是完整集团军".equals(sub) || "计划已锁定".equals(sub) || "所选师已变化".equals(sub);
    }

    public static String createArmyTitle(String sub) {
        return isCreateBlockedSubtitle(sub) ? "暂不能新建" : "+ 新建集团军";
    }

    public static String createArmySubtitle(String sub) {
        return "已是完整集团军".equals(sub) ? "已选全军 · 选部分师可拆分" : (sub == null ? "" : sub);
    }

    public static Color createArmyTitleColor(String sub, Color hilite) {
        return isCreateBlockedSubtitle(sub) ? CREATE_DISABLED_TEXT : hilite;
    }

    private static final Color pillInk = new Color(.96f, .95f, .90f, 1f);
    private static final Color pillBatch = new Color();
    private static final Color pillFont = new Color();
    private static final Color telemetryBatch = new Color();
    private static final Color telemetryFont = new Color();
    private static final StringBuilder telemetryText = new StringBuilder(128);
    private static final String[] ARMY_PREFIX_CACHE = new String[64];
    static {
        for (int n = 1; n < ARMY_PREFIX_CACHE.length; n++) {
            ARMY_PREFIX_CACHE[n] = "第" + n + "集团军";
        }
    }

    public static String battlePlanPrefix(BattlePlans$Plan plan) {
        if (plan == null || CFG.game == null) return "作战计划";
        try {
            int civ = CFG.game.getPlayer(CFG.PLAYER_TURNID).getCivID();
            DivisionModel$State state = DivisionRuntime.state(civ);
            if (state != null && state.armyNumbers != null) {
                Object num = state.armyNumbers.get(Long.valueOf(plan.armySlot));
                if (num instanceof Number) {
                    int number = ((Number) num).intValue();
                    if (number > 0 && number < ARMY_PREFIX_CACHE.length) return ARMY_PREFIX_CACHE[number];
                    if (number > 0) return "第" + number + "集团军";
                }
            }
        } catch (RuntimeException unavailable) {
            // The active player may be unavailable during a turn change.
        }
        return "作战计划";
    }

    public static void drawPlanPillLabel(SpriteBatch sb, String text, int x, int y,
                                         float scale, Color accent) {
        if (sb == null || text == null || text.isEmpty() || !(scale > 0f)
                || Float.isInfinite(scale)) return;
        BitmapFont font = CFG.fontMain;
        GlyphLayout layout = CFG.glyphLayout;
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        if (font == null || layout == null || pixel == null) return;
        float sx = font.getScaleX(), sy = font.getScaleY();
        pillBatch.set(sb.getColor());
        pillFont.set(font.getColor());
        Color edge = accent == null ? gold : accent;
        float r = edge.r, g = edge.g, b = edge.b;
        try {
            font.getData().setScale(scale);
            String norm = GameUiPolish399s9.normalizeGlyphs(text);
            layout.setText(font, norm);
            int padX = Math.max(6, CFG.PADDING + 2);
            int padY = Math.max(3, CFG.PADDING / 2 + 1);
            int left = x - padX, top = y - padY;
            int w = (int)Math.ceil(layout.width) + 2 * padX;
            int h = (int)Math.ceil(layout.height) + 2 * padY;
            sb.setColor(.05f, .08f, .11f, .86f);
            pixel.draw(sb, left, top, w, h);
            sb.setColor(r, g, b, .78f);
            pixel.draw(sb, left, top, w, 1);
            pixel.draw(sb, left, top + h - 1, w, 1);
            pixel.draw(sb, left, top + 1, 1, h - 2);
            pixel.draw(sb, left + w - 1, top + 1, 1, h - 2);
            sb.setColor(r, g, b, 1f);
            pixel.draw(sb, left + 1, top + 1, 3, h - 2);
            sb.setColor(Color.WHITE);
            CFG.drawTextWithShadow(sb, norm, x, y, pillInk);
        } finally {
            font.getData().setScale(sx, sy);
            font.setColor(pillFont);
            sb.setColor(pillBatch);
        }
    }

    private static void drawTelemetryRow(SpriteBatch sb, BitmapFont font, GlyphLayout layout,
                                         int x, int y, int w, int h) {
        font.getData().setScale(1f);
        layout.setText(font, telemetryText);
        float fit = Math.min(w / Math.max(1f, layout.width), h / Math.max(1f, layout.height));
        font.getData().setScale(Math.max(.48f, Math.min(.72f, fit)));
        layout.setText(font, telemetryText);
        if (layout.height > h || layout.width > w) return;
        font.draw(sb, layout, x, -y - (int)((h - layout.height) / 2));
    }

    public static void drawProvinceTelemetry(SliderMenu menu, SpriteBatch sb, int iTranslateX,
                                             int iTranslateY, int cardWidth) {
        if (cardWidth <= 0 || menu == null || sb == null) return;
        try {
            if (!suppressLegacyResourceBox() || CFG.game == null) return;
            int pid = CFG.game.getActiveProvinceID();
            if (pid < 0 || pid >= CFG.game.getProvincesSize()) return;
            Province p = CFG.game.getProvince(pid);
            if (p == null || p.getSeaProvince()) return;
            int x = menu.getPosX() + iTranslateX, y = menu.getPosY() + iTranslateY;
            int h = menu.getHeight();
            int w = Math.min(cardWidth, menu.getWidth());
            if (x + w > CFG.GAME_WIDTH) w = CFG.GAME_WIDTH - x;
            if (w < 120 || h < 44) return;
            int divY = y + (h * 52) / 100;
            int rowAreaY = divY + 3, rowAreaH = y + h - rowAreaY - 3;
            if (divY < y + 20 || rowAreaH < 18) return;
            int rowH = rowAreaH / 2;
            BitmapFont font = CFG.fontMain;
            GlyphLayout layout = CFG.glyphLayout;
            Image pixel = ImageManager.getImage(Images.pix255_255_255);
            if (font == null || layout == null || pixel == null) return;

            int terrain = p.getTerrainTypeID();
            String name = CFG.terrainTypesManager.getName(terrain);
            float defense = CFG.terrainTypesManager.getDefense(terrain);
            boolean supplied = SupplyRules.isSupplied(p);
            int hub = p.getLevelOfSupply(), port = p.getLevelOfPort();
            int forts = p.getLevelOfFort() + p.getLevelOfBunker();
            int civilian = 0, military = 0;
            IndustryRules$Site site = IndustryRules.site(pid);
            if (site == null || site.factories == null) {
                civilian = p.getLevelOfWorkshop();
                military = p.getLevelOfArmoury();
            } else {
                for (int i = 0, n = site.factories.size(); i < n; i++) {
                    Object item = site.factories.get(i);
                    if (!(item instanceof IndustryRules$Factory)) continue;
                    if (((IndustryRules$Factory)item).military) military++;
                    else civilian++;
                }
            }

            float sx = font.getScaleX(), sy = font.getScaleY();
            telemetryBatch.set(sb.getColor());
            telemetryFont.set(font.getColor());
            try {
                sb.setColor(.52f, .62f, .70f, .58f);
                pixel.draw(sb, x + 7, divY, w - 14, 1);
                sb.setColor(Color.WHITE);
                font.setColor(silver);
                telemetryText.setLength(0);
                telemetryText.append("地形 ").append(name == null ? "—" : name);
                if (defense > 0f) telemetryText.append(" 防+").append(Math.round(defense * 100f)).append('%');
                telemetryText.append("  |  补给 ").append(supplied ? "充足" : "短缺");
                if (hub > 0) telemetryText.append(" 枢纽Lv").append(hub);
                drawTelemetryRow(sb, font, layout, x + 7, rowAreaY, w - 14, rowH);

                telemetryText.setLength(0);
                telemetryText.append("要塞 ").append(forts).append("  |  民工 ").append(civilian)
                             .append("  军工 ").append(military);
                if (port > 0) telemetryText.append(" 港口Lv").append(port);
                drawTelemetryRow(sb, font, layout, x + 7, rowAreaY + rowH, w - 14, rowAreaH - rowH);
            } finally {
                font.getData().setScale(sx, sy);
                font.setColor(telemetryFont);
                sb.setColor(telemetryBatch);
            }
        } catch (RuntimeException ignored) {
            // Incomplete province data must never interrupt the rest of the HUD.
        }
    }

    public static void reset() {
        clearTopHudReport();
        Hoi4MobileCmd517.resetAll();
        Hoi4StateCard539.resetSession();
        for (int i = 0; i < hiddenDate.length; i++)
            syncLegacyDate(hiddenDate[i], i == 3 ? 8 : i == 4 ? 0 : i + 10, false);
        pressed = 0;
        Hoi4TacticalHud517.hide();
        Hoi4ArmyQuick517.clearFeedback();
        HudClock399s43.reset();
    }
}
