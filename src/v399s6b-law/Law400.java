package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：钢4式“法律与政党”整屏面板的规则层。
 *
 * 贸易法、占领法、本国政党决议三类行动原来分别写在 TradeLaw399s、Law341 和 PartyDecisions 的菜单回调里。
 * 这里不重写规则：贸易法只转调 TradeLaw399s.trySet / reason，占领法只做范围与重复检查后转调 Law341.setOcc，
 * 政党决议复刻 PartyDecisions 菜单的建表与确认回调的校验和执行序列（价格、预览一致性、资格、扣点、apply），
 * 价格、资格、冷却和执行都调用 PartyDecisions 自己的方法（已改为包内可见），玩家与旧菜单用的是同一套规则。
 * 电脑的 PartyDecisions.ai / aiRepeal / Law341.ai 不经过这里，方法体不变。
 *
 * 全部方法只读写已有字段，不新增任何存档字段。返回 String 的方法：null 为成功（或可执行），否则是给玩家看的原因。
 */
final class Law400 {
    private Law400() {}

    /** 面板的三个类别。 */
    static final int TRADE = 0;
    static final int OCC = 1;
    static final int PARTY = 2;
    static final int CATEGORIES = 3;
    static final String[] CATEGORY_NAMES = {"贸易法", "占领法", "本国政党决议"};

    /** 换贸易法的代价：150 PP（政治点以十分位计）。 */
    static final int TRADE_COST = TradeLaw399s.COST;

    /** 最近一次 doParty 成功后的提示文字（只用于提示）。 */
    static String done;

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

    static IndustryRules$Country country(int civ) {
        try {
            return civ > 0 ? Equipment.ensure(civ) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static String pp(int tenths) {
        return PoliticalPower.fmt(tenths) + " PP";
    }

    static String flat(String s) {
        return s == null ? "" : s.replace("\n", " · ");
    }

    // ------------------------------------------------------------------ 贸易法

    static int tradeNow(int civ) {
        return Law341.trade(civ);
    }

    /** null 为可以颁布（当前法也返回 null，由调用方按“当前”显示）。 */
    static String tradeReason(int civ, int law) {
        if (law < 0 || law >= Law341.TRADE.length) return "无效的贸易法";
        return TradeLaw399s.reason(civ, law);
    }

    /** 颁布贸易法：规则与旧菜单相同（150 PP，动员与战争条件），成功返回 null。 */
    static String doTrade(int civ, int law) {
        if (civ <= 0 || law < 0 || law >= Law341.TRADE.length) return "无效的贸易法";
        return TradeLaw399s.trySet(civ, law);
    }

    /** TradeLaw399s.rows 的前两行：第 0 行是“当前：… · 更换 150 PP · 持有 … PP”，第 1 行是说明；其余行不取。 */
    static List<String> tradeRows(int civ) {
        List<String> out = new ArrayList<String>();
        try {
            List<String> all = TradeLaw399s.rows(civ);
            for (int i = 0; i < 2 && i < all.size(); i++) out.add(all.get(i));
        } catch (RuntimeException ex) {
            // 取不到时面板自己拼概况
        }
        return out;
    }

    static String tradeEffect(int civ, int law) {
        return "法定出口 " + TradeMarket399s.exportPercent(civ, law) + " · 军工、船坞、建设 "
                + Law341.pct(Law341.FACTORY[law]) + " · 科研 " + Law341.pct(Law341.RESEARCH[law]);
    }

    // ------------------------------------------------------------------ 占领法

    static int occNow(int civ) {
        return Law341.occ(civ);
    }

    /** 更换占领法：没有政治点和冷却，换法后效果在 10 回合内线性过渡。成功返回 null。 */
    static String doOcc(int civ, int law) {
        if (civ <= 0 || law < 0 || law >= Law341.OCC.length) return "无效的占领法";
        if (country(civ) == null) return "国家数据不可用";
        if (law == Law341.occ(civ)) return "已是当前占领法";
        Law341.setOcc(civ, law);
        if (Law341.occ(civ) != law) return "占领法未能更换";
        return null;
    }

    /** 倍率最多两位小数，整数倍率保留“1.0”写法。 */
    static String num(double d) {
        return String.valueOf(Math.round(d * 100.0) / 100.0);
    }

    static String occText(double resist, double comply, double garrison, double output, double manpower) {
        return "抵抗 " + (resist > 0 ? "+" : "") + Math.round(resist) + " · 顺从增长 ×" + num(comply)
                + " · 驻军 ×" + num(garrison) + " · 产出 ×" + num(output) + " · 人力 ×" + num(manpower);
    }

    static String occEffect(int law) {
        return occText(Law341.O_RESIST[law], Law341.O_COMPLY[law], Law341.O_GARRISON[law], Law341.O_OUTPUT[law],
                Law341.O_MANPOWER[law]);
    }

    /** 过渡期的现行效果（Law341 按进度在上一部法与当前法之间插值）。 */
    static String occCurrent(int civ) {
        return occText(Law341.occResist(civ), Law341.occComply(civ), Law341.occGarrison(civ), Law341.occOutput(civ),
                Law341.occManpower(civ));
    }

    // ------------------------------------------------------------------ 政党决议

    static PartyPolitics$State partyState(int civ) {
        try {
            return civ > 0 ? PartyPolitics.state(civ) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 与 PartyDecisions.choose 的建表一致：被封禁只有解除封禁；否则合法党多于一个时有宣传与削弱，非执政党再有封禁与三种路线。 */
    static List<PartyDecisions$Action> partyActions(PartyPolitics$State st, int idx) {
        List<PartyDecisions$Action> list = new ArrayList<PartyDecisions$Action>();
        if (PartyPolitics.banned(st, idx)) {
            list.add(PartyDecisions$Action.REPEAL);
            return list;
        }
        if (PartyPolitics.legalCount(st) > 1) {
            list.add(PartyDecisions$Action.CAMPAIGN);
            list.add(PartyDecisions$Action.OPPOSE);
        }
        if (idx != PartyPolitics.incumbent(st)) {
            list.add(PartyDecisions$Action.BAN);
            list.add(PartyDecisions$Action.REFERENDUM);
            list.add(PartyDecisions$Action.WAR);
            list.add(PartyDecisions$Action.MAJORITY_WAR);
        }
        return list;
    }

    static int partyPrice(int me, PartyPolitics$State st, int idx, PartyDecisions$Action a) {
        return PartyDecisions.price(me, st, idx, a);
    }

    /** null 为当前可以执行；与旧菜单“暂不可执行 · …”一致（含点数不足）。 */
    static String partyReason(int me, PartyPolitics$State st, int idx, int turn, PartyDecisions$Action a) {
        return PartyDecisions.unavailable(me, st, idx, turn, a);
    }

    /** 路线类动作（公投、内战）不在面板里执行，点击后交回旧的 PartyRoutes.confirm。 */
    static boolean isRoute(PartyDecisions$Action a) {
        return a.route() != null;
    }

    /** 执行前的预览（构造较重：先快照再模拟，面板重建数据时算一次并缓存）。 */
    static PartyDecisions$Preview partyPreview(int me, PartyPolitics$State st, int idx, int turn,
                                               PartyDecisions$Action a) {
        return new PartyDecisions$Preview(me, st, idx, turn, a);
    }

    /** 预览标题里的稳定度变化一行（以“稳定度”开头）；取不到返回空串。 */
    static String stabilityLine(PartyDecisions$Preview p) {
        if (p == null || p.title == null) return "";
        for (String line : p.title.split("\n")) {
            if (line.startsWith("稳定度")) return line.trim();
        }
        return "";
    }

    /** 预览标题第二行是本党支持率变化“A → B（±N 个百分点）”；取不到返回空串。 */
    static String ownRange(PartyDecisions$Preview p) {
        if (p == null || p.title == null) return "";
        String[] lines = p.title.split("\n");
        return lines.length > 1 && lines[1].contains("→") ? lines[1].trim() : "";
    }

    /** 封禁与解除封禁的固定说明：暂停或恢复参选资格、解除价格、再次封禁的等待回合；其余动作返回空串。 */
    static String banHint(Civilization civ, PartyDecisions$Action a) {
        if (a == PartyDecisions$Action.BAN) {
            return "暂停参选，可花 " + pp(PartyDecisions$Action.REPEAL.basePrice(civ)) + " 解除；再次封禁需等 "
                    + PartyDecisions.cooldown(civ, a) + " 天";
        }
        if (a == PartyDecisions$Action.REPEAL) return "恢复参选资格，支持率从 0% 起";
        return "";
    }

    static String partyDone(PartyDecisions$Action a, int price, PartyPolitics$State st, int idx) {
        return a.label + "完成 · −" + PoliticalPower.fmt(price) + " PP · 支持率 " + PartyPolitics.percent(st.shares[idx]);
    }

    /**
     * 执行一个非路线政党决议，序列与 PartyDecisions 确认回调一致：同一局、同一回合、同一状态对象 → 党名未变且状态与预览时一致
     * → 价格与目标支持率和预览一致 → 仍然可以执行 → 扣点 → apply → 重绘。成功返回 null，失败返回原因（不扣点不改状态）。
     */
    static String doParty(Game game, int me, int turn, PartyPolitics$State st, PartyPolitics$State snap, String name,
                          int idx, PartyDecisions$Action a, int price, int points) {
        if (st == null || snap == null || a == null || name == null || idx < 0 || st.parties == null
                || st.shares == null || idx >= st.parties.length || idx >= st.shares.length) {
            return "政党数据已更新，请重新查看";
        }
        if (isRoute(a)) return "该决议需要选择路线";
        if (!PartyDecisions.current(game, me, turn, st)) return "已跨日或已切换国家，请重新确认";
        Civilization civ = game.getCiv(me);
        if (!name.equals(st.parties[idx]) || !PartyDecisions.matches(st, snap)) return stale();
        if (price != PartyDecisions.price(me, st, idx, a)) return stale();
        if (points != PartyDecisions.targetShare(st.shares[idx], a.supportChange(civ))) return stale();
        if (PartyDecisions.unavailable(me, st, idx, turn, a) != null) return stale();
        if (!PoliticalPower.spend(me, price)) return stale();
        PartyDecisions.apply(civ, st, idx, turn, a, points);
        CFG.setRender_3(true);
        done = partyDone(a, price, st, idx);
        return null;
    }

    static String stale() {
        return "政党支持率、资格或点数已变化 · 请重新查看预览";
    }

    /** PartyDecisions 旧确认回调（lambda$6）的执行段改调这里：成功提示与旧文字相同，返回 false 表示数据已变。 */
    static boolean partyLegacy(PartyDecisions$Preview p, Game game, int me, int turn, PartyPolitics$State st,
                               String name, int idx, PartyPolitics$State snap, PartyDecisions$Action a) {
        String r = doParty(game, me, turn, st, snap, name, idx, a, p.price, p.points);
        if (r != null) return false;
        FieldTouch.note(done);
        return true;
    }

    /** 提前换届：与旧菜单一致，null 为可办，否则是原因（含点数不足）。 */
    static String earlyReason(Game game, int me, PartyPolitics$State st, int cand) {
        Civilization civ = game.getCiv(me);
        String why = PartyElections.earlyBlocked(game, me, st, cand);
        if ((why == null || why.isEmpty()) && PoliticalPower.get(me) < PartyElections.cost(civ)) return "政治点数不足";
        return why == null || why.isEmpty() ? null : why;
    }

    static int earlyCost(Game game, int me) {
        return PartyElections.cost(game.getCiv(me));
    }

    /** 冷却只读：宣传与削弱共用 nextDecision，封禁用 nextBan。返回剩余回合（0 为无冷却）。 */
    static int partyWait(PartyPolitics$State st, int turn, PartyDecisions$Action a) {
        int next = a == PartyDecisions$Action.BAN ? st.nextBan
                : a == PartyDecisions$Action.CAMPAIGN || a == PartyDecisions$Action.OPPOSE ? st.nextDecision : 0;
        return Math.max(0, next - turn);
    }

    /** 本国可办的决议数（HUD 徽标同源）。 */
    static int ready(int me) {
        try {
            return PartyDecisions.readyCount(me);
        } catch (RuntimeException ex) {
            return 0;
        }
    }
}
