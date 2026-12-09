package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// 离线宿主：同名替身排在游戏 JAR 之前，只提供民族精神规则与 KR 定义表会读写到的成员。
// SpiritRules、Kr398g、CampaignRules、CivBonus_GameData、Event_Outcome*、Save_Civ_GameData、IndustryRules、
// ScenarioContent398j 与三个 v399s8 新类都来自候选 DEX 转出的 JAR，不是替身。
final class CFG {
    static Game game = new Game();
    static AoCMap map = new AoCMap();
    static EventsManager eventsManager;
}

final class AoCMap {
    String getFile_ActiveMap_Path() {
        return "Earth/";
    }
}

final class Game {
    final Game_Scenarios scenarios = new Game_Scenarios();
    final Civilization[] civs = {new Civilization(0, "NON"), new Civilization(1, "RUS"), new Civilization(2, "GER")};
    int scenarioId;

    int getScenarioID() {
        return scenarioId;
    }

    Game_Scenarios getGameScenarios() {
        return scenarios;
    }

    int getCivsSize() {
        return civs.length;
    }

    Civilization getCiv(int id) {
        return civs[id];
    }
}

final class Game_Scenarios {
    final List<String> lScenarios_TagsList = new ArrayList<>();
    final List<Boolean> isInternal = new ArrayList<>();

    String getScenarioTag(int index) {
        return lScenarios_TagsList.get(index);
    }

    boolean getScenarioIsInternal(int index) {
        return isInternal.get(index);
    }
}

/** 与游戏相同的修饰值累加：加入时累加进 Save_Civ_GameData 的同名累加器，失效时减回。 */
final class Civilization {
    final int id;
    final String tag;
    Save_Civ_GameData civGameData = new Save_Civ_GameData();

    Civilization(int id, String tag) {
        this.id = id;
        this.tag = tag;
        civGameData.lBonuses = new java.util.concurrent.CopyOnWriteArrayList<CivBonus_GameData>();
    }

    int getCivID() {
        return id;
    }

    String getCivTag() {
        return tag;
    }

    int getBonusesSize() {
        return civGameData.lBonuses.size();
    }

    CivBonus_GameData getBonus(int i) {
        return civGameData.lBonuses.get(i);
    }

    boolean addNewBonus(CivBonus_GameData bonus) {
        return SpiritRules.add(this, bonus);
    }

    boolean sysAddNewBonusOriginal(CivBonus_GameData bonus) {
        civGameData.lBonuses.add(bonus);
        apply(bonus, 1f);
        return true;
    }

    void sysBonusActive(CivBonus_GameData bonus, boolean on) {
        apply(bonus, on ? 1f : -1f);
    }

    void updateBonuses() {
        SpiritRules.update(this);
    }

    private void apply(CivBonus_GameData b, float sign) {
        Save_Civ_GameData d = civGameData;
        d.fModifier_PopGrowth += sign * b.fModifier_PopGrowth;
        d.fModifier_EconomyGrowth += sign * b.fModifier_EconomyGrowth;
        d.fModifier_IncomeTaxation += sign * b.fModifier_IncomeTaxation;
        d.fModifier_IncomeProduction += sign * b.fModifier_IncomeProduction;
        d.fModifier_Research += sign * b.fModifier_Research;
        d.fModifier_MilitaryUpkeep += sign * b.fModifier_MilitaryUpkeep;
        d.fModifier_AttackBonus += sign * b.fModifier_AttackBonus;
        d.fModifier_DefenseBonus += sign * b.fModifier_DefenseBonus;
        d.fModifier_MovementPoints += sign * b.fModifier_MovementPoints;
    }
}

final class TradeMarket399s {
    static boolean spiritAdded(Civilization civ, CivBonus_GameData bonus) {
        return SpiritRules.addBeforeMarket399s(civ, bonus);
    }

    static void spiritPolicyChanged(CivBonus_GameData bonus) {}
}

final class Game_Calendar {
    static int TURN_ID = 100;
    static int currentYear = 1920;
}

final class SystemEvents {
    static final List<String> lines = new ArrayList<>();
    static boolean simulating;

    static String source() {
        return "test";
    }

    static void log(String text) {
        lines.add(text);
    }
}

/** 以真实目录读写的 Files（只实现 FileHandle 用到的部分）。 */
final class HostFiles implements Files {
    private final Path root;

    HostFiles(Path root) {
        this.root = root;
    }

    @Override public FileHandle getFileHandle(String path, FileType type) { return new Handle(root, path, type); }
    @Override public FileHandle classpath(String path) { return getFileHandle(path, FileType.Classpath); }
    @Override public FileHandle internal(String path) { return getFileHandle(path, FileType.Internal); }
    @Override public FileHandle external(String path) { return getFileHandle(path, FileType.External); }
    @Override public FileHandle absolute(String path) { return getFileHandle(path, FileType.Absolute); }
    @Override public FileHandle local(String path) { return getFileHandle(path, FileType.Local); }
    @Override public String getExternalStoragePath() { return root.toString(); }
    @Override public boolean isExternalStorageAvailable() { return true; }
    @Override public String getLocalStoragePath() { return root.toString(); }
    @Override public boolean isLocalStorageAvailable() { return true; }

    static final class Handle extends FileHandle {
        private final Path root;

        Handle(Path root, String path, Files.FileType type) {
            super(path, type);
            this.root = root;
        }

        @Override public File file() { return root.resolve(type().name()).resolve(path()).toFile(); }
        @Override public boolean exists() { return file().exists(); }
        @Override public long lastModified() { return file().lastModified(); }
        @Override public long length() { return file().length(); }

        @Override
        public String readString(String charset) {
            try {
                return new String(java.nio.file.Files.readAllBytes(file().toPath()), charset);
            } catch (IOException failure) {
                throw new IllegalStateException(failure);
            }
        }
    }
}
