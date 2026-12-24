package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.allocate;
import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.field;
import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.get;
import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.set;

public final class ColdStartupFailureProbe {
    private static final String MAIN = "map/Earth/scenarios/kaissreich/kaissreich";
    private static final int PROVINCES = 6596;
    private static final int SCENARIO_STEP = 3 * PROVINCES + 18;

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[1]);
        stageAuthorFiles(Path.of(args[0]), directory);
        rejects(directory, false);
        rejects(directory, true);
        accepts(directory, false);
        accepts(directory, true);
    }

    private static void stageAuthorFiles(Path archive, Path directory) throws Exception {
        try (ZipFile zip = new ZipFile(archive.toFile());
             var main = zip.getInputStream(zip.getEntry("kaissreich/kaissreich"));
             var owners = zip.getInputStream(zip.getEntry("kaissreich/kaissreich_PD"))) {
            byte[] mainData = main.readAllBytes();
            byte[] ownersData = owners.readAllBytes();
            java.nio.file.Files.write(directory.resolve("startup-main"), mainData);
            java.nio.file.Files.write(directory.resolve("startup-full-owners"), ownersData);
            var scenario = (Scenario_GameData) CFG.deserialize(mainData);
            // This headless map has no province geometry. Use the supported unmarked scenario variant.
            set(scenario, "depositsMapKey", null);
            try (var stream = new ObjectOutputStream(java.nio.file.Files.newOutputStream(directory.resolve("startup-legal-main")))) {
                stream.writeObject(scenario);
            }

            var ownership = (Scenario_GameData_Province2) CFG.deserialize(ownersData);
            set(ownership, "lProvinceOwners", new ArrayList<>(ownership.getProvinceOwners().subList(0, 4397)));
            try (var stream = new ObjectOutputStream(java.nio.file.Files.newOutputStream(directory.resolve("startup-short-owners")))) {
                stream.writeObject(ownership);
            }
        }
    }

    private static Game game(boolean bundled) throws Exception {
        Game game = allocate(Game.class);
        Game_Scenarios rows = allocate(Game_Scenarios.class);
        set(rows, "lScenarios_TagsList", new ArrayList<>(List.of("kaissreich")));
        set(rows, "isInternal", new ArrayList<>(List.of(bundled)));
        set(game, "gameScenarios", rows);
        set(game, "iProvincesSize", PROVINCES);
        set(game, "lCivs", new ArrayList<>());
        set(game, "lProvinces", new ArrayList<>());
        game.setScenarioID(0);
        CFG.map.path = "Earth/";
        CFG.game = game;
        CFG.toast.message = null;
        return game;
    }

    private static void rejects(Path directory, boolean bundled) throws Exception {
        Game game = game(bundled);
        List<String> reads = new ArrayList<>();
        List<Throwable> reports = new ArrayList<>();
        mount(directory, false, reads, reports);
        StartupLoad.reset();
        CFG.menuManager = new MenuManager();
        int startupView = (Integer) get(CFG.menuManager, "viewID");
        Menu_InitGame startup = (Menu_InitGame) CFG.menuManager.getActiveMenu().get(0);
        set(startup, "iStepID", SCENARIO_STEP);
        var constructor = Class.forName(Menu_InitGame.class.getName() + "$1").getDeclaredConstructor(Menu_InitGame.class);
        constructor.setAccessible(true);
        Runnable frame = (Runnable) constructor.newInstance(startup);
        Object civs = get(game, "lCivs");
        Object provinces = get(game, "lProvinces");
        frame.run();
        frame.run();

        String source = bundled ? "Internal" : "Local";
        check(reads.equals(List.of(source + " " + MAIN, source + " " + MAIN + "_PD")),
                "cold failure reads the selected main file and ownership exactly once: " + reads);
        check((Integer) get(startup, "iStepID") == -1
                        && (Integer) get(CFG.menuManager, "viewID") == startupView
                        && (Integer) get(CFG.menuManager, "MAINMENU") == -1,
                "cold failure stops on the startup page without initializing the main menu");
        check(reports.size() == 1, "the repeated startup runnable reports only once");
        Throwable problem = reports.get(0);
        check(problem.getCause() instanceof IOException && problem.getCause().getMessage().contains("4397")
                        && problem.getMessage().contains(source + " " + MAIN + "_PD"),
                "the displayed failure preserves the original cause and source: " + problem);
        check(CFG.sLoading != null && CFG.sLoading.contains("启动失败") && CFG.sLoading.contains("4397"),
                "startup overlay includes the failed ownership check");
        String diskReport = java.nio.file.Files.readString(directory.resolve("startup-error.txt"));
        check(diskReport.contains(source + " " + MAIN + "_PD") && diskReport.contains("java.io.IOException"),
                "startup file records the full source and original exception");
        check(get(game, "lCivs") == civs && get(game, "lProvinces") == provinces && game.getScenarioID() == 0,
                "cold failure leaves the preflight world and row untouched");
        System.out.println("PASS actual cold startup rejects " + source + " once and preserves its root cause");
    }

    private static void accepts(Path directory, boolean bundled) throws Exception {
        Game game = game(bundled);
        List<String> reads = new ArrayList<>();
        mount(directory, true, reads, new ArrayList<>());
        var prepared = ScenarioMapFiles.loadStartupSelected(game, game.getGameScenarios());
        String source = bundled ? "Internal" : "Local";
        check(prepared.main.getCivSize() == 184 && prepared.owners.size() == PROVINCES,
                "the strict loader returns the authored civilization slots and complete ownership table");
        check(reads.equals(List.of(source + " " + MAIN, source + " " + MAIN + "_PD")),
                "valid cold startup preflight reads the selected source once");
        System.out.println("PASS actual strict preflight accepts complete " + source + " scenario data");
    }

    private static void mount(Path directory, boolean legal, List<String> reads, List<Throwable> reports) {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(), new Class<?>[]{Application.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("error") && args.length == 3 && "AoC2 Load".equals(args[0])) {
                        reports.add((Throwable) args[2]);
                    }
                    return null;
                });
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (proxy, method, args) -> {
                    String path = (String) args[0];
                    Files.FileType type = switch (method.getName()) {
                        case "internal" -> Files.FileType.Internal;
                        case "local" -> Files.FileType.Local;
                        default -> throw new AssertionError(method);
                    };
                    if (path.equals(MAIN) || path.equals(MAIN + "_PD")) reads.add(type + " " + path);
                    final String asset = switch (path) {
                        case MAIN -> legal ? "startup-legal-main" : "startup-main";
                        case MAIN + "_PD" -> legal ? "startup-full-owners" : "startup-short-owners";
                        default -> path;
                    };
                    return new FileHandle(path, type) {
                        @Override
                        public File file() {
                            return directory.resolve(asset).toFile();
                        }
                    };
                });
    }

    private static void check(boolean okay, String message) {
        if (!okay) throw new AssertionError(message);
    }
}
