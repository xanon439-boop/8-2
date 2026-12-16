package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.util.Arrays;

/** One compressed scale in memory. Avoid ZIP64 and avoid decoding the world at startup. */
public final class EarthMasks399s34 {
    private static final int COUNT = 10596;
    private static int scale;
    private static byte[] active;
    private EarthMasks399s34() {}

    private static int word(byte[] data, int p) {
        return (data[p] & 255) << 24 | (data[p+1] & 255) << 16 |
               (data[p+2] & 255) << 8 | (data[p+3] & 255);
    }

    public static synchronized byte[] read(int s, int id) {
        if (id < 0 || id >= COUNT || (s != 1 && s != 3 && s != 4 && s != 5 && s != 7)) return null;
        if (s != scale) {
            scale = s;
            active = null;
            try {
                FileHandle file = Gdx.files.internal("map/Earth/data/scales/provinces/masks_10596_" + s + ".bin");
                if (!file.exists() || file.length() > 33554432L) return null;
                byte[] data = file.readBytes();
                if (data.length >= 4 * (COUNT + 2) && word(data, 0) == COUNT &&
                        word(data, 4 * (COUNT + 1)) == data.length) active = data;
            } catch (RuntimeException unavailable) {
                return null;
            }
        }
        if (active == null) return null;
        int start = word(active, 4 * (id + 1)), end = word(active, 4 * (id + 2));
        if (start < 4 * (COUNT + 2) || end > active.length || start >= end || end - start > 10485760)
            return null;
        return Arrays.copyOfRange(active, start, end);
    }
}
