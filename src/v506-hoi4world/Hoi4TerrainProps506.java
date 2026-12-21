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
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

public final class Hoi4TerrainProps506 {
    private Hoi4TerrainProps506() {}
    private static final Color SAVED_COLOR = new Color();

    private static final String VERTEX =
            "#ifdef GL_ES\nprecision highp float;\n#endif\n"
            + "attribute vec3 a_position;\n"
            + "attribute vec3 a_normal;\n"
            + "attribute vec4 a_color;\n"
            + "uniform mat4 u_projTrans;\n"
            + "uniform vec2 u_mapOffset;\n"
            + "uniform vec3 u_sunDir;\n"
            + "varying mediump vec4 v_color;\n"
            + "varying mediump float v_height;\n"
            + "void main(){\n"
            + " vec2 pos = a_position.xy + u_mapOffset;\n"
            + " pos.y -= a_position.z * 0.85;\n"
            + " pos.x += a_position.z * 0.22;\n"
            // Game_Render draws down from the map origin along negative batch Y.
            + " pos.y = -pos.y;\n"
            + " gl_Position = u_projTrans * vec4(pos, 0.0, 1.0);\n"
            + " float ndl = max(dot(normalize(a_normal), normalize(u_sunDir)), 0.0);\n"
            + " vec3 light = vec3(0.44,0.48,0.54) + ndl * vec3(1.24,1.12,0.90);\n"
            + " v_color = vec4(a_color.rgb * light, a_color.a); v_height = a_position.z;\n"
            + "}";
    private static final String FRAGMENT =
            "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "varying mediump vec4 v_color;\n"
            + "varying mediump float v_height;\n"
            + "uniform float u_night;\n"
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
    private static Object glContext;
    private static final byte NONE = 0, CITY = 1, PORT = 2, TOWN = 3, FOREST = 4, JUNGLE = 5;
    private static int provincesSize, used;
    private static float[] lights;

    private static final IntBuffer GL_VALUE =
            ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asIntBuffer();

    private static void ensureLightCapacity(int extra) {
        int required = used + extra * 3;
        if (required > lights.length) {
            lights = Arrays.copyOf(lights, Math.max(required, lights.length * 2));
        }
    }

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

        void model(float x, float y, byte terrain, boolean tower) {
            boolean city = terrain == CITY, port = terrain == PORT;
            boolean building = city || port || terrain == TOWN;
            boolean jungle = terrain == JUNGLE;
            if (cursor + (building ? 33 : 15) * 7 > data.length) flush();
            float size = random.nextFloat(), height = random.nextFloat();
            float r, h;
            if (city) {
                r = 3f + size * 2.2f;
                h = tower ? 25f + height * 3f : 14f + height * 10f;
            } else if (port) {
                r = 2.8f + size * 1.8f;
                h = 11f + height * 9f;
            } else if (building) {
                r = 2.4f + size * 1.4f;
                h = 8f + height * 6f;
            } else {
                r = jungle ? 4.6f + size : 3.6f + size;
                h = 12f + height * 10f;
            }
            float rx = port ? 4f + size * 0.6f : r;
            float inv = 1f / (float) Math.sqrt(h * h + r * r);
            // Ground shadow extends southeast from the footprint diagonal.
            nx = ny = 0f;
            nz = 1f;
            color = Color.toFloatBits(0.03f, 0.04f, 0.06f, 0.40f);
            vertex(x-rx, y+r, 0);
            vertex(x+rx, y-r, 0);
            vertex(x+rx+h*0.42f, y+r+h*0.29f, 0);
            float tone = random.nextFloat() * 0.08f;
            if (building) {
                color = port ? Color.toFloatBits(0.52f, 0.56f, 0.60f + tone, 0.99f)
                        : Color.toFloatBits(0.61f + tone, 0.56f + tone, 0.49f + tone, 0.99f);
            } else {
                color = jungle ? Color.toFloatBits(0.09f, 0.28f + tone, 0.13f, 0.8f)
                        : Color.toFloatBits(0.14f, 0.35f + tone, 0.29f, 0.8f);
            }
            // Back faces first, then the two faces toward the oblique camera.
            for (int side = 0; side < 4; side++) {
                int dx = side == 1 ? 1 : side == 3 ? -1 : 0;
                int dy = side == 0 ? -1 : side == 2 ? 1 : 0;
                float ax = x + (dx + dy) * rx, ay = y + (dy - dx) * r;
                float bx = x + (dx - dy) * rx, by = y + (dy + dx) * r;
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
            vertex(x-rx, y-r, h);
            vertex(x+rx, y-r, h);
            vertex(x+rx, y+r, h);
            vertex(x-rx, y-r, h);
            vertex(x+rx, y+r, h);
            vertex(x-rx, y+r, h);
        }

        void cluster(Province p, byte terrain) {
            boolean city = terrain == CITY, port = terrain == PORT;
            boolean town = terrain == TOWN;
            float x = p.getCenterX(), y = p.getCenterY();
            float coverage = city ? 0.82f : port ? 0.78f : town ? 0.72f : 0.8f;
            float w = Math.min(city ? 42f : port ? 34f : town ? 24f : 56f,
                    (p.getMaxX() - p.getMinX()) * coverage);
            float h = Math.min(city ? 36f : port ? 30f : town ? 20f : 48f,
                    (p.getMaxY() - p.getMinY()) * coverage);
            int n = city ? 12 + random.nextInt(9) : port ? 8 + random.nextInt(7)
                    : town ? 5 + random.nextInt(5) : 10 + random.nextInt(9);
            int cols = town ? 3 : port ? 4 : 5;
            int rows = (n + cols - 1) / cols;
            int center = ((rows - 1) / 2) * cols + cols / 2;
            for (int i = 0; i < n; i++) {
                float u = (i % cols + 0.25f + random.nextFloat() * 0.5f) / cols;
                float v = (i / cols + 0.25f + random.nextFloat() * 0.5f) / rows;
                model(x + (u - 0.5f) * w, y + (v - 0.5f) * h, terrain, city && i == center);
            }
            if (!city && !port && !town) return;
            n = city ? 32 + random.nextInt(17) : port ? 22 + random.nextInt(13)
                    : 10 + random.nextInt(9);
            ensureLightCapacity(n);
            for (int i = 0; i < n; i++) {
                lights[used++] = x + (random.nextFloat() - 0.5f) * w;
                lights[used++] = y + (random.nextFloat() - 0.5f) * h;
                lights[used++] = city ? 3.5f + random.nextFloat() * 4f
                        : port ? 3f + random.nextFloat() * 3.4f : 2.4f + random.nextFloat() * 2.4f;
            }
        }
    }

    private static byte classify(String tag) {
        if ("citi".equals(tag)) return CITY;
        if ("港口".equals(tag)) return PORT;
        if ("小镇".equals(tag)) return TOWN;
        if ("森林".equals(tag)) return FOREST;
        if ("丛林".equals(tag)) return JUNGLE;
        return NONE;
    }

    private static void rebuild(int total) {
        clearMeshes(true);
        lights = new float[144];
        used = 0;
        // Terrain IDs are map-specific. Only mesh generation needs this lookup.
        byte[] kinds = new byte[CFG.terrainTypesManager.getTerrainsSize()];
        for (int id = 0; id < kinds.length; id++) {
            kinds[id] = classify(CFG.terrainTypesManager.getTag(id));
        }
        Builder b = new Builder();
        for (int i = 0; i < total; i++) {
            Province p = CFG.game.getProvince(i);
            if (p == null || p.getSeaProvince()) continue;
            int id = p.getTerrainTypeID();
            if (id >= 0 && id < kinds.length && kinds[id] != NONE) {
                b.cluster(p, kinds[id]);
            }
        }
        b.flush();
        provincesSize = total;
        game = CFG.game;
    }

    private static Texture createGlow() {
        Pixmap p = new Pixmap(64, 64, Pixmap$Format.RGBA8888);
        try {
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    float dx = x - 31.5f, dy = y - 31.5f;
                    float d = (dx * dx + dy * dy) / 1024f;
                    float fade = 1.0f / (1.0f + 10.0f * d);
                    float t = Math.min(1f, (float) Math.sqrt(d));
                    int green = Math.round(224 - 70 * t), blue = Math.round(128 - 82 * t);
                    int alpha = Math.round(255f * fade * Math.min(1f, (1f - t) * 8f));
                    p.drawPixel(x, y, 0xff000000 | (green << 16) | (blue << 8) | alpha);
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
            float opacity = scale >= 0.35f ? 0.78f : 0.55f + 0.23f * (scale - 0.16f) / 0.19f;
            batch.setColor(1f, 1f, 1f, opacity * night);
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

    private static int glValue(GL20 gl, int name) {
        GL_VALUE.clear();
        gl.glGetIntegerv(name, GL_VALUE);
        return GL_VALUE.get(0);
    }

    private static void restoreFlag(GL20 gl, int flag, boolean enabled) {
        if (enabled) gl.glEnable(flag);
        else gl.glDisable(flag);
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
        // SpriteBatch.end itself changes blending.
        GL20 gl = Gdx.gl;
        boolean blend = gl.glIsEnabled(GL20.GL_BLEND);
        boolean depth = gl.glIsEnabled(GL20.GL_DEPTH_TEST);
        boolean cull = gl.glIsEnabled(GL20.GL_CULL_FACE);
        int srcRGB = glValue(gl, GL20.GL_BLEND_SRC_RGB);
        int dstRGB = glValue(gl, GL20.GL_BLEND_DST_RGB);
        int srcAlpha = glValue(gl, GL20.GL_BLEND_SRC_ALPHA);
        int dstAlpha = glValue(gl, GL20.GL_BLEND_DST_ALPHA);
        try {
            batch.end();
            try {
                gl.glDisable(GL20.GL_DEPTH_TEST);
                gl.glDisable(GL20.GL_CULL_FACE);
                gl.glEnable(GL20.GL_BLEND);
                gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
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
                batch.begin();
            }
        } finally {
            gl.glBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha);
            restoreFlag(gl, GL20.GL_BLEND, blend);
            restoreFlag(gl, GL20.GL_DEPTH_TEST, depth);
            restoreFlag(gl, GL20.GL_CULL_FACE, cull);
        }
    }

    public static void draw(SpriteBatch batch) {
        if (context != Gdx.app || glContext != Gdx.gl) {
            reset(false);
            context = Gdx.app;
            glContext = Gdx.gl;
        }
        if (context == null || Gdx.gl == null || CFG.game == null || CFG.map == null
                || CFG.terrainTypesManager == null || batch == null) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        if (scale < 0.16f) return;
        float hour = (float) Clock399s43.smoothHour();
        float a = Math.min(1f, Math.max(0f, Math.abs(hour - 12f) - 7f));
        float night = a * a * (3f - 2f * a);
        if (scale < 0.18f && night == 0f) return;
        float width = CFG.map.getMapBG().getWidth_Real();
        if (width <= 0f) return;
        float ox = CFG.map.getMapCoordinates().getPosX();
        float oy = CFG.map.getMapCoordinates().getPosY();
        int total = CFG.game.getProvincesSize();
        if (game != CFG.game || total != provincesSize) rebuild(total);
        if (scale >= 0.18f) renderMeshes(batch, ox, oy, width, scale, night);
        drawUrbanLights(batch, ox, oy, width, scale, night);
    }

    private static void clearMeshes(boolean release) {
        if (release) {
            for (int i = 0; i < meshes.size(); i++) meshes.get(i).dispose();
        }
        meshes.clear();
    }

    public static void dispose() {
        reset(context != null && context == Gdx.app && glContext != null && glContext == Gdx.gl);
    }

    private static void reset(boolean release) {
        clearMeshes(release);
        if (release && meshShader != null) meshShader.dispose();
        if (release && glow != null) glow.dispose();
        meshShader = null;
        glow = null;
        lights = null;
        used = provincesSize = 0;
        context = glContext = game = null;
    }
}
