package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

public class ActualGameFailureProbe {
    static Field field(Class<?> owner, String name) throws Exception {
        Field result = owner.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    static void set(Object receiver, String name, Object value) throws Exception {
        field(receiver.getClass(), name).set(receiver, value);
    }

    static Object get(Object receiver, String name) throws Exception {
        return field(receiver.getClass(), name).get(receiver);
    }

    static <T> T allocate(Class<T> type) throws Exception {
        var allocator = (sun.misc.Unsafe) field(sun.misc.Unsafe.class, "theUnsafe").get(null);
        return type.cast(allocator.allocateInstance(type));
    }

    static void test(Path scenario, Path local, boolean sameMap, boolean detachedSave) throws Exception {
        try (ZipFile zip = new ZipFile(scenario.toFile())) {
            byte[] primary = zip.getInputStream(zip.getEntry("kaissreich/kaissreich")).readAllBytes();
            byte[] province = zip.getInputStream(zip.getEntry("kaissreich/kaissreich_PD")).readAllBytes();
            java.nio.file.Files.write(local.resolve("main"), primary);
            var pd = (Scenario_GameData_Province2) CFG.deserialize(province);
            var owners = new ArrayList<>(pd.getProvinceOwners().subList(0, 4397));
            set(pd, "lProvinceOwners", owners);
            try (var output = new ObjectOutputStream(java.nio.file.Files.newOutputStream(local.resolve("owners")))) {
                output.writeObject(pd);
            }
        }

        List<String> activeReads = new ArrayList<>();
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[] {Files.class},
            (proxy, method, args) -> {
                if (!method.getName().equals("local")) throw new AssertionError("Unexpected " + method);
                String path = (String) args[0];
                activeReads.add(path);
                return new FileHandle(path, Files.FileType.Local) {
                    @Override public File file() {
                        return local.resolve(path.endsWith("_PD") ? "owners" : "main").toFile();
                    }
                };
            });
        Game game = allocate(Game.class);
        CFG.game = game;
        CFG.map.path = "Earth/";
        CFG.toast.message = null;
        var choices = allocate(Game_Scenarios.class);
        set(choices, "lScenarios_TagsList", new ArrayList<>(List.of("good", "kaissreich")));
        set(choices, "isInternal", new ArrayList<>(List.of(false, false)));
        set(game, "gameScenarios", choices);
        var publishedCivs = new ArrayList<>();
        var publishedProvince = allocate(Province.class);
        var publishedProvinces = new ArrayList<>(List.of(publishedProvince));
        set(game, "lCivs", publishedCivs);
        set(game, "lProvinces", publishedProvinces);
        set(game, "iProvincesSize", 6596);
        set(game, "scenarioMapLoadedPath", sameMap ? "Earth/" : "Other/");
        set(game, "scenarioMapLoadedProvinces", 6596);
        set(game, "scenarioMapLoadedRow", detachedSave ? -1 : 0);
        set(game, "scenarioMapLoadedTag", detachedSave ? "archived-tag" : "good");
        var scenarioIdentity = field(Game.class, "campaignIdentity399s");
        var publishedIdentity = allocate(scenarioIdentity.getType());
        set(game, "scenarioMapLoadedIdentity", publishedIdentity);
        game.setScenarioID(1);

        boolean success = (boolean) Game.class.getDeclaredMethod("tryLoadScenario", boolean.class)
                .invoke(game, false);
        int expectedRow = !sameMap ? 1 : detachedSave ? -1 : 0;
        String expectedTag = !sameMap ? "kaissreich" : detachedSave ? "archived-tag" : "good";
        if (success || get(game, "lCivs") != publishedCivs
                || get(game, "lProvinces") != publishedProvinces
                || game.getScenarioID() != expectedRow || !expectedTag.equals(get(choices, "sActiveScenarioTag"))
                || sameMap && scenarioIdentity.get(game) != publishedIdentity
                || !sameMap && scenarioIdentity.get(game) != null
                || CFG.toast.message == null || !CFG.toast.message.contains("4397")
                || !activeReads.equals(List.of("map/Earth/scenarios/kaissreich/kaissreich",
                        "map/Earth/scenarios/kaissreich/kaissreich_PD"))) {
            throw new AssertionError("rejection mutated the published world, selected row or file source");
        }
        System.out.printf("PASS actual Game.tryLoadScenario: sameMap=%s detachedSave=%s return=%s row=%d tag=%s prior world fields unchanged · %s%n",
                sameMap, detachedSave, success, game.getScenarioID(), expectedTag, CFG.toast.message);
    }

    public static void main(String[] args) throws Exception {
        Path scenario = Path.of(args[0]);
        Path local = Path.of(args[1]);
        test(scenario, local, true, false);
        test(scenario, local, false, false);
        test(scenario, local, true, true);
    }
}
