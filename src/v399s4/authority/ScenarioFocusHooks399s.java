package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class ScenarioFocusHooks399s {
    private static final Map<FocusTrees$Node, NodeRules> nodes = new WeakHashMap<>();
    private static final String PENDING = "pendingFocusHook/";

    private ScenarioFocusHooks399s() {}

    private static final class NodeRules {
        final List<?> start;
        final List<?> complete;
        final List<?> ai;
        final Object completionGate;
        final Object bypassWhen;
        final double aiWeight;

        NodeRules(Map<?, ?> entry) {
            start = sequence(entry, "onStart");
            complete = sequence(entry, "onComplete");
            ai = sequence(entry, "onAI");
            completionGate = expression(entry, "completionGate");
            bypassWhen = expression(entry, "bypassWhen");
            Object value = entry.get("aiWeight");
            if (value != null && (!(value instanceof Number)
                    || (Double.isNaN(((Number) value).doubleValue())
                    || Double.isInfinite(((Number) value).doubleValue()))))
                throw new IllegalArgumentException("aiWeight 必须为有限数字");
            aiWeight = value == null ? 0 : ((Number) value).doubleValue();
        }
    }

    private static Object expression(Map<?, ?> entry, String key) {
        Object value = entry.get(key);
        if (value != null && !(value instanceof List))
            throw new IllegalArgumentException(key + " 必须为表达式数组");
        return value;
    }

    private static List<?> sequence(Map<?, ?> entry, String key) {
        Object value = entry.get(key);
        if (value != null && !(value instanceof List))
            throw new IllegalArgumentException(key + " 必须为动作数组");
        List<?> actions = ScenarioRules399s.list(value);
        for (Object valueOfAction : actions) {
            List<?> action = ScenarioRules399s.list(valueOfAction);
            if (action.isEmpty() || !(action.get(0) instanceof String))
                throw new IllegalArgumentException(key + " 中缺少动作类型");
        }
        return actions;
    }

    static synchronized void read(FocusTrees$Node node, Map<?, ?> entry) {
        if (entry.containsKey("onStart") || entry.containsKey("onComplete") || entry.containsKey("onAI")
                || entry.containsKey("completionGate") || entry.containsKey("aiWeight")
                || entry.containsKey("bypassWhen"))
            nodes.put(node, new NodeRules(entry));
    }

    static synchronized void inherit(FocusTrees$Node target, FocusTrees$Node source) {
        NodeRules value = nodes.get(source);
        if (value != null) nodes.put(target, value);
    }

    private static synchronized NodeRules rules(FocusTrees$Node node) {
        return nodes.get(node);
    }

    static void started(int civ, FocusTrees$Node node) {
        NodeRules rule = rules(node);
        if (rule != null) {
            runOnce(civ, node.id, "start", rule.start);
            if (CountryControl.player(civ) < 0) runOnce(civ, node.id, "ai", rule.ai);
        }
        Map<?, ?> legacy = ScenarioRules399s.map(Kr398g.data().get("start"));
        List<?> actions = ScenarioRules399s.list(legacy.get(node.id));
        if (!actions.isEmpty() && Kr398g.state(civ).started.add(node.id))
            Kr398g.run(civ, actions, node.id);
    }

    static boolean bypass(int civ, FocusTrees$Node node) {
        NodeRules rule = rules(node);
        return rule != null && rule.bypassWhen != null
                && KrFocus391.eval(civ, node.id, rule.bypassWhen, 0);
    }

    static boolean allowCompletion(int civ, FocusTrees$Node node) {
        NodeRules rule = rules(node);
        return rule == null || rule.completionGate == null
                || KrFocus391.eval(civ, node.id, rule.completionGate, 0);
    }

    static void completed(int civ, FocusTrees$Node node) {
        NodeRules rule = rules(node);
        if (rule != null) runOnce(civ, node.id, "complete", rule.complete);
    }

    private static void runOnce(int civ, String id, String phase, List<?> actions) {
        if (actions.isEmpty()) return;
        Kr398g$State state = Kr398g.state(civ);
        String pending = PENDING + phase + "/" + id;
        state.values.put(pending, 1d);
        for (int index = 0; index < actions.size(); index++) {
            String receipt = "hook/" + phase + "/" + id.length() + "/" + id + "/" + index;
            if (!state.started.add(receipt)) continue;
            try {
                Checks398n.apply(civ, (List<?>) actions.get(index), id);
            } catch (RuntimeException failure) {
                state.started.remove(receipt);
                TurnRecovery.remember("国策 " + id + " " + phase + " 动作待重试 " + failure.getMessage());
                return;
            }
        }
        state.values.remove(pending);
    }

    static void retry(int civ, Kr398g$State state, List<?> tree) {
        for (Object item : new ArrayList<>(state.values.keySet())) {
            String key = (String) item;
            if (key == null || !key.startsWith(PENDING)) continue;
            int split = key.indexOf('/', PENDING.length());
            if (split < 0) continue;
            String phase = key.substring(PENDING.length(), split);
            String id = key.substring(split + 1);
            FocusTrees$Node node = tree == null ? null : FocusTrees.findNode(tree, id);
            if (node == null) node = FocusClock391.notice(civ, tree, id);
            NodeRules rule = rules(node);
            if (rule == null) {
                state.values.remove(key);
                continue;
            }
            List<?> actions = "start".equals(phase) ? rule.start : "ai".equals(phase) ? rule.ai : rule.complete;
            if (actions.isEmpty()) state.values.remove(key);
            else runOnce(civ, id, phase, actions);
        }
    }

    static double aiScore(double score, FocusTrees$Node node) {
        NodeRules rule = rules(node);
        return rule != null ? score + rule.aiWeight : score;
    }

    static FocusTrees$Node tie(int civ, FocusTrees$Node candidate, FocusTrees$Node previous) {
        if (previous == null) return candidate;
        long seed = ScenarioRules399s.aiSeed();
        String tag = CFG.game.getCiv(civ).getCivTag();
        long context = mix(seed, tag) ^ Game_Calendar.TURN_ID;
        long left = mix(context, candidate.id);
        long right = mix(context, previous.id);
        if (left == right) return candidate.id.compareTo(previous.id) < 0 ? candidate : previous;
        return left < right ? candidate : previous;
    }

    private static long mix(long seed, String value) {
        long hash = 0xcbf29ce484222325L ^ seed;
        for (int index = 0; index < value.length(); index++) {
            hash ^= value.charAt(index);
            hash *= 0x100000001b3L;
        }
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        return hash ^ (hash >>> 33);
    }

    static int gate(int civ, String node, Object expression, int depth) {
        if (depth > 32) return 0;
        List<?> parts = ScenarioRules399s.list(expression);
        if (parts.size() < 2 || !(parts.get(1) instanceof String)) return -1;
        String value = (String) parts.get(1);
        Object operation = parts.get(0);
        if ("decision".equals(operation) || "eventTaken".equals(operation)) {
            int target = parts.size() == 2 ? civ : parts.size() == 3 && parts.get(2) instanceof String
                    ? ScenarioRules399s.foreign((String) parts.get(2)) : -1;
            boolean taken = "decision".equals(operation) ? decision(target, value) : eventTaken(target, value);
            return taken ? 1 : 0;
        }
        if ("flag".equals(operation)) return Kr398g.get(civ, "flag", value) > 0 ? 1 : 0;
        return -1;
    }

    private static boolean decision(int civ, String value) {
        return CFG.game != null && FrontlineRules.valid(civ)
                && CFG.game.getCiv(civ).getEvent_TookDecision(value);
    }

    private static Event_GameData event(String value) {
        EventsManager events = CFG.eventsManager;
        if (events == null) return null;
        for (int i = 0; i < events.getEventsSize(); i++) {
            Event_GameData event = events.getEvent(i);
            if (event != null && value.equals(event.getEventTag())) return event;
        }
        return null;
    }

    private static boolean eventTaken(int civ, String value) {
        Event_GameData event = event(value);
        if (event == null || event.getCivID() != civ || event.lDecisions == null) return false;
        for (int i = 0; i < event.lDecisions.size(); i++) {
            if (decision(civ, value + "_" + i)) return true;
        }
        return false;
    }

    static boolean action(int civ, List<?> action, String source) {
        Object operation = action.get(0);
        if ("ideology".equals(operation)) {
            if (action.size() != 2 || !(action.get(1) instanceof String))
                throw new IllegalArgumentException("ideology 必须指定意识形态");
            ScenarioRules399s.setIdeology(civ, (String) action.get(1));
            return true;
        }
        if ("missionPenalty".equals(operation)) {
            ScenarioFlowRules399s.missionPenalty(civ, action, source);
            return true;
        }
        if (!"nativeEvent".equals(operation)) return false;
        if (action.size() != 2 || !(action.get(1) instanceof String))
            throw new IllegalArgumentException("nativeEvent 必须指定剧本事件 ID");
        String value = (String) action.get(1);
        Event_GameData event = event(value);
        if (event == null) throw new IllegalArgumentException("剧本事件不存在 " + value);
        if (!event.getRepeatable() && event.getWasFired()) return true;
        Civilization recipient = CFG.game.getCiv(event.getCivID());
        for (int i = 0; i < recipient.getEventsToRunSize(); i++) {
            if (event == CFG.eventsManager.getEvent(recipient.getEventsToRun(i))) {
                if (!event.getRepeatable()) event.setWasFired(true);
                return true;
            }
        }
        CFG.eventsManager.runEvent_Tag(value);
        return true;
    }
}
