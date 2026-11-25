package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * v318：统计页右侧图表新增“工业”页签，按国家画民用工厂（下段）与军用工厂（上段）的叠加柱状图，
 * 用法与“地区”“人口”等原版页签相同（排序、滚动、右侧排行列表、长按说明）。
 * 借用原版“建筑完成”图表的绘制流程：数据与图例在 Graph_Vertical_Data.buildConstructedBuildingsData
 * 和 Graph_Vertical.buildData 的对应分支里按 active 切换。
 */
final class Industry318 {
    private Industry318() {}

    static final int MODE = 318;
    static final String TAB = "工业";
    static final Color CIVIL = new Color(0.86f, 0.72f, 0.36f, 1f);
    static final Color MILITARY = new Color(0.80f, 0.30f, 0.26f, 1f);

    /** 当前图表是否为工业页签。 */
    static boolean active;

    /** Menu_InGame_FlagAction_GraphModes 构造时，在“建筑完成”后面加一个页签按钮。 */
    static void tab(ArrayList list) {
        try {
            int h = CFG.BUTTON_HEIGHT;
            if (list != null && !list.isEmpty()) {
                MenuElement last = (MenuElement) list.get(list.size() - 1);
                if (last != null && last.getHeight() > 0) h = last.getHeight();
            }
            list.add(new Button_FlagAction_GraphModes(TAB, MODE, 0, 0, CFG.BUTTON_WIDTH, h, true));
        } catch (RuntimeException ex) {
            // 页签创建失败不影响原有图表
        }
    }

    /** Menu_InGame_GraphManager.setActiveGraphID 开头调用；返回 true 表示已处理。 */
    static boolean open(int id) {
        active = id == MODE;
        if (!active) return false;
        try {
            Menu_InGame_GraphManager.iActiveGraphID = MODE;
            List data = new ArrayList();
            int n = CFG.game.getCivsSize();
            for (int i = 1; i < n; i++) {
                if (CFG.FOG_OF_WAR >= 2 && !CFG.game.getPlayer(CFG.PLAYER_TURNID).getMetCivilization(i)) continue;
                Civilization c = CFG.game.getCiv(i);
                if (c == null || c.getNumOfProvinces() <= 0) continue;
                if (civil(i) + military(i) <= 0) continue;
                data.add(new Graph_Vertical_Data(i));
            }
            if (data.isEmpty()) {
                active = false;
                Menu_InGame_GraphManager.iActiveGraphID = 0;
                Menu_InGame_GraphManager.setActiveGraphID(0);
                return true;
            }
            SliderMenu menu = CFG.menuManager.getInGame_FlagActionGraph();
            MenuElement old = menu.getMenuElement(0);
            Graph_Vertical g = new Graph_Vertical(Graph_Vertical_Data_Type.CONSTRUCTED_BUILDINGS,
                    CFG.langManager.get("Civilizations"), "工厂（民用 + 军用）",
                    old.getPosX(), old.getPosY(), old.getWidth(), old.getHeight(), true, data);
            Menu_InGame_GraphManager.updateGraph(g);
            return true;
        } catch (RuntimeException ex) {
            active = false;
            return false;
        }
    }

    static int civil(int civ) {
        try {
            return (int) Math.round(IndustryRules.factories(civ, false));
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    static int military(int civ) {
        try {
            return (int) Math.round(IndustryRules.factories(civ, true));
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /** Graph_Vertical_Data.buildConstructedBuildingsData 开头调用；返回 true 表示已填好数据。 */
    static boolean build(Graph_Vertical_Data d) {
        if (!active || d == null) return false;
        try {
            d.lValues.clear();
            int civ = d.iCivID;
            d.lValues.add(new Value(civil(civ), civ, false));
            d.lValues.add(new Value(military(civ), civ, true));
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** Graph_Vertical.buildData 的“建筑完成”分支：图例换成民用工厂、军用工厂。 */
    static boolean legend(List names, List colors) {
        if (!active) return false;
        names.add("民用工厂");
        colors.add(CIVIL);
        names.add("军用工厂");
        colors.add(MILITARY);
        return true;
    }

    /** 柱状图的一段；iColorDataID 仍为国家编号（右侧排行列表按它取国名与国旗）。 */
    static final class Value extends Graph_Vertical_Data_Value {
        final boolean military;

        Value(int value, int civ, boolean military) {
            super(value, civ);
            this.military = military;
        }

        Color color() {
            return military ? MILITARY : CIVIL;
        }

        protected void draw(SpriteBatch batch, int x, int y, int w, int h, int offset, Color c) {
            super.draw(batch, x, y, w, h, offset, color());
        }

        protected void draw(SpriteBatch batch, int x, int y, int w, int offset, Color c) {
            super.draw(batch, x, y, w, offset, color());
        }
    }
}
