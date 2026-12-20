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
    private static final int STRIDE = 7;
    private static final float[] moves = new float[4096 * STRIDE];
    private static int used;
    private static Object moveSession;
    private static long moveFrame;
    private static boolean spectator;
    static DivisionMap$CombatBubble observed;

    private static long frameId() {
        return Gdx.graphics != null ? Gdx.graphics.getFrameId() : 0;
    }

    private static void clearBubbles() {
        Arrays.fill(pending, 0, count, null);
        count = 0;
    }

    // Visibility, fog and spectator filters run before this hook. Reusing the
    // active draw call preserves its number, direction, color and detail pane.
    static boolean defer(float zoom, DivisionMap$CombatBubble battle, int country) {
        if (replay) return false;
        long now = frameId();
        if (count > 0 && (frame != now || perspective != country || scale != zoom)) clearBubbles();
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

    private static void clear() {
        clearBubbles();
        used = 0;
        moveSession = null;
    }

    static void deferMove(float x0, float y0, float x1, float y1, float worldWidth,
                          float startHour, float durationHours, int country) {
        if (replay || CFG.game == null || !(durationHours > 0f)) return;
        long now = frameId();
        if (moveFrame != now || moveSession != CFG.game || spectator != CFG.SPECTATOR_MODE)
            used = 0;
        if (used == moves.length) return;
        moveFrame = now;
        moveSession = CFG.game;
        spectator = CFG.SPECTATOR_MODE;
        moves[used++] = x0;
        moves[used++] = y0;
        moves[used++] = x1;
        moves[used++] = y1;
        moves[used++] = worldWidth;
        moves[used++] = startHour;
        moves[used++] = durationHours;
    }

    private static void path(SpriteBatch sb, Image pixel, float x, float y, float dx, float dy) {
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length <= 0f) return;
        sb.draw(pixel.getTexture(), x, -y - 1f, 0f, 1f, length, 2f, 1f, 1f,
                (float) Math.toDegrees(Math.atan2(-dy, dx)), 0, 0, 1, 1, false, false);
    }

    private static void drawMoves(SpriteBatch sb) {
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        if (pixel == null) return;
        float hour = Clock399s43.turnProgress() * 72f;
        for (int i = 0; i < used; i += STRIDE) {
            float t = (hour - moves[i + 5]) / moves[i + 6];
            if (t < 0f) continue;
            float x = moves[i], y = moves[i + 1], end = moves[i + 2], w = moves[i + 4];
            float mx = MoveInterp399s43.lerpX(x, end, w, t);
            float my = MoveInterp399s43.lerpY(y, moves[i + 3], t);
            float dx = end - x, dy = moves[i + 3] - y;
            if (w > 0f) {
                dx %= w;
                if (dx > w * .5f) dx -= w;
                else if (dx < -w * .5f) dx += w;
            }
            sb.setColor(.95f, .82f, .45f, .65f);
            path(sb, pixel, x, y, dx, dy);
            if (w > 0f && Math.abs(end - x) > w * .5f)
                path(sb, pixel, end - dx, y, dx, dy);
            sb.setColor(.13f, .15f, .12f, 1f);
            sb.draw(pixel.getTexture(), mx - 4f, -my - 4f, 8f, 8f);
            sb.setColor(1f, .88f, .46f, 1f);
            sb.draw(pixel.getTexture(), mx - 2f, -my - 2f, 4f, 4f);
        }
    }

    static void draw(SpriteBatch sb) {
        if ((count == 0 && used == 0) || replay) return;
        if (CFG.game == null || sb == null || !sb.isDrawing()) {
            clear();
            return;
        }
        int previous = CampaignOps.bubbleId;
        saved.set(sb.getColor());
        replay = true;
        try {
            long now = frameId();
            if (used > 0 && moveFrame == now && moveSession == CFG.game && spectator == CFG.SPECTATOR_MODE) {
                drawMoves(sb);
                sb.setColor(saved);
            }
            if (count == 0 || frame != now || CFG.game != DivisionMap.combatSession
                    || CFG.SPECTATOR_MODE != (perspective < 0)) return;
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
