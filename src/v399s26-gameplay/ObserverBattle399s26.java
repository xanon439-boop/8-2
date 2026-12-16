package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/** Observer-only layer over the existing battle records, including restored battles. */
final class ObserverBattle399s26 {
    private ObserverBattle399s26() {}

    private static final Color saved = new Color();
    private static Object[] keys = new Object[64];
    private static int keyCount;
    private static DivisionMap$CombatBubble[] hits = new DivisionMap$CombatBubble[64];
    private static int[] bounds = new int[64 * 4];
    private static int count;
    private static DivisionMap$CombatBubble drawing;
    private static float scale;
    private static int posX, posY;

    private static boolean visible() {
        MenuManager m = CFG.menuManager;
        return CFG.SPECTATOR_MODE && CFG.game != null && DivisionMap.combatSession == CFG.game
                && CFG.map != null && m != null && m.getInGameView() && m.getVisible_InGame()
                && !m.getVisible_InGame_FlagAction() && !m.getVisible_InGame_FlagAction_Console()
                && !m.getInGameView_Options() && !m.getInGameView_EndOfGame()
                && !CFG.brushTool && FieldTouch.editor == null && FieldTouch.sea == null
                && !ResourceMap.active() && !OccMap340.active()
                && !SeaMap.controlsMap() && !SeaAreas.targeting;
    }

    private static boolean recent(DivisionMap$CombatBubble battle) {
        long age = (long) Game_Calendar.TURN_ID - battle.turn;
        return age >= 0 && age <= 1 && FrontlineRules.province(battle.province) != null;
    }

    // Cache keys only, never the contents of a province's battle between frames.
    // HashMap iteration allocates an iterator on Android. Refresh the key array
    // when membership changes, including replacements with unchanged size.
    private static void prepare(Map<?, ?> battles) {
        int n = battles.size();
        if (n > keys.length) {
            int capacity = Math.max(n, keys.length * 2);
            keys = new Object[capacity];
            hits = new DivisionMap$CombatBubble[capacity];
            bounds = new int[capacity * 4];
        }
        if (n == keyCount) {
            int i = 0;
            while (i < n && battles.containsKey(keys[i])) i++;
            if (i == n) return;
        }
        battles.keySet().toArray(keys);
        keyCount = n;
    }

    static void draw(SpriteBatch sb) {
        Arrays.fill(hits, 0, count, null);
        count = 0;
        if (!CFG.SPECTATOR_MODE || sb == null || !sb.isDrawing()) return;
        try {
            if (!visible() || DivisionMap.COMBATS.isEmpty()) return;
            scale = CFG.map.getMapScale().getCurrentScale();
            if (!(scale >= 0.30f) || Float.isInfinite(scale)) return;
            Map_Coordinates map = CFG.map.getMapCoordinates();
            posX = map.getPosX();
            posY = map.getPosY();
            prepare(DivisionMap.COMBATS);
            saved.set(sb.getColor());
            try {
                for (int i = 0; i < keyCount; i++) {
                    Object value = DivisionMap.COMBATS.get(keys[i]);
                    if (!(value instanceof DivisionMap$CombatBubble)) continue;
                    DivisionMap$CombatBubble battle = (DivisionMap$CombatBubble) value;
                    if (!recent(battle)) continue;
                    drawing = battle;
                    // No country perspective. Keep the native attacker's share,
                    // offset towards the origin and the separate report badge.
                    BattleArt397q.bubble(sb, scale, battle, -1);
                    drawing = null;
                }
            } finally {
                drawing = null;
                sb.setColor(saved);
            }
        } catch (RuntimeException unavailable) {
            // The world or map may be changing. Never leave a partially drawn hit list.
            Arrays.fill(hits, 0, count, null);
            count = 0;
        }
    }

    // Native art registers its final rectangle only after drawing. Divert that
    // registration while drawing spectator markers, leaving player boxes alone.
    static boolean capture(int x, int y, int w, int h) {
        if (drawing == null) return false;
        int i = count * 4;
        bounds[i] = x;
        bounds[i + 1] = y;
        bounds[i + 2] = x + w;
        bounds[i + 3] = y + h;
        hits[count++] = drawing;
        return true;
    }

    // Map_TouchManager has already rejected drags and pinch gestures and
    // reversed the tilt. These unscaled screen coordinates match the badges.
    static boolean tap(int x, int y) {
        if (!CFG.SPECTATOR_MODE || count == 0) return false;
        try {
            if (!visible() || !CFG.menuManager.uiCanTopTouch()
                    || ModalGuard399s9.isAnyOpen(CFG.menuManager)
                    || CFG.map.getMapScale().getCurrentScale() != scale) return false;
            Map_Coordinates map = CFG.map.getMapCoordinates();
            if (map.getPosX() != posX || map.getPosY() != posY) return false;
            for (int i = count - 1; i >= 0; i--) {
                int j = i * 4;
                if (x < bounds[j] || y < bounds[j + 1]
                        || x >= bounds[j + 2] || y >= bounds[j + 3]) continue;
                DivisionMap$CombatBubble battle = hits[i];
                if (DivisionMap.COMBATS.get(battle.province) != battle || !recent(battle)) continue;
                // Wrapped notices and the native close button only. No pick
                // callback, order controls, roster lookup or player selection.
                OrderMenu.show(detail(battle), Collections.emptyList(), null, null);
                return true;
            }
        } catch (RuntimeException unavailable) {
            return false;
        }
        return false;
    }

    private static String nation(int id) {
        if (id > 0 && id < CFG.game.getCivsSize()) {
            Civilization c = CFG.game.getCiv(id);
            if (c != null && c.civGameData != null) {
                String name = c.getCivName();
                if (name != null && !name.isEmpty()) return name;
            }
        }
        return id > 0 ? "国家 " + id : "未记录";
    }

    // Historical participants come from this battle, independent of today's alliances.
    private static void side(StringBuilder out, DivisionMap$CombatBubble battle, boolean defense) {
        int lead = defense ? battle.defender : battle.attacker;
        out.append(defense ? "\n防守方  " : "\n进攻方  ").append(nation(lead));
        Set<?> defenders = battle.defenders397o;
        Set<?> members = defense ? defenders : battle.participants242;
        if (members == null || defenders == null) return;
        for (Object member : members) {
            if (!(member instanceof Integer)) continue;
            int id = (Integer) member;
            if (id <= 0 || id == battle.attacker || id == battle.defender) continue;
            if (defense || !defenders.contains(member)) out.append('、').append(nation(id));
        }
    }

    static String detail(DivisionMap$CombatBubble battle) {
        boolean active = battle.days397k > 0 && battle.ongoing397k != null
                && !battle.ongoing397k.isEmpty();
        StringBuilder text = new StringBuilder(active ? "陆战进行中" : "陆战战报");
        Province province = FrontlineRules.province(battle.province);
        String name = province == null ? null : province.getName();
        text.append("\n").append(name == null || name.isEmpty() ? "省份 " + battle.province : name)
                .append(" · 第 ").append(battle.turn).append(" 回合");
        if (active) text.append(" · 已交战 ").append(battle.days397k).append(" 天");
        side(text, battle, false);
        side(text, battle, true);
        text.append("\n攻方战力占比  ").append(Math.round(battle.attackerPct)).append('%');
        Integer key = battle.province;
        if (CampaignOps.reportGame == CFG.game
                && Integer.valueOf(battle.turn).equals(CampaignOps.reportTurns.get(key))) {
            Object report = CampaignOps.reports.get(key);
            if (report instanceof String && !((String) report).isEmpty()) text.append('\n').append(report);
        }
        return text.toString();
    }
}
