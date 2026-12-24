package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CFG {
    public static final Game game = new Game();
    public static final AoCMap map = new AoCMap();
    public static final EventsManager eventsManager = new EventsManager();
    public static final List<String> diagnostics = new ArrayList<>();
    public static String CREATE_SCENARIO_GAME_DATA_TAG = "custom";
    public static String CREATE_SCENARIO_NAME;
    public static String CREATE_SCENARIO_AUTHOR;
    public static String CREATE_SCENARIO_WIKI;
    public static final Game_Ages gameAges = ages();
    public static final Province_Cores_GameData province_Cores_GameData = new Province_Cores_GameData();
    public static final Save_Scenarios_Zetvl scenarioZetvl = new Save_Scenarios_Zetvl();
    public static final HolyRomanEmpire_Manager holyRomanEmpire_Manager = hre();
    public static final List<Object> lCreateScenario_TechnologyBContinents = new ArrayList<>();
    public static final Pallet_Manager palletManager = allocate(Pallet_Manager.class);

    // The production constructors load graphics and map assets; the save fixture only needs model data.
    static <T> T allocate(Class<T> type) {
        try {
            var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            var unsafe = (sun.misc.Unsafe) field.get(null);
            return type.cast(unsafe.allocateInstance(type));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static HolyRomanEmpire_Manager hre() {
        var manager = allocate(HolyRomanEmpire_Manager.class);
        manager.holyRomanEmpire = new HolyRomanEmpire_GameData();
        return manager;
    }

    private static Game_Ages ages() {
        var ages = allocate(Game_Ages.class);
        try {
            var field = Game_Ages.class.getDeclaredField("lAges");
            field.setAccessible(true);
            field.set(ages, Collections.singletonList(null));
            return ages;
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    public static byte[] serialize(Object object) throws IOException {
        var buffer = new ByteArrayOutputStream();
        try (var stream = new UTF8ObjectOutputStream(buffer)) {
            stream.writeObject(object);
        }
        return buffer.toByteArray();
    }

    public static Object deserialize(byte[] data) throws IOException, ClassNotFoundException {
        try (var stream = new UTF8ObjectInputStream(new ByteArrayInputStream(data))) {
            return stream.readObject();
        }
    }

    public static boolean LOGS = true;
    static boolean desktop;

    public static boolean readLocalFiles() { return !desktop; }
    public static String extraRandomTag() { return "test"; }
    public static boolean isDesktop() { return desktop; }
    public static List<String> getFileNames(String path) {
        requireDesktop();
        List<String> names = new ArrayList<>();
        for (FileHandle child : Gdx.files.internal(path).list()) {
            names.add(child.name());
        }
        return names;
    }

    private static void requireDesktop() {
        if (!desktop) throw new AssertionError("Android unexpectedly scanned the desktop directory");
    }

    public static void exceptionStack(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            diagnostics.add(cause.toString());
        }
    }
}
