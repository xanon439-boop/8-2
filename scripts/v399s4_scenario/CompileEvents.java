package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class CompileEvents {
    private final Scenario_GameData scenario;
    private final List<Integer> owners;
    private final Map<String, Object> groups;
    private final Set<String> writable = new HashSet<>();

    private CompileEvents(Scenario_GameData scenario, List<Integer> owners, Map<String, Object> groups) {
        this.scenario = scenario;
        this.owners = owners;
        this.groups = groups;
    }

    public static void main(String[] args) throws Exception {
        Path source = Path.of(args[0]);
        Path target = Path.of(args[1]);
        String tag = source.getFileName().toString();
        Map<String, Object> document = fields(FocusTrees.parseConfig(Files.readString(
                source.resolve("events").resolve(tag + "_equivalent_events.json"))));
        Scenario_GameData scenario = read(source.resolve(tag), Scenario_GameData.class);
        Scenario_GameData_Province2 provinces = read(source.resolve(tag + "_PD"), Scenario_GameData_Province2.class);
        Path nativeFragment = Path.of("events", tag + "_E");
        Events_GameData events = read(source.resolve(nativeFragment), Events_GameData.class);

        CompileEvents compiler = new CompileEvents(scenario, provinces.lProvinceOwners,
                fields(document.get("provinceGroups")));
        CFG.eventsManager = new EventsManager();
        CFG.eventsManager.eventsGD = events;
        compiler.loadAttributes(source.resolve(tag + "_RESEARCH.json"));
        int initialSlots = scenario.lCivsTags.size();
        for (Object tagValue : rows(document.get("dormantCountries"))) {
            compiler.addDormantCountry((String) tagValue);
        }
        List<Event_GameData> generated = new ArrayList<>();
        Set<String> tags = new HashSet<>();
        for (Object row : rows(document.get("events"))) {
            Event_GameData event = compiler.event(fields(row));
            if (!tags.add(event.getEventTag())) {
                throw new IllegalArgumentException("重复事件标识 " + event.getEventTag());
            }
            generated.add(event);
        }
        Path index = Path.of("events", tag + "_equivalent_index.tsv");
        replaceGenerated(source.resolve(index), target.resolve(index), events, generated,
                args.length == 3 && args[2].equals("--keep-untracked"));
        events.lEvents.addAll(generated);
        events.iEventsSize = events.lEvents.size();
        if (scenario.lCivsTags.size() == initialSlots) {
            Files.copy(source.resolve(tag), target.resolve(tag));
        } else {
            write(target.resolve(tag), scenario);
        }
        write(target.resolve(nativeFragment), events);
        System.out.println("剧本事件 " + events.iEventsSize);
    }

    private void loadAttributes(Path file) throws Exception {
        for (EventData.Spec spec : EventData.SPECS) {
            if (spec.writable) writable.add(spec.key);
        }
        if (Files.exists(file)) {
            Map<String, Object> data = fields(FocusTrees.parseConfig(Files.readString(file)));
            Research.install(rows(data.getOrDefault("projects", List.of())));
            Research.specs();
            for (EventData.Spec spec : CampaignStats.extra.values()) {
                if (spec.writable && Research.key(spec.key)) writable.add(spec.key);
            }
        }
    }

    private static String digest(Event_GameData event) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(bytes)) {
            stream.writeObject(event);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray())) {
            hex.append(Character.forDigit((b >>> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        }
        return hex.toString();
    }

    // 清理上次生成且未被手工修改的事件。首次接管只允许内容完全一致的同名记录。
    private static void replaceGenerated(Path index, Path next, Events_GameData events,
                                         List<Event_GameData> generated, boolean keepUntracked) throws Exception {
        boolean tracked = Files.exists(index);
        Map<String, String> previous = new LinkedHashMap<>();
        if (tracked) {
            for (String line : Files.readAllLines(index)) {
                String[] row = line.split("\t", -1);
                if (row.length != 2 || row[0].isEmpty() || !row[1].matches("[0-9a-f]{64}")
                        || previous.put(row[0], row[1]) != null) {
                    throw new IllegalArgumentException("无效的等效事件清单 " + line);
                }
            }
        }
        Map<String, String> current = new LinkedHashMap<>();
        StringBuilder output = new StringBuilder();
        for (Event_GameData event : generated) {
            String key = event.getEventTag();
            if (key.isBlank() || key.matches("(?s).*[\\t\\r\\n].*")) {
                throw new IllegalArgumentException("事件标识不合法 " + key);
            }
            String hash = digest(event);
            current.put(key, hash);
            output.append(key).append('\t').append(hash).append('\n');
        }
        Set<String> replaced = new HashSet<>();
        for (Event_GameData event : events.lEvents) {
            String key = event.getEventTag();
            if (!previous.containsKey(key) && !current.containsKey(key)) {
                if (!tracked && !keepUntracked) {
                    throw new IllegalArgumentException("缺少生成清单，不能判断是否已改名或删除 " + key
                            + "。先使用未修改的源文件编译一次，确认未匹配项全为手工事件时可用 --keep-untracked");
                }
                continue;
            }
            String expected = (tracked ? previous : current).get(key);
            if (!digest(event).equals(expected) || !replaced.add(key)) {
                throw new IllegalArgumentException("同名手工事件或事件已编辑，请先解决冲突 " + key);
            }
        }
        events.lEvents.removeIf(event -> replaced.contains(event.getEventTag()));
        Files.createDirectories(next.getParent());
        Files.writeString(next, output);
    }

    @SuppressWarnings("unchecked")
    private void addDormantCountry(String tag) {
        int slot = scenario.lCivsTags.indexOf(tag);
        if (slot != -1) {
            if (scenario.lCivsCapitals.get(slot) != -1 || owners.contains(slot + 1)) {
                throw new IllegalArgumentException("剧本开局已启用割据政权 " + tag);
            }
            return;
        }
        scenario.lCivsTags.add(tag);
        scenario.lCivsCapitals.add(-1);
        scenario.lTechnologyByContinents.add(null);
        scenario.lTechnologyLevels.add(1.0f);
        scenario.lStartingMoney.add(0);
        scenario.lHappiness.add(75);
        scenario.initialCountrySetup.add(null);
        scenario.initialWarBases.add(50.0f);
    }

    private Event_GameData event(Map<String, Object> definition) {
        Event_GameData event = new Event_GameData();
        event.setEventTag((String) definition.get("id"));
        event.setEventName((String) definition.get("name"));
        int recipient = country(definition.get("country"));
        event.setCivID(recipient);
        event.getEvent_PopUp().sText = (String) definition.get("text");
        event.getEvent_PopUp().showPopUp = true;
        if (definition.containsKey("since")) {
            int encoded = integer(definition.get("since"));
            LocalDate date = LocalDate.of(encoded / 10000, encoded / 100 % 100, encoded % 100);
            event.setEventDate_Since(date.getDayOfMonth(), date.getMonthValue(), date.getYear());
        }

        Event_Trigger trigger = new Event_Trigger();
        trigger.triggerType = Event_Type.AND;
        for (Object row : rows(definition.getOrDefault("all", List.of()))) {
            Event_Conditions condition = condition(rows(row));
            condition.conditionType = Event_Type.AND;
            trigger.lConditions.add(condition);
        }
        for (Object row : rows(definition.getOrDefault("none", List.of()))) {
            Event_Conditions condition = condition(rows(row));
            condition.conditionType = Event_Type.NOT;
            trigger.lConditions.add(condition);
        }
        if (!trigger.lConditions.isEmpty()) event.lTriggers.add(trigger);

        for (Object row : rows(definition.get("choices"))) {
            Map<String, Object> choice = fields(row);
            Event_Decision decision = new Event_Decision();
            decision.sTitle = (String) choice.get("title");
            decision.iAIChance = integer(choice.get("ai"));
            if (decision.iAIChance < 0 || decision.iAIChance > 100) {
                throw new IllegalArgumentException("选项 AI 权重超出范围 " + event.getEventTag());
            }
            for (Object entry : rows(choice.get("effects"))) {
                decision.lOutcomes.add(outcome(rows(entry), recipient));
            }
            event.lDecisions.add(decision);
        }
        if (event.lDecisions.isEmpty()) throw new IllegalArgumentException("事件必须提供选项 " + event.getEventTag());
        return event;
    }

    private Event_Conditions condition(List<?> row) {
        int faction = country(row.get(1));
        switch ((String) row.get(0)) {
            case "decision": {
                Event_Conditions_DecisionTaken condition = new Event_Conditions_DecisionTaken();
                condition.setCivID(faction);
                condition.setText((String) row.get(2));
                return condition;
            }
            case "exists": {
                Event_Conditions_CivExist condition = new Event_Conditions_CivExist();
                condition.setCivID(faction);
                return condition;
            }
            case "war": {
                Event_Conditions_AtWar condition = new Event_Conditions_AtWar();
                condition.setCivID(faction);
                condition.setCivID2(country(row.get(2)));
                return condition;
            }
            case "anyWar": {
                Event_Conditions_IsAtWar condition = new Event_Conditions_IsAtWar();
                condition.setCivID(faction);
                return condition;
            }
            case "controls": {
                Event_Conditions_ControlsProvinces condition = new Event_Conditions_ControlsProvinces();
                condition.setCivID(faction);
                condition.setProvinces(provinces(row.get(2)));
                condition.setValue(100);
                return condition;
            }
            default:
                throw new IllegalArgumentException("未知事件条件 " + row);
        }
    }

    private Event_Outcome outcome(List<?> row, int recipient) {
        switch ((String) row.get(0)) {
            case "stat": {
                EventData.Outcome outcome = new EventData.Outcome();
                outcome.key = (String) row.get(1);
                if (!writable.contains(outcome.key)) {
                    throw new IllegalArgumentException("未知事件数值 " + row);
                }
                outcome.op = 1;
                outcome.value = ((Number) row.get(2)).doubleValue();
                outcome.country = row.size() == 4 ? country(row.get(3)) : recipient;
                return outcome;
            }
            case "transfer": {
                Event_Outcome_ChangeOwner outcome = new Event_Outcome_ChangeOwner();
                int source = country(row.get(1));
                List<Integer> provinces = provinces(row.get(3));
                for (int province : provinces) {
                    if (owners.get(province) != source) {
                        throw new IllegalArgumentException("转交省份的开局归属不符 " + province);
                    }
                }
                outcome.setCivID2(source);
                outcome.setCivID(country(row.get(2)));
                outcome.setProvinces(provinces);
                return outcome;
            }
            case "capital": {
                Event_Outcome_MoveCapital outcome = new Event_Outcome_MoveCapital();
                outcome.setCivID(country(row.get(1)));
                outcome.setValue(province(row.get(2)));
                return outcome;
            }
            case "army": {
                Event_Outcome_AddArmy outcome = new Event_Outcome_AddArmy();
                outcome.setCivID(country(row.get(1)));
                outcome.setValue(integer(row.get(2)));
                outcome.setProvinces(provinces(row.get(3)));
                return outcome;
            }
            case "war": {
                Event_Outcome_DeclareWar outcome = new Event_Outcome_DeclareWar();
                outcome.setCivID(country(row.get(1)));
                outcome.setCivID2(country(row.get(2)));
                outcome.warName = (String) row.get(3);
                return outcome;
            }
            default:
                throw new IllegalArgumentException("未知事件结果 " + row);
        }
    }

    private int country(Object value) {
        int index = scenario.lCivsTags.indexOf(value);
        if (index == -1) throw new IllegalArgumentException("剧本缺少国家 " + value);
        return index + 1;
    }

    private int province(Object value) {
        int id = integer(value);
        if (id < 0 || id >= owners.size()) throw new IllegalArgumentException("省号越界 " + id);
        return id;
    }

    private List<Integer> provinces(Object value) {
        Object source = value instanceof String ? groups.get(value) : value;
        List<Integer> result = new ArrayList<>();
        for (Object id : rows(source)) result.add(province(id));
        if (result.isEmpty() || new HashSet<>(result).size() != result.size()) {
            throw new IllegalArgumentException("省份列表为空或含重复省号 " + value);
        }
        return result;
    }

    private static int integer(Object value) {
        double number = ((Number) value).doubleValue();
        int result = (int) number;
        if (number != result) throw new IllegalArgumentException("需要整数 " + value);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> fields(Object value) {
        return (Map<String, Object>) value;
    }

    private static List<?> rows(Object value) {
        if (!(value instanceof List<?>)) throw new IllegalArgumentException("缺少有效列表 " + value);
        return (List<?>) value;
    }

    private static <T> T read(Path file, Class<T> type) throws Exception {
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(file))) {
            T value = type.cast(input.readObject());
            if (input.read() != -1) throw new IllegalArgumentException("文件含有多余字节 " + file);
            return value;
        }
    }

    private static void write(Path file, Object value) throws Exception {
        Files.createDirectories(file.getParent());
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(file))) {
            output.writeObject(value);
        }
    }
}
