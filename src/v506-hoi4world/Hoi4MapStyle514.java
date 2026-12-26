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
            + " if (a_shape.w > 2.5) ratio = 1.0 / u_scale;\n"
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
    private static final int STRIDE = 10;
    private static final float LAND = 0f, COAST = 1f, HAIRLINE = 2f, OUTLINE = 3f;
    private static final MeshLayer borderMesh = new MeshLayer(0f);
    private static final MeshLayer selectedStateMesh = new MeshLayer(0.90f);
    private static final MeshLayer selectedProvinceMesh = new MeshLayer(1.30f);
    private static int[] scratchMembers = new int[32];
    private static boolean bordersReady;
    private static final float[] vertices = new float[4096 * 6 * STRIDE];
    private static Object app, context, lastGame, lastMap, lastMapBG;
    private static long lastOwnerRevision;
    private static boolean hadOwnerRevision;
    private static ShaderProgram shader;
    private static int cursor, lastSize, lastTurn, lastFactor;
    private static float lastWidth, lastHeight, lastRealWidth;
    private static int[] owners = new int[0], colors = new int[0];

    // Layers share only the staging buffer. Each owns its chunks and wrap bounds.
    private static final class MeshLayer {
        final ArrayList<Mesh> chunks = new ArrayList<Mesh>();
        final float halfWidthPx;
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        int selectedId = -1;

        MeshLayer(float halfWidthPx) {
            this.halfWidthPx = halfWidthPx;
        }

        void clear(boolean release) {
            if (release) {
                for (int i = 0; i < chunks.size(); i++) chunks.get(i).dispose();
            }
            chunks.clear();
            minX = Float.MAX_VALUE;
            maxX = -Float.MAX_VALUE;
            selectedId = -1;
        }
    }

    private static void flush(MeshLayer layer) {
        if (cursor == 0) return;
        VertexAttributes layout = new VertexAttributes(new VertexAttribute[] {
                new VertexAttribute(1, 2, "a_position"), VertexAttribute.ColorUnpacked(),
                new VertexAttribute(32, 4, "a_shape")});
        Mesh mesh = new Mesh(true, cursor / STRIDE, 0, layout);
        layer.chunks.add(mesh);
        mesh.setVertices(vertices, 0, cursor);
        cursor = 0;
    }

    private static void vertex(MeshLayer layer, float x, float y, float r, float g, float b, float a,
                               float dx, float dy, float distance, float kind) {
        // The shader may shorten the offset at any zoom. Include the whole sweep.
        layer.minX = Math.min(layer.minX, x + Math.min(0f, dx));
        layer.maxX = Math.max(layer.maxX, x + Math.max(0f, dx));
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

    private static void strip(MeshLayer layer, Segment s, float r, float g, float b, float a,
                              float kind, int side) {
        if (cursor == vertices.length) flush(layer);
        // At branches there is no unique continuation, so keep the segment normal.
        Join j = s.start.count == 2 ? s.start : s.normal;
        Join k = s.end.count == 2 ? s.end : s.normal;
        boolean centered = kind == HAIRLINE || kind == OUTLINE;
        float half = kind == OUTLINE ? layer.halfWidthPx : 0.75f;
        float outer = centered ? -half : 0f;
        float start = centered ? half : (side > 0 ? j.left : -j.right);
        float end = centered ? half : (side > 0 ? k.left : -k.right);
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
            if (!centered) start = end = side > 0 ? j.left : -j.right;
        }
        float d = centered ? 0f : 1f;
        vertex(layer, s.x, s.y, r, g, b, a, j.nx * outer, j.ny * outer, 0f, kind);
        vertex(layer, s.u, s.v, r, g, b, a, k.nx * outer, k.ny * outer, 0f, kind);
        vertex(layer, s.u, s.v, r, g, b, a, k.nx * end, k.ny * end, d, kind);
        vertex(layer, s.x, s.y, r, g, b, a, j.nx * outer, j.ny * outer, 0f, kind);
        vertex(layer, s.u, s.v, r, g, b, a, k.nx * end, k.ny * end, d, kind);
        vertex(layer, s.x, s.y, r, g, b, a, j.nx * start, j.ny * start, d, kind);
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
        strip(borderMesh, s, r, g, b, s.coast ? 0.42f : 1f, s.coast ? COAST : LAND, side);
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
        final boolean outline;
        final int stateFilter;
        final HashSet<Key> seen = new HashSet<Key>();
        final HashMap<Key, Join> joins = new HashMap<Key, Join>();
        final ArrayList<Segment> segments = new ArrayList<Segment>();

        Geometry(boolean outline, int stateFilter) {
            this.outline = outline;
            this.stateFilter = stateFilter;
        }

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
            int id = coast ? -1 : edge.getWithProvinceID();
            if (geometry.outline) {
                // State boundaries follow membership even under split occupation.
                if (!coast && geometry.stateFilter >= 0 && id >= 0 && id < size
                        && Hoi4State539.stateOf(id) == geometry.stateFilter) continue;
            } else if (!coast) {
                if (id < 0 || id >= size) continue;
                q = CFG.game.getProvince(id);
                if (q == null || q.getCivID() == p.getCivID()) continue;
            }
            // Join the entire outline, including coastlines, with a single key pair.
            int owner = geometry.outline ? 0 : p.getCivID();
            int neighbor = q == null ? -1 : Math.max(0, q.getCivID());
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
                if (!geometry.outline) {
                    s.first = civ(first);
                    s.second = second > 0 ? civ(second) : null;
                }
                if (dirP == 0f) {
                    // Keep only the hairline when neither polygon gives a reliable side.
                    s.normal.add(nx, ny, 0f, 0f);
                    s.start = s.end = s.normal;
                } else {
                    nx *= dirP;
                    ny *= dirP;
                    float a = geometry.outline ? 0f : width(p, x, y, u, v, nx, ny, coast, worldW);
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

    private static void clearSession(boolean release) {
        borderMesh.clear(release);
        selectedStateMesh.clear(release);
        selectedProvinceMesh.clear(release);
        lastGame = lastMap = lastMapBG = null;
        cursor = 0;
        bordersReady = false;
        hadOwnerRevision = false;
    }

    public static void resetSession() {
        clearSession(app != null && context != null && app == Gdx.app && context == Gdx.gl);
    }

    public static void dispose() {
        boolean release = app != null && context != null && app == Gdx.app && context == Gdx.gl;
        clearSession(release);
        if (release && shader != null) shader.dispose();
        shader = null;
        app = null;
        context = null;
    }

    // Check topology in every view, even when the national borders are hidden.
    private static void syncMap(float worldW) {
        int size = CFG.game.getProvincesSize();
        int factor = CFG.map.getMapBG().getMapScale();
        float height = CFG.map.getMapBG().getHeight(), realWidth = CFG.map.getMapBG().getWidth_Real();
        if (CFG.game == lastGame && CFG.map == lastMap && CFG.map.getMapBG() == lastMapBG
                && size == lastSize && factor == lastFactor && worldW == lastWidth
                && height == lastHeight && realWidth == lastRealWidth) return;
        clearSession(true);
        if (size > 0) Hoi4State539.ensureBuilt(CFG.game);
        lastGame = CFG.game;
        lastSize = size;
        lastMap = CFG.map;
        lastMapBG = CFG.map.getMapBG();
        lastWidth = worldW;
        lastHeight = height;
        lastRealWidth = realWidth;
        lastFactor = factor;
    }

    private static void refresh(float worldW) {
        int size = lastSize, factor = lastFactor, turn = Game_Calendar.TURN_ID;
        int civCount = CFG.game.getCivsSize();
        boolean changed = !bordersReady || colors.length != civCount;
        boolean hasRevision = Hoi4State539.stateCount() > 0;
        long revision = hasRevision ? Hoi4State539.ownerRevision() : 0L;
        boolean sameRevision = hasRevision && hadOwnerRevision && revision == lastOwnerRevision && turn == lastTurn;
        if (colors.length != civCount) colors = new int[civCount];
        for (int i = 0; i < civCount; i++) {
            Civilization c = CFG.game.getCiv(i);
            int rgb = c == null ? -1 : (c.getR() << 16) | (c.getG() << 8) | c.getB();
            if (colors[i] != rgb) changed = true;
            colors[i] = rgb;
        }
        // Colors can change independently. Without a state index, keep polling owners too.
        if (changed || !sameRevision) {
            if (owners.length != size) owners = new int[size];
            for (int i = 0; i < size; i++) {
                Province p = CFG.game.getProvince(i);
                int owner = p == null || p.getSeaProvince() ? Integer.MIN_VALUE : p.getCivID();
                if (owners[i] != owner) changed = true;
                owners[i] = owner;
            }
            lastOwnerRevision = revision;
            lastTurn = turn;
            hadOwnerRevision = hasRevision;
        }
        if (!changed) return;
        bordersReady = false;
        borderMesh.clear(true);
        cursor = 0;
        Geometry geometry = new Geometry(false, -1);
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
            if (!s.coast) strip(borderMesh, s, 0.07f, 0.08f, 0.10f, 0.78f, HAIRLINE, 0);
        }
        flush(borderMesh);
        bordersReady = true;
    }

    private static Province landProvince(int id) {
        if (id < 0 || id >= lastSize) return null;
        Province p = CFG.game.getProvince(id);
        return p == null || p.getSeaProvince() ? null : p;
    }

    private static void refreshOutline(MeshLayer layer, int id) {
        if (id == layer.selectedId) return;
        layer.clear(true);
        if (id < 0) return;
        cursor = 0;
        boolean state = layer == selectedStateMesh;
        int count = 1;
        if (state) {
            int need = Hoi4State539.stateMemberCount(id);
            if (need > scratchMembers.length) scratchMembers = new int[need];
            count = Hoi4State539.readStateMembers(id, scratchMembers);
        }
        Geometry geometry = new Geometry(true, state ? id : -1);
        for (int i = 0; i < count; i++) {
            int member = state ? scratchMembers[i] : id;
            Province p = landProvince(member);
            if (p == null) continue;
            borders(geometry, member, p, p.lProvinceBordersLandByLand, false,
                    lastSize, lastFactor, lastWidth);
            borders(geometry, member, p, p.getProvinceBordersLandBySea(), true,
                    lastSize, lastFactor, lastWidth);
        }
        for (int i = 0; i < geometry.segments.size(); i++) {
            Segment s = geometry.segments.get(i);
            if (state) strip(layer, s, 0.72f, 0.92f, 1f, 0.88f, OUTLINE, 0);
            else strip(layer, s, 1f, 0.86f, 0.28f, 0.95f, OUTLINE, 0);
        }
        flush(layer);
        layer.selectedId = id;
    }

    private static void refreshSelection() {
        int selProv = CFG.game.getActiveProvinceID();
        if (landProvince(selProv) == null) selProv = -1;
        int selState = selProv >= 0 && Hoi4State539.stateCount() > 0
                ? Hoi4State539.stateOf(selProv) : -1;
        refreshOutline(selectedStateMesh, selState);
        refreshOutline(selectedProvinceMesh, selProv);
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

    private static void drawWrapped(MeshLayer layer, float baseOffset, float oy, float scale) {
        if (layer == null || layer.chunks.isEmpty()) return;
        float viewRight = CFG.GAME_WIDTH / scale;
        // At low zoom a screen-space miter can extend beyond the stored map-space bounds.
        float pad = 1.5f * layer.halfWidthPx * Math.max(0f, 1f / scale - 1f);
        float minX = layer.minX - pad, maxX = layer.maxX + pad;
        float maxOffset = viewRight - Math.min(0f, minX);
        for (float offset = baseOffset; offset <= maxOffset; offset += lastWidth) {
            if (offset + maxX < 0f || offset + minX > viewRight) continue;
            shader.setUniformf("u_mapOffset", offset, oy);
            for (int i = 0; i < layer.chunks.size(); i++) {
                layer.chunks.get(i).render(shader, GL20.GL_TRIANGLES);
            }
        }
    }

    private static void drawSelectionOutlines(float baseOffset, float oy, float scale) {
        drawWrapped(selectedStateMesh, baseOffset, oy, scale);
        drawWrapped(selectedProvinceMesh, baseOffset, oy, scale);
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
        float width = CFG.map.getMapBG().getWidth(), scale = scale();
        if (!(width > 0f && scale > 0f)) return;
        syncMap(width);
        refreshSelection();
        boolean drawSelection = !selectedStateMesh.chunks.isEmpty()
                || !selectedProvinceMesh.chunks.isEmpty();
        int view = CFG.viewsManager == null ? -1 : CFG.viewsManager.getActiveViewID();
        boolean drawBorders = view < 0 || view == ViewsManager.VIEW_DIPLOMACY_MODE;
        if (drawBorders) refresh(width);
        if (!drawSelection && (!drawBorders || borderMesh.chunks.isEmpty())) return;
        if (shader == null) {
            shader = new ShaderProgram(VERTEX, FRAGMENT);
            if (!shader.isCompiled()) Gdx.app.error("Hoi4MapStyle514", shader.getLog());
        }
        if (!shader.isCompiled()) return;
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
            if (drawBorders) drawWrapped(borderMesh, baseOffset, oy, scale);
            if (drawSelection) drawSelectionOutlines(baseOffset, oy, scale);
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
