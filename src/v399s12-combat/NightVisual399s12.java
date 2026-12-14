package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;

public final class NightVisual399s12 {
    private NightVisual399s12() {}

    public static float shadowAlpha() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled ? CombatNightConfig399s12.shadowAlpha : 0.46f;
    }

    public static float moonR() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled ? CombatNightConfig399s12.moonR : 0.014f;
    }

    public static float moonG() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled ? CombatNightConfig399s12.moonG : 0.028f;
    }

    public static float moonB() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled ? CombatNightConfig399s12.moonB : 0.068f;
    }

    public static float vignetteAlpha() {
        CombatNightConfig399s12.ensureLoaded();
        return CombatNightConfig399s12.nightEnabled ? CombatNightConfig399s12.vignetteAlpha : 0.20f;
    }

    public static void applyNightUniform(ShaderProgram shader) {
        if (shader == null) return;
        CombatNightConfig399s12.ensureLoaded();
        shader.setUniformf("u_nightStyle", moonR(), moonG(), moonB(), shadowAlpha());
    }
}