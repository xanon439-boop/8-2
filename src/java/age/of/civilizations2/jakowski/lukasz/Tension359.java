package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * v359c：世界紧张度按钢铁雄心4的规则计算。
 *
 *  升高（记在造成它的国家名下）：
 *   - 宣战：有宣称 7 点、无宣称（剧本强制等）10 点，乘目标国规模系数（0.4～1.6，按省份数）；
 *   - 完成战争宣称：1 点 × 目标国规模系数（v359d 由 2 调为 1）；
 *   - 起义 / 叛军独立引起的宣战按内战 0.2 倍（v359d）；
 *   - 和约中吞并：每个省 0.5 点；扶植傀儡：傀儡每个省 0.3 点（约等于钢铁雄心4每州 2 / 1.25 点）；
 *   - 国策、事件、决议：按它们写的数值立即生效（不再每回合最多 2 点慢慢挪）。
 *  降低：
 *   - 签订和约：−2 点；
 *   - 国策、事件、决议里的降低效果。
 *  回落（钢铁雄心4的逐条衰减）：
 *   - 每一条来源每天向 0 回落 0.005 点（约每年 1.8 点），降低效果的影响同样会慢慢消失；
 *   - 造成紧张度的国家正在打仗时，它名下的紧张度不回落。
 *  去掉（钢铁雄心4没有）：工业事件改紧张度、和平时期 24% 上限、每回合涨幅上限、宣称开始时的紧张度。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Tension359 {
    private Tension359() {}

    static final float DECAY_PER_DAY = 0.005f;
    static final float WAR_CB = 7f, WAR_NO_CB = 10f;
    static final float CLAIM_DONE = 1f; // v359d：2 → 1，避免与电脑造宣称形成循环把紧张度过早推满
    static final float CIVIL_WAR = 0.2f; // 钢铁雄心4 TENSION_CIVIL_WAR_IMPACT

    /** 起义 / 叛军独立造成的宣战，按内战 0.2 倍计。 */
    private static boolean civil;
    static final float PEACE = -2f;
    static final float ANNEX_PER_PROVINCE = 0.5f, PUPPET_PER_PROVINCE = 0.3f;

    private static Map<Integer, Float> gen(TensionBalance$Snapshot s) {
        if (s.gen359 == null) {
            s.gen359 = new HashMap();
            // 旧存档：已有紧张度没有来源记录，记为“全球”，按规则回落；新开局前几回合的剧本初始值不回落
            if (Game_Calendar.TURN_ID > 3 && s.value > 0f) s.gen359.put(0, s.value);
        }
        return s.gen359;
    }

    /** 当前行动的国家（决议 / 国策由谁执行）；拿不到时记为全球。 */
    private static int actor() {
        try {
            Civilization c = CFG.game.getCurrentCiv();
            return c != null && c.getCivID() > 0 ? c.getCivID() : 0;
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /** 起义里的宣战：代替 Game.declareWar，期间按内战计紧张度。 */
    static void civilDeclare(Game g, int a, int b, boolean flag) {
        boolean prev = civil;
        civil = true;
        try {
            g.declareWar(a, b, flag);
        } finally {
            civil = prev;
        }
    }

    /** 剧本目标结算（国策 / 事件）：把实际变化记到执行国名下，之后按规则回落。 */
    static void script(TensionBalance$Snapshot s) {
        if (s == null) return;
        float before = s.value;
        TensionBalance.applyScript(s);
        credit(s, actor(), s.value - before);
    }


    private static void credit(TensionBalance$Snapshot s, int civ, float applied) {
        if (applied == 0f) return;
        Map<Integer, Float> m = gen(s);
        Float old = m.get(civ);
        float v = (old == null ? 0f : old) + applied;
        if (Math.abs(v) < 1e-4f) m.remove(civ);
        else m.put(civ, v);
    }

    private static boolean ok(float f) {
        return !Float.isNaN(f) && !Float.isInfinite(f);
    }

    static float size(int civ) {
        try {
            int p = CFG.game.getCiv(civ).getNumOfProvinces();
            return (float) Math.max(0.4, Math.min(1.6, Math.sqrt(p / 20.0)));
        } catch (RuntimeException ex) {
            return 1f;
        }
    }

    /** 国策 / 决议 / 其他直接加减（原 TensionBalance.add）。 */
    static void add(float d) {
        if (!ok(d) || d == 0f) return;
        TensionBalance$Snapshot s = TensionBalance.ledger();
        if (s == null) return;
        float a = TensionBalance.apply(s, d);
        s.activity += a;
        if (a > 0) s.positiveActivity += a;
        else s.negativeActivity -= a;
        credit(s, actor(), a);
    }

    /** 宣战（原 TensionBalance.war）：a 向 b 宣战。 */
    static void war(int a, int b) {
        TensionBalance$Snapshot s = TensionBalance.ledger();
        if (s == null || a == b || !FrontlineRules.valid(a) || !FrontlineRules.valid(b)) return;
        if (s.chargedPairs == null) s.chargedPairs = new java.util.HashSet();
        long key = ((long) a << 32) | (b & 0xffffffffL);
        if (!s.chargedPairs.add(Long.valueOf(key))) return;
        boolean noCb;
        try {
            noCb = WarDiplomacyRules.isBypassingClaim();
        } catch (RuntimeException ex) {
            noCb = false;
        }
        float amount = (noCb ? WAR_NO_CB : WAR_CB) * size(b);
        if (civil) amount *= CIVIL_WAR;
        float applied = TensionBalance.apply(s, amount);
        s.wars += applied;
        credit(s, a, applied);
    }

    /** 战争宣称完成。 */
    static void claimDone(int claimer, int target) {
        TensionBalance$Snapshot s = TensionBalance.ledger();
        if (s == null) return;
        float applied = TensionBalance.apply(s, CLAIM_DONE * size(target));
        s.claims += applied;
        credit(s, claimer, applied);
    }

    /** 和约（原 TensionBalance.peace）。 */
    static void peace() {
        TensionBalance$Snapshot s = TensionBalance.ledger();
        if (s == null) return;
        float applied = TensionBalance.apply(s, PEACE);
        s.peace += applied;
        credit(s, 0, applied);
    }

    /** 和约生效时：吞并与扶植傀儡产生紧张度。 */
    static void treaty(PeaceTreaty_GameData d) {
        try {
            if (d == null) return;
            TensionBalance$Snapshot s = TensionBalance.ledger();
            if (s == null) return;
            charge(s, d.lCivsDemands_Aggressors);
            charge(s, d.lCivsDemands_Defenders);
        } catch (RuntimeException ex) {
            // 不影响和约
        }
    }

    private static void charge(TensionBalance$Snapshot s, List list) {
        if (list == null) return;
        for (Object o : list) {
            if (!(o instanceof PeaceTreaty_Demands)) continue;
            PeaceTreaty_Demands dm = (PeaceTreaty_Demands) o;
            float amount = 0f;
            if (dm.lDemands != null) amount += ANNEX_PER_PROVINCE * dm.lDemands.size();
            if (dm.lWillVassalizeCivsID != null) {
                for (Object v : dm.lWillVassalizeCivsID) {
                    try {
                        int civ = ((Integer) v).intValue();
                        amount += PUPPET_PER_PROVINCE * CFG.game.getCiv(civ).getNumOfProvinces();
                    } catch (RuntimeException ex) {
                        // 跳过
                    }
                }
            }
            if (amount <= 0f) continue;
            float applied = TensionBalance.apply(s, amount);
            s.activity += applied;
            credit(s, dm.iCivID, applied);
        }
    }

    /** 每回合结算（原 TensionBalance.advance）：逐条回落，然后结算剧本目标。 */
    static void advance() {
        TensionBalance$Snapshot s = TensionBalance.ledger();
        if (s == null || s.settled == s.turn) return;
        WorldTension.lastTurn = s.turn;
        s.settled = s.turn;
        int days = 6;
        try {
            if (CFG.gameAges != null) days = Math.max(1, CFG.gameAges.getAge_TurnDays(Game_Calendar.CURRENT_AGEID));
        } catch (RuntimeException ex) {
            days = 6;
        }
        decay(s, DECAY_PER_DAY * days);
        script(s);
    }

    private static void decay(TensionBalance$Snapshot s, float step) {
        Map<Integer, Float> m = gen(s);
        Iterator<Map.Entry<Integer, Float>> it = m.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Float> e = it.next();
            int civ = e.getKey();
            float amt = e.getValue();
            if (civ > 0 && atWar(civ)) continue;
            float target = amt > 0 ? Math.max(0f, amt - step) : Math.min(0f, amt + step);
            float applied = TensionBalance.apply(s, target - amt);
            s.decay += applied;
            float left = amt + applied;
            if (Math.abs(left) < 1e-4f) it.remove();
            else e.setValue(left);
        }
    }

    private static boolean atWar(int civ) {
        try {
            Civilization c = CFG.game.getCiv(civ);
            return c != null && c.getNumOfProvinces() > 0 && c.isAtWar();
        } catch (RuntimeException ex) {
            return false;
        }
    }
}
