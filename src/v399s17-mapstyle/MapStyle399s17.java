package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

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
        final float paperStrengthMul;
        final boolean border;
        final float borderAlphaMul;
        final float provBorderAlphaMul;
        final boolean navyOcean;
        final boolean cityLights;
        final float lightDensityFar;
        final float lightDensityMid;
        final float lightDensityNear;
        final float lightSizeMul;
        final float lightHaloAlphaMul;

        Config(JsonValue root, boolean missing) {
            enabled = root == null ? missing : root.getBoolean("enabled");
            political = root == null ? true : root.getBoolean("political");
            saturation = root == null ? 0.62f : root.getFloat("saturation");
            politicalAlphaFar = root == null ? 0.84f : root.getFloat("political_alpha_far", 0.84f);
            politicalAlphaNear = root == null ? 0.64f : root.getFloat("political_alpha_near", 0.64f);
            relief = root == null || root.getBoolean("relief", true);
            reliefMinAlpha = root == null ? 0.78f : root.getFloat("relief_min_alpha", 0.78f);
            paperStrengthMul = root == null ? 0.55f : root.getFloat("paper_strength_mul");
            border = root == null ? true : root.getBoolean("border");
            borderAlphaMul = root == null ? 1f : root.getFloat("border_alpha_mul");
            provBorderAlphaMul = root == null ? 0.65f : root.getFloat("prov_border_alpha_mul");
            navyOcean = root == null ? true : root.getBoolean("navy_ocean");
            cityLights = root == null ? true : root.getBoolean("city_lights");
            lightDensityFar = root == null ? 0.2f : root.getFloat("light_density_far");
            lightDensityMid = root == null ? 0.42f : root.getFloat("light_density_mid");
            lightDensityNear = root == null ? 0.68f : root.getFloat("light_density_near");
            lightSizeMul = root == null ? 0.48f : root.getFloat("light_size_mul");
            lightHaloAlphaMul = root == null ? 0.35f : root.getFloat("light_halo_alpha_mul");
            if (!(saturation >= 0 && saturation <= 1
                    && politicalAlphaNear >= 0 && politicalAlphaNear <= politicalAlphaFar
                    && politicalAlphaFar <= 1 && reliefMinAlpha >= 0 && reliefMinAlpha <= 1
                    && lightDensityFar >= 0
                    && lightDensityFar <= lightDensityMid && lightDensityMid <= lightDensityNear
                    && lightDensityNear <= 1 && Math.abs(paperStrengthMul) <= Float.MAX_VALUE)) throw new IllegalArgumentException();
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
        if (!isEnabled() || !Lazy.C.relief) return origAlpha;
        float t = Math.max(0f, Math.min(1f, (origAlpha - 0.55f) / 0.45f));
        return Lazy.C.reliefMinAlpha + (1f - Lazy.C.reliefMinAlpha) * t;
    }

    // Normalized zoom: far 0, mid 0.5, near 1.
    public static float cityLightFade(int provId, int citySize, float zoom) {
        if (!isCityLights()) return 1f;
        Config c = Lazy.C;
        int h = provId + 0x9e3779b9;
        h = (h ^ (h >>> 16)) * 0x7feb352d;
        h = (h ^ (h >>> 15)) * 0x846ca68b;
        h ^= h >>> 16;
        float rank = (h >>> 8) / 16777216f;
        rank *= 1f - 0.9f * smooth(citySize / 10f);
        float density = c.lightDensityFar
                + (c.lightDensityMid - c.lightDensityFar) * smooth(2f * zoom)
                + (c.lightDensityNear - c.lightDensityMid) * smooth(2f * zoom - 1f);
        return smooth((density - rank) / 0.08f + 0.5f);
    }

    public static float cityDrawFade(float diameter, int seed, float zoom) {
        if (!isCityLights()) return 1f;
        // draw exposes no city tier. Estimate it from unscaled sprite diameter.
        int size = zoom > 0f ? (int) (diameter / zoom) : 0;
        return cityLightFade(seed, size, (zoom - 1.05f) / 0.65f);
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
        private String source;
        private String result;

        synchronized String apply(String original) {
            if (original == null) return null;
            if (original.equals(source)) return result;
            String colors = "vec3 water=mix(vec3(0.066,0.153,0.202),vec3(0.118,0.276,0.30),shelf);\n"
                    + " water=mix(water,vec3(0.044,0.125,0.181),0.72*shore.b);";
            String highlight = "water+=glintCol*glint*exposure;";
            if (!original.contains(colors) || !original.contains(highlight)) return original;
            String next = original.replace(colors,
                    "vec3 water=mix(vec3(25.,57.,77.),vec3(48.,85.,104.),smoothstep(0.,0.7,shelf));\n"
                    + " water=mix(water,vec3(82.,119.,128.),smoothstep(0.7,1.,shelf));\n"
                    + " water=mix(water,vec3(16.,38.,56.),shore.b)/255.;")
                    .replace(highlight, "water+=0.6*glintCol*glint*exposure;");
            try {
                ShaderProgram probe = new ShaderProgram(VERTEX, next);
                try {
                    if (!probe.isCompiled()) return original;
                } finally {
                    probe.dispose();
                }
            } catch (RuntimeException ignored) {
                return original;
            }
            source = original;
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
        politicalResult = original.replace(output,
                "float y = dot(fill.rgb, vec3(0.299, 0.587, 0.114));\n"
                + "  vec3 base = mix(vec3(y), fill.rgb, " + Float.toString(c.saturation) + ");\n"
                + "  base = clamp(base * vec3(1.025, 1.0, 0.955), 0.0, 1.0);\n"
                + "  float paper = grain.a * u_strength * " + Float.toString(c.paperStrengthMul) + ";\n"
                + "  float nearFactor = clamp((1.0 - u_strength) / 0.45, 0.0, 1.0);\n"
                + "  float politicalAlpha = mix(" + c.politicalAlphaFar + ", "
                + c.politicalAlphaNear + ", nearFactor);\n"
                + "  gl_FragColor = vec4(mix(base, grain.rgb, paper), fill.a * politicalAlpha);");
        politicalSource = original;
        return politicalResult;
    }

    public static float outerWidth(float original) { return isBorder() ? 6f : original; }
    public static float innerWidth(float original) { return isBorder() ? 4f : original; }
    public static float innerAlpha(float original) { return isBorder() ? 0.84f : original; }

    public static float glowScale(float scale) {
        if (!isBorder()) return scale;
        // Map382 supplies 1 - 0.35 * step(1.2, 2.6, zoom).
        float fade = 1f - (1f - scale) * (0.22f / 0.35f);
        return Math.min(1f / 0.84f, Math.max(0f, fade * Lazy.C.borderAlphaMul));
    }

    public static void outerColor(SpriteBatch batch, float r, float g, float b, float alpha) {
        if (isBorder()) batch.setColor(0.1f, 0.1f, 0.1f, alpha * (0.76f / 0.30f));
        else batch.setColor(r, g, b, alpha);
    }

    public static float provinceAlpha(float alpha) {
        return isBorder() ? Math.min(1f, Math.max(0f, alpha * Lazy.C.provBorderAlphaMul)) : alpha;
    }

    public static String oceanFragmentShader(String original) {
        return isNavyOcean() ? OCEAN.apply(original) : original;
    }
}
