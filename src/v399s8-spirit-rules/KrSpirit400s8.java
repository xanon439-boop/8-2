package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * v399s8：KR 脚本事件效果 ["idea", id, 天数] / ["remove", id, _] 的实际执行（Kr398g.spirit 整个方法换成对本类的一条静态调用）。
 * 只用本类的静态方法，不碰任何存档字段。
 *
 * 与旧实现的差别（原 Kr398g.spirit 的数值映射、天数换回合、状态镜像 idea/<id> 保持不变）：
 *  - 匹配已有精神：tag 等于 "kr171g/"+id 或 "kr_"+id（开局精神）任一即算；删除与重加都用此规则，删除会删净全部命中；
 *  - 已有同 id：天数为 0 不改 iTurnsLeft / iEndYear（不改变永久性）；天数大于 0 才把剩余回合刷新为 max(现有, 新值)，
 *    永久的保持永久；均不重复累加数值；
 *  - 定义表里没有该 id：写一行事件日志（含 id 与国家），不弹窗，也不添加；
 *  - 定义带 "group"：新精神写 systemSpiritGroup 并令规则为 3，由 SpiritRules.addBeforeMarket399s 原子替换同组旧级；
 *    旧精神（含开局 kr_ 精神）若 id 属同组而尚未写组，先补写组。
 */
final class KrSpirit400s8 {
    /** 脚本事件添加的精神标签前缀。 */
    static final String EVENT_TAG = "kr171g/";
    /** 开局精神的标签前缀。 */
    static final String OPENING_TAG = "kr_";

    private KrSpirit400s8() {}

    static void apply(int civId, String id, int days, boolean remove) {
        Civilization civ = CFG.game.getCiv(civId);
        String eventTag = EVENT_TAG + id;
        String openingTag = OPENING_TAG + id;
        List<CivBonus_GameData> hits = new ArrayList<CivBonus_GameData>();
        for (int i = 0; i < civ.getBonusesSize(); i++) {
            CivBonus_GameData bonus = civ.getBonus(i);
            if (bonus != null && (eventTag.equals(bonus.sTag) || openingTag.equals(bonus.sTag))) hits.add(bonus);
        }
        if (remove) {
            for (CivBonus_GameData bonus : hits) SpiritRules.remove(civ, bonus);
            mark(civId, id, 0.0);
            return;
        }
        if (!hits.isEmpty()) {
            int keep = 0;
            for (int i = 1; i < hits.size(); i++) {
                if (remainingTurns(hits.get(i)) > remainingTurns(hits.get(keep))) keep = i;
            }
            refresh(hits.get(keep), days);
            for (int i = hits.size() - 1; i >= 0; i--) {
                if (i != keep) SpiritRules.remove(civ, hits.get(i));
            }
            mark(civId, id, 1.0);
            return;
        }
        List<?> def = definition(id);
        if (def == null) {
            SystemEvents.log("KR 民族精神定义缺失，未添加：" + id + "（" + civ.getCivTag() + "）");
            return;
        }
        Map<?, ?> value = (Map<?, ?>) def.get(1);
        String group = group(def);
        if (!group.isEmpty()) tagGroup(civ, group, id);
        CivBonus_GameData bonus = new CivBonus_GameData();
        bonus.BONUS_TYPE = CivBonus_Type.BONUS;
        bonus.sTag = eventTag;
        bonus.sName = Kr398g.s(def, 0);
        bonus.sDescription = bonus.sName;
        bonus.sIconName = "";
        bonus.iTurnsLeft = days > 0 ? 1 + (days - 1) / 3 : 0;
        bonus.iEndYear = 0;
        bonus.systemStability = Kr398g.f(value, "stability");
        bonus.systemWarSupport = Kr398g.f(value, "support");
        bonus.systemFactorySpeed = Kr398g.f(value, "construction");
        bonus.systemMilitaryOutput = Kr398g.f(value, "output");
        bonus.systemConsumerGoods = Kr398g.f(value, "goods");
        bonus.systemSupplyUse = Kr398g.f(value, "supply");
        bonus.systemTrainingSpeed = -Kr398g.f(value, "training");
        bonus.systemCapitulationLimit = Kr398g.f(value, "surrender");
        bonus.fModifier_AttackBonus = Kr398g.f(value, "attack");
        bonus.fModifier_DefenseBonus = Kr398g.f(value, "defense");
        bonus.fModifier_Research = Kr398g.f(value, "research");
        if (!group.isEmpty()) {
            bonus.systemSpiritGroup = group;
            bonus.systemSpiritRule = 3;
        }
        if (civ.addNewBonus(bonus)) mark(civId, id, 1.0);
    }

    /** 两种期限取先到者，均无限制才是永久。截止年含当年，三天一回合。 */
    private static long remainingTurns(CivBonus_GameData bonus) {
        long turns = Long.MAX_VALUE;
        if (bonus.iTurnsLeft > 0) {
            long elapsed = bonus.systemSpiritTickInitialized
                    ? Math.max(0L, (long) Game_Calendar.TURN_ID - bonus.systemSpiritTickTurn) : 0L;
            turns = Math.max(0L, bonus.iTurnsLeft - elapsed);
        }
        if (bonus.iEndYear <= 0) return turns;
        long days = 365L * ((long) bonus.iEndYear - Game_Calendar.currentYear) + 1 - Game_Calendar.currentDay;
        for (int month = Game_Calendar.currentMonth; month <= 12; month++) {
            days += Game_Calendar.getNumOfDaysInMonth(month);
        }
        return Math.min(turns, Math.max(0L, days + 2) / 3);
    }

    /** 已有同 id 精神的计时：天数为 0 不动；天数大于 0 只延长限时精神，永久的保持永久。 */
    static void refresh(CivBonus_GameData bonus, int days) {
        if (days <= 0) return;
        long rem = remainingTurns(bonus);
        if (rem == Long.MAX_VALUE) return;
        int newTurns = 1 + (days - 1) / 3;
        if (newTurns > rem && bonus.iEndYear > 0) bonus.iEndYear = 0;
        bonus.iTurnsLeft = (int) Math.min(Integer.MAX_VALUE, Math.max(rem, newTurns));
        bonus.systemSpiritTickTurn = Game_Calendar.TURN_ID;
        bonus.systemSpiritTickInitialized = true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void mark(int civId, String id, double value) {
        Kr398g.state(civId).values.put("idea/" + id, Double.valueOf(value));
    }

    private static List<?> definition(String id) {
        Map<?, ?> table = Kr398g.table("ideas");
        Object entry = table == null ? null : table.get(id);
        if (!(entry instanceof List)) return null;
        List<?> def = (List<?>) entry;
        return def.size() >= 2 && def.get(1) instanceof Map ? def : null;
    }

    /** 定义里的可选分组（存在于条目第二项的 "group"），没有返回空串。 */
    static String group(List<?> def) {
        if (def == null || def.size() < 2 || !(def.get(1) instanceof Map)) return "";
        Object group = ((Map<?, ?>) def.get(1)).get("group");
        return group instanceof String ? ((String) group).trim() : "";
    }

    /** 已有精神的 tag（kr171g/ 或 kr_ 前缀）对应的 id，其它标签返回 null。 */
    static String idOf(String tag) {
        if (tag == null) return null;
        if (tag.startsWith(EVENT_TAG)) return tag.substring(EVENT_TAG.length());
        if (tag.startsWith(OPENING_TAG)) return tag.substring(OPENING_TAG.length());
        return null;
    }

    private static void tagGroup(Civilization civ, String group, String id) {
        for (int i = 0; i < civ.getBonusesSize(); i++) {
            CivBonus_GameData old = civ.getBonus(i);
            if (old == null) continue;
            String other = idOf(old.sTag);
            if (other == null || other.equals(id)) continue;
            if (old.systemSpiritGroup != null && !old.systemSpiritGroup.trim().isEmpty()) continue;
            if (group.equals(group(definition(other)))) old.systemSpiritGroup = group;
        }
    }
}
