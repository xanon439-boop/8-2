package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** v321：OR 前置与保守的一次性通用国策迁移。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Focus321 {
    private Focus321() {}
    static final Map<String, String> MIGRATION = new LinkedHashMap<String, String>();
    static {
        String[] pairs = {"council:political_effort", "welfare:welfare", "industry_survey:industrial_effort",
                "industry_works:construction_effort", "industry_arsenal:production_effort",
                "industry_regions:construction_effort_2", "industry_mass:production_effort_2",
                "industry_rails:infrastructure_effort", "science_chair:extra_tech_slot",
                "science_network:extra_tech_slot_2", "army_review:army_effort",
                "army_equipment:equipment_effort", "army_staff:doctrine_effort", "army_armor:armor_effort",
                "navy_review:naval_effort", "navy_escort_end:destroyer_effort", "navy_denial_end:submarine_effort"};
        for (String pair : pairs) {
            String[] p = pair.split(":");
            MIGRATION.put("gen_" + p[0], "kr_generic_" + p[1]);
        }
    }

    static void read(FocusTrees$Node n, Map config) {
        Object raw = config.get("prereqAny");
        if (raw == null) return;
        if (!(raw instanceof List)) throw new IllegalArgumentException("prereqAny 需要列表");
        List<List<String>> groups = new ArrayList<List<String>>();
        for (Object item : (List) raw) {
            if (!(item instanceof List) || ((List) item).isEmpty()) throw new IllegalArgumentException("prereqAny 不能有空组");
            List<String> group = new ArrayList<String>();
            for (Object id : (List) item) {
                if (!(id instanceof String)) throw new IllegalArgumentException("prereqAny 需要国策编号");
                group.add((String) id);
            }
            groups.add(group);
        }
        n.prereqAny321 = groups;
    }

    static boolean meets(Set done, FocusTrees$Node n) {
        if (n == null || !done.containsAll(n.prereq)) return false;
        if (n.prereqAny321 == null) return true;
        for (Object value : n.prereqAny321) {
            boolean found = false;
            for (Object id : (List) value) if (done.contains(id)) { found = true; break; }
            if (!found) return false;
        }
        return true;
    }

    /** 绘图和布局包含所有候选边；是否满足仍统一由 meets 判断。 */
    static List links(FocusTrees$Node n) {
        if (n.prereqAny321 == null) return n.prereq;
        List out = new ArrayList(n.prereq);
        for (Object group : n.prereqAny321) for (Object id : (List) group) if (!out.contains(id)) out.add(id);
        return out;
    }

    private static boolean legal(List tree, Set done, FocusTrees$Node n) {
        return n != null && meets(done, n) && !CampaignCatalog.conflict(tree, done, n);
    }

    /** 返回 null 表示继续旧的专属树/旧版本树逻辑；KR any 在这里完成迁移。 */
    static List generic(int civ, List tree) {
        if (tree == null || FocusTrees.findNode(tree, "kr_generic_army_effort") == null) return null;
        IndustryRules$Country country = IndustryRules.country(civ);
        FocusTrees$CountryState state = FocusTrees.state(civ);
        if (country == null || state == null || country.focusMigrated321) return tree;
        if (FocusRewards.pending(civ)) {
            // 待发奖励必须按旧定义结算，不能先清理旧编号。
            String id = country.focusRewardId;
            if (id != null && id.startsWith("in-progress/")) id = id.substring("in-progress/".length());
            if (id == null) id = state.activeId;
            FocusTrees$Node old = FocusLegacy321.nodes().get(id);
            if (old == null) return tree;
            List pending = new ArrayList(tree);
            pending.add(old);
            return pending;
        }
        Set original = new HashSet(state.completed);
        boolean changed;
        do {
            changed = false;
            for (Map.Entry<String, String> e : MIGRATION.entrySet()) {
                if (!original.contains(e.getKey()) || state.completed.contains(e.getValue())) continue;
                FocusTrees$Node n = FocusTrees.findNode(tree, e.getValue());
                if (legal(tree, state.completed, n)) { state.completed.add(n.id); changed = true; }
            }
        } while (changed);
        String oldId = state.activeId;
        if (oldId != null && oldId.startsWith("gen_")) {
            FocusTrees$Node n = FocusTrees.findNode(tree, MIGRATION.get(oldId));
            FocusTrees$Node old = FocusLegacy321.nodes().get(oldId);
            if (n != null && old != null && !state.completed.contains(n.id) && legal(tree, state.completed, n)) {
                long elapsed = Math.max(0L, (long) state.progress * 6 + country.focusDayCarry148);
                long converted = Math.min((long) n.turns * 6 - 1, elapsed * n.turns / Math.max(1, old.turns));
                state.activeId = n.id;
                state.progress = (int) (converted / 6);
                country.focusDayCarry148 = (int) (converted % 6);
                country.focusClock148 = n.id;
            } else {
                state.activeId = null;
                state.progress = 0;
                country.focusDayCarry148 = 0;
                country.focusClock148 = null;
            }
        }
        if (state.suspended253 != null) {
            List<Object> remove = new ArrayList<Object>();
            for (Object key : state.suspended253.keySet()) if (String.valueOf(key).startsWith("gen_")) remove.add(key);
            for (Object key : remove) state.suspended253.remove(key);
        }
        country.focusMigrated321 = true;
        FocusTrees.syncCiv(civ, state);
        return tree;
    }
}
