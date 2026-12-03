package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.IOException;

class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static Toast toast = new Toast();
    static MenuManager menuManager;
    static boolean LOGS;
    static String sLoading;
    static int GAME_WIDTH = 1280;
    static int GAME_HEIGHT = 720;

    static boolean isDesktop() {
        return false;
    }

    static void exceptionStack(Throwable throwable) {
        throw new AssertionError(throwable);
    }

    static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        return new UTF8ObjectInputStream(new ByteArrayInputStream(bytes)).readObject();
    }
}

class AoCMap {
    String path;

    String getFile_ActiveMap_Path() {
        return path;
    }

    int getActiveMapID() {
        return 0;
    }

    int getMapNumOfProvinces(int map) {
        return 6596;
    }
}

class Toast {
    String message;

    public void setInView(String message) {
        this.message = message;
    }
}
