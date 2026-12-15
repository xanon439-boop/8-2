package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

public final class StartupDispatch399s10 {
    private StartupDispatch399s10() {}

    private static boolean visible = false;
    private static boolean suppressSession = false;
    private static final Color SHADE = new Color(.02f, .03f, .04f, .66f);
    private static final Color STEEL = new Color(0x1A232DFF);
    private static final Color INK = new Color(.15f, .11f, .07f, 1f);
    private static final Color RULE = new Color(.39f, .26f, .13f, .78f);
    private static final Color WASH = new Color(.32f, .19f, .06f, .13f);
    private static final Color GOLD = new Color(1f, .88f, .59f, 1f);
    private static final Color GREEN = new Color(.06f, .31f, .21f, 1f);
    private static final int BODY = 1, CHECK = 2, ACCEPT = 3;
    private static Civilization civ;
    private static String dateText, country, leader, summary, first, second;
    private static String report;
    private static int lastWrapW, screenW, screenH, bodyX, bodyW;
    private static String[] lines;
    private static int left, top, width, height, paperY, footer, bodyY, rowH, rows;
    private static int crestH, footerH, adviceY, adviceH, pad, buttonH, headerH;
    private static int buttonX, buttonW, capture, startY, startRow, scroll;

    public static void onEnterGame() {
        try {
            prepareDispatch();
        } catch (Throwable ignored) {
            visible = false;
        }
    }

    private static void prepareDispatch() {
        boolean isNew = StartupSave399s10.pendingNewGameDispatch;
        StartupSave399s10.pendingNewGameDispatch = false;
        dismiss();
        if (CFG.SPECTATOR_MODE || !isNew || suppressSession || CFG.game == null
                || CFG.game.getPlayersSize() <= 0 || CFG.game.getPlayer(0) == null) return;
        int civId = CFG.game.getPlayer(0).getCivID();
        if (civId <= 0 || civId >= CFG.game.getCivsSize()) return;
        civ = CFG.game.getCiv(civId);
        if (civ == null) return;
        StartupConfig399s10.ensureLoaded();
        StartupLobbyData399s10.ensure(civId);
        dateText = Game_Calendar.getCurrentDate();
        country = StartupLobbyData399s10.civName;
        leader = "领袖  " + StartupLobbyData399s10.leaderName;
        String stability = Math.round(Math.max(0f, Math.min(1f, civ.getStability())) * 1000f) / 10f + "%";
        String warSupport = Math.round(Math.max(0f, Math.min(100f, WarSupportRules.value(civ))) * 10f) / 10f + "%";
        String dockyards = StartupLobbyData399s10.liveDockyards(civ);
        summary = "民工 " + StartupLobbyData399s10.civFactoriesStr + "    军工 " + StartupLobbyData399s10.milFactoriesStr
                + "    船坞 " + dockyards + "    稳定度 " + stability + "    战争支持度 " + warSupport;
        String civTag = StartupLobbyData399s10.civTag;
        boolean hasFocus = StartupLobbyData399s10.focusCount > 0;
        String[] advice = StartupConfig399s10.resolveDispatchAdvice(civTag, country, hasFocus);
        report = format(StartupConfig399s10.resolveDispatchReport(civTag, country), dockyards, stability, warSupport);
        first = format(advice != null && advice.length > 0 && advice[0] != null ? advice[0] : "", dockyards, stability, warSupport);
        second = format(advice != null && advice.length > 1 && advice[1] != null ? advice[1] : "", dockyards, stability, warSupport);
        layout();
        visible = true;
    }

    private static void rewrap() {
        lastWrapW = bodyW;
        screenW = CFG.GAME_WIDTH;
        screenH = CFG.GAME_HEIGHT;
        capture = 0;
        // Match Pick368.wrapAll's fallback for a single telegram paragraph.
        try {
            List<String> wrapped = OrderMenu.wrap(report, Math.max(1, Math.round(lastWrapW / fontScale(rowH))));
            lines = wrapped == null || wrapped.isEmpty() ? new String[] { report }
                    : wrapped.toArray(new String[wrapped.size()]);
        } catch (RuntimeException ex) {
            lines = new String[] { report };
        }
    }

    private static String format(String template, String dockyards, String stability, String warSupport) {
        return GameUiPolish399s9.normalizeGlyphs(StartupConfig399s10.formatTemplate(template, country,
                StartupLobbyData399s10.leaderName, StartupLobbyData399s10.civFactoriesStr,
                StartupLobbyData399s10.milFactoriesStr, dockyards, stability, warSupport,
                StartupLobbyData399s10.spiritCount > 0 && StartupLobbyData399s10.spiritNames != null
                        && StartupLobbyData399s10.spiritNames.length > 0 ? StartupLobbyData399s10.spiritNames[0] : null,
                StartupLobbyData399s10.focusCount > 0 && StartupLobbyData399s10.focusNames != null
                        && StartupLobbyData399s10.focusNames.length > 0 ? StartupLobbyData399s10.focusNames[0] : null));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void layout() {
        int sw = CFG.GAME_WIDTH, sh = CFG.GAME_HEIGHT;
        float sc = StartupConfig399s10.uiScale;
        width = clamp(Math.round(sw * 0.68f * sc), 440, Math.round(sw * 0.86f));
        height = clamp(Math.round(sh * 0.82f * sc), 340, Math.round(sh * 0.90f));
        left = (sw - width) / 2;
        top = (sh - height) / 2;
        pad = Math.round(height * .025f);
        crestH = Math.round(height * .16f);
        paperY = top + crestH - crestH / 4;
        footerH = clamp(Math.round(height * .115f), 50, 108);
        footer = top + height - footerH;
        buttonH = footerH - pad / 2;
        buttonW = width * 2 / 5;
        buttonX = left + width - buttonW - pad;
        bodyX = left + 3 * pad;
        bodyW = width - 7 * pad;
        headerH = Math.round(height * .135f);
        bodyY = paperY + 3 * pad + headerH + headerH / 2;
        rowH = Math.max(Math.round(CFG.TEXT_HEIGHT * 1.50f), Math.round(height * .048f));
        adviceH = Math.max(rowH * 3, Math.round(height * .17f));
        adviceH = Math.min(adviceH, footer - bodyY - 16);
        adviceY = footer - adviceH;
        int availBodyH = Math.max(12, footer - adviceH - bodyY - 4);
        rowH = Math.min(rowH, availBodyH);
        rows = Math.max(1, availBodyH / rowH);
        if (lines == null || lastWrapW != bodyW || screenW != CFG.GAME_WIDTH || screenH != CFG.GAME_HEIGHT)
            rewrap();
    }

    public static boolean isVisible() { return visible; }

    public static void dismiss() {
        visible = false;
        capture = scroll = startRow = startY = 0;
        civ = null;
        lines = null;
        report = dateText = country = leader = summary = first = second = null;
    }

    private static void fill(SpriteBatch b, int x, int y, int w, int h, Color color) {
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        AdaptiveUi$Theme.rect(b, x, y - (pixel != null ? pixel.getHeight() : 0), w, h, color);
    }

    private static float fontScale(int h) {
        return .68f * h / Math.max(1, CFG.TEXT_HEIGHT);
    }

    private static void ink(SpriteBatch b, String text, int x, int y, int w, int h) {
        StartupAssets399s10.drawFittedText(b, text, x, y, w, h, fontScale(h), INK, false);
    }

    public static void draw(SpriteBatch oSB) {
        if (!visible) return;
        float saved = oSB.getPackedColor();
        try {
            layout();
            if (lines == null) return;
            scroll = Math.min(scroll, Math.max(0, lines.length - rows));
            fill(oSB, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, SHADE);
            StartupAssets399s10.drawVignette(oSB, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, .85f);
            StartupAssets399s10.drawMenuPanel(oSB, left, top, width, height);
            StartupAssets399s10.drawStartupCrest(oSB, left, top - crestH / 4, width, crestH,
                    StartupConfig399s10.dispatchHeader, null);
            StartupAssets399s10.drawDispatchPaper(oSB, left + pad, paperY, width - 2 * pad, footer - paperY - pad / 2);
            int x = bodyX, w = bodyW + pad, y = paperY + 2 * pad;
            int fw = headerH * 3 / 2;
            if (civ != null && !civ.getFlag_IsNull() && civ.getFlag() != null) {
                Image flag = civ.getFlag();
                flag.draw(oSB, x, y - flag.getHeight(), fw, headerH);
            } else {
                fill(oSB, x, y, fw, headerH, STEEL);
            }
            GameUiPolish399s9.drawTopFlagFrameOverlay(oSB, x, y, fw, headerH);
            int tx = x + fw + pad, tw = w - fw - pad;
            ink(oSB, country, tx, y, tw * 2 / 3, headerH / 2);
            ink(oSB, dateText, tx + tw * 2 / 3, y, tw / 3, headerH / 2);
            ink(oSB, leader, tx, y + headerH / 2, tw, headerH / 2);
            y += headerH + pad / 2;
            fill(oSB, x, y, w, headerH / 2, WASH);
            ink(oSB, summary, x + pad / 2, y, w - pad, headerH / 2);
            for (int i = 0; i < rows && i + scroll < lines.length; i++)
                ink(oSB, lines[scroll + i], bodyX, bodyY + i * rowH, bodyW, rowH);
            if (lines.length > rows) {
                int track = rows * rowH, thumb = Math.max(pad, track * rows / lines.length);
                fill(oSB, x + bodyW, bodyY, pad / 3, track, WASH);
                fill(oSB, x + bodyW, bodyY + scroll * (track - thumb) / (lines.length - rows), pad / 3, thumb, RULE);
            }
            int line = adviceH / 3;
            fill(oSB, x, adviceY, w, 1, RULE);
            fill(oSB, x, adviceY + adviceH - 1, w, 1, RULE);
            fill(oSB, x, adviceY, 1, adviceH, RULE);
            fill(oSB, x + w - 1, adviceY, 1, adviceH, RULE);
            ink(oSB, StartupConfig399s10.dispatchAdviceTitle, x + pad, adviceY, w - 2 * pad, line);
            ink(oSB, first, x + pad, adviceY + line, w - 2 * pad, line);
            ink(oSB, second, x + pad, adviceY + 2 * line, w - 2 * pad, line);
            int box = buttonH / 2, cx = left + pad, cy = footer + (buttonH - box) / 2;
            StartupAssets399s10.drawBrassBox(oSB, cx, cy, box, box, suppressSession, capture == CHECK);
            if (suppressSession) {
                int stroke = Math.max(2, box / 10);
                for (int i = 0; i < box / 5; i++)
                    fill(oSB, cx + box / 5 + i, cy + box / 2 + i, stroke, stroke, GOLD);
                for (int i = 0; i < box * 2 / 5; i++)
                    fill(oSB, cx + box * 2 / 5 + i, cy + box * 7 / 10 - i, stroke, stroke, GOLD);
            }
            tx = cx + box + pad;
            StartupAssets399s10.drawFittedText(oSB, StartupConfig399s10.dispatchSuppressLabel, tx, footer,
                    buttonX - tx - pad, buttonH, fontScale(box), GOLD, false);
            if (!GameUiPolish399s9.drawHoi4AcceptButton(oSB, buttonX, footer, buttonW, buttonH, capture == ACCEPT, true))
                fill(oSB, buttonX, footer, buttonW, buttonH, GREEN);
            StartupAssets399s10.drawFittedText(oSB, StartupConfig399s10.dispatchConfirmButton, buttonX + pad, footer,
                    buttonW - 2 * pad, buttonH, fontScale(buttonH * 2 / 3), GOLD, true);
        } finally {
            oSB.setPackedColor(saved);
        }
    }

    private static int hit(int x, int y) {
        if (y >= footer && y < footer + buttonH) {
            if (x >= buttonX && x < buttonX + buttonW) return ACCEPT;
            if (x >= left + pad && x < buttonX - pad) return CHECK;
        }
        if (x >= bodyX && x < bodyX + bodyW && y >= bodyY && y < bodyY + rows * rowH) return BODY;
        return 0;
    }

    public static void cancelTouch() {
        capture = 0;
    }

    public static boolean touchDown(int x, int y) {
        if (!visible) return false;
        capture = hit(x, y);
        startY = y;
        startRow = scroll;
        return true;
    }

    public static boolean touchDragged(int x, int y) {
        if (!visible) return false;
        if (capture == BODY && lines != null) {
            int target = startRow + Math.round((startY - y) / (float)rowH);
            scroll = Math.max(0, Math.min(lines.length - rows, target));
        } else if (hit(x, y) != capture) capture = 0;
        return true;
    }

    public static boolean touchUp(int x, int y) {
        if (!visible) return false;
        int action = capture;
        capture = 0;
        if (action == hit(x, y)) {
            if (action == CHECK) suppressSession = !suppressSession;
            if (action == ACCEPT) {
                StartupMusic399s10.playClick();
                dismiss();
            }
        }
        return true;
    }

    public static boolean handleBackKey() {
        if (!visible) return false;
        dismiss();
        return true;
    }
}
