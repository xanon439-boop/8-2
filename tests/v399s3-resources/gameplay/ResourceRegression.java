package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipFile;
import sun.misc.Unsafe;

public final class ResourceRegression {
    private static final int STEEL = 0;
    private static final Unsafe UNSAFE = unsafe();
    private static boolean fileAuthority;

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static <T> T allocate(Class<T> type) throws InstantiationException {
        return type.cast(UNSAFE.allocateInstance(type));
    }

    private static void field(Object instance, String name, Object value) throws ReflectiveOperationException {
        Field field = instance.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(instance, value);
    }

    private static Game map(int count) throws Exception {
        Game game = allocate(Game.class);
        List<Province> provinces = new ArrayList<>(count);
        for (int id = 0; id < count; id++) {
            Province province = allocate(Province.class);
            field(province, "iProvinceID", id);
            short x = (short) (4 * id);
            field(province, "iPointsSize", 3);
            field(province, "lPointsX", List.of(x, (short) (x + 3), (short) (x + 1)));
            field(province, "lPointsY", List.of((short) 0, (short) 0, (short) 3));
            Save_Provinces_GameData saved = allocate(Save_Provinces_GameData.class);
            saved.wastelandLevel = -1;
            Province_Army army = allocate(Province_Army.class);
            army.setCivID(1);
            field(saved, "lArmies", List.of(army));
            field(saved, "iTrueOwnerOfProvince", 1);
            province.saveProvinceData = saved;
            provinces.add(province);
        }
        field(game, "lProvinces", provinces);
        field(game, "iProvincesSize", count);
        field(game, "isProvinceLoading", new AtomicBoolean());
        field(game, "isProvinceLoading2", new AtomicBoolean());
        var gameScenarios = new Game_Scenarios();
        field(gameScenarios, "lScenarios_TagsList", List.of("kaissreich"));
        field(game, "gameScenarios", gameScenarios);
        CFG.game = game;
        return game;
    }

    private static Scenario_GameData readScenario(InputStream input) throws Exception {
        try (ObjectInputStream stream = new ObjectInputStream(input)) {
            return (Scenario_GameData) stream.readObject();
        }
    }

    private static Scenario_GameData readScenario(Path path) throws Exception {
        if (path.toString().endsWith(".zip")) {
            try (ZipFile zip = new ZipFile(path.toFile())) {
                var entry = zip.stream().filter(item -> item.getName().endsWith("/kaissreich") || item.getName().equals("kaissreich"))
                    .findFirst().orElseThrow();
                return readScenario(zip.getInputStream(entry));
            }
        }
        return readScenario(Files.newInputStream(path));
    }

    private static Scenario_GameData scenario(Map<Integer, int[]> values, String signature) throws Exception {
        Scenario_GameData scenario = allocate(Scenario_GameData.class);
        scenario.resourceDeposits = values;
        scenario.depositsMapKey = signature;
        return scenario;
    }

    private static Map<Integer, int[]> values(int id, int amount) {
        Map<Integer, int[]> values = new LinkedHashMap<>();
        values.put(id, new int[]{amount, 0, 0, 0, 0, 0});
        return values;
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static void pending(Game game, Scenario_GameData scenario, String description) {
        check(game.resourceRestorePending, description + " pending");
        check(game.resourceReviewRequired, description + " review");
        check(game.resourceDeposits.size() == scenario.resourceDeposits.size(), description + " retained raw deposits");
        check(game.resourceMapSignature.equals(scenario.depositsMapKey), description + " retained source signature");
        check(ResourceYield.perTurn(game).isEmpty(), description + " zero base production");
        check(Res340.yield(game).isEmpty(), description + " zero trade production before refineries");
    }

    private static Game newGame(Scenario_GameData scenario, int count) throws Exception {
        Game game = map(count);
        ResourceDeposits.clearForScenario(game);
        HubSupply.restore(scenario);
        ResourceDeposits.seed(game);
        return game;
    }

    private static Save_GameData legacySave(Scenario_GameData scenario) throws Exception {
        Save_GameData save = allocate(Save_GameData.class);
        save.resourceDeposits = scenario.resourceDeposits;
        save.resourceMapSignature = scenario.depositsMapKey;
        save.resourceEdits148 = scenario.resourceEdits148;
        return save;
    }

    private static Save_GameData_1 splitSave(Scenario_GameData scenario) throws Exception {
        Save_GameData_1 save = allocate(Save_GameData_1.class);
        save.resourceDeposits = scenario.resourceDeposits;
        save.resourceMapSignature = scenario.depositsMapKey;
        save.resourceEdits148 = scenario.resourceEdits148;
        return save;
    }

    private static void load(Game game, Save_GameData save) {
        DiplomaticIntel.restoreSeed(game, save);
        ResourceDeposits.restore(game, save);
        ResourceDeposits.seed(game);
    }

    private static void load(Game game, Save_GameData_1 save) {
        DiplomaticIntel.restoreSeed(game, save);
        ResourceDeposits.restore(game, save);
        ResourceDeposits.seed(game);
    }

    private static void store(Save_GameData save) {
        DiplomaticIntel.save(save);
        ResourceDeposits.save(save);
    }

    private static void store(Save_GameData_1 save) {
        DiplomaticIntel.save(save);
        ResourceDeposits.save(save);
    }

    private static void checkYield(Game game, int id, int amount, String description) {
        check(!game.resourceRestorePending && !game.resourceReviewRequired, description + " ready");
        int[] expected = {amount * 5, 0, 0, 0, 0, 0};
        check(Arrays.equals(ResourceYield.perTurn(game).get(id), expected), description + " map/details production");
        check(Arrays.equals((int[]) Res340.yield(game).get(id), expected), description + " trade production");
    }

    private static void visible(Game game, int id, int[] expected) throws Exception {
        var refresh = ResourceMap.class.getDeclaredMethod("refreshValues", Game.class, int.class, boolean.class);
        refresh.setAccessible(true);
        refresh.invoke(null, game, id, true);
        var resourceAmounts = ResourceMap.class.getDeclaredField("detailAmounts399s");
        resourceAmounts.setAccessible(true);
        check(Arrays.equals((int[]) resourceAmounts.get(null), expected), "six actual resource-view UI values");

        var detail = ProvinceResources279.class.getDeclaredMethod("update", int.class);
        detail.setAccessible(true);
        detail.invoke(null, id);
        List<String> fields = List.of("steel", "oil", "rubber");
        for (int index = 0; index < fields.size(); ++index) {
            var amount = ProvinceResources279.class.getDeclaredField(fields.get(index));
            amount.setAccessible(true);
            check(amount.getInt(null) == expected[index], "actual province detail " + fields.get(index));
        }
    }

    private static void statistics(Game game, int capital, int[] expected) throws Exception {
        Civilization neutral = allocate(Civilization.class);
        neutral.civGameData = allocate(Save_Civ_GameData.class);
        Civilization owner = allocate(Civilization.class);
        owner.civGameData = allocate(Save_Civ_GameData.class);
        field(owner.civGameData, "iCapitalProvinceID", capital);
        field(owner, "lProvinces", List.of(capital));
        field(owner, "iNumOfProvinces", 1);
        field(game, "lCivs", List.of(neutral, owner));
        field(game, "iCivsSize", 2);
        var result = CampaignTrade.productionEstimate(1);
        int[] domestic = Arrays.stream(expected).map(amount -> amount / 2).toArray();
        check(result != null && Arrays.equals(result.domestic, domestic), "actual trade domestic production " + Arrays.toString(result.domestic) + " expected " + Arrays.toString(domestic));
    }

    private static void table(Game game, Map<Integer, int[]> expected, String description) {
        Map<Integer, int[]> resources = ResourceYield.perTurn(game);
        Map<?, ?> trade = Res340.yield(game);
        check(resources.keySet().equals(expected.keySet()), description + " map/details keys, actual " + resources.size());
        check(trade.keySet().equals(expected.keySet()), description + " trade keys, actual " + trade.size());
        for (var entry : expected.entrySet()) {
            int id = entry.getKey();
            int[] production = Arrays.stream(entry.getValue()).map(amount -> amount * 5).toArray();
            check(Arrays.equals(resources.get(id), production), description + " exact map/details production at " + id);
            check(Arrays.equals((int[]) trade.get(id), production), description + " exact trade production at " + id);
        }
    }

    private static <T> T roundTrip(T value, Class<T> type) throws Exception {
        var data = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(data)) {
            output.writeObject(value);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(data.toByteArray()))) {
            return type.cast(input.readObject());
        }
    }

    private static void expectedLegacy(Game game, Scenario_GameData source, boolean fixed, String description) {
        if (!fixed || fileAuthority) {
            pending(game, source, description);
            return;
        }
        table(game, source.resourceDeposits, description);
        check(!game.resourceRestorePending && !game.resourceReviewRequired, description + " complete migration");
    }

    private static void explicitLegacyReview(Game game, Scenario_GameData source) throws Exception {
        pending(game, source, "cross-layout old save before explicit review");
        var migration = Class.forName("age.of.civilizations2.jakowski.lukasz.ResourceMigration399s");
        var suggest = migration.getDeclaredMethod("suggested", Game.class, int.class, int.class);
        suggest.setAccessible(true);
        int changed = 34;
        check(!((Boolean) suggest.invoke(null, game, changed, changed)), "missing external pairing file should not suggest changed geometry");
        var invalidate = migration.getDeclaredMethod("invalidate");
        invalidate.setAccessible(true);
        invalidate.invoke(null);
        var kind = com.badlogic.gdx.Files.class;
        Path file = Path.of(System.getProperty("kr.migration.file"));
        int[] reads = {0};
        Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(kind.getClassLoader(), new Class<?>[] {kind},
                (proxy, method, args) -> {
                    check(method.getName().equals("internal") && args[0].equals("frontline/migration/earth-resource-pairs.tsv"),
                            "migration uses only the explicit geometry pairing asset");
                    reads[0]++;
                    return new FileHandle(file.toFile());
                });
        table(game, Map.of(), "no migration before opening resource review");
        check(reads[0] == 0, "ordinary resource display read the external migration asset");
        var geometry = ResourceDeposits.class.getDeclaredMethod("geometryKey", Game.class, int.class);
        geometry.setAccessible(true);
        var type = Class.forName(ResourceDeposits.class.getName() + "$LegacyReview");
        var constructor = type.getDeclaredConstructor(Game.class, Map.class, Map.class, String.class, int.class, Runnable.class);
        constructor.setAccessible(true);
        Map<Integer, int[]> original = game.resourceDeposits;
        var review = constructor.newInstance(game, original, new LinkedHashMap<>(original), geometry.invoke(null, game, 1), 0, null);
        var target = type.getDeclaredField("target");
        target.setAccessible(true);
        var suggested = (Map<?, ?>) target.get(review);
        check(suggested.size() == original.size() && suggested.get(changed).equals(changed), "every verified row is offered with the correct destination");
        check(reads[0] == 1, "explicit review should read the migration asset once");
        table(game, Map.of(), "opening review leaves all old rows unapplied");
        var apply = type.getDeclaredMethod("apply", int.class);
        apply.setAccessible(true);
        apply.invoke(review, 0);
        table(game, source.resourceDeposits, "confirmed external geometry pairs preserve all original amounts");
        check(!game.resourceRestorePending && !game.resourceReviewRequired, "all cross-layout save rows confirmed");
        Gdx.files = null;
    }

    private static void reviewedSaves(Game game, Scenario_GameData legacy, boolean fixed) throws Exception {
        String directory = System.getenv("ROUNDTRIP_DIR");
        if (directory == null || directory.isEmpty()) return;
        Path single = Path.of(directory, "pending-save.bin");
        Path split = Path.of(directory, "pending-split-1.bin");
        if (!fixed) {
            Files.createDirectories(single.getParent());
            var legacySave = allocate(Save_GameData.class);
            var splitSave = allocate(Save_GameData_1.class);
            store(legacySave);
            store(splitSave);
            check(legacy.depositsMapKey.equals(legacySave.resourceMapSignature), "pending monolithic save preserved original signature");
            check(legacy.depositsMapKey.equals(splitSave.resourceMapSignature), "pending split save preserved original signature");
            try (var output = new ObjectOutputStream(Files.newOutputStream(single))) {
                output.writeObject(legacySave);
            }
            try (var output = new ObjectOutputStream(Files.newOutputStream(split))) {
                output.writeObject(splitSave);
            }
            return;
        }
        game = map(6596);
        try (var input = new ObjectInputStream(Files.newInputStream(single))) {
            load(game, (Save_GameData) input.readObject());
        }
        if (fileAuthority) explicitLegacyReview(game, legacy);
        else expectedLegacy(game, legacy, true, "pending monolithic save written by baseline DEX");
        game = map(6596);
        try (var input = new ObjectInputStream(Files.newInputStream(split))) {
            load(game, (Save_GameData_1) input.readObject());
        }
        if (fileAuthority) explicitLegacyReview(game, legacy);
        else expectedLegacy(game, legacy, true, "pending split save written by baseline DEX");
        System.out.println(fileAuthority
                ? "Both pending save formats imported all 406 original rows only after explicit resource review."
                : "Both actual pending save forms written by the baseline DEX restored all 406 rows.");
    }

    private static void bundledCases(Scenario_GameData legacy, Scenario_GameData authored, boolean fixed) throws Exception {
        check(legacy.depositsMapKey.startsWith("Earth:4397:shape-334f2fdc239896c8"), "available legacy data identity");
        check(authored.depositsMapKey.startsWith("Earth:6596:shape-afe27708bf02fd6"), "available author data identity");
        check(authored.resourceDeposits.size() == 406, "available author deposit coverage");
        check(authored.resourceDeposits.keySet().equals(legacy.resourceDeposits.keySet()), "author and legacy exact province IDs");
        for (var entry : ((Map<Integer, int[]>) authored.resourceDeposits).entrySet()) {
            check(Arrays.equals(entry.getValue(), (int[]) legacy.resourceDeposits.get(entry.getKey())), "unchanged authored values at " + entry.getKey());
        }

        FixtureGeometry.use(legacy.depositsMapKey);
        check(FixtureGeometry.signedProvinceCount() == 406, "legacy fixture signature coverage");
        Game game = newGame(legacy, 4397);
        table(game, legacy.resourceDeposits, "same original Earth legacy scenario");

        check(ResourceDeposits.set(game, new int[]{3944}, STEEL, 17), "actual manual edit on 4397");
        var legacyEditedSave = allocate(Save_GameData_1.class);
        store(legacyEditedSave);
        check(((int[]) legacyEditedSave.resourceDeposits.get(3944))[STEEL] == 17, "true saved manual edit present");
        if (fileAuthority) {
            game = map(4397);
            load(game, roundTrip(legacySave(authored), Save_GameData.class));
            explicitLegacyReview(game, authored);
        }

        FixtureGeometry.use(authored.depositsMapKey);
        check(FixtureGeometry.signedProvinceCount() == 406, "author fixture signature coverage");
        game = newGame(authored, 6596);
        table(game, authored.resourceDeposits, "author scenario on its signed map");
        check(!game.resourceRestorePending && !game.resourceReviewRequired, "author scenario never pending");
        int[] sample = (int[]) authored.resourceDeposits.get(3944);
        check(sample[1] == 220, "author sample oil input");
        int[] expectedSample = Arrays.stream(sample).map(amount -> amount * 5).toArray();
        visible(game, 3944, expectedSample);
        statistics(game, 3944, expectedSample);

        game = newGame(legacy, 6596);
        expectedLegacy(game, legacy, fixed, "legacy scenario on expanded Earth");
        visible(game, 3944, fixed && !fileAuthority ? expectedSample : new int[6]);
        reviewedSaves(game, legacy, fixed);
        CFG.game = game;
        statistics(game, 3944, fixed && !fileAuthority ? expectedSample : new int[6]);
        game = map(6596);
        load(game, roundTrip(legacySave(legacy), Save_GameData.class));
        expectedLegacy(game, legacy, fixed, "legacy monolithic save on expanded Earth");
        game = map(6596);
        load(game, roundTrip(splitSave(legacy), Save_GameData_1.class));
        expectedLegacy(game, legacy, fixed, "legacy split save on expanded Earth");

        game = map(6596);
        load(game, roundTrip(legacyEditedSave, Save_GameData_1.class));
        if (fileAuthority) {
            var saved = scenario(legacyEditedSave.resourceDeposits, legacyEditedSave.resourceMapSignature);
            explicitLegacyReview(game, saved);
            check(((int[]) ResourceYield.perTurn(game).get(3944))[STEEL] == 85, "confirmed 4397 saved edit remains effective on 6596");
        } else if (fixed) {
            check(((int[]) ResourceYield.perTurn(game).get(3944))[STEEL] == 85, "actual 4397 saved edit remains effective on 6596");
            check(ResourceYield.perTurn(game).size() == 406, "actual edit migration preserves unchanged provinces");
        } else {
            var saved = scenario(legacyEditedSave.resourceDeposits, legacyEditedSave.resourceMapSignature);
            pending(game, saved, "actual old edited save on expanded Earth");
        }

        var editedValues = new LinkedHashMap<>(legacy.resourceDeposits);
        editedValues.put(3944, new int[]{0, 7, 4, 0, 0, 2});
        editedValues.remove(2956);
        var edited = scenario(editedValues, legacy.depositsMapKey);
        game = newGame(edited, 6596);
        expectedLegacy(game, edited, fixed, "legacy custom values and removed province");
        var empty = scenario(new LinkedHashMap<>(), legacy.depositsMapKey);
        game = newGame(empty, 6596);
        expectedLegacy(game, empty, fixed, "legacy explicitly empty scenario");
        game = newGame(scenario(null, null), 6596);
        table(game, Map.of(), "unsigned absent table never refilled");
        if (fileAuthority) {
            game = newGame(scenario(new LinkedHashMap<>(), null), 6596);
            table(game, Map.of(), "valid empty selected source never refilled");
            check(!game.resourceRestorePending && !game.resourceReviewRequired, "unsigned explicit empty table is usable");
            game = newGame(scenario(editedValues, authored.depositsMapKey), 6596);
            table(game, editedValues, "signed custom selected source preserves zero amounts and removed provinces");
            game = newGame(scenario(editedValues, null), 6596);
            table(game, editedValues, "unsigned custom selected source preserves zero amounts and removed provinces");
        }

        var mixedValues = new LinkedHashMap<>(legacy.resourceDeposits);
        mixedValues.put(6590, new int[]{0, 0, 123, 0, 0, 0});
        var mixed = scenario(mixedValues, legacy.depositsMapKey);
        game = newGame(mixed, 6596);
        if (fixed && !fileAuthority) {
            table(game, legacy.resourceDeposits, "proved rows retained in mixed table");
            check(game.resourceRestorePending && game.resourceReviewRequired, "mixed table review remains");
            check(Arrays.equals((int[]) game.resourceDeposits.get(6590), (int[]) mixedValues.get(6590)), "unproved row remains in original");

            var mixedSave = allocate(Save_GameData_1.class);
            store(mixedSave);
            check(mixedSave.resourceDeposits.size() == 407 && mixedSave.resourceDeposits.containsKey(6590), "unproved row persisted");
            game = map(6596);
            load(game, roundTrip(mixedSave, Save_GameData_1.class));
            table(game, legacy.resourceDeposits, "proved mixed-save rows survive subsequent reload");
            check(game.resourceRestorePending && game.resourceReviewRequired && game.resourceDeposits.containsKey(6590), "unproved row stays reviewable after reload");
        } else {
            pending(game, mixed, "legacy mixed scenario on expanded Earth");
        }

        var alien = scenario(legacy.resourceDeposits, legacy.depositsMapKey.replace("Earth:", "Alien:"));
        game = newGame(alien, 6596);
        pending(game, alien, "unknown source map");
        FixtureGeometry.use(authored.depositsMapKey.replace("afe27708bf02fd6", "00027708bf02fd6"));
        game = newGame(legacy, 6596);
        pending(game, legacy, "unknown target geometry");
        FixtureGeometry.use(null);
        game = newGame(authored, 6596);
        pending(game, authored, "author scenario on synthetic same-count geometry");

        String result = fileAuthority ? "Verified both authored layouts and explicit old-save review in both directions"
                : fixed ? "Verified historical automatic migration" : "Reproduced historical zero yield";
        System.out.printf("%s, with all %d real rows, empty/custom/mixed data and mismatched map controls%n",
                result, legacy.resourceDeposits.size());
    }

    public static void main(String[] args) throws Exception {
        Scenario_GameData legacy = readScenario(Path.of(args[0]));
        Scenario_GameData authored = readScenario(Path.of(args[1]));
        check(args[2].equals("baseline") || args[2].equals("fixed"), "baseline/fixed mode");
        try {
            Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioMapFiles");
            fileAuthority = true;
        } catch (ClassNotFoundException historical) {
            fileAuthority = false;
        }
        bundledCases(legacy, authored, args[2].equals("fixed"));
        Game game;
        game = map(6596);
        String nativeSignature = ResourceDeposits.mapKey(game) + ":shape-" + ResourceDeposits.stableGeometry(game);
        var nativeScenario = scenario(values(3944, 220), nativeSignature + "|3944:" + ResourceDeposits.depositShape(game, 3944));
        game = newGame(nativeScenario, 6596);
        checkYield(game, 3944, 220, "same geometry scenario");
        check(ResourceDeposits.set(game, new int[]{3944}, STEEL, 17), "manual edit");
        checkYield(game, 3944, 17, "immediate manual edit");
        var writtenLegacySave = allocate(Save_GameData.class);
        var writtenSplitSave = allocate(Save_GameData_1.class);
        store(writtenLegacySave);
        store(writtenSplitSave);
        game = map(6596);
        load(game, roundTrip(writtenLegacySave, Save_GameData.class));
        checkYield(game, 3944, 17, "monolithic manual edit after load");
        game = map(6596);
        load(game, roundTrip(writtenSplitSave, Save_GameData_1.class));
        checkYield(game, 3944, 17, "split manual edit after load");

        game = newGame(scenario(new LinkedHashMap<>(), nativeSignature), 6596);
        check(!game.resourceRestorePending && ResourceYield.perTurn(game).isEmpty() && Res340.yield(game).isEmpty(), "explicitly empty active table stays empty");
        game = newGame(scenario(null, null), 6596);
        check(!game.resourceRestorePending && ResourceYield.perTurn(game).isEmpty() && Res340.yield(game).isEmpty(), "missing table stays empty");
        System.out.println("Matched synthetic geometry, manual edits, both real save round trips and empty-table controls passed.");
    }
}
