package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;

import static age.of.civilizations2.jakowski.lukasz.HudSkin399s43.*;
public final class HudRoot399s43 {
    private HudRoot399s43() {}
    private static final String[] MODES = {"政治", "外交", "补给", "地形", "铁路"};
    private static final Color hudColor=new Color();
    private static int pressed;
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
        return suppressLegacyTurnButton();
    }

    public static boolean suppressLegacyTensionGlobe() {
        return Clock399s43.hudVisible();
    }

    public static boolean suppressLegacyTurnButton() {
        return Clock399s43.hudVisible();
    }

    public static void draw(SpriteBatch oSB) {
        if (Clock399s43.hudVisible()) Clock399s43.pumpBackgroundTurn();
        if (pressed != 0 || gestureSuppressed) cancelMultiTouch();
        if (!suppressLegacyTurnButton()) {
            pressed = 0;
            return;
        }
        if (oSB == null) return;
        update(MODES.length, 0);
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
    private static final Color frameColor = new Color();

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

    private static void drawHud(SpriteBatch sb) {
        HudClock399s43.draw(sb);
        int w = modeW(), h = modeH();
        if (w <= 4 || h <= 4) return;
        HudSkin399s43.draw(sb, PANEL_MAPMODE_BG, modesX, modesY, modesW, modesH);
        int selected = selectedMode();
        float labelScale = Math.max(.55f, Math.min(.85f, .55f + (modeHeight - 60) * .30f / 60f));
        int captionH = Math.min(h / 2, Math.max(12, Math.round(CFG.TEXT_HEIGHT * labelScale) + 4));
        int iconPad = Math.max(2, Math.min(w, h) / 26);
        for (int i = 0; i < MODES.length; i++) {
            int x = modeX(i), y = modeY(i);
            boolean active = selected == i || pressed == -1-i;
            HudSkin399s43.draw(sb, active ? ACTION_SELECTED : ACTION_NORMAL, x, y, w, h);
            int slot = MM_POL_OFF + 2*i + (active ? 1 : 0);
            Texture icon = tex(slot);
            if (icon == null) {
                slot ^= 1;
                icon = tex(slot);
            }
            int labelH = captionH;
            int room = h - labelH - iconPad - 1;
            if (icon != null && room > 0 && w > 2 * iconPad && icon.getWidth() > 0 && icon.getHeight() > 0) {
                float scale = Math.min((w - 2f * iconPad) / icon.getWidth(), (float)room / icon.getHeight());
                int iw = Math.max(1, Math.round(icon.getWidth() * scale));
                int ih = Math.max(1, Math.round(icon.getHeight() * scale));
                HudSkin399s43.draw(sb, slot, x + (w - iw) / 2, y + iconPad + (room - ih) / 2, iw, ih);
            } else {
                labelH = h - 1;
            }
            HudClock399s43.label(sb, MODES[i], x, y + h - labelH - 1, w, labelH,
                                 active ? gold : silver, labelScale);
            if (active) highlight(sb, x, y, w, h);
        }
    }

    private static int target(int x, int y) {
        // Clock availability includes ModalGuard for every HUD target.
        if (!suppressLegacyTurnButton() || CFG.menuManager.getVisible_InGame_MapModes()) return 0;
        update(MODES.length, 0);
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
        primaryConsumed = false;
        if (cancelMultiTouch()) return false;
        pressed = target(x, y);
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
        if (id == 0) return consumed;
        if (target(x, y) != id) return true;
        switch (id) {
            case HudClock399s43.GLOBE:
                if (Clock399s43.available()) WorldTension.open();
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
        if (!Clock399s43.available()) return;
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

    public static void reset() {
        for (int i = 0; i < hiddenDate.length; i++)
            syncLegacyDate(hiddenDate[i], i == 3 ? 8 : i == 4 ? 0 : i + 10, false);
        pressed = 0;
        HudClock399s43.reset();
    }
}
