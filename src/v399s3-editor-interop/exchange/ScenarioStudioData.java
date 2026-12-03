package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InvalidClassException;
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
            "Color_GameData", "Events_GameData", "Flow399g", "Leader_GameData", "LeaderOfCiv_GameData",
            "PartyHistory", "ProvinceBuff_GameData", "Province_CoreType", "Scenario_GameData"));
    private static final List<String> GAME_GROUPS = Arrays.asList(
            "CampaignTrade$", "DivisionModel$", "EventData$", "Event_", "Flow399g$", "FuelLogistics$",
            "IndustrialPlan291$", "IndustryRules$", "Kr398g$", "Music358$", "NavalRules$", "PartyGovernment$",
            "PartyHistory$", "PartyPolitics$", "Province_Cores_", "Research$", "ResourceDeposits$",
            "ScenarioSetup$", "Scenario_GameData_", "SeaAreas$");

    private ScenarioStudioData() {}

    static int validate(File stage, String tag, Map<String, ScenarioStudioImport.Part> parts) throws IOException {
        File oldMainFile = ScenarioStudioImport.child(stage, tag);
        File oldOwnersFile = ScenarioStudioImport.child(stage, tag + "_PD");
        Scenario_GameData original = decode(oldMainFile, Scenario_GameData.class);
        List<?> originalOwners = decode(oldOwnersFile, Scenario_GameData_Province2.class).getProvinceOwners();
        if (originalOwners == null || originalOwners.isEmpty()) throw invalid("来源省份表为空");
        int provinces = originalOwners.size();
        int civs = original.getCivSize();
        for (int i = 0; i < civs; i++) {
            String tagAtSlot = original.getCivTag(i);
            if (tagAtSlot == null || tagAtSlot.isEmpty()) throw invalid("来源主档缺少国家槽 " + (i + 1));
        }
        validateOwners(originalOwners, provinces, civs);
        validateLayout(original.depositsMapKey, provinces);

        ScenarioStudioImport.Part main = parts.get(tag);
        if (main != null) {
            Scenario_GameData next = decode(main.file, Scenario_GameData.class);
            if (!Objects.equals(layout(original.depositsMapKey), layout(next.depositsMapKey))) {
                throw invalid("工作台主档的地图布局与原剧本不同");
            }
            if (next.getCivSize() != civs) throw invalid("工作台主档的国家槽数量与原剧本不同");
            for (int i = 0; i < civs; i++) {
                if (!original.getCivTag(i).equals(next.getCivTag(i))) {
                    throw invalid("工作台主档的国家槽顺序与原剧本不同，编号 " + (i + 1));
                }
                int capital = next.getCivCapital(i);
                if (capital < -1 || capital >= provinces) throw invalid("主档的首都省份无效，国家槽 " + (i + 1));
            }
            if (next.initialCountrySetup != null && next.initialCountrySetup.size() != civs) {
                throw invalid("主档的开局配置与国家槽数量不同");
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
        ScenarioStudioImport.Part owners = parts.get(tag + "_PD");
        if (owners != null) {
            validateOwners(decode(owners.file, Scenario_GameData_Province2.class).getProvinceOwners(), provinces, civs);
        }
        ScenarioStudioImport.Part cores = parts.get(tag + "_C");
        if (cores != null) validateCores(decode(cores.file, Province_Cores_GameData.class),
                ScenarioStudioImport.child(stage, tag + "_C"), provinces, civs);
        ScenarioStudioImport.Part armies = parts.get(tag + "_A");
        if (armies != null) validateArmies(decode(armies.file, Scenario_GameData_Armies.class), provinces, civs);
        ScenarioStudioImport.Part events = parts.get("events/" + tag + "_E");
        if (events == null) return -1;
        Events_GameData definition = decode(events.file, Events_GameData.class);
        validateEvents(definition, civs);
        return definition.lEvents.size();
    }

    private static String layout(String signature) {
        if (signature == null || signature.isEmpty()) return null;
        int divider = signature.indexOf('|');
        return divider < 0 ? signature : signature.substring(0, divider);
    }

    private static void validateLayout(String signature, int provinces) throws IOException {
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
        if (liveMap == null || liveShape == null || !authored.equals(liveMap + ":shape-" + liveShape)) {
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

    private static void validateCores(Province_Cores_GameData cores, File originalFile, int provinces, int civs)
            throws IOException {
        Map<String, Integer> legacy = null;
        if (cores.lProvinces == null) throw invalid("核心省份文件缺少省份列表");
        for (Object value : cores.lProvinces) {
            if (!(value instanceof Province_Cores_Provinces_GameData)) throw invalid("无效的核心省份记录");
            Province_Cores_Provinces_GameData province = (Province_Cores_Provinces_GameData) value;
            if (province.iProvinceID < 0 || province.iProvinceID >= provinces || province.lCores == null) {
                throw invalid("无效的核心省份 " + province.iProvinceID);
            }
            for (Object item : province.lCores) {
                if (!(item instanceof Province_Cores_Civs_GameData)) throw invalid("无效的核心国家记录");
                Province_Cores_Civs_GameData core = (Province_Cores_Civs_GameData) item;
                if (core.iCivID <= 0 || core.iCivID > civs || Float.isNaN(core.fPercPop)
                        || Float.isInfinite(core.fPercPop)) throw invalid("无效的核心国家 " + core.iCivID);
                if (core.Type == null) {
                    // Stock scenarios use null in older core ownership records. A workbench edit may
                    // keep or remove those records, but may not introduce new untyped records.
                    if (legacy == null) legacy = legacyCores(originalFile);
                    String key = coreKey(province, core);
                    Integer count = legacy.get(key);
                    if (count == null) {
                        throw invalid("新增核心记录缺少类型，省份 " + province.iProvinceID + " 国家 " + core.iCivID);
                    }
                    if (count == 1) legacy.remove(key);
                    else legacy.put(key, count - 1);
                }
            }
        }
    }

    private static Map<String, Integer> legacyCores(File file) throws IOException {
        Map<String, Integer> records = new HashMap<>();
        if (!file.isFile()) return records;
        Province_Cores_GameData original = decode(file, Province_Cores_GameData.class);
        for (Object row : original.lProvinces) {
            Province_Cores_Provinces_GameData province = (Province_Cores_Provinces_GameData) row;
            for (Object item : province.lCores) {
                Province_Cores_Civs_GameData core = (Province_Cores_Civs_GameData) item;
                if (core.Type == null) {
                    String key = coreKey(province, core);
                    Integer count = records.get(key);
                    records.put(key, count == null ? 1 : count + 1);
                }
            }
        }
        return records;
    }

    private static String coreKey(Province_Cores_Provinces_GameData province, Province_Cores_Civs_GameData core) {
        return province.iProvinceID + ":" + core.iCivID + ":" + Float.floatToRawIntBits(core.fPercPop);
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

    private static void validateEvents(Events_GameData events, int civs) throws IOException {
        if (events.lEvents == null || events.iEventsSize != events.lEvents.size()) throw invalid("事件数量与列表不一致");
        if (events.krContent398j != null && !events.krContent398j.isEmpty()) {
            com.badlogic.gdx.utils.JsonValue rules = new com.badlogic.gdx.utils.JsonReader().parse(events.krContent398j);
            if (!rules.isObject() || rules.get("events") == null || rules.get("spec") == null) {
                throw invalid("事件文件的附加脚本无效");
            }
        }
        for (Object value : events.lEvents) {
            if (!(value instanceof Event_GameData)) throw invalid("无效的事件记录");
            Event_GameData event = (Event_GameData) value;
            if (event.getCivID() > civs || event.lDecisions == null || event.lTriggers == null) {
                throw invalid("事件引用无效的国家槽或缺少选项、触发条件列表");
            }
            for (Object decision : event.lDecisions) {
                if (!(decision instanceof Event_Decision)) throw invalid("无效的事件选项");
                List<?> outcomes = ((Event_Decision) decision).lOutcomes;
                if (outcomes == null) throw invalid("事件选项缺少效果列表");
                for (Object outcome : outcomes) {
                    if (!(outcome instanceof Event_Outcome) || ((Event_Outcome) outcome).getCivID() > civs) {
                        throw invalid("事件效果引用无效的国家槽");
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
        long size = file.length();
        if (size <= 0 || size > BINARY_LIMIT) throw invalid("二进制文件缺失、为空或过大 " + file.getName());
        byte[] bytes;
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream data = new ByteArrayOutputStream((int) size)) {
            byte[] buffer = new byte[32768];
            int length;
            while ((length = in.read(buffer)) != -1) {
                if ((long) data.size() + length > BINARY_LIMIT) throw invalid("二进制文件过大 " + file.getName());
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
