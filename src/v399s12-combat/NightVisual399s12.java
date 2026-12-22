package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;

public final class NightVisual399s12 {
    private NightVisual399s12() {}

    private static float bounded(float v, float max, float fallback) {
        return !Float.isNaN(v) && !Float.isInfinite(v)
                ? Math.max(0f, Math.min(max, v)) : fallback;
    }

    public static float shadowAlpha() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled
                ? bounded(CombatNightConfig399s12.shadowAlpha, 0.50f, 0.27f) : 0f;
    }

    public static float moonR() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled
                ? bounded(CombatNightConfig399s12.moonR, 0.15f, 0.025f) : 0.014f;
    }

    public static float moonG() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled
                ? bounded(CombatNightConfig399s12.moonG, 0.15f, 0.036f) : 0.028f;
    }

    public static float moonB() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled
                ? bounded(CombatNightConfig399s12.moonB, 0.15f, 0.095f) : 0.068f;
    }

    public static float vignetteAlpha() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled
                ? bounded(CombatNightConfig399s12.vignetteAlpha, 0.25f, 0.04f) : 0f;
    }

    public static void applyNightUniform(ShaderProgram shader) {
        if (shader == null) return;
        CombatNightConfig399s12.ensureLoaded();
        shader.setUniformf("u_nightStyle", moonR(), moonG(), moonB(), shadowAlpha());
    }
}
