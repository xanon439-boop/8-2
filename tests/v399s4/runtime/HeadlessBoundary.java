package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static Toast toast = new Toast();
    static MenuManager menuManager;
    static EventsManager eventsManager;
    static boolean LOGS;
    static boolean FILL_THE_MAP;
    static String sLoading;
    static Color COLOR_TEXT_MODIFIER_NEGATIVE;

    static boolean isDesktop() { return false; }
    static boolean readLocalFiles() { return true; }
    static void exceptionStack(Throwable throwable) {}

    static byte[] serialize(Object value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (UTF8ObjectOutputStream stream = new UTF8ObjectOutputStream(bytes)) {
            stream.writeObject(value);
        }
        return bytes.toByteArray();
    }

    static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        return new UTF8ObjectInputStream(new ByteArrayInputStream(bytes)).readObject();
    }
}

class AoCMap {
    String path = "Earth/";

    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    String getMapTag(int index) { return "Earth"; }
    String getFile_ActiveMap_Path() { return path; }
}

class Toast {
    String message;

    public void setInView(String message) { this.message = message; }
    public void setInView(String message, Color color) { this.message = message; }
    public void setTimeInView(int milliseconds) {}
}
