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
    private static final Color GREEN = new Color(0x505C32FF);
    private static final Color BRASS = new Color(0xB69254FF);
    private static final Color NAVY = new Color(0x102036FF);
    private static final Color IVORY = new Color(0xFFF6DFFF);
    private static final String[] badges = new String[5];
    private static final int BODY = 1, CHECK = 2, ACCEPT = 3;
    private static Civilization civ;
    private static String dateText, country, leaderName, titleText, first, second;
    private static String report;
    private static int screenW, screenH, bodyX, bodyW;
    private static String[] lines;
    private static int left, top, width, height, paperY, footer, bodyY, rowH, rows;
    private static int inPad, portraitW, rightW, badgeY, badgeH, buttonY, footerH, adviceY, adviceH, pad, buttonH, headerH;
    private static int buttonX, buttonW, capture, startY, startRow, scroll;

    public static void onEnterGame() {
        try {
            prepareDispatch();
        } catch (Throwable ignored) {
            visible = false;
        }
    }

    private static void prepareDispatch() {
        StartupConfig399s10.ensureLoaded();
        boolean isNew = StartupSave399s10.pendingNewGameDispatch;
        StartupSave399s10.pendingNewGameDispatch = false;
        dismiss();
        if (!StartupConfig399s10.dispatchEnabled) return;
        if (CFG.SPECTATOR_MODE || !isNew || suppressSession || CFG.game == null
                || CFG.game.getPlayersSize() <= 0 || CFG.game.getPlayer(0) == null) return;
        int civId = CFG.game.getPlayer(0).getCivID();
        if (civId <= 0 || civId >= CFG.game.getCivsSize()) return;
        civ = CFG.game.getCiv(civId);
        if (civ == null) return;
        StartupLobbyData399s10.ensure(civId);
        dateText = Game_Calendar.getCurrentDate();
        country = StartupLobbyData399s10.civName;
        leaderName = StartupLobbyData399s10.leaderName;
        String stability = Math.round(Math.max(0f, Math.min(1f, civ.getStability())) * 1000f) / 10f + "%";
        String warSupport = Math.round(Math.max(0f, Math.min(100f, WarSupportRules.value(civ))) * 10f) / 10f + "%";
        String dockyards = StartupLobbyData399s10.liveDockyards(civ);
        titleText = format(StartupConfig399s10.dispatchHeader, dockyards, stability, warSupport);
        badges[0] = "民工 " + StartupLobbyData399s10.civFactoriesStr;
        badges[1] = "军工 " + StartupLobbyData399s10.milFactoriesStr;
        badges[2] = "船坞 " + dockyards;
        badges[3] = "稳定 " + stability;
        badges[4] = "战支 " + warSupport;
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
        screenW = CFG.GAME_WIDTH;
        screenH = CFG.GAME_HEIGHT;
        capture = 0;
        // Match Pick368.wrapAll's fallback for a single telegram paragraph.
        try {
            List<String> wrapped = OrderMenu.wrap(report, Math.max(1, Math.round(bodyW / fontScale(rowH))));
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
        int minW = Math.min(460, Math.round(sw * .92f));
        int minH = Math.min(320, Math.round(sh * .92f));
        width = clamp(Math.round(sw * 0.66f * sc), minW, Math.round(sw * 0.86f));
        height = clamp(Math.round(sh * 0.78f * sc), minH, Math.round(sh * 0.88f));
        left = (sw - width) / 2;
        top = (sh - height) / 2;
        pad = clamp(Math.round(height * .025f), 8, width / 24);
        headerH = clamp(Math.round(height * .125f), 40, 76);
        headerH = Math.min(headerH, height / 4);
        paperY = top + headerH;
        footerH = clamp(Math.round(height * .115f), 50, 108);
        footerH = Math.min(footerH, height / 4);
        footer = top + height - footerH;
        buttonY = footer + footerH / 8;
        buttonH = footerH - 2 * (footerH / 8);
        buttonW = width * 2 / 5;
        buttonX = left + width - buttonW - pad;

        inPad = Math.max(12, Math.round(height * .032f));
        inPad = Math.min(inPad, Math.max(0, (footer - paperY) / 6));
        int innerW = width - 2 * inPad;
        int colGap = Math.max(12, pad);
        bodyY = paperY + inPad;
        int innerH = footer - inPad - bodyY;
        portraitW = clamp(Math.round(innerW * .25f), 76, Math.round(innerH * .72f));
        bodyX = left + inPad + portraitW + colGap;
        rightW = innerW - portraitW - colGap;
        bodyW = rightW - pad;
        int adviceRow = clamp(Math.round(height * .046f), 18, innerH / 6);
        adviceH = 3 * adviceRow + 2 * (pad / 2);
        badgeH = Math.max(22, Math.round(height * .057f));
        int targetRow = Math.max(Math.round(CFG.TEXT_HEIGHT * 1.5f), Math.round(height * .048f));
        int reserve = Math.max(1, Math.min(targetRow, innerH / 4));
        int gap = Math.min(pad, Math.max(0, (innerH - reserve) / 6));
        int budget = Math.max(0, innerH - reserve - 2 * gap);
        if (badgeH + adviceH > budget) {
            badgeH = budget * badgeH / (badgeH + adviceH);
            adviceH = budget - badgeH;
        }
        adviceY = footer - inPad - adviceH;
        badgeY = adviceY - gap - badgeH;
        int available = badgeY - gap - bodyY;
        rowH = Math.max(1, Math.min(available, targetRow));
        rows = Math.max(1, available / rowH);
        rewrap();
    }

    public static boolean isVisible() { return visible; }

    public static void dismiss() {
        visible = false;
        capture = scroll = startRow = startY = 0;
        civ = null;
        lines = null;
        report = dateText = country = leaderName = titleText = first = second = null;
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

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color c) {
        fill(b, x, y, w, 1, c);
        fill(b, x, y + h - 1, w, 1, c);
        fill(b, x, y, 1, h, c);
        fill(b, x + w - 1, y, 1, h, c);
    }

    private static void label(SpriteBatch b, String text, int x, int y, int w, int h) {
        StartupAssets399s10.drawFittedText(b, text, x + 4, y + 2, w - 8, h - 4,
                fontScale(h - 4), GOLD, true);
    }

    private static void flag(SpriteBatch b, int x, int y, int w, int h) {
        if (!civ.getFlag_IsNull() && civ.getFlag() != null) {
            Image image = civ.getFlag();
            image.draw(b, x, y - image.getHeight(), w, h);
        }
        GameUiPolish399s9.drawTopFlagFrameOverlay(b, x, y, w, h);
        frame(b, x, y, w, h, BRASS);
    }

    private static void header(SpriteBatch b) {
        fill(b, left, top, width, headerH, STEEL);
        fill(b, left, top, width, 1, BRASS);
        fill(b, left, paperY - 1, width, 1, BRASS);
        int h = headerH * 2 / 3, y = top + (headerH - h) / 2;
        int side = Math.max(h * 3 / 2, width / 5);
        flag(b, left + pad, y, h * 3 / 2, h);
        int margin = side + 2 * pad;
        label(b, titleText, left + margin, y, width - 2 * margin, h);
        int x = left + width - pad - side;
        fill(b, x, y, side, h, NAVY);
        frame(b, x, y, side, h, BRASS);
        label(b, dateText, x + 2, y + h / 8, side - 4, h - 2 * (h / 8));
    }

    private static void portrait(SpriteBatch b) {
        int x = left + inPad, y = bodyY, w = portraitW;
        int h = footer - inPad - y;
        int plate = clamp(h / 7, 24, 60);
        int pw = w - 12, ph = h - plate - 12;
        fill(b, x, y, w, h, STEEL);
        if (CFG.activeCivLeader != null) {
            int iw = Math.max(1, CFG.activeCivLeader.getWidth());
            int ih = Math.max(1, CFG.activeCivLeader.getHeight());
            float scale = Math.min((float)pw / iw, (float)ph / ih);
            int dw = Math.round(iw * scale), dh = Math.round(ih * scale);
            CFG.activeCivLeader.draw(b, x + (w - dw) / 2, y + 6 + (ph - dh) / 2 - ih, dw, dh);
        } else {
            int fw = Math.min(pw * 2 / 3, ph);
            flag(b, x + (w - fw) / 2, y + 6 + (ph - fw * 2 / 3) / 2, fw, fw * 2 / 3);
        }
        frame(b, x, y, w, h, BRASS);
        frame(b, x + 3, y + 3, w - 6, h - 6, BRASS);
        int py = y + h - plate - 4;
        fill(b, x + 4, py, w - 8, plate, NAVY);
        frame(b, x + 4, py, w - 8, plate, BRASS);
        label(b, leaderName, x + 5, py, w - 10, plate);
    }

    private static void content(SpriteBatch b) {
        for (int i = 0; i < rows && i + scroll < lines.length; i++)
            ink(b, lines[scroll + i], bodyX, bodyY + i * rowH, bodyW, rowH);
        if (lines.length > rows) {
            int track = rows * rowH, thumb = Math.min(track, Math.max(pad, track * rows / lines.length));
            int bar = Math.max(2, pad / 4), x = bodyX + rightW - bar;
            fill(b, x, bodyY, bar, track, WASH);
            fill(b, x, bodyY + scroll * (track - thumb) / (lines.length - rows), bar, thumb, RULE);
        }
        int inset = pad / 2;
        fill(b, bodyX, badgeY - inset, rightW, 1, BRASS);
        int gap = Math.min(inset, rightW / 40);
        for (int i = 0; i < badges.length; i++) {
            int offset = i * (rightW + gap) / badges.length;
            int w = (i + 1) * (rightW + gap) / badges.length - offset - gap;
            fill(b, bodyX + offset, badgeY, w, badgeH, STEEL);
            frame(b, bodyX + offset, badgeY, w, badgeH, BRASS);
            label(b, badges[i], bodyX + offset, badgeY, w, badgeH);
        }
        fill(b, bodyX, adviceY, rightW, adviceH, WASH);
        frame(b, bodyX, adviceY, rightW, adviceH, RULE);
        int line = (adviceH - 2 * inset) / 3;
        int x = bodyX + inset, y = adviceY + inset, w = rightW - 2 * inset;
        ink(b, StartupConfig399s10.dispatchAdviceTitle, x, y, w, line);
        ink(b, first, x, y + line, w, line);
        ink(b, second, x, y + 2 * line, w, line);
    }

    public static void draw(SpriteBatch oSB) {
        if (!visible) return;
        float saved = oSB.getPackedColor();
        try {
            if (screenW != CFG.GAME_WIDTH || screenH != CFG.GAME_HEIGHT) layout();
            scroll = Math.min(scroll, Math.max(0, lines.length - rows));
            fill(oSB, 0, 0, screenW, screenH, SHADE);
            StartupAssets399s10.drawVignette(oSB, screenW, screenH, .85f);
            StartupAssets399s10.drawDispatchPaper(oSB, left, paperY, width, footer - paperY);
            header(oSB);
            portrait(oSB);
            content(oSB);
            fill(oSB, left, footer, width, footerH, STEEL);
            fill(oSB, left, footer, width, 1, BRASS);
            int box = buttonH / 2, cx = left + pad, cy = buttonY + (buttonH - box) / 2;
            StartupAssets399s10.drawBrassBox(oSB, cx, cy, box, box, suppressSession, capture == CHECK);
            if (suppressSession) {
                int stroke = Math.max(2, box / 10);
                for (int i = 0; i < box / 5; i++)
                    fill(oSB, cx + box / 5 + i, cy + box / 2 + i, stroke, stroke, GOLD);
                for (int i = 0; i < box * 2 / 5; i++)
                    fill(oSB, cx + box * 2 / 5 + i, cy + box * 7 / 10 - i, stroke, stroke, GOLD);
            }
            int tx = cx + box + pad;
            StartupAssets399s10.drawFittedText(oSB, StartupConfig399s10.dispatchSuppressLabel, tx, buttonY,
                    buttonX - tx - pad, buttonH, fontScale(box), IVORY, false);
            fill(oSB, buttonX, buttonY, buttonW, buttonH, capture == ACCEPT ? STEEL : GREEN);
            frame(oSB, buttonX, buttonY, buttonW, buttonH, BRASS);
            StartupAssets399s10.drawFittedText(oSB, StartupConfig399s10.dispatchConfirmButton, buttonX + pad, buttonY,
                    buttonW - 2 * pad, buttonH, fontScale(buttonH * 2 / 3), GOLD, true);
        } finally {
            oSB.setPackedColor(saved);
        }
    }

    private static int hit(int x, int y) {
        if (y >= buttonY && y < buttonY + buttonH) {
            if (x >= buttonX && x < buttonX + buttonW) return ACCEPT;
            if (x >= left + pad && x < buttonX - pad) return CHECK;
        }
        if (x >= bodyX && x < bodyX + rightW && y >= bodyY && y < bodyY + rows * rowH) return BODY;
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
