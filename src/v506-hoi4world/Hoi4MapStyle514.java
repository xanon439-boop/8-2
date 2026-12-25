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
        r *= 0.82f + 0.18f * r;
        g *= 0.82f + 0.18f * g;
        b *= 0.82f + 0.18f * b;
        float y = 0.299f * r + 0.587f * g + 0.114f * b;
        float t = zoom(scale());
        batch.setColor(clamp01(y + (r - y) * 1.16f), clamp01(y + (g - y) * 1.16f),
                clamp01(y + (b - y) * 1.16f), clamp01(alpha * (0.92f * (1f - t) + 0.40f * t)));
    }

    private static final String VERTEX =
            "attribute vec2 a_position;\nattribute vec4 a_color;\n"
            + "uniform mat4 u_projTrans;\nuniform vec2 u_mapOffset;\nuniform float u_alphaScale;\n"
            + "varying vec4 v_color;\nvoid main(){\n"
            + " vec2 pos = a_position + u_mapOffset;\n"
            + " pos.y = -(a_position.y + u_mapOffset.y);\n"
            + " gl_Position = u_projTrans * vec4(pos,0.0,1.0);\n"
            + " v_color = vec4(a_color.rgb,a_color.a*u_alphaScale);\n}";
    private static final String FRAGMENT =
            "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "varying vec4 v_color;\nvoid main(){gl_FragColor=v_color;}";

    private static final IntBuffer GL_INT = ByteBuffer.allocateDirect(4)
            .order(ByteOrder.nativeOrder()).asIntBuffer();
    private static final Matrix4 matrix = new Matrix4();
    private static final ArrayList<Mesh> meshes = new ArrayList<Mesh>();
    private static final float[] vertices = new float[4096 * 6 * 6];
    private static Object app, context, lastGame, lastMap;
    private static ShaderProgram shader;
    private static int cursor, lastSize, lastTurn, lastFactor, frames;
    private static float lastWidth, lastHeight, lastRealWidth;
    private static float minBorderX, maxBorderX;
    private static int[] owners = new int[0], colors = new int[0];

    private static void flush() {
        if (cursor == 0) return;
        VertexAttributes layout = new VertexAttributes(new VertexAttribute[] {
                new VertexAttribute(1, 2, "a_position"), VertexAttribute.ColorUnpacked()});
        Mesh mesh = new Mesh(true, cursor / 6, 0, layout);
        mesh.setVertices(vertices, 0, cursor);
        meshes.add(mesh);
        cursor = 0;
    }

    private static void vertex(float x, float y, float r, float g, float b, float a) {
        minBorderX = Math.min(minBorderX, x);
        maxBorderX = Math.max(maxBorderX, x);
        vertices[cursor++] = x;
        vertices[cursor++] = y;
        vertices[cursor++] = r;
        vertices[cursor++] = g;
        vertices[cursor++] = b;
        vertices[cursor++] = a;
    }

    private static void strip(float x, float y, float u, float v, float dx, float dy,
                              float r, float g, float b, float outer, float inner) {
        if (cursor == vertices.length) flush();
        vertex(x, y, r, g, b, outer);
        vertex(u, v, r, g, b, outer);
        vertex(u + dx, v + dy, r, g, b, inner);
        vertex(x, y, r, g, b, outer);
        vertex(u + dx, v + dy, r, g, b, inner);
        vertex(x + dx, y + dy, r, g, b, inner);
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

    private static void glow(Province p, float x, float y, float u, float v,
                             float nx, float ny, boolean coast, float worldW) {
        Civilization c = civ(p.getCivID());
        if (c == null) return;
        float span = Math.min(p.getMaxX() - p.getMinX(), p.getMaxY() - p.getMinY());
        float width = Math.min(coast ? 9.5f : 14f, span * 0.5f);
        for (int i = 1; i <= 3; i++) {
            float t = i * 0.25f;
            float local = depth(p, x + (u - x) * t, y + (v - y) * t, nx, ny, worldW);
            width = Math.min(width, local * 0.5f);
            if (width <= 0f) return;
        }
        float r = c.getR() / 255f, g = c.getG() / 255f, b = c.getB() / 255f;
        float l = 0.299f * r + 0.587f * g + 0.114f * b;
        strip(x, y, u, v, nx * width, ny * width, clamp01(l + (r - l) * 1.25f),
                clamp01(l + (g - l) * 1.25f), clamp01(l + (b - l) * 1.25f),
                coast ? 0.52f : 0.72f, 0f);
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

    private static void borders(Province p, List<?> edges, boolean coast, int size, int factor, float worldW) {
        if (edges == null) return;
        for (int i = 0; i < edges.size(); i++) {
            Province_Border edge = (Province_Border) edges.get(i);
            if (edge == null || edge.lPointsX == null || edge.lPointsY == null) continue;
            Province q = null;
            if (!coast) {
                int id = edge.getWithProvinceID();
                if (id < 0 || id >= size) continue;
                q = CFG.game.getProvince(id);
                if (q == null || q.getCivID() == p.getCivID()) continue;
            }
            int n = Math.min(edge.lPointsX.size(), edge.lPointsY.size());
            if (n < 2) continue;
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
                if (len == 0f) {
                    x = rawU;
                    y = v;
                    continue;
                }
                float nx = -dy / len, ny = dx / len;
                float mx = (x + u) * 0.5f, my = (y + v) * 0.5f;
                for (float probe = 1.0f; probe >= 0.25f; probe *= 0.5f) {
                    boolean plus = containsPoint(p, mx + nx * probe, my + ny * probe, worldW);
                    boolean minus = containsPoint(p, mx - nx * probe, my - ny * probe, worldW);
                    if (plus == minus) continue;
                    float dirP = plus ? 1f : -1f;
                    glow(p, x, y, u, v, nx * dirP, ny * dirP, coast, worldW);
                    if (!coast && q.getCivID() > 0) glow(q, x, y, u, v, nx * -dirP, ny * -dirP, false, worldW);
                    break;
                }
                if (!coast) {
                    strip(x - nx * 0.75f, y - ny * 0.75f, u - nx * 0.75f, v - ny * 0.75f,
                            nx * 1.5f, ny * 1.5f, 0.07f, 0.08f, 0.10f, 0.78f, 0.78f);
                }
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
        for (int i = 0; i < size; i++) {
            Province p = CFG.game.getProvince(i);
            if (p == null || p.getSeaProvince() || p.getCivID() <= 0) continue;
            borders(p, p.lProvinceBordersLandByLand, false, size, factor, worldW);
            borders(p, p.getProvinceBordersLandBySea(), true, size, factor, worldW);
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
            shader.setUniformf("u_alphaScale", 0.72f + 0.23f * zoom(scale));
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
