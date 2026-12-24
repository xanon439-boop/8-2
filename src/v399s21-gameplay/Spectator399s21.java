package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Read-only snapshot built with the native flag menu's decision list. */
final class Spectator399s21 {
    private Spectator399s21() {}

    static boolean isList(SliderMenu menu) {
        return menu instanceof Menu_InGame_FlagAction_Bot_Left
                && menu.getMenuElementsSize() > 0 && menu.getMenuElement(0) instanceof Row;
    }

    static boolean ownsRelease(MenuManager manager) {
        if (!CFG.SPECTATOR_MODE || manager == null) return false;
        try {
            int index = manager.getActiveSliderMenuID();
            int element = manager.getActiveMenuElementID();
            if (index < 0 || element < 0) return false;
            List<?> menus = manager.getActiveMenu();
            if (menus == null || index >= menus.size()) return false;
            SliderMenu menu = (SliderMenu) menus.get(index);
            return isList(menu) && menu.getVisible() && element < menu.getMenuElementsSize()
                    && menu.getMenuElement(element) instanceof Row;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static int current() {
        // An out-of-range Game.getPlayer call creates a player.
        int slot = CFG.PLAYER_TURNID;
        if (CFG.game == null || slot < 0 || slot >= CFG.game.getPlayersSize()) return -1;
        Player player = CFG.game.getPlayer(slot);
        return player == null ? -1 : player.getCivID();
    }

    static boolean hasMessageBox() {
        try {
            int id = current();
            if (id <= 0 || id >= CFG.game.getCivsSize()) return false;
            Civilization civ = CFG.game.getCiv(id);
            if (civ == null || civ.civGameData == null) return false;
            Civilization_Diplomacy_GameData diplomacy = civ.getCivilization_Diplomacy_GameData();
            return diplomacy != null && diplomacy.messageBox != null;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    static boolean fill(List<MenuElement> out, int pad, int width, int rowHeight, int panelHeight) {
        if (!CFG.SPECTATOR_MODE || CFG.game == null || out == null || pad < 0
                || width <= 3 * pad || rowHeight <= 0) return false;
        try {
            int size = CFG.game.getCivsSize();
            if (size <= 1 || CFG.TEXT_HEIGHT <= 0 || !out.isEmpty()) return false;
            int active = current();
            List<Civilization> countries = new ArrayList<Civilization>();
            List<Civilization> landless = new ArrayList<Civilization>();
            for (int id = 1; id < size; id++) {
                Civilization civ = CFG.game.getCiv(id);
                // getCiv falls back to neutral if a world is still loading.
                if (civ == null || civ.getCivID() != id) continue;
                if (id == active) countries.add(0, civ);
                else if (civ.getNumOfProvinces() > 0) countries.add(civ);
                else landless.add(civ);
            }
            countries.addAll(landless);
            if (countries.isEmpty()) return false;

            int h = Math.min(rowHeight, CFG.TEXT_HEIGHT + pad * 2);
            int detail = Math.min(rowHeight, CFG.TEXT_HEIGHT + pad);
            int y = pad;
            boolean wide = width - 3 * pad >= CFG.TEXT_HEIGHT * 16;
            int[] factories = wide ? factories(size) : null;
            List<MenuElement> rows = new ArrayList<MenuElement>(1 + 3 * countries.size());
            int totalHeight = h + pad + countries.size() * (h + pad + 2 * detail);
            rows.add(new Row(pad, y, width, h, "各国概况 · " + countries.size() + " 国",
                    totalHeight > panelHeight ? "上下滑动" : "", Row.HEADER));
            y += h + pad;
            for (Civilization civ : countries) {
                int id = civ.getCivID();
                Save_Civ_GameData data = civ.civGameData;
                String name = data == null ? null : civ.getCivName();
                if (name == null || name.trim().isEmpty()) name = "国家 #" + id;
                else name = name.replace('\n', ' ').replace('\r', ' ').trim();
                int count = civ.getNumOfProvinces();
                String land = count == 0 ? "无领土" : "省份 " + number(count);
                if (wide) land += "  工厂 " + (factories == null ? "-" : number(factories[id]));
                rows.add(new Row(pad, y, width, h, name, land, id == active ? Row.ACTIVE : Row.BAND));
                y += h;

                // getManPower settles the ledger. A fresh save initializes iManPower to 1.
                String manpower = data != null && data.mpInitialized ? number(data.iManPower) : "-";
                rows.add(new Row(pad, y, width, detail, "人口 " + population(civ), "人力 " + manpower, null));
                y += detail;
                DivisionModel$State state = data == null ? null : data.divisionState;
                int divisions = -1;
                long men = -1;
                if (state != null && state.divisions != null) {
                    divisions = 0;
                    men = 0;
                    for (Object item : state.divisions) {
                        if (!(item instanceof DivisionModel$Division)) {
                            divisions = -1;
                            men = -1;
                            break;
                        }
                        divisions++;
                        men += ((DivisionModel$Division) item).men;
                    }
                }
                rows.add(new Row(pad, y, width, detail, "陆军 " + number(divisions) + " 师", "兵力 " + number(men), null));
                y += detail + pad;
            }
            MenuElement last = rows.get(rows.size() - 1);
            if (last.getPosY() + last.getHeight() < panelHeight)
                last.setHeight(panelHeight - last.getPosY());
            return out.addAll(rows);
        } catch (RuntimeException unavailable) {
            // Leave the original empty list for Decide358's fallback during world changes.
            return false;
        }
    }

    private static String population(Civilization civ) {
        try {
            // Reads only this country's province list, including occupied territory.
            return number(civ.countPopulation());
        } catch (RuntimeException incompleteProvince) {
            return "-";
        }
    }

    private static int[] factories(int size) {
        // Site.controller is updated before the derived CONTROLLED cache is invalidated.
        // Never call IndustryRules.ensure or controlled: both can write game state.
        if (IndustryRules.indexedGame != CFG.game) return null;
        int[] totals = new int[size];
        Arrays.fill(totals, -1);
        for (Object value : IndustryRules.INDEX.values()) {
            if (!(value instanceof IndustryRules$Site)) continue;
            IndustryRules$Site site = (IndustryRules$Site) value;
            int id = site.controller;
            if (id <= 0 || id >= size || totals[id] == -2) continue;
            if (site.factories == null) {
                totals[id] = -2;
                continue;
            }
            if (totals[id] < 0) totals[id] = 0;
            for (Object item : site.factories) if (item instanceof IndustryRules$Factory) totals[id]++;
        }
        return totals;
    }

    private static String number(long value) {
        if (value < 0) return "-";
        if (value < 10000) return Long.toString(value);
        long unit = value >= 100000000 ? 100000000 : 10000;
        long tenth = value % unit / (unit / 10);
        return Long.toString(value / unit) + (tenth == 0 ? "" : "." + tenth) + (unit == 10000 ? "万" : "亿");
    }

    private static final class Row extends MenuElement {
        static final Color HEADER = new Color(0x303F4BFF);
        static final Color ACTIVE = new Color(0x305548FF);
        static final Color BAND = new Color(0x1D2731FF);
        private static final Color GOLD = new Color(0xE6C578FF);
        private static final Color IVORY = new Color(0xF4ECD8FF);

        private final Color band;
        private final String text, left, right;
        private final int pad, top, column, height;

        Row(int pad, int y, int width, int height, String first, String second, Color background) {
            typeOfElement = MenuElement$TypeOfElement.TEXT;
            // Include the gutters and the gap above each heading in the drag area.
            this.pad = pad;
            this.height = height;
            top = background == null ? 0 : pad;
            setPosX(0);
            setPosY(y - top);
            setWidth(width + 2 * pad);
            setHeight(height + top);
            setVisible(true);
            setClickable(false);
            band = background;
            text = first + "  " + second;
            column = (width - 3 * pad) / 2;
            if (band == HEADER && CFG.frontTextWidth(first) * 0.65f > column) first = "各国概况";
            if (band == null) first = compact(first);
            if (band != HEADER) second = compact(second);
            left = UiLayout.fit(first, column, 0.65f);
            right = UiLayout.fit(second, column, 0.65f);
        }

        private String compact(String value) {
            if (CFG.frontTextWidth(value) * 0.65f <= column) return value;
            String shortValue = value.replace(" ", "");
            int dot = shortValue.indexOf('.');
            if (dot >= 0 && CFG.frontTextWidth(shortValue) * 0.65f > column)
                return shortValue.substring(0, dot) + shortValue.substring(dot + 2);
            return shortValue;
        }

        @Override
        protected String getText() {
            return text;
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int oy, boolean active, boolean scrollable) {
            int x = ox + getPosX() + pad, y = oy + getPosY() + top;
            float saved = batch.getPackedColor();
            try {
                if (band != null) AdaptiveUi$Theme.rect(batch, x, y, getWidth() - 2 * pad, height, band);
                GameUiPolish399s9.drawBoundedText(batch, left, x + pad, y, column, height,
                        band == null ? IVORY : GOLD, false);
                GameUiPolish399s9.drawBoundedText(batch, right, x + column + 2 * pad, y, column, height,
                        IVORY, false);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }
}
