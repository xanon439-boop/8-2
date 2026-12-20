package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.HudLayout399s43.*;

/** Positive targets belong to the clock, negative targets to the map strip. */
public final class HudRoot399s43 {
    private HudRoot399s43() {}
    private static final String[] MODES = {"地图", "外交", "占领"};
    private static int pressed;

    public static boolean suppressLegacyTurnButton() {
        return Clock399s43.available();
    }

    public static void draw(SpriteBatch oSB) {
        if (pressed != 0) cancelMultiTouch();
        if (oSB == null || !suppressLegacyTurnButton()) return;
        update(MODES.length, 0);
        HudClock399s43.draw(oSB);
        if (modeSize <= 0) return;
        for (int i = 0; i < MODES.length; i++) {
            int y = modeY(i);
            HudSkin399s43.draw(oSB, HudSkin399s43.PANEL_MODES, modesX, y, modeSize, modeSize);
            HudClock399s43.label(oSB, MODES[i], modesX, y, modeSize, modeSize);
        }
    }

    private static int target(int x, int y) {
        if (!suppressLegacyTurnButton() || CFG.menuManager.getVisible_InGame_MapModes()
                || CFG.menuManager.getDialogMenu().getVisible()
                || CFG.menuManager.getKeyboard().getVisible()) return 0;
        update(MODES.length, 0);
        if (x >= modesX && x < modesX + modesW && y >= modesY && y < modesY + modesH)
            return -1 - (modesY + modesH - 1 - y) / modeSize;
        return HudClock399s43.hit(x, y);
    }

    private static boolean cancelMultiTouch() {
        if (com.badlogic.gdx.Gdx.input == null || !com.badlogic.gdx.Gdx.input.isTouched(1)) return false;
        pressed = 0;
        return true;
    }

    public static boolean touchDown(int x, int y) {
        if (cancelMultiTouch()) return false;
        pressed = target(x, y);
        return pressed != 0;
    }

    public static boolean touchUp(int x, int y) {
        if (cancelMultiTouch()) return false;
        int id = pressed;
        pressed = 0;
        if (id == 0) return false;
        if (target(x, y) != id) return true;
        switch (id) {
            case -1: CFG.menuManager.setVisible_InGame_MapModes(true); break;
            case -2: Stance354.toggle(); break;
            case -3: OccMap340.toggle(); break;
            default: HudClock399s43.activate(id);
        }
        return true;
    }

    public static void reset() {
        pressed = 0;
        HudClock399s43.reset();
    }
}
