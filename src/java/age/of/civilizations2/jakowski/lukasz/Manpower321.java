package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** v321：开局部队免扣；预扣额度只用于抵扣补员收费。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Manpower321 {
    private Manpower321() {}

    private static IndustryRules$Country country(Civilization c) {
        return c == null ? null : IndustryRules.country(c.getCivID());
    }

    private static Civilization civ(DivisionModel$Resources resources) {
        return resources instanceof DivisionRuntime$World ? ((DivisionRuntime$World) resources).civ() : null;
    }

    /** 只挂接从剧本新建游戏的初始设置流程；读档绝不调用。 */
    static void opening(Civilization c) {
        try {
            IndustryRules$Country st = country(c);
            DivisionModel$State army = c.civGameData.divisionState;
            if (st == null || army == null || st.openingFree321 != null) return;
            ManpowerSupport.ensure(c);
            Map<Long, Integer> free = new HashMap<Long, Integer>();
            long openingMen = 0;
            for (Object value : army.divisions) {
                DivisionModel$Division d = (DivisionModel$Division) value;
                free.put(d.id, Math.max(0, d.men));
                openingMen += Math.max(0, d.men);
            }
            // 直接使用已经写入的初始师人数，避免开局尚未激活运行时的统计空窗。
            c.civGameData.mpCommitted = Math.max(c.civGameData.mpCommitted,
                    openingMen + ManpowerSupport.queued(c));
            st.openingPrepaid321 = new HashMap<Long, Integer>();
            st.openingFree321 = free;
        } catch (RuntimeException ex) {
            // 初始化失败不影响开局，保持原有人力规则
        }
    }

    private static int value(Map<Long, Integer> map, long id) {
        if (map == null) return 0;
        Integer n = map.get(id);
        return n == null ? 0 : Math.max(0, n);
    }

    /** 同步伤亡并限制额度；不把后来招募或补员的人重新登记为免费。 */
    static long sync(Civilization c) {
        IndustryRules$Country st = country(c);
        if (st == null || st.openingFree321 == null) return 0;
        DivisionModel$State army = c.civGameData.divisionState;
        if (army == null || army.divisions == null) return 0;
        if (st.openingPrepaid321 == null) st.openingPrepaid321 = new HashMap<Long, Integer>();
        Set<Long> alive = new HashSet<Long>();
        long total = 0;
        for (Object item : army.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            alive.add(d.id);
            int old = value(st.openingFree321, d.id);
            int free = Math.min(old, Math.max(0, d.men));
            int gap = Math.max(0, d.maximum() - Math.max(0, d.men));
            long credit = (long) value(st.openingPrepaid321, d.id) + old - free;
            if (st.openingFree321.containsKey(d.id)) st.openingFree321.put(d.id, free);
            if (credit > 0) st.openingPrepaid321.put(d.id, (int) Math.min(gap, credit));
            else st.openingPrepaid321.remove(d.id);
            total += free;
        }
        st.openingFree321.keySet().retainAll(alive);
        st.openingPrepaid321.keySet().retainAll(alive);
        return total;
    }

    static long occupied(Civilization c, long original) {
        try { return Math.max(0L, original - sync(c)); }
        catch (RuntimeException ex) { return original; }
    }

    static void before(DivisionModel$Resources resources) {
        Civilization c = civ(resources);
        if (c != null) sync(c);
    }

    static void observe(Civilization c) {
        try { sync(c); } catch (RuntimeException ex) { /* 忽略 */ }
    }

    static void cleanup() {
        try {
            if (CFG.game == null) return;
            for (int i = 1; i < CFG.game.getCivsSize(); i++) observe(CFG.game.getCiv(i));
        } catch (RuntimeException ex) { /* 忽略 */ }
    }

    static long refillAvailable(DivisionModel$Resources resources, DivisionModel$Division d) {
        before(resources);
        Civilization c = civ(resources);
        IndustryRules$Country st = country(c);
        long credit = st == null ? 0 : value(st.openingPrepaid321, d.id);
        return Math.min(Integer.MAX_VALUE, Math.max(0L, resources.manpower()) + credit);
    }

    static void refillCharge(DivisionModel$Resources resources, DivisionModel$Division d, long n) {
        before(resources);
        Civilization c = civ(resources);
        IndustryRules$Country st = country(c);
        int used = st == null ? 0 : (int) Math.min(Math.max(0L, n), value(st.openingPrepaid321, d.id));
        if (used > 0) st.openingPrepaid321.put(d.id, value(st.openingPrepaid321, d.id) - used);
        if (n > used) resources.manpower(n - used);
    }

    /** 调用时部队刚从列表移除；免扣部分只核销账面占用，不形成退款。 */
    static void disband(DivisionModel$Resources resources, DivisionModel$Division d) {
        Civilization c = civ(resources);
        IndustryRules$Country st = country(c);
        int free = st == null ? 0 : Math.min(Math.max(0, d.men), value(st.openingFree321, d.id));
        if (st != null) {
            if (st.openingFree321 != null) st.openingFree321.remove(d.id);
            if (st.openingPrepaid321 != null) st.openingPrepaid321.remove(d.id);
        }
        if (free > 0) c.civGameData.mpCommitted = Math.max(0L, c.civGameData.mpCommitted - free);
        int paid = Math.max(0, d.men - free);
        if (paid > 0) resources.manpower(-((long) paid));
    }

    /** 成功合并后、删除被并师之前调用；入口已经同步两师的伤亡。 */
    static void merged(DivisionModel$Resources resources, DivisionModel$Division a, DivisionModel$Division b) {
        IndustryRules$Country st = country(civ(resources));
        if (st == null || st.openingFree321 == null) return;
        long free = (long) value(st.openingFree321, a.id) + value(st.openingFree321, b.id);
        long credit = (long) value(st.openingPrepaid321, a.id) + value(st.openingPrepaid321, b.id);
        st.openingFree321.put(a.id, (int) Math.min(Math.max(0, a.men), free));
        st.openingPrepaid321.put(a.id, (int) Math.min(Math.max(0, a.maximum() - a.men), credit));
        st.openingFree321.remove(b.id);
        st.openingPrepaid321.remove(b.id);
    }
}
