package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonValue;
import java.util.List;

public final class StartupScenario399s10 {
    private StartupScenario399s10() {}

    private static final Color VEIL = new Color(0x061322EB), GRID = new Color(0xC29C5426);
    private static final Color GOLD = new Color(0xFFDB8CFF), LIGHT = new Color(0xF2E8CCFF);
    private static final Color STEEL = new Color(0x1A232DFF);
    private static final Color INK = new Color(0x352719FF), BROWN = new Color(0x70492CFF);
    private static final Color BRASS = new Color(0xB58B48FF), WHITE = new Color();
    private static final int PAPER = 0, BACK = 1, LOAD = 2, CHOOSE = 3, CARD = 4, FIRST = 5;
    private static final int SCROLLBAR = FIRST + 4;
    private static final int[][] bounds = new int[SCROLLBAR + 1][4];
    private static final int[] civs = new int[4];
    private static final String[] names = new String[4], notes = new String[4];
    private static int factionCount;
    private static JsonValue source;
    private static boolean ready, dragging;
    private static String title, date, heading, year, description;
    private static List<String> lines;
    private static int wrapWidth, preferredCivId, pressed = -1, startX, startY, lastY;
    private static float scroll, speed, limit;
    private static long lastTime;

    private static final String EARTH = "Earth/", OPENING = "kaissreich";
    private static final int EARTH_COUNT = 6596;

    // The native index already resolves local overrides. Never change its order or source flags.
    static int openingRow(Game game, AoCMap map) {
        if (game == null || map == null || map.getActiveMapID() < 0
                || map.getActiveMapID() >= map.getNumOfMaps()
                || !EARTH.equals(map.getFile_ActiveMap_Path()) || game.getProvincesSize() != EARTH_COUNT)
            return -1;
        Game_Scenarios rows = game.getGameScenarios();
        if (rows == null || rows.lScenarios_TagsList == null || rows.isInternal == null
                || rows.lScenarios_TagsList.size() != rows.isInternal.size()) return -1;
        for (int i = 0; i < rows.lScenarios_TagsList.size(); i++) {
            if (!OPENING.equals(rows.getScenarioTag(i))) continue;
            return rows.isInternal.get(i) != null && rows.getScenarioYear(i) == 1936
                    && rows.getScenarioMonth(i) == 1 && rows.getScenarioDay(i) == 1 ? i : -1;
        }
        return -1;
    }

    private static boolean loaded(Game game, int row) {
        return game.getScenarioID() == row && EARTH.equals(game.scenarioMapLoadedPath)
                && game.scenarioMapLoadedProvinces == EARTH_COUNT && OPENING.equals(game.scenarioMapLoadedTag)
                && game.scenarioMapLoadedSource == (game.getGameScenarios().getScenarioIsInternal(row)
                        ? CampaignIdentity399s.INTERNAL : CampaignIdentity399s.LOCAL)
                && game.scenarioMapLoadedIdentity != null && !game.scenarioMapLoadedIdentity.restored
                && Game_Calendar.currentYear == 1936 && Game_Calendar.currentMonth == 1
                && Game_Calendar.currentDay == 1;
    }

    // Only called from normal New Game. The confirmation branch owns its existing
    // tryLoadScenario and initPlayers calls, so it needs just the selection here.
    static boolean prepareNewGame(boolean confirming) {
        Game game = CFG.game;
        int row;
        try {
            row = openingRow(game, CFG.map);
        } catch (RuntimeException invalidIndex) {
            row = -1;
        }
        if (row < 0) {
            PBEditSafety.toast("请检查地球地图和《世界大战的遗产》1936 年剧本");
            return false;
        }
        if (!confirming && loaded(game, row)) return true;
        game.setScenarioID(row);
        if (confirming) return true;
        if (!game.tryLoadScenario(false)) return false;
        game.initPlayers();
        return true;
    }

    public static void onEnter() {
        StartupConfig399s10.ensureLoaded();
        if ("< 切换剧本".equals(StartupConfig399s10.lobbyBack)) {
            StartupConfig399s10.lobbyBack = "< 返回剧本";
        }
        ready = dragging = false;
        scroll = speed = limit = 0;
        preferredCivId = 0;
        pressed = -1;
    }

    private static void prepare() {
        source = Pick368.cfg;
        title = Pick368.scenarioName();
        if (title == null || title.isEmpty()) title = Pick368.str(source, "title", "战史档案");
        date = Pick368.str(source, "date", "");
        if (date.isEmpty()) date = Game_Calendar.getCurrentDate();
        heading = title + " · " + date;
        year = "";
        int digits = 0;
        for (int i = 0; i < date.length(); i++) {
            digits = Character.isDigit(date.charAt(i)) ? digits + 1 : 0;
            if (digits == 4) {
                year = date.substring(i - 3, i + 1);
                break;
            }
        }
        description = Pick368.str(source, "desc", "");
        if (description.isEmpty()) description = Pick368.str(source, "description", "选择一个国家，开始这场战争。");
        lines = null;
        factionCount = 0;
        for (int i = 0; i < StartupConfig399s10.factionCount && factionCount < civs.length; i++) {
            int civ = Pick368.find(StartupConfig399s10.factionTags[i]);
            if (!valid(civ)) continue;
            civs[factionCount] = civ;
            names[factionCount] = StartupConfig399s10.factionNames[i];
            notes[factionCount] = StartupConfig399s10.factionNotes[i];
            factionCount++;
        }
        for (int i = factionCount; i < civs.length; i++) box(FIRST + i, 0, 0, 0, 0);
        ready = true;
    }

    private static boolean valid(int id) {
        return id > 0 && CFG.game != null && id < CFG.game.getCivsSize() && CFG.game.getCiv(id) != null;
    }

    private static void box(int id, int x, int y, int w, int h) {
        int[] r = bounds[id];
        r[0] = x;
        r[1] = y;
        r[2] = w;
        r[3] = h;
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, int h,
                             float scale, Color color, boolean center) {
        StartupAssets399s10.drawFittedText(b, s, x, y, w, h, scale, color, center);
    }

    public static void draw(SpriteBatch oSB) {
        if (!Pick368.bookmark) return;
        if (source != Pick368.cfg) onEnter();
        if (!ready) prepare();
        int sw = CFG.GAME_WIDTH, sh = CFG.GAME_HEIGHT, step = Math.max(24, sh / 16);
        AdaptiveUi$Theme.rect(oSB, 0, 0, sw, sh, VEIL);
        for (int i = sw / 2 % step; i < sw; i += step) AdaptiveUi$Theme.rect(oSB, i, 0, 1, sh, GRID);
        for (int i = sh / 2 % step; i < sh; i += step) AdaptiveUi$Theme.rect(oSB, 0, i, sw, 1, GRID);
        StartupAssets399s10.drawVignette(oSB, sw, sh, .85f);
        int w = sw * 86 / 100, h = sh * 88 / 100, x = (sw - w) / 2, y = (sh - h) / 2;
        StartupAssets399s10.drawMenuPanel(oSB, x, y, w, h);
        int p = Math.max(4, h / 64), crest = h * 15 / 100, card = h * 16 / 100, bh = h / 9;
        StartupAssets399s10.drawStartupCrest(oSB, x + w / 6, y + p, w * 2 / 3, crest,
                StartupConfig399s10.scenarioTitle, StartupConfig399s10.scenarioSubtitle);
        int left = x + 2 * p, width = w - 4 * p, top = y + crest + 2 * p;
        drawOpening(oSB, left, top, width, card, p);
        box(CARD, left, top, width, card);
        top += card + 2 * p;
        int bottom = y + h - 2 * p - bh, middle = bottom - 2 * p - top;
        int paper = width * 56 / 100, right = width * 40 / 100;
        drawPaper(oSB, left, top, paper, middle, p);
        drawBlocs(oSB, left + width - right, top, right, middle, p);
        button(oSB, BACK, StartupConfig399s10.scenarioBack, left, bottom, width / 4, bh);
        button(oSB, LOAD, StartupConfig399s10.scenarioLoad, left + width / 4 + p, bottom, width / 5, bh);
        button(oSB, CHOOSE, StartupConfig399s10.scenarioChoose, left + width - width / 3, bottom, width / 3, bh);
    }

    private static void drawOpening(SpriteBatch b, int x, int y, int w, int h, int p) {
        StartupAssets399s10.drawGoldCard(b, x, y, w, h, pressed == CARD, true);
        int side = w / 4, inset = Math.min(p * 2, side / 8), gap = h / 5;
        int start = x + side, end = x + w - side;
        AdaptiveUi$Theme.rect(b, start, y + gap, 1, h - 2 * gap, BRASS);
        AdaptiveUi$Theme.rect(b, end, y + gap, 1, h - 2 * gap, BRASS);
        text(b, year, x + inset, y + gap, side - 2 * inset, h - 2 * gap, 2.1f, GOLD, true);
        text(b, title, start + inset, y + gap, end - start - 2 * inset, h - 2 * gap, 1.65f, GOLD, true);
        pair(b, "起始日期", date, end + inset, y, side - 2 * inset, h, true);
    }

    private static void pair(SpriteBatch b, String a, String sub, int x, int y, int w, int h, boolean center) {
        text(b, a, x, y + h / 10, w, h * 45 / 100, 1.25f, GOLD, center);
        text(b, sub, x, y + h * 55 / 100, w, h * 34 / 100, .92f, LIGHT, center);
    }

    private static void drawPaper(SpriteBatch b, int x, int y, int w, int h, int p) {
        StartupAssets399s10.drawDispatchPaper(b, x, y, w, h);
        int tx = x + 3 * p, ty = y + h / 5, tw = w - 7 * p, th = y + h - 2 * p - ty;
        box(PAPER, tx, ty, tw, th);
        text(b, heading, tx, y + p, tw - w / 8, h / 5 - 2 * p, 1.25f, INK, false);
        AdaptiveUi$Theme.rect(b, tx, ty - p / 2, tw, 1, BROWN);
        if (lines == null || tw != wrapWidth) {
            lines = Pick368.wrapAll(description, tw);
            wrapWidth = tw;
        }
        int lh = Math.max(Math.round(CFG.TEXT_HEIGHT * 1.45f), Math.round(CFG.GAME_HEIGHT * 0.042f));
        int total = lines.size() * lh;
        limit = Math.max(0, total - th);
        if (pressed != PAPER) {
            float dt = Math.min(.05f, Gdx.graphics.getDeltaTime());
            scroll += speed * dt;
            speed *= Math.max(0f, 1f - 7f * dt);
            if (Math.abs(speed) < 2 || scroll <= 0 || scroll >= limit) speed = 0;
        }
        scroll = Math.max(0f, Math.min(limit, scroll));
        int offset = Math.round(scroll);
        for (int i = (offset + lh - 1) / lh; i < lines.size(); i++) {
            int yy = ty + i * lh - offset;
            if (yy + lh > ty + th) break;
            text(b, lines.get(i), tx, yy, tw, lh, 1f, INK, false);
        }
        int track = x + w - 2 * p, barX = track - p / 6, barW = Math.max(3, p / 3);
        box(SCROLLBAR, barX, ty, limit > 0 ? barW : 0, th);
        if (limit > 0) {
            int thumb = Math.max(2 * p, th * th / total);
            AdaptiveUi$Theme.rect(b, track, ty, 1, th, BROWN);
            AdaptiveUi$Theme.rect(b, barX, ty + Math.round((th - thumb) * scroll / limit),
                    barW, thumb, BRASS);
        }
    }

    private static void drawBlocs(SpriteBatch b, int x, int y, int w, int h, int p) {
        int head = h / 7, row = (h - head) / 4 - p;
        StartupAssets399s10.drawBrassBox(b, x, y, w, head, false, false);
        text(b, StartupConfig399s10.blocsTitle, x + p, y + p / 2, w - 2 * p, head - p, 1.1f, GOLD, true);
        for (int i = 0; i < factionCount; i++) {
            int id = FIRST + i, cy = y + head + p + i * (row + p), civ = civs[i];
            box(id, x, cy, valid(civ) ? w : 0, row);
            if (!valid(civ)) continue;
            StartupAssets399s10.drawBrassBox(b, x, cy, w, row, preferredCivId == civ, pressed == id);
            int fh = Math.min(row - 2 * p, w / 6), fw = fh * 3 / 2, fy = cy + (row - fh) / 2;
            Civilization c = CFG.game.getCiv(civ);
            WHITE.set(b.getColor());
            try {
                b.setColor(Color.WHITE);
                if (c != null && !c.getFlag_IsNull() && c.getFlag() != null) {
                    Image flag = c.getFlag();
                    flag.draw(b, x + p, fy - flag.getHeight(), fw, fh);
                } else {
                    AdaptiveUi$Theme.rect(b, x + p, fy, fw, fh, STEEL);
                }
                GameUiPolish399s9.drawTopFlagFrameOverlay(b, x + p, fy, fw, fh);
            } finally {
                b.setColor(WHITE);
            }
            int tx = x + fw + 3 * p, tw = w - fw - 5 * p;
            if (notes[i] != null && !notes[i].isEmpty()) pair(b, names[i], notes[i], tx, cy, tw, row, false);
            else text(b, names[i], tx, cy, tw, row, 1.15f, GOLD, false);
        }
    }

    private static void button(SpriteBatch b, int id, String label, int x, int y, int w, int h) {
        box(id, x, y, w, h);
        boolean down = pressed == id, accept = id == CHOOSE;
        boolean drawn = accept ? GameUiPolish399s9.drawHoi4AcceptButton(b, x, y, w, h, down, true)
                : GameUiPolish399s9.drawHoi4SteelButton(b, x, y, w, h, down, false, true);
        if (!drawn) StartupAssets399s10.drawBrassBox(b, x, y, w, h, accept, down);
        text(b, label, x + w / 12, y + h / 6, w * 5 / 6, h * 2 / 3, accept ? 1.4f : 1f, LIGHT, true);
    }

    private static boolean inside(int id, int x, int y) {
        int[] r = bounds[id];
        return x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3];
    }

    public static void cancelTouch() {
        pressed = -1;
        dragging = false;
        speed = 0;
    }

    public static boolean isCapturing() {
        return Pick368.bookmark;
    }

    private static void layoutBeforeDraw() {
        int sw = CFG.GAME_WIDTH, sh = CFG.GAME_HEIGHT;
        int w = sw * 86 / 100, h = sh * 88 / 100, x = (sw - w) / 2, y = (sh - h) / 2;
        int p = Math.max(4, h / 64), crest = h * 15 / 100, card = h * 16 / 100, bh = h / 9;
        int left = x + 2 * p, width = w - 4 * p, top = y + crest + 2 * p;
        box(CARD, left, top, width, card);
        top += card + 2 * p;
        int bottom = y + h - 2 * p - bh, middle = bottom - 2 * p - top;
        int paper = width * 56 / 100, right = width * 40 / 100;
        int head = middle / 7, row = (middle - head) / 4 - p;
        box(PAPER, left + 3 * p, top + middle / 5, paper - 7 * p, middle - 2 * p - middle / 5);
        box(SCROLLBAR, 0, 0, 0, 0);
        for (int i = 0; i < factionCount; i++)
            box(FIRST + i, left + width - right, top + head + p + i * (row + p), valid(civs[i]) ? right : 0, row);
        box(BACK, left, bottom, width / 4, bh);
        box(LOAD, left + width / 4 + p, bottom, width / 5, bh);
        box(CHOOSE, left + width - width / 3, bottom, width / 3, bh);
    }

    public static boolean down(int x, int y) {
        if (!Pick368.bookmark) return false;
        if (source != Pick368.cfg) onEnter();
        if (!ready) {
            prepare();
            layoutBeforeDraw();
        }
        pressed = -1;
        dragging = false;
        speed = 0;
        startX = x;
        startY = lastY = y;
        lastTime = System.nanoTime();
        for (int i = 0; i < bounds.length; i++) {
            if (inside(i, x, y)) {
                pressed = i == SCROLLBAR ? PAPER : i;
                break;
            }
        }
        return true;
    }

    public static boolean move(int x, int y) {
        if (!Pick368.bookmark) return false;
        long dx = x - startX, dy = y - startY;
        long threshold = pressed == PAPER ? Math.max(16, CFG.PADDING * 3) : Math.max(40, CFG.PADDING * 8);
        if (dx * dx + dy * dy > threshold * threshold) {
            if (pressed == PAPER) dragging = true;
            else pressed = -1;
        }
        if (pressed == PAPER && dragging && y != lastY) {
            long now = System.nanoTime();
            int delta = lastY - y;
            scroll = Math.min(limit, Math.max(0f, scroll + delta));
            speed = delta / Math.max(.01f, (now - lastTime) * 1e-9f);
            lastY = y;
            lastTime = now;
        }
        return true;
    }

    public static boolean up(int x, int y) {
        if (!move(x, y)) return false;
        int id = pressed;
        pressed = -1;
        if (!dragging || System.nanoTime() - lastTime > 100000000L) speed = 0;
        if (id <= PAPER || dragging || !inside(id, x, y)) return true;
        StartupMusic399s10.playClick();
        switch (id) {
            case BACK:
                Kr373.act(Kr373.A_MENU, 0);
                break;
            case LOAD:
                CFG.menuManager.setViewID(Menu.eLOADGAME);
                CFG.menuManager.setOrderOfMenu_LoadGame();
                break;
            case CARD:
            case CHOOSE:
                int civ = preferredCivId;
                Pick368.act(Pick368.A_CHOOSE, 0);
                if (civ > 0) Pick368.select(civ);
                break;
            default:
                preferredCivId = civs[id - FIRST];
        }
        return true;
    }
}
