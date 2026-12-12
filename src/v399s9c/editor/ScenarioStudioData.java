package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.InputStream;
import java.io.ObjectStreamClass;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class ScenarioStudioData {
    private static final String PACKAGE = "age.of.civilizations2.jakowski.lukasz.";
    private static final long BINARY_LIMIT = 64L * 1024 * 1024;
    private static final Set<String> JAVA_TYPES = new HashSet<>(Arrays.asList(
            "java.lang.Boolean", "java.lang.Byte", "java.lang.Character", "java.lang.Double",
            "java.lang.Enum", "java.lang.Float", "java.lang.Integer", "java.lang.Long", "java.lang.Number",
            "java.lang.Object", "java.lang.Short", "java.lang.String",
            "java.util.ArrayList", "java.util.Arrays$ArrayList", "java.util.Collections$EmptyList",
            "java.util.Collections$EmptyMap", "java.util.Collections$EmptySet", "java.util.Collections$SingletonList",
            "java.util.Collections$SingletonMap", "java.util.Collections$SingletonSet", "java.util.HashMap",
            "java.util.HashSet", "java.util.LinkedHashMap", "java.util.LinkedHashSet", "java.util.LinkedList",
            "java.util.TreeMap", "java.util.TreeSet", "java.util.concurrent.CopyOnWriteArrayList"));
    private static final Set<String> GAME_TYPES = new HashSet<>(Arrays.asList(
            "Civilization_GameData3", "Civilization_ServiceRibbon_GameData", "Color_GameData",
            "Events_GameData", "Flow399g", "HolyRomanEmpire_GameData",
            "Leader_GameData", "LeaderOfCiv_GameData", "PartyHistory", "ProvinceBuff_GameData",
            "ProvinceBuffs_GameData", "Province_Core", "Province_CoreType", "Save_Scenarios_Zetvl",
            "Scenario_GameData", "Scenario_WastelandProvinces_GameData"));
    private static final List<String> GAME_GROUPS = Arrays.asList(
            "CampaignTrade$", "DivisionModel$", "EventData$", "Event_", "Flow399g$", "FuelLogistics$",
            "IndustrialPlan291$", "IndustryRules$", "Kr398g$", "Music358$", "NavalRules$", "PartyGovernment$",
            "PartyHistory$", "PartyPolitics$", "Province_Cores_", "Research$", "ResourceDeposits$",
            "ScenarioSetup$", "Scenario_GameData_", "SeaAreas$");

    private ScenarioStudioData() {}

    static final class Validation {
        final int events;
        final int civs;
        final Scenario_GameData stampedMain;

        Validation(int events, int civs, Scenario_GameData stampedMain) {
            this.events = events;
            this.civs = civs;
            this.stampedMain = stampedMain;
        }
    }

    static Validation validate(File stage, String tag, Map<String, ScenarioStudioImport.Part> parts,
                               com.badlogic.gdx.utils.JsonValue slots, boolean fresh, boolean stampLayout) throws IOException {
        Scenario_GameData original = load(stage, tag, parts, Scenario_GameData.class, false);
        List<?> originalOwners = load(stage, tag + "_PD", parts, Scenario_GameData_Province2.class, false)
                .getProvinceOwners();
        if (originalOwners == null || originalOwners.isEmpty()) throw invalid("来源省份表为空");
        int provinces = originalOwners.size();
        int oldCivs = original.getCivSize();
        validateOwners(originalOwners, provinces, oldCivs);
        validateLayout(original.depositsMapKey, provinces);

        boolean editedMain = parts.containsKey(tag);
        if (slots != null && (!editedMain || !parts.containsKey(tag + "_PD"))) {
            throw invalid("国家槽映射须同时提交主档和省份归属表");
        }
        Scenario_GameData next = editedMain ? load(stage, tag, parts, Scenario_GameData.class, true) : original;
        if (stampLayout) {
            String authored = layout(next.depositsMapKey);
            String selected = layout(original.depositsMapKey);
            if (selected == null || !selected.contains(":shape-")) {
                throw invalid("旧模板必须由游戏确认实际版图布局");
            }
            if (authored != null && !authored.equals(selected)) {
                throw invalid("制作台绑定的版图布局与当前游戏版图不符");
            }
            next.depositsMapKey = original.depositsMapKey;
        }
        int civs = next.getCivSize();
        if (fresh && civs == 0) throw invalid("空白剧本发布前须至少建立一个国家");
        int stablePrefix = countrySlots(original, next, slots);
        if (editedMain) validateMain(original, next, provinces, civs);

        List<?> owners = parts.containsKey(tag + "_PD")
                ? load(stage, tag + "_PD", parts, Scenario_GameData_Province2.class, true).getProvinceOwners()
                : originalOwners;
        if (owners != originalOwners) validateOwners(owners, provinces, civs);
        if (editedMain || owners != originalOwners || parts.containsKey(tag + "_W")) {
            validateCapitals(stage, tag, parts, original, next, originalOwners, owners, slots, fresh);
        }
        boolean moved = stablePrefix < oldCivs;
        String cores = tag + "_C";
        String armies = tag + "_A";
        String events = "events/" + tag + "_E";
        String metadata = tag + "_INFO.json";
        File oldCores = ScenarioStudioImport.child(stage, cores);
        if (verify(stage, cores, parts, moved)) {
            validateCores(load(stage, cores, parts, Province_Cores_GameData.class, true), oldCores,
                    provinces, slotLimit(cores, parts, civs, stablePrefix), parts.containsKey(cores) ? slots : null);
        }
        if (verify(stage, armies, parts, moved)) {
            validateArmies(load(stage, armies, parts, Scenario_GameData_Armies.class, true), provinces,
                    slotLimit(armies, parts, civs, stablePrefix));
        }
        ScenarioStudioNative.validate(stage, tag, parts, provinces, civs, moved, stablePrefix);
        boolean editedInfo = parts.containsKey(metadata);
        if (editedInfo) ScenarioStudioNative.validateMetadata(parts.get(metadata).file);
        int eventCount = -1;
        if (verify(stage, events, parts, moved)) {
            Events_GameData definition = load(stage, events, parts, Events_GameData.class, true);
            if (parts.containsKey(events) || moved) {
                validateEvents(definition, slotLimit(events, parts, civs, stablePrefix), provinces);
                if (moved && definition.krContent398j != null && !definition.krContent398j.isEmpty()
                        && slots != null && !ScenarioStudioNative.onlyTail(slots, stablePrefix)) {
                    throw invalid("事件脚本含有原生无法核对的国家引用，不能重排国家槽");
                }
            }
            if (parts.containsKey(events)) eventCount = definition.lEvents.size();
        }
        int previousOwned = countriesWithProvinces(originalOwners);
        int currentOwned = owners == originalOwners ? previousOwned : countriesWithProvinces(owners);
        int shownCountries = previousOwned != currentOwned ? currentOwned : -1;
        if (editedInfo && (eventCount < 0 || shownCountries < 0)) {
            File previous = ScenarioStudioImport.child(stage, metadata);
            CFG.Data_Scenario_Info info = ScenarioIndex399s.readInfoFile(previous.getPath(), new FileHandle(previous));
            if (eventCount < 0) eventCount = info.iEventSize;
            if (shownCountries < 0) shownCountries = info.Civs;
        }
        return new Validation(eventCount, shownCountries, stampLayout ? next : null);
    }

    private static int countriesWithProvinces(List<?> owners) {
        Set<?> known = new HashSet<>(owners);
        return known.size() - (known.contains(0) ? 1 : 0);
    }

    static <T> T load(File stage, String name, Map<String, ScenarioStudioImport.Part> parts, Class<T> type,
                      boolean edited) throws IOException {
        ScenarioStudioImport.Part part = edited ? parts.get(name) : null;
        return decode(part == null ? ScenarioStudioImport.child(stage, name) : part.file, type);
    }

    static boolean verify(File stage, String name, Map<String, ScenarioStudioImport.Part> parts, boolean inherited)
            throws IOException {
        return parts.containsKey(name) || inherited && ScenarioStudioImport.child(stage, name).isFile();
    }

    static int slotLimit(String name, Map<String, ScenarioStudioImport.Part> parts, int civs, int stablePrefix) {
        return parts.containsKey(name) ? civs : stablePrefix;
    }

    private static int countrySlots(Scenario_GameData original, Scenario_GameData next,
                                    com.badlogic.gdx.utils.JsonValue mapping) throws IOException {
        int oldSize = original.getCivSize();
        int newSize = next.getCivSize();
        if (mapping == null && oldSize != newSize) throw invalid("工作台主档的国家槽数量与原剧本不同");
        if (mapping != null && (!mapping.isArray() || mapping.size != oldSize)) {
            throw invalid("国家槽映射与原剧本不一致");
        }
        Set<String> tags = new HashSet<>();
        Set<String> changes = new HashSet<>();
        int prefix = oldSize;
        int nextId = 1;
        for (int index = 0; index < oldSize; index++) {
            String oldTag = original.getCivTag(index);
            if (oldTag == null || oldTag.isEmpty()) throw invalid("来源主档缺少国家槽 " + (index + 1));
            com.badlogic.gdx.utils.JsonValue item = mapping == null ? null : mapping.get(index);
            long newId = item == null ? index + 1 : item.isLong() ? item.asLong() : -1;
            if (newId == 0) {
                prefix = Math.min(prefix, index);
                continue;
            }
            if (newId != nextId || newId > newSize) throw invalid("国家槽映射必须保留原顺序且连续");
            String tag = next.getCivTag(nextId - 1);
            if (!oldTag.equals(tag)) {
                if (tag == null || !ScenarioStudioNative.sameCountry(oldTag, tag)) {
                    throw invalid("工作台主档的国家槽顺序与原剧本不同，编号 " + (index + 1));
                }
                changes.add(tag);
            }
            if (!tags.add(tag) && changes.contains(tag)) throw invalid("政府变更产生重复的国家标签 " + tag);
            nextId++;
        }
        for (int id = nextId; id <= newSize; id++) {
            String tag = next.getCivTag(id - 1);
            String canonical = ScenarioStudioNative.canonicalCountry(tag);
            if (canonical == null || !tags.add(tag)) {
                throw invalid("新增的国家标签不存在或重复 " + tag);
            }
            if (!canonical.equals(tag)) throw invalid("请使用游戏中的国家标签 " + canonical);
        }
        return prefix;
    }

    private static void validateMain(Scenario_GameData original, Scenario_GameData next, int provinces, int civs)
            throws IOException {
        if (!Objects.equals(layout(original.depositsMapKey), layout(next.depositsMapKey))) {
            throw invalid("工作台主档的地图布局与原剧本不同");
        }
        ScenarioStudioNative.validateOpening(next, provinces, civs);
        for (int index = 0; index < civs; index++) {
            int capital = next.getCivCapital(index);
            if (capital < -1 || capital >= provinces) throw invalid("主档的首都省份无效，国家槽 " + (index + 1));
        }
        for (Map<?, ?> values : Arrays.<Map<?, ?>>asList(next.resourceDeposits, next.resourceEdits148,
                next.supplyHubs, next.fuelTanks234, next.fuelGeometry235, next.music358)) {
            if (values != null) {
                for (Object key : values.keySet()) {
                    if (!(key instanceof Integer) || (Integer) key < 0 || (Integer) key >= provinces) {
                        throw invalid("主档的省份扩展引用无效 " + key);
                    }
                }
            }
        }
    }

    private static void validateCapitals(File stage, String tag, Map<String, ScenarioStudioImport.Part> parts,
                                         Scenario_GameData original, Scenario_GameData next, List<?> originalOwners,
                                         List<?> owners, com.badlogic.gdx.utils.JsonValue slots, boolean fresh) throws IOException {
        int[] previous = new int[next.getCivSize()];
        Arrays.fill(previous, -1);
        for (int index = 0; index < original.getCivSize(); index++) {
            int id = slots == null ? index + 1 : slots.get(index).asInt();
            if (id > 0) previous[id - 1] = original.getCivCapital(index);
        }
        String name = tag + "_W";
        Set<Integer> wasteland = java.util.Collections.emptySet();
        Set<Integer> oldWaste = java.util.Collections.emptySet();
        if (verify(stage, name, parts, true)) {
            wasteland = new HashSet<>(load(stage, name, parts,
                    Scenario_WastelandProvinces_GameData.class, true).lWastelandProvincesIDs);
            oldWaste = wasteland;
            if (parts.containsKey(name)) {
                oldWaste = ScenarioStudioImport.child(stage, name).isFile()
                        ? new HashSet<>(load(stage, name, parts,
                            Scenario_WastelandProvinces_GameData.class, false).lWastelandProvincesIDs)
                        : java.util.Collections.<Integer>emptySet();
            }
        }
        Game game = CFG.game;
        for (int index = 0; index < previous.length; index++) {
            int capital = next.getCivCapital(index);
            if (capital == -1) continue;
            if (capital < 0 || capital >= owners.size()) {
                throw invalid("首都省份越界 #" + capital + "，国家槽 " + (index + 1));
            }
            // 只豁免完全未动的历史记录，归属或荒地单独变更也要复核。
            if (!fresh && slots == null && capital == previous[index]
                    && owners.get(capital).equals(originalOwners.get(capital))
                    && wasteland.contains(capital) == oldWaste.contains(capital)) continue;
            if (!owners.get(capital).equals(index + 1) || wasteland.contains(capital)
                    || game != null && game.getProvincesSize() == owners.size() && game.getProvince(capital).getSeaProvince()) {
                throw invalid("首都 #" + capital + " 必须为该国拥有的非荒地陆省，国家槽 " + (index + 1));
            }
        }
    }

    static String layout(String signature) {
        if (signature == null || signature.isEmpty()) return null;
        int divider = signature.indexOf('|');
        return divider < 0 ? signature : signature.substring(0, divider);
    }

    static void validateLayout(String signature, int provinces) throws IOException {
        String authored = layout(signature);
        Game game = CFG.game;
        if (game == null || game.getProvincesSize() == 0) return;
        if (game.getProvincesSize() != provinces) {
            throw invalid("剧本的 " + provinces + " 省与当前地图的 " + game.getProvincesSize() + " 省不一致");
        }
        if (authored == null) return;
        int shape = authored.lastIndexOf(":shape-");
        String liveMap = ResourceDeposits.mapKey(game);
        if (shape < 0) {
            int first = authored.indexOf(':');
            int extra = first < 0 ? -1 : authored.indexOf(':', first + 1);
            if (first >= 0 && liveMap != null && !liveMap.equals(extra < 0 ? authored : authored.substring(0, extra))) {
                throw invalid("剧本的地图标识与当前地图不一致 " + authored);
            }
            return;
        }
        String liveShape = ResourceDeposits.stableGeometry(game);
        if (!authored.substring(0, shape).equals(liveMap)
                || !ScenarioStudioMapLayout.keepsProvinceIds(game, authored.substring(shape + 7), liveShape)) {
            throw invalid("剧本的地图布局与当前地图不一致 " + authored);
        }
    }

    private static void validateOwners(List<?> owners, int provinces, int civs) throws IOException {
        if (owners == null || owners.size() != provinces) throw invalid("省份归属表的长度与原剧本不同");
        for (int i = 0; i < provinces; i++) {
            Object owner = owners.get(i);
            if (!(owner instanceof Integer) || (Integer) owner < 0 || (Integer) owner > civs) {
                throw invalid("省份 " + i + " 的归属国家槽无效");
            }
        }
    }

    static void validateCores(Province_Cores_GameData cores, File originalFile, int provinces, int civs,
                                      com.badlogic.gdx.utils.JsonValue slots) throws IOException {
        String source = originalFile == null ? "_C · " : "工作台导入 · " + originalFile.getName() + " · ";
        Map<String, Integer> legacy = null;
        if (cores.lProvinces == null) throw new IOException(source + "核心省份文件缺少省份列表");
        Set<Integer> seenProvinces = new HashSet<>();
        Set<Integer> countries = new HashSet<>();
        for (Object value : cores.lProvinces) {
            if (!(value instanceof Province_Cores_Provinces_GameData)) throw new IOException(source + "无效的核心省份记录");
            Province_Cores_Provinces_GameData province = (Province_Cores_Provinces_GameData) value;
            if (province.iProvinceID < 0 || province.iProvinceID >= provinces || province.lCores == null) {
                throw new IOException(source + "无效的核心省份 " + province.iProvinceID);
            }
            if (!seenProvinces.add(province.iProvinceID)) {
                throw new IOException(source + "核心省份重复 #" + province.iProvinceID);
            }
            countries.clear();
            for (Object item : province.lCores) {
                if (!(item instanceof Province_Cores_Civs_GameData)) throw new IOException(source + "无效的核心国家记录");
                Province_Cores_Civs_GameData core = (Province_Cores_Civs_GameData) item;
                if (core.iCivID <= 0 || core.iCivID > civs) throw new IOException(source + "省份 #" + province.iProvinceID + " 无效的核心国家 " + core.iCivID);
                if (!(core.fPercPop >= 0f && core.fPercPop <= 1f) || !countries.add(core.iCivID)) {
                    throw new IOException(source + "核心人口占比越界或国家重复，省份 #" + province.iProvinceID + " 国家 " + core.iCivID);
                }
                if (core.Type == null && originalFile != null) {
                    // Stock scenarios use null in older core ownership records. A workbench edit may
                    // keep or remove those records, but may not introduce new untyped records.
                    if (legacy == null) legacy = legacyCores(originalFile, slots);
                    String key = coreKey(province, core, core.iCivID);
                    Integer count = legacy.get(key);
                    if (count == null) {
                        throw new IOException(source + "新增核心记录缺少类型，省份 " + province.iProvinceID + " 国家 " + core.iCivID);
                    }
                    if (count == 1) legacy.remove(key);
                    else legacy.put(key, count - 1);
                }
            }
        }
    }

    private static Map<String, Integer> legacyCores(File file, com.badlogic.gdx.utils.JsonValue slots) throws IOException {
        Map<String, Integer> records = new HashMap<>();
        if (!file.isFile()) return records;
        Province_Cores_GameData original = decode(file, Province_Cores_GameData.class);
        for (Object row : original.lProvinces) {
            Province_Cores_Provinces_GameData province = (Province_Cores_Provinces_GameData) row;
            for (Object item : province.lCores) {
                Province_Cores_Civs_GameData core = (Province_Cores_Civs_GameData) item;
                if (core.Type == null) {
                    int id = core.iCivID;
                    if (slots != null && id > 0 && id <= slots.size) id = slots.get(id - 1).asInt();
                    if (id <= 0) continue;
                    String key = coreKey(province, core, id);
                    Integer count = records.get(key);
                    records.put(key, count == null ? 1 : count + 1);
                }
            }
        }
        return records;
    }

    private static String coreKey(Province_Cores_Provinces_GameData province, Province_Cores_Civs_GameData core, int id) {
        return province.iProvinceID + ":" + id + ":" + Float.floatToRawIntBits(core.fPercPop);
    }

    private static void validateArmies(Scenario_GameData_Armies armies, int provinces, int civs) throws IOException {
        if (armies.lArmies == null) throw invalid("驻军文件缺少部队列表");
        for (Object value : armies.lArmies) {
            if (!(value instanceof Scenario_GameData_Army)) throw invalid("无效的驻军记录");
            Scenario_GameData_Army army = (Scenario_GameData_Army) value;
            if (army.getProvinceID() < 0 || army.getProvinceID() >= provinces || army.getCivID() < 0
                    || army.getCivID() > civs || army.getArmy() < 0) throw invalid("无效的驻军省份或国家");
        }
    }

    private static void validateEvents(Events_GameData events, int civs, int provinces) throws IOException {
        if (events.lEvents == null || events.iEventsSize != events.lEvents.size()) throw invalid("事件数量与列表不一致");
        if (events.krContent398j != null && !events.krContent398j.isEmpty()) {
            com.badlogic.gdx.utils.JsonValue rules = new com.badlogic.gdx.utils.JsonReader().parse(events.krContent398j);
            if (!rules.isObject() || rules.get("events") == null || rules.get("spec") == null) {
                throw invalid("事件文件的附加脚本无效");
            }
        }
        int eventNumber = 0;
        for (Object value : events.lEvents) {
            eventNumber++;
            if (!(value instanceof Event_GameData)) throw invalid("无效的事件记录");
            Event_GameData event = (Event_GameData) value;
            if (event.getCivID() > civs || event.lDecisions == null || event.lTriggers == null) {
                throw invalid("事件引用无效的国家槽或缺少选项、触发条件列表");
            }
            int choiceNumber = 0;
            for (Object decision : event.lDecisions) {
                choiceNumber++;
                if (!(decision instanceof Event_Decision)) throw invalid("无效的事件选项");
                List<?> outcomes = ((Event_Decision) decision).lOutcomes;
                if (outcomes == null) throw invalid("事件选项缺少效果列表");
                int actionNumber = 0;
                for (Object outcome : outcomes) {
                    actionNumber++;
                    String at = "事件 #" + eventNumber + " 选项 #" + choiceNumber + " 效果 #" + actionNumber;
                    if (!(outcome instanceof Event_Outcome)) throw invalid(at + " 无效");
                    Event_Outcome action = (Event_Outcome) outcome;
                    // 旧效果的 -1 代表缺省或不限国家。普通奖励数额不作省号解释。
                    if (action.getCivID() > civs) throw invalid(at + " 国家越界 " + action.getCivID());
                    if (action.getCivID2() > civs) throw invalid(at + " 第二国家越界 " + action.getCivID2());
                    if (action instanceof Event_Outcome_MoveCapital
                            && (action.getValue() < 0 || action.getValue() >= provinces)) {
                        throw invalid(at + " 迁都省份越界 " + action.getValue());
                    }
                    List<?> targets = action.getProvinces();
                    if (targets == null) throw invalid(at + " 缺少省份列表");
                    for (Object pid : targets) {
                        if (!(pid instanceof Integer) || (Integer) pid < 0 || (Integer) pid >= provinces) {
                            throw invalid(at + " 目标省份无效 " + pid);
                        }
                    }
                }
            }
            for (Object trigger : event.lTriggers) {
                if (!(trigger instanceof Event_Trigger)) throw invalid("无效的事件触发组");
                List<?> conditions = ((Event_Trigger) trigger).lConditions;
                if (conditions == null) throw invalid("事件触发缺少条件列表");
                for (Object item : conditions) {
                    if (!(item instanceof Event_Conditions)) throw invalid("无效的事件条件");
                    Event_Conditions condition = (Event_Conditions) item;
                    if (condition.getCivID() > civs || condition.getCivID2() > civs) {
                        throw invalid("事件条件引用无效的国家槽");
                    }
                }
            }
        }
    }

    static <T> T decode(File file, Class<T> type) throws IOException {
        return decode(new FileHandle(file), type);
    }

    static <T> T decode(FileHandle file, Class<T> type) throws IOException {
        long size = file.length();
        if (size <= 0 || size > BINARY_LIMIT) throw invalid("二进制文件缺失、为空或过大 " + file.path());
        byte[] bytes;
        try (InputStream in = file.read();
             ByteArrayOutputStream data = new ByteArrayOutputStream((int) size)) {
            byte[] buffer = new byte[32768];
            int length;
            while ((length = in.read(buffer)) != -1) {
                if ((long) data.size() + length > BINARY_LIMIT) throw invalid("二进制文件过大 " + file.path());
                data.write(buffer, 0, length);
            }
            bytes = data.toByteArray();
        }
        try (StudioInput input = new StudioInput(bytes)) {
            Object value = input.readObject();
            if (!type.isInstance(value)) throw invalid("二进制文件不是 " + type.getSimpleName());
            try {
                input.readObject();
            } catch (EOFException complete) {
                return type.cast(value);
            }
            throw invalid("二进制文件含附加对象");
        } catch (ClassNotFoundException | IOException failure) {
            throw new IOException("工作台导入 · 无法读取 " + type.getSimpleName() + " · " + failure.getMessage(), failure);
        }
    }

    private static IOException invalid(String message) {
        return ScenarioStudioImport.invalid(message);
    }

    private static final class StudioInput extends UTF8ObjectInputStream {
        StudioInput(byte[] bytes) throws IOException {
            super(new ByteArrayInputStream(bytes));
        }

        @Override
        protected Class<?> resolveClass(ObjectStreamClass descriptor) throws IOException, ClassNotFoundException {
            String type = descriptor.getName();
            if (!allowed(type)) throw new InvalidClassException("剧本文件含不支持的类型", type);
            return super.resolveClass(descriptor);
        }

        @Override
        protected Class<?> resolveProxyClass(String[] interfaces) throws IOException {
            throw new InvalidClassException("剧本文件含不支持的代理类型");
        }

        private static boolean allowed(String type) {
            if (type.startsWith("[")) {
                int index = 0;
                while (index < type.length() && type.charAt(index) == '[') index++;
                if (index + 1 == type.length()) return "BCDFIJSZ".indexOf(type.charAt(index)) >= 0;
                return index + 2 < type.length() && type.charAt(index) == 'L' && type.endsWith(";")
                        && allowed(type.substring(index + 1, type.length() - 1));
            }
            if (JAVA_TYPES.contains(type)) return true;
            if (!type.startsWith(PACKAGE)) return false;
            String name = type.substring(PACKAGE.length());
            if (GAME_TYPES.contains(name)) return true;
            for (String group : GAME_GROUPS) {
                if (name.startsWith(group)) return true;
            }
            return false;
        }
    }
}
