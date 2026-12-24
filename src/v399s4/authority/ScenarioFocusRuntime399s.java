package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class ScenarioFocusRuntime399s {
    private ScenarioFocusRuntime399s() {}

    static String ideology(int civ) {
        String configured = ScenarioRules399s.ideology(civ, null);
        if (configured != null) return configured;
        Civilization country = CFG.game.getCiv(civ);
        PartyGovernment$Platform party = PartyGovernment.ruling(country);
        String suffix = party == null ? null : party.suffix;
        if (suffix == null || suffix.isEmpty()) {
            String tag = country.getCivTag();
            int split = tag == null ? -1 : tag.lastIndexOf('_');
            suffix = split < 0 ? "" : tag.substring(split + 1);
        }
        return suffix;
    }

    static List<?> previousTree(String key, String id) {
        if (id == null) return null;
        if (!ScenarioFocusAuthority.authoritative()) {
            List<?> previous = treeWith("any", id);
            if (previous != null) return previous;
        }
        List<?> previous = treeWith("__v146_generic", id);
        if (previous != null) return previous;
        Map<?, ?> legacy = ScenarioFocusAuthority.legacyNodes();
        if (legacy.containsKey(id)) return new ArrayList<>(legacy.values());
        for (Object candidate : ScenarioRules399s.previousTrees(key)) {
            previous = treeWith(candidate, id);
            if (previous != null) return previous;
        }
        return null;
    }

    private static List<?> treeWith(Object name, String id) {
        List<?> nodes = ScenarioRules399s.list(FocusTrees.TREES.get(name));
        return FocusTrees.findNode(nodes, id) == null ? null : nodes;
    }

    static void immediate(int civ, FocusTrees$CountryState state, FocusTrees$Node node) {
        if (node.krDays391 != 0 || !FocusRewards.complete(civ, state, node)) return;
        boolean first = state.completed.add(node.id);
        state.activeId = null;
        state.progress = 0;
        if (first) {
            FocusRewards.committed(civ);
            ScenarioFocusHooks399s.completed(civ, node);
        }
    }

    static void complete(int civ, String id, boolean reward) {
        FocusTrees$CountryState state = FocusTrees.state(civ);
        if (state.completed.contains(id)) return;
        FocusTrees$Node node = FocusTrees.findNode(FocusTrees.treeFor(civ), id);
        if (node == null) return;
        if (!ScenarioFocusHooks399s.allowCompletion(civ, node)) {
            if (reward) Kr398g.state(civ).deferred.add(id);
            return;
        }
        IndustryRules$Country country = IndustryRules.country(civ);
        if (reward && FocusRewards.pending(civ) && !id.equals(country.focusRewardId)) {
            Kr398g.state(civ).deferred.add(id);
            return;
        }
        String clock = country.focusClock148;
        int carry = country.focusDayCarry148;
        if (reward && !FocusRewards.complete(civ, state, node)) {
            Kr398g.state(civ).deferred.add(id);
            return;
        }
        if (reward) {
            FocusRewards.committed(civ);
            if (state.activeId != null && !id.equals(state.activeId)) {
                country.focusClock148 = clock;
                country.focusDayCarry148 = carry;
            }
        }
        state.completed.add(id);
        if (id.equals(state.activeId)) {
            state.activeId = null;
            state.progress = 0;
        }
        FocusTrees.syncCiv(civ, state);
        Hoi4Hud.invalidateAlerts();
        ScenarioFocusHooks399s.completed(civ, node);
    }

    static void tick(int civ, FocusTrees$CountryState country, List<?> nodes) {
        Kr398g.seedCalendar399k(civ);
        Flow399g.tick(civ);
        Kr398g$State state = Kr398g.field(IndustryRules.country(civ));
        Map<?, ?> projectTable = scriptTable("projects");
        if (state == null && !projectTable.isEmpty()) state = Kr398g.state(civ);
        if (state != null) {
            ScenarioFocusHooks399s.retry(civ, state, nodes);
            Guard398k.opening(civ);
            if (!state.deferred.isEmpty()) {
                String pending = (String) state.deferred.iterator().next();
                state.deferred.remove(pending);
                complete(civ, pending, true);
            }
            Projects398k.tick(civ, state);
            if (!state.projects.isEmpty() && !CFG.game.isControlledByPlayer(civ)
                    && state.lastProjectTurn != Game_Calendar.TURN_ID) {
                state.lastProjectTurn = Game_Calendar.TURN_ID;
                String selected = null;
                for (Object id : state.projects) {
                    List<?> project = ScenarioRules399s.list(projectTable.get(id));
                    if (project.size() > 9 && Boolean.TRUE.equals(project.get(9)) && Kr398g.canProject(civ, project)) {
                        selected = (String) id;
                        break;
                    }
                }
                if (selected != null) Kr398g.purchase(civ, selected);
            }
        }
        for (Object row : ScenarioRules399s.list(scriptTable("sync").get(Kr398g.tag(civ)))) {
            List<?> entry = ScenarioRules399s.list(row);
            if (entry.size() == 2 && CFG.game.getCiv(civ).getEvent_TookDecision((String) entry.get(0)))
                complete(civ, (String) entry.get(1), false);
        }
        Map<?, ?> bypass = scriptTable("bypass");
        if (nodes == null) return;
        for (Object entry : nodes) {
            FocusTrees$Node node = (FocusTrees$Node) entry;
            Object condition = bypass.get(node.id);
            if (!country.completed.contains(node.id) && (ScenarioFocusHooks399s.bypass(civ, node)
                    || condition != null && Kr398g.test(civ, node.id, condition)))
                complete(civ, node.id, false);
        }
    }

    private static Map<?, ?> scriptTable(String name) {
        return ScenarioRules399s.map(Kr398g.data().get(name));
    }
}
