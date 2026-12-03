package age.of.civilizations2.jakowski.lukasz;

import java.io.ObjectInputStream;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;

/** 通过游戏实际模板与装备配方比较发行基线和候选剧本中的师。 */
public final class DivisionAudit {
    private static Scenario_GameData read(String path) throws Exception {
        try (ZipFile file = new ZipFile(Paths.get(path).toFile());
             ObjectInputStream input = new ObjectInputStream(file.getInputStream(file.getEntry("kaissreich/kaissreich")))) {
            return (Scenario_GameData) input.readObject();
        }
    }

    private static Map<String, DivisionModel.Division> units(Scenario_GameData source) {
        Map<String, DivisionModel.Division> map = new HashMap<>();
        for (int i = 0; i < source.getCivSize(); ++i) {
            ScenarioSetup.Data data = (ScenarioSetup.Data) source.initialCountrySetup.get(i);
            if (data == null || data.divisions == null) continue;
            for (DivisionModel.Division div : data.divisions.divisions) {
                String key = source.getCivTag(i) + "/" + div.id;
                if (map.put(key, div) != null) throw new IllegalArgumentException("重复师 ID " + key);
            }
        }
        return map;
    }

    private static boolean same(DivisionModel.Division a, DivisionModel.Division b) {
        return a.men == b.men && a.gear == b.gear && a.equipmentMark == b.equipmentMark
                && a.template.id == b.template.id && Arrays.equals(a.template.line, b.template.line)
                && Arrays.equals(a.template.support, b.template.support) && Arrays.equals(a.equipment, b.equipment);
    }

    public static void main(String[] args) throws Exception {
        Map<String, DivisionModel.Division> original = units(read(args[0]));
        Map<String, DivisionModel.Division> current = units(read(args[1]));
        int historical = 0;
        int understrength = 0;
        int changed = 0;
        for (Map.Entry<String, DivisionModel.Division> entry : current.entrySet()) {
            String id = entry.getKey();
            DivisionModel.Division div = entry.getValue();
            DivisionModel.Template checked = div.template.copy();
            checked.validate();
            if (!Arrays.equals(div.template.line, checked.line) || !Arrays.equals(div.template.support, checked.support)) {
                throw new IllegalStateException("编制需要引擎修正 " + id);
            }
            Equipment.Recipe recipe = Equipment.recipeOf(checked);
            if (div.men < 0 || div.men > recipe.men) throw new IllegalStateException("人力超界 " + id);
            DivisionModel.Division prior = original.get(id);
            boolean retained = prior != null && same(div, prior);
            if (!retained) changed++;
            if (!Equipment.reconciled(div.equipment, div.gear, div.equipmentMark, recipe, div.men)) {
                if (!retained) throw new IllegalStateException("新增或改动师装备与当前配方不符 " + id);
                historical++;
            }
            if (div.gear < recipe.gear || div.men < recipe.men) understrength++;
        }
        System.out.println("师 " + current.size() + "，原始 " + original.size() + "，新增或兵额装备改动 " + changed
                + "，保留的历史配方差异 " + historical + "，低于满编 " + understrength);
    }
}
