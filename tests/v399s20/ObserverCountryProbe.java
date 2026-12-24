package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.util.*;

// Host shell deliberately has no player switching, relation getters or menu operations.
class CFG {
    static Game game;
    static Ideologies_Manager ideologiesManager;
}
class Game_Calendar { static int TURN_ID = 41; static int currentTurn() { return TURN_ID; } }
class Game {
    Civilization[] civs = new Civilization[389];
    Game() {
        for (int i = 1; i < civs.length; i++) civs[i] = new Civilization(i);
    }
    Civilization getCiv(int i) { return civs[i]; }
    int getCivsSize() { return civs.length; }
    int getProvincesSize() { return 0; }
    Province getProvince(int id) { throw new AssertionError(); }
    int getAlliancesSize() { return 2; }
    Alliance getAlliance(int i) { return new Alliance(); }
    int getWarsSize() { return 1; }
    War_GameData getWar(int id) { return new War_GameData(); }
}
class Alliance {
    String getAllianceName() { return "双边同盟"; }
    int getFormationTurnID() { return 3; }
    int getCivilizationsSize() { return 2; }
    int getCivilization(int i) { return 3 + i; }
}
class War_GameData {
    String warName236 = "测试战争";
    int getWarTurnID() { return 25; }
    boolean getIsInAggressors(int id) { return id == 6; }
    boolean getIsInDefenders(int id) { return id == 3; }
    int getAggressorsSize() { return 1; }
    int getDefendersSize() { return 1; }
    WarCiv_GameData getAggressorID(int i) { return new WarCiv_GameData(6); }
    WarCiv_GameData getDefenderID(int i) { return new WarCiv_GameData(3); }
}
class WarCiv_GameData {
    final int id;
    WarCiv_GameData(int id) { this.id = id; }
    int getCivID() { return id; }
    long casualties195() { return 3000000000L; }
    int getCivilianDeaths() { return 10; }
    int getEconomicLosses() { return 13; }
    int getConqueredProvinces() { return 2; }
}
class Civilization {
    final int id;
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    List<Integer> lDefensivePact, lNonAggressionPact, lTruce;
    List<Byte> lGuarantee, lMilitirayAccess;
    float fStability = 0.75f;
    float getStability() { return PartyGovernment.stability(this, NationalStability370.base(this)); }
    int getIdeologyID() { return 0; }
    int getNumOfProvinces() { return 0; }
    int legacyPointBalance() { return 7; }
    int getCivID() { return id; }
    String getCivTag() { return civGameData.sCivTag; }
    Civilization(int id) {
        this.id = id;
        civGameData.sCivName = "国家" + id;
        civGameData.sCivTag = "C" + id;
        civGameData.iPuppetOfCivID = id;
    }
}
class ScenarioRules399s {
    static String tree(int id, String tag) { return id == 3 ? "scenario" : null; }
}
class PoliticsFilesAuthority {
    static PartyPolitics$Catalog catalog() { throw new IllegalStateException("missing definitions"); }
}

@SuppressWarnings("unchecked")
public class ObserverCountryProbe {
    private static String read(int id, int tab) {
        List<String> lines = new ArrayList<>();
        ObserverCountry399s20.rows(id, tab, lines);
        String result = String.join("\n", lines);
        assert !result.contains("机密") && !result.contains("null") : result;
        return result;
    }
    private static byte[] snapshot(Object... values) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) { out.writeObject(values); }
        return bytes.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        assert read(3, 0).contains("暂无");
        CFG.game = new Game();
        Civilization c = CFG.game.getCiv(3);
        Civilization other = CFG.game.getCiv(6);
        Save_Civ_GameData d = c.civGameData;
        d.industry = null;
        d.researchProjects = null;
        d.partyPolitics184 = null;
        d.leaderData = null;
        d.lRelation = null;
        d.lBonuses = null;
        assert read(3, 0).contains("暂无政党");
        assert read(3, 1).contains("国家388");
        assert read(3, 2).contains("暂无科研");
        assert d.industry == null && d.researchProjects == null && d.partyPolitics184 == null && d.lRelation == null;

        d.lEvents_DecisionsTaken = Collections.singletonList("机密事件");
        d.leaderData = new LeaderOfCiv_GameData();
        d.leaderData.setName("甲领袖");
        d.deputyName = "乙副手";
        d.warSupport = -9;
        d.partyPolitics184 = new PartyPolitics$State(new String[]{"党甲", "党乙"}, new int[]{712, 288});
        d.partyPolitics184.incumbent = "党甲";
        d.partyPolitics184.banned = Collections.singleton("党乙");
        d.partyPolitics184.nextElection = 19420501;
        CivBonus_GameData spirit = new CivBonus_GameData();
        spirit.sName = "工业复兴";
        spirit.sDescription = "复兴方案";
        spirit.iTurnsLeft = 7;
        d.lBonuses = Collections.singletonList(spirit);
        IndustryRules$Country saved = d.industry = new IndustryRules$Country();
        saved.persistedAdvisors = new String[]{"顾问甲", null};
        Advisors$Advisor specialist = new Advisors$Advisor();
        specialist.id = "specialist";
        specialist.name = "工业顾问";
        specialist.country = "c3";
        specialist.costPP = 45;
        Advisors.CATALOG.add(specialist);
        Advisors.BY_ID.put(specialist.id, specialist);
        saved.politicalPointsEncoded = 234;
        saved.persistedDecisionCooldowns = Collections.singletonMap("propaganda", 53);
        saved.persistedActiveFocus = "old";
        saved.persistedFocusProgress = 7;
        saved.persistedCompletedFocuses = Collections.singletonList("已归档项目");
        saved.focusClock148 = "f0";
        saved.focusDayCarry148 = 3;
        saved.pausedFocusDays390 = new HashMap();
        saved.pausedFocusDays390.put("f1", 3);
        saved.focusNotice253 = new ArrayList();
        saved.focusNotice253.add("机密国策提醒");
        d.iAllianceID = 1;
        CFG.game.getCiv(4).civGameData.iPuppetOfCivID = 3;
        c.lDefensivePact = Arrays.asList(1, 2, 33);
        c.lNonAggressionPact = Arrays.asList(1, 2, 34);
        c.lTruce = Arrays.asList(1, 2, 35);
        c.lGuarantee = Arrays.asList((byte) 0, null, null, null, null, (byte) 200);
        other.lMilitirayAccess = Arrays.asList((byte) 0, null, (byte) 24);
        d.lRelation = Arrays.asList(null, null, null, null, null, -100.0f);
        other.civGameData.lRelation = Arrays.asList(null, null, -100.0f);
        Research$State research = d.researchProjects = new Research$State();
        research.running[0] = "t0";
        research.branchSpeed.put("industry", 116.0);
        research.branchBoost.put("industry", 7.0);
        research.progress.put("t0", 2.5);
        research.done.add("旧版科技");
        research.completionNotices271 = new ArrayList();
        research.completionNotices271.add("机密科技提醒");
        List<FocusTrees$Node> tree = new ArrayList<>();
        for (int i = 0; i < 392; i++) {
            FocusTrees$Node n = new FocusTrees$Node();
            n.id = "f" + i;
            n.name = "国策" + i;
            n.krDays391 = 70;
            n.resultText = "机密完成文案";
            tree.add(n);
            Research$Project p = new Research$Project();
            p.n = new FocusTrees$Node();
            p.n.id = "t" + i;
            p.n.name = "科技" + i;
            p.work = 10;
            p.group = "工业";
            p.groupId = "industry";
            p.year = 1936;
            Research.catalog.put(p.n.id, p);
        }
        tree.get(1).prereq.add("f0");
        tree.get(1).mutuallyExclusive.add("f2");
        FocusTrees.TREES = Collections.singletonMap("scenario", tree);
        FocusTrees$CountryState live = new FocusTrees$CountryState();
        live.activeId = "f0";
        live.progress = 4;
        live.completed.add("f3");
        live.suspended253 = Collections.singletonMap("f1", 3);
        FocusTrees.STATES.put(3, live);

        byte[] before = snapshot(d, other.civGameData, c.lDefensivePact, c.lGuarantee, other.lMilitirayAccess);
        String politics = read(3, 0);
        assert politics.contains("甲领袖") && politics.contains("乙副手") && politics.contains("领土 0 省") : politics;
        assert politics.contains("战争支持度 41%") && politics.contains("党甲 71.2% · 执政") : politics;
        assert politics.contains("1942 年 5 月 1 日") && politics.contains("顾问甲") && politics.contains("复兴方案");
        assert politics.contains("工业顾问") && !read(4, 0).contains("工业顾问");
        assert politics.contains("冷却剩余 12 回合") && politics.contains("政治点 23.3") : politics;
        String diplomacy = read(3, 1);
        assert diplomacy.contains("双边同盟") && diplomacy.contains("附属国 国家4");
        assert diplomacy.contains("进攻方 国家6 · 伤亡 3000000000");
        assert diplomacy.contains("国家6 · 关系 -100.0 / -100.0 · 交战 · 防御 33 · 互不侵犯 34 · 停战 35 · 保障对方 200 · 对方可通行 24");
        assert read(6, 1).contains("防御 33 · 互不侵犯 34 · 停战 35 · 对方保障 200 · 本国可通行 24");
        assert !read(4, 1).contains("测试战争");
        assert read(3, 2).contains("old · 42 天") && read(3, 2).contains("已归档项目");
        FocusTrees.sessionGame = CFG.game;
        String projects = read(3, 2);
        assert projects.contains("执行中 国策0 · 27 / 70 天") && projects.contains("暂停 国策1 · 21 / 70 天");
        assert projects.contains("前置 国策0") && projects.contains("互斥 国策2") && projects.contains("已完成 · 国策3");
        assert projects.contains("科技0 · 工作量 2.5 / 10") && projects.contains("国策391") && projects.contains("科技391");
        assert projects.contains("工业 · 分支速度 116.0% · 待用工作量 7.0");
        assert projects.contains("旧版科技") && !projects.contains("已归档项目");
        assert projects.equals(read(3, 2));
        assert Arrays.equals(before, snapshot(d, other.civGameData, c.lDefensivePact, c.lGuarantee, other.lMilitirayAccess));
        assert live.progress == 4 && live.suspended253.size() == 1 && live.completed.size() == 1;
        System.out.println("ObserverCountryProbe OK");
    }
}
