package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupMenu399s10 {
    private StartupMenu399s10() {}

    private static final int MAIN = 0, SINGLE = 1;
    private static final int PLAY = 10, CREDITS = 11, BACK = 12, PANEL = 13, MUSIC = 14, VERSION = 15;
    private static final int[][] RECTS = new int[16][4];
    private static final int[] PRIMARY = {PLAY, 5, CREDITS, 7};
    private static final int[] TOOLS = {3, 4, 6};
    private static final String[] LABELS = {"继续游戏", "开始游戏", "载入游戏", "编辑器", "教程",
            "游戏选项", "成就", "离开游戏", "<", ">", "单人游戏", "制作名单", "返回"};
    private static int page;
    private static boolean credits;
    private static final Color IVORY = new Color(0xFFF0C6FF);
    private static final Color GOLD = new Color(0xE8C582FF);
    private static final Color MUTED = new Color(0x938E81FF);
    private static final Color STAMP = new Color(0xE0CC9EAC);
    private static int width, height, pressedId = -1, downX, downY;
    private static boolean available, dragCancelled;
    private static String civ, date, preview, track, musicLabel;

    public static void onEnter() {
        StartupConfig399s10.ensureLoaded();
        changePage(MAIN, false);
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

    private static void changePage(int next, boolean showCredits) {
        page = next;
        credits = showCredits;
        cancelTouch();
        width = 0;
        for (int i = 0; i < PANEL; i++) rect(i, 0, 0, 0, 0);
    }

    private static void layout(int w, int h, boolean hasSave) {
        if (w == width && h == height && available == hasSave) return;
        width = w;
        height = h;
        available = hasSave;
        cancelTouch();
        int left = Math.round(w * .035f);
        int panelW = Math.round(w * Math.max(.22f, Math.min(.26f, .24f * StartupConfig399s10.uiScale)));
        int panelH = Math.round(h * .40f);
        int top = h - panelH - Math.round(h * .05f);
        int gap = Math.max(1, panelH / 80), pad = gap * 3;
        int x = left + pad, span = panelW - 2 * pad, y = top + pad;
        int inner = panelH - 2 * pad;
        rect(PANEL, left, top, panelW, panelH);
        if (page == MAIN) {
            int row = (inner - 5 * gap) * 5 / 23;
            for (int id : PRIMARY) {
                rect(id, x, y, span, row);
                y += row + gap;
            }
            y += gap;
            int col = (span + gap) / 3;
            for (int i = 0; i < TOOLS.length; i++) {
                rect(TOOLS[i], x + i * col, y, i == 2 ? span - 2 * col : col - gap, top + panelH - pad - y);
            }
        } else {
            int row = (inner - 3 * gap) * 2 / 9;
            int card = inner - 3 * (row + gap);
            rect(0, x, y, span, card);
            y += card + gap;
            rect(1, x, y, span, row);
            rect(2, x, y + row + gap, span, row);
            rect(BACK, x, y + 2 * (row + gap), span, row);
        }

        int bar = Math.round(Math.max(38f, Math.min(66f, h * .068f)));
        int barW = Math.round(Math.max(240f, Math.min(560f, w * .28f)));
        int barY = Math.max(12, Math.round(h * .025f));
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
        rect(VERSION, left, barY, panelW, bar);
    }

    public static void draw(SpriteBatch oSB, int w, int h) {
        if (w <= 0 || h <= 0) return;
        StartupSave399s10.SavePreview save = StartupSave399s10.CURRENT;
        layout(w, h, save.available);
        StartupAssets399s10.drawVignette(oSB, w, h, .55f);
        int[] r = RECTS[PANEL];
        StartupAssets399s10.drawGoldCard(oSB, r[0], r[1], r[2], r[3], false, false);
        if (page == MAIN) {
            for (int id : PRIMARY) drawButton(oSB, id);
            for (int id : TOOLS) drawButton(oSB, id);
        } else {
            drawContinue(oSB, save);
            drawButton(oSB, 1);
            drawButton(oSB, 2);
            drawButton(oSB, BACK);
        }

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
        StartupAssets399s10.drawGoldCard(oSB, r[0], r[1], r[2], r[3], false, false);
        StartupAssets399s10.drawFittedText(oSB, StartupConfig399s10.versionStamp,
                r[0] + pad, r[1], r[2] - 2 * pad, r[3], 1.1f, STAMP, true);
        if (credits) {
            StartupAssets399s10.drawVignette(oSB, w, h, .85f);
            int x = w / 3, y = h / 3, line = h / 15;
            StartupAssets399s10.drawGoldCard(oSB, x, y, x, 5 * line, false, true);
            int tx = x + pad, tw = x - 2 * pad;
            StartupAssets399s10.drawFittedText(oSB, "制作名单", tx, y + line / 2, tw, line, 1.2f, GOLD, true);
            StartupAssets399s10.drawFittedText(oSB, "原作  Łukasz Jakowski", tx, y + 2 * line, tw, line, 1f, IVORY, true);
            StartupAssets399s10.drawFittedText(oSB, "点击任意位置返回", tx, y + 7 * line / 2, tw, line, .8f, GOLD, true);
        }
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
        StartupAssets399s10.drawFittedText(b, LABELS[0], tx, y + h / 10, tw, h * 4 / 10,
                1.15f, available ? IVORY : MUTED, !flag);
        StartupAssets399s10.drawFittedText(b, available ? preview : StartupConfig399s10.noSaveText,
                tx, y + h * 55 / 100, tw, h * 3 / 10, .8f, available ? GOLD : MUTED, !flag);
    }

    private static void drawButton(SpriteBatch b, int id) {
        int[] r = RECTS[id];
        int x = r[0], y = r[1], w = r[2], h = r[3];
        boolean down = !credits && pressedId == id;
        boolean drawn;
        if (id == 1) drawn = GameUiPolish399s9.drawHoi4AcceptButton(b, x, y, w, h, down, true);
        else if (id == 7) drawn = GameUiPolish399s9.drawHoi4CloseButton(b, x, y, w, h, down);
        else drawn = GameUiPolish399s9.drawHoi4SteelButton(b, x, y, w, h, down, false, true);
        if (!drawn) StartupAssets399s10.drawBrassBox(b, x, y, w, h, down, down);
        String label = LABELS[id];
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
        if (credits) return CREDITS;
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
            case PLAY:
                changePage(SINGLE, false);
                break;
            case BACK:
                changePage(MAIN, false);
                break;
            case CREDITS:
                changePage(MAIN, !credits);
                break;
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
