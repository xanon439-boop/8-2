package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

final class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static boolean LOGS;
    static boolean SPECTATOR_MODE;
    static int PLAYER_TURNID;

    static void exceptionStack(Throwable failure) {
        throw new AssertionError(failure);
    }
}

class AoCMap {
    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    int getMapScale(int id) { return 1; }
    String getMapTag(int id) { return "Earth"; }
    String getFile_ActiveMap_Path() { return "Earth/"; }
}

public final class OpeningEconomyCases {
    private static final int OWNER = 1;
    private static final int CHROMIUM = 5;

    private static Game world(int... shifts) throws Exception {
        var fixture = new TradeFixture.Fixture(41, 0, 0, 0, 0, 0, 0f, 0f);
        Game game = fixture.game;
        TradeFixture.set(game.getCiv(OWNER), "iCivID", OWNER);
        var provinces = new java.util.ArrayList<Province>();
        for (int id = 0; id < shifts.length; id++) {
            int shift = shifts[id];
            var province = TradeFixture.allocate(Province.class);
            TradeFixture.set(province, "iProvinceID", id);
            TradeFixture.set(province, "iPointsSize", 3);
            TradeFixture.set(province, "lPointsX", List.of((short) shift, (short) (shift + 3), (short) shift));
            TradeFixture.set(province, "lPointsY", List.of((short) 0, (short) 0, (short) 3));
            province.saveProvinceData = new Save_Provinces_GameData();
            province.saveProvinceData.wastelandLevel = -1;
            province.saveProvinceData.fDevelopmentLevel = 0.5f;
            var army = TradeFixture.allocate(Province_Army.class);
            army.setCivID(OWNER);
            TradeFixture.set(province.saveProvinceData, "iTrueOwnerOfProvince", OWNER);
            TradeFixture.set(province.saveProvinceData, "lArmies", List.of(army));
            provinces.add(province);
        }
        TradeFixture.set(game, "lProvinces", provinces);
        TradeFixture.set(game, "iProvincesSize", provinces.size());
        TradeFixture.set(game, "isProvinceLoading", new AtomicBoolean());
        TradeFixture.set(game, "isProvinceLoading2", new AtomicBoolean());
        Game_Calendar.TURN_ID = 41;
        return game;
    }

    private static int[] chromium(int amount) {
        return new int[]{0, 0, 0, 0, 0, amount};
    }

    private static Scenario_GameData opening(Game game, int encoded, boolean haveBase) throws Exception {
        var source = TradeFixture.allocate(Scenario_GameData.class);
        source.depositsMapKey = ResourceDeposits.mapKey(game) + ":shape-" + ResourceDeposits.stableGeometry(game)
                + "|0:" + ResourceDeposits.depositShape(game, 0);
        source.resourceDeposits = haveBase ? new LinkedHashMap<>(Map.of(0, chromium(3))) : null;
        source.resourceEdits148 = new LinkedHashMap<>(Map.of(0, chromium(encoded)));
        return source;
    }

    private static int amount(Map<?, ?> rows) {
        return rows == null ? 0 : ResourceDeposits.at((int[]) rows.get(0), CHROMIUM);
    }

    private static void live(Game game, int raw, String note) {
        TradeFixture.equal(ResourceDeposits.amount(game, 0, CHROMIUM), raw * 5, note);
        TradeFixture.check(!game.resourceRestorePending && !game.resourceReviewRequired, note + " map must be ready");
    }

    static <T> T roundTrip(T value, Class<T> type) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ObjectOutputStream(bytes)) { out.writeObject(value); }
        try (var in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return type.cast(in.readObject());
        }
    }

    private static Scenario_GameData capture() throws Exception {
        var target = TradeFixture.allocate(Scenario_GameData.class);
        ResourceDeposits.capture(target);
        return roundTrip(target, Scenario_GameData.class);
    }

    private static void scenarioEdits() throws Exception {
        Game game = world(0);
        var input = opening(game, -10, true);
        TradeFixture.check(ResourceDeposits.readSurvey(input) == null, "source must lack separate survey");
        ResourceDeposits.restoreScenario(input);
        live(game, 9, "same-map authored override");
        var retained = capture();
        TradeFixture.equal(amount(retained.resourceDeposits), 3, "native resave keeps original");
        TradeFixture.equal(amount(retained.resourceEdits148), -10, "native resave retains explicit overlay");
        TradeFixture.check(ResourceDeposits.readSurvey(retained) != null, "verified cover records keep their geometry");
        game = world(0);
        ResourceDeposits.restoreScenario(retained);
        live(game, 9, "native resave reload");
        retained.resourceEdits148.clear();
        game = world(0);
        ResourceDeposits.restoreScenario(retained);
        live(game, 3, "removing overlay recovers original");

        ResourceDeposits.restoreScenario(opening(game, 9, true));
        live(game, 9, "old positive compatible override");
        ResourceDeposits.restoreScenario(opening(game, -10, false));
        live(game, 9, "override-only signed scenario");
        ResourceDeposits.restoreScenario(opening(game, -1, true));
        live(game, 0, "explicit zero overrides a positive base");
        var zero = capture();
        TradeFixture.equal(amount(zero.resourceDeposits), 3, "zero does not erase base");
        TradeFixture.equal(amount(zero.resourceEdits148), -1, "zero must stay explicit");
        TradeFixture.check(zero.depositsMapKey.contains("|0:"), "deleted effective row retains base fingerprint");
        System.out.println("PASS same-map absolute/positive/zero/override-only forms, native resave and clear");
    }

    private static void nativeEditor() throws Exception {
        Game game = world(0);
        var source = opening(game, -10, true);
        ((int[]) source.resourceEdits148.get(0))[0] = -1;
        ResourceDeposits.restoreScenario(source);
        live(game, 9, "native editor opening");
        int[] province = {0};
        TradeFixture.check(ResourceDeposits.set(game, province, CHROMIUM, 4), "direct edit");
        live(game, 4, "direct edit invalidates effective cache");
        TradeFixture.check(ResourceDeposits.restoreCells(game, province, CHROMIUM, new int[]{9}), "native undo");
        live(game, 9, "native undo restores overlay");
        var desired = ResourceDeposits.draft(game, false);
        desired.put(0, chromium(3));
        TradeFixture.check(ResourceDeposits.replace(game, desired, ResourceDeposits.revision), "native draft apply");
        live(game, 3, "native draft clears overlay at original value");
        var captured = capture();
        TradeFixture.equal(amount(captured.resourceEdits148), 0, "native draft clear survives capture");
        TradeFixture.equal(((int[]) captured.resourceEdits148.get(0))[0], -1,
                "a different resource's explicit zero survives native editing");
        System.out.println("PASS direct edit, effective cache, undo and native draft overlay");
    }

    private static void foreignGeometry() throws Exception {
        var source = opening(world(0), -10, true);
        Game game = world(120);
        ResourceDeposits.restoreScenario(source);
        TradeFixture.check(game.resourceRestorePending, "unmatched layout must go through review");
        TradeFixture.check(ResourceDeposits.amount(game, 0, CHROMIUM) != 45,
                "unverified overlay leaked to a relocated province");
        TradeFixture.check(game.resourceRestorePending, "unmatched geometry must remain in review");
        var retained = capture();
        TradeFixture.equal(amount(retained.resourceDeposits), 3, "review retains original raw rows");
        TradeFixture.equal(amount(retained.resourceEdits148), -10, "review retains raw overrides");
        source.depositsMapKey = null;
        game = world(0);
        ResourceDeposits.restoreScenario(source);
        TradeFixture.check(ResourceDeposits.amount(game, 0, CHROMIUM) != 45 && game.resourceRestorePending,
                "unsigned edited source must not receive a synthesized proof");
        System.out.println("PASS changed or unsigned geography stays in review and retains both source tables");
    }

    @SuppressWarnings("unchecked")
    private static void verifiedMigration() throws Exception {
        Game game = world(0, 50);
        var source = opening(game, -10, true);
        var recorded = ResourceDeposits.survey(game);
        recorded.shape = ResourceDeposits.stableGeometry(game);
        recorded.shapes.put(0, ResourceDeposits.depositShape(game, 0));
        ResourceDeposits.writeSurvey(source, recorded);
        game = world(0, 120);
        ResourceDeposits.restoreScenario(source);
        live(game, 9, "changed map with unchanged, separately proven resource province");
        var migrated = capture();
        TradeFixture.equal(amount(migrated.resourceDeposits), 3, "migration keeps original raw rows");
        TradeFixture.equal(amount(migrated.resourceEdits148), -10, "migration keeps verified override");
        System.out.println("PASS migrated unchanged province is verified without flattening original and override");
    }

    private static void surveyOnlyOpening() throws Exception {
        Game game = world(0);
        var source = opening(game, -10, true);
        var survey = ResourceDeposits.survey(game);
        survey.shape = ResourceDeposits.stableGeometry(game);
        ResourceDeposits.writeSurvey(source, survey);
        source.depositsMapKey = null;
        ResourceDeposits.restoreScenario(source);
        live(game, 9, "older native file with only matching survey evidence");
        System.out.println("PASS old native file with its own matching survey evidence");
    }

    private static void makeLegacy(Path file) throws Exception {
        Game game = world(0);
        ResourceDeposits.restoreScenario(opening(game, 9, true));
        var full = TradeFixture.allocate(Save_GameData.class);
        var split = TradeFixture.allocate(Save_GameData_1.class);
        ResourceDeposits.save(full);
        ResourceDeposits.save(split);
        var country = new IndustryRules.Country();
        var site = new IndustryRules.Site(0, OWNER);
        TradeFixture.set(site, "slots", 16);
        TradeFixture.set(site, "slotBase292", 11);
        country.sites.put(0, site);
        try (var out = new ObjectOutputStream(new FileOutputStream(file.toFile()))) {
            out.writeObject(full);
            out.writeObject(split);
            out.writeObject(country);
        }
    }

    private static void saveStreams(Save_GameData oldFull, Save_GameData_1 oldSplit) throws Exception {
        Game game = world(0);
        ResourceDeposits.restore(game, oldFull);
        live(game, 9, "old full header");
        game = world(0);
        ResourceDeposits.restore(game, oldSplit);
        live(game, 9, "old split header");

        var full = TradeFixture.allocate(Save_GameData.class);
        var split = TradeFixture.allocate(Save_GameData_1.class);
        ResourceDeposits.save(full);
        ResourceDeposits.save(split);
        full = roundTrip(full, Save_GameData.class);
        split = roundTrip(split, Save_GameData_1.class);
        TradeFixture.equal(amount(full.resourceDeposits), 3, "full save base");
        TradeFixture.equal(amount(full.resourceEdits148), -10, "full save overlay");
        TradeFixture.equal(amount(split.resourceDeposits), 3, "split save base");
        TradeFixture.equal(amount(split.resourceEdits148), -10, "split save overlay");
        game = world(0);
        ResourceDeposits.restore(game, full);
        live(game, 9, "new full header");
        game = world(0);
        ResourceDeposits.restore(game, split);
        live(game, 9, "new split header");
        System.out.println("PASS old published full/split streams and both new header round trips");
    }

    private static void industry(IndustryRules.Country historical) throws Exception {
        Game game = world(0);
        Civilization civ = game.getCiv(OWNER);
        TradeFixture.set(civ, "iCivID", OWNER);
        TradeFixture.set(civ.civGameData, "iCapitalProvinceID", 0);
        var authored = new ScenarioSetup.Data();
        authored.industry = new IndustryRules.Country();
        var low = new IndustryRules.Site(0, OWNER);
        TradeFixture.set(low, "slots", 2);
        TradeFixture.set(low, "slotBase292", 2); // Studio 1.16 output before the consumer fix.
        authored.industry.sites.put(0, low);
        IndustryRules.apply(authored, civ);
        var active = (IndustryRules.Site) civ.civGameData.industry.sites.get(0);
        Class<?> opening = Class.forName("age.of.civilizations2.jakowski.lukasz.OpeningEconomy399s6");
        TradeFixture.method(opening, "initializeOpeningSlots", Game.class).invoke(null, game);
        var baseline = active.getClass().getDeclaredField("slotBase292");
        baseline.setAccessible(true);
        TradeFixture.equal(baseline.getInt(active), 12, "natural opening baseline is set before first work");
        Class<?> plan = Class.forName("age.of.civilizations2.jakowski.lukasz.IndustrialPlan291");
        var beforeWork = TradeFixture.method(plan, "beforeWork", int.class, List.class);
        beforeWork.invoke(null, OWNER, List.of(active));
        TradeFixture.equal(active.slots, 2, "first industrial work preserves author slots");
        game.getProvince(0).saveProvinceData.fDevelopmentLevel = 0.625f;
        beforeWork.invoke(null, OWNER, List.of(active));
        TradeFixture.equal(active.slots, 3, "natural growth adds one slot");
        TradeFixture.equal(low.slots, 2, "opening cannot mutate original scene record");

        game.getProvince(0).saveProvinceData.fDevelopmentLevel = 0.5f;
        civ.civGameData.industry = historical;
        var prior = (IndustryRules.Site) historical.sites.get(0);
        beforeWork.invoke(null, OWNER, List.of(prior));
        TradeFixture.equal(prior.slots, 17, "old save keeps its accumulated natural growth baseline");
        System.out.println("PASS authored slots retain their initial value and grow; old baseline survives reading");
    }

    public static void main(String[] args) throws Exception {
        Path legacy = Paths.get(args[1]);
        if (args[0].equals("write")) {
            makeLegacy(legacy);
            return;
        }
        scenarioEdits();
        nativeEditor();
        foreignGeometry();
        verifiedMigration();
        try (var in = new ObjectInputStream(new FileInputStream(legacy.toFile()))) {
            saveStreams((Save_GameData) in.readObject(), (Save_GameData_1) in.readObject());
            industry((IndustryRules.Country) in.readObject());
        }
        surveyOnlyOpening();
    }
}
