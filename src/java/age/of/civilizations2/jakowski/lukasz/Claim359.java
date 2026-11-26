package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.Set;

/**
 * v359：制造战争宣称会被发现（参照钢铁雄心4的“正当化战争目标”）。
 *  - 宣称制造中：每个宣称每回合让世界紧张度 +0.05；完成时再 +0.8。
 *  - 被察觉：约七成宣称会在制造途中某一回合被目标国察觉（由宣称本身决定，存读档后结果不变）：
 *      目标国对宣称国关系 −15，宣称国对目标国 −5，世界紧张度 +0.5；
 *      目标国的盟友（同一同盟）对宣称国关系 −5。
 *    其余三成直到完成才被发现（原有的“已完成对我国的战争宣称”警告）。
 *  - 涉及玩家时写进“世界新闻”：目标是我国 → 提前预警；宣称国是我国 → 告知已被察觉。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Claim359 {
    private Claim359() {}

    static final float PER_TURN = 0.05f;
    static final float ON_FOUND = 0.5f;
    static final float ON_DONE = 0.8f;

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
            if (at > 0 && c.progressTurns >= at) DONE.add(id(c) + ":found");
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
                    WorldTension.add(PER_TURN);
                    int at = foundAt(c);
                    if (at > 0 && c.progressTurns == at && DONE.add(id + ":found")) found(c);
                } else if (DONE.add(id + ":done")) {
                    WorldTension.add(ON_DONE);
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

    private static void found(WarDiplomacyRules$ClaimState c) {
        Game g = CFG.game;
        rel(g, c.target, c.claimer, -15f);
        rel(g, c.claimer, c.target, -5f);
        WorldTension.add(ON_FOUND);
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
