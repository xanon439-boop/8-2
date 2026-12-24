package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;

class TerrainTypesManager {
    String tag;
    float move;
    int getTerrainsSize() { return 10; }
    String getTag(int id) { return tag; }
    String getName(int id) { return "translated name"; }
    float getMovementCost(int id) { return move; }
}

class Terrain_GameData3 {
    int frontlineCombatWidth;
    String tag;
    String getName() { return tag; }
}

public final class TerrainCostProbe {
    private static Division column(int... types) {
        Division d = new Division();
        d.template = new DivisionModel.Template();
        for (int i = 0; i < types.length; ++i) TemplateSpecialties.setLine(d.template, i, types[i]);
        d.men = d.template.manpower();
        d.province = 10;
        d.stability = 60;
        return d;
    }

    private static void same(double a, double b) {
        assert Math.abs(a - b) < 1e-5 : a + " vs " + b;
    }

    private static double march(Division d, double expected, boolean modern) {
        double before = d.stability;
        if (d.template.stabilityCap() > 0) {
            same(MoveCost399s28.preview(d, new int[]{10, 20}), before - expected);
            same(d.stability, before);
        }
        MoveCost399s28.step(d, 10);
        same(d.stability, before);
        MoveCost399s28.step(d, 20);
        double charged = before - d.stability;
        same(charged, expected);
        if (modern) {
            d.province = 20;
            d.stability = before;
            same(DivisionManeuver.advanced(d, 46), expected);
            same(DivisionManeuver.advanced(d, 47), expected * 1.25 + 2);
        }
        return charged;
    }

    public static void main(String[] args) throws Exception {
        boolean modern = args[0].equals("33");
        ThreeDayCampaign.setup();
        TerrainTypesManager manager = CFG.terrainTypesManager = new TerrainTypesManager();
        Terrain_GameData3 data = new Terrain_GameData3();
        Method load = WarfareNavalConfig399s14.class.getDeclaredMethod("apply", JsonValue.class);
        load.setAccessible(true);
        JsonValue config = new JsonReader().parse(new String(Files.readAllBytes(Paths.get(args[2])), "UTF-8"));
        for (int i = 0; i < 2; ++i) {
            load.invoke(null, config);
            same(WarfareNavalConfig399s14.terrainWidthMultiplier, modern ? 1.5 : 3.0);
        }
        List<String> rows = Files.readAllLines(Paths.get(args[1]));
        assert rows.size() == 11;
        for (String line : rows.subList(1, rows.size())) {
            String[] fields = line.split(",");
            manager.tag = data.tag = fields[0];
            manager.move = Float.parseFloat(fields[1]);
            int old = Integer.parseInt(fields[2]);
            CombatWidth.loaded(manager, data, 7);
            int width = CombatWidth.terrain(20);
            assert width == (modern ? old / 2 : old) : manager.tag + " " + width;
            System.out.printf(Locale.ROOT, "%s,%s,%d,%d", manager.tag, fields[1], old, width);
            double[] values = new double[7];
            for (int i = 0; i < 7; ++i) {
                double base = modern ? Double.parseDouble(fields[3 + i]) : 4;
                values[i] = march(column(i), base * (1.0 + manager.move), modern);
                System.out.printf(Locale.ROOT, ",%.3f", values[i]);
            }
            for (int i = 0; i < 7; ++i) for (int j = 0; j < 7; ++j) {
                Division mixed = column(i, i, i, i, i, i, i, i, j);
                mixed.template.support[2] = true;
                march(mixed, Math.max(values[i], values[j]), modern);
            }
            System.out.println();
        }
        data.frontlineCombatWidth = 51;
        CombatWidth.loaded(manager, data, 7);
        assert CombatWidth.terrain(20) == (modern ? 77 : 153);
        if (modern) {
            manager.move = .35f;
            manager.tag = "山地";
            Division old = column(0);
            old.template.specialists201 = 1;
            old.template.battalionRoles208 = 0;
            march(old, 4.05, true);
            assert old.template.battalionRoles208 == 0;
            manager.move = Float.NaN;
            manager.tag = "unrecognized";
            march(column(0), 4, true);
        }
    }
}
