package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

public final class StartupLobby399s10 {
    private static final int TOP = 58, ROW = 38, CARD = 76, GAP = 5;
    private static final int NONE = -1, PANEL = 0, START = 1, TOP_BAR = 2, INFO = 6;
    private static final int SPIRIT = 10, TRAY = 14, BODY = 17, FLAG = 18;
    private static final int[][] bounds = new int[FLAG + Math.max(
            StartupLobbyData399s10.majorCivs.length, StartupLobbyData399s10.regionalCivs.length)][4];
    private static final int INFO_H = 28, TRAY_H = 25;
    private static final Color GOLD = new Color(0.91f, 0.74f, 0.40f, 1f);
    private static final Color PALE = new Color(0.88f, 0.87f, 0.82f, 1f);
    private static final Color STEEL = new Color(0.11f, 0.14f, 0.16f, 1f);
    private static final Color EDGE = new Color(0.27f, 0.30f, 0.31f, 1f);
    private static final Color STEEL_BLUE = new Color(0.28f, 0.52f, 0.72f, 1f);
    private static final Color[] ACCENTS = {GOLD, Color.FIREBRICK, STEEL_BLUE, Color.FOREST, Color.ORANGE, Color.TEAL};
    private static final String[] TABS = {"概况", "政党", "军事", "介绍"};
    private static final String[] MODES = {"主要列强", "特色国家", "自由选国"};
    private static final String[] METRICS = {"民工", "军工", "领土", "稳定", "战支", "人口"};
    private static final String[] metricValues = new String[6];
    private static int pad, width, height, leftW, leftY, leftH, tabY, bodyY;
    private static int trayX, trayY, trayW, flagsY, startX, startW, topButtonW;
    private static int mode, spirit = -1, lastCivId = -1, trayScroll, introCiv, introWidth;
    private static int capture = NONE, downX, downY, trayAtDown, bodyH, slotH, trayTop;
    private static float bodyScroll, bodyAtDown;
    private static boolean dragged, scrollTray;
    private static String introSource;
    private static List<String> introLines;

    private StartupLobby399s10() {}

    public static void onEnter() {
        capture = NONE;
        mode = Kr373.tab = trayScroll = 0;
        lastCivId = -1;
        bodyScroll = 0f;
        spirit = introCiv = -1;
        introSource = null;
        introLines = null;
        StartupLobbyData399s10.ensureNations();
        StartupLobbyData399s10.ensure(CFG.getActiveCivInfo());
    }

    private static void layout() {
        width = CFG.GAME_WIDTH;
        height = CFG.GAME_HEIGHT;
        pad = Math.max(6, CFG.PADDING);
        leftW = clamp((int) (width * 0.31f), 240, 368);
        leftY = TOP + pad;
        leftH = Math.max(1, height - leftY - pad);
        tabY = leftY + 221;
        bodyY = tabY + 34;
        startW = clamp(width / 6, 116, 208);
        startX = width - pad - startW;
        trayX = pad * 2 + leftW;
        trayY = height - pad - 108;
        trayW = Math.max(0, startX - trayX - pad);
        flagsY = trayY + 31;
        topButtonW = clamp(width / 9, 65, 112);
        int bx = width - pad - topButtonW * 3 - GAP * 2;
        box(START, startX, height - pad - 57, startW, 57);
        box(TOP_BAR, pad, 9, topButtonW, 40);
        for (int i = 0; i < 3; i++) box(TOP_BAR + 1 + i, bx + i * (topButtonW + GAP), 9, topButtonW, 40);
        int x = pad + 9, w = leftW - 18, slot = w / 4;
        bodyH = Math.max(0, height - pad - bodyY);
        slotH = bodyH < 185 ? clamp(Math.round(bodyH * .42f), 54, 82) : 54;
        box(BODY, x, bodyY, w, bodyH);
        for (int i = 0; i < 4; i++) {
            box(INFO + i, x + w * i / 4, tabY, w / 4 - 2, INFO_H);
            box(SPIRIT + i, x + i * slot + 2, bodyY + 22, slot - 4, slotH);
        }
        trayTop = mode == 2 ? height - pad - 29 : trayY;
        int tabsW = modeWidth();
        for (int i = 0; i < 3; i++) box(TRAY + i, trayX + tabsW * i / 3, trayTop + 2, tabsW / 3 - 2, TRAY_H);
        trayScroll = clamp(trayScroll, 0, trayMax());
        for (int i = trayScroll; i < flagEnd(); i++)
            box(FLAG + i, trayX + 4 + (i - trayScroll) * (CARD + GAP), flagsY, CARD, 67);
    }

    private static void box(int id, int x, int y, int w, int h) {
        int[] r = bounds[id];
        r[0] = x;
        r[1] = y;
        r[2] = w;
        r[3] = h;
    }

    public static void draw(SpriteBatch oSB) {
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
        StartupAssets399s10.drawMenuPanel(oSB, 0, 0, width, TOP);
        steel(oSB, "< 切换剧本", TOP_BAR);
        int buttonsX = bounds[TOP_BAR + 1][0];
        int crestX = pad + topButtonW + GAP;
        StartupAssets399s10.drawStartupCrest(oSB, crestX, 0, buttonsX - GAP - crestX, TOP,
                StartupLobbyData399s10.scenarioHeader, null);
        steel(oSB, StartupLobbyData399s10.getDifficultyLabel(), TOP_BAR + 1);
        steel(oSB, StartupLobbyData399s10.getFogLabel(), TOP_BAR + 2);
        steel(oSB, "游戏规则", TOP_BAR + 3);
        drawInfo(oSB, civId);
        drawTray(oSB, civId);
        int[] start = bounds[START];
        GameUiPolish399s9.drawHoi4AcceptButton(oSB, start[0], start[1], start[2], start[3],
                capture == START && !dragged, true);
        StartupAssets399s10.drawFittedText(oSB, "开始游戏", start[0] + 12, start[1],
                start[2] - 24, start[3], 1f, PALE, true);
        oSB.setColor(Color.WHITE);
    }

    private static void drawInfo(SpriteBatch sb, int civId) {
        StartupAssets399s10.drawMenuPanel(sb, pad, leftY, leftW, leftH);
        int x = pad + 9, w = leftW - 18, portraitX = x + w - 82;
        drawSafeFlag(sb, civId, x + 3, leftY + 15, 76, 49);
        text(sb, StartupLobbyData399s10.civName, x + 3, leftY + 70, portraitX - x - 8, PALE);
        text(sb, StartupLobbyData399s10.tierText, x + 3, leftY + 90, portraitX - x - 8, GOLD);
        StartupAssets399s10.drawBrassBox(sb, portraitX, leftY + 8, 82, 100, false, false);
        if (CFG.activeCivLeader != null) {
            CFG.activeCivLeader.draw(sb, portraitX + 5, leftY + 13 - CFG.activeCivLeader.getHeight(), 72, 70);
        }
        fill(sb, portraitX + 4, leftY + 84, 74, 20, STEEL);
        text(sb, StartupLobbyData399s10.leaderName, portraitX + 6, leftY + 85, 70, GOLD);

        int statX = x + 82, statY = leftY + 112, statW = (w - 82 - GAP) / 2;
        StartupLobbyData399s10.drawIdeologyPie(sb, x + 39, statY + 29, 25);
        text(sb, StartupLobbyData399s10.rulingPartyName, x + 2, statY + 58, 76, PALE);
        text(sb, StartupLobbyData399s10.rulingPartyPct, x + 2, statY + 78, 76, GOLD);
        metricValues[0] = StartupLobbyData399s10.civFactoriesStr;
        metricValues[1] = StartupLobbyData399s10.milFactoriesStr;
        metricValues[2] = StartupLobbyData399s10.provincesStr;
        metricValues[3] = StartupLobbyData399s10.stabilityStr;
        metricValues[4] = StartupLobbyData399s10.warSupportStr;
        metricValues[5] = StartupLobbyData399s10.populationStr;
        for (int i = 0; i < METRICS.length; i++) {
            int sx = statX + i % 2 * (statW + GAP), sy = statY + i / 2 * 35;
            fill(sb, sx, sy, statW, 32, EDGE);
            fill(sb, sx + 1, sy + 2, statW - 2, 29, STEEL);
            fill(sb, sx, sy, statW, 2, ACCENTS[i]);
            StartupAssets399s10.drawFittedText(sb, METRICS[i], sx + 4, sy + 2, statW - 8, 14, 1f, PALE, true);
            StartupAssets399s10.drawFittedText(sb, metricValues[i], sx + 4, sy + 16, statW - 8, 15, 1f, GOLD, true);
        }
        for (int i = 0; i < TABS.length; i++) {
            tab(sb, TABS[i], INFO + i, Kr373.tab == i);
        }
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
        boolean compact = bodyH < 185;
        int slot = w / 4, slotSize = Math.min(54, slot - 4);
        int cabinetH = compact ? 22 + slotH + 2 : 96;
        CountryPanelChrome399s9.drawSpiritCabinet(sb, x, bodyY, w, cabinetH, 4, slotSize, slot - slotSize);
        String hint = spirit >= 0 && spirit < StartupLobbyData399s10.spiritCount
                ? StartupLobbyData399s10.spiritHint[spirit] : null;
        text(sb, compact && hint != null ? hint : "民族精神", x + 5, bodyY + 3, w - 10, GOLD);
        for (int i = 0; i < Math.min(4, StartupLobbyData399s10.spiritCount); i++) {
            int[] r = bounds[SPIRIT + i];
            CountryPanelChrome399s9.drawSpiritSlotBg(sb, r[0], r[1], r[2], r[3], spirit == i);
            if (spirit == i) fill(sb, r[0] + 1, r[1] + r[3] - 2, r[2] - 2, 2, GOLD);
            StartupLobbyData399s10.drawSpiritCategoryEmblem(sb, r[0] + r[2] / 2,
                    r[1] + (r[3] - 18) / 2, 15, StartupLobbyData399s10.spiritCategories[i]);
            text(sb, StartupLobbyData399s10.spiritNames[i], r[0] + 2, r[1] + r[3] - 20, r[2] - 4, PALE);
        }
        if (!compact) text(sb, hint, x + 5, bodyY + 77, w - 10, PALE);
        int ruleY = bodyY + cabinetH + (compact ? 0 : 5);
        CountryPanelChrome399s9.drawSpiritRule(sb, x, ruleY, w);
        text(sb, "核心开局国策", x + 4, ruleY + 3, w - 8, GOLD);
        int fy = ruleY + (compact ? 22 : 25);
        int fh = compact ? Math.max(1, bodyY + bodyH - fy - 2) : 31;
        int count = Math.min(3, StartupLobbyData399s10.focusCount);
        int fw = (w - 2 * GAP) / 3;
        if (count > 1) fill(sb, x + fw / 2, fy + fh / 2, (count - 1) * (fw + GAP), 2, GOLD);
        for (int i = 0; i < count; i++) {
            int fx = x + i * (fw + GAP);
            StartupAssets399s10.drawBrassBox(sb, fx, fy, fw, fh, false, false);
            StartupAssets399s10.drawFittedText(sb, StartupLobbyData399s10.focusNames[i], fx + 4,
                    fy, fw - 8, fh, 1f, PALE, false);
        }
        if (!compact) text(sb, StartupLobbyData399s10.tierText, x + 4, height - pad - 19, w - 8, GOLD);
    }

    private static int contentHeight() {
        if (Kr373.tab == 1) return StartupLobbyData399s10.partyCount * 31;
        if (Kr373.tab == 2) return StartupLobbyData399s10.militaryLines.size() * 26;
        return introLines == null ? 0 : introLines.size() * 19;
    }

    private static void drawBody(SpriteBatch sb, int x, int w, int civId) {
        if (Kr373.tab == 3) {
            String source = StartupLobbyData399s10.introRaw;
            if (introCiv != civId || introWidth != w - 17 || introSource != source) {
                introCiv = civId;
                introWidth = w - 17;
                introSource = source;
                introLines = source == null ? null : Pick368.wrapAll(source, introWidth);
                bodyScroll = 0f;
            }
        }
        int total = contentHeight(), max = Math.max(0, total - bodyH);
        bodyScroll = Math.min(bodyScroll, max);
        int offset = Math.round(bodyScroll);
        if (Kr373.tab == 1) drawParties(sb, x, w - 8, offset);
        else if (Kr373.tab == 2) drawMilitary(sb, x, w - 8, offset);
        else if (introLines != null) {
            for (int i = (offset + 18) / 19; i < introLines.size(); i++) {
                int y = bodyY + i * 19 - offset;
                if (y + 19 > bodyY + bodyH) break;
                text(sb, introLines.get(i), x + 4, y, introWidth, PALE);
            }
        }
        if (max > 0 && bodyH > 0) {
            int thumb = Math.min(bodyH, Math.max(8, bodyH * bodyH / total));
            fill(sb, x + w - 6, bodyY, 4, bodyH, STEEL);
            fill(sb, x + w - 6, bodyY + (bodyH - thumb) * offset / max, 4, thumb, GOLD);
        }
    }

    private static void drawParties(SpriteBatch sb, int x, int w, int offset) {
        for (int i = (offset + 30) / 31; i < StartupLobbyData399s10.partyCount; i++) {
            int y = bodyY + i * 31 - offset;
            if (y + 26 > bodyY + bodyH) break;
            String label = StartupLobbyData399s10.partyPcts[i];
            int pct = 0;
            for (int j = 0; j < label.length(); j++) {
                char c = label.charAt(j);
                if (c < '0' || c > '9') break;
                pct = Math.min(100, pct * 10 + c - '0');
            }
            text(sb, StartupLobbyData399s10.partyNames[i], x + 4, y, w - 66, PALE);
            text(sb, label, x + w - 61, y, 58, PALE);
            fill(sb, x + 4, y + 19, w - 8, 7, STEEL);
            fill(sb, x + 4, y + 19, (w - 8) * pct / 100, 7, StartupLobbyData399s10.partyCols[i]);
        }
    }

    private static void drawMilitary(SpriteBatch sb, int x, int w, int offset) {
        List<String> militaryLines = StartupLobbyData399s10.militaryLines;
        for (int i = 0, n = militaryLines.size(); i < n; i++) {
            int y = bodyY + i * 26 - offset;
            if (y < bodyY) continue;
            if (y + 24 > bodyY + bodyH) break;
            fill(sb, x, y, w, 24, STEEL);
            text(sb, militaryLines.get(i), x + 5, y + 3, w - 10, PALE);
        }
    }

    private static void drawTray(SpriteBatch sb, int civId) {
        if (trayW <= 0) return;
        int tabsW = modeWidth();
        StartupAssets399s10.drawMenuPanel(sb, trayX, trayTop, mode == 2 ? tabsW : trayW,
                mode == 2 ? 29 : 108);
        for (int i = 0; i < MODES.length; i++) tab(sb, MODES[i], TRAY + i, mode == i);
        int[] civs = trayCivs();
        for (int i = trayScroll; i < flagEnd(); i++) {
            int[] r = bounds[FLAG + i];
            if (civs[i] == civId) StartupAssets399s10.drawGoldCard(sb, r[0], r[1], r[2], r[3], false, true);
            else fill(sb, r[0], r[1], r[2], r[3], EDGE);
            drawSafeFlag(sb, civs[i], r[0] + 5, r[1] + 11, r[2] - 10, 43);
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
        for (int id = START; id < SPIRIT; id++) if (hit(id, x, y)) return id;
        if (Kr373.tab == 0) {
            for (int i = 0; i < Math.min(4, StartupLobbyData399s10.spiritCount); i++)
                if (hit(SPIRIT + i, x, y)) return SPIRIT + i;
        } else if (hit(BODY, x, y)) return BODY;
        for (int i = 0; i < MODES.length; i++) if (hit(TRAY + i, x, y)) return TRAY + i;
        for (int i = trayScroll; i < flagEnd(); i++) if (hit(FLAG + i, x, y)) return FLAG + i;
        if (inside(x, y, 0, 0, width, TOP) || inside(x, y, pad, leftY, leftW, leftH)
                || inside(x, y, trayX, trayTop, mode == 2 ? modeWidth() : trayW, height - pad - trayTop))
            return PANEL;
        return NONE;
    }

    public static void cancelTouch() {
        capture = NONE;
        dragged = false;
        scrollTray = false;
    }

    public static boolean isCapturing() {
        return capture != NONE;
    }

    public static boolean down(int x, int y) {
        layout();
        downX = x;
        downY = y;
        dragged = false;
        capture = control(x, y);
        scrollTray = mode != 2 && inside(x, y, trayX, flagsY, trayW, 67);
        bodyAtDown = bodyScroll;
        trayAtDown = trayScroll;
        return capture != NONE;
    }

    public static boolean move(int x, int y) {
        if (capture == NONE) return false;
        dragged |= Math.abs(x - downX) > 6 || Math.abs(y - downY) > 6;
        if (dragged && capture == BODY)
            bodyScroll = Math.max(0f, Math.min(contentHeight() - bodyH, bodyAtDown + downY - y));
        if (dragged && scrollTray) trayScroll = clamp(trayAtDown + (downX - x) / ROW, 0, trayMax());
        return true;
    }

    public static boolean up(int x, int y) {
        if (!move(x, y)) return false;
        int target = capture;
        capture = NONE;
        if (dragged || target == PANEL || target == BODY) return true;
        layout();
        if (target != control(x, y)) return true;
        if (target == START) {
            StartupSave399s10.pendingNewGameDispatch = true;
            Pick368.start();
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

    private static int modeWidth() { return Math.min(trayW, mode == 2 ? 168 : 249); }
    private static int[] trayCivs() { return mode == 0 ? StartupLobbyData399s10.majorCivs : StartupLobbyData399s10.regionalCivs; }
    private static int trayCount() { return mode == 0 ? StartupLobbyData399s10.majorCount : StartupLobbyData399s10.regionalCount; }
    private static int visibleFlags() { return Math.max(0, (trayW - 8 + GAP) / (CARD + GAP)); }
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

    private static void text(SpriteBatch sb, String label, int x, int y, int w, Color color) {
        if (label != null && w > 0) StartupAssets399s10.drawFittedText(sb, label, x, y, w, 18, 1f, color, false);
    }

    private static void steel(SpriteBatch sb, String label, int id) {
        int[] r = bounds[id];
        GameUiPolish399s9.drawHoi4SteelButton(sb, r[0], r[1], r[2], r[3], capture == id && !dragged, false, true);
        StartupAssets399s10.drawFittedText(sb, label, r[0] + 6, r[1], r[2] - 12, r[3], 1f, PALE, true);
    }

    private static void tab(SpriteBatch sb, String label, int id, boolean selected) {
        int[] r = bounds[id];
        if (r[2] > 0) StartupAssets399s10.drawPillTab(sb, r[0], r[1], r[2], r[3], label, selected, false);
    }
}
