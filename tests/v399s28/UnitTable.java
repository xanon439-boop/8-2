package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.math.BigDecimal;

/** Export the raw combat columns, before division averaging and combat modifiers. */
public final class UnitTable {
    private static String number(double value) {
        if (value < 0) throw new AssertionError(value);
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static DivisionModel.Template template(int line, int support) {
        DivisionModel.Template t = new DivisionModel.Template();
        TemplateSpecialties.setLine(t, 0, line);
        if (support == 5) TemplateSpecialties.setAntitank(t, true);
        else if (support >= 0) t.support[support] = true;
        return t;
    }

    private static void rows(boolean support, String[] names) throws Exception {
        Field field = ArmyStats399s26.class.getDeclaredField(support ? "SUPPORT" : "LINE");
        field.setAccessible(true);
        double[][] stats = (double[][]) field.get(null);
        assert names.length == stats.length && stats.length == (support ? 6 : 7);

        // A valid support template needs a line. Subtract that same infantry
        // battalion at full strength only for width, manpower and equipment.
        DivisionModel.Template foot = template(0, -1);
        double[] base = Equipment.recipe(foot, foot.manpower());
        for (int i = 0; i < names.length; i++) {
            DivisionModel.Template t = support ? template(0, i) : template(i, -1);
            double width = CombatWidth.template(t) - (support ? CombatWidth.template(foot) : 0);
            int men = t.manpower() - (support ? foot.manpower() : 0);
            assert men > 0 && (support ? width == 0 : width > 0) : names[i];
            StringBuilder row = new StringBuilder(names[i]).append(support ? "连" : "营");
            row.append(',').append(number(width)).append(',').append(men);
            double[] kit = Equipment.recipe(t, t.manpower());
            for (int j = 0; j < 5; j++)
                row.append(',').append(number(kit[j] - (support ? base[j] : 0)));
            assert stats[i].length == 10 && stats[i][9] <= 1;
            for (int j = 0; j < 10; j++)
                row.append(',').append(number(stats[i][j] * (j == 9 ? 100 : 1)));
            System.out.println(row);
        }
    }

    public static void main(String[] args) throws Exception {
        StringBuilder header = new StringBuilder("名称,战宽,人力");
        for (int i = 0; i < 5; i++) header.append(',').append(Equipment.NAMES[i]);
        System.out.println(header + ",生命,营/连组织,恢复系数,软攻,硬攻,防御,突破,装甲,穿甲,硬度(%)");
        rows(false, Designer398s.LINE);
        rows(true, Designer398s.SUPPORT);
    }
}
