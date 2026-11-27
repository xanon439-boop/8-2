package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/**
 * v367：统计柱状图新增“陆军”“海军”两个标签（和“工业”标签同一套画法）。
 *  陆军：各国师数，分满编 / 缺编（人员不足七成）两段。
 *  海军：各国舰船数，分在役（编入舰队）/ 预备两段。
 */
final class Forces367 {
    private Forces367() {}

    static final int ARMY = 367, NAVY = 368;
    static final Color A = new Color(0.45f, 0.62f, 0.32f, 1f), B = new Color(0.78f, 0.55f, 0.25f, 1f);
    static final Color C = new Color(0.30f, 0.50f, 0.80f, 1f), D = new Color(0.55f, 0.70f, 0.85f, 1f);
    static int mode;

    static final class Value extends Graph_Vertical_Data_Value {
        final Color color;

        Value(int v, int civ, Color c) {
            super(v, civ);
            color = c;
        }

        protected void draw(SpriteBatch b, int a, int c, int d, int e, int f, Color col) {
            super.draw(b, a, c, d, e, f, color);
        }

        protected void draw(SpriteBatch b, int a, int c, int d, int e, Color col) {
            super.draw(b, a, c, d, e, color);
        }
    }

    /** [满编, 缺编] */
    static int[] army(int civ) {
        int full = 0, low = 0;
        try {
            if (!DivisionRuntime.active(civ)) return new int[] {0, 0};
            for (Object o : DivisionRuntime.state(civ).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d == null || d.men <= 0) continue;
                boolean under = false;
                try {
                    under = d.template != null && d.men < d.template.manpower() * 0.7;
                } catch (RuntimeException ex) {
                    under = false;
                }
                if (under) low++;
                else full++;
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return new int[] {full, low};
    }

    /** [在役, 预备] */
    static int[] navy(int civ) {
        int active = 0, reserve = 0;
        try {
            NavalRules$SavedState s = NavalRules.state(civ);
            if (s != null) {
                if (s.fleets != null) {
                    for (Object o : s.fleets.values()) {
                        NavalRules$Fleet f = (NavalRules$Fleet) o;
                        if (f != null && f.ships != null) active += SeaMap.count(f.ships);
                    }
                }
                if (s.reserve != null) reserve = SeaMap.count(s.reserve);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return new int[] {active, reserve};
    }

    static int[] data(int civ) {
        return mode == NAVY ? navy(civ) : army(civ);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static boolean build(Graph_Vertical_Data g) {
        if (mode == 0 || g == null) return false;
        try {
            int civ = g.iCivID;
            int[] v = data(civ);
            g.lValues.clear();
            g.lValues.add(new Value(v[0], civ, mode == NAVY ? C : A));
            g.lValues.add(new Value(v[1], civ, mode == NAVY ? D : B));
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static boolean legend(List names, List colors) {
        if (mode == 0) return false;
        if (mode == NAVY) {
            names.add("在役舰船");
            colors.add(C);
            names.add("预备舰船");
            colors.add(D);
        } else {
            names.add("满编师");
            colors.add(A);
            names.add("缺编师");
            colors.add(B);
        }
        return true;
    }

    /** GraphManager 切换图表时调用；是陆军/海军就自己画并返回 true。 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static boolean open(int id) {
        mode = (id == ARMY || id == NAVY) ? id : 0;
        if (mode == 0) return false;
        try {
            Menu_InGame_GraphManager.iActiveGraphID = id;
            List list = new ArrayList();
            Game game = CFG.game;
            for (int i = 1; i < game.getCivsSize(); i++) {
                if (CFG.FOG_OF_WAR >= 2 && !game.getPlayer(CFG.PLAYER_TURNID).getMetCivilization(i)) continue;
                Civilization c = game.getCiv(i);
                if (c == null || c.getNumOfProvinces() <= 0) continue;
                int[] v = data(i);
                if (v[0] + v[1] <= 0) continue;
                list.add(new Graph_Vertical_Data(i));
            }
            if (list.isEmpty()) {
                mode = 0;
                Menu_InGame_GraphManager.iActiveGraphID = 0;
                Menu_InGame_GraphManager.setActiveGraphID(0);
                return true;
            }
            MenuElement e = CFG.menuManager.getInGame_FlagActionGraph().getMenuElement(0);
            Graph_Vertical gv = new Graph_Vertical(Graph_Vertical_Data_Type.CONSTRUCTED_BUILDINGS,
                    CFG.langManager.get("Civilizations"), mode == NAVY ? "舰船（在役 + 预备）" : "师（满编 + 缺编）",
                    e.getPosX(), e.getPosY(), e.getWidth(), e.getHeight(), true, list);
            Menu_InGame_GraphManager.updateGraph(gv);
            return true;
        } catch (RuntimeException ex) {
            mode = 0;
            return false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void tab(ArrayList list) {
        try {
            int h = CFG.BUTTON_HEIGHT;
            if (list != null && !list.isEmpty()) {
                MenuElement last = (MenuElement) list.get(list.size() - 1);
                if (last != null && last.getHeight() > 0) h = last.getHeight();
            }
            list.add(new Button_FlagAction_GraphModes("陆军", ARMY, 0, 0, CFG.BUTTON_WIDTH, h, true));
            list.add(new Button_FlagAction_GraphModes("海军", NAVY, 0, 0, CFG.BUTTON_WIDTH, h, true));
        } catch (RuntimeException ex) {
            // 忽略
        }
    }
}
