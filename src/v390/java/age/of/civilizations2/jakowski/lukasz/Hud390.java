package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** 地图绘制完毕后，资源栏、部门栏和警报栏使用标准界面混色。 */
final class Hud390 {
    private Hud390() {}

    static final Color PANEL = new Color(0.118f, 0.145f, 0.137f, 1.0f);

    static void begin(SpriteBatch batch) {
        batch.enableBlending();
        batch.setBlendFunction(770, 771);
        batch.setColor(1f, 1f, 1f, 1f);
    }

    static boolean fleetControls() {
        return ArmyDesk.panel == null && !FieldTouch.fleets.isEmpty() && FieldTouch.context();
    }
}
