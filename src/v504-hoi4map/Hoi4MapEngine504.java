package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;

public final class Hoi4MapEngine504 {
    private Hoi4MapEngine504() {}

    private static final String VERTEX =
        "attribute vec4 a_position;\n" +
        "attribute vec4 a_color;\n" +
        "attribute vec2 a_texCoord0;\n" +
        "uniform mat4 u_projTrans;\n" +
        "varying vec4 v_color;\n" +
        "varying vec2 v_texCoords;\n" +
        "void main() {\n" +
        "  v_color = a_color; v_color.a *= 255.0 / 254.0;\n" +
        "  v_texCoords = a_texCoord0;\n" +
        "  gl_Position = u_projTrans * a_position;\n" +
        "}\n";

    private static final String FRAGMENT =
        "#ifdef GL_ES\nprecision mediump float;\n#endif\n" +
        "varying vec4 v_color;\n" +
        "varying vec2 v_texCoords;\n" +
        "uniform sampler2D u_texture;\n" +
        "uniform vec3 u_sunDir;\n" +
        "uniform float u_bump, u_strength;\n" +
        "void main() {\n" +
        "  vec4 tex = texture2D(u_texture, v_texCoords);\n" +
        "  vec2 nxy = (tex.rg * 2.0 - 1.0) * u_bump;\n" +
        "  vec3 N = normalize(vec3(nxy, 1.0));\n" +
        "  float ndl = dot(N, normalize(u_sunDir));\n" +
        "  vec3 H = normalize(normalize(u_sunDir) + vec3(0.0, 0.0, 1.0));\n" +
        "  float spec = pow(max(dot(N, H), 0.0), 18.0) * smoothstep(0.55, 0.92, tex.b);\n" +
        "  if (tex.b <= 0.58) spec = 0.0;\n" +
        "  float lit = clamp(ndl * 1.45, -1.0, 1.0);\n" +
        "  vec3 col = mix(vec3(0.05, 0.09, 0.15), vec3(1.0, 0.95, 0.84), clamp(lit * 0.5 + 0.5, 0.0, 1.0));\n" +
        "  col += vec3(0.95, 0.96, 1.0) * spec * 0.55;\n" +
        "  float alpha = clamp(tex.a * u_strength * (0.55 + abs(lit) * 0.65), 0.0, 0.88) * v_color.a;\n" +
        "  gl_FragColor = vec4(col, alpha);\n" +
        "}\n";

    private static final Texture[] faces = new Texture[2];
    private static final long[] retry = new long[2];
    private static Object session;
    private static ShaderProgram shader;
    private static boolean attempted;

    private static void release(Disposable resource) {
        if (resource == null) return;
        try {
            resource.dispose();
        } catch (RuntimeException error) {
            if (Gdx.app != null) Gdx.app.error("Relief504", "Dispose failed", error);
        }
    }

    public static void dispose() {
        for (int i = 0; i < 2; i++) {
            release(faces[i]);
            faces[i] = null;
            retry[i] = 0L;
        }
        release(shader);
        shader = null;
        attempted = false;
        session = null;
    }

    private static boolean ready() {
        if (attempted) return shader != null;
        attempted = true;
        boolean previous = ShaderProgram.pedantic;
        ShaderProgram candidate = null;
        try {
            ShaderProgram.pedantic = false;
            candidate = new ShaderProgram(VERTEX, FRAGMENT);
            if (!candidate.isCompiled()) {
                Gdx.app.error("Relief504", candidate.getLog());
                return false;
            }
            shader = candidate;
            return true;
        } catch (RuntimeException error) {
            Gdx.app.error("Relief504", "Shader unavailable", error);
            return false;
        } finally {
            ShaderProgram.pedantic = previous;
            if (shader == null) release(candidate);
        }
    }

    private static Texture face(int i) {
        if (faces[i] != null) return faces[i];
        long now = System.nanoTime();
        if (retry[i] != 0L && now - retry[i] < 0L) return null;
        Texture texture = null;
        try {
            texture = new Texture(Gdx.files.internal(i == 0
                ? "map/backgrounds/relief394_0.png" : "map/backgrounds/relief394_1.png"), false);
            faces[i] = texture;
            return texture;
        } catch (RuntimeException error) {
            release(texture);
            retry[i] = now + 30000000000L;
            Gdx.app.error("Relief504", "Terrain lighting unavailable", error);
            return null;
        }
    }

    public static void draw(SpriteBatch batch) {
        if (session != null && session != Gdx.app) {
            for (int i = 0; i < faces.length; i++) {
                faces[i] = null;
                retry[i] = 0L;
            }
            shader = null;
            attempted = false;
        }
        session = Gdx.app;
        if (session == null || CFG.menuManager == null || !CFG.menuManager.getInGameView()
                || CFG.viewsManager == null || OccMap340.active() || CFG.map == null) return;
        int view = CFG.viewsManager.getActiveViewID();
        if (view >= 0 && view != ViewsManager.VIEW_TERRAIN_TYPE_MODE) return;
        Map_BG bg = CFG.map.getMapBG();
        if (bg == null || bg.getWidth_Real() != 4440 || bg.getHeight_Real() != 2600
                || !"Earth/".equalsIgnoreCase(CFG.map.getFile_ActiveMap_Path())) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        float factor = bg.getMapScale();
        if (!(scale > 0f && factor > 0f) || !ready()) return;

        Map_Coordinates camera = CFG.map.getMapCoordinates();
        float width = 4440.0f * factor;
        float half = 2220.0f * factor;
        float height = 2600.0f * factor;
        float y = -(float) camera.getPosY() - height;
        float start = camera.getPosX();
        start -= (float) Math.ceil(start / width) * width;
        float right = CFG.GAME_WIDTH / scale;
        float zoom = Math.max(0f, Math.min(1f, (scale - 0.5f) / 1.5f));
        float east = (float) -Math.sin(Clock399s43.hour() * (Math.PI / 12.0));
        try {
            batch.setShader(shader);
            shader.setUniformf("u_sunDir", east, 0.85f, 0.48f);
            shader.setUniformf("u_bump", 2.6f + zoom * 0.8f);
            shader.setUniformf("u_strength", 0.68f + zoom * 0.17f);
            batch.setColor(Color.WHITE);
            for (float origin = start; origin < right; origin += width) {
                for (int i = 0; i < 2; i++) {
                    float x = origin + i * half;
                    if (x >= right || x + half <= 0f) continue;
                    Texture texture = face(i);
                    if (texture != null) batch.draw(texture, x, y, half, height, 0f, 1f, 1f, 0f);
                }
            }
        } finally {
            try {
                batch.setShader(null);
            } finally {
                batch.setColor(Color.WHITE);
            }
        }
    }
}
