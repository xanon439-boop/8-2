package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * v345：外交界面按钢铁雄心4整理。
 *
 *  左侧国家栏下半部分的“行动”列表（Menu_InGame_CivInfo_Stats_Actions）是唯一的外交行动入口：
 *  原版的宣战、宣称、改善关系、同盟、通行、互不侵犯、召唤参战、和谈之后，接着列出：
 *   - 派遣志愿军 / 指挥志愿军 / 召回志愿军
 *   - 租借法案（装备援助）、保障独立、原材料贸易（原“外交行动”按钮里的三项）
 *   - 派遣武官（新）：对方在打仗时，25 PP；可看到对方的精确情报，双方关系 +10；对方停战后武官自动回国
 *   - 禁运 / 解除禁运（新）：50 PP（发行版由 scripts/v399s3_trade/law.py 在 smali 上改为 50，此处与之保持一致）；双方不能互相买卖原料，双方关系 −20；盟友不能禁运
 *   - 支持政党（新）：50 PP，对同一国家每 6 回合一次；选对方的一个政党，支持率 +3%；
 *     不是执政党时双方关系 −5（干涉内政）
 *  每行：图标 + 名称 + 状态 / 花费；不能做的显示为红色，点一下说明原因（钢铁雄心4的灰色按钮 + 提示）。
 *  中间原来的“外交行动 ›”按钮改为“外交关系总览 ›”。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Dip345 {
    private Dip345() {}

    static final int ATTACHE_PP = 25;
    // 发行版 DEX 中禁运为 50 PP（扣 500 个十分位），本文件不参与构建，仅与实际保持一致。
    static final int EMBARGO_PP = 50;
    static final int PARTY_PP = 50;
    static final int PARTY_SHARE = 30; // 千分比：+3%
    static final int PARTY_COOLDOWN = 6;

    static int me() {
        try {
            return CFG.game.getPlayer(CFG.PLAYER_TURNID).getCivID();
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    static String name(int civ) {
        return Dept314.name(civ);
    }

    /** 写入时用：没有经济数据就建一份（只对存活的国家调用）。 */
    private static IndustryRules$Country country(int civ) {
        try {
            return civ > 0 ? Equipment.ensure(civ) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 只读：不新建经济数据（避免给亡国或无关国家建空数据，存档变大）。 */
    static IndustryRules$Country peek(int civ) {
        try {
            if (civ <= 0) return null;
            Civilization c = CFG.game.getCiv(civ);
            return c == null || c.civGameData == null ? null : c.civGameData.industry;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static boolean atWar(int civ) {
        try {
            return CFG.game.getCiv(civ).isAtWar();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static void relation(int a, int b, float delta) {
        try {
            Game g = CFG.game;
            g.setCivRelation_OfCivB(a, b, Math.max(-100f, Math.min(100f, g.getCivRelation_OfCivB(a, b) + delta)));
            g.setCivRelation_OfCivB(b, a, Math.max(-100f, Math.min(100f, g.getCivRelation_OfCivB(b, a) + delta)));
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    // ------------------------------------------------------------------ 武官 / 禁运 / 政党

    static boolean attache(int from, int to) {
        IndustryRules$Country c = peek(from);
        return c != null && c.attache345 != null && c.attache345.contains(Integer.valueOf(to));
    }

    static boolean embargoed(int a, int b) {
        IndustryRules$Country c = peek(a);
        return c != null && c.embargo345 != null && c.embargo345.contains(Integer.valueOf(b));
    }

    /** 两国之间有没有禁运（任一方宣布都算）。 */
    static boolean blocked(int a, int b) {
        return a != b && (embargoed(a, b) || embargoed(b, a));
    }

    /** CampaignTrade$Market.sellers 的过滤：去掉和买方有禁运的卖家。 */
    static List filter(int buyer, List sellers) {
        if (sellers == null || sellers.isEmpty()) return sellers;
        try {
            List out = null;
            for (int i = 0; i < sellers.size(); i++) {
                Object o = sellers.get(i);
                int s = o instanceof Integer ? ((Integer) o).intValue() : -1;
                if (s > 0 && blocked(buyer, s)) {
                    if (out == null) out = new ArrayList(sellers.subList(0, i));
                } else if (out != null) {
                    out.add(o);
                }
            }
            return out == null ? sellers : out;
        } catch (RuntimeException ex) {
            return sellers;
        }
    }

    /** 取代 Equipment.canLendLease（钢铁雄心4）：任何没有和本国交战、仍然存在的国家都可以接受租借法案。 */
    static boolean lend(int from, int to) {
        try {
            Game g = CFG.game;
            if (g == null || from == to || !FrontlineRules.valid(from) || !FrontlineRules.valid(to)) return false;
            if (g.getCiv(from).getNumOfProvinces() <= 0 || g.getCiv(to).getNumOfProvinces() <= 0) return false;
            return !g.getCivsAtWar(from, to);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** DiplomaticIntel.exact 的附加：派了武官就能看到精确情报。 */
    static boolean exact(int viewer, int target) {
        return attache(viewer, target);
    }

    private static int partyReady(int me, int t) {
        IndustryRules$Country c = peek(me);
        if (c == null || c.partyTurn345 == null) return 0;
        Object v = c.partyTurn345.get(Integer.valueOf(t));
        if (!(v instanceof Integer)) return 0;
        return Math.max(0, ((Integer) v).intValue() + PARTY_COOLDOWN - Game_Calendar.TURN_ID);
    }

    /** v346：政党不给任何加成。旧存档里已经加上的“执政路线”国家精神每回合检查并移除。 */
    static void partySpirits(Game g) {
        for (int civ = 1; civ < g.getCivsSize(); civ++) {
            try {
                Civilization c = g.getCiv(civ);
                if (c == null || c.civGameData == null || c.civGameData.lBonuses == null) continue;
                for (Object o : new ArrayList(c.civGameData.lBonuses)) {
                    if (o instanceof CivBonus_GameData && "party_government_190".equals(((CivBonus_GameData) o).sTag)) {
                        SpiritRules.remove(c, (CivBonus_GameData) o);
                    }
                }
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
    }

    /** 每回合（World340.tick）：对方停战后武官回国；结盟后禁运自动解除。 */
    static void advance(Game g) {
        partySpirits(g);
        try {
            for (int civ = 1; civ < g.getCivsSize(); civ++) {
                IndustryRules$Country c = peek(civ);
                if (c == null || c.embargo345 == null || c.embargo345.isEmpty()) continue;
                for (Object o : new ArrayList(c.embargo345)) {
                    if (g.isAlly(civ, ((Integer) o).intValue())) c.embargo345.remove(o);
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            for (int civ = 1; civ < g.getCivsSize(); civ++) {
                IndustryRules$Country c = peek(civ);
                if (c == null || c.attache345 == null || c.attache345.isEmpty()) continue;
                for (Object o : new ArrayList(c.attache345)) {
                    int t = ((Integer) o).intValue();
                    Civilization tc = g.getCiv(t);
                    if (tc == null || tc.getNumOfProvinces() <= 0 || !tc.isAtWar() || g.getCivsAtWar(civ, t)) {
                        c.attache345.remove(o);
                    }
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            Music358.tick(g);
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            Core357.tick(g);
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            Politics356.tick(g);
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            ai(g);
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            Ai355.tick(g);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    // ------------------------------------------------------------------ v354：电脑也会用新外交动作

    /** 电脑每 5 回合（按国家错开）考虑一次；保留 100 PP 给法案等，每次最多做一件事。 */
    static void ai(Game g) {
        int turn = Game_Calendar.TURN_ID;
        for (int civ = 1; civ < g.getCivsSize(); civ++) {
            try {
                if ((turn + civ) % 5 != 0) continue;
                if (CountryControl.player(civ) >= 0) continue;
                Civilization c = g.getCiv(civ);
                if (c == null || c.getNumOfProvinces() <= 0) continue;
                IndustryRules$Country k = peek(civ);
                if (k == null) continue;
                if (aiLiftEmbargo(g, civ, k)) continue;
                if (aiEmbargo(g, civ, k)) continue;
                if (aiAttache(g, civ, k)) continue;
                aiParty(g, civ);
            } catch (RuntimeException ex) {
                // 跳过该国
            }
        }
    }

    private static java.util.Set<Integer> neighbors(Game g, int a) {
        java.util.Set<Integer> out = new HashSet<Integer>();
        Civilization c = g.getCiv(a);
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            Province p = g.getProvince(c.getProvinceID(i));
            if (p == null) continue;
            for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                Province q = g.getProvince(p.getNeighboringProvinces(k));
                if (q != null && !q.getSeaProvince() && q.getCivID() > 0 && q.getCivID() != a) out.add(q.getCivID());
            }
        }
        return out;
    }

    private static boolean spare(int civ, int cost) {
        return PoliticalPower.get(civ) >= cost + 100 && PoliticalPower.canAfford(civ, cost);
    }

    private static boolean live(Game g, int t) {
        Civilization c = g.getCiv(t);
        return c != null && c.getNumOfProvinces() > 0;
    }

    /** 关系回到 −20 以上、对方也不再宣称本国时，免费解除禁运。 */
    private static boolean aiLiftEmbargo(Game g, int civ, IndustryRules$Country k) {
        if (k.embargo345 == null || k.embargo345.isEmpty()) return false;
        for (Object o : new ArrayList(k.embargo345)) {
            int t = ((Integer) o).intValue();
            if (!live(g, t) || g.getCivRelation_OfCivB(civ, t) > -20 && !WarDiplomacyRules.claimThreatsOn(civ).contains(t)) {
                k.embargo345.remove(o);
                invalidate(civ, t);
                return true;
            }
        }
        return false;
    }

    /** 对关系 ≤ −60、或对本国有宣称且关系为负的非盟友国家禁运（不对交战国，交战时本来就不能贸易）。 */
    private static boolean aiEmbargo(Game g, int civ, IndustryRules$Country k) {
        if (!spare(civ, EMBARGO_PP)) return false;
        int best = -1;
        float worst = 0;
        java.util.Set claims = WarDiplomacyRules.claimThreatsOn(civ);
        for (int t = 1; t < g.getCivsSize(); t++) {
            if (t == civ || !live(g, t) || g.isAlly(civ, t) || g.getCivsAtWar(civ, t) || embargoed(civ, t)) continue;
            float r = g.getCivRelation_OfCivB(civ, t);
            boolean claim = claims.contains(t) && r < 0;
            if (r > -60 && !claim) continue;
            float score = claim ? r - 40 : r;
            if (best < 0 || score < worst) {
                best = t;
                worst = score;
            }
        }
        if (best < 0 || !PoliticalPower.spend(civ, EMBARGO_PP)) return false;
        if (k.embargo345 == null) k.embargo345 = new HashSet();
        k.embargo345.add(Integer.valueOf(best));
        relation(civ, best, -20f);
        cancelContracts(civ, best);
        cancelContracts(best, civ);
        invalidate(civ, best);
        return true;
    }

    /** 向关系 ≥ 25 或盟友、且正在打仗（不和本国打）的国家派武官，最多同时 2 个。 */
    private static boolean aiAttache(Game g, int civ, IndustryRules$Country k) {
        if (k.attache345 != null && k.attache345.size() >= 2) return false;
        if (!spare(civ, ATTACHE_PP)) return false;
        int best = -1;
        float top = 0;
        for (int t = 1; t < g.getCivsSize(); t++) {
            if (t == civ || !live(g, t) || !g.getCiv(t).isAtWar() || g.getCivsAtWar(civ, t) || attache(civ, t)) continue;
            float r = g.getCivRelation_OfCivB(civ, t) + (g.isAlly(civ, t) ? 50 : 0);
            if (r < 25) continue;
            if (best < 0 || r > top) {
                best = t;
                top = r;
            }
        }
        if (best < 0 || !PoliticalPower.spend(civ, ATTACHE_PP)) return false;
        if (k.attache345 == null) k.attache345 = new HashSet();
        k.attache345.add(Integer.valueOf(best));
        relation(civ, best, 10f);
        return true;
    }

    /**
     * 支持政党：在接壤或关系 ≥ 0 的国家里，挑一个执政党和本国执政党不同、但有同一路线政党的国家，
     * 给那个同路线政党 +3%；优先选这个政党支持率最高（最接近上台）的国家。
     */
    private static boolean aiParty(Game g, int civ) {
        if (!spare(civ, PARTY_PP)) return false;
        PartyPolitics$State mine = PartyPolitics.existing(g.getCiv(civ));
        if (mine == null) return false;
        int mi = PartyPolitics.incumbent(mine);
        if (mi < 0) return false;
        PartyPolitics$Party mp = PartyPolitics.party(mine, mi);
        if (mp == null) return false;
        int slot = mp.slot;
        int bestT = -1, bestI = -1, bestShare = -1;
        PartyPolitics$State bestS = null;
        java.util.Set<Integer> near = neighbors(g, civ);
        for (int t = 1; t < g.getCivsSize(); t++) {
            if (t == civ || !live(g, t) || g.getCivsAtWar(civ, t) || partyReady(civ, t) > 0) continue;
            if (g.getCivRelation_OfCivB(civ, t) < 0 && !near.contains(t)) continue;
            PartyPolitics$State st = PartyPolitics.existing(g.getCiv(t));
            if (st == null || st.parties == null || st.shares == null) continue;
            int inc = PartyPolitics.incumbent(st);
            PartyPolitics$Party ip = inc >= 0 ? PartyPolitics.party(st, inc) : null;
            if (ip != null && ip.slot == slot) continue;
            for (int i = 0; i < st.parties.length && i < st.shares.length; i++) {
                if (PartyPolitics.banned(st, i)) continue;
                PartyPolitics$Party pp = PartyPolitics.party(st, i);
                if (pp == null || pp.slot != slot) continue;
                if (st.shares[i] > bestShare) {
                    bestShare = st.shares[i];
                    bestT = t;
                    bestI = i;
                    bestS = st;
                }
            }
        }
        if (bestT < 0 || !PoliticalPower.spend(civ, PARTY_PP)) return false;
        int[] s = bestS.shares.clone();
        s[bestI] += PARTY_SHARE;
        int[] n = PartyPolitics.normalize(s);
        for (int j = 0; j < bestS.shares.length && j < n.length; j++) bestS.shares[j] = n[j];
        IndustryRules$Country c = country(civ);
        if (c != null) {
            if (c.partyTurn345 == null) c.partyTurn345 = new HashMap();
            c.partyTurn345.put(Integer.valueOf(bestT), Integer.valueOf(Game_Calendar.TURN_ID));
        }
        relation(civ, bestT, -5f);
        return true;
    }

    // ------------------------------------------------------------------ 行动列表

    /** 一行外交行动：图标、名称（含状态 / 花费）、能否执行、点击后的动作或原因。 */
    static final class Row extends Button_Diplomacy_Action {
        final boolean enabled;
        final Runnable action;
        final String hover;
        String why;

        Row(int icon, String text, int y, int w, int h, boolean enabled, Runnable action, String hover) {
            super(icon, text, 0, 0, y, w, h, true);
            this.enabled = enabled;
            this.action = action;
            this.hover = hover;
        }

        protected void actionElement(int i) {
            if (!enabled) {
                FieldTouch.note(why != null ? why : "现在不能执行");
                return;
            }
            try {
                if (action != null) action.run();
            } catch (RuntimeException ex) {
                FieldTouch.note("操作失败：" + ex.getClass().getSimpleName());
            }
        }

        protected void buildElementHover() {
            try {
                this.menuElementHover = SupplyView.wrap(hover);
            } catch (RuntimeException ex) {
                this.menuElementHover = null;
            }
        }

        protected Color getColor(boolean active) {
            if (!enabled) return new Color(0.85f, 0.32f, 0.28f, 1f);
            return super.getColor(active);
        }
    }

    private static final class Builder {
        final List rows;
        int y;
        final int w, h;

        Builder(List rows, int y, int w, int h) {
            this.rows = rows;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        /** text 形如“名称 · 原因”：做不了时行上只写短原因，点一下弹出完整原因，避免超出栏宽。 */
        void add(int icon, String text, boolean enabled, Runnable action, String hover) {
            String label = text;
            String why = null;
            int k = text.indexOf(" · ");
            if (!enabled && k > 0) {
                why = text.substring(k + 3);
                label = text.substring(0, k) + " · " + shorten(why);
            }
            Row r = new Row(icon, label, y, w, h, enabled, action, hover);
            r.why = why;
            rows.add(r);
            y += h;
        }
    }

    static String shorten(String why) {
        if (why == null) return "";
        if (why.startsWith("政治点数不足")) return "PP 不足";
        if (why.startsWith("不能对盟友")) return "对方是盟友";
        if (why.startsWith("只能给盟友")) return "非盟友 / 共同作战";
        if (why.contains("盟友")) return "敌方有盟友";
        if (why.startsWith("本国不足")) return "师数不足";
        if (why.startsWith("已达上限")) return "已达上限";
        if (why.startsWith("对方没有在打仗")) return "对方未参战";
        if (why.startsWith("尚未与该国接触")) return "尚未接触";
        if (why.contains("回合后才能再支持")) return why.replace("回合后才能再支持", " 回合后可用");
        return why.length() > 8 ? why.substring(0, 8) + "…" : why;
    }

    /** Menu_InGame_CivInfo_Stats_Actions 构造末尾（initMenu 之前）调用：在原版行动后面接上新行动。 */
    static void extend(List rows) {
        try {
            final int me = me();
            final int t = CFG.getActiveCivInfo();
            if (me <= 0 || t <= 0 || me == t || rows == null || rows.isEmpty()) return;
            if (CFG.game.getCiv(t) == null || CFG.game.getCiv(t).getNumOfProvinces() <= 0) return;
            MenuElement last = (MenuElement) rows.get(rows.size() - 1);
            Builder b = new Builder(rows, last.getPosY() + last.getHeight(), last.getWidth(), last.getHeight());
            volunteers(b, me, t);
            aid(b, me, t);
            attacheRow(b, me, t);
            embargoRow(b, me, t);
            partyRow(b, me, t);
        } catch (RuntimeException ex) {
            // 新行动加不上时保持原版列表
        }
    }

    private static void volunteers(Builder b, final int me, final int t) {
        Game g = CFG.game;
        String why = null;
        int room = 0;
        if (!atWar(t)) why = "对方没有在打仗";
        else if (Vol340.limit(me) <= 0) why = "本国不足 " + Vol340.REQUIRED + " 个师";
        else if (g.getCivsAtWar(me, t)) why = "两国正在交战";
        else if (Vol340.involved(me, t)) why = "本国已参战，或对方的敌人是本国的盟友 / 附庸";
        else {
            room = Vol340.room(me, t);
            if (room <= 0) why = "已达上限（本国每 20 个师 1 个，对方每 7 省 1 个）";
        }
        String hover = "派遣志愿军（钢铁雄心4）：本国至少 " + Vol340.REQUIRED + " 个师，每 20 个师可派 1 个；对方每 7 个省可接收 1 个。\n"
                + "派出后 " + Vol340.TRANSIT + " 回合在途，由本国补充兵员和装备。" + (why == null ? "" : "\n不能派：" + why);
        b.add(Images.diplo_army, why == null ? "派遣志愿军 · 可派 " + room + " 个师" : "派遣志愿军 · " + why, why == null,
                new Runnable() { public void run() { Vol340.pickCount(me, t, new Runnable() { public void run() { refresh(); } }); } }, hover);
        final int here = Vol343.count(me, t);
        int total = 0;
        try {
            for (Object o : DivisionRuntime.state(t).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == me) total++;
            }
        } catch (RuntimeException ex) {
            total = 0;
        }
        if (here > 0) {
            b.add(Images.diplo_army, "在地图上指挥志愿军 · " + here + " 个师", true,
                    new Runnable() { public void run() { Vol343.enter(t); } }, "进入志愿军指挥模式：只能选中、指挥本国在该国的志愿军。");
        }
        if (total > 0) {
            final int n = total;
            b.add(Images.diplo_army, "召回志愿军 · " + n + " 个师", true, new Runnable() {
                public void run() {
                    int k = Vol340.recall(me, t);
                    FieldTouch.note("已召回 " + k + " 个师（" + Vol340.TRANSIT + " 回合后回到本国）");
                    refresh();
                }
            }, "召回本国在该国的全部志愿军，" + Vol340.TRANSIT + " 回合在途。");
        }
    }

    private static void aid(Builder b, int me, final int t) {
        final boolean war = CFG.game.getCivsAtWar(me, t);
        boolean known = true;
        try {
            known = DiplomaticIntel.known(me, t);
        } catch (RuntimeException ex) {
            known = true;
        }
        String reason = war ? "两国正在交战" : !known ? "尚未与该国接触" : null;
        // 租借法案按游戏自己的规则（Equipment.canLendLease）：盟友 / 附庸，或与本国共同作战的国家
        String lendWhy = reason;
        if (lendWhy == null) {
            boolean ok;
            try {
                ok = Equipment.canLendLease(me, t);
            } catch (RuntimeException ex) {
                ok = true;
            }
            if (!ok) lendWhy = "对方无效或已亡国";
        }
        b.add(Images.diplo_gift, lendWhy == null ? "租借法案 · 赠送装备" : "租借法案 · " + lendWhy, lendWhy == null,
                new Runnable() { public void run() { legacy(LEND_LEASE); } },
                "把本国库存的装备送给对方（钢铁雄心4的租借法案）：任何没有和本国交战的国家都可以。" + (lendWhy == null ? "" : "\n不能做：" + lendWhy));
        int left = 0;
        try {
            left = CFG.game.getGuarantee(me, t);
        } catch (RuntimeException ex) {
            left = 0;
        }
        String gLabel = left > 0 ? "保障独立 · 保障中，剩 " + left + " 回合（可延长 / 撤销）" : "保障独立";
        b.add(Images.diplo_guarantee_gives, reason == null ? gLabel : "保障独立 · " + reason, reason == null,
                new Runnable() { public void run() { legacy(GUARANTEE); } }, "保障对方独立：对方被宣战时本国会被召唤参战。" + (reason == null ? "" : "\n" + reason));
        String tradeWhy = reason != null ? reason : blocked(me, t) ? "两国之间有禁运" : null;
        b.add(Images.diplo_trade, tradeWhy == null ? "原材料贸易" : "原材料贸易 · " + tradeWhy, tradeWhy == null,
                new Runnable() { public void run() { legacy(TRADE); } }, "和对方签原材料进口合同。" + (reason == null ? "" : "\n" + reason));
    }

    /** 原“外交行动”按钮的三项，编号按 DiplomaticActions.choose：0 租借法案、1 原材料贸易、2 保障独立。 */
    static final int LEND_LEASE = 0, TRADE = 1, GUARANTEE = 2;

    static void legacy(int which) {
        try {
            SliderMenu m = CFG.menuManager.getInGame_Civ_Info_Diplomacy();
            DiplomaticActions$Context ctx = new DiplomaticActions$Context(m);
            if (!ctx.valid()) {
                FieldTouch.note("请先在地图上点选一个国家");
                return;
            }
            DiplomaticActions.choose(ctx, which);
        } catch (RuntimeException ex) {
            FieldTouch.note("暂时无法打开");
        }
    }

    private static void attacheRow(Builder b, final int me, final int t) {
        final boolean has = attache(me, t);
        String why = null;
        if (!has) {
            if (!atWar(t)) why = "对方没有在打仗";
            else if (CFG.game.getCivsAtWar(me, t)) why = "两国正在交战";
            else if (!PoliticalPower.canAfford(me, ATTACHE_PP)) why = "政治点数不足（需要 " + ATTACHE_PP + "）";
        }
        String hover = "派遣武官（钢铁雄心4）：对方在打仗时派武官观察，" + ATTACHE_PP + " PP。\n效果：看到对方的精确情报（不再是估算），双方关系 +10。\n对方停战后武官自动回国。"
                + (why == null ? "" : "\n不能派：" + why);
        if (has) {
            b.add(Images.diplo_message, "召回武官 · 已派驻", true, new Runnable() {
                public void run() {
                    IndustryRules$Country c = country(me);
                    if (c != null && c.attache345 != null) c.attache345.remove(Integer.valueOf(t));
                    refresh();
                }
            }, hover);
            return;
        }
        b.add(Images.diplo_message, why == null ? "派遣武官 · " + ATTACHE_PP + " PP" : "派遣武官 · " + why, why == null, new Runnable() {
            public void run() {
                if (!PoliticalPower.spend(me, ATTACHE_PP)) {
                    FieldTouch.note("政治点数不足");
                    return;
                }
                IndustryRules$Country c = country(me);
                if (c == null) return;
                if (c.attache345 == null) c.attache345 = new HashSet();
                c.attache345.add(Integer.valueOf(t));
                relation(me, t, 10f);
                FieldTouch.note("已向 " + name(t) + " 派驻武官");
                refresh();
            }
        }, hover);
    }

    private static void embargoRow(Builder b, final int me, final int t) {
        final boolean on = embargoed(me, t);
        String why = null;
        if (!on) {
            if (CFG.game.isAlly(me, t)) why = "不能对盟友禁运";
            else if (!PoliticalPower.canAfford(me, EMBARGO_PP)) why = "政治点数不足（需要 " + EMBARGO_PP + "）";
        }
        String hover = "禁运：" + EMBARGO_PP + " PP，两国之间不能互相买卖原料，双方关系 −20。解除不花 PP。"
                + (embargoed(t, me) ? "\n对方已经对本国禁运。" : "") + (why == null ? "" : "\n不能禁运：" + why);
        if (on) {
            b.add(Images.diplo_trade, "解除禁运", true, new Runnable() {
                public void run() {
                    IndustryRules$Country c = country(me);
                    if (c != null && c.embargo345 != null) c.embargo345.remove(Integer.valueOf(t));
                    invalidate(me, t);
                    refresh();
                }
            }, hover);
            return;
        }
        b.add(Images.diplo_trade, why == null ? "禁运 · " + EMBARGO_PP + " PP" : "禁运 · " + why,
                why == null, new Runnable() {
                    public void run() {
                        if (!PoliticalPower.spend(me, EMBARGO_PP)) {
                            FieldTouch.note("政治点数不足");
                            return;
                        }
                        IndustryRules$Country c = country(me);
                        if (c == null) return;
                        if (c.embargo345 == null) c.embargo345 = new HashSet();
                        c.embargo345.add(Integer.valueOf(t));
                        relation(me, t, -20f);
                        int n = cancelContracts(me, t) + cancelContracts(t, me);
                        invalidate(me, t);
                        FieldTouch.note("已对 " + name(t) + " 禁运" + (n > 0 ? "，取消了 " + n + " 份原材料合同" : ""));
                        refresh();
                    }
                }, hover);
    }

    /** 取消 buyer 向 seller 购买原材料的合同（合同按卖方的市场标识 / 国家标签记录）。 */
    static int cancelContracts(int buyer, int seller) {
        IndustryRules$Country b = peek(buyer);
        if (b == null || b.materialOrders == null || b.materialOrders.isEmpty()) return 0;
        HashSet keys = new HashSet();
        try {
            IndustryRules$Country s = peek(seller);
            if (s != null && s.tradeIdentity != null) keys.add(s.tradeIdentity);
            Civilization sc = CFG.game.getCiv(seller);
            if (sc != null && sc.getCivTag() != null) keys.add(sc.getCivTag());
            keys.add("预估/" + seller);
        } catch (RuntimeException ex) {
            // 忽略
        }
        int n = 0;
        synchronized (b) {
            for (Object k : new ArrayList(b.materialOrders.keySet())) {
                if (keys.contains(k)) {
                    b.materialOrders.remove(k);
                    if (b.materialOrderNames != null) b.materialOrderNames.remove(k);
                    n++;
                }
            }
        }
        return n;
    }

    private static void invalidate(int a, int b) {
        try {
            CampaignTrade.invalidateCountryPreview(a);
            CampaignTrade.invalidateCountryPreview(b);
        } catch (RuntimeException ex) {
            // 下回合重算
        }
    }

    private static void partyRow(Builder b, final int me, final int t) {
        PartyPolitics$State st = null;
        try {
            st = PartyPolitics.existing(CFG.game.getCiv(t));
        } catch (RuntimeException ex) {
            st = null;
        }
        String why = null;
        int wait = partyReady(me, t);
        if (st == null || st.parties == null || st.shares == null || st.parties.length == 0) why = "该国没有政党数据";
        else if (CFG.game.getCivsAtWar(me, t)) why = "两国正在交战";
        else if (wait > 0) why = wait + " 回合后才能再支持";
        else if (!PoliticalPower.canAfford(me, PARTY_PP)) why = "政治点数不足（需要 " + PARTY_PP + "）";
        String hover = "支持政党（钢铁雄心4的“提升政党支持率”）：" + PARTY_PP + " PP，选对方的一个政党，支持率 +3%。\n"
                + "对同一国家每 " + PARTY_COOLDOWN + " 回合一次；支持的不是执政党时双方关系 −5。" + (why == null ? "" : "\n不能做：" + why);
        b.add(Images.diplo_revolution, why == null ? "支持政党 · " + PARTY_PP + " PP" : "支持政党 · " + why, why == null,
                new Runnable() { public void run() { pickParty(me, t); } }, hover);
    }

    static void pickParty(final int me, final int t) {
        final PartyPolitics$State st = PartyPolitics.existing(CFG.game.getCiv(t));
        if (st == null || st.parties == null || st.shares == null) return;
        final int inc = PartyPolitics.incumbent(st);
        List<String> rows = new ArrayList<String>();
        final List<Integer> idx = new ArrayList<Integer>();
        for (int i = 0; i < st.parties.length && i < st.shares.length; i++) {
            if (PartyPolitics.banned(st, i)) continue;
            String n;
            try {
                n = PartyPolitics.displayName(st, i);
            } catch (RuntimeException ex) {
                n = st.parties[i];
            }
            rows.add((i == inc ? Hi341.KEY + "执政 · " : "") + n + " · 支持率 " + PartyPolitics.percent(st.shares[i]) + " ›");
            idx.add(i);
        }
        OrderMenu.show("支持 " + name(t) + " 的哪个政党（+3%，" + PARTY_PP + " PP）", rows, new OrderMenu$Pick() {
            public void choose(int k) {
                if (k < 0 || k >= idx.size()) return;
                if (!PoliticalPower.spend(me, PARTY_PP)) {
                    FieldTouch.note("政治点数不足");
                    return;
                }
                int i = idx.get(k);
                int[] s = st.shares.clone();
                s[i] += PARTY_SHARE;
                int[] n = PartyPolitics.normalize(s);
                for (int j = 0; j < st.shares.length && j < n.length; j++) st.shares[j] = n[j];
                IndustryRules$Country c = country(me);
                if (c != null) {
                    if (c.partyTurn345 == null) c.partyTurn345 = new HashMap();
                    c.partyTurn345.put(Integer.valueOf(t), Integer.valueOf(Game_Calendar.TURN_ID));
                }
                if (i != inc) relation(me, t, -5f);
                FieldTouch.note("已支持 " + name(t) + " 的政党");
                refresh();
            }
        }, null);
    }

    /** 行动后刷新左侧国家栏。 */
    static void refresh() {
        try {
            CFG.menuManager.rebuildInGame_Civ_Info_Actions();
            CFG.menuManager.rebuildInGame_Civ_Info_Diplomacy();
        } catch (RuntimeException ex) {
            // 下次打开时刷新
        }
    }

    // ------------------------------------------------------------------ 外交关系总览（原“外交行动 ›”按钮）

    static void overview(SliderMenu menu) {
        final int me = me();
        final int t = CFG.getActiveCivInfo();
        if (me <= 0 || t <= 0) return;
        Game g = CFG.game;
        List<String> rows = new ArrayList<String>();
        float rel = 0f;
        try {
            rel = g.getCivRelation_OfCivB(me, t);
        } catch (RuntimeException ex) {
            rel = 0f;
        }
        String r = "两国关系 " + (rel > 0 ? "+" : "") + Math.round(rel);
        rows.add(rel >= 50 ? Hi341.good(r) : rel <= -30 ? Hi341.warn(r) : r);
        if (g.getCivsAtWar(me, t)) rows.add(Hi341.warn("两国正在交战"));
        if (g.isAlly(me, t)) rows.add(Hi341.good("同盟 / 附庸关系"));
        if (blocked(me, t)) rows.add(Hi341.warn("禁运中" + (embargoed(me, t) ? "（本国宣布）" : "（对方宣布）")));
        if (attache(me, t)) rows.add(Hi341.key("本国武官驻在该国 · 可看到精确情报"));
        if (attache(t, me)) rows.add("该国武官驻在本国");
        int out = 0, in = 0;
        try {
            for (Object o : DivisionRuntime.state(t).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == me) out++;
            }
            for (Object o : DivisionRuntime.state(me).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == t) in++;
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        if (out > 0) rows.add(Hi341.key("本国在该国的志愿军 · " + out + " 个师"));
        if (in > 0) rows.add("该国在本国的志愿军 · " + in + " 个师");
        try {
            Civilization tc = g.getCiv(t);
            rows.add("该国 " + (tc.isAtWar() ? "正在打仗" : "和平") + " · 贸易法 " + Law341.TRADE[Law341.trade(t)] + " · 占领法 " + Law341.OCC[Law341.occ(t)]);
        } catch (RuntimeException ex) {
            // 忽略
        }
        try {
            PartyPolitics$State st = PartyPolitics.existing(g.getCiv(t));
            if (st != null && st.parties != null && st.shares != null) {
                int inc = PartyPolitics.incumbent(st);
                for (int i = 0; i < st.parties.length && i < st.shares.length; i++) {
                    if (st.shares[i] <= 0) continue;
                    rows.add((i == inc ? "执政 · " : "政党 · ") + PartyPolitics.displayName(st, i) + " " + PartyPolitics.percent(st.shares[i]));
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        rows.add("世界紧张度 " + Math.round(WorldTension.get()) + "%");
        rows.add("所有外交行动都在下方“行动”列表里");
        OrderMenu.show(name(t) + " · 外交关系总览", rows, new OrderMenu$Pick() {
            public void choose(int i) {
            }
        }, null);
    }
}
