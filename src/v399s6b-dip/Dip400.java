package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;

/**
 * v400：钢4式外交整屏面板的规则层。
 *
 * 武官、禁运、政党这三类行动原来只有 Dip345 里的匿名回调一份写法，面板和左栏旧行现在都调用这里的
 * doAttache / doRecallAttache / doEmbargo / doLift / doParty，玩家只有一套规则（电脑的 aiAttache / aiEmbargo
 * 仍在 Dip345 里按自己的条件执行）。保障独立、租借法案的检查与执行按 DiplomacyTransition / DiplomaticActions
 * 的现有条件和扣点写在这里，因为原流程依赖左栏可见的 DiplomaticActions$Context。
 *
 * 全部方法只读写已有字段：IndustryRules$Country.attache345 / embargo345 / partyTurn345、关系、保障、政治点和外交点，
 * 不新增任何存档字段。返回 String 的方法：null 为成功，否则是给玩家看的失败原因。
 */
final class Dip400 {
    private Dip400() {}

    /** 政治点以十分位计：25 PP、50 PP。 */
    static final int ATTACHE_COST = Dip345.ATTACHE_PP * 10;
    static final int EMBARGO_COST = Dip345.EMBARGO_PP * 10;
    static final int PARTY_COST = Dip345.PARTY_PP * 10;
    /** 保障独立消耗 0.5 外交点（外交点以十分位计）。 */
    static final int GUARANTEE_COST = 5;

    /** 最近一次 doEmbargo 取消的合同份数（只用于提示文字）。 */
    static int cancelled;
    /** 最近一次 doLend 实际转出的件数。 */
    static long lent;
    static String lendNote;

    // ------------------------------------------------------------------ 基础判断

    /** 本国：下令阶段的当前国家，并与 Dip345.me() 一致；不满足（观战、非下令阶段）返回 -1。 */
    static int me() {
        try {
            int a = FrontRoster.country();
            int b = Dip345.me();
            return a > 0 && a == b ? a : -1;
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    static boolean live(int civ) {
        try {
            Game g = CFG.game;
            if (g == null || civ <= 0 || civ >= g.getCivsSize()) return false;
            Civilization c = g.getCiv(civ);
            return c != null && c.getNumOfProvinces() > 0;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /**
     * 本国与对方都存在、不是同一国。“本国就是当前下令的国家”由调用方保证：面板每次输入前核对 me()，
     * 左栏旧行由 Dip345$Row 的 Context.valid 核对；这里不再重复，旧回调和测试可以直接以任何国家为主体调用。
     */
    static boolean valid(int me, int t) {
        return me > 0 && t > 0 && me != t && live(me) && live(t);
    }

    static boolean atWar(int civ) {
        try {
            return CFG.game.getCiv(civ).isAtWar();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static boolean war(int a, int b) {
        try {
            return CFG.game.getCivsAtWar(a, b);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static boolean ally(int a, int b) {
        try {
            return CFG.game.isAlly(a, b);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static boolean known(int me, int t) {
        try {
            return DiplomaticIntel.known(me, t);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static IndustryRules$Country country(int civ) {
        try {
            return civ > 0 ? Equipment.ensure(civ) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static void invalidate(int a, int b) {
        try {
            CampaignTrade.invalidateCountryPreview(a);
            CampaignTrade.invalidateCountryPreview(b);
        } catch (RuntimeException ex) {
            // 下回合重算
        }
    }

    static String stale() {
        return "外交状态已变";
    }

    // ------------------------------------------------------------------ 武官

    /** 能否派武官：null 为可以。 */
    static String blockAttache(int me, int t) {
        if (!valid(me, t)) return stale();
        if (Dip345.attache(me, t)) return "已向该国派驻武官";
        if (!atWar(t)) return "对方没有在打仗";
        if (war(me, t)) return "两国正在交战";
        if (!PoliticalPower.canAfford(me, ATTACHE_COST)) return "政治点数不足（需要 " + Dip345.ATTACHE_PP + "）";
        return null;
    }

    static String doAttache(int me, int t) {
        String block = blockAttache(me, t);
        if (block != null) return block;
        IndustryRules$Country c = country(me);
        if (c == null) return stale();
        if (!PoliticalPower.spend(me, ATTACHE_COST)) return "政治点数不足";
        if (c.attache345 == null) c.attache345 = new HashSet();
        c.attache345.add(Integer.valueOf(t));
        Dip345.relation(me, t, 10f);
        return null;
    }

    /** 召回不要求对方还活着（与 Dip345$7 原回调一致）：只要本国、对方编号有效且记录存在。 */
    static String doRecallAttache(int me, int t) {
        if (me <= 0 || t <= 0) return stale();
        if (!Dip345.attache(me, t)) return "当前没有派驻武官";
        IndustryRules$Country c = country(me);
        if (c != null && c.attache345 != null) c.attache345.remove(Integer.valueOf(t));
        return null;
    }

    // ------------------------------------------------------------------ 禁运

    static String blockEmbargo(int me, int t) {
        if (!valid(me, t)) return stale();
        if (Dip345.embargoed(me, t)) return "已在禁运中";
        if (ally(me, t)) return "不能对盟友禁运";
        if (!PoliticalPower.canAfford(me, EMBARGO_COST)) return "政治点数不足（需要 " + Dip345.EMBARGO_PP + "）";
        return null;
    }

    static String doEmbargo(int me, int t) {
        cancelled = 0;
        String block = blockEmbargo(me, t);
        if (block != null) return block;
        IndustryRules$Country c = country(me);
        if (c == null) return stale();
        if (!PoliticalPower.spend(me, EMBARGO_COST)) return "政治点数不足";
        if (c.embargo345 == null) c.embargo345 = new HashSet();
        c.embargo345.add(Integer.valueOf(t));
        Dip345.relation(me, t, -20f);
        cancelled = Dip345.cancelContracts(me, t) + Dip345.cancelContracts(t, me);
        invalidate(me, t);
        return null;
    }

    /** 解禁不要求对方还活着（与 Dip345$9 原回调一致：移除记录后无条件刷新贸易预估）。 */
    static String doLift(int me, int t) {
        if (me <= 0 || t <= 0) return stale();
        boolean had = Dip345.embargoed(me, t);
        IndustryRules$Country c = country(me);
        if (c != null && c.embargo345 != null) c.embargo345.remove(Integer.valueOf(t));
        invalidate(me, t);
        return had ? null : "当前没有禁运";
    }

    // ------------------------------------------------------------------ 支持政党

    static PartyPolitics$State party(int t) {
        try {
            return PartyPolitics.existing(CFG.game.getCiv(t));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 这个政党能不能被支持：名字存在、没被取缔、支持率不到 100%。 */
    static boolean partyOk(PartyPolitics$State st, int i) {
        return st != null && st.parties != null && st.shares != null && i >= 0 && i < st.parties.length
                && i < st.shares.length && st.parties[i] != null && !PartyPolitics.banned(st, i) && st.shares[i] < 1000;
    }

    static int partyWait(int me, int t) {
        try {
            return Dip345.partyReady(me, t);
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    /** 支持政党的总条件（不含选哪个政党）：null 为可以。 */
    static String blockParty(int me, int t) {
        if (!valid(me, t)) return stale();
        PartyPolitics$State st = party(t);
        if (st == null || st.parties == null || st.shares == null || st.parties.length == 0) return "该国没有政党数据";
        if (war(me, t)) return "两国正在交战";
        if (!Dip345.hasPartyChoice(st)) return "没有可提高支持率的政党";
        int wait = partyWait(me, t);
        if (wait < 0) return "冷却状态读取失败，请稍后重试";
        if (wait > 0) return wait + " 回合后才能再支持";
        if (!PoliticalPower.canAfford(me, PARTY_COST)) return "政治点数不足（需要 " + Dip345.PARTY_PP + "）";
        return null;
    }

    static String doParty(int me, int t, int i) {
        String block = blockParty(me, t);
        if (block != null) return block;
        PartyPolitics$State st = party(t);
        if (!partyOk(st, i)) return "当前不能支持该政党";
        boolean offside = i != PartyPolitics.incumbent(st);
        if (!Dip345.support(me, t, st, i)) {
            return !PoliticalPower.canAfford(me, PARTY_COST)
                    ? "需要 " + Dip345.PARTY_PP + " PP，当前 " + PoliticalPower.display(me) : "当前不能支持该政党";
        }
        if (offside) Dip345.relation(me, t, -5f);
        return null;
    }

    // ------------------------------------------------------------------ 保障独立

    /** 保障独立的条件，与 DiplomacyTransition.guaranteeBlock 一致，再加上 Dip345.aid 的接触检查。 */
    static String blockGuarantee(int me, int t) {
        if (!valid(me, t)) return stale();
        if (!known(me, t)) return "尚未与该国接触";
        try {
            Game g = CFG.game;
            if (g.getCiv(me).getPuppetOfCivID() != me || g.getCiv(t).getPuppetOfCivID() != t) {
                return "两个国家都必须拥有独立地位";
            }
            if (g.getCivsAtWar(me, t)) return "交战期间无法保障对方";
            if (g.isAlly(me, t)) return "对方已经是你的盟友";
            if (g.getCiv(me).getDiplomacyPoints() < GUARANTEE_COST) return "需要 0.5 外交点";
        } catch (RuntimeException ex) {
            return stale();
        }
        return null;
    }

    static int guaranteeLeft(int me, int t) {
        try {
            return CFG.game.getGuarantee(me, t);
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    static int guaranteeTurns() {
        return DiplomacyTransition.guaranteeTurns();
    }

    /** 新保障或延长到一次完整期限，与 DiplomacyTransition.commitGuarantee 相同：设成功才扣 0.5 外交点。 */
    static String doGuarantee(int me, int t) {
        String block = blockGuarantee(me, t);
        if (block != null) return block;
        int left = guaranteeLeft(me, t);
        int turns = guaranteeTurns();
        if (left > 0 && left >= turns) return "当前保障已超过一次完整期限";
        Game g = CFG.game;
        Civilization c = g.getCiv(me);
        if (!g.setGuarantee(me, t, turns)) return "保障未能设置";
        if (g.getGuarantee(me, t) != turns) return "保障未能设置";
        c.setDiplomacyPoints(c.getDiplomacyPoints() - GUARANTEE_COST);
        return null;
    }

    static String doRevokeGuarantee(int me, int t) {
        if (!valid(me, t)) return stale();
        if (guaranteeLeft(me, t) <= 0) return "当前没有保障";
        CFG.game.setGuarantee(me, t, 0);
        return null;
    }

    // ------------------------------------------------------------------ 租借法案

    static String blockLend(int me, int t) {
        if (!valid(me, t)) return stale();
        if (war(me, t)) return "两国正在交战";
        if (!known(me, t)) return "尚未与该国接触";
        if (!Dip345.lend(me, t)) return "对方无效或已亡国";
        return null;
    }

    static int stock(int me, int k) {
        try {
            return (int) Equipment.stock(me, k);
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /** 逐类先核对库存再转出，任何一类库存不足整笔拒绝，与 DiplomaticActions 的赠送一致。 */
    static String doLend(int me, int t, int[] amounts) {
        lent = 0;
        lendNote = "";
        if (amounts == null || amounts.length != DipData400.EQUIPMENT || Equipment.NAMES == null
                || amounts.length > Equipment.NAMES.length) return "装备选择无效，请重新选择";
        String block = blockLend(me, t);
        if (block != null) return block;
        long sum = 0;
        for (int k = 0; k < amounts.length; k++) {
            if (amounts[k] < 0) return "装备数量无效，请重新选择";
            if (amounts[k] == 0) continue;
            sum += amounts[k];
            if (stock(me, k) < amounts[k]) return "库存或外交条件已变化，请重新核对";
        }
        if (sum <= 0) return "没有选择装备";
        long total = 0;
        for (int k = 0; k < amounts.length; k++) {
            if (amounts[k] <= 0) continue;
            double sent = Equipment.lendLease(me, t, k, (double) amounts[k]);
            total += (long) sent;
            amounts[k] = (int) (amounts[k] - sent);
        }
        lent = total;
        if (total == 0) return "未送达，请核对对方仓容及库存";
        long remaining = sum - total;
        lendNote = "已向 " + Dip345.name(t) + " 赠送 " + total + " 件装备";
        if (remaining > 0) lendNote += "，未送达 " + remaining + " 件";
        return null;
    }

    static void lendLegacy(int fromCiv, int toCiv, java.util.Map<Integer, Integer> offer,
                           java.util.Map<Integer, Integer> applied) {
        lent = 0;
        lendNote = "";
        if (offer == null || applied == null) return;
        int[] arr = new int[DipData400.EQUIPMENT];
        for (java.util.Map.Entry<Integer, Integer> entry : offer.entrySet()) {
            Integer k = entry.getKey();
            if (k == null || k < 0 || k >= arr.length || entry.getValue() == null) {
                arr = null;
                break;
            }
            arr[k] = entry.getValue();
        }
        String err = doLend(fromCiv, toCiv, arr);
        if (err == null) {
            applied.clear();
            for (int k = 0; k < arr.length; k++) {
                if (arr[k] > 0) applied.put(k, arr[k]);
            }
        }
        FieldTouch.note(err != null ? err : lendNote);
    }

    // ------------------------------------------------------------------ 供旧行回调调用（Dip345 匿名回调改调这里）

    static void attacheLegacy(int me, int t) {
        String r = doAttache(me, t);
        FieldTouch.note(r != null ? r : "已向 " + Dip345.name(t) + " 派驻武官");
        if (r == null) Dip345.refresh();
    }

    static void recallLegacy(int me, int t) {
        doRecallAttache(me, t);
        Dip345.refresh();
    }

    static void embargoLegacy(int me, int t) {
        String r = doEmbargo(me, t);
        FieldTouch.note(r != null ? r : embargoNote(t));
        if (r == null) Dip345.refresh();
    }

    static void liftLegacy(int me, int t) {
        doLift(me, t);
        Dip345.refresh();
    }

    static String embargoNote(int t) {
        return "已对 " + Dip345.name(t) + " 禁运" + (cancelled > 0 ? "，取消了 " + cancelled + " 份原材料合同" : "");
    }

    static String partyNote(int me, int t) {
        return "已支持 " + Dip345.name(t) + " 的政党，扣除 " + Dip345.PARTY_PP + " PP，剩余 " + PoliticalPower.display(me);
    }

    /** Dip345$12（选政党菜单）的回调：原来的外交目标 / 回合校验保留，扣点与关系变化走 doParty。 */
    static void partyLegacy(java.util.List idx, Dip345$Context ctx, int me, int t, PartyPolitics$State st,
                            String[] parties, int pick) {
        if (pick < 0 || pick >= idx.size()) return;
        int i = ((Integer) idx.get(pick)).intValue();
        if (!ctx.valid(me, t) || st == null || i < 0 || st.parties == null || i >= st.parties.length
                || parties == null || i >= parties.length || parties[i] == null
                || !parties[i].equals(st.parties[i]) || st != party(t)) {
            FieldTouch.note("外交目标或回合已变，请重新选择");
            return;
        }
        String r = doParty(me, t, i);
        if (r != null) {
            FieldTouch.note(r);
            return;
        }
        FieldTouch.note(partyNote(me, t));
        Dip345.refresh();
    }
}
