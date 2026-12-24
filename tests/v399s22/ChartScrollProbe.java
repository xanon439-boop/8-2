package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

// Minimal map surface for the two provinces controlled by the selected country.
class Province_Army {}

class Province {
    final Save_Provinces_GameData saveProvinceData = new Save_Provinces_GameData();
    final int index;
    Province(int index) {
        this.index = index;
        saveProvinceData.lArmies.add(new Province_Army());
        saveProvinceData.fHappiness = index == 0 ? 0.32f : 0.50f;
        saveProvinceData.fRevolutionaryRisk = index == 0 ? 0.12f : 0.27f;
        saveProvinceData.oPopulation = new Province_Population();
        saveProvinceData.oPopulation.setPopulationOfCivID(88, index == 0 ? 100 : 300);
    }
    int getCivID() { return 88; }
    String getName() { return index == 0 ? "青松港" : "长风谷"; }
}

// Site constructors would otherwise query the map for build capacity.
class SlotRules292 {
    static int defaultSlots(int province, int controller) { return 1; }
}

// Reuse the s21 world, touch dispatcher, underlying button and callback traps.
public class ChartScrollProbe extends ScrollProbe {
    // Any fallback to another country's data is a failure, even if never rendered.
    static class SelectedWorld extends Game {
        Civilization getCiv(int id) {
            assert id == active && CFG.PLAYER_TURNID == 0 : "unexpected country " + id;
            return super.getCiv(id);
        }

        Player getPlayer(int slot) {
            assert slot == 0 : "invalid player slot " + slot;
            return super.getPlayer(slot);
        }
    }

    static void prepare() {
        CFG.game = new SelectedWorld();
        Save_Civ_GameData data = CFG.game.civs[88].civGameData;
        DivisionModel.Division division = data.divisionState.divisions.get(0);
        division.template = new DivisionModel.Template();
        division.template.line[0] = 0;
        division.template.line[1] = 2;
        division.template.support[0] = true;
        // 20 divisions need 50 infantry equipment each. Four have none.
        data.divisionState.divisions.clear();
        for (int i = 0; i < 20; i++) {
            DivisionModel.Division unit = new DivisionModel.Division();
            unit.template = division.template;
            unit.men = 900;
            unit.equipment = new double[]{i < 4 ? 0 : 50, 12, 0, 0, 0, 0};
            data.divisionState.divisions.add(unit);
        }
        data.industry = new IndustryRules.Country();
        data.industry.equipmentReady = true;
        data.industry.materialResult = new CampaignTrade.Result(123);
        data.industry.materialResult.importFactories = 17;
        data.industry.materialResult.exportFactories = 19;
        data.industry.equipmentStock = new double[]{456, 3, 4, 5, 6, 0};
        civilRecords(data);
    }

    static void civilRecords(Save_Civ_GameData data) {
        data.partyPolitics184 = new PartyPolitics.State(
                new String[]{"A", "B", "C", "D"}, new int[]{400, 275, 225, 100});
        data.partyPolitics184.incumbent = "A";
        data.partyPolitics184.banned = new HashSet<String>();
        Research.Project project = new Research.Project();
        project.n = new FocusTrees.Node();
        project.n.name = "远洋测绘";
        project.work = 100;
        Research.catalog.put("survey", project);
        Research.State research = data.researchProjects = new Research.State();
        research.slots = 1;
        research.running = new String[]{"survey"};
        research.progress = new HashMap<String, Double>();
        research.progress.put("survey", 81.0);

        IndustryRules.indexedGame = CFG.game;
        for (int i = 0; i < 2; i++) {
            IndustryRules.Site site = new IndustryRules.Site(i, 88);
            site.factories.add(new IndustryRules.Factory(i == 1));
            site.job = new IndustryRules.Job(i, 88, 5, 0L);
            IndustryRules.INDEX.put(i, site);
        }
        IndustryRules.Country industry = data.industry;
        industry.initialized = true;
        industry.shortageTurns = 3;
        industry.consumerOutputPenalty = 0.04;
        industry.rationTurns = 4;
        industry.overtimeTurns = 6;
        industry.embargo345 = new HashSet<Integer>(Arrays.asList(1, 2));
        industry.attache345 = new HashSet<Integer>(Arrays.asList(3));

        data.systemWarHistoryInitialized = true;
        data.systemWarRecoveryTurn = 135;
        HashMap<Integer, WarHistory.Entry> records = new HashMap<Integer, WarHistory.Entry>();
        for (int i = 1; i <= 3; i++) {
            WarHistory.Entry entry = new WarHistory.Entry();
            entry.army = 3 * i;
            entry.civilian = i;
            records.put(i, entry);
        }
        data.systemWars = records;
        data.frontlinePrisoners = 17;
        data.frontlineCaptured = 8;
    }

    static int chart(int selected) {
        int size = panel.getMenuElementsSize();
        if (selected == 0) {
            assert size == 1 && text(0).equals("请先在地图上选择国家") : text(0);
        } else {
            assert CFG.game.active == selected;
            assert text(0).startsWith(CFG.game.civs[selected].getCivName()) : text(0);
            assert text(0).contains("上下滑动") == panel.getScrollableY();
        }
        StringBuilder full = new StringBuilder();
        int end = 0;
        for (int i = 0; i < size; i++) {
            String label = text(i);
            assert !label.trim().isEmpty();
            assert !label.contains("省份") && !label.contains("人口") && !label.contains("人力") : label;
            assert !label.contains("总兵力") && !label.contains("各国概况") : label;
            full.append(label).append('\n');
            MenuElement row = panel.getMenuElement(i);
            assert row.getVisible() && !row.getClickable() : i;
            assert row.getTypeOfElement() == MenuElement.TypeOfElement.TEXT;
            assert row.getPosX() == 0 && row.getWidth() == panel.getWidth();
            assert row.getPosY() == end && row.getHeight() > 0 : i;
            end += row.getHeight();
        }
        String details = full.toString();
        for (int id = 1; id < CFG.game.size; id++) {
            String name = CFG.game.civs[id].getCivName();
            assert details.indexOf(name) == (id == selected ? 0 : -1) : name;
            if (id == selected) assert details.lastIndexOf(name) == 0 : name;
        }
        if (selected != 0) {
            assert details.contains("民厂完好") && details.contains("军厂完好") : details;
        }
        if (selected == 314) {
            assert details.contains("无记录");
            for (String stale : new String[]{"步兵装备", "贸易与海运", "青松港", "长风谷", "远洋测绘",
                    "执政党领先", "缺槽待建 2", "第 135 回合", "俘敌多 9 人", "对外禁运 2"})
                assert !details.contains(stale) : details;
        }
        if (selected == 88) {
            String normalized = details.replaceAll(" +", " ");
            for (String term : new String[]{"朝野支持", "执政党领先 12.5 个百分点", "执政党 40%", "最大在野 27.5%",
                    "地方民情", "低幸福地区居民占比 25%", "青松港 32%", "长风谷 27%",
                    "科研进展", "远洋测绘 81%", "工厂建设", "缺槽待建 2", "新建民厂 1", "新建军厂 1",
                    "连续短缺 3", "军工减产 4%", "配给剩余 4", "加班剩余 6", "战争代价", "第 135 回合",
                    "战报记录 3", "军队伤亡 75%", "平民死亡 25%", "俘敌多 9 人", "对外禁运 2", "派驻武官 1"})
                assert normalized.contains(term) : term + " missing in " + details;
            assert details.indexOf("朝野支持") < details.indexOf("地方民情");
            assert details.indexOf("地方民情") < details.indexOf("科研进展");
            assert details.indexOf("科研进展") < details.indexOf("陆军战备");
            int infantry = 0;
            while (infantry < size && !text(infantry).startsWith("步兵装备 ")) infantry++;
            assert infantry + 3 < size : details;
            assert text(infantry).equals("步兵装备  需用师数 20  覆盖 95%") : text(infantry);
            assert text(infantry + 3).equals("未达标师 4  达标师 16") : text(infantry + 3);
            for (String term : new String[]{"陆军战备", "85%", "兵员到位", "装备达标", "补给正常", "储备覆盖",
                    "待补兵员", "组织度", "缺编师", "连续缺补", "装备调配", "28%", "步兵装备", "火炮",
                    "运输车辆", "装甲车辆", "支援器材", "库存", "目标", "近期产量", "需用师数", "工业受损",
                    "贸易与海运", "第 123 回合", "进口占用民厂 17", "出口获得民厂 19", "船坞扩建"})
                assert details.contains(term) : term + " missing in " + details;
        }
        assert panel.getScrollableY() == (end > panel.getHeight());
        return end - panel.getHeight();
    }

    static void edges() {
        int top = panel.getPosY(), left = panel.getPosX(), h = panel.getHeight();
        int center = left + panel.getWidth() / 2;
        for (int x : new int[]{left + 1, center, left + panel.getWidth() - 1}) {
            gestureAt(x, top + 1, 0, 0);
            gestureAt(x, top + h - 1, 0, 0);
            for (int i = 1; i < panel.getMenuElementsSize(); i++) {
                int y = panel.getMenuElement(i).getPosY();
                if (y + 3 >= h) break;
                for (int d = -3; d <= 3; d++) gestureAt(x, top + y + d, 0, 0);
            }
        }
        assert panel.getMenuPosY() == top;
        if (panel.getScrollableY()) {
            // Start on a former gap and release outside the panel.
            int y = top + panel.getMenuElement(1).getPosY() - 2;
            gestureAt(center, y, -1, (y - top) / 6 + 5);
            assert panel.getMenuPosY() < top;
            gesture(1);
            assert panel.getMenuPosY() == top;
        }
    }

    static void longChart(int width, int height) throws Exception {
        CFG.GAME_WIDTH = width;
        CFG.GAME_HEIGHT = height;
        CFG.LANDSCAPE = width > height;
        setup();
        open(new Menu_InGame_FlagAction_Bot_Left());
        int distance = chart(88);
        assert panel.getPosX() >= 0 && panel.getPosX() + panel.getWidth() <= width;
        assert panel.getPosY() >= 0 && panel.getPosY() + panel.getHeight() <= height;
        assert distance > 0 && inView(0);
        edges();
        roundTrip(distance, false);
        roundTrip(distance, true);
        assert CFG.game.active == 88 && chart(88) == distance;
        System.out.println(width + "x" + height + " seen=" + panel.getMenuElementsSize() + " px=" + distance);
    }

    static void roundTrip(int distance, boolean fast) {
        int size = panel.getMenuElementsSize();
        int top = panel.getPosY(), height = panel.getHeight();
        for (int direction : new int[]{-1, 1}) {
            int limit = direction < 0 ? top - distance : top;
            int next = direction < 0 ? 0 : size - 1;
            for (int drags = 0; ; drags++) {
                while (next >= 0 && next < size) {
                    MenuElement row = panel.getMenuElement(next);
                    int y = panel.getMenuPosY() - top + row.getPosY();
                    if (fast) {
                        if (!row.getIsInView() || y >= height || y + row.getHeight() <= 0) break;
                    } else if (!inView(next)) break;
                    next -= direction;
                }
                int old = panel.getMenuPosY();
                if (old == limit) break;
                if (fast) gesture(direction);
                else {
                    // A fast flick including inertia can skip the fully visible interval
                    // of a 30px heading in the 138px viewport (111px travel vs 108px).
                    gestureAt(panel.getPosX() + panel.getWidth() / 2,
                            top + height / 2 - direction * (height / 4), direction, height / 12);
                }
                assert direction * (panel.getMenuPosY() - old) > 0 && drags < size : next;
            }
            assert next == (direction < 0 ? size : -1) : "missed row " + next + " fast=" + fast;
            assert inView(direction < 0 ? size - 1 : 0);
            gestureAt(panel.getPosX() + 1, top + height - 1, 0, 0);
            gesture(direction);
            assert panel.getMenuPosY() == limit;
        }
    }

    static void unselected(int slot, int active) {
        CFG.PLAYER_TURNID = slot;
        CFG.game.active = active;
        open(new Menu_InGame_FlagAction_Bot_Left());
        assert chart(0) == -1 && !panel.getScrollableY() && inView(0);
        edges();
        assert CFG.PLAYER_TURNID == slot && CFG.game.active == active;
    }

    public static void main(String[] args) throws Exception {
        prepare();
        longChart(720, 360);
        longChart(640, 320);
        longChart(480, 270);
        longChart(360, 720);
        open(new Observed());
        gesture(0);
        gesture(-1);
        assert !inView(0);
        // End the previous touch before replacing the long chart with a shorter one.
        manager.resetMobileHover();
        panel.setVisible(false);
        manager.getActiveMenu().set(0, null);
        panel = null;
        CFG.game.active = 314;
        open(new Menu_InGame_FlagAction_Bot_Left());
        chart(314);
        assert inView(0) && inView(1);
        otherMenu();

        unselected(-1, 88);
        unselected(1, 88);
        unselected(0, CFG.game.size);
        unselected(0, 0);
        Civilization saved = CFG.game.civs[1];
        CFG.game.civs[1] = new Civilization(0);
        unselected(0, 1);
        CFG.game.civs[1] = saved;
        CFG.game.active = 88;
        open(new Menu_InGame_FlagAction_Bot_Left());
        chart(88);
        CFG.game.size = 1;
        CFG.game.active = 0;
        open(new Menu_InGame_FlagAction_Bot_Left());
        assert !panel.getScrollableY();
        if (!text(0).contains("没有可操作的国家")) assert chart(0) == -1;
        CFG.SPECTATOR_MODE = false;
        CFG.game.active = 88;
        CFG.game.size = 315;
        Menu_InGame_CivilizationView.iCivID = 2;
        open(new Menu_InGame_FlagAction_Bot_Left());
        assert text(0).contains("决议只对本国可用");
        otherMenu();
    }
}
