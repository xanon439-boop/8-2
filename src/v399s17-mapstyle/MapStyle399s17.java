package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;

public final class MapStyle399s17 {
    private MapStyle399s17() {}

    private static final class Config {
        final boolean enabled;
        final boolean political;
        final float saturation;
        final float politicalAlphaFar;
        final float politicalAlphaNear;
        final boolean relief;
        final float reliefMinAlpha;
        final float reliefMaxAlpha;
        final float paperStrengthMul;
        final boolean border;
        final float borderAlphaMul;
        final float provBorderAlphaMul;
        final boolean navyOcean;
        final float oceanGlintMul;
        final boolean cityLights;
        final float lightDensityFar;
        final float lightDensityMid;
        final float lightDensityNear;
        final float lightSizeMul;
        final float lightHaloAlphaMul;

        private static boolean flag(JsonValue root, String key) {
            if (root == null) return true;
            JsonValue v = root.get(key);
            if (v == null || !v.isBoolean()) throw new IllegalArgumentException(key);
            return v.asBoolean();
        }

        private static float number(JsonValue root, String key, float fallback, float max) {
            JsonValue v = root == null ? null : root.get(key);
            if (v == null) return fallback;
            if (!v.isNumber()) throw new IllegalArgumentException(key);
            float value = v.asFloat();
            if (!(value >= 0f && value <= max)) throw new IllegalArgumentException(key);
            return value;
        }

        Config(JsonValue root, boolean missing) {
            enabled = root == null ? missing : flag(root, "enabled");
            political = flag(root, "political");
            saturation = number(root, "saturation", 0.78f, 1f);
            politicalAlphaFar = number(root, "political_alpha_far", 0.91f, 1f);
            politicalAlphaNear = number(root, "political_alpha_near", 0.59f, 1f);
            relief = root == null || !root.has("relief") || flag(root, "relief");
            reliefMinAlpha = number(root, "relief_min_alpha", 0.61f, 1f);
            reliefMaxAlpha = number(root, "relief_max_alpha", Math.max(0.87f, reliefMinAlpha), 1f);
            paperStrengthMul = number(root, "paper_strength_mul", 0.34f, 2f);
            border = flag(root, "border");
            borderAlphaMul = number(root, "border_alpha_mul", 1f, 2f);
            provBorderAlphaMul = number(root, "prov_border_alpha_mul", 0.94f, 2f);
            navyOcean = flag(root, "navy_ocean");
            oceanGlintMul = number(root, "ocean_glint_mul", 0.50f, 1f);
            cityLights = flag(root, "city_lights");
            lightDensityFar = number(root, "light_density_far", 0.15f, 1f);
            lightDensityMid = number(root, "light_density_mid", 0.39f, 1f);
            lightDensityNear = number(root, "light_density_near", 0.72f, 1f);
            lightSizeMul = number(root, "light_size_mul", 0.51f, 1.5f);
            lightHaloAlphaMul = number(root, "light_halo_alpha_mul", 0.29f, 2f);
            if (politicalAlphaNear > politicalAlphaFar || reliefMinAlpha > reliefMaxAlpha
                    || lightDensityFar > lightDensityMid || lightDensityMid > lightDensityNear)
                throw new IllegalArgumentException();
        }
    }

    private static Config load() {
        try {
            FileHandle file = Gdx.files.internal("UI/v399s17_mapstyle/map_style_config.json");
            if (!file.exists()) return new Config(null, true);
            JsonValue root = new JsonReader().parse(file.readString("UTF-8"));
            return new Config(root, false);
        } catch (Throwable ignored) {
            return new Config(null, false);
        }
    }

    private static final class Lazy {
        static final Config C = load();
    }

    public static boolean isEnabled() { return Lazy.C.enabled; }
    public static boolean isPolitical() { return isEnabled() && Lazy.C.political; }
    public static float saturation() { return Lazy.C.saturation; }
    public static float paperStrengthMul() { return Lazy.C.paperStrengthMul; }
    public static boolean isBorder() { return isEnabled() && Lazy.C.border; }
    public static boolean isNavyOcean() { return isEnabled() && Lazy.C.navyOcean; }
    public static boolean isCityLights() { return isEnabled() && Lazy.C.cityLights; }
    public static float lightSizeMul() { return Lazy.C.lightSizeMul; }
    public static float lightHaloAlphaMul() { return Lazy.C.lightHaloAlphaMul; }

    private static float smooth(float x) {
        if (!(x > 0f)) return 0f;
        return x >= 1f ? 1f : x * x * (3f - 2f * x);
    }

    public static float politicalAlpha(float zoom) {
        if (!isPolitical()) return 1f;
        float t = smooth((float) (Math.log(zoom / 0.6f) / Math.log(3.0)));
        return Lazy.C.politicalAlphaFar + (Lazy.C.politicalAlphaNear - Lazy.C.politicalAlphaFar) * t;
    }

    public static float reliefAlpha(float origAlpha) {
        return reliefAlpha(origAlpha, 0.55f);
    }

    public static float reliefAlpha(float origAlpha, float zoom) {
        if (!isEnabled() || !Lazy.C.relief) return origAlpha;
        // Relief is drawn over the borders. Tilt supplies only part of the range.
        float tilt = smooth((origAlpha - 0.55f) / 0.45f);
        float near = smooth((zoom - 0.55f) / 1.45f);
        Config c = Lazy.C;
        return c.reliefMinAlpha + (c.reliefMaxAlpha - c.reliefMinAlpha) * (0.68f * near + 0.32f * tilt);
    }

    private static float density(float t) {
        Config c = Lazy.C;
        return c.lightDensityFar + (c.lightDensityMid - c.lightDensityFar) * smooth(2f * t)
                + (c.lightDensityNear - c.lightDensityMid) * smooth(2f * t - 1f);
    }

    // Light397 calls this once before its city loop, on the render thread.
    private static float cityDensity;
    private static float satellites;
    private static int satelliteCap;

    public static void beginLights(float zoom) {
        if (!isCityLights()) return;
        float t = (zoom - 0.35f) / 1.70f;
        cityDensity = density(t);
        satellites = 1f + 7f * smooth(t);
        satelliteCap = (int) Math.ceil(satellites);
    }

    private static float fade(int seed, float importance, float density) {
        int h = seed + 0x9e3779b9;
        h = (h ^ (h >>> 16)) * 0x7feb352d;
        h = (h ^ (h >>> 15)) * 0x846ca68b;
        h ^= h >>> 16;
        float rank = (h >>> 8) / 16777216f;
        // Fixed ordering across pans and world copies. Reserve the fade width
        // at the two ends so density zero hides every city and one retains all.
        float start = 0.92f * rank * (1f - 0.93f * importance);
        return smooth((density - start) / 0.08f);
    }

    // The legacy public helper accepts normalized zoom and size on a 0..10 scale.
    public static float cityLightFade(int provId, int citySize, float zoom) {
        return isCityLights() ? fade(provId, smooth(citySize / 10f), density(zoom)) : 1f;
    }

    public static float cityDrawFade(float diameter, int seed, float citySize) {
        if (!isCityLights()) return 1f;
        if (!(diameter > 0f && diameter <= Float.MAX_VALUE)) return 0f;
        // p6 is Light397.cSize[seed] (0.82, 1.0, 1.25, 1.55, 1.85).
        return fade(seed, smooth((citySize - 0.82f) / 1.03f), cityDensity);
    }

    public static int satelliteCount(int count) {
        return isCityLights() ? Math.min(count, satelliteCap) : count;
    }

    public static float satelliteAlpha(float alpha, int index) {
        // Fade the final dot across each integer transition before culling it.
        return isCityLights() ? alpha * smooth(satellites - index) : alpha;
    }

    public static float cityDiameter(float diameter) {
        return isCityLights() ? diameter * lightSizeMul() : diameter;
    }

    public static float cityHalo(float alpha) {
        return isCityLights() ? alpha * lightHaloAlphaMul() : alpha;
    }

    // Preserve the game's varyings, texture sampling and existing alpha.
    private static final class Shader {
        // Exact Map394 vertex source for the one-time compile/link check.
        private static final String VERTEX =
                "attribute vec4 a_position;\nattribute vec2 a_texCoord0;\nuniform mat4 u_projTrans;\n"
                + "#ifdef GL_ES\n#define P mediump\n#else\n#define P\n#endif\n"
                + "varying P vec2 uv;\nvoid main(){uv=a_texCoord0;gl_Position=u_projTrans*a_position;}\n";
        private static final IntBuffer STATUS = ByteBuffer.allocateDirect(4)
                .order(ByteOrder.nativeOrder()).asIntBuffer();
        private String source;
        private String result;
        private String vertexPrefix;
        private String fragmentPrefix;

        private static boolean compile(GL20 gl, int shader, String prefix, String code) {
            gl.glShaderSource(shader, prefix.isEmpty() ? code : prefix + code);
            gl.glCompileShader(shader);
            STATUS.clear();
            STATUS.put(0, 0);
            gl.glGetShaderiv(shader, GL20.GL_COMPILE_STATUS, STATUS);
            return STATUS.get(0) != 0;
        }

        private static boolean link(GL20 gl, int vertex, int pixel) {
            int program = gl.glCreateProgram();
            if (program <= 0) return false;
            try {
                gl.glAttachShader(program, vertex);
                gl.glAttachShader(program, pixel);
                gl.glLinkProgram(program);
                STATUS.clear();
                STATUS.put(0, 0);
                gl.glGetProgramiv(program, GL20.GL_LINK_STATUS, STATUS);
                return STATUS.get(0) != 0;
            } finally {
                gl.glDeleteProgram(program);
            }
        }

        // Compile and link without binding the probe. SpriteBatch may have
        // queued draws. Each handle stays owned here even if compilation fails.
        private static boolean compiles(GL20 gl, String fragment, String vp, String fp) {
            int vertex = gl.glCreateShader(GL20.GL_VERTEX_SHADER);
            if (vertex <= 0) return false;
            try {
                if (!compile(gl, vertex, vp, VERTEX)) return false;
                int pixel = gl.glCreateShader(GL20.GL_FRAGMENT_SHADER);
                if (pixel <= 0) return false;
                try {
                    return compile(gl, pixel, fp, fragment) && link(gl, vertex, pixel);
                } finally {
                    gl.glDeleteShader(pixel);
                }
            } finally {
                gl.glDeleteShader(vertex);
            }
        }

        synchronized String apply(String original) {
            if (original == null) return null;
            GL20 gl = Gdx.gl;
            if (gl == null || Gdx.gl20 == null) return original;
            // ShaderProgram adds these prefixes itself on the actual draw.
            String vp = ShaderProgram.prependVertexCode;
            String fp = ShaderProgram.prependFragmentCode;
            if (vp == null) vp = "";
            if (fp == null) fp = "";
            if (original.equals(source) && vp.equals(vertexPrefix) && fp.equals(fragmentPrefix)) return result;
            String colors = "vec3 water=mix(vec3(0.066,0.153,0.202),vec3(0.118,0.276,0.30),shelf);\n"
                    + " water=mix(water,vec3(0.044,0.125,0.181),0.72*shore.b);";
            String highlight = "water+=glintCol*glint*exposure;";
            if (!original.contains(colors) || !original.contains(highlight)) return original;
            // shore.b grades deep water, shore.g already supplies the shelf.
            // The existing day/night normal lighting applies to all four tones.
            String next = original.replace(colors,
                    "vec3 water=mix(vec3(22.,49.,68.),vec3(11.,29.,48.),shore.b);\n"
                    + " water=mix(water,vec3(46.,83.,99.),shelf);\n"
                    + " float shoal=smoothstep(0.60,1.0,shelf);\n"
                    + " water=mix(water,vec3(90.,131.,129.),shoal*(0.62+0.38*u_detail))/255.;")
                    .replace(highlight, "water+=glintCol*glint*exposure*"
                            + Lazy.C.oceanGlintMul + "*(0.6+0.4*u_detail)*(1.0-0.3*shoal);");
            try {
                if (!compiles(gl, next, vp, fp)) return original;
            } catch (RuntimeException ignored) {
                return original;
            }
            source = original;
            vertexPrefix = vp;
            fragmentPrefix = fp;
            result = next;
            return next;
        }
    }

    private static final Shader OCEAN = new Shader();

    private static String politicalSource;
    private static String politicalResult;

    public static synchronized String politicalFragmentShader(String original) {
        if (original == null || !isPolitical()) return original;
        if (original.equals(politicalSource)) return politicalResult;
        // Keep Map382's declarations and both samples verbatim.
        String output = "gl_FragColor = vec4(mix(fill.rgb, grain.rgb, grain.a * u_strength), fill.a);";
        if (!original.contains(output)) return original;
        Config c = Lazy.C;
        // Map382.makePaper stores a constant RGB and varies alpha from 0 to
        // 0.16. Keep u_paper and u_mapOrigin active even at zero strength:
        // u_strength is always 0.55..1, so min(0, u_strength) is exactly zero.
        String paperWeight = c.paperStrengthMul == 0f
                ? "min(0.0, u_strength)" : "u_strength * " + c.paperStrengthMul;
        politicalResult = original.replace(output,
                "float nearFactor = clamp((1.0 - u_strength) / 0.45, 0.0, 1.0);\n"
                + "  float y = dot(fill.rgb, vec3(0.299, 0.587, 0.114));\n"
                + "  vec3 base = mix(vec3(y), fill.rgb, " + c.saturation + " * (1.0 - 0.10 * nearFactor));\n"
                + "  base = base * vec3(0.92, 0.91, 0.89) + vec3(0.042, 0.040, 0.037);\n"
                + "  float paper = (0.08 - grain.a) * " + paperWeight + ";\n"
                + "  float politicalAlpha = mix(" + c.politicalAlphaFar + ", "
                + c.politicalAlphaNear + ", nearFactor);\n"
                + "  gl_FragColor = vec4(clamp(base + paper, 0.0, 1.0), fill.a * politicalAlpha);");
        politicalSource = original;
        return politicalResult;
    }

    public static float outerWidth(float original) { return outerWidth(original, 0.65f); }
    public static float innerWidth(float original) { return innerWidth(original, 0.65f); }
    public static float innerAlpha(float original) { return isBorder() ? 0.82f : original; }

    // Map382 divides these screen widths by zoom before drawing the segments.
    public static float outerWidth(float original, float zoom) {
        return isBorder() ? 4.8f + smooth((zoom - 0.65f) / 1.7f) : original;
    }

    public static float innerWidth(float original, float zoom) {
        return isBorder() ? 2.6f + smooth((zoom - 0.65f) / 1.7f) : original;
    }

    public static float glowScale(float scale) {
        if (!isBorder()) return scale;
        // Map382 supplies 1 - 0.35 * step(1.2, 2.6, zoom).
        float fade = 1f - (1f - scale) * (0.17f / 0.35f);
        return Math.min(1f / 0.82f, Math.max(0f, fade * Lazy.C.borderAlphaMul));
    }

    public static void outerColor(SpriteBatch batch, float r, float g, float b, float alpha) {
        if (isBorder()) batch.setColor(0.055f, 0.077f, 0.084f, alpha * (0.72f / 0.30f));
        else batch.setColor(r, g, b, alpha);
    }

    public static void innerColor(SpriteBatch batch, float r, float g, float b, float alpha) {
        if (!isBorder()) {
            batch.setColor(r, g, b, alpha);
            return;
        }
        // Keep very dark flags distinct from the outline and tame bright ones.
        float gray = 0.12f + 0.18f * (0.299f * r + 0.587f * g + 0.114f * b);
        batch.setColor(0.67f * r + gray + 0.01f, 0.67f * g + gray, 0.67f * b + gray - 0.01f, alpha);
    }

    public static float provinceAlpha(float alpha) {
        return isBorder() ? Math.min(1f, Math.max(0f, alpha * Lazy.C.provBorderAlphaMul)) : alpha;
    }

    public static String oceanFragmentShader(String original) {
        return isNavyOcean() ? OCEAN.apply(original) : original;
    }
}
