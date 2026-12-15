package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Only replace the game shell. Use the real s19 industry, construction and trade records.
class CFG { static Game game; }
class Game {
    Civilization[] countries = {null, new Civilization(), new Civilization()};
    Province province = new Province();
    int getCivsSize() { return countries.length; }
    Civilization getCiv(int i) { return countries[i]; }
    int getProvincesSize() { return 1; }
    Province getProvince(int i) { return province; }
}
class Civilization {
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    long iBudget = -78, iIncomeProduction = 56, iIncomeTaxation = 137,
            iAdministrationCosts = 25, iMilitaryUpkeep_Total = 27;
    int getNumOfProvinces() { return 1; }
    int getProvinceID(int i) { return 0; }
}
class Province {
    Save_Provinces_GameData saveProvinceData;
    float iIncome_Taxation = 1.5f, iIncome_Production, iAdministrationCost;
    String getName() { return "本土"; }
}
class SlotRules292 { static int defaultSlots(int province, int controller) { return 8; } }
class Game_Calendar { static int currentTurn() { return 2; } }

@SuppressWarnings("unchecked")
public class ObserverEconomyProbe {
    private static String read(int civ, int tab) {
        List<String> rows = new ArrayList<>();
        ObserverEconomy399s20.rows(civ, tab, rows);
        String page = String.join("\n", rows);
        assert !page.contains("完成") && !page.contains("事件") && !page.contains("null");
        return page;
    }

    private static byte[] snapshot(Object... records) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) { out.writeObject(records); }
        return bytes.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        assert read(1, 3).contains("未记录");
        CFG.game = new Game();
        Save_Civ_GameData one = CFG.game.getCiv(1).civGameData;
        Save_Civ_GameData two = CFG.game.getCiv(2).civGameData;
        one.industry = null;
        assert read(1, 4).contains("未记录") && one.industry == null;
        IndustryRules$Country x = one.industry = new IndustryRules$Country();
        two.industry = new IndustryRules$Country();
        two.industry.equipmentStock = null;
        two.industry.tradeIdentity = "贸易/2";
        two.sCivName = "乙国";
        one.iMoney = 88888;
        one.lConstructions = Collections.singletonList(new Construction_GameData_Fort(0, 7));
        x.equipmentStock = new double[]{100, 15.25};
        x.equipmentOutput = new double[]{20, 3, 1, 4, 2, 8};
        x.equipmentPriority = new int[]{2, 0, 1};
        x.rifleStock350 = new double[]{10, 30, 0, 0, 60};
        x.rifleOutput350 = new double[]{0, 4, 0, 0, 16};
        x.fieldSupplies234 = 4.2;
        x.stock = 249.8;
        x.fuel230 = new FuelLogistics$Usage();
        x.fuel230.turn = 99;
        x.fuel230.wanted = 7.2;
        x.fuel230.supplied = 2.3;
        x.materialStock148 = new int[]{147};
        x.materialStockTargets148 = new int[]{230};
        x.materialResult = new CampaignTrade$Result(99);
        x.materialResult.imports[0] = 14;
        x.materialResult.exports[0] = 5;
        x.materialOrders = Collections.singletonMap("a", new int[]{-3});
        x.materialOrderNames = Collections.singletonMap("a", "甲国");
        x.materialResult.deliveries.put("a", new int[]{14});
        x.materialResult.deliveries.put("贸易/2", new int[]{0, 17});
        x.materialPriority = Collections.singleton("a/0");
        x.refineryQueue340 = 2;
        x.refineryProgress340 = 6;
        x.persistedNaval = new NavalRules$SavedState();
        x.persistedNaval.dockProjects = Collections.singletonMap(88, 7);
        x.persistedNaval.dockWork = Collections.singletonMap(88, 65.5);
        x.sites = Collections.singletonMap(777, new IndustryRules$Site(777, 1));
        assert read(1, 3).contains("#777");
        IndustryRules.indexedGame = CFG.game;
        IndustryRules.INDEX.put(999, new IndustryRules$Site(999, 2));
        for (int i = 1; i <= 384; i++) {
            IndustryRules$Site site = new IndustryRules$Site(i, 1);
            IndustryRules$Factory f = new IndustryRules$Factory(true);
            f.product = 0;
            f.rifleLine350 = 5;
            f.health = 0.75;
            site.factories.add(f);
            site.job = new IndustryRules$Job(1, 1, 3, 0);
            site.job.progress = 79.5;
            site.job.requiredWork = 320;
            IndustryRules.INDEX.put(i, site);
        }
        byte[] before = snapshot(x, two.industry, one.lConstructions, IndustryRules.INDEX);
        String economy = read(1, 3);
        String production = read(1, 4);
        assert economy.contains("国库 88888") && economy.contains("预算 -78");
        assert economy.contains("民工 0 · 军工 384 · 受损 384");
        assert economy.contains("#384 · 新建军工 · 民工 3 · 进度 79.5/320");
        assert economy.contains("本土 #0 · 堡垒 · 余 7 回合");
        assert economy.contains("炼油厂排队 2 · 进度 6/10") && economy.contains("剩余工作量 65.5");
        assert economy.contains("钢铁 · 库存 147 · 目标 230") && economy.contains("进口 14 · 出口 5");
        assert economy.contains("订单 甲国 · 钢铁 3 批 · 优先 · 暂停") && economy.contains("到货 甲国 · 钢铁 14 份");
        assert economy.contains("到货 乙国 · 石油 17 份");
        assert !economy.contains("#777") && !economy.contains("#999");
        assert read(2, 3).contains("#999") && !read(2, 3).contains("#384");
        assert read(2, 4).contains("未记录") && two.industry.equipmentStock == null;
        assert production.contains("1.储备 2.现役补装 3.招募训练");
        assert production.contains("火炮 · 库存 15.25 · 产量 3");
        assert production.contains("突击步枪 IV · 库存 60 · 产量 16");
        assert production.contains("燃油储备 249.8") && production.contains("需求 7.2 · 供给 2.3");
        assert production.contains("#384 · 工厂 1 · 突击步枪 IV") && production.contains("完整度 75%");
        assert economy.equals(read(1, 3)) && production.equals(read(1, 4));
        assert Arrays.equals(before, snapshot(x, two.industry, one.lConstructions, IndustryRules.INDEX));
    }
}
