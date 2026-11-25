package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * v337：海战改为钢铁雄心4 式的连续交战。
 *  - 一回合 6 天，海战按天结算，最多打 6 天；每天按剩余舰船重新计算火力；
 *  - 阵位：舰船数超过对手 1.5 倍时，多出来的舰船挤不进阵列，火力按比例下降（最低 70%）；
 *  - 反潜：潜艇的火力会被对方驱逐舰压制，每 2 艘潜艇对应 1 艘驱逐舰即压满，潜艇火力最多降 65%；
 *  - 脱离战斗：每天结束时，组织度 ≤ 10% 的舰队（玩家和电脑都算）、耐久 < 35% 的电脑舰队、接敌规则为“规避”的舰队
 *    尝试脱离，成功率随驱逐/巡洋比例提高（舰队越轻越容易跑掉）；成功后当天起不再挨打；
 *  - 主力舰的掩护（每艘战列舰配 3 艘驱逐/巡洋，被打中的机会降到 1/4）沿用 v300；
 *  - 每艘舰船单独记录耐久和组织度，沿用原有数据（舰队卡片里已显示“最低舰体”）。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Battle337 {
    private Battle337() {}

    static final int DAYS = 6;
    /** 每天的打击强度（相对原来一回合一轮）。 */
    static final double DAY = 1.0 / 3.0;

    /** SeaBattle.round 中取代 NavalEngagement.begin 之后的结算。 */
    static void resolve(NavalRules$SeaZone zone, List contacts, Map pairs) {
        NavalEngagement.begin(zone, pairs);
        Map<SeaBattle$Contact, Integer> lost = new IdentityHashMap<SeaBattle$Contact, Integer>();
        Map<SeaBattle$Contact, Integer> left = new IdentityHashMap<SeaBattle$Contact, Integer>();
        Map<SeaBattle$Contact, Boolean> hurt = new IdentityHashMap<SeaBattle$Contact, Boolean>();
        int days = 0;
        try {
            for (int day = 1; day <= DAYS; day++) {
                for (Object o : contacts) {
                    SeaBattle$Contact c = (SeaBattle$Contact) o;
                    c.damage = 0.0;
                    if (!left.containsKey(c) && c.fleet.total() > 0) c.power = SeaBattle.power(c.civ, c.fleet);
                }
                boolean fought = false;
                for (Object o : pairs.entrySet()) {
                    Map.Entry e = (Map.Entry) o;
                    SeaBattle$Contact a = (SeaBattle$Contact) e.getKey();
                    if (left.containsKey(a) || a.fleet.total() <= 0) continue;
                    List<SeaBattle$Contact> live = new ArrayList<SeaBattle$Contact>();
                    int enemyShips = 0;
                    for (Object t : (List) e.getValue()) {
                        SeaBattle$Contact tc = (SeaBattle$Contact) t;
                        if (left.containsKey(tc) || tc.fleet.total() <= 0) continue;
                        live.add(tc);
                        enemyShips += tc.fleet.total();
                    }
                    if (live.isEmpty()) continue;
                    double f = NavalEngagement.fire(a) * positioning(a.fleet.total(), enemyShips);
                    for (SeaBattle$Contact tc : live) {
                        tc.damage += f * asw(a.fleet, tc.fleet) / live.size();
                    }
                    fought = true;
                }
                if (!fought) break;
                days = day;
                for (Object o : contacts) {
                    SeaBattle$Contact c = (SeaBattle$Contact) o;
                    if (left.containsKey(c) || c.damage <= 0.0 || c.fleet.total() <= 0) continue;
                    double x = Math.min(3.0, c.damage / Math.max(0.01, c.power)) * DAY;
                    int k = SeaBattle.hit(c.fleet, x);
                    hurt.put(c, Boolean.TRUE);
                    Integer old = lost.get(c);
                    lost.put(c, (old == null ? 0 : old) + k);
                    if (c.fleet.total() <= 0) left.put(c, day);
                }
                for (Object o : contacts) {
                    SeaBattle$Contact c = (SeaBattle$Contact) o;
                    if (left.containsKey(c) || !hurt.containsKey(c) || c.fleet.total() <= 0) continue;
                    if (disengage(c)) left.put(c, day);
                }
            }
        } catch (RuntimeException ex) {
            // 结算中途出错时保留已经发生的损失
        }
        report(zone, contacts, lost, left, hurt, days);
        NavalEngagement.finish();
    }

    /** 舰船数超过对手 1.5 倍时火力下降，最低 70%。 */
    static double positioning(int own, int enemy) {
        if (own <= 0 || enemy <= 0) return 1.0;
        double r = 1.5 * enemy / own;
        if (r >= 1.0) return 1.0;
        return Math.max(0.7, Math.sqrt(r));
    }

    /** 潜艇火力被对方驱逐舰压制。 */
    static double asw(NavalRules$Fleet att, NavalRules$Fleet def) {
        int[] s = att.ships;
        if (s == null || s.length < 4 || s[3] <= 0) return 1.0;
        double total = 0, sub = 0;
        for (int k = 0; k < 4; k++) {
            double p = s[k] * NavalRules.SHIP_POWER[k];
            total += p;
            if (k == 3) sub = p;
        }
        if (total <= 0) return 1.0;
        int dd = def.ships == null ? 0 : def.ships[0];
        double cover = Math.min(1.0, dd / Math.max(1.0, s[3] / 2.0));
        double subFactor = 1.0 - 0.65 * cover;
        return (total - sub + sub * subFactor) / total;
    }

    private static boolean disengage(SeaBattle$Contact c) {
        SeaBattle$Status st = SeaBattle.status(c.fleet);
        boolean ai = CountryControl.player(c.civ) < 0;
        boolean want = st.org <= 10 || st.engagement == 1 || (ai && SeaBattle.integrity(c.fleet) < 35);
        if (!want) return false;
        int[] s = c.fleet.ships;
        int total = Math.max(1, c.fleet.total());
        double light = s == null ? 0 : (s[0] + s[1] + (s.length > 3 ? s[3] : 0)) / (double) total;
        double chance = 0.30 + 0.50 * light + (st.org <= 0 ? 0.15 : 0.0);
        return SeaBattle.dice.nextDouble() < Math.min(0.95, chance);
    }

    private static void report(NavalRules$SeaZone zone, List contacts, Map<SeaBattle$Contact, Integer> lost,
                               Map<SeaBattle$Contact, Integer> left, Map<SeaBattle$Contact, Boolean> hurt, int days) {
        StringBuilder sb = new StringBuilder();
        boolean player = false;
        for (Object o : contacts) {
            SeaBattle$Contact c = (SeaBattle$Contact) o;
            if (!hurt.containsKey(c)) continue;
            int k = lost.get(c) == null ? 0 : lost.get(c);
            try {
                NavalEngagement.hit(c, k);
            } catch (RuntimeException ex) {
                // 战报统计失败不影响结算
            }
            NavalRules$SavedState s = NavalRules.state(c.civ);
            NavalRules$Fleet f = c.fleet;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(CFG.game.getCiv(c.civ).getCivName()).append(" 损 ").append(k).append(" 艘");
            if (f.total() == 0) {
                if (s.fleets.get(Integer.valueOf(c.slot)) == f) s.fleets.remove(Integer.valueOf(c.slot));
                SeaMap$Voyage v = SeaMap.trip(s, f);
                if (v != null) s.voyages.remove(v);
            } else {
                Integer d = left.get(c);
                if (d != null) sb.append(" 第").append(d).append("天脱离");
                SeaMap$Voyage v = SeaMap.trip(s, f);
                boolean home = v != null && v.home;
                if (CountryControl.player(c.civ) < 0 && SeaBattle.integrity(f) < 35 && !home
                        && SeaBattle.retreat(c.civ, c.slot, f)) {
                    sb.append(" 主动撤离");
                } else if (!home && SeaBattle.withdrawBroken(c.civ, c.slot, f)) {
                    sb.append(" 有舰返港");
                } else if (SeaBattle.status(f).org == 0) {
                    sb.append(" 等待返港航线");
                }
            }
            if (CountryControl.player(c.civ) >= 0) player = true;
        }
        if (player && sb.length() > 0) {
            sb.append(" · 激战 ").append(Math.max(1, days)).append(" 天");
            NavalRules.LOGS.add(0, new NavalRules$BattleLog(PhaseClock.turn(), zone.id, zone.name, sb.toString()));
            while (NavalRules.LOGS.size() > 60) NavalRules.LOGS.remove(NavalRules.LOGS.size() - 1);
        }
    }
}
