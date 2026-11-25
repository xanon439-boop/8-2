package age.of.civilizations2.jakowski.lukasz;

/** v328: 玩家舰队返港后（未修满 100%）也能直接接任务，像 HOI4 一样：不够状态就在港内整修，恢复后自动出港。 */
final class Naval328 {
    private Naval328() {}

    /** 原规则拒绝时的补充放行：仅玩家国家，仅“返港航程”中的舰队。 */
    static boolean extra(NavalRules$SavedState s, NavalRules$Fleet f, int pos, int civ) {
        try {
            if (s == null || f == null || f.total() <= 0 || pos < 0) return false;
            if (CountryControl.player(civ) < 0) return false;
            SeaMap$Voyage v = SeaMap.trip(s, f);
            if (v == null || !v.home) return false;
            if (SeaMap.port(pos, civ)) return true;                       // 在本国港口：整修中也可接令
            return SeaMap.sea(pos) && SeaBattle.status(f).org > 0;         // 返港途中：可改派
        } catch (Throwable t) {
            return false;
        }
    }

    /** 说清楚为什么不能接令。 */
    static String why(int civ, NavalRules$Fleet f, int pos) {
        try {
            if (f == null || f.total() <= 0) return "舰队没有舰船";
            if (pos < 0) return "找不到舰队位置";
            int org = SeaBattle.status(f).org;
            if (SeaMap.sea(pos)) {
                if (org <= 0) return "组织度为 0 · 先返港整修";
                return "正在执行其他行动 · 稍后再派";
            }
            if (!SeaMap.port(pos, civ)) return "停在非本国港口 · 先驶回本国港口";
            return "港内未编成舰队 · 先在海军面板出航";
        } catch (Throwable t) {
            return "当前无法接令";
        }
    }
}
