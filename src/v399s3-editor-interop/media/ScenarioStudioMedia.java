package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import java.io.File;
import java.io.IOException;
import java.util.Objects;

final class ScenarioStudioMedia {
    private static final String SHARED = "studio-assets/";
    private static final String FOCUS = "frontline/focuses/";
    private static final String ATLAS = "frontline/focus392/";
    private static final String SPECIAL_FOCUS = FOCUS + "scenario/";
    private static final String GFX_EVENT = "gfx/events/";
    private static final String UI_EVENT = "UI/events/";
    private static final String LEADER = "game/leaders/";
    private static final String PORTRAIT = "game/leadersIMG/";
    private static long revision;
    private static Scope focusScope;
    private static Scope portraitScope;
    private static long focusRevision;
    private static long portraitRevision;

    private ScenarioStudioMedia() {}

    static synchronized void changed() {
        revision++;
        ScenarioFocusAuthority.invalidate();
    }

    static synchronized void beforeFocus() {
        Scope current = scope(Gdx.files);
        if (!Objects.equals(focusScope, current) || focusRevision != revision) {
            focusScope = current;
            focusRevision = revision;
            FocusIcons399n.invalidate();
        }
    }

    static synchronized boolean portraitChanged() {
        Scope current = scope(Gdx.files);
        boolean changed = !Objects.equals(portraitScope, current) || portraitRevision != revision;
        portraitScope = current;
        portraitRevision = revision;
        return changed;
    }

    static FileHandle eventInternal(Files files, String path) {
        if (!relative(path)) return invalid(files);
        if (path.startsWith("map/")) {
            int events = path.indexOf("/events/", path.indexOf("/scenarios/") + 1);
            if (events < 0 || !path.contains("/scenarios/")) return invalid(files);
            String name = path.substring(events + "/events/".length());
            FileHandle direct = owned(scope(files), "events/" + name, false);
            return direct == null ? invalid(files) : direct;
        }
        if (!path.startsWith(GFX_EVENT) && !path.startsWith(UI_EVENT)) return files.internal(path);
        String name = path.substring(path.startsWith(GFX_EVENT) ? GFX_EVENT.length() : UI_EVENT.length());
        Scope selection = scope(files);
        FileHandle direct = owned(selection, "events/" + name, false);
        if (direct == null) direct = owned(selection, SHARED + GFX_EVENT + name, false);
        if (direct == null) direct = owned(selection, SHARED + UI_EVENT + name, false);
        return direct == null ? files.internal(path) : direct;
    }

    static FileHandle publicInternal(Files files, String path) {
        if (!relative(path)) return invalid(files);
        FileHandle scoped = shared(scope(files), path);
        return scoped == null ? files.internal(path) : scoped;
    }

    static FileHandle leaderFile(String path) {
        Files files = Gdx.files;
        return publicPreferred(files, path, CFG.readLocalFiles());
    }

    static FileHandle publicLocal(Files files, String path) {
        return publicPreferred(files, path, true);
    }

    static FileHandle publicOverrideLocal(Files files, String path) {
        if (!relative(path)) return invalid(files);
        FileHandle scoped = shared(scope(files), path);
        return scoped == null ? files.local(path) : scoped;
    }

    private static FileHandle publicPreferred(Files files, String path, boolean local) {
        if (!relative(path)) return invalid(files);
        FileHandle scoped = shared(scope(files), path);
        if (scoped != null) return scoped;
        if (local) {
            FileHandle override = files.local(path);
            if (override.exists() && !override.isDirectory()) return override;
        }
        return files.internal(path);
    }

    static FileHandle leaderDirectory() {
        return owned(scope(Gdx.files), SHARED + "game/leaders", true);
    }

    static FileHandle focusOverride(String path) {
        if (!relative(path) || !path.startsWith(FOCUS)) return null;
        Scope selection = scope(Gdx.files);
        if (path.startsWith(SPECIAL_FOCUS)) {
            return owned(selection, path.substring(SPECIAL_FOCUS.length()), false);
        }
        FileHandle icon = shared(selection, path);
        if (icon == null && path.startsWith(FOCUS + "atlas")) {
            icon = owned(selection, SHARED + ATLAS + path.substring(FOCUS.length()), false);
        }
        return icon;
    }

    static FileHandle missingScenarioFocus(String path) {
        if (!path.startsWith(SPECIAL_FOCUS)) return null;
        FileHandle handle = scopedHandle(scope(Gdx.files), path.substring(SPECIAL_FOCUS.length()));
        return handle == null || handle.isDirectory() ? null : handle;
    }

    static boolean hasFocusOverride(String reference) {
        String path = focusReference(reference);
        return path != null && focusOverride(FOCUS + path) != null;
    }

    static boolean validFocusReference(String reference) {
        return focusReference(reference) != null;
    }

    private static String focusReference(String reference) {
        if (reference == null) return null;
        String path = reference.trim().replace('\\', '/');
        if (path.startsWith("/assets/")) path = path.substring(1);
        for (String prefix : new String[] {"assets/", "frontline/"}) {
            if (path.startsWith(prefix)) path = path.substring(prefix.length());
        }
        for (String prefix : new String[] {"focuses/", "focus392/", "gfx/goals/"}) {
            if (path.startsWith(prefix)) {
                path = path.substring(prefix.length());
                break;
            }
        }
        int atlas = path.indexOf('#');
        if (atlas >= 0) path = path.substring(0, atlas);
        return relative(path) ? path : null;
    }

    static boolean validFocusPath(String path) {
        return relative(path);
    }

    private static FileHandle shared(Scope selection, String path) {
        if (path.startsWith(FOCUS) || path.startsWith(LEADER) || path.startsWith(PORTRAIT)
                || path.startsWith(GFX_EVENT) || path.startsWith(UI_EVENT)) {
            return owned(selection, SHARED + path, false);
        }
        return null;
    }

    private static FileHandle invalid(Files files) {
        return files.internal("studio-assets/<invalid>");
    }

    private static FileHandle owned(Scope selection, String path, boolean directory) {
        FileHandle handle = scopedHandle(selection, path);
        try {
            return handle != null && handle.exists() && handle.isDirectory() == directory ? handle : null;
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private static FileHandle scopedHandle(Scope selection, String path) {
        if (selection == null || !relative(path)) return null;
        String name = selection.root + path;
        try {
            FileHandle handle = selection.internal ? selection.files.internal(name) : selection.files.local(name);
            if (!selection.internal) {
                File base = selection.files.local("").file().getCanonicalFile();
                if (!new File(base, name).equals(handle.file().getCanonicalFile())) return null;
            }
            return handle;
        } catch (IOException | RuntimeException failure) {
            return null;
        }
    }

    private static Scope scope(Files files) {
        Game game = CFG.game;
        AoCMap map = CFG.map;
        if (files == null || game == null || map == null) return null;
        int active = map.getActiveMapID();
        if (active < 0 || active >= map.getNumOfMaps()) return null;
        String mapPath = map.getFile_ActiveMap_Path();
        if (mapPath == null || !mapPath.endsWith("/") || !relative(mapPath.substring(0, mapPath.length() - 1))) {
            return null;
        }

        if (CFG.menuManager != null && CFG.menuManager.getInGameView()) {
            CampaignIdentity399s$Identity saved = game.campaignIdentity399s;
            if (saved != null && saved.restored) {
                if (!mapPath.equals(saved.map) || (saved.source != CampaignIdentity399s.INTERNAL
                        && saved.source != CampaignIdentity399s.LOCAL)) return null;
                return scoped(files, mapPath, saved.tag, saved.source == CampaignIdentity399s.INTERNAL);
            }
        }

        Game_Scenarios rows = game.getGameScenarios();
        int index = game.getScenarioID();
        if (rows == null || rows.lScenarios_TagsList == null || rows.isInternal == null || index < 0
                || index >= rows.lScenarios_TagsList.size() || index >= rows.isInternal.size()
                || rows.isInternal.get(index) == null) return null;
        return scoped(files, mapPath, rows.getScenarioTag(index), rows.getScenarioIsInternal(index));
    }

    private static Scope scoped(Files files, String mapPath, String tag, boolean internal) {
        return ScenarioIndex399s.isTag(tag) ? new Scope(files, "map/" + mapPath + "scenarios/" + tag + "/", internal)
                : null;
    }

    private static boolean relative(String path) {
        if (path == null || path.isEmpty() || path.length() > 1024 || path.indexOf('\\') >= 0
                || path.indexOf(':') >= 0) return false;
        int start = 0;
        for (int i = 0; i <= path.length(); i++) {
            if (i < path.length() && path.charAt(i) != '/') {
                if (Character.isISOControl(path.charAt(i))) return false;
                continue;
            }
            int length = i - start;
            if (length == 0 || length <= 2 && path.charAt(start) == '.'
                    && (length == 1 || path.charAt(start + 1) == '.')) return false;
            start = i + 1;
        }
        return true;
    }

    private static final class Scope {
        final Files files;
        final String root;
        final boolean internal;

        Scope(Files files, String root, boolean internal) {
            this.files = files;
            this.root = root;
            this.internal = internal;
        }

        @Override public boolean equals(Object object) {
            if (!(object instanceof Scope)) return false;
            Scope other = (Scope) object;
            return files == other.files && internal == other.internal && root.equals(other.root);
        }

        @Override public int hashCode() {
            return Objects.hash(System.identityHashCode(files), root, internal);
        }
    }
}
