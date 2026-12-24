package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class FocusClock391 {
    private FocusClock391() {}

    static void readDays(FocusTrees$Node node, Map<?, ?> values) {
        Object value = values.get("krDays");
        if (!(value instanceof Number)) return;
        double days = ((Number) value).doubleValue();
        if (Double.isNaN(days) || days < 0 || days > Integer.MAX_VALUE || days != Math.rint(days)) return;
        node.krDays391 = (int) days;
        node.turns = (int) ((node.krDays391 + 5L) / 6);
    }

    static int displayTurns(FocusTrees$Node node) {
        return node.krDays391 < 0 ? Tempo390.doubleTurns(node.turns) : (int) ((node.krDays391 + 2L) / 3);
    }

    static String durationLabel(FocusTrees$Node node) {
        return displayTurns(node) + " 回合 / " + days(node) + " 天";
    }

    static int days(FocusTrees$Node node) {
        return node.krDays391 < 0 ? (int) Math.min(Integer.MAX_VALUE, 6L * node.turns) : node.krDays391;
    }

    static boolean reached(int civ, FocusTrees$CountryState state, FocusTrees$Node node) {
        if (node.krDays391 < 0) return state.progress >= node.turns;
        IndustryRules$Country country = IndustryRules.country(civ);
        int carry = node.id.equals(country.focusClock148) ? Math.max(0, country.focusDayCarry148) : 0;
        return 6L * state.progress + carry >= node.krDays391;
    }

    static boolean start(int civ, String id) {
        synchronized (PhaseSettlement.class) {
            return FocusTrees.startUnlocked391(civ, id);
        }
    }

    static void immediate(int civ, FocusTrees$CountryState state, FocusTrees$Node node) {
        if (node.krDays391 != 0 || !FocusRewards.complete(civ, state, node)) return;
        boolean first = state.completed.add(node.id);
        state.activeId = null;
        state.progress = 0;
        if (first) FocusRewards.committed(civ);
    }

    static void announceStart(int civ, FocusTrees$Node node) {
        if (node.krDays391 == 0 && FocusTrees.state(civ).completed.contains(node.id)) {
            PBEditSafety.toast("国策完成：" + node.name);
            FocusTrees.showCompletePopup(civ, node);
        } else {
            PBEditSafety.toast("已开始国策：" + node.name);
        }
    }

    static String nationalKey(int civ, String tag) {
        String historical = CivilConflictIdentity281.focusTag(civ, tag);
        String normalized = historical == null ? "" : historical.toLowerCase(Locale.ROOT);
        int suffix = normalized.indexOf('_');
        if (suffix > 0) normalized = normalized.substring(0, suffix);
        switch (normalized) {
            case "rus1": return "rus";
            case "cangv": return "can";
            case "jap": return CFG.game.getCiv(civ).isVassal() ? "jap_subject" : "jap";
            case "ger": case "fra": case "eng": case "can": case "aus": case "rus": case "usa":
                return normalized;
            default: return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<FocusTrees$Node> tree(String key) {
        return key == null ? null : (List<FocusTrees$Node>) FocusTrees.TREES.get(key);
    }

    private static FocusTrees$Node find(List<FocusTrees$Node> tree, String id) {
        return tree == null || id == null ? null : FocusTrees.findNode(tree, id);
    }

    @SuppressWarnings("unchecked")
    private static List<FocusTrees$Node> previousTree(String key, String id) {
        if (id == null) return null;
        List<FocusTrees$Node> source = tree("any");
        if (find(source, id) != null) return source;
        source = tree("__v146_generic");
        if (find(source, id) != null) return source;
        if (id.startsWith("gen_")) {
            Map<String, FocusTrees$Node> legacy = FocusLegacy321.nodes();
            if (legacy.containsKey(id)) return new ArrayList<>(legacy.values());
        }
        if ("jap".equals(key)) return tree("jap_subject");
        if ("jap_subject".equals(key)) return tree("jap");
        return null;
    }

    static List<FocusTrees$Node> select(int civ, String tag) {
        String key = nationalKey(civ, tag);
        List<FocusTrees$Node> national = tree(key);
        if (national == null || national.isEmpty()) return null;
        FocusTrees$CountryState state = FocusTrees.state(civ);
        IndustryRules$Country country = IndustryRules.country(civ);
        if (state.activeId == null && (state.suspended253 == null || state.suspended253.isEmpty())
                && (country.pausedFocusDays390 == null || country.pausedFocusDays390.isEmpty())) return national;

        Set<String> ids = new LinkedHashSet<>();
        if (state.activeId != null) ids.add(state.activeId);
        if (state.suspended253 != null) ids.addAll(state.suspended253.keySet());
        if (country.pausedFocusDays390 != null) ids.addAll(country.pausedFocusDays390.keySet());
        List<FocusTrees$Node> combined = null;
        int row = 0;
        for (String id : ids) {
            if (id == null || (!id.equals(state.activeId) && state.completed.contains(id))) continue;
            if (find(national, id) != null) continue;
            List<FocusTrees$Node> source = previousTree(key, id);
            FocusTrees$Node old = find(source, id);
            if (old == null) continue;
            if (combined == null) {
                combined = new ArrayList<>(national);
                for (FocusTrees$Node node : national) row = Math.max(row, node.row + 2);
            }
            combined.add(legacyCard(old, source, row++, 0));
        }
        return combined == null ? national : combined;
    }

    static FocusTrees$Node notice(int civ, List<FocusTrees$Node> selected, String id) {
        FocusTrees$Node node = find(selected, id);
        if (node != null) return node;
        return find(previousTree(nationalKey(civ, CFG.game.getCiv(civ).getCivTag()), id), id);
    }

    @SuppressWarnings("unchecked")
    private static FocusTrees$Node legacyCard(FocusTrees$Node original, List<FocusTrees$Node> source, int row, int col) {
        FocusTrees$Node node = new FocusTrees$Node();
        node.id = original.id;
        node.name = original.name + "（旧项目）";
        node.image = original.image;
        node.turns = original.turns;
        node.krDays391 = original.krDays391;
        node.row = row;
        node.col = col;
        node.autoRow = row;
        node.autoCol = col;
        node.pp = original.pp;
        node.claimTag = original.claimTag;
        node.prereq.addAll(original.prereq);
        node.prereqAny321 = original.prereqAny321;
        node.mutuallyExclusive.addAll(original.mutuallyExclusive);
        node.legacyTree391 = source;
        node.krGate391 = original.krGate391;
        node.krGateText391 = original.krGateText391;
        node.resultText = original.resultText;
        node.statEffects = original.statEffects;
        node.statWhen = original.statWhen;
        node.money = original.money;
        node.manpowerPct = original.manpowerPct;
        node.infantryGear = original.infantryGear;
        node.artilleryGear = original.artilleryGear;
        node.armorGear = original.armorGear;
        node.happiness = original.happiness;
        node.warSupport = original.warSupport;
        node.tension = original.tension;
        node.supply = original.supply;
        node.civilFactories = original.civilFactories;
        node.militaryFactories = original.militaryFactories;
        node.dockyards = original.dockyards;
        node.destroyers = original.destroyers;
        FocusResultText.inherit(node, original);
        return node;
    }
}
