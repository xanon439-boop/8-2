package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Set;

/** Owns the panel textures. Call from the LibGDX render thread. */
public final class CountryPanelAssets399s9 {
    public static final String DIR = "UI/v399s9_panel/";

    public enum Asset {
        HEADER_PLATE("header_plate.png"),
        POLITICS_FRAME("politics_frame.png"),
        FOCUS_STRIP("focus_strip.png"),
        SPIRIT_SLOT("spirit_slot.png"),
        SECTION_RULE("section_rule.png"),
        DESK_HEADER_PLATE("desk_header_plate.png"),
        DESK_CARD_HEADER("desk_card_header.png"),
        HOI4_BTN_STEEL("hoi4_btn_steel.png"),
        HOI4_BTN_CLOSE("hoi4_btn_close.png"),
        HOI4_BTN_ACCEPT("hoi4_btn_accept.png"),
        HOI4_LEADER_FRAME("hoi4_leader_frame.png"),
        HOI4_TENSION_RING("hoi4_tension_ring.png"),
        HOI4_FLAG_FRAME("hoi4_flag_frame.png"),
        HOI4_ARMY_CARD("hoi4_army_card.png"),
        HOI4_SPIRIT_MEDALLION("hoi4_spirit_medallion.png"),
        HOI4_NEWS_HEADER("hoi4_news_header.png"),
        HOI4_CITY_GLOW("hoi4_city_glow.png");

        public final String file;

        Asset(String file) {
            this.file = file;
        }
    }

    public interface Loader {
        /** Returns a texture whose ownership passes to the cache, or null for a missing asset. */
        Texture load(String path);
    }

    public static final class Real implements Loader {
        @Override
        public Texture load(String path) {
            if (Gdx.files == null) {
                return null;
            }
            try {
                FileHandle file = Gdx.files.internal(path);
                return file != null && file.exists() ? new Texture(file) : null;
            } catch (RuntimeException unavailable) {
                return null;
            }
        }
    }

    private static final Object MISS = new Object();
    private static final HashMap<Asset, Object> CACHE = new HashMap<Asset, Object>();
    private static Loader loader = new Real();
    private static Image cityGlow;

    private CountryPanelAssets399s9() {}

    /** Returns a borrowed texture. Missing assets are also cached until clear(). */
    public static synchronized Texture get(Asset asset) {
        if (asset == null) {
            return null;
        }
        Object result = CACHE.get(asset);
        if (result == null) {
            Texture texture = loader.load(DIR + asset.file);
            result = texture == null ? MISS : texture;
            CACHE.put(asset, result);
        }
        return result == MISS ? null : (Texture) result;
    }

    static synchronized Image getCityGlow() {
        if (cityGlow == null) {
            Texture texture = get(Asset.HOI4_CITY_GLOW);
            if (texture != null) {
                cityGlow = new Image(texture);
            }
        }
        return cityGlow;
    }

    /** Replaces the loader for tests. Pass null to restore the LibGDX loader. */
    public static synchronized void setLoaderForTesting(Loader replacement) {
        clear();
        loader = replacement != null ? replacement : new Real();
    }

    /** Invalidates borrowed references and lets the next get reload every requested asset. */
    public static synchronized void clear() {
        Set<Texture> owned = Collections.newSetFromMap(new IdentityHashMap<Texture, Boolean>());
        for (Object cached : CACHE.values()) {
            if (cached != MISS) {
                owned.add((Texture) cached);
            }
        }
        CACHE.clear();
        cityGlow = null;
        RuntimeException firstFailure = null;
        for (Texture texture : owned) {
            try {
                texture.dispose();
            } catch (RuntimeException failure) {
                if (firstFailure == null) {
                    firstFailure = failure;
                } else if (failure != firstFailure) {
                    firstFailure.addSuppressed(failure);
                }
            }
        }
        if (firstFailure != null) {
            throw firstFailure;
        }
    }

    public static void dispose() {
        clear();
    }
}
