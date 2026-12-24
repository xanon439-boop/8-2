package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** Read-only country snapshots. The selected ID belongs exclusively to this menu. */
public final class Spectator399s20 extends SliderMenu {
    private static final String[] TABS = {
        "内政", "外交", "国策科研", "经济", "生产", "陆军", "海军"
    };
    private static final String[] FOOTER = {
        "上一国", "-10页", "上页", "", "下页", "+10页", "下一国"
    };
    private static final Color DIM = new Color(0x060B1099);
    private static final Color STEEL = new Color(0x141B22FF);
    private static final Color BAND = new Color(0x1D2731FF);
    private static final Color BUTTON = new Color(0x303F4BFF);
    private static final Color ACTIVE = new Color(0x305548FF);
    private static final Color CLOSE = new Color(0x802C39FF);
    private static final Color BRASS = new Color(0xB89A62FF);
    private static final Color GOLD = new Color(0xE6C578FF);
    private static final Color IVORY = new Color(0xF4ECD8FF);
    private static final Color MUTED = new Color(0x9EA9ABFF);

    private static final int LIST = 0, REFRESH = 1, EXIT = 2, TABS_AT = 3;
    private static final int FOOT = TABS_AT + TABS.length, CELLS = FOOT + FOOTER.length;
    private final List<MenuElement> buttons = new ArrayList<MenuElement>();
    private final List<String> rows = new ArrayList<String>();
    private final List<String> lines = new ArrayList<String>();
    private final List<Integer> ids = new ArrayList<Integer>();
    private static Spectator399s20 activePanel;
    private WeakReference<Game> session;
    private int menuIndex;
    private int target, tab, page, pages;
    private boolean listing;
    private String country, stamp, title, subtitle;
    private int screenW, screenH, textH, pad, barH, bodyY, bodyH, lineH, capacity;
    private int titleX, titleW;

    private Spectator399s20() {}

    private static boolean available() {
        return CFG.SPECTATOR_MODE && CFG.game != null && CFG.menuManager != null
                && CFG.menuManager.getInGameView();
    }

    private static boolean valid(int civ) {
        return civ > 0 && civ < CFG.game.getCivsSize() && CFG.game.getCiv(civ) != null;
    }

    private static int current() {
        // Game.getPlayer creates a player for an out-of-range index.
        int player = CFG.PLAYER_TURNID;
        if (player < 0 || player >= CFG.game.getPlayersSize()) return -1;
        Player slot = CFG.game.getPlayer(player);
        return slot == null ? -1 : slot.getCivID();
    }

    // The legacy constructor removes expired peace requests before creating buttons.
    // Skip that maintenance only when there is no usable observer slot or mailbox.
    static boolean hasMessageBox() {
        if (CFG.game == null) return false;
        int id = current();
        if (!valid(id)) return false;
        Civilization civ = CFG.game.getCiv(id);
        if (civ.civGameData == null) return false;
        Civilization_Diplomacy_GameData diplomacy = civ.getCivilization_Diplomacy_GameData();
        return diplomacy != null && diplomacy.messageBox != null;
    }

    // Both turn engines hide the underlying civilization menu on a turn boundary.
    // Only that path may keep the snapshot. View changes and Back still close it.
    static boolean hasSnapshot(MenuManager manager) {
        return activePanel != null && manager == CFG.menuManager && activePanel.getVisible()
                && ModalGuard399s9.isAnyOpen(manager);
    }

    // Restored war and outliner menus can move ahead of the modal between turns.
    // Reorder before iteration, only if the modal has actually lost its position.
    static void beforeDraw(MenuManager manager, int view) {
        Spectator399s20 panel = activePanel;
        if (panel == null || manager != CFG.menuManager || view != manager.getViewID()
                || !panel.getVisible() || manager.getActiveOrder(0) == panel.menuIndex
                || ModalGuard399s9.backTarget(manager) != panel) return;
        int index = manager.getActiveMenu().indexOf(panel);
        if (index >= 0) {
            panel.menuIndex = index;
            manager.setOrderOfMenu(index);
        }
    }

    static void openFlag() {
        if (available()) show(current(), 0);
    }

    static void openProvince() {
        if (!available()) return;
        int id = CFG.game.getActiveProvinceID();
        if (id < 0 || id >= CFG.game.getProvincesSize()) id = CFG.ACTIVE_PROVINCE_INFO;
        Province province = id >= 0 && id < CFG.game.getProvincesSize() ? CFG.game.getProvince(id) : null;
        show(province == null ? -1 : province.getCivID(), 0);
    }

    static void openIntel() {
        if (available()) show(CFG.getActiveCivInfo(), 0);
    }

    static boolean openForCiv(int civ) {
        return available() && valid(civ) && show(civ, 0);
    }

    static void openFocus(int civ) {
        if (available()) show(civ, 2);
    }

    static void openCurrentFocus() {
        if (available()) show(current(), 2);
    }

    private static boolean show(int civ, int tab) {
        MenuManager manager = CFG.menuManager;
        List<?> active = manager.getActiveMenu();
        if (active == null) return false;
        Spectator399s20 panel = null;
        for (Object item : active) {
            if (item instanceof Spectator399s20) {
                panel = (Spectator399s20) item;
                break;
            }
        }
        if (panel == null) panel = new Spectator399s20();
        panel.session = new WeakReference<Game>(CFG.game);
        if (panel.resized()) panel.layout();
        panel.load(civ, tab, !valid(civ), 0);
        if (!active.contains(panel)) manager.pbufAddPanel(manager.getViewID(), panel);
        int index = manager.getActiveMenu().indexOf(panel);
        if (index < 0) return false;
        panel.menuIndex = index;
        manager.setOrderOfMenu(index);
        panel.setVisible(true);
        ModalGuard399s9.activate(manager, panel, 0);
        activePanel = panel;
        manager.uiResetHover();
        CFG.setRender_3(true);
        return true;
    }

    private boolean resized() {
        return buttons.isEmpty() || screenW != CFG.GAME_WIDTH || screenH != CFG.GAME_HEIGHT
                || textH != CFG.TEXT_HEIGHT;
    }

    private void layout() {
        screenW = CFG.GAME_WIDTH;
        screenH = CFG.GAME_HEIGHT;
        textH = CFG.TEXT_HEIGHT;
        pad = Math.max(2, Math.min(CFG.PADDING, Math.min(screenW, screenH) / 50));
        int w = screenW - pad * 4, h = screenH - pad * 4;
        int inner = w - pad * 2;
        barH = Math.min((h - 5 * pad) / 4, Math.max(textH + pad * 2, Touch399s6b.dp(38)));
        bodyY = pad * 3 + barH * 2;
        bodyH = h - barH - 2 * pad - bodyY;
        capacity = Math.max(1, bodyH / Math.max(1, textH + pad * 2));
        lineH = bodyH / capacity;
        buttons.clear();

        int side = inner / 7;
        titleX = pad + side * 3 / 2 + pad;
        titleW = w - pad * 2 - side * 2 - titleX;
        buttons.add(new Cell("全部国家", pad, pad, side * 3 / 2, barH));
        buttons.add(new Cell("刷新", w - pad - side * 2, pad, side - pad, barH));
        buttons.add(new Cell("关闭", w - pad - side, pad, side, barH));
        addBar(TABS, inner, 2 * pad + barH);
        addBar(FOOTER, inner, h - pad - barH);

        int columns = Math.max(1, Math.min(3, inner / Math.max(textH * 14, Touch399s6b.dp(200))));
        int count = Math.max(1, bodyH / (barH + pad));
        for (int row = 0; row < count; row++) {
            int y = bodyY + row * bodyH / count;
            for (int col = 0; col < columns; col++) {
                int x = col * (inner + pad) / columns;
                buttons.add(new Cell("", pad + x, y, (col + 1) * (inner + pad) / columns - x - pad,
                        bodyY + (row + 1) * bodyH / count - y - pad));
            }
        }
        initMenu(null, (screenW - w) / 2, (screenH - h) / 2, w, h, buttons, false, true);
    }

    private void addBar(String[] labels, int inner, int y) {
        for (int i = 0; i < labels.length; i++) {
            int x = i * (inner + pad) / labels.length;
            int right = (i + 1) * (inner + pad) / labels.length;
            buttons.add(new Cell(labels[i], pad + x, y, right - x - pad, barH));
        }
    }

    private Cell cell(int i) {
        return (Cell) buttons.get(i);
    }

    private static String name(int civ) {
        Civilization record = CFG.game.getCiv(civ);
        String name = record.civGameData == null ? null : record.getCivName();
        return civ + "  " + (name == null || name.isEmpty() ? "未命名国家" : name);
    }

    // Entries, tab changes and explicit refresh capture a new snapshot. Pagination
    // must remain stable while other countries continue their turns behind the menu.
    private void load(int civ, int section, boolean list, int requestedPage) {
        target = civ;
        tab = section;
        listing = list || !valid(civ);
        rows.clear();
        ids.clear();
        stamp = "看海只读 · 第" + Game_Calendar.currentTurn() + "回合";
        if (listing) {
            for (int id = 1; id < CFG.game.getCivsSize(); id++) {
                if (!valid(id)) continue;
                ids.add(Integer.valueOf(id));
                rows.add(name(id) + (CFG.game.getCiv(id).getNumOfProvinces() == 0 ? "  无领土" : ""));
            }
            if (!valid(target) && !ids.isEmpty()) target = ids.get(0).intValue();
            country = ids.size() + " 个国家";
            if (requestedPage < 0) requestedPage = ids.indexOf(Integer.valueOf(target)) / perPage();
        } else {
            country = name(civ);
            if (CFG.frontTextWidth(country) > titleW) rows.add(country);
            int start = rows.size();
            try {
                if (tab <= 2) ObserverCountry399s20.rows(civ, tab, rows);
                else if (tab <= 4) ObserverEconomy399s20.rows(civ, tab, rows);
                else ObserverForces399s20.rows(civ, tab, rows);
            } catch (RuntimeException unavailable) {
                rows.add("部分资料暂不可用，请稍后刷新。");
            }
            if (rows.size() == start) rows.add("暂无记录");
        }
        paginate(requestedPage);
    }

    private int perPage() {
        return listing ? buttons.size() - CELLS : capacity;
    }

    private void paginate(int requestedPage) {
        lines.clear();
        title = country + " · " + stamp;
        subtitle = null;
        if (CFG.frontTextWidth(title) > titleW) {
            title = UiLayout.fit(country, titleW, 0.65f);
            subtitle = UiLayout.fit(stamp, titleW, 0.65f);
        }
        if (!listing) {
            for (String row : rows) {
                if (row == null || row.isEmpty()) continue;
                String normalized = GameUiPolish399s9.normalizeGlyphs(row);
                int start = 0;
                for (int i = 0; i <= normalized.length(); i++) {
                    if (i == normalized.length() || normalized.charAt(i) == '\n') {
                        wrap(normalized.substring(start, i).trim(), getWidth() - pad * 6);
                        start = i + 1;
                    }
                }
            }
        }
        int total = listing ? ids.size() : lines.size();
        pages = Math.max(1, (total + perPage() - 1) / perPage());
        display(requestedPage);
    }

    // Binary search on code points, retaining the complete row across page breaks.
    private void wrap(String text, int width) {
        int start = 0;
        while (start < text.length()) {
            String tail = text.substring(start);
            if (CFG.frontTextWidth(tail) <= width) {
                lines.add(tail);
                break;
            }
            int low = 1, high = tail.codePointCount(0, tail.length());
            while (low < high) {
                int mid = (low + high + 1) / 2;
                if (CFG.frontTextWidth(tail.substring(0, tail.offsetByCodePoints(0, mid))) <= width)
                    low = mid;
                else high = mid - 1;
            }
            int end = text.offsetByCodePoints(start, low);
            int gap = text.lastIndexOf(' ', end - 1);
            if (gap > start + (end - start) * 2 / 3) end = gap + 1;
            lines.add(text.substring(start, end));
            start = end;
        }
    }

    private void display(int requestedPage) {
        page = Math.max(0, Math.min(pages - 1, requestedPage));
        cell(LIST).text = listing ? "返回详情" : "全部国家";
        cell(FOOT).text = listing ? "首页" : "上一国";
        cell(FOOT + 6).text = listing ? "末页" : "下一国";
        cell(FOOT + 3).text = (page + 1) + "/" + pages;
        for (int i = 0; i < buttons.size(); i++) {
            Cell c = cell(i);
            boolean enabled = true;
            c.selected = listing ? i == LIST : i == TABS_AT + tab;
            if (i >= CELLS) {
                int at = page * perPage() + i - CELLS;
                c.setVisible(listing && at < ids.size());
                c.text = c.getVisible() ? rows.get(at) : "";
                c.selected = c.getVisible() && ids.get(at).intValue() == target;
            } else if (i >= FOOT) {
                int slot = i - FOOT;
                if (slot == 3) enabled = false;
                else if (listing || (slot > 0 && slot < 6)) enabled = slot < 3 ? page > 0 : page + 1 < pages;
            }
            c.enabled = enabled;
            c.setClickable(c.getVisible() && enabled);
            c.setIsInView(c.getVisible());
            c.fit();
        }
    }

    private void step(int direction) {
        int count = CFG.game.getCivsSize() - 1;
        int id = target;
        for (int i = 0; i < count; i++) {
            id += direction;
            if (id > count) id = 1;
            if (id < 1) id = count;
            if (valid(id)) {
                load(id, tab, false, 0);
                break;
            }
        }
    }

    @Override
    protected void actionElement(int index) {
        if (!getVisible() || index < 0 || index >= buttons.size()) return;
        Cell clicked = cell(index);
        if (!clicked.getVisible() || !clicked.enabled) return;
        if (index == EXIT) actionClose();
        else if (index == LIST) load(target, tab, !listing, listing ? 0 : -1);
        else if (index == REFRESH) load(target, tab, listing, page);
        else if (index < FOOT) load(target, index - TABS_AT, false, 0);
        else if (index >= CELLS) {
            int at = page * perPage() + index - CELLS;
            if (listing && at < ids.size()) load(ids.get(at).intValue(), tab, false, 0);
        } else {
            switch (index - FOOT) {
                case 0: if (listing) display(0); else step(-1); break;
                case 1: display(page - 10); break;
                case 2: display(page - 1); break;
                case 4: display(page + 1); break;
                case 5: display(page + 10); break;
                case 6: if (listing) display(pages - 1); else step(1); break;
                default: break;
            }
        }
        CFG.setRender_3(true);
    }

    @Override
    protected boolean getVisible() {
        return super.getVisible() && available() && session != null && session.get() == CFG.game;
    }

    @Override
    protected void setVisible(boolean visible) {
        super.setVisible(visible);
        if (!visible) {
            if (activePanel == this) activePanel = null;
            rows.clear();
            lines.clear();
            ids.clear();
            session = null;
        }
    }

    @Override
    protected void actionClose() {
        setVisible(false);
        ModalGuard399s9.deactivate(this);
        CFG.setRender_3(true);
    }

    @Override
    public void onBackPressed() {
        actionClose();
    }

    @Override
    protected void draw(SpriteBatch batch, int ox, int oy, boolean active) {
        if (!getVisible()) return;
        if (resized()) {
            int offset = page * perPage();
            layout();
            paginate(offset / perPage());
            setVisible(true);
        }
        float saved = batch.getPackedColor();
        try {
            int x = getPosX() + ox, y = getPosY() + oy;
            AdaptiveUi$Theme.rect(batch, 0, 0, screenW, screenH, DIM);
            AdaptiveUi$Theme.rect(batch, x, y, getWidth(), getHeight(), BRASS);
            AdaptiveUi$Theme.rect(batch, x + 1, y + 1, getWidth() - 2, getHeight() - 2, STEEL);
            int headH = subtitle == null ? barH : barH / 2;
            GameUiPolish399s9.drawBoundedText(batch, title, x + titleX, y + pad, titleW, headH, GOLD, true);
            if (subtitle != null) GameUiPolish399s9.drawBoundedText(batch, subtitle, x + titleX,
                    y + pad + headH, titleW, barH - headH, IVORY, true);
            if (!listing) {
                for (int i = 0; i < capacity; i++) {
                    int at = page * capacity + i;
                    if (at >= lines.size()) break;
                    String text = lines.get(at);
                    boolean heading = text.startsWith("【");
                    int top = y + bodyY + i * lineH;
                    if (heading || (i & 1) == 0) AdaptiveUi$Theme.rect(batch, x + pad, top,
                            getWidth() - 2 * pad, lineH, heading ? ACTIVE : BAND);
                    GameUiPolish399s9.drawBoundedText(batch, text, x + pad * 2, top,
                            getWidth() - pad * 4, lineH, heading ? GOLD : IVORY, false);
                }
            }
            for (int i = 0; i < buttons.size(); i++) {
                Cell c = cell(i);
                if (c.getVisible()) c.draw(batch, x, y, i == EXIT, false);
            }
        } finally {
            batch.setPackedColor(saved);
        }
    }

    private static final class Cell extends MenuElement {
        String text, fitted;
        boolean selected, enabled;

        Cell(String label, int x, int y, int w, int h) {
            typeOfElement = MenuElement$TypeOfElement.BUTTON;
            text = label;
            setPosX(x);
            setPosY(y);
            setWidth(w);
            setHeight(h);
            setVisible(true);
        }

        void fit() {
            fitted = UiLayout.fit(text, getWidth() - 4, 0.65f);
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int oy, boolean close, boolean scrollable) {
            int x = ox + getPosX(), y = oy + getPosY();
            int w = getWidth(), h = getHeight();
            boolean highlight = selected || enabled && getIsHovered();
            Color bg = close ? CLOSE : highlight ? ACTIVE : enabled ? BUTTON : BAND;
            AdaptiveUi$Theme.rect(batch, x, y, w, h, bg);
            if (highlight) AdaptiveUi$Theme.rect(batch, x, y + h - 2, w, 2, BRASS);
            GameUiPolish399s9.drawBoundedText(batch, fitted, x + 2, y, w - 4, h,
                    highlight ? GOLD : enabled ? IVORY : MUTED, true);
        }
    }
}
