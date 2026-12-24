package age.of.civilizations2.jakowski.lukasz;

/** Menu controls for the normal playlist. PBMusic owns forced playback. */
public final class StartupMusic399s10 {
    private static final String DEFAULT_TITLE = "帝国军乐广播";
    private static final String[] HISTORY = new String[16];
    private static int head;
    private static int count;
    private static SoundsManager owner;
    private static int invalidId = -1;
    private static String cachedFile;
    private static String cachedTitle = DEFAULT_TITLE;

    private StartupMusic399s10() {}

    private static SoundsManager manager() {
        SoundsManager current = CFG.soundsManager;
        if (owner != current) {
            owner = current;
            head = count = 0;
            invalidId = -1;
        }
        return current;
    }

    // The playlist is private. Remember a failed lookup so an out-of-range
    // index cannot create an exception on every frame.
    private static String currentFile(SoundsManager music) {
        if (music == null) return null;
        int id = music.getCurrentMusicID();
        if (id < 0 || id == invalidId) return null;
        try {
            String file = music.getCurrentMusicName();
            invalidId = -1;
            return file;
        } catch (RuntimeException unavailable) {
            invalidId = id;
            return null;
        }
    }

    public static String getCurrentTitle() {
        StartupConfig399s10.ensureLoaded();
        String fallback = StartupConfig399s10.defaultMusic;
        if (fallback == null || fallback.isEmpty()) fallback = DEFAULT_TITLE;
        try {
            String file = currentFile(manager());
            if (file == null || file.isEmpty()) return fallback;
            if (!file.equals(cachedFile)) {
                String name = file.trim();
                int end = name.length() - 4;
                if (end >= 0 && (name.regionMatches(true, end, ".ogg", 0, 4)
                        || name.regionMatches(true, end, ".mp3", 0, 4))) {
                    name = name.substring(0, end);
                }
                name = name.replace('_', ' ').trim();
                cachedTitle = name;
                cachedFile = file;
            }
            return cachedTitle.isEmpty() ? fallback : cachedTitle;
        } catch (RuntimeException unavailable) {
            return fallback;
        }
    }

    public static void nextTrack() {
        try {
            SoundsManager music = manager();
            if (music == null || PBMusic.isForced()) return;
            String file = currentFile(music);
            invalidId = -1;
            music.loadNextMusic();
            if (file != null && !file.isEmpty()) {
                HISTORY[head] = file;
                head = (head + 1) % HISTORY.length;
                if (count < HISTORY.length) count++;
            }
        } catch (RuntimeException unavailable) {
            // The audio backend can be unavailable during startup.
        }
    }

    public static void prevTrack() {
        try {
            SoundsManager music = manager();
            if (music == null || PBMusic.isForced()) return;
            invalidId = -1;
            if (count == 0) {
                music.loadNextMusic();
            } else {
                int previous = (head + HISTORY.length - 1) % HISTORY.length;
                music.loadNextMusic(HISTORY[previous]);
                HISTORY[previous] = null;
                head = previous;
                count--;
            }
        } catch (RuntimeException unavailable) {
            // Keep the previous entry if playback failed.
        }
    }

    public static void playClick() {
        try {
            SoundsManager music = CFG.soundsManager;
            if (music != null) music.playSound(SoundsManager.SOUND_CLICK);
        } catch (RuntimeException unavailable) {
            // UI interaction must also work without audio.
        }
    }
}