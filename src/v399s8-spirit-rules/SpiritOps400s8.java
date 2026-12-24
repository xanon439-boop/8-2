package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v399s8：事件“移除民族精神”的按名/按标签删除。只用本类的静态方法，不碰任何存档字段。
 *
 * SpiritRules.removeName 整个方法换成对本类的一条静态调用：
 *  - 名称不带前缀：与原行为一致，按 sName 精确相等，同名全部删除（不 trim，空名无操作）；
 *  - 名称以 "tag:" 开头：按 sTag 精确匹配，同 tag 全部删除（"tag:" 后为空不匹配任何精神，避免误删无标签精神）；
 *  - 一条都没删到时写一行事件日志（SystemEvents.log），不弹窗。
 */
final class SpiritOps400s8 {
    /** 按标签删除的名称前缀。 */
    static final String TAG_PREFIX = "tag:";

    private SpiritOps400s8() {}

    static void removeName(Civilization civ, String name) {
        String key = SpiritRules.text(name);
        if (key.trim().isEmpty()) return;
        List<CivBonus_GameData> list = civ.civGameData.lBonuses;
        if (list == null) return;
        boolean byTag = key.startsWith(TAG_PREFIX);
        String tag = byTag ? key.substring(TAG_PREFIX.length()).trim() : null;
        int removed = 0;
        if (!byTag || !tag.isEmpty()) {
            for (CivBonus_GameData bonus : new ArrayList<CivBonus_GameData>(list)) {
                if (bonus == null || bonus.BONUS_TYPE != CivBonus_Type.BONUS) continue;
                boolean hit = byTag ? tag.equals(bonus.sTag) : key.equals(bonus.sName);
                if (!hit) continue;
                SpiritRules.remove(civ, bonus);
                removed++;
            }
        }
        if (removed == 0) {
            SystemEvents.log("移除民族精神未命中：" + key + "（" + civ.getCivTag() + "）");
        }
    }
}
