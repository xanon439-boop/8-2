package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.Set;

/**
 * v359：制造战争宣称会被发现（参照钢铁雄心4的“正当化战争目标”）。
 *  - v359c：紧张度按钢铁雄心4，只在宣称完成时增加（见 Tension359.claimDone）；察觉只影响关系。
 *  - 被察觉：约七成宣称会在制造途中某一回合被目标国察觉（由宣称本身决定，存读档后结果不变）：
 *      目标国对宣称国关系 −15，宣称国对目标国 −5；（v359d：之后每回合恢复 1 点 / 1/3 点，约 15 回合恢复完，随存档）
 *      目标国的盟友（同一同盟）对宣称国关系 −5。
 *    其余三成直到完成才被发现（原有的“已完成对我国的战争宣称”警告）。
 *  - 涉及玩家时写进“世界新闻”：目标是我国 → 提前预警；宣称国是我国 → 告知已被察觉。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Claim359 {
    private Claim359() {}


    /** 已处理过的事件（察觉 / 完成），每个宣称各一次。 */
    private static final Set<String> DONE = new HashSet<String>();
    private static Object session;
    private static int lastTurn = Integer.MIN_VALUE;

    private static String id(WarDiplomacyRules$ClaimState c) {
        return c.claimer + ":" + c.target + ":" + c.startTurn;
    }

    /** 换局 / 读档后的第一回合：已经发生过的察觉、完成只记下，不再重复结算。 */
    private static void seed() {
        DONE.clear();
        for (Object o : WarDiplomacyRules.CLAIMS.values()) {
            if (!(o instanceof WarDiplomacyRules$ClaimState)) continue;
            WarDiplomacyRules$ClaimState c = (WarDiplomacyRules$ClaimState) o;
            if (c.validUntilTurn >= 0) DONE.add(id(c) + ":done");
            int at = foundAt(c);
            if (at > 0 && c.progressTurns > at) DONE.add(id(c) + ":found");
        }
    }

    /** WarDiplomacyRules.advanceTurn 里（世界紧张度推进之后）每回合一次。 */
    static void tick() {
        try {
            Game g = CFG.game;
            int turn = Game_Calendar.TURN_ID;
            if (session != g || turn < lastTurn || turn > lastTurn + 1 || DONE.size() > 4000) {
                session = g;
                seed();
            }
            lastTurn = turn;
            recover(g);
            for (Object o : WarDiplomacyRules.CLAIMS.values()) {
                if (!(o instanceof WarDiplomacyRules$ClaimState)) continue;
                WarDiplomacyRules$ClaimState c = (WarDiplomacyRules$ClaimState) o;
                if (c.claimer <= 0 || c.target <= 0) continue;
                try {
                    if (g.getCivsAtWar(c.claimer, c.target)) continue;
                } catch (RuntimeException ex) {
                    continue;
                }
                String id = id(c);
                if (c.validUntilTurn < 0) {
                    int at = foundAt(c);
                    if (at > 0 && c.progressTurns == at && DONE.add(id + ":found")) found(c);
                } else if (DONE.add(id + ":done")) {
                    Tension359.claimDone(c.claimer, c.target);
                }
            }
        } catch (RuntimeException ex) {
            // 不影响回合推进
        }
    }

    /** 第几回合被察觉；0 = 制造途中不会被察觉。 */
    static int foundAt(WarDiplomacyRules$ClaimState c) {
        int h = ((c.claimer * 31 + c.target) * 31 + c.startTurn) * 0x9E3779B1;
        h ^= h >>> 15;
        h = Math.abs(h);
        if (h % 100 >= 70) return 0;
        int span = Math.max(1, c.requiredTurns - 1);
        return 1 + (h / 100) % span;
    }

    /** 察觉造成的关系惩罚：记在紧张度存档里，每回合恢复一点。 */
    private static java.util.HashMap penalties() {
        TensionBalance$Snapshot s = TensionBalance.ledger();
        if (s == null) return null;
        if (s.rel359 == null) s.rel359 = new java.util.HashMap();
        return s.rel359;
    }

    private static void recover(Game g) {
        java.util.HashMap m = penalties();
        if (m == null || m.isEmpty()) return;
        java.util.Iterator it = m.entrySet().iterator();
        while (it.hasNext()) {
            java.util.Map.Entry e = (java.util.Map.Entry) it.next();
            long key = ((Long) e.getKey()).longValue();
            float left = ((Float) e.getValue()).floatValue();
            int target = (int) (key >> 32), claimer = (int) key;
            float step = Math.min(1f, left);
            try {
                if (!g.getCivsAtWar(target, claimer)) {
                    rel(g, target, claimer, step);
                    rel(g, claimer, target, step / 3f);
                }
            } catch (RuntimeException ex) {
                // 忽略
            }
            left -= step;
            if (left <= 1e-3f) it.remove();
            else e.setValue(Float.valueOf(left));
        }
    }

    private static void found(WarDiplomacyRules$ClaimState c) {
        Game g = CFG.game;
        rel(g, c.target, c.claimer, -15f);
        rel(g, c.claimer, c.target, -5f);
        java.util.HashMap m = penalties();
        if (m != null) {
            Long k = Long.valueOf(((long) c.target << 32) | (c.claimer & 0xffffffffL));
            Object old = m.get(k);
            m.put(k, Float.valueOf((old == null ? 0f : ((Float) old).floatValue()) + 15f));
        }

        try {
            int ally = g.getCiv(c.target).getAllianceID();
            if (ally > 0) {
                for (int i = 1; i < g.getCivsSize(); i++) {
                    if (i == c.target || i == c.claimer) continue;
                    Civilization ci = g.getCiv(i);
                    if (ci != null && ci.getNumOfProvinces() > 0 && ci.getAllianceID() == ally) rel(g, i, c.claimer, -5f);
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        int me = FrontRoster.country();
        String claimer = name(c.claimer), target = name(c.target);
        String prog = "（进度 " + c.progressTurns + "/" + c.requiredTurns + " 回合）";
        if (me == c.target) news(c.target, "情报：" + claimer + " 正在对我国制造战争宣称" + prog + " · 对其关系 −15");
        else if (me == c.claimer) news(c.claimer, "我国对 " + target + " 的战争宣称已被察觉" + prog + " · " + target + " 对我国关系 −15");
    }

    private static void rel(Game g, int a, int b, float d) {
        try {
            float r = g.getCivRelation_OfCivB(a, b) + d;
            g.setCivRelation_OfCivB(a, b, Math.max(-100f, Math.min(100f, r)));
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    private static void news(int civ, String text) {
        try {
            Politics356.NEWS.add(new Politics356$News(Game_Calendar.TURN_ID, civ, text));
        } catch (RuntimeException ex) {
            FieldTouch.note(text);
        }
    }

    static String name(int civ) {
        try {
            return CFG.game.getCiv(civ).getCivName();
        } catch (RuntimeException ex) {
            return "#" + civ;
        }
    }
}
