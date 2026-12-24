package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// Desktop campaign input and message sink. The real disk and SaveStore code
// are loaded from dex2jar. No game installation is used as a save destination.
final class CFG {
    static final AoCMap map = new AoCMap();
    static final List<Throwable> diagnostics = new ArrayList<>();
    static boolean readLocalFiles() { return false; }
    static void exceptionStack(Throwable error) { diagnostics.add(error); }
}

final class AoCMap {
    String getFile_ActiveMap_Path() { return "fixture/"; }
}

final class PBEditSafety {
    static final List<String> notices = new ArrayList<>();
    static void toast(String notice) { notices.add(notice); }
}

final class SaveManager {
    static final String BASE = "saves/games/fixture/";
    static String saveTag;
    static boolean gameSaved;
    static boolean saveRequest;
    static void saveBody399s() throws IOException {
        FileHandle root = Gdx.files.local(BASE);
        FileHandle index = root.child("Age_of_Civilizations");
        String catalogue = index.exists() ? index.readString("UTF-8") : "";
        SaveStore399s.text(root.child(saveTag + "/part1"), "saved part1", false, "UTF-8");
        SaveStore399s.text(root.child(saveTag + "/part2"), "saved part2", false, "UTF-8");
        FileHandle timeline = root.child(saveTag + "/TS/TURN");
        FileHandle counter = timeline.child("Age_of_Civilizations");
        int frame = SaveStore399s.nextTimelapse(counter);
        SaveStore399s.text(timeline.child(saveTag + "_C_" + frame), "new frame " + frame, false, "UTF-8");
        SaveStore399s.text(counter, Integer.toString(frame), false, "UTF-8");
        SaveStore399s.text(index, SaveDisk399s.register(catalogue, saveTag), false, "UTF-8");
        SaveStore399s.commit();
        gameSaved = true;
    }
}

final class Game_NewGame {
    int index = -1;
    String payload;

    void loadGame(int row) {
        try {
            Path base = Gdx.files.local(SaveManager.BASE).file().toPath();
            String tag = Files.readString(base.resolve("Age_of_Civilizations")).split(";")[row];
            index = row;
            payload = Files.readString(base.resolve(tag).resolve("part1"));
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }
}
