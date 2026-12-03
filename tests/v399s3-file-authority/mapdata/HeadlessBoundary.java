package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.IOException;

class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static Toast toast = new Toast();
    static MenuManager menuManager;
    static boolean LOGS;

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
}

class Toast {
    String message;

    public void setInView(String message) {
        this.message = message;
    }
}
