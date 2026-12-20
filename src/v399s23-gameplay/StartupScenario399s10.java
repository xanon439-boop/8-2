package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonValue;
import java.util.List;

public final class StartupScenario399s10 {
    private StartupScenario399s10() {}

    private static final Color GOLD = new Color(0xFFDB8CFF), LIGHT = new Color(0xF2E8CCFF);
    private static final Color STEEL = new Color(0x1A232DFF);
    private static final Color INK = new Color(0x342113FF), BROWN = new Color(0x56361EFF);
    private static final Color BRASS = new Color(0xB58B48FF), WHITE = new Color();
    private static final int PAPER = 0, BACK = 1, LOAD = 2, CHOOSE = 3, RECOMMEND = 4, FREE = 5, FIRST = 6;
    private static final int SCROLLBAR = FIRST + 8;
    private static final int[][] bounds = new int[SCROLLBAR + 1][4];
    private static final int[] civs = new int[8];
    private static final String[] names = new String[8];
    private static int factionCount;
    private static JsonValue source;
    private static boolean ready, dragging;
    private static String title, date, heading, description;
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
            PBEditSafety.toast("请检查地球地图和世界大战的遗产1936 年剧本");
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
        description = Pick368.str(source, "desc", "");
        if (description.isEmpty()) description = Pick368.str(source, "description", "选择一个国家，开始这场战争。");
        lines = null;
        factionCount = 0;
        for (int i = 0; i < Pick368.featured.size() && factionCount < civs.length; i++) {
            Object item = Pick368.featured.get(i);
            if (item instanceof Integer) add((Integer)item);
        }
        for (int i = 0; i < StartupConfig399s10.factionCount && factionCount < civs.length; i++)
            add(Pick368.find(StartupConfig399s10.factionTags[i]));
        preview(factionCount > 0 ? civs[0] : 0);
        for (int i = factionCount; i < civs.length; i++) box(FIRST + i, 0, 0, 0, 0);
        ready = true;
    }

    private static final String[] spiritNames = new String[6];
    private static final int[] spiritCategories = new int[6];
    private static int count;
    private static String leader, ideology, party, history, country;

    private static void add(int id) {
        if (!valid(id)) return;
        for (int i = 0; i < factionCount; i++) if (civs[i] == id) return;
        civs[factionCount] = id;
        names[factionCount++] = CFG.game.getCiv(id).getCivName();
    }

    private static void preview(int id) {
        preferredCivId = 0;
        count = 0;
        java.util.Arrays.fill(spiritNames, null);
        java.util.Arrays.fill(spiritCategories, 0);
        lines = null;
        scroll = speed = limit = 0;
        history = description;
        country = "在地图上选择国家";
        leader = ideology = party = "—";
        if (!valid(id)) return;
        preferredCivId = id;
        StartupLobbyData399s10.ensure(id);
        count = Math.min(spiritNames.length, StartupLobbyData399s10.spiritCount);
        System.arraycopy(StartupLobbyData399s10.spiritNames, 0, spiritNames, 0, count);
        System.arraycopy(StartupLobbyData399s10.spiritCategories, 0, spiritCategories, 0, count);
        Civilization c = CFG.game.getCiv(id);
        country = c.getCivName();
        JsonValue info = Pick368.country(id);
        history = Pick368.str(info, "desc", description);
        leader = Pick368.str(info, "leader", Pick368.leaderName(c));
        try {
            ideology = CFG.ideologiesManager.getIdeology(c.getIdeologyID()).getName();
        } catch (RuntimeException missing) { ideology = "—"; }
        try {
            PartyPolitics$State state = PartyPolitics.existing(c);
            if (state == null) state = PartyPolitics.opening(c);
            if (state != null) {
                int index = PartyPolitics.incumbent(state);
                if (index >= 0) party = PartyPolitics.displayName(state, index);
            }
        } catch (RuntimeException missing) { party = "—"; }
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
        WHITE.set(oSB.getColor());
        try { layout(oSB); } finally { oSB.setColor(WHITE); }
    }

    private static void layout(SpriteBatch b) {
        int w = CFG.GAME_WIDTH * 92 / 100, h = CFG.GAME_HEIGHT * 92 / 100;
        int x = (CFG.GAME_WIDTH - w) / 2, y = (CFG.GAME_HEIGHT - h) / 2;
        int p = Math.max(3, h / 64), l = x + 2*p, span = w - 4*p, top = y + 2*p;
        int row = h/5, bh = h/10, tab = top + row + bh, bottom = y+h-2*p-bh;
        int mid = tab+bh+p, mh = bottom-mid-p, col = span*29/100;
        int right = l+2*col+2*p, rw = span-2*col-2*p;
        if (b != null) {
            StartupAssets399s10.drawMenuPanel(b,x,y,w,h);
            text(b,heading,l,top+row,span,bh,1.5f,GOLD,true);
        }
        for (int i=0; i<factionCount; i++) {
            int cw = (span+p)/factionCount-p, cx = l+i*(cw+p), id = FIRST+i;
            box(id,cx,top,cw,row);
            if (b == null) continue;
            StartupAssets399s10.drawBrassBox(b,cx,top,cw,row,civs[i]==preferredCivId,pressed==id);
            Civilization c = CFG.game.getCiv(civs[i]);
            int fh = Math.min(row*3/5,(cw-2*p)*2/3), fw = fh*3/2, fx = cx+(cw-fw)/2;
            if (!c.getFlag_IsNull() && c.getFlag()!=null) {
                Image flag = c.getFlag();
                b.setColor(Color.WHITE);
                flag.draw(b,fx,top+p-flag.getHeight(),fw,fh);
                GameUiPolish399s9.drawTopFlagFrameOverlay(b,fx,top+p,fw,fh);
            }
            text(b,names[i],cx+p,top+row*2/3,cw-2*p,row/3,1f,GOLD,true);
        }
        button(b,RECOMMEND,"推荐游玩",l+span/4,tab,span/4-p,bh);
        button(b,FREE,"自由选国",l+span/2+p,tab,span/4-p,bh);
        button(b,BACK,StartupConfig399s10.scenarioBack,l,bottom,span/5,bh);
        button(b,CHOOSE,"选择国家",l+span/3,bottom,span/3,bh);
        button(b,LOAD,StartupConfig399s10.scenarioLoad,l+span-span/5,bottom,span/5,bh);
        if (b == null) {
            box(PAPER,right+3*p,mid+mh/5,rw-7*p,mh-2*p-mh/5);
            box(SCROLLBAR,0,0,0,0);
            return;
        }
        int center = l+col+p, head = mh/5, line = (mh-head)/3;
        StartupAssets399s10.drawDispatchPaper(b,l,mid,col,mh);
        Pick368.frame(b,center,mid,col,mh,STEEL);
        text(b,country,l+p,mid,col-2*p,head,1.2f,INK,true);
        pair(b,"领袖",leader,l+p,mid+head,col-2*p,line,true);
        pair(b,"意识形态",ideology,l+p,mid+head+line,col-2*p,line,true);
        pair(b,"执政党",party,l+p,mid+head+2*line,col-2*p,line,true);
        text(b,"民族精神",center,mid,col,head,1.2f,GOLD,true);
        int cell = col/3, rowHeight = (mh-head)/2, labelHeight = rowHeight/3;
        int radius = Math.min(cell-p, rowHeight-labelHeight-p)/2;
        if (count==0) text(b,"—",center,mid+head,col,mh-head,1f,LIGHT,true);
        for (int i=0;i<count;i++) {
            int ix = center+i%3*cell, iy = mid+head+i/3*rowHeight;
            StartupLobbyData399s10.drawSpiritCategoryEmblem(b, ix+cell/2,
                    iy+(rowHeight-labelHeight)/2, radius, spiritCategories[i]);
            text(b,spiritNames[i],ix+p/2,iy+rowHeight-labelHeight,cell-p,labelHeight,.9f,LIGHT,true);
        }
        drawPaper(b,right,mid,rw,mh,p);
    }

    private static void pair(SpriteBatch b, String a, String sub, int x, int y, int w, int h, boolean center) {
        text(b, a, x, y + h / 10, w, h * 45 / 100, 1.25f, BROWN, center);
        text(b, sub, x, y + h * 55 / 100, w, h * 34 / 100, .92f, INK, center);
    }

    private static void drawPaper(SpriteBatch b, int x, int y, int w, int h, int p) {
        StartupAssets399s10.drawDispatchPaper(b, x, y, w, h);
        int tx = x + 3 * p, ty = y + h / 5, tw = w - 7 * p, th = y + h - 2 * p - ty;
        box(PAPER, tx, ty, tw, th);
        text(b, "历史简介", tx, y + p, tw - w / 8, h / 5 - 2 * p, 1.25f, INK, false);
        AdaptiveUi$Theme.rect(b, tx, ty - p / 2, tw, 1, BROWN);
        if (lines == null || tw != wrapWidth) {
            lines = Pick368.wrapAll(history, tw);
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

    private static void button(SpriteBatch b, int id, String label, int x, int y, int w, int h) {
        box(id, x, y, w, h);
        if (b == null) return;
        boolean down = pressed == id, accept = id == CHOOSE
                || id == RECOMMEND && preferredCivId > 0 || id == FREE && preferredCivId == 0;
        boolean drawn = StartupAssets399s10.drawHudButton(b, x, y, w, h, accept, down);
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

    public static boolean down(int x, int y) {
        if (!Pick368.bookmark) return false;
        if (source != Pick368.cfg) onEnter();
        if (!ready) {
            prepare();
            layout(null);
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
            case RECOMMEND:
                if (preferredCivId == 0 && factionCount > 0) preview(civs[0]);
                break;
            case FREE:
                preview(0);
                break;
            case CHOOSE:
                int civ = preferredCivId;
                Pick368.act(Pick368.A_CHOOSE, 0);
                if (civ > 0) Pick368.select(civ);
                break;
            default:
                preview(civs[id - FIRST]);
        }
        return true;
    }
}
