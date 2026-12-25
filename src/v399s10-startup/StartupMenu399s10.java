package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupMenu399s10 {
    private StartupMenu399s10() {}

    private static final int OPTIONS = 3, EXIT = 4, MUSIC = 5, PREV = 6, NEXT = 7, PANEL = 8, VERSION = 9;
    private static final int[][] RECTS = new int[VERSION + 1][4];
    private static final String[] LABELS = {"继续游戏", "开始游戏", "载入游戏", "游戏选项", "离开游戏",
            "♪ 音乐", "<", ">"};
    private static boolean musicExpanded;
    private static final Color IVORY = new Color(0xFFF0C6FF);
    private static final Color GOLD = new Color(0xE8C582FF);
    private static final Color MUTED = new Color(0x938E81FF);
    private static final Color STAMP = new Color(0xE0CC9EAC);
    private static int width, height, pressedId = -1, downX, downY;
    private static boolean available, dragCancelled;
    private static String civ, date, preview, track, musicLabel;

    public static void onEnter() {
        StartupConfig399s10.ensureLoaded();
        musicExpanded = false;
        invalidateLayout();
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

    private static void invalidateLayout() {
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
        int row = (inner - 4 * gap) * 2 / 11;
        int card = inner - 4 * (row + gap);
        rect(0, x, y, span, card);
        y += card + gap;
        for (int id = 1; id <= EXIT; id++) {
            rect(id, x, y, span, row);
            y += row + gap;
        }

        int bar = Math.round(Math.max(38f, Math.min(56f, h * .06f)));
        int barY = Math.max(12, Math.round(h * .025f));
        int right = w - left;
        int musicW = Math.min(right - left - panelW - gap, bar * (musicExpanded ? 7 : 3));
        int arrow = musicExpanded ? Math.min(bar, musicW / 4) : 0;
        rect(PREV, right - musicW, barY, arrow, bar);
        rect(MUSIC, right - musicW + arrow, barY, musicW - 2 * arrow, bar);
        rect(NEXT, right - arrow, barY, arrow, bar);
        rect(VERSION, left, barY, panelW, bar);
    }

    public static void draw(SpriteBatch oSB, int w, int h) {
        if (w <= 0 || h <= 0) return;
        StartupSave399s10.SavePreview save = StartupSave399s10.CURRENT;
        layout(w, h, save.available);
        StartupAssets399s10.drawVignette(oSB, w, h, .55f);
        int[] r = RECTS[PANEL];
        StartupAssets399s10.drawMenuPanel(oSB, r[0], r[1], r[2], r[3]);
        drawContinue(oSB, save);
        for (int id = 1; id <= EXIT; id++) drawButton(oSB, id);

        if (musicExpanded) {
            String title = StartupMusic399s10.getCurrentTitle();
            if (!title.equals(track)) {
                track = title;
                musicLabel = "♪ " + title;
            }
            drawButton(oSB, PREV);
            drawButton(oSB, NEXT);
        }
        drawButton(oSB, MUSIC);
        r = RECTS[VERSION];
        int pad = r[3] / 4;
        StartupAssets399s10.drawMenuPanel(oSB, r[0], r[1], r[2], r[3]);
        StartupAssets399s10.drawFittedText(oSB, StartupConfig399s10.versionStamp,
                r[0] + pad, r[1], r[2] - 2 * pad, r[3], 1.1f, STAMP, true);
    }

    private static void drawContinue(SpriteBatch b, StartupSave399s10.SavePreview save) {
        int[] r = RECTS[0];
        int x = r[0], y = r[1], w = r[2], h = r[3];
        if (!StartupAssets399s10.drawHudButton(b, x, y, w, h, available, pressedId == 0))
            StartupAssets399s10.drawMenuPanel(b, x, y, w, h);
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
        boolean down = pressedId == id;
        if (!StartupAssets399s10.drawHudButton(b, x, y, w, h, id == 1, down))
            StartupAssets399s10.drawMenuPanel(b, x, y, w, h);
        String label = id == MUSIC && musicExpanded ? musicLabel : LABELS[id];
        StartupAssets399s10.drawFittedText(b, label, x + w / 12, y + h / 5 + (down ? 1 : 0),
                w - 2 * (w / 12), h - 2 * (h / 5), id == 1 ? 1.3f : 1f, id >= MUSIC ? GOLD : IVORY, true);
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
            case OPTIONS:
                CFG.goToMenu2 = Menu.eMAINMENU;
                CFG.menuManager.setViewID(Menu.eSETTINGS);
                break;
            case EXIT:
                CFG.setDialogType(Dialog.EXIT_GAME);
                break;
            case MUSIC:
                musicExpanded = !musicExpanded;
                invalidateLayout();
                break;
            case PREV:
                StartupMusic399s10.prevTrack();
                break;
            case NEXT:
                StartupMusic399s10.nextTrack();
                break;
        }
        return true;
    }
}
