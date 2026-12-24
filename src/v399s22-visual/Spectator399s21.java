package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/** Read-only snapshot built with the native flag menu's decision list. */
final class Spectator399s21 {
    private Spectator399s21() {}

    static boolean isList(SliderMenu menu) {
        return menu instanceof Menu_InGame_FlagAction_Bot_Left
                && menu.getMenuElementsSize() > 0 && menu.getMenuElement(0) instanceof CountryChart399s22;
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
                    && menu.getMenuElement(element) instanceof CountryChart399s22;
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
            if (CFG.TEXT_HEIGHT <= 0 || !out.isEmpty()) return false;
            CountryData399s22 country = CountryData399s22.read(current());
            return out.addAll(CountryChart399s22.build(country, pad, width, rowHeight, panelHeight));
        } catch (RuntimeException unavailable) {
            // Leave the original empty list for Decide358's fallback during world changes.
            return false;
        }
    }
}
