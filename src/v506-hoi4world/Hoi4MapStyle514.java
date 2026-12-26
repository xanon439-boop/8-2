package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

public final class Hoi4MapStyle514 {
    private Hoi4MapStyle514() {}

    private static float clamp01(float x) {
        return Math.max(0f, Math.min(1f, x));
    }

    private static float scale() {
        return CFG.map != null && CFG.map.getMapScale() != null
                ? CFG.map.getMapScale().getCurrentScale() : 1f;
    }

    private static float zoom(float scale) {
        float t = clamp01((scale - 0.48f) / (1.15f - 0.48f));
        return t * t * (3f - 2f * t);
    }

    private static Civilization civ(int id) {
        return CFG.game != null && id >= 0 && id < CFG.game.getCivsSize()
                ? CFG.game.getCiv(id) : null;
    }

    public static void applyCivColor(SpriteBatch batch, int civID, float alpha) {
        Civilization c = civ(civID);
        if (c == null) {
            batch.setColor(1f, 1f, 1f, clamp01(alpha));
            return;
        }
        float r = c.getR() / 255f, g = c.getG() / 255f, b = c.getB() / 255f;
        float y = 0.299f * r + 0.587f * g + 0.114f * b;
        float brightness = Math.min(1f, 0.76f / Math.max(y, 0.001f));
        float t = zoom(scale());
        batch.setColor(channel(r, y, brightness), channel(g, y, brightness),
                channel(b, y, brightness), clamp01(alpha * (0.92f * (1f - t) + 0.40f * t)));
    }

    private static float channel(float value, float y, float brightness) {
        return clamp01((y + (value - y) * 0.82f) * brightness);
    }

    private static final String VERTEX =
            "#ifdef GL_ES\nprecision highp float;\n#define LOWP mediump\n#else\n#define LOWP\n#endif\n"
            + "attribute vec2 a_position;\nattribute vec4 a_color;\n"
            + "attribute vec4 a_shape;\nuniform mat4 u_projTrans;\nuniform vec2 u_mapOffset;\n"
            + "uniform float u_scale;\nuniform float u_landAlpha;\n"
            + "varying LOWP vec4 v_color;\nvarying LOWP float v_distance;\nvoid main(){\n"
            + " float limitPx = a_shape.w > 1.5 ? 0.75 : 8.0;\n"
            + " float ratio = min(1.0, limitPx / max(length(a_shape.xy) * u_scale, 0.001));\n"
            + " vec2 pos = a_position + a_shape.xy * ratio + u_mapOffset;\n"
            + " pos.y = -pos.y;\n"
            + " gl_Position = u_projTrans * vec4(pos,0.0,1.0);\n"
            + " v_color = vec4(a_color.rgb, a_shape.w < 0.5 ? u_landAlpha : a_color.a);\n"
            + " v_distance = a_shape.z;\n}";
    private static final String FRAGMENT =
            "#ifdef GL_ES\nprecision mediump float;\n#define LOWP mediump\n#else\n#define LOWP\n#endif\n"
            + "varying LOWP vec4 v_color;\nvarying LOWP float v_distance;\nvoid main(){\n"
            + " float d = v_distance;\n"
            + " gl_FragColor = vec4(v_color.rgb, v_color.a * (1.0 - smoothstep(0.0, 1.0, d)));\n}";

    private static final IntBuffer GL_INT = ByteBuffer.allocateDirect(4)
            .order(ByteOrder.nativeOrder()).asIntBuffer();
    private static final Matrix4 matrix = new Matrix4();
    private static final ArrayList<Mesh> meshes = new ArrayList<Mesh>();
    private static final int STRIDE = 10;
    private static final float LAND = 0f, COAST = 1f, HAIRLINE = 2f;
    private static final float[] vertices = new float[4096 * 6 * STRIDE];
    private static Object app, context, lastGame, lastMap;
    private static ShaderProgram shader;
    private static int cursor, lastSize, lastTurn, lastFactor, frames;
    private static float lastWidth, lastHeight, lastRealWidth;
    private static float minBorderX, maxBorderX;
    private static int[] owners = new int[0], colors = new int[0];

    private static void flush() {
        if (cursor == 0) return;
        VertexAttributes layout = new VertexAttributes(new VertexAttribute[] {
                new VertexAttribute(1, 2, "a_position"), VertexAttribute.ColorUnpacked(),
                new VertexAttribute(32, 4, "a_shape")});
        Mesh mesh = new Mesh(true, cursor / STRIDE, 0, layout);
        mesh.setVertices(vertices, 0, cursor);
        meshes.add(mesh);
        cursor = 0;
    }

    private static void vertex(float x, float y, float r, float g, float b, float a,
                               float dx, float dy, float distance, float kind) {
        // The shader may shorten the offset at any zoom. Include the whole sweep.
        minBorderX = Math.min(minBorderX, x + Math.min(0f, dx));
        maxBorderX = Math.max(maxBorderX, x + Math.max(0f, dx));
        vertices[cursor++] = x;
        vertices[cursor++] = y;
        vertices[cursor++] = r;
        vertices[cursor++] = g;
        vertices[cursor++] = b;
        vertices[cursor++] = a;
        vertices[cursor++] = dx;
        vertices[cursor++] = dy;
        vertices[cursor++] = distance;
        vertices[cursor++] = kind;
    }

    // All keys and joins live only during a topology/ownership rebuild.
    private static final class Key {
        final int first, second;
        final long start, end;

        Key(int first, int second, long start, long end) {
            this.first = first;
            this.second = second;
            this.start = Math.min(start, end);
            this.end = Math.max(start, end);
        }

        public int hashCode() {
            int h = 31 * first + second;
            h = 31 * h + (int) (start ^ (start >>> 32));
            return 31 * h + (int) (end ^ (end >>> 32));
        }

        public boolean equals(Object other) {
            if (!(other instanceof Key)) return false;
            Key k = (Key) other;
            return first == k.first && second == k.second && start == k.start && end == k.end;
        }
    }

    private static long point(float x, float y, float worldW) {
        x -= (float) Math.floor(x / worldW) * worldW;
        return ((long) Float.floatToIntBits(x) << 32) | (Float.floatToIntBits(y) & 0xffffffffL);
    }

    private static final class Join {
        float nx, ny, left, right;
        int count;

        void add(float x, float y, float a, float b) {
            if (++count == 1) {
                nx = x;
                ny = y;
                left = a;
                right = b;
            } else if (count == 2) {
                // Both normals point into the same country, even on reversed edges.
                nx += x;
                ny += y;
                float length = (float) Math.sqrt(nx * nx + ny * ny);
                if (length < 0.0001f) {
                    count = 3; // No usable bisector. Fall back to each edge's own normal.
                    return;
                }
                float miter = Math.min(1.5f, 2f / length) / length;
                nx *= miter;
                ny *= miter;
                left = Math.min(left, a);
                right = Math.min(right, b);
            }
        }
    }

    private static final class Segment {
        float x, y, u, v;
        boolean coast;
        Civilization first, second;
        final Join normal = new Join();
        Join start, end;
    }

    private static void strip(Segment s, float r, float g, float b, float a, float kind, int side) {
        if (cursor == vertices.length) flush();
        // At branches there is no unique continuation, so keep the segment normal.
        Join j = s.start.count == 2 ? s.start : s.normal;
        Join k = s.end.count == 2 ? s.end : s.normal;
        float outer = kind == HAIRLINE ? -0.75f : 0f;
        float start = kind == HAIRLINE ? 0.75f : (side > 0 ? j.left : -j.right);
        float end = kind == HAIRLINE ? 0.75f : (side > 0 ? k.left : -k.right);
        float dx = s.u - s.x, dy = s.v - s.y;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        float jt = (j.nx * dx + j.ny * dy) / len;
        float kt = (k.nx * dx + k.ny * dy) / len;
        float jn = j.nx * s.normal.nx + j.ny * s.normal.ny;
        float kn = k.nx * s.normal.nx + k.ny * s.normal.ny;
        // Signed areas in the segment frame, factoring out each signed strip width.
        // Shader shortening only moves these factors toward len * kn and len * jn.
        float cross = jt * kn - jn * kt;
        float limit = 0.45f * len;
        if (Math.max(jt * start, jt * outer) >= limit || Math.min(kt * end, kt * outer) <= -limit
                || jn <= 0f || kn <= 0f || len * kn <= outer * cross || len * jn <= end * cross
                || start == 0f || end == 0f) {
            j = k = s.normal;
            if (kind != HAIRLINE) start = end = side > 0 ? j.left : -j.right;
        }
        float d = kind == HAIRLINE ? 0f : 1f;
        vertex(s.x, s.y, r, g, b, a, j.nx * outer, j.ny * outer, 0f, kind);
        vertex(s.u, s.v, r, g, b, a, k.nx * outer, k.ny * outer, 0f, kind);
        vertex(s.u, s.v, r, g, b, a, k.nx * end, k.ny * end, d, kind);
        vertex(s.x, s.y, r, g, b, a, j.nx * outer, j.ny * outer, 0f, kind);
        vertex(s.u, s.v, r, g, b, a, k.nx * end, k.ny * end, d, kind);
        vertex(s.x, s.y, r, g, b, a, j.nx * start, j.ny * start, d, kind);
    }

    // Intersect an inward normal with the nearest opposing polygon edge.
    private static float depth(Province p, float x, float y, float nx, float ny, float worldW) {
        int n = p.getPointsSize();
        if (n < 3 || !containsPoint(p, x + nx * 0.125f, y + ny * 0.125f, worldW)) return 0f;
        float ax = nearX(p.getPointsX(n-1), x, worldW) - x, ay = p.getPointsY(n-1) - y;
        float side = ax * ny - ay * nx;
        float best = Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            float bx = nearX(p.getPointsX(i), x, worldW) - x, by = p.getPointsY(i) - y;
            float next = bx * ny - by * nx;
            if ((side > 0f) != (next > 0f)) {
                float t = side / (side - next);
                float distance = (ax + t * (bx - ax)) * nx + (ay + t * (by - ay)) * ny;
                if (distance > 0.01f) best = Math.min(best, distance);
            }
            ax = bx;
            ay = by;
            side = next;
        }
        return best == Float.MAX_VALUE ? 0f : best;
    }

    private static float width(Province p, float x, float y, float u, float v,
                               float nx, float ny, boolean coast, float worldW) {
        float span = Math.min(p.getMaxX() - p.getMinX(), p.getMaxY() - p.getMinY());
        float width = Math.min(coast ? 9.5f : 14f, span * 0.5f);
        for (int i = 1; i <= 3; i++) {
            float t = i * 0.25f;
            float local = depth(p, x + (u - x) * t, y + (v - y) * t, nx, ny, worldW);
            width = Math.min(width, local * 0.5f);
            if (width <= 0f) return 0f;
        }
        return width;
    }

    private static void glow(Segment s, Civilization c, int side) {
        if (c == null || (side > 0 ? s.normal.left : s.normal.right) <= 0f) return;
        float r = c.getR() / 255f, g = c.getG() / 255f, b = c.getB() / 255f;
        float l = 0.299f * r + 0.587f * g + 0.114f * b;
        float brightness = Math.min(1f, 0.76f / Math.max(l, 0.001f));
        r = channel(r, l, brightness);
        g = channel(g, l, brightness);
        b = channel(b, l, brightness);
        strip(s, r, g, b, s.coast ? 0.42f : 1f, s.coast ? COAST : LAND, side);
    }

    private static float nearX(float x, float origin, float worldW) {
        if (x - origin > worldW * 0.5f) return x - worldW;
        if (x - origin < -worldW * 0.5f) return x + worldW;
        return x;
    }

    private static boolean containsPoint(Province p, float px, float py, float worldW) {
        int count = p.getPointsSize();
        if (count < 3) return false;
        // Province getters already include map scale. Unwrap around the probe.
        float ax = nearX(p.getPointsX(count - 1), px, worldW);
        float ay = p.getPointsY(count - 1);
        boolean inside = false;
        for (int i = 0; i < count; i++) {
            float by = p.getPointsY(i);
            float bx = nearX(p.getPointsX(i), px, worldW);
            if ((ay > py) != (by > py) && px < ax + (py - ay) * (bx - ax) / (by - ay)) {
                inside = !inside;
            }
            ax = bx;
            ay = by;
        }
        return inside;
    }

    private static final class Geometry {
        final HashSet<Key> seen = new HashSet<Key>();
        final HashMap<Key, Join> joins = new HashMap<Key, Join>();
        final ArrayList<Segment> segments = new ArrayList<Segment>();

        Join join(int first, int second, long point, Join normal) {
            Key key = new Key(first, second, point, point);
            Join j = joins.get(key);
            if (j == null) {
                j = new Join();
                joins.put(key, j);
            }
            j.add(normal.nx, normal.ny, normal.left, normal.right);
            return j;
        }
    }

    private static boolean canRenderBorders(Province p) {
        return p != null && !p.getSeaProvince() && p.getCivID() > 0
                && civ(p.getCivID()) != null && p.getPointsSize() >= 3;
    }

    private static int borderPointCount(Province_Border edge) {
        if (edge == null || edge.lPointsX == null || edge.lPointsY == null) return 0;
        return Math.min(edge.lPointsX.size(), edge.lPointsY.size());
    }

    private static void borders(Geometry geometry, int index, Province p, List<?> edges, boolean coast, int size, int factor, float worldW) {
        if (edges == null) return;
        for (int i = 0; i < edges.size(); i++) {
            Province_Border edge = (Province_Border) edges.get(i);
            int n = borderPointCount(edge);
            if (n < 2) continue;
            Province q = null;
            int id = -1;
            if (!coast) {
                id = edge.getWithProvinceID();
                if (id < 0 || id >= size) continue;
                q = CFG.game.getProvince(id);
                if (q == null || q.getCivID() == p.getCivID()) continue;
            }
            int owner = p.getCivID(), neighbor = coast ? -1 : Math.max(0, q.getCivID());
            // Use a consistent inward side across province boundaries.
            boolean swap = neighbor > 0 && neighbor < owner;
            int first = swap ? neighbor : owner, second = swap ? owner : neighbor;
            float x = (Short) edge.lPointsX.get(0) * factor;
            float y = (Short) edge.lPointsY.get(0) * factor;
            for (int j = 1; j < n; j++) {
                float u = (Short) edge.lPointsX.get(j) * factor;
                float v = (Short) edge.lPointsY.get(j) * factor;
                float rawU = u;
                float dx = u - x, dy = v - y;
                if (dx > worldW * 0.5f) u -= worldW;
                else if (dx < -worldW * 0.5f) u += worldW;
                dx = u - x;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                long start = point(x, y, worldW), end = point(u, v, worldW);
                if (len == 0f || (!coast && !geometry.seen.add(
                        new Key(Math.min(index, id), Math.max(index, id), start, end)))) {
                    x = rawU;
                    y = v;
                    continue;
                }
                float nx = -dy / len, ny = dx / len;
                float mx = (x + u) * 0.5f, my = (y + v) * 0.5f;
                float dirP = 0f;
                for (float probe = 1.0f; probe >= 0.25f; probe *= 0.5f) {
                    boolean plus = containsPoint(p, mx + nx * probe, my + ny * probe, worldW);
                    boolean minus = containsPoint(p, mx - nx * probe, my - ny * probe, worldW);
                    if (plus != minus) {
                        dirP = plus ? 1f : -1f;
                        break;
                    }
                    if (neighbor > 0) {
                        plus = containsPoint(q, mx + nx * probe, my + ny * probe, worldW);
                        minus = containsPoint(q, mx - nx * probe, my - ny * probe, worldW);
                        if (plus != minus) {
                            dirP = plus ? -1f : 1f;
                            break;
                        }
                    }
                }
                Segment s = new Segment();
                s.x = x;
                s.y = y;
                s.u = u;
                s.v = v;
                s.coast = coast;
                s.first = civ(first);
                s.second = second > 0 ? civ(second) : null;
                if (dirP == 0f) {
                    // Keep only the hairline when neither polygon gives a reliable side.
                    s.normal.add(nx, ny, 0f, 0f);
                    s.start = s.end = s.normal;
                } else {
                    nx *= dirP;
                    ny *= dirP;
                    float a = width(p, x, y, u, v, nx, ny, coast, worldW);
                    float b = neighbor > 0 ? width(q, x, y, u, v, -nx, -ny, false, worldW) : 0f;
                    if (swap) s.normal.add(-nx, -ny, b, a);
                    else s.normal.add(nx, ny, a, b);
                    s.start = geometry.join(first, second, start, s.normal);
                    s.end = geometry.join(first, second, end, s.normal);
                }
                geometry.segments.add(s);
                x = rawU;
                y = v;
            }
        }
    }

    private static void clearMeshes(boolean release) {
        if (release) {
            for (int i = 0; i < meshes.size(); i++) meshes.get(i).dispose();
        }
        meshes.clear();
        minBorderX = Float.MAX_VALUE;
        maxBorderX = -Float.MAX_VALUE;
        cursor = 0;
        lastGame = lastMap = null;
    }

    public static void dispose() {
        boolean release = app != null && context != null && app == Gdx.app && context == Gdx.gl;
        clearMeshes(release);
        if (release && shader != null) shader.dispose();
        shader = null;
        app = null;
        context = null;
    }

    private static void refresh(float worldW) {
        int size = CFG.game.getProvincesSize(), turn = Game_Calendar.TURN_ID;
        int factor = CFG.map.getMapBG().getMapScale();
        float height = CFG.map.getMapBG().getHeight(), realWidth = CFG.map.getMapBG().getWidth_Real();
        int civCount = CFG.game.getCivsSize();
        boolean changed = CFG.game != lastGame || CFG.map != lastMap || size != lastSize
                || factor != lastFactor || worldW != lastWidth || height != lastHeight
                || realWidth != lastRealWidth || colors.length != civCount;
        if (!changed && turn == lastTurn && ++frames < 12) return;
        frames = 0;
        lastTurn = turn;
        if (colors.length != civCount) colors = new int[civCount];
        for (int i = 0; i < civCount; i++) {
            Civilization c = CFG.game.getCiv(i);
            int rgb = c == null ? -1 : (c.getR() << 16) | (c.getG() << 8) | c.getB();
            if (colors[i] != rgb) changed = true;
            colors[i] = rgb;
        }
        if (owners.length != size) owners = new int[size];
        for (int i = 0; i < size; i++) {
            Province p = CFG.game.getProvince(i);
            int owner = p == null || p.getSeaProvince() ? Integer.MIN_VALUE : p.getCivID();
            if (owners[i] != owner) changed = true;
            owners[i] = owner;
        }
        if (!changed) return;
        clearMeshes(true);
        Geometry geometry = new Geometry();
        for (int i = 0; i < size; i++) {
            Province p = CFG.game.getProvince(i);
            if (!canRenderBorders(p)) continue;
            borders(geometry, i, p, p.lProvinceBordersLandByLand, false, size, factor, worldW);
            borders(geometry, i, p, p.getProvinceBordersLandBySea(), true, size, factor, worldW);
        }
        for (Segment s : geometry.segments) {
            glow(s, s.first, 1);
            glow(s, s.second, -1);
        }
        for (Segment s : geometry.segments) {
            if (!s.coast) strip(s, 0.07f, 0.08f, 0.10f, 0.78f, HAIRLINE, 0);
        }
        flush();
        lastGame = CFG.game;
        lastSize = size;
        lastMap = CFG.map;
        lastWidth = worldW;
        lastHeight = height;
        lastRealWidth = realWidth;
        lastFactor = factor;
    }

    private static int glValue(GL20 gl, int name) {
        GL_INT.clear();
        gl.glGetIntegerv(name, GL_INT);
        return GL_INT.get(0);
    }

    private static void restoreFlag(GL20 gl, int flag, boolean enabled) {
        if (enabled) gl.glEnable(flag);
        else gl.glDisable(flag);
    }

    public static void drawGradientBorders(SpriteBatch batch) {
        GL20 gl = Gdx.gl;
        if (app != Gdx.app || context != gl) {
            dispose();
            app = Gdx.app;
            context = gl;
        }
        if (app == null || gl == null || batch == null || !batch.isDrawing()
                || CFG.game == null || CFG.map == null || CFG.map.getMapBG() == null
                || CFG.map.getMapCoordinates() == null) return;
        int view = CFG.viewsManager == null ? -1 : CFG.viewsManager.getActiveViewID();
        if (view >= 0 && view != ViewsManager.VIEW_DIPLOMACY_MODE) return;
        float width = CFG.map.getMapBG().getWidth(), scale = scale();
        if (!(width > 0f && scale > 0f)) return;
        if (shader == null) {
            shader = new ShaderProgram(VERTEX, FRAGMENT);
            if (!shader.isCompiled()) Gdx.app.error("Hoi4MapStyle514", shader.getLog());
        }
        if (!shader.isCompiled()) return;
        refresh(width);
        if (meshes.isEmpty()) return;
        float ox = CFG.map.getMapCoordinates().getPosX();
        float oy = CFG.map.getMapCoordinates().getPosY();
        boolean blend = gl.glIsEnabled(GL20.GL_BLEND);
        boolean depth = gl.glIsEnabled(GL20.GL_DEPTH_TEST);
        boolean cull = gl.glIsEnabled(GL20.GL_CULL_FACE);
        int srcRGB = glValue(gl, GL20.GL_BLEND_SRC_RGB);
        int dstRGB = glValue(gl, GL20.GL_BLEND_DST_RGB);
        int srcAlpha = glValue(gl, GL20.GL_BLEND_SRC_ALPHA);
        int dstAlpha = glValue(gl, GL20.GL_BLEND_DST_ALPHA);
        boolean savedDepthMask = glValue(gl, GL20.GL_DEPTH_WRITEMASK) != 0;
        batch.end();
        try {
            gl.glDisable(GL20.GL_DEPTH_TEST);
            gl.glDisable(GL20.GL_CULL_FACE);
            gl.glEnable(GL20.GL_BLEND);
            gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shader.bind();
            matrix.set(batch.getProjectionMatrix()).mul(batch.getTransformMatrix());
            shader.setUniformMatrix("u_projTrans", matrix);
            shader.setUniformf("u_scale", scale);
            shader.setUniformf("u_landAlpha", 0.45f - 0.21f * zoom(scale));
            double w = width;
            double normOx = ox - Math.floor((double) ox / w) * w;
            float baseOffset = (float) (normOx - 2.0 * w);
            // Unwrapped seam vertices and glow may extend past either world edge.
            float viewRight = CFG.GAME_WIDTH / scale;
            float maxOffset = viewRight - Math.min(0f, minBorderX);
            for (float offset = baseOffset; offset <= maxOffset; offset += width) {
                if (offset + maxBorderX < 0f || offset + minBorderX > viewRight) continue;
                shader.setUniformf("u_mapOffset", offset, oy);
                for (int i = 0; i < meshes.size(); i++) {
                    meshes.get(i).render(shader, GL20.GL_TRIANGLES);
                }
            }
        } finally {
            try {
                batch.begin();
            } finally {
                gl.glDepthMask(savedDepthMask);
                gl.glBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha);
                restoreFlag(gl, GL20.GL_BLEND, blend);
                restoreFlag(gl, GL20.GL_DEPTH_TEST, depth);
                restoreFlag(gl, GL20.GL_CULL_FACE, cull);
            }
        }
    }
}
