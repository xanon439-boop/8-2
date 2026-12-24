package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ScenarioFlowRules399s {
    private ScenarioFlowRules399s() {}

    static int due(int civ, String key) {
        String deadline = "deadline399g_" + key;
        if (Kr398g.get(civ, "hasVar", deadline) > 0)
            return (int) Kr398g.get(civ, "var", deadline);
        Map<?, ?> rule = missionRule(civ, key);
        Object offset = rule.get("openingDays");
        return offset instanceof Number ? ScenarioRules399s.calendarOrigin() + ((Number) offset).intValue() : 0;
    }

    static boolean timed(String key) {
        return ScenarioRules399s.table("missions").containsKey(key);
    }

    private static Map<?, ?> missionRule(int civ, String key) {
        Map<?, ?> rule = ScenarioRules399s.map(ScenarioRules399s.table("missions").get(key));
        Object owner = rule.get("country");
        return owner == null || owner.equals(Kr398g.tag(civ)) ? rule : java.util.Collections.emptyMap();
    }

    static void mission(int civ, String key, String action, int days, String source) {
        Map<?, ?> rule = missionRule(civ, key);
        int old = due(civ, key);
        int deadline = 0;
        if ("activate_mission".equals(action)) {
            int duration = days > 0 ? days : ScenarioRules399s.integer(rule.get("durationDays"), 0);
            if (duration > 0) deadline = Kr398g.today() + duration;
        } else if ("shift".equals(action) && old > 0) {
            deadline = old + days;
        }
        Flow399g.writeVar(civ, "deadline399g_" + key, deadline, source);
        if (rule.isEmpty()) return;
        Object activeProject = rule.get("activeProject");
        Kr398g$State state = Kr398g.state(civ);
        if (deadline > 0) {
            if (activeProject instanceof String) state.projects.add((String) activeProject);
        } else {
            state.projects.remove(activeProject);
            List<?> removed = ScenarioRules399s.list(rule.get("removeProjects"));
            state.projects.removeAll(removed);
            java.util.Iterator<?> jobs = state.jobs.iterator();
            while (jobs.hasNext()) {
                Kr398g$Job job = (Kr398g$Job) jobs.next();
                if (job != null && job.event.startsWith("project:")
                        && removed.contains(job.event.substring("project:".length()))) jobs.remove();
            }
        }
    }

    static void tick(int civ) {
        applyOwned(civ, "ownershipActions");
        for (Object name : ScenarioRules399s.table("missions").keySet()) {
            String key = (String) name;
            Map<?, ?> rule = missionRule(civ, key);
            if (rule.isEmpty()) continue;
            int deadline = due(civ, key);
            if (deadline <= 0) continue;
            Object cancel = rule.get("cancelWhen");
            Object oldCancel = rule.get("cancelWhenScriptKey");
            if (cancel == null && oldCancel instanceof String) cancel = Kr398g.data().get(oldCancel);
            if (cancel != null && Kr398g.test(civ, key, cancel)) {
                mission(civ, key, "remove_mission", 0, key);
                Kr398g.run(civ, ScenarioRules399s.list(rule.get("onCancel")), key);
                continue;
            }
            if (Kr398g.today() < deadline) continue;
            try {
                completeNative(civ, key, rule.get("onDueNative"));
            } catch (RuntimeException failure) {
                TurnRecovery.remember("任务 " + key + " 的到期事件待处理 · " + failure.getMessage());
                continue;
            }
            int repeats = ScenarioRules399s.integer(rule.get("renewDays"), 0);
            mission(civ, key, repeats > 0 ? "activate_mission" : "remove_mission", repeats, key);
            Kr398g.run(civ, ScenarioRules399s.list(rule.get("onDue")), key);
            if (Boolean.TRUE.equals(rule.get("completionEvent"))) Flow399g.completeMission(civ, key, Kr398g.today());
        }
    }

    private static void completeNative(int civ, String key, Object options) {
        if (options == null) return;
        if (!(options instanceof List<?>)) throw new IllegalArgumentException("onDueNative 必须是事件条件列表");
        for (Object option : (List<?>) options) {
            List<?> row = ScenarioRules399s.list(option);
            if (row.size() != 2 || !(row.get(0) instanceof List<?>))
                throw new IllegalArgumentException("onDueNative 必须包含条件与原生事件动作");
            List<?> action = ScenarioRules399s.list(row.get(1));
            if (action.size() != 2 || !"nativeEvent".equals(action.get(0)) || !(action.get(1) instanceof String))
                throw new IllegalArgumentException("onDueNative 必须指定剧本事件 ID");
            if (!Kr398g.test(civ, key, row.get(0))) continue;
            ScenarioNativeMission399s.restore(civ, (String) action.get(1));
            Checks398n.apply(civ, action, key);
            return;
        }
    }

    static boolean namedAction(int civ, List<?> action, String source) {
        Object key = action.get(0);
        if (!ScenarioRules399s.table("namedOwnershipActions").containsKey(key)) return false;
        applyOwned(civ, (String) key, "namedOwnershipActions");
        return true;
    }

    private static void applyOwned(int civ, String field) {
        for (Object name : ScenarioRules399s.table(field).keySet()) applyOwned(civ, (String) name, field);
    }

    private static void applyOwned(int civ, String key, String field) {
        Map<?, ?> rule = ScenarioRules399s.map(ScenarioRules399s.table(field).get(key));
        Object owner = rule.get("country");
        if (owner != null && !owner.equals(Kr398g.tag(civ))) return;
        Object set = rule.get("setVariable");
        if (set instanceof String) Flow399g.writeVar(civ, (String) set, 1, key);
        Object required = rule.get("whenVariable");
        if (required instanceof String && Kr398g.get(civ, "var", (String) required) <= 0) return;
        Object region = rule.get("region");
        Object flag = rule.get("ownedVariable");
        if (region instanceof String && flag instanceof String && Flow399g.checkOwner((String) region, civ)
                && Kr398g.get(civ, "var", (String) flag) == 0)
            Flow399g.writeVar(civ, (String) flag, 1, key);
    }

    static int stateGuard(String region, int root, int subject, int previous, String source, List<?> expression) {
        if (expression.size() < 2 || !(expression.get(1) instanceof String)) return -2;
        Object operation = expression.get(0);
        String key = (String) expression.get(1);
        if ("rights399g".equals(operation)) {
            int owner = ScenarioRules399s.foreign(key);
            if (owner <= 0 || !ScenarioRules399s.list(ScenarioRules399s.table("stateRights").get(region)).contains(key))
                return 0;
            return Kr398g.get(owner, "var", "lostRights399g_" + region) == 0 ? 1 : 0;
        }
        if ("stateFlag399g".equals(operation)) {
            Map<?, ?> rules = ScenarioRules399s.map(ScenarioRules399s.table("stateFlags").get(region));
            Map<?, ?> rule = ScenarioRules399s.map(rules.get(key));
            Object country = rule.get("country");
            Object variable = rule.get("variable");
            if (!(country instanceof String) || !(variable instanceof String)) return 0;
            int owner = ScenarioRules399s.foreign((String) country);
            return owner > 0 && Kr398g.get(owner, "var", (String) variable) > 0 ? 1 : 0;
        }
        return -2;
    }

    static void anger(int civ, String key, double delta, boolean alternate, String source) {
        Map<?, ?> rule = ScenarioRules399s.map(ScenarioRules399s.table("boundedVariables").get(key));
        Object variable = rule.get("variable");
        if (!(variable instanceof String)) return;
        String id = (String) variable;
        double before = Kr398g.get(civ, "var", id);
        if (delta == 0 || (delta < 0 && before <= 0)) return;
        double min = ScenarioRules399s.integer(rule.get("min"), 0);
        double max = ScenarioRules399s.integer(rule.get("max"), Integer.MAX_VALUE);
        double applied = Math.max(min, Math.min(max, before + delta)) - before;
        if (applied == 0) return;
        Flow399g.incr(civ, id, applied, source);
        String mode = alternate && rule.containsKey("alternate") ? "alternate" : "effects";
        Map<?, ?> effects = ScenarioRules399s.map(rule.get(mode));
        for (Map.Entry<?, ?> effect : effects.entrySet()) {
            if (effect.getKey() instanceof String && effect.getValue() instanceof Number)
                Flow399g.incr(civ, (String) effect.getKey(), ((Number) effect.getValue()).doubleValue() * applied, source);
        }
    }

    static void missionPenalty(int civ, List<?> action, String source) {
        if (action.size() != 4)
            throw new IllegalArgumentException("missionPenalty 必须指定计数变量、数值及政党表");
        String counter = (String) action.get(1);
        String stat = (String) action.get(2);
        String partyTable = (String) action.get(3);
        double delta = -Math.max(0, Kr398g.get(civ, "var", counter));
        Flow399g.original(civ, java.util.Arrays.asList("stat", stat, "add", delta), source);
        for (Object party : ScenarioRules399s.map(Kr398g.data().get(partyTable)).keySet()) {
            if (!Kr398g.test(civ, source, java.util.Arrays.asList("ideology", party))) continue;
            Flow399g.original(civ, java.util.Arrays.asList("party", party, delta), source);
            break;
        }
    }

    static void legacyTimers(HashMap<String, Double> values) {
        if (values == null) return;
        List<?> keys = ScenarioRules399s.list(ScenarioRules399s.table("legacy").get("timerKeys"));
        for (Map.Entry<String, Double> entry : values.entrySet()) {
            String key = entry.getKey();
            Double saved = entry.getValue();
            if (key != null && (key.startsWith("expires/") || keys.contains(key)) && saved != null && saved > 0)
                entry.setValue((double) EventClock399s.legacy(saved.intValue()));
        }
    }
}
