package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.graphics.Texture$TextureWrap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FileTextureData;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/** The baked Earth background follows the original Map_BG strip and wrapping calls. */
final class Map393 {
    private static final String ROOT = "map/backgrounds/AoC2_6x";
    private static final String LEGACY_DEM = "map/backgrounds/AoC2_3D/elevation.bin";
    private static final String LAYOUT = "26640 15600 112 8";
    private static final int WIDTH = 2220, HEIGHT = 2600, GUTTER = 8, MAX_TILES = 24;
    private static final long RETRY_NANOS = 1_500_000_000L;
    private static final int[] PROFILE_WIDTH = {2220, 1748, 874};
    private static final int[] PROFILE_HEIGHT = {2600, 2048, 1024};
    private static final String[] PROFILE_SUFFIX = {"", "_2048", "_1024"};
    private static final Layer MID = new Layer(336, 2, 0);
    private static final Layer FINE = new Layer(112, 6, MID.count * 2);

    private static final Map<Integer, Tile> tiles = new LinkedHashMap<>(MAX_TILES, 0.75f, true);
    private static final int TILE_COUNT = FINE.offset + FINE.count * 2;
    private static final BitSet missing = new BitSet(TILE_COUNT);
    private static final BitSet wanted = new BitSet(TILE_COUNT);
    private static final BitSet warm = new BitSet(TILE_COUNT);
    private static final long[] retryAt = new long[TILE_COUNT];
    private static Overview pending;
    private static Map_BG owner;
    private static Overview left, right;
    private static boolean mainPass, prepared;
    private static volatile boolean resetRetries;
    private static GL20 context;
    private static long frame, uploaded = Long.MIN_VALUE;
    private static float viewWidth, viewHeight;
    private static Window middle, high;

    private Map393() {}

    private static final class Pack {
        final FileHandle directory;
        final FileHandle dem;
        final int profile, limit;
        boolean bakedElevation;
        volatile int legacyElevation;

        Pack(FileHandle directory, int profile, int limit) {
            this.directory = directory;
            this.dem = directory.child("elevation.bin");
            this.profile = profile;
            this.limit = limit;
            this.bakedElevation = dem.exists();
        }
    }

    private static final class Overview extends Texture {
        final Pack pack;
        final int side;

        Overview(Pack pack, int side) {
            super(pack.directory.child("overview_" + (side == 0 ? "L" : "R")
                    + PROFILE_SUFFIX[pack.profile] + ".jpg"));
            this.pack = pack;
            this.side = side;
            if (super.getWidth() != PROFILE_WIDTH[pack.profile] || super.getHeight() != PROFILE_HEIGHT[pack.profile]) {
                dispose();
                throw new IllegalArgumentException("Incorrect Earth overview dimensions");
            }
        }

        @Override public int getWidth() { return WIDTH; }
        @Override public int getHeight() { return HEIGHT; }
    }

    private static final class Layer {
        final int span, density, columns, rows, count, offset;

        Layer(int span, int density, int offset) {
            this.span = span;
            this.density = density;
            this.columns = (WIDTH + span - 1) / span;
            this.rows = (HEIGHT + span - 1) / span;
            this.count = columns * rows;
            this.offset = offset;
        }

        String name(int side, int column, int row) {
            if (density == 6) return side + "_" + row + "_" + column + ".jpg";
            return "mid_" + (side == 0 ? "L" : "R") + "_" + column + "_" + row + ".jpg";
        }

        int key(int side, int column, int row) { return offset + side * count + row * columns + column; }
    }

    private static final class Tile {
        final Texture texture;
        final float gutterU, gutterV;

        Tile(Texture texture) {
            this.texture = texture;
            this.gutterU = (float) GUTTER / texture.getWidth();
            this.gutterV = (float) GUTTER / texture.getHeight();
        }
    }

    private static final class TileTexture extends Texture {
        TileTexture(int handle, FileTextureData data) { super(GL20.GL_TEXTURE_2D, handle, data); }
    }

    private static final class Window {
        final float left, top, right, bottom;

        Window(float left, float top, float width, float height) {
            this.left = left;
            this.top = top;
            this.right = left + width;
            this.bottom = top + height;
        }
    }

    private static final class TileRange {
        final int fromColumn, toColumn, fromRow, toRow;

        TileRange(Layer layer, Window window, float x, float top, float scale) {
            float pitch = layer.span * scale;
            fromColumn = Math.max(0, (int) Math.floor((window.left - x) / pitch));
            toColumn = Math.min(layer.columns, (int) Math.ceil((window.right - x) / pitch));
            fromRow = Math.max(0, (int) Math.floor((window.top - top) / pitch));
            toRow = Math.min(layer.rows, (int) Math.ceil((window.bottom - top) / pitch));
        }
    }

    private static final class Request {
        Layer layer;
        int side, column, row;
        float distance = Float.POSITIVE_INFINITY;
        long nextRetry = Long.MAX_VALUE;

        void consider(Layer layer, int side, int column, int row, float distance) {
            if (this.layer != null && (layer.density > this.layer.density
                    || layer == this.layer && distance >= this.distance)) return;
            this.layer = layer;
            this.side = side;
            this.column = column;
            this.row = row;
            this.distance = distance;
        }
    }

    private static boolean defaultEarth() {
        AoCMap map = CFG.map;
        return map != null && "Earth/".equalsIgnoreCase(map.getFile_ActiveMap_Path())
                && "AoC2".equalsIgnoreCase(map.getMapBackgroundName(map.getActiveMapID()));
    }

    private static Overview[] pair() {
        if (!defaultEarth() || Gdx.files == null) return null;
        try {
            FileHandle directory = Gdx.files.internal(ROOT);
            FileHandle layout = directory.child("layout.txt");
            if (!layout.exists() || !LAYOUT.equals(layout.readString("UTF-8").trim().replaceAll("\\s+", " "))) {
                return null;
            }
            int limit = MapBase385.limit();
            for (int profile = 0; profile < PROFILE_HEIGHT.length; profile++) {
                if (limit < PROFILE_HEIGHT[profile]) continue;
                Overview l = null;
                try {
                    Pack pack = new Pack(directory, profile, limit);
                    l = new Overview(pack, 0);
                    return new Overview[] {l, new Overview(pack, 1)};
                } catch (RuntimeException unavailable) {
                    if (l != null) l.dispose();
                }
            }
        } catch (RuntimeException unavailable) {
            return null;
        }
        return null;
    }

    static Texture loadBase(FileHandle original) {
        if (original == null || !defaultEarth()) return null;
        String path = original.path();
        int side;
        if ("map/backgrounds/AoC2_L.png".equals(path)) side = 0;
        else if ("map/backgrounds/AoC2_R.png".equals(path)) side = 1;
        else return null;
        if (pending != null) {
            if (pending.side == side) {
                Overview matched = pending;
                pending = null;
                return matched;
            }
            pending.dispose();
            pending = null;
        }
        Overview[] overviews = pair();
        if (overviews == null) return null;
        pending = overviews[1 - side];
        return overviews[side];
    }

    private static Overview overview(List<?> strips, int side) {
        Object item = strips.get(side);
        if (!(item instanceof Image)) return null;
        Texture texture = ((Image) item).getTexture();
        if (!(texture instanceof Overview)) return null;
        Overview candidate = (Overview) texture;
        return candidate.side == side ? candidate : null;
    }

    private static boolean newPair(List<?> strips) {
        if (strips == null || strips.size() != 2) return false;
        Overview l = overview(strips, 0), r = overview(strips, 1);
        return l != null && r != null && l.pack == r.pack;
    }

    static boolean replaceGrid(Map_BG bg, List<Image> strips, List<List<Image>> grid) {
        if (!defaultEarth() || bg.getWidth_Real() != WIDTH * 2 || bg.getHeight_Real() != HEIGHT) return false;
        if (newPair(strips)) {
            if (!grid.isEmpty()) discardGrid(grid, new ArrayList<>());
            return true;
        }
        Overview[] overviews = pair();
        if (overviews == null) return false;
        Image l, r;
        try {
            l = image(overviews[0]);
            r = image(overviews[1]);
        } catch (RuntimeException unavailable) {
            overviews[0].dispose();
            overviews[1].dispose();
            return false;
        }
        List<Image> previous = new ArrayList<>(strips);
        strips.clear();
        strips.add(l);
        strips.add(r);
        discardGrid(grid, previous);
        return true;
    }

    static void recoverGrid(Map_BG bg, List<Image> strips, List<List<Image>> grid) {
        if (!grid.isEmpty() && newPair(strips)) replaceGrid(bg, strips, grid);
    }

    private static void discardGrid(List<List<Image>> grid, List<Image> previous) {
        for (List<Image> row : grid) previous.addAll(row);
        grid.clear();
        for (Image image : previous) {
            try {
                image.dispose();
            } catch (RuntimeException unavailable) {
                // A retired strip must not invalidate the installed overview pair.
            }
        }
    }

    private static Image image(Overview texture) {
        return new Image(texture, Texture$TextureFilter.Linear, Texture$TextureWrap.ClampToEdge);
    }

    static boolean configure(Map_BG bg) {
        if (!defaultEarth()) return false;
        List<?> strips = bg.hdMapStrips();
        if (!newPair(strips)) return false;
        owner = bg;
        left = overview(strips, 0);
        right = overview(strips, 1);
        return true;
    }

    static boolean active(Map_BG bg) { return owner == bg && left != null; }

    static boolean meshReady() {
        if (left == null) return MapSet385.ready();
        Pack pack = left.pack;
        return pack.bakedElevation || legacyElevationReady(pack);
    }

    static TerrainElevation384 loadElevation() {
        if (Gdx.files == null) return null;
        if (left == null) return TerrainElevation384.loadFile(Gdx.files.internal(LEGACY_DEM));
        Pack pack = left.pack;
        if (pack.bakedElevation) {
            TerrainElevation384 terrain = TerrainElevation384.loadFile(pack.dem);
            if (terrain != null) return terrain;
            pack.bakedElevation = false;
        }
        return legacyElevationReady(pack) ? TerrainElevation384.loadFile(Gdx.files.internal(LEGACY_DEM)) : null;
    }

    private static boolean legacyElevationReady(Pack pack) {
        if (pack.legacyElevation == 0) {
            FileHandle file = Gdx.files.internal(LEGACY_DEM);
            if (!file.exists()) {
                pack.legacyElevation = -1;
                return false;
            }
            pack.legacyElevation = 1;
            Thread verifier = new Thread(() -> {
                pack.legacyElevation = validLegacyElevation(file) ? 2 : -1;
                if (pack.legacyElevation == 2) MapSet385.wakeIn(1);
            }, "Earth elevation check");
            verifier.setDaemon(true);
            verifier.start();
        }
        return pack.legacyElevation == 2;
    }

    private static boolean validLegacyElevation(FileHandle file) {
        if (!"AoC2_3D/elevation.bin".equals(MapFiles385.FILES[0])) return false;
        CRC32 crc = new CRC32();
        byte[] buffer = new byte[16384];
        int length = 0;
        try (InputStream input = file.read()) {
            int count;
            while ((count = input.read(buffer)) > 0) {
                length += count;
                if (length > MapFiles385.LENGTH[0]) return false;
                crc.update(buffer, 0, count);
            }
            return length == MapFiles385.LENGTH[0] && (int) crc.getValue() == MapFiles385.CRC[0];
        } catch (IOException | RuntimeException unavailable) {
            return false;
        }
    }

    static void clear() {
        if (pending != null) {
            pending.dispose();
            pending = null;
        }
        for (Tile tile : tiles.values()) tile.texture.dispose();
        tiles.clear();
        missing.clear();
        wanted.clear();
        warm.clear();
        Arrays.fill(retryAt, 0L);
        owner = null;
        left = right = null;
        middle = high = null;
        mainPass = false;
        context = null;
        uploaded = Long.MIN_VALUE;
    }

    static void resumed() { resetRetries = true; }

    static boolean drawMap(Map_BG bg, SpriteBatch batch, int x, int y) {
        if (owner != bg || Gdx.graphics == null) return false;
        float zoom = CFG.map.getMapScale().getCurrentScale();
        float scale = bg.getMapScale();
        if (!(zoom > 0f) || !(scale > 0f)) return false;
        if (context != Gdx.gl || resetRetries) {
            context = Gdx.gl;
            resetRetries = false;
            Arrays.fill(retryAt, 0L);
        }
        frame = Gdx.graphics.getFrameId();
        viewWidth = CFG.GAME_WIDTH / zoom;
        viewHeight = CFG.GAME_HEIGHT / zoom;
        float centerY = Tilt381.mapY(CFG.GAME_HEIGHT * 0.5f) / zoom;
        float tilt = Tilt381.drawnK;
        float effective = zoom * scale * (1f + tilt) / (1f - tilt);
        plan(scale, effective, centerY, left.pack.limit);
        prepared = false;
        mainPass = true;
        try {
            bg.drawMap(batch, x, y);
        } finally {
            mainPass = false;
        }
        return true;
    }

    private static void plan(float scale, float effective, float centerY, int limit) {
        middle = high = null;
        if (limit < MID.span * MID.density + 2 * GUTTER || viewWidth <= 0 || viewHeight <= 0) return;
        float profileDensity = (float) PROFILE_HEIGHT[left.pack.profile] / HEIGHT;
        if (effective < Math.max(0.55f, profileDensity * 0.85f)) return;
        float midSpan = MID.span * scale, fineSpan = FINE.span * scale;
        int midRequired = bound(midSpan);
        boolean fineUseful = effective >= 2.35f;
        if (fineUseful && bound(fineSpan) <= MAX_TILES) {
            high = fit(fineSpan, MAX_TILES, centerY);
            return;
        }
        if (fineUseful && midRequired <= MAX_TILES - 6) {
            middle = fit(midSpan, midRequired, centerY);
            high = fit(fineSpan, MAX_TILES - midRequired, centerY);
        } else {
            middle = fit(midSpan, MAX_TILES, centerY);
        }
    }

    private static int bound(float span) {
        // One extra horizontal column can intersect the join between the two strips.
        double columns = Math.ceil(viewWidth / span) + 2.0;
        double rows = Math.ceil(viewHeight / span) + 1.0;
        return (int) Math.min(Integer.MAX_VALUE, columns * rows);
    }

    private static Window fit(float span, int budget, float centerY) {
        float width = 0f, height = 0f;
        for (int rows = 2; rows * 3 <= budget; rows++) {
            float candidateWidth = Math.min(viewWidth, (budget / rows - 2) * span);
            float candidateHeight = Math.min(viewHeight, (rows - 1) * span);
            if (candidateWidth * candidateHeight > width * height) {
                width = candidateWidth;
                height = candidateHeight;
            }
        }
        if (!(width > 0) || !(height > 0)) return null;
        return new Window((viewWidth - width) * 0.5f,
                Math.max(0f, Math.min(viewHeight - height, centerY - height * 0.5f)), width, height);
    }

    static int worldOverlap(Image image, int scale) {
        return mainPass && image.getTexture() == right ? 0 : scale;
    }

    static boolean drawStrip(Image image, SpriteBatch batch, int x, int y, float scale) {
        if (!mainPass || image == null || !(scale > 0f)) return false;
        Texture texture = image.getTexture();
        if (texture != left && texture != right) return false;
        Overview base = (Overview) texture;
        float top = y + HEIGHT - HEIGHT * scale;
        if (x >= viewWidth || x + WIDTH * scale <= 0f || top >= viewHeight || top + HEIGHT * scale <= 0f) return true;
        TerrainMesh384.strip(base.side, x, top, scale);
        if (!prepared) prepareFrame(batch, base, x, top, scale);
        batch.draw(base, x, -top - HEIGHT * scale, WIDTH * scale, HEIGHT * scale, 0f, 1f, 1f, 0f);
        drawLayer(batch, base.side, MID, middle == null ? high : middle, middle == null, x, top, scale);
        drawLayer(batch, base.side, FINE, high, false, x, top, scale);
        return true;
    }

    private static void prepareFrame(SpriteBatch batch, Overview base, float x, float top, float scale) {
        prepared = true;
        wanted.clear();
        warm.clear();
        if (middle == null && high == null) return;
        Request request = new Request();
        long now = System.nanoTime();
        float stripWidth = WIDTH * scale;
        float origin = x - base.side * stripWidth;
        int first = (int) Math.floor(-origin / stripWidth);
        int last = (int) Math.ceil((viewWidth - origin) / stripWidth);
        for (int strip = first; strip < last; strip++) {
            float stripX = origin + strip * stripWidth;
            int side = strip & 1;
            collect(request, MID, middle, side, stripX, top, scale, now);
            collect(request, FINE, high, side, stripX, top, scale, now);
        }
        if (middle == null && high != null) {
            for (int key : tiles.keySet()) {
                if (key < FINE.offset && uncoveredFine(key, -1) > 0) warm.set(key);
            }
        }
        if (request.layer != null && uploaded != frame && Gdx.gl != null) load(batch, base.pack, request, now);
        if (request.nextRetry != Long.MAX_VALUE) {
            MapSet385.wakeIn(Math.max(1L, (request.nextRetry - now) / 1_000_000L + 1));
        }
    }

    private static void collect(Request request, Layer layer, Window window, int side,
                                float x, float top, float scale, long now) {
        if (window == null) return;
        float pitch = layer.span * scale;
        TileRange range = new TileRange(layer, window, x, top, scale);
        for (int row = range.fromRow; row < range.toRow; row++) {
            for (int column = range.fromColumn; column < range.toColumn; column++) {
                int key = layer.key(side, column, row);
                wanted.set(key);
                if (tiles.containsKey(key) || missing.get(key)) continue;
                long retry = retryAt[key];
                if (retry != 0 && now - retry < 0) {
                    request.nextRetry = Math.min(request.nextRetry, retry);
                    continue;
                }
                float centerX = x + (column + .5f) * pitch - (window.left + window.right) * .5f;
                float centerY = top + (row + .5f) * pitch - (window.top + window.bottom) * .5f;
                request.consider(layer, side, column, row, centerX * centerX + centerY * centerY);
            }
        }
    }

    private static int uncoveredFine(int midKey, int uploadedKey) {
        int side = midKey / MID.count, index = midKey % MID.count;
        int ratio = MID.span / FINE.span;
        int firstColumn = index % MID.columns * ratio, firstRow = index / MID.columns * ratio;
        int uncovered = 0;
        for (int row = firstRow; row < Math.min(FINE.rows, firstRow + ratio); row++) {
            for (int column = firstColumn; column < Math.min(FINE.columns, firstColumn + ratio); column++) {
                int fineKey = FINE.key(side, column, row);
                if (fineKey != uploadedKey && wanted.get(fineKey) && !tiles.containsKey(fineKey)) uncovered++;
            }
        }
        return uncovered;
    }

    private static void drawLayer(SpriteBatch batch, int side, Layer layer, Window window, boolean warmOnly,
                                  int x, float top, float scale) {
        if (window == null) return;
        TileRange range = new TileRange(layer, window, x, top, scale);
        for (int row = range.fromRow; row < range.toRow; row++) {
            int tileY = row * layer.span, height = Math.min(layer.span, HEIGHT - tileY);
            for (int column = range.fromColumn; column < range.toColumn; column++) {
                int key = layer.key(side, column, row);
                if (warmOnly && !warm.get(key)) continue;
                Tile tile = tiles.get(key);
                if (tile == null) continue;
                int tileX = column * layer.span, width = Math.min(layer.span, WIDTH - tileX);
                batch.draw(tile.texture, x + tileX * scale, -top - (tileY + height) * scale,
                        width * scale, height * scale, tile.gutterU, 1f - tile.gutterV, 1f - tile.gutterU, tile.gutterV);
            }
        }
    }

    private static int eviction(int uploadedKey) {
        int victim = -1, fewest = Integer.MAX_VALUE;
        for (int key : tiles.keySet()) {
            if (wanted.get(key)) continue;
            if (!warm.get(key)) return key;
            int uncovered = uncoveredFine(key, uploadedKey);
            if (uncovered < fewest) {
                victim = key;
                fewest = uncovered;
            }
        }
        return victim;
    }

    private static void load(SpriteBatch batch, Pack pack, Request request, long now) {
        uploaded = frame;
        Layer layer = request.layer;
        int column = request.column, row = request.row;
        int key = layer.key(request.side, column, row);
        int victim = tiles.size() < MAX_TILES ? -1 : eviction(key);
        if (victim < 0 && tiles.size() >= MAX_TILES) return;
        Pixmap pixels = null;
        Texture texture = null;
        try {
            FileHandle file = pack.directory.child(layer.name(request.side, column, row));
            if (!file.exists()) {
                missing.set(key);
                return;
            }
            pixels = new Pixmap(file);
            int width = Math.min(layer.span, WIDTH - column * layer.span) * layer.density + 2 * GUTTER;
            int height = Math.min(layer.span, HEIGHT - row * layer.span) * layer.density + 2 * GUTTER;
            if (pixels.getWidth() != width || pixels.getHeight() != height) {
                missing.set(key);
                return;
            }
            FileTextureData data = new FileTextureData(file, pixels, null, false);
            batch.flush();
            int handle = Gdx.gl.glGenTexture();
            if (handle == 0) throw new IllegalStateException("No GL texture handle");
            try {
                if (victim >= 0) tiles.remove(victim).texture.dispose();
                texture = new TileTexture(handle, data);
            } catch (RuntimeException unavailable) {
                Gdx.gl.glDeleteTexture(handle);
                throw unavailable;
            }
            texture.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
            texture.setWrap(Texture$TextureWrap.ClampToEdge, Texture$TextureWrap.ClampToEdge);
            tiles.put(key, new Tile(texture));
            texture = null;
            retryAt[key] = 0L;
        } catch (RuntimeException unavailable) {
            retryAt[key] = now + RETRY_NANOS;
            MapSet385.wakeIn(RETRY_NANOS / 1_000_000L + 1);
        } finally {
            if (texture != null) texture.dispose();
            if (pixels != null && !pixels.isDisposed()) pixels.dispose();
            CFG.setRender_3(true);
        }
    }
}
