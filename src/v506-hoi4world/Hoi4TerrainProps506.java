package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import java.util.Arrays;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class Hoi4TerrainProps506 {
    private static final int INITIAL_CAPACITY = 16384;
    private static float[] px = new float[INITIAL_CAPACITY], py = new float[INITIAL_CAPACITY],
            psize = new float[INITIAL_CAPACITY];
    private static byte[] ptype = new byte[INITIAL_CAPACITY];
    private static int count, provincesSize;
    private static Object game, context;
    private static Texture atlas;

    private Hoi4TerrainProps506() {}

    private static void rect(Pixmap p, int color, int x, int y, int w, int h) {
        p.setColor(color);
        p.fillRectangle(x, y, w, h);
    }

    private static void tree(Pixmap p, int tile, int x, int y) {
        x += tile * 64;
        rect(p, 0x463628ff, x - 2, y - 12, 4, 13);
        if (tile == 2) {
            p.setColor(0x204534ff);
            p.fillCircle(x, y - 16, 14);
            p.setColor(0x517341ff);
            p.fillCircle(x - 3, y - 20, 11);
            p.setColor(0x87964aff);
            p.fillCircle(x - 7, y - 24, 6);
            return;
        }
        for (int i = 0; i < 3; i++) {
            int b = y - 5 - i * (8 + tile * 3);
            int r = 14 - i * 3 - tile * 2;
            int top = b - 19 - tile * 3;
            p.setColor(tile == 0 ? 0x1c3822ff : 0x1a3b32ff);
            p.fillTriangle(x, top, x - r, b, x + r, b);
            p.setColor(tile == 0 ? 0x4e7f48ff : 0x578b74ff);
            p.fillTriangle(x, top, x - r, b, x - 2, b - 5);
        }
    }

    private static void block(Pixmap p, int x, int y, int r, int h, boolean factory) {
        for (int i = -r; i < r; i++) {
            int d = (r - Math.abs(i)) / 2;
            int wall = i < 0 ? (factory ? 0x946e60ff : 0xaca59aff) : 0x333a42ff;
            rect(p, wall, x + i, y + d, 1, h);
            int roof = factory ? 0x778591ff : 0x6d5447ff;
            rect(p, roof, x + i, y - d, 1, d * 2 + 1);
            if (factory) {
                int tooth = (i + r) % 9;
                rect(p, tooth < 2 ? 0x38434eff : 0xabb8bfff, x + i, y - d - tooth, 1, tooth + 1);
            } else {
                p.drawPixel(x + i, y - d, 0xc5936aff);
            }
        }
    }

    private static Texture createAtlas() {
        Pixmap p = new Pixmap(512, 64, Pixmap$Format.RGBA8888);
        try {
            for (int t = 0; t < 6; t++) {
                int x = t * 64;
                for (int i = -7; i <= 7; i++) {
                    int r = 25 - i * i / 3;
                    rect(p, 0x10181cc0, x + 36 + i / 3 - r, 51 + i, 2 * r, 1);
                }
                if (t < 3) {
                    tree(p, t, 19, 49);
                    tree(p, t, 43, 50);
                    tree(p, t, 31, 56);
                    continue;
                }
                if (t == 4) {
                    rect(p, 0x593d36ff, x + 42, 5, 7, 30);
                    rect(p, 0xb17d62ff, x + 42, 6, 3, 28);
                    rect(p, 0x35373aff, x + 41, 4, 9, 3);
                } else {
                    block(p, x + 16, 27, 12, 16, false);
                    block(p, x + 47, 24, 12, 18, false);
                }
                block(p, x + 32, 30, 21, 17, t == 4);
                if (t == 5) {
                    block(p, x + 32, 18, 10, 13, false);
                    block(p, x + 32, 12, 6, 8, false);
                    p.setColor(0xd4ac56ff);
                    p.fillTriangle(x + 32, 1, x + 27, 12, x + 37, 12);
                }
                for (int i = -16; i <= 16; i += 5) {
                    for (int j = 0; j < 2; j++) {
                        int y = 34 + (21 - Math.abs(i)) / 2 + j * 6;
                        rect(p, 0x242931ff, x + 32 + i, y, 2, 3);
                        if (t == 3) rect(p, j == 0 ? 0xffd278ff : 0xffae42ff,
                                384 + 32 + i, y, 2, 3);
                    }
                }
            }
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    float dx = x - 31.5f, dy = y - 31.5f;
                    float a = Math.max(0f, 1f - (dx * dx + dy * dy) / 1024f);
                    p.drawPixel(448 + x, y, 0xffc85c00 | (int) (255 * a * a * a));
                }
            }
            return new Texture(p);
        } finally {
            p.dispose();
        }
    }

    private static void scatter(Province p, int seed, int n, int kind) {
        float left = p.getMinX(), top = p.getMinY();
        float w = Math.max(0f, p.getMaxX() - left), h = Math.max(0f, p.getMaxY() - top);
        float cx = p.getCenterX(), cy = p.getCenterY();
        float size = Math.max(8f, Math.min(36f, (w + h) * 0.16f));
        boolean capital = kind == 3 && p.getIsCapital();
        for (int i = 0; i < n; i++) {
            seed = seed * 1664525 + 1013904223;
            float u = (seed >>> 8) / 16777216f;
            seed = seed * 1664525 + 1013904223;
            float v = (seed >>> 8) / 16777216f;
            int tile = kind;
            float x, y;
            if (kind == 7) {
                x = left + w * ((i % 5 + u) / 5f);
                y = top + h * ((i / 5 + v) / ((n + 4) / 5));
            } else {
                x = cx + (u - 0.5f) * w * 0.9f;
                y = cy + (v - 0.5f) * h * 0.9f;
                tile = kind == 0 ? (seed >>> 1) % 3 : 3 + (i % 6 == 5 ? 1 : 0);
                if (capital && i == n - 1) {
                    tile = 5;
                    x = cx;
                    y = cy;
                }
            }
            ensureCapacity(count + 1);
            px[count] = Math.max(left, Math.min(left + w, x));
            py[count] = Math.max(top, Math.min(top + h, y));
            psize[count] = kind == 7 ? Math.max(18f, Math.max(w, h) * 0.55f)
                    : size * (tile == 5 ? 1.45f : 0.8f + u * 0.4f);
            ptype[count++] = (byte) tile;
        }
    }

    private static void ensureCapacity(int required) {
        if (required <= px.length) return;
        int capacity = Math.max(required, px.length * 2);
        px = Arrays.copyOf(px, capacity);
        py = Arrays.copyOf(py, capacity);
        psize = Arrays.copyOf(psize, capacity);
        ptype = Arrays.copyOf(ptype, capacity);
    }

    private static void rebuild(int total) {
        count = 0;
        for (int i = 0; i < total; i++) {
            Province p = CFG.game.getProvince(i);
            if (p == null || p.getSeaProvince()) continue;
            String tname = CFG.terrainTypesManager.getName(p.getTerrainTypeID());
            if (tname == null) tname = "";
            int seed = (i * 1103515245 + 12345) & 0x7fffffff;
            if (tname.contains("森林") || tname.contains("丛林") || tname.contains("Forest")
                    || tname.contains("Jungle")) scatter(p, seed, 6, 0);
            if (p.getIsCapital() || p.getCitiesSize() > 0 || tname.contains("citi")
                    || tname.contains("城市") || tname.contains("都市") || tname.contains("小镇")
                    || tname.contains("Urban")) {
                scatter(p, ~seed, 8 + seed % 7, 3);
                scatter(p, seed, 14 + seed % 11, 7);
            }
        }
        game = CFG.game;
        provincesSize = total;
    }

    private static void sprite(SpriteBatch batch, int tile, float x, float y, float size) {
        batch.draw(atlas, x - size * 0.5f, -y - size * 0.5f, size, size,
                tile * 0.125f, 1f, (tile + 1) * 0.125f, 0f);
    }

    public static void draw(SpriteBatch batch) {
        if (context != Gdx.app) {
            atlas = null;
            context = Gdx.app;
        }
        if (context == null || CFG.game == null || CFG.map == null || batch == null) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        if (scale < 0.40f) return;
        float hour = (float) Clock399s43.smoothHour();
        float a = Math.min(1f, Math.max(0f, Math.abs(hour - 12f) - 7f));
        float night = a * a * (3f - 2f * a);
        if (scale < 0.65f && night == 0f) return;
        float worldW = CFG.map.getMapBG().getWidth_Real();
        if (worldW <= 0f) return;
        float ox = CFG.map.getMapCoordinates().getPosX();
        float oy = CFG.map.getMapCoordinates().getPosY();
        int total = CFG.game.getProvincesSize();
        if (game != CFG.game || total != provincesSize) rebuild(total);
        if (atlas == null) atlas = createAtlas();
        // The map batch already applies zoom and uses negative Y below the top edge.
        float pad = 64f / scale, right = CFG.GAME_WIDTH / scale + pad;
        float bottom = CFG.GAME_HEIGHT / scale + pad;
        try {
            for (int i = 0; i < count; i++) {
                int tile = ptype[i];
                if (tile == 7 ? night == 0f : scale < 0.65f) continue;
                float size = psize[i], halfSize = size * 0.5f;
                float y = py[i] + oy;
                if (y < -pad - halfSize || y > bottom + halfSize) continue;
                float x = px[i] + ox;
                x -= (float) Math.floor((x + pad + halfSize) / worldW) * worldW;
                for (; x <= right + halfSize; x += worldW) {
                    batch.setColor(1f, 1f, 1f, tile == 7 ? night * 0.52f : 1f);
                    sprite(batch, tile, x, y, size);
                    if (tile >= 3 && tile <= 5 && night > 0f) {
                        batch.setColor(1f, 1f, 1f, night);
                        sprite(batch, 6, x, y, size);
                    }
                }
            }
        } finally {
            batch.setColor(Color.WHITE);
        }
    }

    public static void dispose() {
        if (atlas != null && context == Gdx.app) atlas.dispose();
        atlas = null;
        context = game = null;
        count = 0;
    }
}
