package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.IOException;

class CFG {
    static Game game;
    static Ideologies_Manager ideologiesManager;
    static Game_Ages gameAges;
    static Pallet_Manager palletManager;
    static ViewsManager viewsManager = new ViewsManager();
    static final EventsManager eventsManager = new EventsManager();
    static AoCMap map = new AoCMap();
    static Toast toast = new Toast();
    static MenuManager menuManager;
    static boolean LOGS;
    static String sLoading;
    static int GAME_WIDTH = 1280, GAME_HEIGHT = 720, BUTTON_HEIGHT = 32, PADDING = 4;
    static SettingsManager settingsManager;
    static boolean isDesktop() { return false; }
    static String extraRandomTag() { return "headless"; }
    static boolean isAndroid() { return true; }
    static boolean readLocalFiles() { return true; }
    static void setRender_3(boolean render) {}


    static void exceptionStack(Throwable throwable) {
        throwable.printStackTrace(System.out);
    }

    static byte[] serialize(Object value) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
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
    static boolean GAME_CRASHED_LOADED_MIN_SCALE;
    Map_Scroll getMapScroll() { return new Map_Scroll(); }
    Map_Scale getMapScale() { return new Map_Scale(); }
    Map_BG getMapBG() { return new Map_BG(); }
    Map_Coordinates getMapCoordinates() { return new Map_Coordinates(); }
    String path;

    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    String getMapDefaultScenario(int ignored) { return "kaissreich"; }
    String getMapTag(int index) { return "Earth"; }
    int getMapNumOfProvinces(int ignored) { return 6596; }
    Map_TouchManager getMapTouchManager() { return null; }
    String getFile_ActiveMap_Path() {
        return path;
    }
}

class Toast {
    String message;

    public void setInView(String message) {
        this.message = message;
    }
}

// UI graphics are outside this transition probe. MenuManager still creates and registers this page.
class Menu_Main extends SliderMenu {}
class Game_Render {
    static void updateRenderer() {}
}
class Map_Scroll {
    void stopScrollingTheMap() {}
    void updateEnableBackroundAnimation() {}
}
class Map_Scale {
    static float MINSCALE = 1;
    void setCurrentScale(float value) {}
}
class Map_Coordinates {
    void setNewPosX(int value) {}
    void setNewPosY(int value) {}
    void updateMinMaxPosY() {}
}
class Map_BG {
    int getWidth() { return 4440; }
    int getHeight() { return 2600; }
    int getMapScale() { return 5; }
}

// Rendering changes caused by selecting the export row are outside this file-format probe.
class ViewsManager {
    void disableAllViews() {}
}
