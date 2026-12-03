package age.of.civilizations2.jakowski.lukasz;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Offline entry point. The scenario editor and the released DEX do not call this class.
final class EventArchiveImport {
    static List<?> revisions399f;
    static List<?> revisions399g;

    private EventArchiveImport() {}

    public static void main(String[] args) throws Exception {
        Path input = Paths.get(args[0]);
        Path output = Paths.get(args[1]);
        revisions399f = (List<?>) readJson(Paths.get(args[2]));
        revisions399g = (List<?>) readJson(Paths.get(args[3]));
        Map<String, Object> hooks = map(readJson(Paths.get(args[4])));
        Path authorRoot = args[5].isEmpty() ? null : Paths.get(args[5]);
        boolean includeRecovered = Boolean.parseBoolean(args[6]);

        Events_GameData data;
        try (ObjectInputStream stream = new ObjectInputStream(Files.newInputStream(input))) {
            data = (Events_GameData) stream.readObject();
            if (stream.read() != -1) throw new IllegalArgumentException("事件分片含多余数据");
        }
        int before = data.lEvents.size();
        if (authorRoot != null) {
            if (data.krContent398j != null && !data.krContent398j.trim().isEmpty()) {
                throw new IllegalArgumentException("选中剧本包含 KR 配置，请直接使用剧本自带的配置");
            }
            data.krContent398j = new String(Files.readAllBytes(authorRoot), StandardCharsets.UTF_8);
        }
        boolean hasRoot = data.krContent398j != null && !data.krContent398j.trim().isEmpty();
        if (!hasRoot && !includeRecovered) throw new IllegalArgumentException("选中剧本缺少作者 KR 事件根");
        if (hasRoot) {
            Map<String, Object> content = map(FocusTrees.parseConfig(data.krContent398j));
            table(content, "events");
            table(content, "spec");
            data.krContent398j = RuleBook399f.encode(content);
            Record399e.migrate(data, data.krContent398j);
            Results399f.upgrade(data);
            Upgrade399g.apply(data);
        }
        if (includeRecovered) addCompleteRecords(data, hasRoot);
        Map<String, Object> content = map(FocusTrees.parseConfig(data.krContent398j));
        for (String key : new String[] {"missionCompletion399g", "leaderPartyBindings399h"}) {
            if (!content.containsKey(key) && hooks.containsKey(key)) content.put(key, hooks.get(key));
        }
        data.krContent398j = RuleBook399f.encode(content);

        data.iEventsSize = data.lEvents.size();
        try (ObjectOutputStream stream = new ObjectOutputStream(Files.newOutputStream(output))) {
            stream.writeObject(data);
        }
        System.out.println("事件记录 " + before + " → " + data.iEventsSize);
    }

    private static void addCompleteRecords(Events_GameData data, boolean hasRoot) {
        Map<String, Object> content = hasRoot
                ? map(FocusTrees.parseConfig(data.krContent398j)) : new LinkedHashMap<>();
        if (!hasRoot) {
            content.put("nativeRecords399e", true);
            content.put("nativeResults399f", true);
            content.put("nativeGuards399g", true);
        }
        Map<String, Object> events = table(content, "events");
        Map<String, Object> specs = table(content, "spec");
        Map<String, Object> recoveredSpecs = new LinkedHashMap<>(map(revisions399f.get(1)));
        recoveredSpecs.putAll(map(revisions399g.get(1)));
        Map<String, Object> recovered = map(map(revisions399g.get(2)).get("addedEvents399g"));
        for (Map.Entry<String, Object> entry : recovered.entrySet()) {
            String id = entry.getKey();
            String tag = "krdef:" + id;
            if (events.containsKey(id) || data.lEvents.stream().anyMatch(event -> tag.equals(event.getEventTag()))) {
                continue;
            }
            List<?> definition = (List<?>) entry.getValue();
            collectSpecs(definition, specs, recoveredSpecs);
            events.put(id, definition);
            Event_GameData event = Record399e.make(id, definition);
            List<?> after = (List<?>) definition.get(5);
            for (Event_Decision decision : event.lDecisions) {
                int size = decision.lOutcomes.size();
                decision.lOutcomes.subList(size - after.size(), size).clear();
            }
            addActionBlock(event, id, (List<?>) definition.get(3), -2, "kr:immediate399f", "事件发生时");
            addActionBlock(event, id, after, -1, "kr:after399f", "选项结算后");
            data.lEvents.add(event);
        }
        data.krContent398j = RuleBook399f.encode(content);
    }

    private static void addActionBlock(Event_GameData event, String id, List<?> actions, int index,
                                       String key, String title) {
        if (actions.isEmpty()) return;
        Event_Decision decision = new Event_Decision();
        decision.sTitle = title;
        decision.iAIChance = 0;
        Record399e.setChoice(decision, key);
        Record399e.actions(decision, id, index, actions);
        event.lDecisions.add(decision);
    }

    private static void collectSpecs(Object value, Map<String, Object> specs, Map<String, Object> recovered) {
        if (value instanceof String) {
            String key = (String) value;
            if (key.startsWith("krx.") && recovered.containsKey(key) && !specs.containsKey(key)) {
                Object spec = recovered.get(key);
                specs.put(key, spec);
                collectSpecs(spec, specs, recovered);
            }
        } else if (value instanceof List<?>) {
            for (Object entry : (List<?>) value) collectSpecs(entry, specs, recovered);
        } else if (value instanceof Map<?, ?>) {
            for (Object entry : ((Map<?, ?>) value).values()) collectSpecs(entry, specs, recovered);
        }
    }

    private static Object readJson(Path path) throws Exception {
        return FocusTrees.parseConfig(new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
    }

    private static Map<String, Object> table(Map<String, Object> root, String key) {
        return map(root.computeIfAbsent(key, ignored -> new LinkedHashMap<>()));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }
}
