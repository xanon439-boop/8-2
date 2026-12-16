package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;
import java.util.function.Supplier;

/** Two read-only faces in the existing battle panel. Compute once per open. */
final class BattleCard399s29 implements CombatPanel397q$Paint, Supplier<String> {
    private static final Color TILE_COLOR = new Color();
    private static final Color FACE_COLOR = new Color();
    private static final Color ATTACK = new Color(.98f, .69f, .48f, 1f);
    private static final Color DEFEND = new Color(.56f, .83f, .97f, 1f);
    private static final Color ORGANIZATION = new Color(.48f, .80f, .41f, 1f);
    private final String fire, protection, detail;
    private final int org, strength;
    private final boolean defending;

    BattleCard399s29(BattleFigures399s29 data, boolean defending) {
        this.defending = defending;
        fire = "攻击 " + data.fire;
        protection = (defending ? "防御 " : "突破 ") + data.protection;
        org = data.org;
        strength = data.strength;
        detail = data.detail;
    }

    static void add(CombatPanel397q panel, List<DivisionCombat$Force> attack,
                    List<DivisionCombat$Force> defense, int width) {
        int cell = panel.battle.cell;
        int half = panel.width / 2;
        int height = panel.unit * 3 / 2 + 4;
        BattleFigures399s29 a = BattleFigures399s29.make(attack, defense, cell, width, false);
        BattleFigures399s29 d = BattleFigures399s29.make(attack, defense, cell, width, true);
        panel.tile(0, half, height, new BattleCard399s29(a, false), null);
        panel.tile(half, panel.width - half, height, new BattleCard399s29(d, true), null);
        panel.y += height;
    }

    static Supplier<String> supplier(SliderMenu menu, MenuElement element) {
        if (menu != null && menu == CombatPanel397q.active && element instanceof CombatPanel397q$Tile) {
            CombatPanel397q$Paint paint = ((CombatPanel397q$Tile) element).paint;
            if (paint instanceof BattleCard399s29) return (BattleCard399s29) paint;
        }
        return null;
    }

    static String title(DivisionMap$CombatBubble battle, int country) {
        if (BubbleBalance399s29.withdrawing(battle)) return "守方撤退中";
        String side = Markers397r.defending(battle, country) ? "防守方态势 " : "进攻方态势 ";
        return side + Math.round(BattleAssessment.perspective(battle, country));
    }

    // Reports opened from a live panel use the same player's perspective.
    // Keep historical wording and the original recorded result after settlement.
    static String report(DivisionMap$CombatBubble battle, String original) {
        if (battle.days397k <= 0 || battle.ongoing397k == null || battle.ongoing397k.isEmpty()) {
            return original;
        }
        return "第 " + battle.turn + " 回合 · " + title(battle, FrontRoster.country());
    }

    public String get() {
        return detail;
    }

    // A Tile also wraps the native painters, which reset to white internally.
    // Preserve its caller's tint even when a painter fails.
    static void paintTile(CombatPanel397q$Paint paint, SpriteBatch batch, int x, int y, int w, int h) {
        TILE_COLOR.set(batch.getColor());
        try {
            paint.draw(batch, x, y, w, h);
        } finally {
            batch.setColor(TILE_COLOR);
        }
    }

    private static void gauge(SpriteBatch batch, String label, int value,
                              int x, int y, int w, int h, Color color) {
        int caption = w / 3;
        int track = w - caption - 3;
        int thick = Math.max(3, h / 4);
        CombatPanel397q.text(batch, label, x, y, caption, h, color, true);
        x += caption;
        y += (h - thick) / 2;
        CombatPanel397q.fill(batch, x, y, track, thick, CombatPanel397q.edge);
        CombatPanel397q.fill(batch, x, y, (track * value + 50) / 100, thick, color);
    }

    public void draw(SpriteBatch batch, int x, int y, int w, int h) {
        FACE_COLOR.set(batch.getColor());
        try {
            int mid = w / 2;
            int top = h * 3 / 5;
            int accent = Math.max(2, h / 24);
            CombatPanel397q.box(batch, x, y, w, h, CombatPanel397q.steel);
            CombatPanel397q.fill(batch, x + 1, y + 1, w - 2, accent,
                    defending ? CombatPanel397q.blue : CombatPanel397q.red);
            CombatPanel397q.fill(batch, x + mid, y + h / 6, 1, h * 2 / 3, CombatPanel397q.edge);
            CombatPanel397q.text(batch, fire, x + 3, y + accent, mid - 6, top - accent,
                    CombatPanel397q.white, true);
            CombatPanel397q.text(batch, protection, x + mid + 3, y + accent, w - mid - 6,
                    top - accent, defending ? DEFEND : ATTACK, true);
            gauge(batch, "组织", org, x + 2, y + top, mid - 4, h - top - 1, ORGANIZATION);
            gauge(batch, "兵力", strength, x + mid + 2, y + top, w - mid - 4, h - top - 1,
                    CombatPanel397q.brass);
        } finally {
            batch.setColor(FACE_COLOR);
        }
    }
}
