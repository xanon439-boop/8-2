package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;

/** Paint live markers once in screen space, after the mesh and upright armies. */
final class BattleLayer399s33 {
    private BattleLayer399s33() {}
    private static final Color saved = new Color();
    private static DivisionMap$CombatBubble[] pending = new DivisionMap$CombatBubble[32];
    private static int count, perspective;
    private static float scale;
    private static long frame;
    private static boolean replay;
    static DivisionMap$CombatBubble observed;

    private static long frameId() {
        return Gdx.graphics != null ? Gdx.graphics.getFrameId() : 0;
    }

    private static void clear() {
        Arrays.fill(pending, 0, count, null);
        count = 0;
    }

    // Visibility, fog and spectator filters run before this hook. Reusing the
    // active draw call preserves its number, direction, color and detail pane.
    static boolean defer(float zoom, DivisionMap$CombatBubble battle, int country) {
        if (replay) return false;
        long now = frameId();
        if (count > 0 && (frame != now || perspective != country || scale != zoom)) clear();
        frame = now;
        perspective = country;
        scale = zoom;
        if (count == pending.length) pending = Arrays.copyOf(pending, count * 2);
        pending[count++] = battle;
        return true;
    }

    static long center(int x, int y) {
        // SeaMap coordinates already include the map zoom. Only the anchor
        // follows terrain. Neither the badge rectangle nor text is projected.
        return TerrainMesh384.counterAnchor(x, y, 1.0f);
    }

    static void draw(SpriteBatch sb) {
        if (count == 0 || replay) return;
        if (frameId() != frame || CFG.game == null || CFG.game != DivisionMap.combatSession
                || CFG.SPECTATOR_MODE != (perspective < 0) || sb == null || !sb.isDrawing()) {
            clear();
            return;
        }
        int previous = CampaignOps.bubbleId;
        saved.set(sb.getColor());
        replay = true;
        try {
            for (int i = 0; i < count; ++i) {
                DivisionMap$CombatBubble b = pending[i];
                if (DivisionMap.COMBATS.get(b.province) != b) continue;
                CampaignOps.bubbleId = b.province;
                observed = CFG.SPECTATOR_MODE ? b : null;
                BattleArt397q.bubble(sb, scale, b, perspective);
            }
        } finally {
            CampaignOps.bubbleId = previous;
            observed = null;
            replay = false;
            clear();
            sb.setColor(saved);
        }
    }
}
