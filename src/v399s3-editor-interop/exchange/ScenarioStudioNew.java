package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter$OutputType;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;

import static age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport.child;
import static age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport.invalid;

final class ScenarioStudioNew {
    private ScenarioStudioNew() {}

    static void create(File stage, FileHandle template, String source, String tag, JsonValue fields)
            throws IOException {
        if (fields == null || !fields.isObject()) throw invalid("新剧本缺少初始化设置");
        FileHandle mainFile = selected(template, source);
        Scenario_GameData old = ScenarioStudioData.decode(mainFile, Scenario_GameData.class);
        Scenario_GameData_Province2 templateOwners = ScenarioStudioData.decode(selected(template, source + "_PD"),
                Scenario_GameData_Province2.class);
        if (templateOwners.getProvinceOwners() == null || templateOwners.getProvinceOwners().isEmpty()) {
            throw invalid("选中的地图模板缺少省份");
        }
        int provinces = templateOwners.getProvinceOwners().size();
        ScenarioStudioData.validateLayout(old.depositsMapKey, provinces);
        if (fields.get("provinces") != null) number(fields, "provinces", provinces, provinces, provinces);
        String layout = ScenarioStudioData.layout(old.depositsMapKey);
        String expected = text(fields, "layout", null);
        if (expected != null && !expected.equals(layout)) throw invalid("当前地图模板的布局与工作台不同");
        int capital = number(fields, "capital", -1, 0, provinces - 1);
        Game game = CFG.game;
        if (game.getProvincesSize() == provinces && game.getProvince(capital).getSeaProvince()) {
            throw invalid("新剧本的首都不能是海区");
        }
        String requested = text(fields, "civ", null);
        String nation = ScenarioStudioNative.canonicalCountry(requested);
        if (nation == null) throw invalid("游戏中没有可用的国家 " + requested);

        FileHandle infoFile = selected(template, source + "_INFO.json");
        CFG$Data_Scenario_Info sourceInfo = ScenarioIndex399s.readInfoFile(infoFile.path(), infoFile);
        int year = number(fields, "year", sourceInfo.Year, Integer.MIN_VALUE, Integer.MAX_VALUE);
        int month = number(fields, "month", sourceInfo.Month, 1, 12);
        int day = number(fields, "day", sourceInfo.Day, 1, Game_Calendar.getNumOfDaysInMonth(month));
        int defaultAge = fields.get("age") == null && fields.get("year") != null
                ? CFG.gameAges.getAgeOfYear(year) : sourceInfo.Age;
        int age = number(fields, "age", defaultAge, 0, CFG.gameAges.getAgesSize() - 1);
        String name = text(fields, "name", null);
        if (name == null || name.trim().isEmpty()) throw invalid("新剧本名称为空");
        String author = text(fields, "author", "");

        Scenario_GameData main = new Scenario_GameData();
        main.lCivsTags = items(nation);
        main.lCivsCapitals = items(capital);
        main.lStartingMoney = items(main.getStartingMoney());
        main.lHappiness = items(75);
        main.lTechnologyLevels = items(1f);
        main.lTechnologyByContinents = items(new ArrayList<Scenario_GameData_Technology>());
        main.initialCountrySetup = items(new ScenarioSetup$Data());
        if (CFG.palletManager.getNumOfPallets() > 0) main.setActivePalletOfColors_TAG(CFG.palletManager.getPalletTag(0));
        main.setStartingArmyInCapitals(0);
        main.setNeutralArmy(0);
        main.depositsMapKey = game.getProvincesSize() == provinces
                ? ScenarioMapFiles.resourceSignature(game, null) : layout;

        Scenario_GameData_Province2 owners = new Scenario_GameData_Province2();
        owners.lProvinceOwners = new ArrayList<>(Collections.nCopies(provinces, 0));
        owners.lProvinceOwners.set(capital, 1);
        owners.krOwnersEdited = true;

        Scenario_GameData_Diplomacy2 diplomacy = new Scenario_GameData_Diplomacy2();
        diplomacy.lAlliances = new ArrayList<>();
        diplomacy.lDefensivePacts = new ArrayList<>();
        diplomacy.lGuarantee = new ArrayList<>();
        diplomacy.lMilitaryAccess = new ArrayList<>();
        diplomacy.lPacts = new ArrayList<>();
        diplomacy.lRelations = new ArrayList<>();
        diplomacy.lTruces = new ArrayList<>();
        diplomacy.lVassals = new ArrayList<>();

        write(stage, tag, main);
        write(stage, tag + "_PD", owners);
        write(stage, tag + "_D", diplomacy);
        write(stage, tag + "_W", new Scenario_WastelandProvinces_GameData(new ArrayList<Integer>()));
        write(stage, tag + "_C", new Province_Cores_GameData());
        write(stage, tag + "_A", new Scenario_GameData_Armies());
        write(stage, tag + "_HRE", new HolyRomanEmpire_GameData());
        write(stage, tag + "_Zetvl", new Save_Scenarios_Zetvl());
        write(stage, tag + "_PB", new ProvinceBuffs_GameData());
        write(stage, "events/" + tag + "_E", new Events_GameData());
        writeText(stage, tag + "_CONTENT.json", "{\"focuses\":true}\n");
        writeText(stage, tag + "_FOCUSES.json", "{\"trees\":{}}\n");
        metadata(stage, tag, name, author, year, month, day, age);
    }

    private static FileHandle selected(FileHandle template, String name) throws IOException {
        FileHandle file = template.child(name);
        if (template.type().name().equals("Local")) {
            if (!ScenarioIndex399s.localExists(file) || !file.file().isFile()
                    || !file.file().getCanonicalFile().equals(new File(template.file().getCanonicalFile(), name))) {
                throw invalid("选中的本地地图模板缺少 " + file.path());
            }
            return new FileHandle(ScenarioIndex399s.readableLocalFile(file));
        }
        if (!file.exists() || file.isDirectory()) throw invalid("选中的内置地图模板缺少 " + file.path());
        return file;
    }

    private static <T> ArrayList<T> items(T value) {
        return new ArrayList<>(Collections.singletonList(value));
    }

    private static void write(File stage, String name, Object object) throws IOException {
        SaveSafe.writeBytes(new FileHandle(child(stage, name)), CFG.serialize(object), false);
    }

    private static void writeText(File stage, String name, String value) throws IOException {
        SaveSafe.writeString(new FileHandle(child(stage, name)), value, false, "UTF-8");
    }

    private static int number(JsonValue fields, String key, int fallback, int min, int max) throws IOException {
        JsonValue value = fields.get(key);
        if (value != null && !value.isLong()) throw invalid("新剧本的数字无效 " + key);
        long number = value == null ? fallback : value.asLong();
        if (number < min || number > max) throw invalid("新剧本的数字超出范围 " + key);
        return (int) number;
    }

    private static String text(JsonValue fields, String key, String fallback) throws IOException {
        JsonValue value = fields.get(key);
        if (value == null) return fallback;
        if (!value.isString() || value.asString().length() > 256) throw invalid("新剧本的文字无效 " + key);
        return value.asString();
    }

    private static void metadata(File stage, String tag, String name, String author,
                                 int year, int month, int day, int age) throws IOException {
        JsonValue info = new com.badlogic.gdx.utils.JsonReader().parse(
                "{\"Age_of_Civilizations\":\"Data\",\"Data_Scenario_Info\":[{\"Civs\":1,\"iEventSize\":0}]}");
        JsonValue row = info.get("Data_Scenario_Info").child;
        row.addChild("Name", new JsonValue(name));
        row.addChild("Author", new JsonValue(author));
        row.addChild("Wiki", new JsonValue(""));
        row.addChild("Year", new JsonValue((long) year));
        row.addChild("Month", new JsonValue((long) month));
        row.addChild("Day", new JsonValue((long) day));
        row.addChild("Age", new JsonValue((long) age));
        writeText(stage, tag + "_INFO.json", info.prettyPrint(JsonWriter$OutputType.json, 0));
    }
}
