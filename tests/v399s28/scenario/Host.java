package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.Arrays;

// Platform boundary. The index, scenario list, events manager and loaders all come from the DEX.
final class CFG {
    static final Game game = new Game();
    static final AoCMap map = new AoCMap();
    static final EventsManager eventsManager = new EventsManager();
    static byte[] expectedEvent;
    static Object decoded;

    static boolean isDesktop() { return false; }
    static boolean readLocalFiles() { return true; }
    static String extraRandomTag() { return ""; }

    static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        if (!Arrays.equals(bytes, expectedEvent)) throw new AssertionError("unexpected serialized input");
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            decoded = stream.readObject();
            return decoded;
        }
    }

    static void exceptionStack(Throwable failure) { throw new AssertionError(failure); }
}

final class Game {
    private int id = -1;
    private final Game_Scenarios scenarios = new Game_Scenarios();
    int getScenarioID() { return id; }
    void setScenarioID(int index) { id = index; }
    Game_Scenarios getGameScenarios() { return scenarios; }
}

final class AoCMap {
    String getFile_ActiveMap_Path() { return "Earth/"; }
}

final class HostFiles implements Files {
    public FileHandle getFileHandle(String path, FileType type) {
        return new FileHandle(path, type) {
            @Override public File file() {
                return new File(type().name().toLowerCase(java.util.Locale.ROOT), path());
            }
        };
    }

    public FileHandle internal(String path) { return getFileHandle(path, FileType.Internal); }
    public FileHandle local(String path) { return getFileHandle(path, FileType.Local); }
    public FileHandle external(String path) { return getFileHandle(path, FileType.External); }
    public FileHandle absolute(String path) { throw new UnsupportedOperationException(path); }
    public FileHandle classpath(String path) { throw new UnsupportedOperationException(path); }
    public String getExternalStoragePath() { return "external/"; }
    public String getLocalStoragePath() { return "local/"; }
    public boolean isExternalStorageAvailable() { return true; }
    public boolean isLocalStorageAvailable() { return true; }
}
