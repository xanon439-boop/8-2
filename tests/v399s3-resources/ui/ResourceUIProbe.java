package age.of.civilizations2.jakowski.lukasz;

import java.io.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipFile;

final class CFG {
    static Game game;
    static final boolean SPECTATOR_MODE = true;
    static int NUM_OF_PROVINCES_IN_VIEW;
    static int PADDING = 4;
    static AoCMap map = new AoCMap();
    static String getNumber_SHORT(long number) { return String.valueOf(number); }
}
final class AoCMap {
    String tag = "Earth";
    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    String getMapTag(int row) { return tag; }
}
final class Game {
    Map<Integer, int[]> resourceDeposits;
    Map<Integer, int[]> resourceEdits148;
    String resourceMapSignature;
    boolean resourceRestorePending, resourceReviewRequired, resourceScenarioSource;
    ReleaseState releaseState162;
    final AtomicBoolean isProvinceLoading2 = new AtomicBoolean();
    final List<Province> provinces;
    final int provinceCount;
    Game(List<Province> coordinates, int count) { provinces = coordinates; provinceCount = count; }
    boolean isProvinceLoading() { return false; }
    int getProvincesSize() { return provinceCount; }
    int getProvinceInViewID(int index) { return index; }
    int getActiveProvinceID() { return 1984; }
    Province getProvince(int id) { return id < provinces.size() ? provinces.get(id) : Province.fallback(); }
}
final class Province {
    final List<Short> xs, ys;
    final boolean sea;
    final int civ;
    Province(List<Short> x, List<Short> y, boolean water, int owner) {
        xs = new ArrayList<>(x);
        ys = new ArrayList<>(y);
        xs.add(x.get(x.size() - 1));
        ys.add(y.get(y.size() - 1));
        sea = water;
        civ = owner;
    }
    static Province fallback() { return new Province(List.of((short) 0, (short) 0, (short) 1), List.of((short) 0, (short) 1, (short) 0), false, 1); }
    int getPointsSize() { return xs.size(); }
    int getPointsX_Real(int n) { return xs.get(n); }
    int getPointsY_Real(int n) { return ys.get(n); }
    boolean getSeaProvince() { return sea; }
    int getCivID() { return civ; }
    String getName() { return "fixture province"; }
    void drawLandProvince(SpriteBatch batch) { batch.provinceFills.add(batch.getColor()); }
    int getWasteland() { return -1; } // The supplied KR _W contains no wasteland IDs.
}
final class SystemEvents {
    static void log(String msg) { System.out.println("game-log " + msg); }
}
public final class ResourceUIProbe {
    static Object read(InputStream bits) throws Exception {
        try (var reader = new ObjectInputStream(bits)) { return reader.readObject(); }
    }
    static Object model(Path zip, String name) throws Exception {
        try (var file = new ZipFile(zip.toFile())) { return read(file.getInputStream(file.getEntry(name))); }
    }

    private static Color tint(String field) throws Exception {
        var value = ResourceMap.class.getDeclaredField(field);
        value.setAccessible(true);
        return (Color) value.get(null);
    }

    private static int render(Game game, int filter, boolean editor) throws Exception {
        var batch = new SpriteBatch();
        // Only iterate real polygons. Stub padding is used for a separate rejection fixture.
        CFG.NUM_OF_PROVINCES_IN_VIEW = game.provinces.size();
        if (editor) {
            ResourceMap.editorLand(batch, filter);
        } else {
            var render = ResourceMap.class.getDeclaredMethod("renderLand", SpriteBatch.class, int.class, boolean.class);
            render.setAccessible(true);
            render.invoke(null, batch, filter, false);
        }
        var baseTints = Set.of(tint("EMPTY"), tint("OTHER"), tint("UNDISCOVERED"), tint("WASTELAND"));
        return (int) batch.provinceFills.stream().filter(tint -> !baseTints.contains(tint)).count();
    }

    private static int markerCandidates(Game game, int filter) throws Exception {
        var method = ResourceMap.class.getDeclaredMethod("orderedDeposits", Map.class, int.class);
        method.setAccessible(true);
        var provinces = (List<?>) method.invoke(null, ResourceYield.perTurn(game), filter);
        return provinces.size();
    }

    private static SpriteBatch provinceCard() {
        var menu = new SliderMenu();
        ProvinceResources279.add(menu.elements, menu);
        var batch = new SpriteBatch();
        ProvinceResources279.draw(menu, batch, 0, 0, 1984);
        return batch;
    }

    private static void check(Game game, Scenario_GameData scenario, int expected) throws Exception {
        CFG.game = game;
        ResourceDeposits.restoreScenario(scenario);
        ResourceDeposits.seed(game);
        int effective = ResourceDeposits.data(game).size();
        var editor = ResourceDeposits.draft(game, false);
        var read = ResourceMap.class.getDeclaredMethod("readDetail", Game.class);
        read.setAccessible(true);
        read.invoke(null, game);
        var amounts = ResourceMap.class.getDeclaredField("detailAmounts399s");
        amounts.setAccessible(true);
        int[] numbers = ((int[]) amounts.get(null)).clone();
        var text = ResourceMap.class.getDeclaredMethod("detailText399s");
        text.setAccessible(true);
        String detailSummary = (String) text.invoke(null);
        var card = provinceCard();

        int[] candidates = new int[3];
        int[] fills = new int[3];
        int[] editorFills = new int[3];
        int all = Res322.hudFilter(40, 0);
        int steel = Res322.hudFilter(42, all);
        int aluminium = Res322.hudFilter(42, Res322.hudFilter(42, Res322.hudFilter(42, steel)));
        int[] filters = {all, steel, aluminium};
        if (!Arrays.equals(filters, new int[]{-1, 0, 3})) throw new AssertionError("HUD filter inputs");
        for (int i = 0; i < filters.length; i++) {
            candidates[i] = markerCandidates(game, filters[i]);
            fills[i] = render(game, filters[i], false);
            editorFills[i] = render(game, filters[i], true);
        }
        System.out.printf("route map=%s hash=%s raw=%d effective=%d editor=%d review=%s%n",
                ResourceDeposits.mapKey(game), ResourceDeposits.stableGeometry(game), game.resourceDeposits.size(),
                effective, editor.size(), game.resourceReviewRequired);
        System.out.printf("filters all/steel/aluminium marker candidates=%s map fill=%s editor fill=%s%n",
                Arrays.toString(candidates), Arrays.toString(fills), Arrays.toString(editorFills));
        System.out.printf("resource map detail=%s card text=%s card icons=%s%n",
                detailSummary.replace("\n", " / "), card.text, card.textures);
        if (effective != expected || editor.size() != expected || game.resourceDeposits.size() != 406
                || game.resourceReviewRequired != (expected < 406)) {
            throw new AssertionError("resource gate");
        }
        int[] expectedAmounts = expected < 406 ? new int[6] : new int[]{0, 0, 0, 150, 95, 0};
        if (!Arrays.equals(numbers, expectedAmounts)) throw new AssertionError("map details");
        if (card.textures.size() != 6 || card.text.size() != 7) throw new AssertionError("province layout");
        for (int i = 0; i < expectedAmounts.length; i++) {
            if (!card.text.get(i + 1).equals(String.valueOf(expectedAmounts[i]))) {
                throw new AssertionError("province amount " + i);
            }
        }
        if (!Arrays.equals(candidates, fills) || !Arrays.equals(candidates, editorFills)) {
            throw new AssertionError("map filters");
        }
        int[] expectedFills = switch (expected) {
            case 406 -> new int[]{406, 182, 82};
            case 405 -> new int[]{405, 182, 81};
            default -> new int[3];
        };
        if (!Arrays.equals(fills, expectedFills)) throw new AssertionError("filtered resource counts");
        String[] symbols = {"steel", "oil", "rubber", "aluminium", "tungsten", "chromium"};
        for (int i = 0; i < symbols.length; i++) {
            String relative = "frontline/resources/" + symbols[i] + ".png";
            String image = Files.isRegularFile(ImageManager.assets.resolve(relative)) ? relative : ImageManager.PIXEL;
            if (!card.textures.get(i).equals(image)) throw new AssertionError("icon slot " + i);
        }
    }

    public static void main(String[] args) throws Exception {
        Path kr = Path.of(args[0]);
        ImageManager.assets = Path.of(args[2]);
        boolean baseline = args[3].equals("baseline");
        boolean fileAuthority;
        try {
            Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioMapFiles");
            fileAuthority = true;
        } catch (ClassNotFoundException historical) {
            fileAuthority = false;
        }
        Scenario_GameData scenario = (Scenario_GameData) model(kr, "kaissreich/kaissreich");
        Scenario_GameData_Province2 owners = (Scenario_GameData_Province2) model(kr, "kaissreich/kaissreich_PD");
        List<Province> olderMap = new ArrayList<>();
        for (int id = 0; id < 4397; id++) {
            var data = (Province_GameData2) read(Files.newInputStream(Path.of(args[1], String.valueOf(id))));
            olderMap.add(new Province(data.getPointsX(), data.getPointsY(), data.getLevelOfPort() < -1,
                    owners.getProvinceOwners().get(id)));
        }
        var legacy = new Game(olderMap, 4397);
        String[] signature = scenario.depositsMapKey.split("\\|", 2);
        Map<Integer, String> authored = new LinkedHashMap<>();
        for (String entry : signature[1].split(",")) {
            String[] pair = entry.split(":");
            authored.put(Integer.parseInt(pair[0]), pair[1]);
        }
        List<Integer> wrong = authored.entrySet().stream()
                .filter(entry -> !ResourceDeposits.depositShape(legacy, entry.getKey()).equals(entry.getValue()))
                .map(Map.Entry::getKey).toList();
        System.out.println("legacy exact polygon check total=" + authored.size() + ", distinct=" + wrong.size()
                + ", sample=" + wrong.stream().limit(20).toList());
        System.out.println("raw lists elements=" + scenario.resourceDeposits.size() + ", authored signatures=" + authored.size());
        System.out.println("author 6596 resources on verified 4397 geometry");
        check(legacy, scenario, baseline || fileAuthority ? 0 : 406);

        var altered = new ArrayList<>(olderMap);
        var row = altered.get(1984);
        var changedXs = new ArrayList<>(row.xs);
        changedXs.set(0, (short) (changedXs.get(0) + 1));
        altered.set(1984, new Province(changedXs.subList(0, changedXs.size() - 1),
                row.ys.subList(0, row.ys.size() - 1), row.sea, row.civ));
        System.out.println("reject unknown 4397 geometry, altered province 1984");
        check(new Game(altered, 4397), scenario, 0);

        var nativeOld = (Scenario_GameData) read(Files.newInputStream(Path.of(args[4])));
        System.out.println("native 4397 control source=" + nativeOld.depositsMapKey.split("\\|", 2)[0]);
        check(new Game(olderMap, 4397), nativeOld, 406);
        System.out.println("same-size 4397 geometry changes one resource province; matching cells remain usable in candidate");
        check(new Game(altered, 4397), nativeOld, baseline ? 0 : 405);
        System.out.println("reject unknown 6596 geometry, simulated extension tail");
        check(new Game(olderMap, 6596), nativeOld, 0);

        System.out.println("PASS: real map and province card decisions");
    }
}
