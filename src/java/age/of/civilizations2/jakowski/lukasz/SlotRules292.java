package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/**
 * v294：参考钢铁雄心4的州类别，工业槽位改由省份发展度决定，不再一律首都 12、其他 8。
 * 发展度 0 → 4 个，0.5 → 8 个（与原来相同），1.0 → 12 个；首都另加 4 个，上限 16。
 * 发展度随固定的经济增速上升后，已有地点按“发展度带来的增量”加槽位，
 * 剧本、事件、国策或编辑器另加的槽位都保留，槽位只增不减。
 */
final class SlotRules292 {
    private SlotRules292() {}

    static final int MIN = 2;
    static final int MAX = 16;
    static final int CAPITAL_BONUS = 4;

    /** 纯计算，便于隔离测试。 */
    static int slotsFor(double development, boolean capital) {
        double d = Double.isNaN(development) ? 0.5 : Math.max(0.0, Math.min(1.0, development));
        int s = 4 + (int) Math.round(8.0 * d);
        if (capital) s += CAPITAL_BONUS;
        return Math.max(MIN, Math.min(MAX, s));
    }

    static int target(int province, int civ) {
        Game game = CFG.game;
        if (game == null) return 8;
        double dev;
        try {
            dev = game.getProvince(province).getDevelopmentLevel();
        } catch (RuntimeException ex) {
            dev = 0.5;
        }
        boolean capital = false;
        try {
            capital = civ > 0 && game.getCiv(civ).getCapitalProvinceID() == province;
        } catch (RuntimeException ex) {
            capital = false;
        }
        return slotsFor(dev, capital);
    }

    /** 代替 IndustryRules.defaultSlots(province, civ)。 */
    static int defaultSlots(int province, int civ) {
        if (CFG.game == null || !FrontlineRules.valid(civ)) return 8;
        return target(province, civ);
    }

    /** 每回合结算前调用：发展度上升带来的槽位增量加到已有地点上。 */
    static void update(int civ, List sites) {
        if (sites == null || CFG.game == null || !FrontlineRules.valid(civ)) return;
        for (Object o : sites) {
            IndustryRules$Site s = (IndustryRules$Site) o;
            int t = target(s.province, civ);
            if (s.slotBase292 <= 0) {
                // 旧档或新地点：只记下当前基准，不改动已有槽位
                s.slotBase292 = t;
                continue;
            }
            if (t > s.slotBase292) {
                s.slots = Math.min(MAX + 8, s.slots + (t - s.slotBase292));
                s.slotBase292 = t;
            }
        }
    }
}
