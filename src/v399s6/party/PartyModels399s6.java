package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

final class PartyModels399s6 {
    private static Bookmark bookmark;

    private PartyModels399s6() {}

    static boolean hasParties(PartyPolitics$State state) {
        return state != null && state.parties != null && state.shares != null
                && state.parties.length > 0 && state.parties.length == state.shares.length;
    }

    static PartyPolitics$State read(int country) {
        Game game = CFG.game;
        if (game == null || !FrontlineRules.valid(country)) return null;
        PartyPolitics$State state = PartyPolitics.existing(game.getCiv(country));
        return hasParties(state) ? state : null;
    }

    static void applyOpening(ScenarioSetup$Data data, Civilization country) {
        if (country == null || country.civGameData == null) return;
        PartyPolitics$State authored = data == null ? null : data.partyOpening185;
        PartyPolitics$State state = authored == null ? PartyPolitics.opening(country) : authored.openingCopy();
        if (hasParties(state)) {
            state.initialLeaderPending = true;
            state.scenarioOffice = true;
            PartyPolitics.assign(country, state);
        } else {
            PartyPolitics.assign(country, null);
        }
    }

    static String savedOffice(PartyPolitics$State state) {
        return state.incumbent == null ? "" : state.incumbent;
    }

    static void setRecoveredOffice(PartyPolitics$State state) {
        if (hasParties(state)) state.incumbent = state.parties[PartyPolitics.incumbent(state)];
    }

    static String focusIdentity(int country, String originalTag) {
        if (CFG.game == null || !FrontlineRules.valid(country)) return originalTag;
        Civilization civ = CFG.game.getCiv(country);
        return civ == null ? originalTag : CivilConflictIdentity281.tag(civ);
    }

    static String focusTree(int country, String originalTag) {
        String identity = focusIdentity(country, originalTag);
        PartyPolitics$State state = read(country);
        if (state == null) return identity;
        PartyGovernment$Ledger ledger = state.government;
        if (ledger != null) {
            String ownTag = PartyGovernment.base(identity);
            if (!ledger.countryFocusBound281 && originalTag != null
                    && !ownTag.equals(PartyGovernment.base(originalTag.toLowerCase(Locale.ROOT)))) {
                String inherited = conflictTree(country, identity);
                if (inherited != null) return "any".equals(inherited) ? "" : inherited;
            }
            if (validTree(ledger.focusTreeTag)) return "any".equals(ledger.focusTreeTag) ? "" : ledger.focusTreeTag;
            if (ledger.originalTag != null) {
                String founded = ledger.originalTag.toLowerCase(Locale.ROOT);
                if (ownTag.equals(PartyGovernment.base(founded)) && validTree(founded)) return founded;
            }
        }
        String selected = selectTree(identity);
        return "any".equals(selected) ? "" : selected;
    }

    private static String conflictTree(int country, String identity) {
        if (!FocusTrees.loaded) return null;
        Game game = CFG.game;
        for (int other = 1; other < game.getCivsSize(); other++) {
            if (other == country) continue;
            Civilization civ = game.getCiv(other);
            if (civ == null || !identity.equalsIgnoreCase(civ.getCivTag())) continue;
            PartyPolitics$State state = PartyPolitics.existing(civ);
            PartyGovernment$Ledger ledger = state == null ? null : state.government;
            return ledger != null && validTree(ledger.focusTreeTag) ? ledger.focusTreeTag : selectTree(identity);
        }
        return null;
    }

    private static boolean validTree(String tag) {
        return tag != null && FocusTrees.TREES.containsKey(tag);
    }

    private static String selectTree(String tag) {
        if (validTree(tag)) return tag;
        String base = PartyGovernment.base(tag);
        return validTree(base) ? base : "any";
    }

    static String displayName(PartyPolitics$State state, int slot) {
        PartyPolitics$Catalog catalog = PoliticsFilesAuthority.catalog();
        String id = state.parties[slot];
        PartyPolitics$Party definition = (PartyPolitics$Party) catalog.entries.get(id);
        if (definition == null) return id + "（政党名册缺少定义）";
        for (int index = 0; index < state.parties.length; index++) {
            if (index == slot) continue;
            PartyPolitics$Party other = (PartyPolitics$Party) catalog.entries.get(state.parties[index]);
            if (other != null && definition.name.equals(other.name)) return definition.name + " [" + id + "]";
        }
        return definition.name;
    }

    static int[] colors(PartyPolitics$State state, int length) {
        PartyPolitics$Catalog catalog = PoliticsFilesAuthority.catalog();
        int[] colors = new int[length];
        for (int index = 0; index < length; index++) {
            PartyPolitics$Party definition = (PartyPolitics$Party) catalog.entries.get(state.parties[index]);
            colors[index] = definition == null ? 0x9da29fff : definition.rgba;
        }
        return colors;
    }

    private static final class Bookmark {
        final PartyPolitics$Catalog catalog;
        final PartyPolitics$State state;
        final String[] ids;
        final int[] shares;
        final String office;
        final Set<?> banned;

        Bookmark(PartyPolitics$Catalog catalog, PartyPolitics$State state) {
            this.catalog = catalog;
            this.state = state;
            ids = state == null || state.parties == null ? null : state.parties.clone();
            shares = state == null || state.shares == null ? null : state.shares.clone();
            office = state == null ? null : state.incumbent;
            banned = state == null || state.banned == null ? null : new HashSet<>((Set<?>) state.banned);
        }

        boolean matches(PartyPolitics$Catalog current, PartyPolitics$State saved) {
            return catalog == current && state == saved && (saved == null
                    || Arrays.equals(ids, saved.parties) && Arrays.equals(shares, saved.shares)
                    && Objects.equals(office, saved.incumbent) && Objects.equals(banned, saved.banned));
        }
    }

    static boolean bookmarkCurrent(int id) {
        return bookmark != null && bookmark.matches(PoliticsFilesAuthority.catalog(),
                PartyPolitics.existing(CFG.game.getCiv(id)));
    }

    static void rememberBookmark(Civilization country) {
        bookmark = new Bookmark(PoliticsFilesAuthority.catalog(), PartyPolitics.existing(country));
    }
}
