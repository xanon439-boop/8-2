package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.util.*;

class CFG { static Game game = new Game(); }
class Game {
    final Civilization[] countries = {null, new Civilization(), new Civilization(), null};
    int getCivsSize() { return countries.length; }
    Civilization getCiv(int id) { return countries[id]; }
    int getProvincesSize() { return 2; }
    Province getProvince(int id) { return id == 0 ? new Province() : null; }
}
class Civilization { Save_Civ_GameData civGameData = new Save_Civ_GameData(); }
class Province { String getName() { return "港城"; } }
class Game_Calendar { static int TURN_ID = 12; }

@SuppressWarnings("unchecked")
public class ObserverForcesProbe {
    private static String read(int country, int tab) {
        List<String> rows = new ArrayList<>();
        ObserverForces399s20.rows(country, tab, rows);
        return String.join("\n", rows);
    }

    private static void check(String report, String... tokens) {
        for (String token : tokens) assert report.contains(token) : token;
        assert !report.contains("秘密") && !report.contains("null") && !report.contains("[I@");
    }

    private static byte[] snapshot(Object... states) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) { out.writeObject(states); }
        return bytes.toByteArray();
    }

    private static DivisionModel$State army() {
        DivisionModel$State state = new DivisionModel$State();
        state.armySlots = Collections.singletonMap(4L, "莱茵将军");
        state.armyNumbers = Collections.singletonMap(4L, 11);
        state.armyMembers = Collections.singletonMap(501L, 4L);
        Command375$State commands = new Command375$State();
        Command375$Group group = new Command375$Group();
        group.armies.add(4L);
        group.marshal = "元帅甲";
        commands.groups.add(group);
        state.command375 = commands;
        DivisionModel$Template template = new DivisionModel$Template();
        template.name = "特战编制";
        template.line[0] = 0;
        template.battalionRoles208 = 2;
        template.support[0] = true;
        template.specialists201 = 1024;
        state.templates.add(template);
        for (int i = 1; i <= 501; i++) {
            DivisionModel$Division unit = new DivisionModel$Division();
            unit.id = i;
            unit.name = "番号" + i;
            unit.men = 50;
            if (i == 501) {
                unit.template = template;
                unit.equipment = new double[]{12.5, 3};
                unit.rifles350 = new double[]{2.25};
                unit.marchTarget = (4L << 32) | 18;
                unit.supplies = 16.25;
                unit.exercising = true;
            }
            state.divisions.add(unit);
        }
        DivisionModel$Order order = new DivisionModel$Order();
        order.to = 3;
        order.divisions = Arrays.asList(2L, 501L);
        order.battleDays397k = 7;
        state.orders.add(order);
        BattlePlans$Plan plan = new BattlePlans$Plan();
        plan.id = 28;
        plan.status = "布防中";
        plan.enabled = true;
        plan.armySlot = 4;
        plan.front = Arrays.asList(1, 2);
        plan.goals = Arrays.asList(3, 4);
        plan.stages = Arrays.asList(Arrays.asList(5, 6));
        state.battlePlans.add(plan);
        DivisionModel$Recruit r = new DivisionModel$Recruit();
        r.id = 49;
        r.template = template;
        state.recruits.add(r);
        return state;
    }

    private static NavalRules$SavedState navy() {
        NavalRules$SavedState n = new NavalRules$SavedState();
        n.transports = 92;
        n.dockyards = 4;
        n.lines[2] = 4;
        n.progress[2] = 99.75;
        n.reserve[3] = 11;
        NavalRules$Fleet f = new NavalRules$Fleet();
        f.identifier = "远洋舰队";
        f.mapPositionPlusOne = 15;
        f.ships[0] = 2;
        f.mission = 3;
        f.combat = new SeaBattle$Status();
        f.combat.hull[0] = new int[]{51, 80};
        f.combat.area = new SeaAreas$Task(new int[]{7, 81}, 2);
        f.combat.area.logSummary = "秘密海战报告";
        n.fleets.put(7, f);
        SeaMap$Voyage first = new SeaMap$Voyage();
        first.fleet = f;
        first.path = new int[]{14, 15, 19};
        SeaMap$Voyage second = new SeaMap$Voyage();
        second.fleet = new NavalRules$Fleet();
        second.fleet.identifier = "脱离海区";
        second.fleet.ships = new int[]{1};
        second.path = new int[]{11, 12, 13};
        n.voyages = Arrays.asList(first, second);
        NavalRules$Fleet other = new NavalRules$Fleet();
        other.identifier = "脱离海区";
        other.ships = null;
        n.unplacedFleets = Arrays.asList(other, f);
        NavalFormations$Formation formation = new NavalFormations$Formation(8);
        formation.admiral = "提督乙";
        n.navalFormations = Collections.singletonMap(8, formation);
        return n;
    }

    public static void main(String[] args) throws Exception {
        Save_Civ_GameData data = CFG.game.getCiv(2).civGameData;
        data.divisionState = null;
        data.industry = null;
        check(read(2, 5), "暂无陆军");
        check(read(2, 6), "暂无舰队");
        check(read(-1, 6), "暂无国家资料");
        check(read(3, 5), "暂无国家资料");
        assert data.divisionState == null && data.industry == null;
        data.systemJournal = Collections.singletonList("秘密事件");
        data.iManPower = 321;
        data.frontlineCaptured = 137;
        data.frontlinePrisoners = 6;
        data.divisionState = army();
        data.industry = new IndustryRules$Country();
        data.industry.persistedNaval = navy();
        byte[] before = snapshot(data.divisionState, data.industry.persistedNaval);
        String land = read(2, 5), sea = read(2, 6);
        check(land, "人力记录 321", "被俘 137", "俘获 6", "部署 501 师", "25050人", "番号501", "第11集团军", "元帅甲",
                "莱茵将军", "特战编制", "海军陆战营1", "反坦克连", "训练中", "随身补给 16.25",
                "步兵装备 12.5", "旧式步兵装备 2.25", "下一站 省份 #3", "目的地 省份 #17", "港城 #0",
                "交战 7 天", "师编号 [2, 501]", "布防中", "目标 [3, 4]", "后续阶段 [[5, 6]]", "招募 #49");
        check(sea, "运输船 92", "战列舰 4", "战列舰 99.75", "潜艇 11", "提督乙", "远洋舰队", "护航反潜",
                "位置 #14", "各舰耐久 [51, 80]", "海区 [7, 81]", "[14, 15, 19]", "[11, 12, 13]", "未部署");
        assert sea.split("远洋舰队", -1).length == 2 && sea.split("脱离海区", -1).length == 3;
        assert !read(1, 5).contains("番号501") && !read(1, 6).contains("远洋舰队");
        assert read(2, 5).equals(land) && read(2, 6).equals(sea);
        assert Arrays.equals(before, snapshot(data.divisionState, data.industry.persistedNaval));
        assert NavalRules.STATES.isEmpty();
    }
}
