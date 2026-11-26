package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v356：政党系统向钢铁雄心4看齐（不加任何数值加成，只影响政局和外交行为）。
 *
 *  - 意识形态影响外交态度：电脑判断是否接受结盟 / 通行权 / 互不侵犯 / 保障请求 / 参战邀请，
 *    以及挑选友好国家和对手时，执政路线相同视为关系 +20，不同视为 −10（只影响判断，不改实际关系值）。
 *  - 世界新闻：玩家的邻国、盟友、敌国、傀儡 / 宗主和师数前 8 的大国发生换届、内战爆发 / 结束、
 *    被变为傀儡时，消息栏出“世界新闻”，点开看最近的政局变化。
 *  - 傀儡跟随宗主路线：一个国家变成傀儡时，如果它有和宗主执政路线相同的政党，该党支持率提到至少 50% 并上台。
 *  - 内战选边：电脑派志愿军、送租借时，别国内战中与自己执政路线相同的一方优先，关系门槛放宽。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Politics356 {
    private Politics356() {}

    // ------------------------------------------------------------------ 执政路线

    static PartyPolitics$State state(int civ) {
        try {
            return PartyPolitics.existing(CFG.game.getCiv(civ));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 执政党的路线编号；没有政党数据时用原版意识形态编号（加 1000 以免和路线编号混淆）。 */
    static int line(int civ) {
        try {
            PartyPolitics$State st = state(civ);
            if (st != null) {
                int i = PartyPolitics.incumbent(st);
                PartyPolitics$Party p = i >= 0 ? PartyPolitics.party(st, i) : null;
                if (p != null) return p.slot;
            }
            return 1000 + CFG.game.getCiv(civ).getIdeologyID();
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    static boolean same(int a, int b) {
        int x = line(a), y = line(b);
        return x >= 0 && x == y;
    }

    /** AI_Style 里电脑外交判断用的“关系”：实际关系 + 意识形态修正。 */
    static float relation(Game g, int a, int b) {
        float r = g.getCivRelation_OfCivB(a, b);
        try {
            if (a > 0 && b > 0 && a != b) r += same(a, b) ? 20f : -10f;
        } catch (RuntimeException ex) {
            // 忽略
        }
        return r;
    }

    static String partyName(int civ) {
        try {
            PartyPolitics$State st = state(civ);
            if (st == null) return null;
            int i = PartyPolitics.incumbent(st);
            return i >= 0 ? PartyPolitics.displayName(st, i) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 国家悬停用：执政党与支持率前三。 */
    static String summary(int civ) {
        try {
            PartyPolitics$State st = state(civ);
            if (st == null || st.parties == null || st.shares == null) return null;
            int inc = PartyPolitics.incumbent(st);
            List<Integer> idx = new ArrayList<Integer>();
            for (int i = 0; i < st.parties.length && i < st.shares.length; i++) idx.add(i);
            final int[] s = st.shares;
            java.util.Collections.sort(idx, (x, y) -> s[y] - s[x]);
            StringBuilder sb = new StringBuilder();
            if (inc >= 0) sb.append("执政 ").append(PartyPolitics.displayName(st, inc));
            for (int k = 0; k < idx.size() && k < 3; k++) {
                int i = idx.get(k);
                sb.append(k == 0 ? "\n支持率：" : " · ").append(PartyPolitics.displayName(st, i)).append(" ")
                        .append(PartyPolitics.percent(s[i]));
            }
            return sb.toString();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 内战

    /** civ 正处在内战里时返回对立方（政府的起义方，或起义方对应的政府），否则 0。 */
    static int civilWarOpponent(int civ) {
        Game g = CFG.game;
        try {
            PartyPolitics$State st = state(civ);
            if (st != null) {
                PartyGovernment$Ledger l = PartyGovernment.ledger(st);
                if (l != null && l.rebel > 0 && l.rebel != civ && alive(l.rebel) && g.getCivsAtWar(civ, l.rebel)) return l.rebel;
            }
            for (int gov = 1; gov < g.getCivsSize(); gov++) {
                if (gov == civ) continue;
                PartyPolitics$State s2 = state(gov);
                if (s2 == null) continue;
                PartyGovernment$Ledger l2 = PartyGovernment.ledger(s2);
                if (l2 != null && l2.rebel == civ && alive(gov) && g.getCivsAtWar(civ, gov)) return gov;
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return 0;
    }

    static boolean alive(int civ) {
        try {
            Civilization c = CFG.game.getCiv(civ);
            return c != null && c.getNumOfProvinces() > 0;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 每回合：新闻与傀儡路线

    static final class News {
        final int turn;
        final int civ;
        final String text;

        News(int turn, int civ, String text) {
            this.turn = turn;
            this.civ = civ;
            this.text = text;
        }
    }

    private static Object game;
    private static final Map<Integer, String> PARTY = new HashMap<Integer, String>();
    private static final Map<Integer, Integer> OVERLORD = new HashMap<Integer, Integer>();
    private static final Map<Integer, Integer> REBEL = new HashMap<Integer, Integer>();
    static final List<News> NEWS = new ArrayList<News>();
    static int seen;

    private static String name(int civ) {
        try {
            return CFG.game.getCiv(civ).getCivName();
        } catch (RuntimeException ex) {
            return "#" + civ;
        }
    }

    /** Dip345.advance（每回合）调用。 */
    static void tick(Game g) {
        boolean first = game != g;
        if (first) {
            game = g;
            PARTY.clear();
            OVERLORD.clear();
            REBEL.clear();
            NEWS.clear();
            seen = 0;
        }
        int turn = Game_Calendar.TURN_ID;
        for (int civ = 1; civ < g.getCivsSize(); civ++) {
            try {
                if (!alive(civ)) {
                    PARTY.remove(civ);
                    continue;
                }
                Civilization c = g.getCiv(civ);
                // 傀儡
                int p = c.getPuppetOfCivID();
                int over = p > 0 && p != civ ? p : 0;
                Integer was = OVERLORD.put(civ, over);
                if (!first && was != null && was.intValue() != over && over > 0) {
                    news(turn, civ, name(civ) + " 成为 " + name(over) + " 的傀儡");
                    alignPuppet(g, civ, over, turn);
                }
                // 换届
                String party = partyName(civ);
                String old = PARTY.put(civ, party == null ? "" : party);
                if (!first && old != null && party != null && !party.isEmpty() && !old.isEmpty() && !old.equals(party)) {
                    news(turn, civ, name(civ) + " 政权更替：" + old + " → " + party);
                }
                // 内战
                int opp = civilWarOpponent(civ);
                PartyPolitics$State st = state(civ);
                PartyGovernment$Ledger l = st == null ? null : PartyGovernment.ledger(st);
                boolean isGov = l != null && l.rebel > 0 && l.rebel == opp;
                Integer reb = REBEL.get(civ);
                if (isGov && (reb == null || reb.intValue() != opp)) {
                    REBEL.put(civ, opp);
                    if (!first) news(turn, civ, name(civ) + " 爆发内战：" + name(opp) + " 起兵反对政府");
                } else if (!isGov && reb != null && reb.intValue() > 0) {
                    REBEL.remove(civ);
                    int r = reb.intValue();
                    String end = alive(r) && !alive(civ) ? name(r) + " 赢得内战"
                            : !alive(r) ? "政府军赢得内战" : "内战停火，双方各自保留控制区";
                    news(turn, civ, name(civ) + " 内战结束：" + end);
                }
            } catch (RuntimeException ex) {
                // 跳过该国
            }
        }
        while (NEWS.size() > 40) {
            NEWS.remove(0);
            seen = Math.max(0, seen - 1);
        }
    }

    private static void news(int turn, int civ, String text) {
        if (!relevant(civ)) return;
        NEWS.add(new News(turn, civ, text));
    }

    /** 与玩家相关：邻国、盟友、敌国、宗主 / 傀儡、师数前 8 的大国。 */
    static boolean relevant(int civ) {
        int me = FrontRoster.country();
        if (me <= 0) return true;
        Game g = CFG.game;
        if (civ == me) return true;
        try {
            if (g.isAlly(me, civ) || g.getCivsAtWar(me, civ)) return true;
            int a = g.getCiv(civ).getPuppetOfCivID(), b = g.getCiv(me).getPuppetOfCivID();
            if (a == me || b == civ) return true;
            if (major(civ)) return true;
            Civilization c = g.getCiv(me);
            for (int i = 0; i < c.getNumOfProvinces(); i++) {
                Province p = g.getProvince(c.getProvinceID(i));
                if (p == null) continue;
                for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                    Province q = g.getProvince(p.getNeighboringProvinces(k));
                    if (q != null && q.getCivID() == civ) return true;
                }
            }
        } catch (RuntimeException ex) {
            return false;
        }
        return false;
    }

    private static int majorTurn = -1;
    private static final Set<Integer> MAJORS = new HashSet<Integer>();

    static boolean major(int civ) {
        if (majorTurn != Game_Calendar.TURN_ID) {
            majorTurn = Game_Calendar.TURN_ID;
            MAJORS.clear();
            List<int[]> list = new ArrayList<int[]>();
            for (int c = 1; c < CFG.game.getCivsSize(); c++) {
                try {
                    if (!alive(c) || !DivisionRuntime.active(c)) continue;
                    DivisionModel$State s = DivisionRuntime.state(c);
                    list.add(new int[] {c, s == null || s.divisions == null ? 0 : s.divisions.size()});
                } catch (RuntimeException ex) {
                    // 跳过
                }
            }
            java.util.Collections.sort(list, (x, y) -> y[1] - x[1]);
            for (int i = 0; i < list.size() && i < 8; i++) MAJORS.add(list.get(i)[0]);
        }
        return MAJORS.contains(civ);
    }

    /** 傀儡跟随宗主路线（钢铁雄心4：和会傀儡化时换成宗主的意识形态）。 */
    static void alignPuppet(Game g, int civ, int over, int turn) {
        int target = line(over);
        if (target < 0 || target >= 1000 || line(civ) == target) return;
        PartyPolitics$State st = state(civ);
        if (st == null || st.parties == null || st.shares == null) return;
        int pick = -1;
        for (int i = 0; i < st.parties.length && i < st.shares.length; i++) {
            PartyPolitics$Party p = PartyPolitics.party(st, i);
            if (p == null || p.slot != target) continue;
            if (pick < 0 || st.shares[i] > st.shares[pick]) pick = i;
        }
        if (pick < 0) return;
        PartyPolitics$Party party = PartyPolitics.party(st, pick);
        if (PartyPolitics.banned(st, pick)) PartyPolitics.repeal(st, pick);
        int[] s = st.shares.clone();
        if (s[pick] < 500) {
            int total = 0;
            for (int i = 0; i < s.length; i++) if (i != pick) total += s[i];
            int rest = 500;
            for (int i = 0; i < s.length; i++) {
                if (i == pick) continue;
                s[i] = total > 0 ? s[i] * rest / total : 0;
            }
            s[pick] = 500;
            int[] n = PartyPolitics.normalize(s);
            for (int j = 0; j < st.shares.length && j < n.length; j++) st.shares[j] = n[j];
        }
        try {
            PartyPolitics.write("party.take_office." + party.id, civ, 1.0);
        } catch (RuntimeException ex) {
            // 上台失败时只保留支持率变化
        }
        String now = partyName(civ);
        if (now != null) PARTY.put(civ, now);
        news(turn, civ, name(civ) + " 改由与宗主同路线的 " + (now != null ? now : party.name) + " 执政");
    }
}
