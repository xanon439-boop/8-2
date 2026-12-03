package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.ZipFile;
import java.io.ObjectInputStream;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
}

class Game {
    int[] intelObservationTurns;
    boolean landReceiptFormat;
    Map<Integer, int[]> resourceDeposits;
    Map<Integer, int[]> resourceEdits148;
    String resourceMapSignature;
    boolean resourceRestorePending;
    boolean resourceReviewRequired;
    boolean resourceScenarioSource;
    ReleaseState releaseState162;
    BitSet maintenancePending;
    Map<?, ?> maintenanceDebt;
    BitSet phaseLandDone;
    boolean phaseNavyUnresolved;
    BitSet navalTurnWork;
    List<?> battleRecordsPending;
    long campaignIntelSeed;
    int campaignIntelTurn;
    long[][] campaignIntelSnapshot;
    String[] campaignTurnIssues;
    int campaignPhaseTurnPlusOne;
    int campaignPhaseMask;

    final AtomicBoolean isProvinceLoading2 = new AtomicBoolean();
    final Province[] provinces = new Province[6596];

    Game() { for (int i = 0; i < provinces.length; i++) provinces[i] = new Province(i); }
    int getProvincesSize() { return provinces.length; }
    Province getProvince(int i) { return provinces[i]; }
    boolean isProvinceLoading() { return false; }
}

class AoCMap {
    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    int getMapScale(int id) { return 1; }
    String getMapTag(int id) { return "Earth"; }
}

class Province {
    final int id;
    Province(int id) { this.id = id; }
    boolean getSeaProvince() { return false; }
    int getCenterX_Real() { return id * 11 + 7; }
    int getCenterY_Real() { return id * 17 + 4; }
    int getPointsSize() { return 4; }
    int getPointsX_Real(int index) { return getCenterX_Real() + (index == 1 || index == 2 ? 12 + id % 7 : 0); }
    int getPointsY_Real(int index) { return getCenterY_Real() + (index >= 2 ? 16 + id % 5 : 0); }
}

class HubSupply { static boolean land(Province province) { return province != null && !province.getSeaProvince(); } }
class TurnRecovery { static void remind() {} }
class FieldTouch { static void note(String message) {} }
class CampaignTrade { static void invalidatePreview() {} }
class SystemEvents {
    static String last;
    static void log(String message) { last = message; }
}

public final class ResourceLoadProbe {
    static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static void load(Game game, Save_GameData data) {
        DiplomaticIntel.restoreSeed(game, data);
        ResourceDeposits.restore(game, data);
        ResourceDeposits.seed(game);
    }

    static void load(Game game, Save_GameData_1 data) {
        DiplomaticIntel.restoreSeed(game, data);
        ResourceDeposits.restore(game, data);
        ResourceDeposits.seed(game);
    }

    static String signed(Game game) {
        return ResourceDeposits.mapKey(game) + ":shape-" + ResourceDeposits.stableGeometry(game);
    }

    private static final int MOVED = 6500;
    private static final int DISCARD = 6594;
    private static final int UNKNOWN = 6595;

    static Scenario_GameData readAuthor(String name) throws Exception {
        Path path = Path.of(name);
        if (name.endsWith(".zip")) {
            try (ZipFile zip = new ZipFile(path.toFile())) {
                var entry = zip.stream().filter(file -> file.getName().equals("kaissreich")
                        || file.getName().endsWith("/kaissreich")).findFirst().orElseThrow();
                return readAuthor(zip.getInputStream(entry));
            }
        }
        return readAuthor(new FileInputStream(path.toFile()));
    }

    private static Scenario_GameData readAuthor(InputStream source) throws Exception {
        try (ObjectInputStream input = new ObjectInputStream(source)) {
            return (Scenario_GameData) input.readObject();
        }
    }

    private static <T> T roundTrip(T value, Class<T> type) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(value);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return type.cast(input.readObject());
        }
    }

    private static String rawGeometry(Game game) throws Exception {
        Method method = ResourceDeposits.class.getDeclaredMethod("geometryKey", Game.class, int.class);
        method.setAccessible(true);
        return (String) method.invoke(null, game, 1);
    }

    private static Object invoke(Object receiver, String name, Class<?>[] types, Object... arguments) throws Exception {
        Method method = receiver.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(receiver, arguments);
    }

    private static Object review(Game game) throws Exception {
        Map<Integer, int[]> original = game.resourceDeposits;
        Class<?> type = Class.forName(ResourceDeposits.class.getName() + "$LegacyReview");
        var constructor = type.getDeclaredConstructor(Game.class, Map.class, Map.class,
                String.class, int.class, Runnable.class);
        constructor.setAccessible(true);
        return constructor.newInstance(game, original, new LinkedHashMap<>(original),
                rawGeometry(game), 0, null);
    }

    private static void sameTable(Game game, Map<Integer, int[]> expected, String description) {
        Map<Integer, int[]> active = ResourceDeposits.data(game);
        require(active.keySet().equals(expected.keySet()), description + " expected " + expected.size()
                + " rows, got " + active.size());
        for (var row : expected.entrySet()) {
            require(Arrays.equals(row.getValue(), active.get(row.getKey())), description + " at " + row.getKey());
        }
    }

    private static String partialKey(Game game, Iterable<Integer> ids, int... unknown) {
        String current = signed(game);
        StringBuilder signed = new StringBuilder(current.substring(0, current.lastIndexOf('-') + 1));
        signed.append("00000000deadbeef|");
        int count = 0;
        for (int cell : ids) {
            if (count++ > 0) signed.append(',');
            boolean known = Arrays.stream(unknown).noneMatch(id -> id == cell);
            signed.append(cell).append(':').append(known ? ResourceDeposits.depositShape(game, cell) : "0");
        }
        return signed.toString();
    }

    static void assertB(Game game) {
        Map<Integer, int[]> shown = ResourceDeposits.data(game);
        require(shown.size() == 406 && !game.resourceRestorePending && !game.resourceReviewRequired,
                "B did not recover 406 source rows, size=" + shown.size());
        Map<Integer, int[]> imported = ReleaseState.get(game).resourceSurvey.imported;
        require(imported == null || !imported.containsKey(MOVED), "A import crossed into B");
        require(!shown.containsKey(MOVED), "A-only province leaked");
    }

    static void confirmA(Game game, ReleaseState state, Map<Integer, int[]> sentinel) throws Exception {
        ReleaseState.write(game, state);
        game.resourceDeposits = sentinel;
        game.resourceRestorePending = true;
        require(ResourceDeposits.data(game).containsKey(6500), "A import not active");
    }

    public static void main(String[] argv) throws Exception {
        java.lang.reflect.Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) field.get(null);
        require(argv.length == 2 && (argv[1].equals("baseline") || argv[1].equals("fixed")),
                "use AUTHOR_ARCHIVE baseline|fixed");
        boolean fixed = argv[1].equals("fixed");
        Scenario_GameData author = readAuthor(argv[0]);
        Game game = CFG.game = new Game();
        require(author.resourceDeposits.size() == 406, "author resource fixture wrong");
        String key = signed(game);
        Map<Integer, int[]> authorTable = author.resourceDeposits;
        int first = authorTable.keySet().stream().filter(cell -> authorTable.get(cell)[0] > 0).findFirst().get();
        require(authorTable.get(first)[0] > 0, "first row expected positive steel");

        ReleaseState fromA = new ReleaseState();
        fromA.resourceSurvey.importShape = rawGeometry(game);
        fromA.resourceSurvey.imported = new LinkedHashMap<>();
        fromA.resourceSurvey.imported.put(6500, new int[] {777, 0, 0, 0, 0, 0});
        confirmA(game, fromA, fromA.resourceSurvey.imported);
        Save_GameData single = (Save_GameData) unsafe.allocateInstance(Save_GameData.class);
        single.resourceDeposits = new LinkedHashMap<>(author.resourceDeposits);
        single.resourceMapSignature = key;
        load(game, single);
        assertB(game);
        System.out.println("A→B single save: A's imported survey cleared and all 406 signed B rows restored");

        confirmA(game, fromA, fromA.resourceSurvey.imported);
        Save_GameData_1 split = (Save_GameData_1) unsafe.allocateInstance(Save_GameData_1.class);
        split.resourceDeposits = new LinkedHashMap<>(author.resourceDeposits);
        split.resourceMapSignature = key;
        load(game, split);
        assertB(game);
        System.out.println("A→B split _1: A's imported survey cleared and all 406 signed B rows restored");

        split.resourceEdits148 = new LinkedHashMap<>();
        split.resourceEdits148.put(first, new int[] {-1, -100, 0, 0, 0, 0});
        split.releaseState162 = new ReleaseState();
        split.releaseState162.resourceSurvey.shape = ResourceDeposits.stableGeometry(game);
        load(game, split);
        int[] edited = (int[]) ResourceDeposits.data(game).get(first);
        require(edited[0] == 0 && edited[1] == 99, "explicit zero or explicit 99 was lost");
        System.out.println("B matching saved edit geometry: slot -1 clears prior steel and -100 becomes 99");

        for (boolean splitFormat : new boolean[] {false, true}) {
            Game local = CFG.game = new Game();
            ReleaseState perCell = new ReleaseState();
            single.resourceMapSignature = split.resourceMapSignature = signed(local);
            perCell.resourceSurvey.shapes.put(first, ResourceDeposits.depositShape(local, first));
            single.releaseState162 = split.releaseState162 = perCell;
            single.resourceEdits148 = split.resourceEdits148;
            if (splitFormat) load(local, split); else load(local, single);
            if (fixed) {
                edited = (int[]) ResourceDeposits.data(local).get(first);
                require(ResourceDeposits.data(local).size() == 406 && edited[0] == 0 && edited[1] == 99,
                        "independent per-province proof did not preserve explicit zero/value");
            } else {
                require(ResourceDeposits.data(local).isEmpty() && local.resourceReviewRequired,
                        "baseline should still withhold a snapshot with only per-province edit proof");
            }

            if (fixed) {
                local = CFG.game = new Game();
                ReleaseState unrelated = new ReleaseState();
                unrelated.resourceSurvey.shape = "f001ca7e";
                single.releaseState162 = split.releaseState162 = unrelated;
                if (splitFormat) load(local, split); else load(local, single);
                sameTable(local, authorTable, "explicit foreign edit geometry never affects the local base");
                require(local.resourceEdits148 != null && local.resourceEdits148.size() == 1
                        && local.resourceReviewRequired, "foreign edit provenance was consumed");
            }

            local = CFG.game = new Game();
            single.releaseState162 = split.releaseState162 = null;
            // One DTO has affirmative proof for the base row at the same ID. That proof belongs
            // to resourceDeposits, and does not establish where this overlay was edited.
            String unknownEditKey = signed(local);
            if (splitFormat) unknownEditKey += "|" + first + ":" + ResourceDeposits.depositShape(local, first);
            single.resourceMapSignature = split.resourceMapSignature = unknownEditKey;
            if (splitFormat) load(local, split); else load(local, single);
            require(local.resourceEdits148 != null && local.resourceEdits148.size() == 1 && local.resourceReviewRequired && local.resourceRestorePending,
                    "unknown override should remain pending");
            if (!fixed) {
                require(ResourceDeposits.data(local).isEmpty(), "legacy no-survey edit bug did not reproduce");
                continue;
            }

            sameTable(local, authorTable, "valid base signed map with unknown edit omitted");
            local = roundTripGame(local, splitFormat, unsafe);
            sameTable(local, authorTable, "base remains active after saving unknown edit");
            require(local.resourceEdits148.size() == 1
                    && Arrays.equals(local.resourceEdits148.get(first), new int[] {-1, -100, 0, 0, 0, 0}),
                    "unknown edit values were lost in save/reload");
            Object review = review(local);
            var ids = review.getClass().getDeclaredField("ids");
            ids.setAccessible(true);
            require(((List<?>) ids.get(review)).contains(~first), "unknown edit not offered in real reviewer");
            var reviewRows = review.getClass().getDeclaredField("rows");
            reviewRows.setAccessible(true);
            Map<Integer, int[]> reviewValues = (Map<Integer, int[]>) reviewRows.get(review);
            require(Arrays.equals(reviewValues.get(~first), new int[] {-1, -100, 0, 0, 0, 0}),
                    "reviewer lost unknown override contents");
            invoke(review, "pair", new Class<?>[] {int.class, int.class}, ~first, first);
            invoke(review, "apply", new Class<?>[] {int.class}, 0);
            edited = (int[]) ResourceDeposits.data(local).get(first);
            require(ResourceDeposits.data(local).size() == 406 && edited[0] == 0 && edited[1] == 99,
                    "manual confirmation of previously unknown override did not preserve base and edits");
            local = roundTripGame(local, splitFormat, unsafe);
            edited = (int[]) ResourceDeposits.data(local).get(first);
            require(ResourceDeposits.data(local).size() == 406 && edited[0] == 0 && edited[1] == 99,
                    "manual confirmed legacy override lost on later load");
        }
        System.out.println(fixed ? "Both DTOs restore edits with independent proof and retain unknown edits for review"
                : "Both DTOs reproduce whole-map zero with legacy edits and no Survey.shape");

        Map<Integer, int[]> expected = new LinkedHashMap<>(authorTable);
        expected.remove(first);
        for (boolean splitFormat : new boolean[] {false, true}) {
            game = CFG.game = new Game();
            single.resourceEdits148 = split.resourceEdits148 = null;
            single.resourceMapSignature = split.resourceMapSignature = partialKey(game, authorTable.keySet(), first);
            if (splitFormat) load(game, split); else load(game, single);
            require(game.resourceReviewRequired && game.resourceRestorePending && game.resourceDeposits.containsKey(first),
                    "unmatched raw source must stay in review");
            if (fixed) sameTable(game, expected, "405 proven cells with one mismatch");
            else require(ResourceDeposits.data(game).isEmpty(), "native all-or-nothing failure missing");
        }
        System.out.println(fixed ? "Both DTOs show 405 proved rows and retain the unmatched row in review"
                : "Both DTOs reproduce whole-map zero with just one unproved row");
        partialLifecycle(authorTable, unsafe, fixed);
    }

    private static void partialLifecycle(Map<Integer, int[]> authorTable, sun.misc.Unsafe unsafe, boolean fixed)
            throws Exception {
        final int discardedAmount = 814;
        final int pendingAmount = 915;
        for (boolean splitFormat : new boolean[] {false, true}) {
            Game game = CFG.game = new Game();
            Map<Integer, int[]> raw = new LinkedHashMap<>(authorTable);
            raw.put(DISCARD, new int[] {discardedAmount, 0, 0, 0, 0, 0});
            raw.put(UNKNOWN, new int[] {pendingAmount, 0, 0, 0, 0, 0});
            Save_GameData initial = (Save_GameData) unsafe.allocateInstance(Save_GameData.class);
            initial.resourceDeposits = raw;
            initial.resourceMapSignature = partialKey(game, raw.keySet(), DISCARD, UNKNOWN);
            load(game, initial);
            sameTable(game, fixed ? authorTable : Map.of(), "first partial before review");
            require(game.resourceDeposits.containsKey(DISCARD) && game.resourceDeposits.containsKey(UNKNOWN),
                    "automatic partial consume dropped unknown source");

            // Actual reviewed discard bookkeeping, with only the UI rows method replaced by the runner.
            Object review = review(game);
            invoke(review, "discard", new Class<?>[] {int.class}, DISCARD);
            require(!game.resourceDeposits.containsKey(DISCARD) && game.resourceDeposits.containsKey(UNKNOWN),
                    "discard removed the wrong raw row");
            game = roundTripGame(game, splitFormat, unsafe);
            sameTable(game, fixed ? authorTable : Map.of(), "partial save/reload after explicit discard");
            require(!game.resourceDeposits.containsKey(DISCARD) && game.resourceDeposits.containsKey(UNKNOWN),
                    "partial save lost unknown row or resurrected rejected raw row");

            review = review(game);
            if (!fixed) {
                // The original engine requires manual pairs for otherwise hidden rows.
                for (int id : authorTable.keySet()) invoke(review, "pair", new Class<?>[] {int.class, int.class}, id, id);
            }
            invoke(review, "pair", new Class<?>[] {int.class, int.class}, UNKNOWN, MOVED);
            invoke(review, "apply", new Class<?>[] {int.class}, 0);
            Map<Integer, int[]> complete = new LinkedHashMap<>(authorTable);
            complete.put(MOVED, new int[] {pendingAmount, 0, 0, 0, 0, 0});
            sameTable(game, complete, "manual completion preserved automatic result");
            game = roundTripGame(game, splitFormat, unsafe);
            sameTable(game, complete, "completed review survived save/reload");
            require(!ResourceDeposits.data(game).containsKey(DISCARD), "rejected resource returned after manual completion");
        }
        System.out.println(fixed
                ? "Automatic partial, discarded row and manual completion survive serialization in both save formats"
                : "Baseline manual control preserved approved and discarded rows across both save formats");
    }

    private static Game roundTripGame(Game source, boolean splitFormat, sun.misc.Unsafe unsafe) throws Exception {
        Game next = new Game();
        if (splitFormat) {
            Save_GameData_1 save = (Save_GameData_1) unsafe.allocateInstance(Save_GameData_1.class);
            ResourceDeposits.save(save);
            ReleaseState.copyTo(source, save);
            CFG.game = next;
            load(next, roundTrip(save, Save_GameData_1.class));
        } else {
            Save_GameData save = (Save_GameData) unsafe.allocateInstance(Save_GameData.class);
            ResourceDeposits.save(save);
            ReleaseState.copyTo(source, save);
            CFG.game = next;
            load(next, roundTrip(save, Save_GameData.class));
        }
        return next;
    }
}
