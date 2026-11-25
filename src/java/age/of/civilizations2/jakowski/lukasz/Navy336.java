package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * v336：电脑海军。
 *  1. 掩护自己的登陆：开战后，电脑每个登陆计划的登陆海域制海权不到 60% 时，
 *     派可用舰队去该海域警戒（区域警戒任务，贸易 AI 不会再抢走）；每个登陆点最多 3 支舰队。
 *     原来没有任何逻辑把舰队派去支援登陆，登陆计划常常一直“等待制海权”。
 *  2. 预备舰出港编队按舰种比例抽取（原来先抽光驱逐舰再抽别的，主力舰总是最后才出港）。
 */
final class Navy336 {
    private Navy336() {}

    /** NavalRules.aiManage 中、MaritimePlans.defend 之前调用。 */
    static void support(int civ, NavalRules$SavedState s) {
        try {
            if (s == null || CountryControl.player(civ) >= 0) return;
            Civilization c = CFG.game.getCiv(civ);
            if (c == null || !c.isAtWar() || !DivisionRuntime.active(civ)) return;
            DivisionModel$State st = DivisionRuntime.state(civ);
            if (st == null || st.battlePlans == null) return;
            for (Object o : new ArrayList<Object>(st.battlePlans)) {
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                if (p == null || !p.aiLanding || !(p.enabled || p.launched)) continue;
                int beach = MaritimePlans.beach(p);
                if (beach < 0) continue;
                int zone = NavalRules.zoneOf(beach);
                if (zone < 0) continue;
                double sup = NavalRules.supremacy(civ, zone);
                if (sup >= 0.6) continue;
                cover(civ, s, beach, zone);
            }
        } catch (Throwable t) {
            // 失败不影响其他海军逻辑
        }
    }

    private static boolean guarding(NavalRules$Fleet f, int zone) {
        SeaAreas$Task t = SeaBattle.status(f).area;
        if (t == null || t.job != 1 || t.cells == null) return false;
        for (int cell : t.cells) if (NavalRules.zoneOf(cell) == zone) return true;
        return false;
    }

    private static void cover(int civ, NavalRules$SavedState s, int beach, int zone) {
        Set present = SeaAreas.present(s);
        if (present == null) return;
        int already = 0;
        List<NavalRules$Fleet> free = new ArrayList<NavalRules$Fleet>();
        for (Object o : present) {
            NavalRules$Fleet f = (NavalRules$Fleet) o;
            if (f == null || f.total() <= 0) continue;
            if (guarding(f, zone)) { already++; continue; }
            SeaAreas$Task t = SeaBattle.status(f).area;
            boolean commercial = t != null && t.tradeStationUntil > 0;
            if (SeaAreas.tasked(f) && !commercial) continue;
            if (!SeaAreas.willing(f)) continue;
            int pos = SeaMap.fleetPosition(s, f);
            if (!SeaAreas.ready(s, f, pos)) continue;
            free.add(f);
        }
        if (already >= 3 || free.isEmpty()) return;
        // 先派最大的舰队
        java.util.Collections.sort(free, new java.util.Comparator<NavalRules$Fleet>() {
            public int compare(NavalRules$Fleet a, NavalRules$Fleet b) { return b.total() - a.total(); }
        });
        int send = Math.min(free.size(), already == 0 ? 2 : 1);
        for (int i = 0; i < send; i++) {
            NavalRules$Fleet f = free.get(i);
            int pos = SeaMap.fleetPosition(s, f);
            SeaAreas$Task task = new SeaAreas$Task(new int[] {beach}, 1);
            SeaAreas.start(s, f, task, new int[] {pos}, civ);
            SeaAreas.updateRole(f, task, pos);
        }
    }

    /** 取代 CampaignFix.allocate：从预备舰中按舰种比例抽出 quota 艘编成一支舰队。 */
    static void allocate(int[] reserve, int[] ships) {
        int total = 0;
        for (int v : reserve) total += Math.max(0, v);
        int quota = total;
        if (CampaignFix.directions > 1) quota = (int) Math.ceil((double) total / CampaignFix.directions);
        if (quota <= 0) return;
        int taken = 0;
        for (int k = 0; k < reserve.length && k < ships.length; k++) {
            int n = total == 0 ? 0 : (int) Math.floor((double) Math.max(0, reserve[k]) * quota / total);
            ships[k] = n;
            reserve[k] -= n;
            taken += n;
        }
        // 取整剩下的名额按库存多少补齐
        while (taken < quota) {
            int best = -1;
            for (int k = 0; k < reserve.length && k < ships.length; k++) {
                if (reserve[k] > 0 && (best < 0 || reserve[k] > reserve[best])) best = k;
            }
            if (best < 0) break;
            ships[best]++;
            reserve[best]--;
            taken++;
        }
    }
}
