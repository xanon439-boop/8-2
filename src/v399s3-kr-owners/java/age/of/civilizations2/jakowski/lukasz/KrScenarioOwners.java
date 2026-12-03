package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class KrScenarioOwners {
    private static final String EARTH = "Earth/";
    private static final String SCENARIO_PATH = "map/Earth/scenarios/kaissreich/kaissreich";
    private static final String OWNER_PATH = SCENARIO_PATH + "_PD";
    private static final String EARTH_SHAPE = "afe27708bf02fd6";
    private static final int OLD_COUNT = 4397;
    private static final int EARTH_COUNT = 6596;
    private static final int LAND_GAP = 1822;
    private static final int OWNER_OFFSET = 256;

    private KrScenarioOwners() {}

    static List<Integer> readOwners(FileHandle file, Scenario_GameData main)
            throws IOException, ClassNotFoundException {
        boolean target = OWNER_PATH.equals(file.path());
        Scenario_GameData_Province2 owners;
        try {
            owners = decodeOwners(file);
        } catch (IOException | ClassNotFoundException | GdxRuntimeException failure) {
            if (target) log(file, -1, 0, failure.toString());
            throw failure;
        }
        List<Integer> original = owners.getProvinceOwners();
        if (!target) return original;
        if (original == null) {
            log(file, -1, 0, "没有归属表");
            return null;
        }
        // Both callers apply the owners before the next pick screen draw.
        Pick368.cacheCiv = -1;
        int size = original.size();
        if (size != OLD_COUNT && size != EARTH_COUNT) {
            log(file, size, 0, "归属表长度不适用");
            return original;
        }
        if (size == EARTH_COUNT && owners.krOwnersEdited) {
            log(file, size, 0, "保留编辑器保存的归属");
            return original;
        }
        Game game = CFG.game;
        AoCMap map = CFG.map;
        if (!isEarth(game, map)) {
            log(file, size, 0, "活跃地图不是已载入的 Earth 6596");
            return original;
        }
        int additions = countAdditions(original);
        if (additions <= 0) {
            log(file, size, 0, additions == 0 ? "归属已齐全" : "归属含无效值");
            return original;
        }
        String shape = ResourceDeposits.stableGeometry(game);
        if (!EARTH_SHAPE.equals(shape) || game != CFG.game || map != CFG.map || !isEarth(game, map)) {
            log(file, size, 0, "地图形状不匹配或已切换 " + shape);
            return original;
        }

        int[] slots = donorSlots(main);
        if (slots == null) {
            log(file, size, 0, "参考国家标签在当前剧本缺失或不唯一");
            return original;
        }

        ArrayList<Integer> merged = new ArrayList<Integer>(EARTH_COUNT);
        merged.addAll(original);
        while (merged.size() < EARTH_COUNT) {
            merged.add(owner(slots, merged.size()));
        }
        if (merged.get(LAND_GAP) == 0) merged.set(LAND_GAP, slots[0]);
        for (int id = OLD_COUNT; id < size; id++) {
            if (merged.get(id) == 0) merged.set(id, owner(slots, id));
        }
        log(file, size, additions, "已补齐缺失归属");
        return merged;
    }

    private static Scenario_GameData_Province2 decodeOwners(FileHandle file)
            throws IOException, ClassNotFoundException {
        return (Scenario_GameData_Province2) CFG.deserialize(file.readBytes());
    }

    private static boolean isEarth(Game game, AoCMap map) {
        return game != null && map != null && EARTH.equals(map.getFile_ActiveMap_Path())
                && game.getProvincesSize() == EARTH_COUNT
                && !game.isProvinceLoading() && !game.isProvinceLoading2.get();
    }

    private static int countAdditions(List<Integer> owners) {
        Integer gap = owners.get(LAND_GAP);
        if (gap == null || gap < 0) return -1;
        int missing = EARTH_COUNT - owners.size() + (gap == 0 ? 1 : 0);
        for (int id = OLD_COUNT; id < owners.size(); id++) {
            Integer current = owners.get(id);
            if (current == null || current < 0) return -1;
            if (current == 0) missing++;
        }
        return missing;
    }

    static void markEdited(FileHandle file, Scenario_GameData_Province2 owners) {
        Game game = CFG.game;
        AoCMap map = CFG.map;
        if (OWNER_PATH.equals(file.path()) && owners.getProvinceOwners().size() == EARTH_COUNT
                && isEarth(game, map) && EARTH_SHAPE.equals(ResourceDeposits.stableGeometry(game))
                && game == CFG.game && map == CFG.map && isEarth(game, map)) {
            owners.krOwnersEdited = true;
        }
    }

    private static void log(FileHandle file, int size, int additions, String reason) {
        if (Gdx.app != null) {
            Game game = CFG.game;
            int provinces = game == null ? -1 : game.getProvincesSize();
            Gdx.app.log("KaissreichOwners", file.type() + " " + file.path() + " provinces=" + provinces
                    + " rows=" + size + " added=" + additions + " " + reason);
        }
    }

    private static int owner(int[] slots, int province) {
        return slots[KrOwnerAuthorData.OWNERS.charAt(province - OLD_COUNT) - OWNER_OFFSET];
    }

    private static int[] donorSlots(Scenario_GameData main) {
        Map<String, Integer> slots = new HashMap<String, Integer>();
        for (int i = 0; i < main.getCivSize(); i++) {
            String tag = canonicalTag(main.getCivTag(i));
            if (slots.put(tag, i + 1) != null) slots.put(tag, 0);
        }
        int[] donors = new int[KrOwnerAuthorData.TAGS.length];
        for (int i = 0; i < donors.length; i++) {
            Integer slot = slots.get(canonicalTag(KrOwnerAuthorData.TAGS[i]));
            if (slot == null || slot == 0) return null;
            donors[i] = slot;
        }
        return donors;
    }

    private static String canonicalTag(String tag) {
        if ("BEL_保".equals(tag)) return "BEL_威";
        if ("ROM_威".equals(tag)) return "ROM_国";
        if ("BHU_保".equals(tag)) return "BHU_家";
        if ("DEHGV_家".equals(tag)) return "DEHGV_保";
        if ("SHXKMT_自".equals(tag)) return "SHXKMT_威";
        return tag;
    }

    static FillData readFill(Game_Scenarios scenarios) throws IOException, ClassNotFoundException {
        int row = CFG.game.getScenarioID();
        String tag = scenarios.getScenarioTag(row);
        String base = "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/" + tag + "/" + tag;
        boolean internal = !SCENARIO_PATH.equals(base) || scenarios.getScenarioIsInternal(row);
        FileHandle main = internal ? Gdx.files.internal(base) : Gdx.files.local(base);
        FileHandle owners = internal ? Gdx.files.internal(base + "_PD") : Gdx.files.local(base + "_PD");
        if (!internal && (!main.file().isFile() || !owners.file().isFile())) {
            log(owners, -1, 0, "选中的本地主档和归属表必须同时存在");
            throw new IOException("无法读取当前选中的本地剧本 " + base);
        }
        Scenario_GameData data = (Scenario_GameData) CFG.deserialize(main.readBytes());
        return new FillData(data, readOwners(owners, data));
    }

    static final class FillData {
        final Scenario_GameData main;
        final List<Integer> owners;

        FillData(Scenario_GameData main, List<Integer> owners) {
            this.main = main;
            this.owners = owners;
        }
    }
}
