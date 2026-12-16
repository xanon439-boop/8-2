package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

class Rivers397k {
    static int crossing(int from, int to) { return from == 8 ? 2 : 0; }
}

/** Exercise the actual Tile paints, including both sides of a saved front. */
public final class PanelProbe {
    static String rating() {
        return Long.toString(Math.round(BubbleBalance399s29.attacker(BubbleProbe.battles.get(10))));
    }

    static String title(BattleDesk397p desk) {
        double attack = BubbleBalance399s29.attacker(desk.bubble);
        return desk.country == 2 ? "防守方态势 " + Math.round(100 - attack)
                                 : "进攻方态势 " + Math.round(attack);
    }

    static void check(CombatPanel397q panel) throws IOException {
        byte[] before = BubbleProbe.save();
        List<String> labels = UiLayout.labels;
        labels.clear();
        int cards = 0, last = -1, heading = -1, bottom = -1;
        for (int i = 0; i < panel.rows.size(); i++) {
            CombatPanel397q.Tile tile = (CombatPanel397q.Tile)panel.rows.get(i);
            Supplier<String> hold = BattleCard399s29.supplier(panel, tile);
            int start = labels.size();
            BubbleProbe.batch.setColor(BubbleProbe.tint);
            tile.drawButtonBG(BubbleProbe.batch, 0, 0, false);
            assert BubbleProbe.batch.getColor().equals(BubbleProbe.tint) : i;
            List<String> row = labels.subList(start, labels.size());
            if (hold == null) {
                if (heading < 0 && !row.isEmpty() && row.get(0).contains("参战师")) {
                    heading = i;
                    assert tile.y == bottom;
                }
                continue;
            }
            assert !tile.getClickable() && tile.action == null;
            assert tile.h == panel.unit * 3 / 2 + 4;
            assert tile.x == cards * (panel.width / 2);
            assert tile.x + tile.w == (cards == 0 ? panel.width / 2 : panel.width);
            boolean defense = cards == 1;
            if (defense) assert tile.y + tile.h == bottom && i == last + 1;
            bottom = tile.y + tile.h;
            String detail = hold.get();
            assert detail.startsWith(defense ? "防守方 · " : "进攻方 · ") : detail;
            assert detail.contains(defense ? "堑壕 " : "计划 ") : detail;
            assert detail.contains("组织度 ") && detail.contains("兵力 ") : detail;
            String block = defense ? "防御 " : "突破 ";
            assert row.size() == 4 && row.get(2).equals("组织") && row.get(3).equals("兵力")
                    && row.get(0).matches("攻击 [0-9]+")
                    && row.get(1).matches(block + "[0-9]+") : row;
            assert detail.contains("实装" + row.get(0) + "  " + row.get(1) + "\n") : detail;
            assert detail.equals(hold.get());
            last = i;
            cards++;
        }
        assert cards == 2 && heading == last + 1 : labels;
        assert labels.contains(title(panel.battle)) : labels;
        assert labels.toString().contains("长按攻防看修正") : labels;
        assert Arrays.equals(before, BubbleProbe.save()) : "paint/hold changed saved data";
    }

    public static void main(String[] args) throws Exception {
        BubbleProbe.main(new String[]{"29"});
    }
}
