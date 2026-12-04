package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;

import static age.of.civilizations2.jakowski.lukasz.ScenarioStudioData.load;
import static age.of.civilizations2.jakowski.lukasz.ScenarioStudioData.slotLimit;
import static age.of.civilizations2.jakowski.lukasz.ScenarioStudioData.verify;
import static age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport.invalid;

final class ScenarioStudioNative {
    private ScenarioStudioNative() {}

    static void validate(File stage, String tag, Map<String, ScenarioStudioImport.Part> parts,
                         int provinces, int civs, boolean removed, int prefix) throws IOException {
        String part = tag + "_D";
        if (verify(stage, part, parts, removed)) diplomacy(
                load(stage, part, parts, Scenario_GameData_Diplomacy2.class, true), slotLimit(part, parts, civs, prefix));
        part = tag + "_W";
        if (parts.containsKey(part)) ids(load(stage, part, parts, Scenario_WastelandProvinces_GameData.class, true)
                .lWastelandProvincesIDs, 0, provinces - 1, "荒地");
        part = tag + "_HRE";
        if (verify(stage, part, parts, removed)) empire(load(stage, part, parts, HolyRomanEmpire_GameData.class,
                true), provinces, slotLimit(part, parts, civs, prefix));
        part = tag + "_Zetvl";
        if (verify(stage, part, parts, removed)) population(load(stage, part, parts, Save_Scenarios_Zetvl.class,
                true), provinces, slotLimit(part, parts, civs, prefix));
        part = tag + "_PB";
        if (verify(stage, part, parts, removed)) buffs(load(stage, part, parts, ProvinceBuffs_GameData.class, true),
                provinces, slotLimit(part, parts, civs, prefix));
        ScenarioStudioImport.Part stats = parts.get(tag + "_PROVINCES.json");
        if (stats != null) ScenarioStudioProvinceStats.validate(stats.file, provinces);
        ScenarioStudioImport.Part preview = parts.get("preview.png");
        if (preview != null) preview(preview.file);
    }

    static void validateOpening(Scenario_GameData main, int provinces, int civs) throws IOException {
        if (main.lCivsCapitals == null || main.lCivsCapitals.size() != civs) throw invalid("主档的首都列表长度错误");
        if (main.initialCountrySetup != null && main.initialCountrySetup.size() != civs) {
            throw invalid("主档的开局配置与国家槽数量不同");
        }
        numberColumn(main.lTechnologyLevels, civs, "科技等级");
        numberColumn(main.lHappiness, civs, "幸福度");
        numberColumn(main.lStartingMoney, civs, "初始资金");
        if (main.initialWarBases != null) {
            if (main.initialWarBases.size() > civs) throw invalid("战争支持度超出国家槽");
            for (Object value : main.initialWarBases) {
                if (value != null && (!(value instanceof Float) || !finite((Float) value))) {
                    throw invalid("初始战争支持度无效");
                }
            }
        }
        if (main.lCampaingCivsIDs != null) ids(main.lCampaingCivsIDs, 0, civs, "战役国家");
        if (main.initialCountrySetup != null) {
            for (Object value : main.initialCountrySetup) {
                if (value == null) continue;
                if (!(value instanceof ScenarioSetup$Data)) throw invalid("国家开局配置类型无效");
                ScenarioSetup$Data country = (ScenarioSetup$Data) value;
                if (country.initialStability370 != null && !finite(country.initialStability370)) {
                    throw invalid("国家开局稳定度无效");
                }
                if (country.initialDiplomacyPoints != null && country.initialDiplomacyPoints < 0) {
                    throw invalid("国家开局外交点数无效");
                }
                if (country.industry != null && (country.industry.politicalPointsEncoded < 0
                        || country.industry.politicalPointsEncoded > 20001)) throw invalid("国家开局政治点数无效");
                if (country.globalRules != null && (!finite(country.globalRules.capitulationThreshold)
                        || !finite(country.globalRules.peacePassBonusPct))) throw invalid("整局和平规则无效");
                if (country.initialDmzProvinces != null) ids(country.initialDmzProvinces, 0, provinces - 1, "非军事区");
                if (country.initialClaimTargets != null) ids(country.initialClaimTargets, 1, civs, "宣称目标");
                checkKeys(country.initialDmzDuration, 0, provinces - 1, "非军事区期限");
                checkKeys(country.initialClaimProgress, 1, civs, "宣称进度");
            }
        }
        if (!finite(main.getPopulationGrowthRate_Modifier()) || !finite(main.getEconomyGrowthRate_Modifier())
                || !finite(main.getDiseasesDeathRate_Modifier()) || !finite(main.COLONIZATION_TECH_LEVEL)) {
            throw invalid("主档的增长或殖民参数不是有限数值");
        }
    }

    private static void numberColumn(List<?> data, int civs, String title) throws IOException {
        if (data == null || data.size() > civs) throw invalid("主档的" + title + "长度错误");
        for (Object value : data) {
            if (!(value instanceof Number) || !finite(((Number) value).doubleValue())) {
                throw invalid("主档的" + title + "数值无效");
            }
        }
    }

    static boolean onlyTail(JsonValue mapping, int prefix) {
        for (int index = prefix; index < mapping.size; index++) {
            if (mapping.get(index).asLong() != 0) return false;
        }
        return true;
    }

    static boolean sameCountry(String original, String changed) {
        Ideologies_Manager governments = CFG.ideologiesManager;
        return governments != null && legalCountryTag(changed)
                && governments.getRealTag(original).equals(governments.getRealTag(changed))
                && governmentSuffix(governments, changed);
    }

    static String canonicalCountry(String tag) throws IOException {
        Ideologies_Manager governments = CFG.ideologiesManager;
        if (governments == null || !legalCountryTag(tag) || !governmentSuffix(governments, tag)) return null;
        String root = governments.getRealTag(tag);
        FileHandle exact = countryData(root);
        if (exact != null) {
            ScenarioStudioData.decode(exact, Civilization_GameData3.class);
            return tag;
        }
        String index = "Age_of_Civilizations";
        Set<String> candidates = new HashSet<>();
        String edited = "game/civilizations_editor/" + index;
        FileHandle local = Gdx.files.local(edited);
        if (ScenarioIndex399s.localExists(local) && local.file().isFile()) {
            addCountryCandidates(candidates, root, new FileHandle(ScenarioIndex399s.readableLocalFile(local)));
        }
        for (String file : new String[] {"game/civilizations/" + index, edited}) {
            FileHandle bundled = Gdx.files.internal(file);
            if (bundled.exists() && !bundled.isDirectory()) addCountryCandidates(candidates, root, bundled);
        }
        String result = null;
        for (String candidate : candidates) {
            FileHandle file = countryData(candidate);
            if (file == null) continue;
            if (result != null) throw invalid("国家标签大小写不明确 " + tag);
            ScenarioStudioData.decode(file, Civilization_GameData3.class);
            result = candidate + tag.substring(root.length());
        }
        return result;
    }

    private static void addCountryCandidates(Set<String> candidates, String root, FileHandle catalog) {
        for (String tag : catalog.readString("UTF-8").split(";")) {
            String value = tag.trim();
            if (root.equalsIgnoreCase(value) && legalCountryTag(value)) candidates.add(value);
        }
    }

    private static FileHandle countryData(String root) throws IOException {
        String custom = "game/civilizations_editor/" + root + "/" + root;
        FileHandle local = Gdx.files.local(custom);
        if (ScenarioIndex399s.localExists(local) && local.file().isFile()) {
            return new FileHandle(ScenarioIndex399s.readableLocalFile(local));
        }
        FileHandle bundled = Gdx.files.internal("game/civilizations/" + root);
        if (bundled.exists() && !bundled.isDirectory()) return bundled;
        FileHandle edited = Gdx.files.internal(custom);
        return edited.exists() && !edited.isDirectory() ? edited : null;
    }

    private static boolean legalCountryTag(String tag) {
        return tag != null && ScenarioIndex399s.isTag(tag) && !tag.equals(".") && !tag.equals("..")
                && tag.indexOf(':') < 0;
    }

    private static boolean governmentSuffix(Ideologies_Manager governments, String fullTag) {
        String root = governments.getRealTag(fullTag);
        String suffix = fullTag.substring(root.length());
        if (suffix.isEmpty()) return true; // The native resolver uses government slot 0 for a bare tag.
        for (int id = 0; id < governments.getIdeologiesSize(); id++) {
            if (suffix.equals(governments.getIdeology(id).getExtraTag())) return true;
        }
        return false;
    }

    private static void diplomacy(Scenario_GameData_Diplomacy2 data, int civs) throws IOException {
        List<?> alliances = data.getAlliances();
        if (alliances == null) throw invalid("外交文件缺少联盟列表");
        Set<Integer> allied = new HashSet<>();
        for (Object row : alliances) {
            if (!(row instanceof Scenario_GameData_Diplomacy_AlliancesData)) throw invalid("无效的联盟记录");
            Scenario_GameData_Diplomacy_AlliancesData alliance = (Scenario_GameData_Diplomacy_AlliancesData) row;
            Color_GameData color = alliance.getColor();
            if (alliance.getName() == null || color == null || !channel(color.fR)
                    || !channel(color.fG) || !channel(color.fB)) throw invalid("联盟名称或颜色无效");
            for (int civ : ids(alliance.getCivs(), 1, civs, "联盟成员")) {
                if (!allied.add(civ)) throw invalid("同一国家写入了多个联盟 " + civ);
            }
        }
        for (List<?> rows : Arrays.asList(data.getRelations(), data.getDefensivePacts(), data.getGuarantee(),
                data.getMilitaryAccess(), data.getPacts(), data.getTruces())) {
            if (rows == null) throw invalid("外交文件缺少关系列表");
            for (Object row : rows) {
                if (!(row instanceof Scenario_GameData_Diplomacy_Data)) throw invalid("无效的外交关系");
                Scenario_GameData_Diplomacy_Data pair = (Scenario_GameData_Diplomacy_Data) row;
                pair(pair.getCivA(), pair.getCivB(), civs);
            }
        }
        List<?> vassals = data.getVassals();
        if (vassals == null) throw invalid("外交文件缺少宗藩列表");
        Map<Integer, Integer> lords = new HashMap<>();
        for (Object row : vassals) {
            if (!(row instanceof Scenario_GameData_Diplomacy_VassalsData)) throw invalid("无效的宗藩关系");
            Scenario_GameData_Diplomacy_VassalsData vassal = (Scenario_GameData_Diplomacy_VassalsData) row;
            pair(vassal.getCivID(), vassal.getCivLordID(), civs);
            if (lords.put(vassal.getCivID(), vassal.getCivLordID()) != null) throw invalid("附庸属于多个宗主");
        }
        Set<Integer> verified = new HashSet<>();
        for (int civ : lords.keySet()) {
            Set<Integer> chain = new HashSet<>();
            Integer lord = civ;
            while (lord != null && !verified.contains(lord)) {
                if (!chain.add(lord)) throw invalid("宗藩关系形成循环");
                lord = lords.get(lord);
            }
            verified.addAll(chain);
        }
    }

    private static void pair(int first, int second, int civs) throws IOException {
        if (first <= 0 || first > civs || second <= 0 || second > civs || first == second) {
            throw invalid("外交关系引用无效的国家槽 " + first + " / " + second);
        }
    }

    private static void empire(HolyRomanEmpire_GameData data, int provinces, int civs) throws IOException {
        if (data.lPrinces == null || data.getPrincesSize() != data.lPrinces.size()
                || data.lElectors == null || data.getElectorsSize() != data.lElectors.size()
                || data.lProvinces == null || data.getProvincesSize() != data.lProvinces.size()) {
            throw invalid("帝国列表和原生计数不一致");
        }
        // Prince entries may be zero placeholders. Electors and emperor point to prince indices.
        for (Object prince : data.lPrinces) range(prince, 0, civs, "帝国成员");
        ids(data.lElectors, 0, data.getPrincesSize() - 1, "选帝侯索引");
        ids(data.lProvinces, 0, provinces - 1, "帝国省份");
        if (data.lVotesFor != null) {
            for (Object vote : data.lVotesFor) range(vote, -1, civs, "选帝投票");
        }
        if (data.getPrincesSize() > 0 && (data.iEmperorID < 0 || data.iEmperorID >= data.getPrincesSize())) {
            throw invalid("皇帝索引无效");
        }
    }

    private static void population(Save_Scenarios_Zetvl data, int provinces, int civs) throws IOException {
        if (data.provinceCores == null || data.provinceCores.size() > provinces) throw invalid("开局核心覆盖长度无效");
        for (Object value : data.provinceCores) {
            if (!(value instanceof Province_Core)) throw invalid("开局核心覆盖无效");
            Province_Core core = (Province_Core) value;
            if (core.getCivsSize() < 0 || core.getCivsSize() > civs + 1
                    || core.getOwnership_CivsSize() < 0 || core.getOwnership_CivsSize() > civs + 1) {
                throw invalid("开局核心覆盖的国家数量无效");
            }
            for (int index = 0; index < core.getCivsSize(); index++) {
                range(core.getCivID(index), 0, civs, "开局核心国家");
            }
            for (int index = 0; index < core.getOwnership_CivsSize(); index++) {
                range(core.getOwnership_CivID(index), 0, civs, "开局核心控制国");
            }
        }
        Map<?, ?> populations = data.initPopulations;
        if (populations == null) return;
        for (Map.Entry<?, ?> entry : populations.entrySet()) {
            range(entry.getKey(), 0, provinces - 1, "开局人口省份");
            if (!(entry.getValue() instanceof Float) || !finite((Float) entry.getValue())
                    || (Float) entry.getValue() < 0) throw invalid("开局人口无效");
        }
        if (!finite(data.getMaxInitPop()) || data.getMaxInitPop() < 0) throw invalid("开局人口上限无效");
    }

    private static void buffs(ProvinceBuffs_GameData data, int provinces, int civs) throws IOException {
        for (List<?> rows : Arrays.asList(data.lBuffs, data.lRuntime)) {
            if (rows == null) continue; // Missing fields are valid in older serializations.
            for (Object row : rows) {
                if (!(row instanceof ProvinceBuff_GameData)) throw invalid("无效的省份特性");
                ProvinceBuff_GameData buff = (ProvinceBuff_GameData) row;
                ids(buff.lProvinces, 0, provinces - 1, "特性省份");
                range(buff.iCivID, -1, civs, "特性国家");
                if (buff.lOwnerCivIDs != null) ids(buff.lOwnerCivIDs, 0, civs, "特性生效国家");
                if (buff.lAuthoredOwner != null) {
                    if (buff.lAuthoredOwner.size() > buff.lProvinces.size()) throw invalid("特性编写时归属数量无效");
                    for (Object owner : buff.lAuthoredOwner) range(owner, -1, civs, "特性编写时归属");
                }
                if (buff.systemOwnerTags != null) {
                    for (Object key : buff.systemOwnerTags.keySet()) range(key, 0, provinces - 1, "系统特性省份");
                }
            }
        }
    }

    private static void checkKeys(Map<?, ?> values, int low, int high, String name) throws IOException {
        if (values == null) return;
        for (Object value : values.keySet()) range(value, low, high, name);
    }

    static void validateMetadata(File file) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonValue root = new JsonReader().parse(reader);
            JsonValue listed = root.get("Data_Scenario_Info");
            if (!root.isObject() || listed == null || !listed.isArray() || listed.size != 1 || !listed.child.isObject()) {
                throw invalid("剧本 _INFO 必须含一条有效说明");
            }
            JsonValue row = listed.child;
            JsonValue name = row.get("Name");
            if (name == null || !name.isString() || name.asString().trim().isEmpty()) throw invalid("剧本名称为空");
            for (String key : Arrays.asList("Author", "Wiki")) {
                JsonValue value = row.get(key);
                if (value != null && !value.isNull() && !value.isString()) throw invalid("剧本 " + key + " 必须为文本");
            }
            integer(row, "Year", Integer.MIN_VALUE, Integer.MAX_VALUE);
            int month = integer(row, "Month", 1, 12);
            integer(row, "Day", 1, Game_Calendar.getNumOfDaysInMonth(month));
            integer(row, "Age", 0, CFG.gameAges.getAgesSize() - 1);
        }
    }

    private static int integer(JsonValue row, String key, int min, int max) throws IOException {
        JsonValue value = row.get(key);
        if (value == null || !value.isLong() || value.asLong() < min || value.asLong() > max) {
            throw invalid("剧本日期或纪元无效 " + key);
        }
        return value.asInt();
    }

    private static void preview(File file) throws IOException {
        try (DataInputStream input = new DataInputStream(new FileInputStream(file))) {
            if (input.readLong() != 0x89504e470d0a1a0aL) throw invalid("剧本预览必须为 PNG");
            byte[] buffer = new byte[8192];
            boolean header = false;
            boolean data = false;
            for (;;) {
                int length = input.readInt();
                int type = input.readInt();
                if (length < 0 || length > file.length() - 20 || !header && (type != 0x49484452 || length != 13)) {
                    throw invalid("剧本预览 PNG 结构无效");
                }
                CRC32 crc = new CRC32();
                for (int shift = 24; shift >= 0; shift -= 8) crc.update(type >>> shift & 255);
                int remaining = length;
                if (type == 0x49484452) {
                    if (header) throw invalid("剧本预览 PNG 重复头");
                    int width = input.readInt();
                    int height = input.readInt();
                    if (width <= 0 || height <= 0 || (long) width * height > 16777216) throw invalid("剧本预览尺寸无效");
                    for (int shift = 24; shift >= 0; shift -= 8) crc.update(width >>> shift & 255);
                    for (int shift = 24; shift >= 0; shift -= 8) crc.update(height >>> shift & 255);
                    remaining -= 8;
                    header = true;
                }
                while (remaining > 0) {
                    int next = Math.min(remaining, buffer.length);
                    input.readFully(buffer, 0, next);
                    crc.update(buffer, 0, next);
                    remaining -= next;
                }
                if ((int) crc.getValue() != input.readInt()) throw invalid("剧本预览 PNG 校验失败");
                if (type == 0x49444154 && length > 0) data = true;
                if (type == 0x49454e44) {
                    if (!data || length != 0 || input.read() != -1) throw invalid("剧本预览 PNG 结尾无效");
                    return;
                }
            }
        } catch (EOFException truncated) {
            throw new IOException("工作台导入 · 剧本预览 PNG 不完整", truncated);
        }
    }

    private static Set<Integer> ids(List<?> values, int low, int high, String name) throws IOException {
        if (values == null) throw invalid(name + "列表缺失");
        Set<Integer> seen = new HashSet<>();
        for (Object value : values) {
            range(value, low, high, name);
            if (!seen.add((Integer) value)) throw invalid(name + "重复 " + value);
        }
        return seen;
    }

    private static void range(Object value, int low, int high, String name) throws IOException {
        if (!(value instanceof Integer) || (Integer) value < low || (Integer) value > high) {
            throw invalid(name + "引用无效 " + value);
        }
    }

    private static boolean channel(float value) { return finite(value) && value >= 0 && value <= 1; }

    private static boolean finite(double value) { return !Double.isNaN(value) && !Double.isInfinite(value); }
}
