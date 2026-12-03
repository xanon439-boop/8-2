package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 导出原 d9 硬编码的旧档续作定义，供共用文件迁移时核验。 */
public final class ExportD9LegacyFocus {
    public static void main(String[] args) {
        List<Map<String, Object>> output = new ArrayList<>();
        for (FocusTrees.Node node : FocusLegacy321.nodes().values()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", node.id);
            entry.put("name", node.name);
            entry.put("image", node.image);
            entry.put("turns", node.turns);
            entry.put("col", node.col);
            entry.put("row", node.row);
            entry.put("autoCol", node.autoCol);
            entry.put("autoRow", node.autoRow);
            entry.put("resultText", node.resultText);
            if (!node.prereq.isEmpty()) entry.put("prereq", node.prereq);
            if (!node.mutuallyExclusive.isEmpty()) entry.put("mutuallyExclusive", node.mutuallyExclusive);
            if (node.prereqAny321 != null) entry.put("prereqAny", node.prereqAny321);
            if (node.statWhen != null) entry.put("statConditions", node.statWhen);
            if (node.statEffects != null) entry.put("statEffects", node.statEffects);
            if (node.krDays391 >= 0) entry.put("krDays", node.krDays391);
            if (node.krGate391 != null) entry.put("krGate", node.krGate391);
            if (node.krGateText391 != null) entry.put("krGateText", node.krGateText391);
            if (node.legacyTree391 != null) throw new IllegalStateException("导出时遇到旧树引用 " + node.id);
            Map<String, Object> effects = new LinkedHashMap<>();
            effect(effects, "pp", node.pp);
            effect(effects, "civilFactories", node.civilFactories);
            effect(effects, "militaryFactories", node.militaryFactories);
            effect(effects, "dockyards", node.dockyards);
            effect(effects, "destroyers", node.destroyers);
            effect(effects, "infantryGear", node.infantryGear);
            effect(effects, "artilleryGear", node.artilleryGear);
            effect(effects, "armorGear", node.armorGear);
            effect(effects, "supply", node.supply);
            effect(effects, "manpowerPct", node.manpowerPct);
            effect(effects, "happiness", node.happiness);
            effect(effects, "money", node.money);
            effect(effects, "tension", node.tension);
            effect(effects, "warSupport", node.warSupport);
            if (node.claimTag != null) effects.put("claimTag", node.claimTag);
            if (!effects.isEmpty()) entry.put("effects", effects);
            output.add(entry);
        }
        StringBuilder json = new StringBuilder();
        PolicyFixes.encode(output, json);
        System.out.println(json);
    }

    private static void effect(Map<String, Object> effects, String name, Number value) {
        if (value.doubleValue() != 0) effects.put(name, value);
    }
}
