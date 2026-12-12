package age.of.civilizations2.jakowski.lukasz;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 原生编辑器删除国家后，按旧槽号重排有效核心、归属历史和国家人口倍率。 */
final class EditorSlots399d {
    static void shift(List<Integer> ids, int removed) {
        for (int i = 0; i < ids.size(); i++) {
            int id = ids.get(i);
            if (id > removed) ids.set(i, id - 1);
        }
    }

    static float removePopulation(Save_Scenarios_Zetvl opening, int removed) {
        Map<Integer, Float> next = new HashMap<>();
        // 删除后的国家数包含中立槽，恰好等于原最大国家编号。保留旧版越界键供作者核对。
        int last = CFG.game.getCivsSize();
        if (opening.initPopulations != null) {
            for (Map.Entry<Integer, Float> entry : opening.initPopulations.entrySet()) {
                int id = entry.getKey();
                if (id != removed) next.put(id > removed && id <= last ? id - 1 : id, entry.getValue());
            }
        }
        opening.initPopulations = next;
        return next.isEmpty() ? 1f : Collections.max(next.values());
    }
}
