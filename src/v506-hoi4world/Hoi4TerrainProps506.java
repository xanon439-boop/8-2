package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import java.util.ArrayList;
import java.util.Random;

public final class Hoi4TerrainProps506 {
    private Hoi4TerrainProps506() {}
    private static final Color SAVED_COLOR = new Color();

    private static final String VERTEX =
            "attribute vec3 a_position, a_normal; attribute vec4 a_color;\n"
            + "uniform mat4 u_projTrans; uniform vec2 u_mapOffset;\n"
            + "uniform vec3 u_sunDir;\n"
            + "varying vec4 v_color; varying float v_height;\n"
            + "void main(){\n"
            + " vec2 pos = a_position.xy + u_mapOffset;\n"
            + " pos.y -= a_position.z * 0.85;\n"
            + " pos.x += a_position.z * 0.22;\n"
            // Game_Render draws down from the map origin along negative batch Y.
            + " pos.y = -pos.y;\n"
            + " gl_Position = u_projTrans * vec4(pos, 0.0, 1.0);\n"
            + " float ndl = max(dot(normalize(a_normal), normalize(u_sunDir)), 0.0);\n"
            + " vec3 light = vec3(0.31,0.35,0.42) + ndl * vec3(1.24,1.12,0.90);\n"
            + " v_color = vec4(a_color.rgb * light, a_color.a); v_height = a_position.z;\n"
            + "}";
    private static final String FRAGMENT =
            "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "varying vec4 v_color; varying float v_height; uniform float u_night;\n"
            + "void main(){\n"
            + " vec3 c = v_color.rgb * mix(vec3(1.0),vec3(0.22,0.30,0.48),u_night);\n"
            + " if(v_color.a > 0.95 && u_night > 0.15){\n"
            + "  float band = abs(fract(v_height / 3.0) - 0.5);\n"
            + "  float glow = (1.0 - smoothstep(0.07,0.24,band)) * smoothstep(0.15,1.0,u_night);\n"
            + "  c += vec3(1.0,0.68,0.26) * glow;\n"
            + " } gl_FragColor = vec4(c,v_color.a < 0.5 ? v_color.a : 1.0);\n"
            + "}";

    private static final ArrayList<Mesh> meshes = new ArrayList<Mesh>();
    private static final com.badlogic.gdx.math.Matrix4 TMP_MAT = new com.badlogic.gdx.math.Matrix4();
    private static ShaderProgram meshShader;
    private static Texture glow;
    private static Object context, game;
    private static int provincesSize, used;
    private static float[] lights;

    // Only constructed when the map changes. Each triangle owns its flat normal.
    private static final class Builder {
        final float[] data = new float[30000 * 7];
        final Random random = new Random(506);
        int cursor;
        float nx, ny, nz, color;

        void vertex(float x, float y, float z) {
            data[cursor++] = x;
            data[cursor++] = y;
            data[cursor++] = z;
            data[cursor++] = nx;
            data[cursor++] = ny;
            data[cursor++] = nz;
            data[cursor++] = color;
        }

        void flush() {
            if (cursor == 0) return;
            VertexAttributes layout = new VertexAttributes(new VertexAttribute[] {
                    VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.ColorPacked()});
            Mesh mesh = new Mesh(true, cursor / 7, 0, layout);
            meshes.add(mesh);
            mesh.setVertices(data, 0, cursor);
            cursor = 0;
        }

        void model(float x, float y, boolean building, boolean capital) {
            if (cursor + (building ? 33 : 15) * 7 > data.length) flush();
            float r = building ? 1.7f + random.nextFloat() * 1.3f
                    : (3.5f + random.nextFloat() * 2f) * 0.70710678f;
            float h = building ? (capital ? 14f : 10f) + random.nextFloat() * 8f
                    : 8f + random.nextFloat() * 8f;
            float inv = 1f / (float) Math.sqrt(h * h + r * r);
            // Ground shadow extends southeast from the footprint diagonal.
            nx = ny = 0f;
            nz = 1f;
            color = Color.toFloatBits(0.03f, 0.04f, 0.06f, 0.40f);
            vertex(x-r, y+r, 0);
            vertex(x+r, y-r, 0);
            vertex(x+r+h*0.42f, y+r+h*0.29f, 0);
            color = building ? Color.toFloatBits(0.69f, 0.63f, 0.55f, 0.99f)
                    : random.nextBoolean() ? Color.toFloatBits(0.12f, 0.33f, 0.21f, 0.8f)
                    : Color.toFloatBits(0.17f, 0.37f, 0.23f, 0.8f);
            // Back faces first, then the two faces toward the oblique camera.
            for (int side = 0; side < 4; side++) {
                int dx = side == 1 ? 1 : side == 3 ? -1 : 0;
                int dy = side == 0 ? -1 : side == 2 ? 1 : 0;
                float ax = x + (dx + dy) * r, ay = y + (dy - dx) * r;
                float bx = x + (dx - dy) * r, by = y + (dy + dx) * r;
                nx = building ? dx : dx * h * inv;
                ny = building ? dy : dy * h * inv;
                nz = building ? 0f : r * inv;
                vertex(ax, ay, 0);
                vertex(bx, by, 0);
                if (building) {
                    vertex(bx, by, h);
                    vertex(ax, ay, 0);
                    vertex(bx, by, h);
                    vertex(ax, ay, h);
                } else {
                    vertex(x, y, h);
                }
            }
            if (!building) return;
            nx = ny = 0;
            nz = 1;
            color = random.nextBoolean() ? Color.toFloatBits(0.59f, 0.31f, 0.21f, 0.8f)
                    : Color.toFloatBits(0.34f, 0.39f, 0.45f, 0.8f);
            vertex(x-r, y-r, h);
            vertex(x+r, y-r, h);
            vertex(x+r, y+r, h);
            vertex(x-r, y-r, h);
            vertex(x+r, y+r, h);
            vertex(x-r, y+r, h);
        }

        void cluster(Province p, boolean urban, boolean capital) {
            float x = p.getCenterX(), y = p.getCenterY();
            float w = Math.min(urban ? 24f : 56f, (p.getMaxX() - p.getMinX()) * 0.8f);
            float h = Math.min(urban ? 20f : 48f, (p.getMaxY() - p.getMinY()) * 0.8f);
            int n = urban ? 6 + random.nextInt(9) : 5 + random.nextInt(4);
            int cols = urban ? 4 : 3;
            int rows = (n + cols - 1) / cols;
            for (int i = 0; i < n; i++) {
                float u = (i % cols + 0.25f + random.nextFloat() * 0.5f) / cols;
                float v = (i / cols + 0.25f + random.nextFloat() * 0.5f) / rows;
                model(x + (u - 0.5f) * w, y + (v - 0.5f) * h, urban, capital);
            }
            if (!urban) return;
            n = 12 + random.nextInt(13);
            for (int i = 0; i < n; i++) {
                lights[used++] = x + (random.nextFloat() - 0.5f) * w;
                lights[used++] = y + (random.nextFloat() - 0.5f) * h;
                lights[used++] = 2.2f + random.nextFloat() * 3.3f;
            }
        }
    }

    private static void rebuild(int total) {
        clearMeshes(true);
        lights = new float[total * 24 * 3];
        used = 0;
        Builder b = new Builder();
        for (int i = 0; i < total; i++) {
            Province p = CFG.game.getProvince(i);
            if (p == null || p.getSeaProvince()) continue;
            String tname = CFG.terrainTypesManager.getName(p.getTerrainTypeID());
            if (tname == null) tname = "";
            if (tname.contains("森林") || tname.contains("丛林") || tname.contains("Forest")
                    || tname.contains("Jungle")) b.cluster(p, false, false);
            boolean capital = p.getIsCapital();
            if (capital || tname.contains("citi") || tname.contains("城市")
                    || tname.contains("都市") || tname.contains("Urban")) {
                b.cluster(p, true, capital);
            }
        }
        b.flush();
        provincesSize = total;
        game = CFG.game;
    }

    private static Texture createGlow() {
        Pixmap p = new Pixmap(32, 32, Pixmap$Format.RGBA8888);
        try {
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 32; x++) {
                    float dx = x - 15.5f, dy = y - 15.5f;
                    float d = (dx * dx + dy * dy) / 256f;
                    int alpha = (int) (255f * Math.max(0f, 1f - d) / (1f + 32f * d));
                    p.drawPixel(x, y, 0xffbc4900 | alpha);
                }
            }
            return new Texture(p);
        } finally {
            p.dispose();
        }
    }

    private static void drawUrbanLights(SpriteBatch batch, float ox, float oy,
                                        float width, float scale, float night) {
        if (used == 0 || night <= 0f) return;
        if (glow == null) glow = createGlow();
        float right = CFG.GAME_WIDTH / scale, bottom = CFG.GAME_HEIGHT / scale;
        SAVED_COLOR.set(batch.getColor());
        try {
            batch.setColor(1f, 1f, 1f, 0.42f * night);
            for (int i = 0; i < used; i += 3) {
                float y = lights[i+1] + oy, r = lights[i+2];
                if (y < -r || y > bottom + r) continue;
                float x = lights[i] + ox;
                x -= (float) Math.floor((x + r) / width) * width;
                for (; x <= right + r; x += width) {
                    batch.draw(glow, x-r, -y-r, r*2, r*2);
                }
            }
        } finally {
            batch.setColor(SAVED_COLOR);
        }
    }

    private static void renderMeshes(SpriteBatch batch, float ox, float oy,
                                     float width, float scale, float night) {
        if (meshes.isEmpty()) return;
        if (meshShader == null) {
            meshShader = new ShaderProgram(VERTEX, FRAGMENT);
            if (!meshShader.isCompiled() && Gdx.app != null) {
                Gdx.app.error("Hoi4TerrainProps506", meshShader.getLog());
            }
        }
        if (!meshShader.isCompiled()) return;
        batch.end();
        try {
            boolean blend = Gdx.gl.glIsEnabled(GL20.GL_BLEND);
            Gdx.gl.glEnable(GL20.GL_BLEND);
            try {
                meshShader.bind();
                TMP_MAT.set(batch.getProjectionMatrix()).mul(batch.getTransformMatrix());
                meshShader.setUniformMatrix("u_projTrans", TMP_MAT);
                meshShader.setUniformf("u_sunDir", -0.80f, -0.55f, 0.65f);
                meshShader.setUniformf("u_night", night);
                float first = ox - (float) Math.ceil((ox + 32f) / width) * width;
                for (float offset = first; offset <= CFG.GAME_WIDTH / scale + 32f; offset += width) {
                    meshShader.setUniformf("u_mapOffset", offset, oy);
                    for (int i = 0; i < meshes.size(); i++) {
                        meshes.get(i).render(meshShader, GL20.GL_TRIANGLES);
                    }
                }
            } finally {
                if (!blend) Gdx.gl.glDisable(GL20.GL_BLEND);
            }
        } finally {
            batch.begin();
        }
    }

    public static void draw(SpriteBatch batch) {
        if (context != Gdx.app) {
            dispose();
            context = Gdx.app;
        }
        if (context == null || Gdx.gl == null || CFG.game == null || CFG.map == null
                || CFG.terrainTypesManager == null || batch == null) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        if (scale < 0.40f) return;
        float hour = (float) Clock399s43.smoothHour();
        float a = Math.min(1f, Math.max(0f, Math.abs(hour - 12f) - 7f));
        float night = a * a * (3f - 2f * a);
        if (scale < 0.42f && night == 0f) return;
        float width = CFG.map.getMapBG().getWidth_Real();
        if (width <= 0f) return;
        float ox = CFG.map.getMapCoordinates().getPosX();
        float oy = CFG.map.getMapCoordinates().getPosY();
        int total = CFG.game.getProvincesSize();
        if (game != CFG.game || total != provincesSize) rebuild(total);
        if (scale >= 0.42f) renderMeshes(batch, ox, oy, width, scale, night);
        drawUrbanLights(batch, ox, oy, width, scale, night);
    }

    private static void clearMeshes(boolean release) {
        if (release) {
            for (int i = 0; i < meshes.size(); i++) meshes.get(i).dispose();
        }
        meshes.clear();
    }

    public static void dispose() {
        boolean release = context != null && context == Gdx.app && Gdx.gl != null;
        clearMeshes(release);
        if (release && meshShader != null) meshShader.dispose();
        if (release && glow != null) glow.dispose();
        meshShader = null;
        glow = null;
        lights = null;
        used = provincesSize = 0;
        context = game = null;
    }
}
