package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupMenu399s10 {
    private StartupMenu399s10() {}

    private static final int PANEL = 10, CREST = 11, RULE = 12, MUSIC = 13, VERSION = 14;
    private static final int[][] RECTS = new int[15][4];
    private static final Color IVORY = new Color(0xFFF0C6FF);
    private static final Color GOLD = new Color(0xE8C582FF);
    private static final Color MUTED = new Color(0x938E81FF);
    private static final Color STAMP = new Color(0xE0CC9EAC);
    private static int width, height, pressedId = -1, downX, downY;
    private static boolean available, dragCancelled;
    private static String civ, date, preview, track, musicLabel;

    public static void onEnter() {
        StartupConfig399s10.ensureLoaded();
        width = 0;
        cancelTouch();
        StartupSave399s10.pendingNewGameDispatch = false;
        StartupSave399s10.refresh(true);
    }

    public static void onLeave() {
        cancelTouch();
        StartupSave399s10.disposeOwnedFlag();
    }

    public static void cancelTouch() {
        pressedId = -1;
        dragCancelled = false;
    }

    private static void rect(int id, int x, int y, int w, int h) {
        int[] r = RECTS[id];
        r[0] = x;
        r[1] = y;
        r[2] = w;
        r[3] = h;
    }

    private static void layout(int w, int h, boolean hasSave) {
        if (w == width && h == height && available == hasSave) return;
        width = w;
        height = h;
        available = hasSave;
        pressedId = -1;
        float dp = CFG.DENSITY > 0f ? CFG.DENSITY : 1f;
        int left = Math.min(w / 12, Math.round(Math.max(18 * dp, Math.min(54 * dp, w * .045f))));
        int panelW = Math.round(Math.max(260f, Math.min(w * .42f, w * .31f * StartupConfig399s10.uiScale)));
        int panelH = Math.round(Math.max(340f, Math.min(h * .84f, h * .78f)));
        int top = Math.round(h * .11f);
        int pad = panelW / 16, gap = Math.max(1, panelH / 55);
        int x = left + pad, span = panelW - 2 * pad;
        rect(PANEL, left, top, panelW, panelH);
        int crestH = Math.min(panelW / 4, top * 3 / 2);
        int crestW = Math.round(panelW * 1.06f);
        rect(CREST, left + (panelW - crestW) / 2, top - crestH / 2, crestW, crestH);
        int y = top + crestH / 2 + gap;
        int unit = top + panelH - y - 8 * gap;
        int card = unit * 24 / 100, play = unit / 5, load = unit * 16 / 100;
        int row = unit * 13 / 100, col = (span - gap) / 2;
        rect(0, x, y, span, card);
        y += card + gap;
        rect(1, x, y, span, play);
        y += play + gap;
        rect(2, x, y, span, load);
        y += load + gap;
        rect(RULE, x, y, span, 1);
        y += gap;
        for (int i = 3; i <= 6; i += 2) {
            rect(i, x, y, col, row);
            rect(i + 1, x + col + gap, y, span - col - gap, row);
            y += row + gap;
        }
        rect(7, x, y, span, top + panelH - y - 2 * gap);

        int bar = Math.round(Math.max(38f, Math.min(66f, h * .068f)));
        int barW = Math.round(Math.max(240f, Math.min(560f, w * .28f)));
        int barY = Math.max(12, Math.round(h * .025f)), right = w - pad;
        int button = bar * 4 / 5, inset = (bar - button) / 2;
        int musicRight = w - Math.min(pad / 2, w / 8);
        int minBarW = Math.min(musicRight, 2 * button + 3 * inset);
        int musicX = Math.min(musicRight - minBarW, Math.max(left + panelW + pad, musicRight - barW));
        inset = Math.min(inset, minBarW / 5);
        button = Math.min(button, (minBarW - 3 * inset) / 2);
        int buttonY = barY + (bar - button) / 2;
        rect(MUSIC, musicX, barY, musicRight - musicX, bar);
        rect(9, musicRight - inset - button, buttonY, button, button);
        rect(8, musicRight - 2 * (inset + button), buttonY, button, button);
        int stampW = Math.min(panelW, right - left - panelW - pad);
        rect(VERSION, right - stampW, h - barY - bar, stampW, bar);
    }

    public static void draw(SpriteBatch oSB, int w, int h) {
        if (w <= 0 || h <= 0) return;
        StartupSave399s10.SavePreview save = StartupSave399s10.CURRENT;
        layout(w, h, save.available);
        StartupAssets399s10.drawVignette(oSB, w, h, .55f);
        int[] r = RECTS[PANEL];
        StartupAssets399s10.drawMenuPanel(oSB, r[0], r[1], r[2], r[3]);
        r = RECTS[CREST];
        StartupAssets399s10.drawStartupCrest(oSB, r[0], r[1], r[2], r[3],
                StartupConfig399s10.menuTitle, StartupConfig399s10.menuSubtitle);
        drawContinue(oSB, save);
        drawButton(oSB, 1);
        drawButton(oSB, 2);
        r = RECTS[RULE];
        CountryPanelChrome399s9.drawSpiritRule(oSB, r[0], r[1], r[2]);
        for (int id = 3; id <= 7; id++) drawButton(oSB, id);

        String title = StartupMusic399s10.getCurrentTitle();
        if (!title.equals(track)) {
            track = title;
            musicLabel = "♪ " + title;
        }
        r = RECTS[MUSIC];
        StartupAssets399s10.drawBrassBox(oSB, r[0], r[1], r[2], r[3], false, false);
        int pad = r[3] / 4;
        int titleW = Math.max(0, RECTS[8][0] - r[0] - 2 * pad);
        if (titleW > 0) StartupAssets399s10.drawFittedText(oSB, musicLabel, r[0] + pad, r[1],
                titleW, r[3], .82f, GOLD, false);
        drawButton(oSB, 8);
        drawButton(oSB, 9);
        r = RECTS[VERSION];
        StartupAssets399s10.drawFittedText(oSB, StartupConfig399s10.versionStamp,
                r[0], r[1], r[2], r[3], 1.1f, STAMP, true);
    }

    private static void drawContinue(SpriteBatch b, StartupSave399s10.SavePreview save) {
        int[] r = RECTS[0];
        int x = r[0], y = r[1], w = r[2], h = r[3];
        StartupAssets399s10.drawGoldCard(b, x, y, w, h, pressedId == 0, available);
        if (available && (preview == null || civ != save.civName || date != save.gameDate)) {
            civ = save.civName;
            date = save.gameDate;
            preview = civ + " · " + date;
        }
        int pad = w / 20, tx = x + pad;
        boolean flag = available && save.flagImage != null;
        if (flag) {
            int fw = Math.min(w / 4, h), fh = fw * 2 / 3, fy = y + (h - fh) / 2;
            float color = b.getPackedColor();
            try {
                b.setColor(Color.WHITE);
                save.flagImage.draw(b, tx, fy - save.flagImage.getHeight(), fw, fh);
                GameUiPolish399s9.drawTopFlagFrameOverlay(b, tx, fy, fw, fh);
            } finally {
                b.setPackedColor(color);
            }
            tx += fw + pad;
        }
        int tw = x + w - pad - tx;
        StartupAssets399s10.drawFittedText(b, StartupConfig399s10.menuButtons[0], tx, y + h / 10, tw, h * 4 / 10,
                1.15f, available ? IVORY : MUTED, !flag);
        StartupAssets399s10.drawFittedText(b, available ? preview : StartupConfig399s10.noSaveText,
                tx, y + h * 55 / 100, tw, h * 3 / 10, .8f, available ? GOLD : MUTED, !flag);
    }

    private static void drawButton(SpriteBatch b, int id) {
        int[] r = RECTS[id];
        int x = r[0], y = r[1], w = r[2], h = r[3];
        boolean down = pressedId == id;
        boolean drawn;
        if (id == 1) drawn = GameUiPolish399s9.drawHoi4AcceptButton(b, x, y, w, h, down, true);
        else if (id == 7) drawn = GameUiPolish399s9.drawHoi4CloseButton(b, x, y, w, h, down);
        else drawn = GameUiPolish399s9.drawHoi4SteelButton(b, x, y, w, h, down, false, true);
        if (!drawn) StartupAssets399s10.drawBrassBox(b, x, y, w, h, down, down);
        String label = id < 8 ? StartupConfig399s10.menuButtons[id] : id == 8 ? "<" : ">";
        StartupAssets399s10.drawFittedText(b, label, x + w / 12, y + h / 5 + (down ? 1 : 0),
                w - 2 * (w / 12), h - 2 * (h / 5), id == 1 ? 1.3f : 1f, id >= 8 ? GOLD : IVORY, true);
    }

    private static boolean blocked() {
        MenuManager mm = CFG.menuManager;
        if (mm != null && (mm.getDialogMenu() == null || !mm.getDialogMenu().getVisible())
                && (mm.getKeyboard() == null || !mm.getKeyboard().getVisible())) return false;
        cancelTouch();
        return true;
    }

    // Touch forwards top-origin coordinates to MenuManager.actionDown/actionUp.
    private static int hit(int x, int y) {
        for (int id = available && StartupSave399s10.CURRENT.available ? 0 : 1; id < PANEL; id++) {
            int[] r = RECTS[id];
            if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) return id;
        }
        return -1;
    }

    public static boolean touchDown(int screenX, int screenY) {
        if (blocked()) return false;
        downX = screenX;
        downY = screenY;
        dragCancelled = false;
        pressedId = hit(screenX, screenY);
        return true;
    }

    public static boolean touchDragged(int screenX, int screenY) {
        if (blocked()) return false;
        long dx = screenX - downX, dy = screenY - downY, limit = Math.max(40L, CFG.PADDING * 8L);
        if (dx * dx + dy * dy > limit * limit) {
            dragCancelled = true;
            pressedId = -1;
        }
        return true;
    }

    public static boolean touchUp(int screenX, int screenY) {
        if (!touchDragged(screenX, screenY)) return false;
        int id = pressedId;
        pressedId = -1;
        if (dragCancelled || id < 0 || hit(screenX, screenY) != id) return true;
        StartupMusic399s10.playClick();
        switch (id) {
            case 0:
                StartupSave399s10.continueLatest();
                break;
            case 1:
                if (SaveManager.gameCanBeContinued) CFG.setDialogType(Dialog.ALL_NOT_SAVED_PROGRESS_WILL_BE_LOST);
                else Menu_Games.clickNewGame();
                break;
            case 2:
                StartupSave399s10.pendingNewGameDispatch = false;
                CFG.menuManager.setViewID(Menu.eLOADGAME);
                CFG.menuManager.setOrderOfMenu_LoadGame();
                break;
            case 3:
                SaveManager.gameCanBeContinued = false;
                CFG.menuManager.setViewID(Menu.eEDITOR);
                break;
            case 4:
                CFG.setDialogType(Dialog.START_TUTORIAL);
                break;
            case 5:
                CFG.goToMenu2 = Menu.eMAINMENU;
                CFG.menuManager.setViewID(Menu.eSETTINGS);
                break;
            case 6:
                CFG.menuManager.setViewID(Menu.eACHIEVEMENTS);
                break;
            case 7:
                CFG.setDialogType(Dialog.EXIT_GAME);
                break;
            case 8:
                StartupMusic399s10.prevTrack();
                break;
            case 9:
                StartupMusic399s10.nextTrack();
                break;
        }
        return true;
    }
}
