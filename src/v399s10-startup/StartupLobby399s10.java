package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

public final class StartupLobby399s10 {
    private static int topH, aH, bH, rowH, cabinetH, trayH, trayTabH, cardW, cardH, gap;
    private static final int NONE = -1, PANEL = 0, START = 1, TOP_BAR = 2, INFO = 6;
    private static final int SPIRIT = 10, TRAY = 14, BODY = 17, INTEREST = 18, RANDOM = 19, MENU = 20, FLAG = 21;
    private static final Color SAVED = new Color(1f, 1f, 1f, 1f);
    private static final Color INK = new Color(0x38281BFF);
    private static final int[][] bounds = new int[FLAG + Math.max(
            StartupLobbyData399s10.majorCivs.length, StartupLobbyData399s10.regionalCivs.length)][4];
    private static final Color NAVY = new Color(0x10233AFF);
    private static final Color GOLD = new Color(0.91f, 0.74f, 0.40f, 1f);
    private static final Color PALE = new Color(0.88f, 0.87f, 0.82f, 1f);
    private static final Color STEEL = new Color(0.11f, 0.14f, 0.16f, 1f);
    private static final String[] METRICS = {"民工", "军工", "船坞", "稳定", "战支", "人口"};
    private static final String[] metricValues = new String[6];
    private static int pad, width, height, leftW, leftY, leftH, tabY, bodyY;
    private static int trayX, trayY, trayW, flagsY, startX, startW, topButtonW;
    private static int mode, spirit = -1, lastCivId = -1, trayScroll, introCiv, introWidth;
    private static int capture = NONE, downX, downY, trayAtDown, bodyH, trayTop;
    private static float bodyScroll, bodyAtDown;
    private static boolean dragged, scrollTray, buttonCancelled;
    private static boolean starting;
    private static String introSource;
    private static List<String> introLines;

    private StartupLobby399s10() {}

    public static void onEnter() {
        StartupConfig399s10.ensureLoaded();
        capture = NONE;
        mode = 2;
        Kr373.tab = trayScroll = 0;
        lastCivId = -1;
        bodyScroll = 0f;
        spirit = introCiv = -1;
        introSource = null;
        introLines = null;
        StartupLobbyData399s10.ensureNations();
        StartupLobbyData399s10.ensure(CFG.getActiveCivInfo());
    }

    private static boolean canChangeScenario() {
        Game_Scenarios rows = CFG.game == null ? null : CFG.game.getGameScenarios();
        return rows != null && rows.lScenarios_TagsList != null && rows.lScenarios_TagsList.size() > 1;
    }

    private static void layout() {
        width = CFG.GAME_WIDTH;
        height = CFG.GAME_HEIGHT;
        StartupConfig399s10.ensureLoaded();
        float sc = StartupConfig399s10.uiScale;
        pad = Math.max(8, Math.round(height * .012f));
        gap = pad / 2;
        topH = clamp(Math.round(height * .092f * sc), 52, Math.round(height * .125f));
        leftW = clamp(Math.round(width * .265f * sc), width / 4, width * 3 / 10);
        leftY = pad;
        leftH = height * 61 / 100;
        startW = leftW;
        startX = width - pad - startW;
        int buttonH = topH - gap;
        topButtonW = (leftW - gap) / 2;
        box(INTEREST, pad, pad, topButtonW, buttonH);
        box(RANDOM, pad + topButtonW + gap, pad, topButtonW, buttonH);
        box(TOP_BAR, (width - topButtonW) / 2, pad + topH, topButtonW, buttonH);
        int bottom = height - pad;
        int startH = height / 8;
        box(START, startX, bottom - startH, startW, startH);
        box(TOP_BAR + 1, startX, bottom - startH - topH, topButtonW, buttonH);
        box(TOP_BAR + 2, startX + topButtonW + gap, bottom - startH - topH, topButtonW, buttonH);
        box(MENU, pad, bottom - buttonH, leftW, buttonH);
        box(TOP_BAR + 3, pad, bottom - buttonH - topH, leftW, buttonH);
        aH = Math.round(leftH * .22f);
        bH = Math.round(leftH * .26f);
        tabY = leftY + aH + bH;
        int tabH = clamp(Math.round(leftH * .068f), 28, 60);
        bodyY = tabY + tabH;
        bodyH = leftY + leftH - bodyY;
        rowH = Math.max(Math.round(CFG.TEXT_HEIGHT * 1.45f), Math.round(bodyH * .11f));
        int x = startX + pad, w = leftW - 2 * pad;
        box(BODY, x, bodyY, w, bodyH);
        cabinetH = StartupLobbyData399s10.focusCount > 0 ? Math.round(bodyH * .56f) : bodyH;
        int titleH = cabinetH / 5;
        for (int i = 0; i < 4; i++) {
            box(INFO + i, x + w * i / 4, tabY, w / 4 - gap / 2, tabH);
            box(SPIRIT + i, x + w * i / 4 + gap / 2, bodyY + titleH, w / 4 - gap, cabinetH - 2 * titleH);
        }

        trayH = clamp(Math.round(height * .195f * sc), 96, Math.round(height * .24f));
        trayTabH = clamp(Math.round(trayH * .24f), 24, 48);
        cardW = clamp(Math.round(trayH * .68f), 74, 170);
        cardH = trayH - trayTabH - pad * 2;
        trayX = pad;
        trayY = pad + topH;
        trayW = leftW;
        cardW = Math.min(cardW, (trayW - 2 * pad - gap) / 2);
        flagsY = trayY + trayTabH + pad;
        trayTop = trayY;
        for (int i = 0; i < 3; i++)
            box(TRAY + i, trayX + trayW * i / 3, trayTop, trayW / 3 - gap / 2, trayTabH);
        trayScroll = clamp(trayScroll, 0, trayMax());
        for (int i = trayScroll; i < flagEnd(); i++)
            box(FLAG + i, trayX + pad + (i - trayScroll) * (cardW + gap), flagsY, cardW, cardH);
    }

    private static void box(int id, int x, int y, int w, int h) {
        int[] r = bounds[id];
        r[0] = x;
        r[1] = y;
        r[2] = w;
        r[3] = h;
    }

    public static void draw(SpriteBatch oSB) {
        starting = false;
        int civId = CFG.getActiveCivInfo();
        if (civId != lastCivId) {
            lastCivId = civId;
            spirit = -1;
            bodyScroll = 0f;
            if (capture == BODY || (capture >= SPIRIT && capture < TRAY)) capture = PANEL;
        }
        StartupLobbyData399s10.ensure(civId);
        StartupLobbyData399s10.ensureNations();
        layout();
        SAVED.set(oSB.getColor());
        try {
            int centerX = pad * 2 + leftW;
            StartupAssets399s10.drawMenuPanel(oSB, centerX, pad, width - 2 * centerX, topH - gap);
            text(oSB, StartupLobbyData399s10.scenarioHeader, centerX + pad, pad,
                    width - 2 * centerX - 2 * pad, topH - gap, GOLD, true);
            if (canChangeScenario()) steel(oSB, "更改剧本", TOP_BAR);
            steel(oSB, "主要国家", INTEREST);
            steel(oSB, "随机国家", RANDOM);
            steel(oSB, "返回主菜单", MENU);
            steel(oSB, StartupLobbyData399s10.getDifficultyLabel(), TOP_BAR + 1);
            steel(oSB, StartupLobbyData399s10.getFogLabel(), TOP_BAR + 2);
            steel(oSB, "游戏选项", TOP_BAR + 3);
            drawInfo(oSB, civId);
            if (mode != 2) drawTray(oSB, civId);
            int[] start = bounds[START];
            hud(oSB, START, true);
            text(oSB, "开始", start[0] + pad, start[1] + start[3] / 4,
                    start[2] - 2 * pad, start[3] / 2, PALE, true);
        } finally {
            oSB.setColor(SAVED);
        }
    }

    private static void drawInfo(SpriteBatch sb, int civId) {
        StartupAssets399s10.drawMenuPanel(sb, startX, leftY, leftW, leftH);
        int x = bounds[BODY][0], w = bounds[BODY][2];
        int fw = Math.min(Math.round(leftW * .28f), aH * 3 / 2), fh = fw * 2 / 3;
        int portraitX = x + w - fw, ph = Math.round(aH * .92f), py = leftY + (aH - ph) / 2;
        drawSafeFlag(sb, civId, x, leftY + (aH - fh) / 2, fw, fh);
        int tx = x + fw + gap, tw = portraitX - tx - gap;
        text(sb, StartupLobbyData399s10.civName, tx, leftY + aH / 6, tw, aH / 3, PALE);
        text(sb, StartupLobbyData399s10.tierText, tx, leftY + aH / 2, tw, aH / 4, GOLD);
        StartupAssets399s10.drawMenuPanel(sb, portraitX, py, fw, ph);
        int plateH = ph / 4, plateY = py + ph - gap - plateH;
        if (CFG.activeCivLeader != null) {
            int iw = Math.max(1, CFG.activeCivLeader.getWidth()), ih = Math.max(1, CFG.activeCivLeader.getHeight());
            int areaH = plateY - py - gap;
            float fit = Math.min((fw - 2 * gap) / (float) iw, areaH / (float) ih);
            int dw = Math.round(iw * fit), dh = Math.round(ih * fit);
            int y = py + gap + (areaH - dh) / 2;
            CFG.activeCivLeader.draw(sb, portraitX + (fw - dw) / 2, y - CFG.activeCivLeader.getHeight(), dw, dh);
        }
        fill(sb, portraitX + gap, plateY, fw - 2 * gap, plateH, NAVY);
        text(sb, StartupLobbyData399s10.leaderName, portraitX + gap, plateY, fw - 2 * gap, plateH, GOLD);

        int by = leftY + aH, radius = Math.round(Math.min(leftW * .105f, bH * .28f));
        StartupLobbyData399s10.drawIdeologyPie(sb, x + fw / 2, by + bH * 3 / 10, radius);
        text(sb, StartupLobbyData399s10.rulingPartyName, x, by + bH * 3 / 5, fw, bH / 5, PALE);
        text(sb, StartupLobbyData399s10.rulingPartyPct, x, by + bH * 4 / 5, fw, bH / 5, GOLD);
        metricValues[0] = StartupLobbyData399s10.civFactoriesStr;
        metricValues[1] = StartupLobbyData399s10.milFactoriesStr;
        metricValues[2] = StartupLobbyData399s10.dockyardsStr;
        metricValues[3] = StartupLobbyData399s10.stabilityStr;
        metricValues[4] = StartupLobbyData399s10.warSupportStr;
        metricValues[5] = StartupLobbyData399s10.populationStr;
        int statW = (w - fw - 3 * gap) / 3, statH = (bH - 3 * gap) / 2;
        int metricLabelH = Math.round((statH - 2) * .45f);
        for (int i = 0; i < METRICS.length; i++) {
            int sx = tx + i % 3 * (statW + gap), sy = by + gap + i / 3 * (statH + gap);
            StartupAssets399s10.drawMenuPanel(sb, sx, sy, statW, statH);
            text(sb, METRICS[i], sx + gap, sy + 1, statW - 2 * gap, metricLabelH, PALE, true);
            text(sb, metricValues[i], sx + gap, sy + 1 + metricLabelH, statW - 2 * gap, statH - 2 - metricLabelH, GOLD, true);
        }
        for (int i = 0; i < 4; i++) tab(sb, StartupConfig399s10.lobbyTabs[i], INFO + i, Kr373.tab == i);
        if (Kr373.tab == 0) drawOverview(sb, x, w);
        else drawBody(sb, x, w, civId);
    }

    private static void drawSafeFlag(SpriteBatch sb, int civId, int x, int y, int w, int h) {
        Civilization c = CFG.game != null && civId > 0 && civId < CFG.game.getCivsSize()
                ? CFG.game.getCiv(civId) : null;
        if (c != null && !c.getFlag_IsNull() && c.getFlag() != null) {
            Image flag = c.getFlag();
            flag.draw(sb, x, y - flag.getHeight(), w, h);
        } else {
            fill(sb, x, y, w, h, STEEL);
        }
        GameUiPolish399s9.drawTopFlagFrameOverlay(sb, x, y, w, h);
    }

    private static void drawOverview(SpriteBatch sb, int x, int w) {
        int titleH = cabinetH / 5;
        StartupAssets399s10.drawMenuPanel(sb, x, bodyY, w, cabinetH);
        text(sb, StartupConfig399s10.spiritsTitle, x + gap, bodyY, w - 2 * gap, titleH, GOLD);
        if (StartupLobbyData399s10.spiritCount == 0) {
            text(sb, "当前无特殊民族精神", x + pad, bodyY + titleH,
                    w - 2 * pad, cabinetH - titleH, PALE, true);
        } else {
            for (int i = 0; i < 4; i++) {
                int[] r = bounds[SPIRIT + i];
                hud(sb, SPIRIT + i, spirit == i);
                if (i >= StartupLobbyData399s10.spiritCount) continue;
                int nameH = (r[3] - 4) / 3, emblemH = r[3] - 4 - nameH;
                int radius = Math.max(1, (Math.min(r[2] - 4, emblemH) - gap) / 2);
                StartupLobbyData399s10.drawSpiritCategoryEmblem(sb, r[0] + r[2] / 2,
                        r[1] + 2 + emblemH / 2, radius, StartupLobbyData399s10.spiritCategories[i]);
                text(sb, StartupLobbyData399s10.spiritNames[i], r[0] + gap + 2, r[1] + 2 + emblemH,
                        r[2] - 2 * gap - 4, nameH, PALE, true);
            }
            String hint = spirit >= 0 && spirit < StartupLobbyData399s10.spiritCount
                    ? StartupLobbyData399s10.spiritHint[spirit] : "点击民族精神查看详情";
            int hintY = bodyY + cabinetH - titleH;
            fill(sb, x + gap, hintY, w - 2 * gap, titleH, NAVY);
            text(sb, hint, x + pad, hintY, w - 2 * pad, titleH, GOLD, true);
        }

        int count = Math.min(3, StartupLobbyData399s10.focusCount);
        if (count <= 0) return;
        int focusH = Math.round(bodyH * .42f), ruleY = bodyY + bodyH - focusH;
        CountryPanelChrome399s9.drawSpiritRule(sb, x, ruleY, w);
        text(sb, StartupConfig399s10.focusesTitle, x + gap, ruleY, w - 2 * gap, focusH / 4, GOLD);
        int fy = ruleY + focusH / 4, fh = bodyY + bodyH - fy - gap;
        int fw = (w - (count - 1) * gap) / count;
        if (count > 1) fill(sb, x + fw / 2, fy + fh / 2, (count - 1) * (fw + gap), Math.max(1, gap / 2), GOLD);
        for (int i = 0; i < count; i++) {
            int fx = x + i * (fw + gap);
            StartupAssets399s10.drawMenuPanel(sb, fx, fy, fw, fh);
            text(sb, StartupLobbyData399s10.focusNames[i], fx + gap + 2, fy + 2, fw - 2 * gap - 4, fh - 4, PALE, true);
        }
    }

    private static int contentHeight() {
        if (Kr373.tab == 1) return StartupLobbyData399s10.partyCount * rowH;
        if (Kr373.tab == 2) return StartupLobbyData399s10.militaryLines.size() * rowH;
        return introLines == null ? 0 : introLines.size() * rowH;
    }

    private static void drawBody(SpriteBatch sb, int x, int w, int civId) {
        if (Kr373.tab == 3) {
            String source = StartupLobbyData399s10.introRaw;
            if (introCiv != civId || introWidth != w - 2 * pad || introSource != source) {
                introCiv = civId;
                introWidth = w - 2 * pad;
                introSource = source;
                introLines = source == null ? null : Pick368.wrapAll(source, introWidth);
                bodyScroll = 0f;
            }
        }
        int total = contentHeight(), max = Math.max(0, total - bodyH);
        bodyScroll = Math.min(bodyScroll, max);
        int offset = Math.round(bodyScroll);
        if (Kr373.tab == 1) drawParties(sb, x, w - pad, offset);
        else if (Kr373.tab == 2) drawMilitary(sb, x, w - pad, offset);
        else if (introLines != null) {
            StartupAssets399s10.drawDispatchPaper(sb, x, bodyY, w, bodyH);
            for (int i = (offset + rowH - 1) / rowH; i < introLines.size(); i++) {
                int y = bodyY + i * rowH - offset;
                if (y + rowH > bodyY + bodyH) break;
                text(sb, introLines.get(i), x + gap, y, introWidth, rowH, INK);
            }
        }
        if (max > 0 && bodyH > 0) {
            int thumb = Math.min(bodyH, Math.max(8, bodyH * bodyH / total));
            fill(sb, x + w - 6, bodyY, 4, bodyH, STEEL);
            fill(sb, x + w - 6, bodyY + (bodyH - thumb) * offset / max, 4, thumb, GOLD);
        }
    }

    private static void drawParties(SpriteBatch sb, int x, int w, int offset) {
        for (int i = (offset + rowH - 1) / rowH; i < StartupLobbyData399s10.partyCount; i++) {
            int y = bodyY + i * rowH - offset;
            if (y + rowH > bodyY + bodyH) break;
            String label = StartupLobbyData399s10.partyPcts[i];
            int pct = 0;
            for (int j = 0; j < label.length(); j++) {
                char c = label.charAt(j);
                if (c < '0' || c > '9') break;
                pct = Math.min(100, pct * 10 + c - '0');
            }
            int pctW = w / 4, labelH = rowH * 2 / 3, barH = Math.max(1, rowH / 5);
            text(sb, StartupLobbyData399s10.partyNames[i], x + gap, y, w - pctW - 2 * gap, labelH, PALE);
            text(sb, label, x + w - pctW, y, pctW, labelH, PALE, true);
            fill(sb, x + gap, y + labelH, w - 2 * gap, barH, STEEL);
            fill(sb, x + gap, y + labelH, (w - 2 * gap) * pct / 100, barH, StartupLobbyData399s10.partyCols[i]);
        }
    }

    private static void drawMilitary(SpriteBatch sb, int x, int w, int offset) {
        List<String> militaryLines = StartupLobbyData399s10.militaryLines;
        for (int i = (offset + rowH - 1) / rowH, n = militaryLines.size(); i < n; i++) {
            int y = bodyY + i * rowH - offset;
            if (y + rowH > bodyY + bodyH) break;
            StartupAssets399s10.drawMenuPanel(sb, x, y, w, rowH - gap);
            text(sb, militaryLines.get(i), x + gap, y, w - 2 * gap, rowH - gap, PALE);
        }
    }

    private static void drawTray(SpriteBatch sb, int civId) {
        if (trayW <= 0) return;
        StartupAssets399s10.drawMenuPanel(sb, trayX, trayTop, trayW, mode == 2 ? trayTabH : trayH);
        for (int i = 0; i < StartupConfig399s10.lobbyModes.length; i++) tab(sb, StartupConfig399s10.lobbyModes[i], TRAY + i, mode == i);
        int[] civs = trayCivs();
        for (int i = trayScroll; i < flagEnd(); i++) {
            int[] r = bounds[FLAG + i];
            hud(sb, FLAG + i, civs[i] == civId);
            int flagH = Math.round(r[3] * .68f), nameH = Math.round(r[3] * .28f);
            int top = r[1] + (r[3] - flagH - nameH) / 2;
            drawSafeFlag(sb, civs[i], r[0] + gap, top, r[2] - 2 * gap, flagH);
            if (CFG.game != null && civs[i] > 0 && civs[i] < CFG.game.getCivsSize() && CFG.game.getCiv(civs[i]) != null)
                text(sb, CFG.game.getCiv(civs[i]).getCivName(), r[0] + gap, top + flagH,
                        r[2] - 2 * gap, nameH, PALE, true);
        }
    }

    private static int flagEnd() {
        return mode == 2 ? 0 : Math.min(trayCount(), trayScroll + visibleFlags());
    }

    private static boolean hit(int id, int x, int y) {
        int[] r = bounds[id];
        return inside(x, y, r[0], r[1], r[2], r[3]);
    }

    private static int control(int x, int y) {
        for (int id = START; id < SPIRIT; id++)
            if (hit(id, x, y) && (id != TOP_BAR || canChangeScenario())) return id;
        if (Kr373.tab == 0) {
            for (int i = 0; i < Math.min(4, StartupLobbyData399s10.spiritCount); i++)
                if (hit(SPIRIT + i, x, y)) return SPIRIT + i;
        } else if (hit(BODY, x, y)) return BODY;
        for (int i = INTEREST; i <= MENU; i++) if (hit(i, x, y)) return i;
        if (mode != 2) for (int i = 0; i < StartupConfig399s10.lobbyModes.length; i++) if (hit(TRAY + i, x, y)) return TRAY + i;
        for (int i = trayScroll; i < flagEnd(); i++) if (hit(FLAG + i, x, y)) return FLAG + i;
        if (inside(x, y, pad * 2 + leftW, pad, width - 4 * pad - 2 * leftW, topH - gap)
                || inside(x, y, startX, leftY, leftW, leftH)
                || (mode != 2 && inside(x, y, trayX, trayTop, trayW, trayH)))
            return PANEL;
        return NONE;
    }

    public static void cancelTouch() {
        if (CFG.menuManager == null || !CFG.menuManager.getInCreateNewGame()) starting = false;
        capture = NONE;
        dragged = buttonCancelled = false;
        scrollTray = false;
    }

    public static boolean isCapturing() {
        return capture != NONE;
    }

    public static boolean down(int x, int y) {
        layout();
        downX = x;
        downY = y;
        dragged = buttonCancelled = false;
        capture = control(x, y);
        scrollTray = mode != 2 && inside(x, y, trayX, flagsY, trayW, cardH);
        bodyAtDown = bodyScroll;
        trayAtDown = trayScroll;
        return capture != NONE;
    }

    public static boolean move(int x, int y) {
        if (capture == NONE) return false;
        int dragLimit = Math.max(18, CFG.PADDING * 3);
        if (capture == BODY || scrollTray) {
            dragged |= Math.abs(x - downX) > dragLimit || Math.abs(y - downY) > dragLimit;
        } else {
            long dx = x - downX, dy = y - downY, limit = Math.max(48, CFG.PADDING * 8);
            buttonCancelled |= dx * dx + dy * dy > limit * limit;
        }
        if (dragged && capture == BODY)
            bodyScroll = Math.max(0f, Math.min(contentHeight() - bodyH, bodyAtDown + downY - y));
        if (dragged && scrollTray) trayScroll = clamp(trayAtDown + (downX - x) / Math.max(24, cardW / 2), 0, trayMax());
        return true;
    }

    public static boolean up(int x, int y) {
        if (!move(x, y)) return false;
        int target = capture;
        capture = NONE;
        if (dragged || buttonCancelled || target == PANEL || target == BODY) return true;
        layout();
        if (target != control(x, y)) return true;
        if (target == START) {
            if (starting) return true;
            if (CFG.menuManager == null || !CFG.menuManager.getInCreateNewGame()) return true;
            starting = true;
            StartupSave399s10.pendingNewGameDispatch = true;
            boolean started = false;
            try {
                Pick368.start();
                started = CFG.menuManager != null && !CFG.menuManager.getInCreateNewGame();
            } finally {
                if (!started) {
                    starting = false;
                    StartupSave399s10.pendingNewGameDispatch = false;
                }
            }
            if (!started) return true;
        } else if (target == INTEREST) {
            mode = mode == 2 ? 0 : 2;
            trayScroll = 0;
        } else if (target == MENU) Kr373.act(Kr373.A_MENU, 0);
        else if (target == RANDOM) {
            int chosen = 0, count = 0;
            if (CFG.game != null) for (int id = 1; id < CFG.game.getCivsSize(); id++) {
                Civilization c = CFG.game.getCiv(id);
                if (c != null && c.getNumOfProvinces() > 0 && id != CFG.getActiveCivInfo()
                        && Math.random() * ++count < 1) chosen = id;
            }
            if (chosen > 0) Pick368.select(chosen);
        } else if (target == TOP_BAR) Pick368.act(8, 0);
        else if (target == TOP_BAR + 1) StartupLobbyData399s10.cycleDifficulty();
        else if (target == TOP_BAR + 2) StartupLobbyData399s10.cycleFog();
        else if (target == TOP_BAR + 3) Pick368.act(5, 0);
        else if (target < SPIRIT) {
            if (Kr373.tab != target - INFO) bodyScroll = 0f;
            Kr373.tab = target - INFO;
        } else if (target < TRAY) spirit = target - SPIRIT;
        else if (target < BODY) {
            mode = target - TRAY;
            trayScroll = 0;
        } else {
            int id = trayCivs()[target - FLAG];
            if (CFG.game == null || id <= 0 || id >= CFG.game.getCivsSize() || CFG.game.getCiv(id) == null)
                return true;
            Pick368.select(id);
        }
        StartupMusic399s10.playClick();
        return true;
    }

    private static int[] trayCivs() { return mode == 0 ? StartupLobbyData399s10.majorCivs : StartupLobbyData399s10.regionalCivs; }
    private static int trayCount() { return mode == 0 ? StartupLobbyData399s10.majorCount : StartupLobbyData399s10.regionalCount; }
    private static int visibleFlags() { return Math.max(0, (trayW - 2 * pad + gap) / (cardW + gap)); }
    private static int trayMax() { return Math.max(0, trayCount() - visibleFlags()); }
    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }
    private static boolean inside(int px, int py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    private static void fill(SpriteBatch sb, int x, int y, int w, int h, Color color) {
        if (w <= 0 || h <= 0) return;
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        AdaptiveUi$Theme.rect(sb, x, y - (pixel != null ? pixel.getHeight() : 0), w, h, color);
    }

    private static void text(SpriteBatch sb, String label, int x, int y, int w, int h, Color color) {
        text(sb, label, x, y, w, h, color, false);
    }

    private static void text(SpriteBatch sb, String label, int x, int y, int w, int h, Color color, boolean centerX) {
        StartupAssets399s10.drawFittedText(sb, label, x, y, w, h, 1f, color, centerX);
    }

    private static void hud(SpriteBatch sb, int id, boolean accept) {
        int[] r = bounds[id];
        if (!StartupAssets399s10.drawHudButton(sb, r[0], r[1], r[2], r[3], accept,
                capture == id && !dragged && !buttonCancelled)) {
            StartupAssets399s10.drawMenuPanel(sb, r[0], r[1], r[2], r[3]);
        }
    }

    private static void steel(SpriteBatch sb, String label, int id) {
        int[] r = bounds[id];
        hud(sb, id, false);
        StartupAssets399s10.drawFittedText(sb, label, r[0] + 6, r[1], r[2] - 12, r[3], 1f, PALE, true);
    }

    private static void tab(SpriteBatch sb, String label, int id, boolean selected) {
        int[] r = bounds[id];
        if (r[2] <= 0 || r[3] <= 0) return;
        hud(sb, id, selected);
        int radius = Math.min(r[2], r[3]) / 2;
        StartupAssets399s10.drawFittedText(sb, label, r[0] + radius / 2, r[1] + 2,
                r[2] - radius, r[3] - 4, 1f, selected ? GOLD : PALE, true);
    }
}
