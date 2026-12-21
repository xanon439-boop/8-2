package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;

public final class Hoi4Sound515 {
    private static final String[] NAMES = {
        "click.wav", "tab.wav", "close.wav", "province.wav", "pause.wav", "speed.wav",
        "move.wav", "diplo.wav", "war.wav", "focus_start.wav", "focus_done.wav", "research.wav"
    };
    private static final Sound[] sounds = new Sound[NAMES.length];
    private static final boolean[] missing = new boolean[NAMES.length];
    private static final long[] last = new long[NAMES.length];
    private static Application owner;

    private Hoi4Sound515() {}

    private static int slotFor(int id) {
        if (id == SoundsManager.SOUND_CLICK) return 0;
        if (id == SoundsManager.SOUND_CLICK2) return 1;
        if (id == SoundsManager.SOUND_CLICK3) return 2;
        if (id == SoundsManager.SOUND_PROVINCE) return 3;
        if (id == SoundsManager.SOUND_PLAY) return 4;
        if (id == SoundsManager.SOUND_MOVE_ARMY
                || id == SoundsManager.SOUND_MOVE_ARMY2
                || id == SoundsManager.SOUND_ACTION_MOVE
                || id == SoundsManager.SOUND_MOVE_REGROUP) return 6;
        if (id == SoundsManager.SOUND_DIPLOMACY
                || id == SoundsManager.SOUND_SEND
                || id == SoundsManager.SOUND_SEND2
                || id == SoundsManager.SOUND_SEND3
                || id == SoundsManager.SOUND_SEND4) return 7;
        if (id == SoundsManager.SOUND_WAR
                || id == SoundsManager.SOUND_WAR2
                || id == SoundsManager.SOUND_INVADE) return 8;
        if (id == SoundsManager.SOUND_START_FOCUS) return 9;
        if (id == SoundsManager.SOUND_COMPLETE_FOCUS) return 10;
        if (id == SoundsManager.SOUND_TECHNOLOGY) return 11;
        return -1;
    }

    public static boolean tryPlay(SoundsManager sm, int soundId, float volumeScale) {
        int slot = slotFor(soundId);
        return slot >= 0 && play(sm, slot, volumeScale);
    }

    public static void playClock(boolean isPause) {
        play(CFG.soundsManager, isPause ? 4 : 5, 1f);
    }

    private static synchronized boolean play(SoundsManager sm, int slot, float scale) {
        if (owner != Gdx.app) {
            // Old audio handles belong to a different backend.
            reset(false);
            owner = Gdx.app;
        }
        if (sm == null) return false;
        try {
            float volume = sm.getSoundsVolume() * sm.getMasterVolume() * scale;
            if (volume <= 0.001f) return true;
            if (missing[slot] || Gdx.audio == null || Gdx.files == null) return false;
            Sound sound = sounds[slot];
            if (sound == null) {
                FileHandle file = Gdx.files.internal("hoi4_sfx/" + NAMES[slot]);
                if (!file.exists() || (sound = Gdx.audio.newSound(file)) == null) {
                    missing[slot] = true;
                    return false;
                }
                sounds[slot] = sound;
            }
            long now = System.currentTimeMillis();
            if (now >= last[slot] && now - last[slot] < 45L) return true;
            if (sound.play(volume) < 0L) return false;
            last[slot] = now;
            return true;
        } catch (RuntimeException ignored) {
            if (sounds[slot] == null) missing[slot] = true;
            return false;
        }
    }

    public static synchronized void dispose() {
        reset(owner == Gdx.app);
        owner = null;
    }

    private static void reset(boolean release) {
        for (int i = 0; i < sounds.length; i++) {
            if (release && sounds[i] != null) {
                try {
                    sounds[i].dispose();
                } catch (RuntimeException ignored) {
                    // Continue clearing the remaining slots.
                }
            }
            sounds[i] = null;
            missing[i] = false;
            last[i] = 0L;
        }
    }
}
