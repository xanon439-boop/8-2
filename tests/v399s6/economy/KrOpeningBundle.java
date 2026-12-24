package age.of.civilizations2.jakowski.lukasz;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.ObjectInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipFile;

final class KrOpeningBundle {
    private static final int CAPITAL = 2142;
    private static final int MINE = 46;
    private static final int CHROMIUM = 5;

    private static Object member(ZipFile zip, String name) throws Exception {
        var exact = zip.getEntry(name);
        if (exact == null) exact = zip.stream().filter(entry -> entry.getName().endsWith("/" + name))
                .findFirst().orElseThrow();
        try (var in = new ObjectInputStream(zip.getInputStream(exact))) { return in.readObject(); }
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        final Scenario_GameData authored;
        final List<Integer> owners;
        try (var input = new ZipFile(args[1]); var original = new ZipFile(args[2])) {
            authored = (Scenario_GameData) member(input, "kaissreich");
            var originalScenario = (Scenario_GameData) member(original, "kaissreich");
            TradeFixture.equal(((int[]) originalScenario.resourceDeposits.get(MINE))[CHROMIUM], 3,
                    "original resource in published KR");
            owners = ((Scenario_GameData_Province2) member(original, "kaissreich_PD")).getProvinceOwners();
        }
        TradeFixture.check(authored.getCivTag(0).equals("GER_保") && authored.getCivCapital(0) == CAPITAL,
                "KR saved nation identity changed");
        TradeFixture.check(owners.size() == 6596 && owners.get(MINE) == 1 && owners.get(CAPITAL) == 1,
                "KR source province ownership");
        var fixture = new TradeFixture.Fixture(1, 0, 0, 0, 0, 0, 0f, 0f);
        Game game = fixture.game;
        List<Province> provinces = new ArrayList<>(owners.size());
        try (var earth = new DataInputStream(new BufferedInputStream(new FileInputStream(args[0])))) {
            for (int id = 0; id < owners.size(); id++) {
                var province = TradeFixture.allocate(Province.class);
                boolean sea = earth.readBoolean();
                int points = earth.readInt();
                List<Short> x = new ArrayList<>(points + 1);
                List<Short> y = new ArrayList<>(points + 1);
                for (int point = 0; point < points; point++) {
                    x.add(earth.readShort());
                    y.add(earth.readShort());
                }
                if (!x.isEmpty()) {
                    x.add(x.get(x.size() - 1));
                    y.add(y.get(y.size() - 1));
                }
                TradeFixture.set(province, "iProvinceID", id);
                TradeFixture.set(province, "iPointsSize", x.size());
                TradeFixture.set(province, "lPointsX", x);
                TradeFixture.set(province, "lPointsY", y);
                TradeFixture.set(province, "seaProvince", sea);
                province.saveProvinceData = new Save_Provinces_GameData();
                province.saveProvinceData.wastelandLevel = -1;
                province.saveProvinceData.fDevelopmentLevel = 0.5f;
                var control = TradeFixture.allocate(Province_Army.class);
                control.setCivID(owners.get(id));
                TradeFixture.set(province.saveProvinceData, "iTrueOwnerOfProvince", owners.get(id));
                TradeFixture.set(province.saveProvinceData, "lArmies", List.of(control));
                provinces.add(province);
            }
            TradeFixture.equal(earth.read(), -1, "Earth fixture has exactly the native KR province count");
        }
        TradeFixture.set(game, "lProvinces", provinces);
        TradeFixture.set(game, "iProvincesSize", provinces.size());
        TradeFixture.set(game, "isProvinceLoading", new AtomicBoolean());
        TradeFixture.set(game, "isProvinceLoading2", new AtomicBoolean());
        String signature = ResourceDeposits.mapKey(game) + ":shape-" + ResourceDeposits.stableGeometry(game);
        TradeFixture.check(authored.depositsMapKey.startsWith(signature + "|"), "real Earth signature differs " + signature);
        System.out.println("PASS reconstructed 6596 native Earth provinces, signature " + signature);
        ResourceDeposits.restoreScenario(authored);
        int raw = ((int[]) authored.resourceDeposits.get(MINE))[CHROMIUM];
        TradeFixture.equal(raw, 3, "original resource in GUI export");
        TradeFixture.equal(ResourceDeposits.amount(game, MINE, CHROMIUM), 45, "GUI override uses real Earth geometry");
        var resaved = TradeFixture.allocate(Scenario_GameData.class);
        ResourceDeposits.capture(resaved);
        resaved = OpeningEconomyCases.roundTrip(resaved, Scenario_GameData.class);
        TradeFixture.equal(((int[]) resaved.resourceDeposits.get(MINE))[CHROMIUM], 3, "resave original restored resource");
        TradeFixture.equal(((int[]) resaved.resourceEdits148.get(MINE))[CHROMIUM], -10, "resave chromium overlay");
        ResourceDeposits.restoreScenario(resaved);
        TradeFixture.equal(ResourceDeposits.amount(game, MINE, CHROMIUM), 45, "GUI cover survives native serialized re-open");
        resaved.resourceEdits148.remove(MINE);
        ResourceDeposits.restoreScenario(resaved);
        TradeFixture.equal(ResourceDeposits.amount(game, MINE, CHROMIUM), 15, "GUI cover clear after native serialized re-open");

        Civilization civ = game.getCiv(1);
        TradeFixture.set(civ, "iCivID", 1);
        TradeFixture.set(civ.civGameData, "iCapitalProvinceID", CAPITAL);
        var industry = (ScenarioSetup.Data) authored.initialCountrySetup.get(0);
        IndustryRules.apply(industry, civ);
        TradeFixture.check(PoliticalPower.display(1).equals("150.0") && PoliticalPower.canAfford(1, 1500),
                "GUI authored political points");
        Class<?> opening = Class.forName("age.of.civilizations2.jakowski.lukasz.OpeningEconomy399s6");
        TradeFixture.method(opening, "initializeOpeningSlots", Game.class).invoke(null, game);
        var site = (IndustryRules.Site) civ.civGameData.industry.sites.get(CAPITAL);
        TradeFixture.equal(site.slots, 2, "GUI authored capital slots");
        var plan = Class.forName("age.of.civilizations2.jakowski.lukasz.IndustrialPlan291");
        TradeFixture.method(plan, "beforeWork", int.class, List.class).invoke(null, 1, List.of(site));
        TradeFixture.equal(site.slots, 2, "first industry phase keeps GUI authored slots");
        System.out.println("PASS signed Earth geometry, KR native GUI 150 PP, 2 slots, chromium 3 + 9 override and native capture");
    }
}
