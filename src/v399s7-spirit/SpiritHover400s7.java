package age.of.civilizations2.jakowski.lukasz;

import java.util.Locale;

/**
 * v399s7：民族精神点按说明框（钢铁雄心4 风格）。只拼文案，不读写任何存档字段，不改 SpiritRules.detail。
 *
 * 版式（用游戏现有的着色语法 `#RRGGBB/文字%stop`，每行各带一个颜色，仍交给 CFG_Zetvl.wrapLineColorElementHover 换行排版）：
 *   标题（金 #D9B55A）/ 描述（灰 #BFBFBF）/ 分隔 /
 *   每行“修饰名 +x%”（好 #6FCF5F、坏 #E0574A；“越低越好”的项目符号反转）/ 分隔 /
 *   来源（systemSpiritSource，有才显示）/ 剩余：N 回合 / 截止年份：Y / 暂未生效（橙 #F0A030）。
 * 修饰名与数值格式沿用 SpiritRules.detail 的中文文案（人口增长、经济增长、税收、生产、科研、维护、进攻、防御、移动，
 * 数值一位小数加 %；系统修饰用“个百分点”或 %）。
 * 修复：军队维护修正 fModifier_MilitaryUpkeep 在 SpiritRules.detail 中因数组下标写死为 0 永远不显示，这里正确显示。
 */
final class SpiritHover400s7 {
    private SpiritHover400s7() {}

    static final String GOLD = "D9B55A";
    static final String GRAY = "BFBFBF";
    static final String GOOD = "6FCF5F";
    static final String BAD = "E0574A";
    static final String WARN = "F0A030";
    static final String RULE = "7A6A3E";
    /** 分隔线：ASCII 短横线，任何字体都有。 */
    static final String SEPARATOR = "--------------------------";

    // ------------------------------------------------------------------ 挂钩入口

    /** 替代 AdaptiveUi$SpiritIcon.buildElementHover。 */
    static void build(AdaptiveUi$SpiritIcon icon) {
        String text = icon.bonus == null ? "暂无民族精神" : text(icon.bonus);
        int width = Math.min(CFG.GAME_WIDTH - CFG.PADDING * 4, CFG.CIV_INFO_MENU_WIDTH * 2);
        icon.menuElementHover = CFG_Zetvl.wrapLineColorElementHover(text, width);
    }

    // ------------------------------------------------------------------ 文案

    private static void line(StringBuilder out, String color, String text) {
        if (out.length() > 0) out.append('\n');
        out.append('#').append(color).append('/').append(text).append("%stop");
    }

    /** 数值转显示：f 是小数（0.05 = 5%）；非有限数当 0。 */
    private static float finite(float v) {
        return v != v || Float.isInfinite(v) ? 0f : v;
    }

    /** 与 WarSupportRules.percent / IndustryRules.fmt 相同的“%.1f”格式（Locale.US），带正号。 */
    static String signed(float fraction, boolean points) {
        float v = finite(fraction) * 100f;
        String number = String.format(Locale.US, "%.1f", (double) v);
        return (v > 0f ? "+" : "") + number + (points ? " 个百分点" : "%");
    }

    /** 一行修饰：名称 + 空格 + 带符号数值，按好坏着色；lowerBetter 为“越低越好”（符号反转）。 */
    private static void modifier(StringBuilder out, String name, float value, boolean points, boolean lowerBetter) {
        value = finite(value);
        if (value == 0f) return;
        boolean good = lowerBetter ? value < 0f : value > 0f;
        line(out, good ? GOOD : BAD, name + " " + signed(value, points));
    }

    /** 修饰行（不含标题与描述），顺序与 SpiritRules.detail 相同；军队维护正确显示。 */
    static String modifiers(CivBonus_GameData b) {
        StringBuilder s = new StringBuilder();
        modifier(s, "人口增长", b.fModifier_PopGrowth, false, false);
        modifier(s, "经济增长", b.fModifier_EconomyGrowth, false, false);
        modifier(s, "税收", b.fModifier_IncomeTaxation, false, false);
        modifier(s, "生产", b.fModifier_IncomeProduction, false, false);
        modifier(s, "科研", b.fModifier_Research, false, false);
        modifier(s, "维护", b.fModifier_MilitaryUpkeep, false, true);
        modifier(s, "进攻", b.fModifier_AttackBonus, false, false);
        modifier(s, "防御", b.fModifier_DefenseBonus, false, false);
        modifier(s, "移动", b.fModifier_MovementPoints, false, false);
        modifier(s, "消费品系数", b.systemConsumerGoods, true, true);
        modifier(s, "工厂建造 / 改造", b.systemFactorySpeed, false, false);
        modifier(s, "军工装备产出", b.systemMilitaryOutput, false, false);
        modifier(s, "部队补给消耗", b.systemSupplyUse, false, true);
        modifier(s, "训练 / 征兵速度", b.systemTrainingSpeed, false, false);
        modifier(s, "战争支持度", b.systemWarSupport, true, false);
        modifier(s, "稳定度", b.systemStability, true, false);
        modifier(s, "资源出口上限", b.systemExportShare, true, false);
        modifier(s, "投降界限", b.systemCapitulationLimit, true, false);
        return s.toString();
    }

    /** CampaignRules.detail 追加的“持续倍率修正 / 生效条件 / 每回合”说明，灰色逐行追加。 */
    private static void campaign(StringBuilder out, CivBonus_GameData b) {
        String extra;
        try {
            extra = CampaignRules.detail("", b);
        } catch (Throwable ignored) {
            return;
        }
        if (extra == null) return;
        for (String part : extra.split("\n")) {
            String t = part.trim();
            if (!t.isEmpty()) line(out, GRAY, t);
        }
    }

    /** 完整说明框文案（含着色标记，行以 \n 分隔）。 */
    static String text(CivBonus_GameData b) {
        StringBuilder out = new StringBuilder();
        String name = SpiritIcons400s7.trim(b.sName);
        line(out, GOLD, name.isEmpty() ? "民族精神" : name);
        for (String part : SpiritIcons400s7.trim(b.sDescription).split("\n")) {
            String t = part.trim();
            if (!t.isEmpty()) line(out, GRAY, t);
        }
        StringBuilder mods = new StringBuilder(modifiers(b));
        campaign(mods, b);
        StringBuilder state = new StringBuilder();
        String source = SpiritIcons400s7.trim(b.systemSpiritSource);
        if (!source.isEmpty()) line(state, GRAY, "来源：" + source);
        if (b.iTurnsLeft > 0) line(state, GRAY, "剩余：" + b.iTurnsLeft + " 回合");
        if (b.iEndYear > 0) line(state, GRAY, "截止年份：" + b.iEndYear);
        if (b.systemSpiritInactive) line(state, WARN, "暂未生效");
        if (mods.length() > 0) {
            line(out, RULE, SEPARATOR);
            out.append('\n').append(mods);
        }
        if (state.length() > 0) {
            line(out, RULE, SEPARATOR);
            out.append('\n').append(state);
        }
        return out.toString();
    }
}
