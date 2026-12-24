package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v400：法律与政党面板的数据层。把三类法律整理成“每个选项一行”的表（名称 / 状态 / 代价 / 效果 / 冷却或过渡 / 按钮），
 * 效果和代价直接写在行里。只读游戏数据，不写任何东西；政党决议的预览构造较重，只在重建数据时算一次并缓存在行里，
 * 绘制时不再构造。
 */
final class LawData400 {
    static final int ACT_TRADE_SET = 1;
    static final int ACT_OCC_SET = 2;
    static final int ACT_PARTY_DO = 3;
    static final int ACT_PARTY_ROUTE = 4;
    static final int ACT_OPEN_TRADE = 5;
    static final int ACT_EARLY = 6;

    static final int TONE_NORMAL = 0;
    static final int TONE_GOOD = 1;
    static final int TONE_BAD = 2;
    static final int TONE_DIM = 3;

    /** 窄按钮（只放两三个字）与宽按钮（要放得下“再点一次确认”或四个字）。 */
    static final int NARROW_DP = DipLayout400.QUICK_BUTTON_DP;
    static final int WIDE_DP = DipLayout400.TEXT_BUTTON_DP;

    private LawData400() {}

    /** 一个政党决议行背后的数据（面板重建时一次取好，执行时再按真实状态校验）。 */
    static final class PartyAct {
        Game game;
        int me;
        int turn;
        PartyPolitics$State st;
        PartyPolitics$State snap;
        String name;
        int idx;
        PartyDecisions$Action action;
        int price;
        int points;
        int cand = -1;
    }

    /**
     * 一个按钮：不可用时 reason 是点按后给出的原因；confirm 不为空表示需要二次确认，内容是“动作说明”；
     * cost 是代价（免费为 null）；sure 是确认态按钮第二行的短文字。
     */
    static final class Btn {
        final int code;
        final int param;
        final String label;
        final boolean enabled;
        final String reason;
        final String confirm;
        final boolean wide;
        String cost;
        String sure;
        /** 确认提示里补充的关键后果（支持率变化、稳定度、解封价格等）；没有为 null。 */
        String after;
        Object data;

        Btn(int code, int param, String label, boolean enabled, String reason, String confirm, boolean wide) {
            this.code = code;
            this.param = param;
            this.label = label;
            this.enabled = enabled;
            this.reason = reason;
            this.confirm = confirm;
            this.wide = wide || confirm != null;
        }

        Btn ask(String cost, String sure) {
            this.cost = cost;
            this.sure = sure;
            return this;
        }

        Btn then(String after) {
            this.after = after == null || after.isEmpty() ? null : after;
            return this;
        }

        Btn with(Object data) {
            this.data = data;
            return this;
        }

        int widthDp() {
            return wide ? WIDE_DP : NARROW_DP;
        }
    }

    /** 表里的一行。 */
    static final class Item {
        final String key;
        String name = "";
        String status = "";
        String cost = "";
        String effect = "";
        String cool = "";
        int tone = TONE_NORMAL;
        boolean head;
        final List<Btn> buttons = new ArrayList<Btn>();

        Item(String key) {
            this.key = key;
        }

        Item btn(Btn b) {
            buttons.add(b);
            return this;
        }
    }

    /** 左栏的一个类别：名称、当前值、徽标（政党为可办决议数）。 */
    static final class Cat {
        String name = "";
        String value = "";
        int badge;
    }

    /** 不可用原因：完整保留（金额、回合数、动员条件都不能截掉），放不下时由行布局折到行下方。 */
    static String why(String reason) {
        return "不能：" + (reason == null ? "" : reason);
    }

    // ------------------------------------------------------------------ 左栏与概况

    static List<Cat> categories(int me) {
        List<Cat> out = new ArrayList<Cat>();
        Cat trade = new Cat();
        trade.name = Law400.CATEGORY_NAMES[Law400.TRADE];
        trade.value = Law341.TRADE[Law400.tradeNow(me)];
        out.add(trade);
        Cat occ = new Cat();
        occ.name = Law400.CATEGORY_NAMES[Law400.OCC];
        occ.value = Law341.OCC[Law400.occNow(me)] + (Law341.progress(me) < 1.0 ? " · 过渡中" : "");
        out.add(occ);
        Cat party = new Cat();
        party.name = Law400.CATEGORY_NAMES[Law400.PARTY];
        party.badge = Law400.ready(me);
        PartyPolitics$State st = Law400.partyState(me);
        party.value = st == null ? "没有政党数据" : party.badge > 0 ? "可办 " + party.badge + " 项" : "暂无可办";
        out.add(party);
        return out;
    }

    static String points(int me) {
        String pp;
        try {
            pp = PoliticalPower.display(me);
        } catch (RuntimeException ex) {
            pp = "?";
        }
        return "政治点 " + pp;
    }

    /** 右栏顶部的一行概况：当前法、政治点、冷却或过渡进度。 */
    static String info(int cat, int me, int turn) {
        StringBuilder sb = new StringBuilder();
        try {
            if (cat == Law400.TRADE) {
                List<String> rows = Law400.tradeRows(me);
                if (!rows.isEmpty()) return Law400.flat(rows.get(0));
                sb.append("贸易法 · 当前：").append(Law341.TRADE[Law400.tradeNow(me)]).append(" · 更换 ")
                        .append(Law400.pp(Law400.TRADE_COST));
            } else if (cat == Law400.OCC) {
                int now = Law400.occNow(me);
                double progress = Law341.progress(me);
                sb.append("占领法 · 当前：").append(Law341.OCC[now]);
                if (progress < 1.0) {
                    sb.append(" · 正在从").append(Law341.OCC[Law341.occPrev(me)]).append("过渡 ")
                            .append(Math.round(progress * 100)).append("%（每日 +10%）");
                } else {
                    sb.append(" · 已完全生效 · 换法后 10 天内过渡");
                }
            } else {
                PartyPolitics$State st = Law400.partyState(me);
                sb.append("本国政党决议 · 持有 ").append(PoliticalPower.fmt(PoliticalPower.get(me))).append(" PP");
                if (st != null) sb.append(" · ").append(Law400.flat(PartyElections.schedule(CFG.game, me, st)));
            }
        } catch (RuntimeException ex) {
            // 取不到时只显示已拼出的部分
        }
        return sb.toString();
    }

    /** 底部提示条的默认说明。 */
    static String hint(int cat, int me) {
        if (cat == Law400.TRADE) {
            List<String> rows = Law400.tradeRows(me);
            String note = rows.size() > 1 ? Law400.flat(rows.get(1)) + " " : "";
            return note + "换法要连点两次确认，点别处取消。";
        }
        if (cat == Law400.OCC) {
            return "占领法决定驻军多少、抵抗与顺从，以及从占领区拿多少东西；换法后效果在 10 天内逐步生效。"
                    + "过渡中再换法会重新计时；进度未过半时，以上一部法为起点。要连点两次确认，点别处取消。";
        }
        return "每个政党有自己的决议；宣传与削弱共用冷却，封禁单独冷却；公投与内战点后要选路线。花点数的决议要连点两次确认，点别处取消。";
    }

    // ------------------------------------------------------------------ 行表

    static List<Item> rows(int cat, int me, int turn) {
        List<Item> out = new ArrayList<Item>();
        if (cat == Law400.TRADE) trade(out, me);
        else if (cat == Law400.OCC) occ(out, me);
        else party(out, me, turn);
        return out;
    }

    private static void trade(List<Item> out, int me) {
        int now = Law400.tradeNow(me);
        for (int law = 0; law < Law341.TRADE.length; law++) {
            Item a = new Item("trade" + law);
            a.name = Law341.TRADE[law];
            a.effect = Law400.tradeEffect(me, law);
            a.cool = "无冷却";
            if (law == now) {
                a.status = "当前";
                a.tone = TONE_GOOD;
                a.cost = "—";
                a.btn(new Btn(ACT_TRADE_SET, law, "当前", false, "已是当前贸易法", null, false));
            } else {
                String r = Law400.tradeReason(me, law);
                a.status = r == null ? "可颁布" : why(r);
                a.tone = r == null ? TONE_GOOD : TONE_BAD;
                a.cost = Law400.pp(Law400.TRADE_COST);
                a.btn(new Btn(ACT_TRADE_SET, law, "颁布", r == null, r, "颁布「" + Law341.TRADE[law] + "」贸易法", true)
                        .ask(a.cost, a.cost).then(a.effect));
            }
            out.add(a);
        }
        String block = CFG.SPECTATOR_MODE || !DivisionTouch.inputReady() ? "现在不能进行贸易" : null;
        Item d = new Item("tradeDesk");
        d.name = "原材料贸易";
        d.cost = "免费";
        d.effect = "打开贸易面板，按资源签进口合同、设预算与批数";
        d.cool = "合同次日生效";
        d.status = block == null ? "可打开" : why(block);
        d.tone = block == null ? TONE_GOOD : TONE_BAD;
        d.btn(new Btn(ACT_OPEN_TRADE, 0, "贸易面板", block == null, block, null, true));
        out.add(d);
    }

    private static void occ(List<Item> out, int me) {
        int now = Law400.occNow(me);
        double progress = Law341.progress(me);
        int prev = Law341.occPrev(me);
        for (int law = 0; law < Law341.OCC.length; law++) {
            Item a = new Item("occ" + law);
            a.name = Law341.OCC[law];
            a.effect = Law400.occEffect(law);
            a.cost = "免费";
            a.cool = "10 天过渡";
            if (law == now) {
                a.status = progress < 1.0 ? "过渡中 " + Math.round(progress * 100) + "%" : "当前";
                if (progress < 1.0) a.effect += "；现行（过渡插值）：" + Law400.occCurrent(me);
                a.tone = TONE_GOOD;
                a.btn(new Btn(ACT_OCC_SET, law, "当前", false, "已是当前占领法", null, false));
            } else {
                a.status = progress < 1.0 && law == prev ? "过渡来源" : "可更换";
                a.tone = TONE_NORMAL;
                a.btn(new Btn(ACT_OCC_SET, law, "更换", true, null, "更换为「" + Law341.OCC[law] + "」，10 天内逐步生效", true)
                        .ask(null, "换占领法").then(progress < 1.0
                                ? "过渡中换法会重新计时，起点是「" + Law341.OCC[progress >= 0.5 ? now : prev] + "」"
                                : "换法后重新计 10 天过渡"));
            }
            out.add(a);
        }
    }

    private static String trim(String s) {
        String t = s == null ? "" : s;
        return t.startsWith(" · ") ? t.substring(3) : t;
    }

    private static void party(List<Item> out, int me, int turn) {
        Game game = CFG.game;
        PartyPolitics$State st = Law400.partyState(me);
        if (st == null || st.parties == null || st.shares == null) {
            Item none = new Item("none");
            none.name = "没有政党数据";
            none.status = "本国没有政党系统";
            none.tone = TONE_DIM;
            out.add(none);
            return;
        }
        Civilization civ = game.getCiv(me);
        PartyPolitics$State snap = PartyDecisions.snapshot(st);
        int inc = PartyPolitics.incumbent(st);
        // 提前换届：与旧菜单最后一项一致，点后交回旧确认菜单。
        int cand = PartyElections.opposition(st);
        int cost = Law400.earlyCost(game, me);
        String early = Law400.earlyReason(game, me, st, cand);
        Item e = new Item("early");
        e.name = "提前换届" + (cand >= 0 ? " · " + PartyPolitics.displayName(st, cand) : "");
        e.cost = Law400.pp(cost);
        e.effect = "让在野的领先党提前上台，换届规则见确认页";
        e.cool = "";
        e.status = early == null ? "可办理" : why(early);
        e.tone = early == null ? TONE_GOOD : TONE_BAD;
        PartyAct ea = new PartyAct();
        ea.game = game;
        ea.me = me;
        ea.turn = turn;
        ea.st = st;
        ea.cand = cand;
        ea.name = cand >= 0 && cand < st.parties.length ? st.parties[cand] : "";
        e.btn(new Btn(ACT_EARLY, cand, "办理 ›", early == null, early, null, true).with(ea));
        out.add(e);
        // 政局：只读。
        Item s = new Item("stability");
        s.name = "政局稳定";
        s.status = "";
        s.tone = TONE_DIM;
        s.effect = Law400.flat(PartyGovernment.stabilitySummary(civ, st));
        out.add(s);
        for (int i = 0; i < st.parties.length && i < st.shares.length; i++) {
            if (st.parties[i] == null) continue;
            boolean banned = PartyPolitics.banned(st, i);
            Item h = new Item("party" + i);
            h.head = true;
            h.name = PartyPolitics.displayName(st, i);
            String suffix = trim(PartyPolitics.status(st, i, inc));
            h.status = PartyPolitics.percent(st.shares[i]) + (suffix.isEmpty() ? "" : " · " + suffix);
            h.tone = banned ? TONE_BAD : i == inc ? TONE_GOOD : TONE_NORMAL;
            List<PartyDecisions$Action> actions = Law400.partyActions(st, i);
            StringBuilder cd = new StringBuilder();
            if (actions.contains(PartyDecisions$Action.CAMPAIGN)) {
                int w = Law400.partyWait(st, turn, PartyDecisions$Action.CAMPAIGN);
                if (w > 0) cd.append("宣传冷却 ").append(w).append(" 天");
            }
            if (actions.contains(PartyDecisions$Action.BAN)) {
                int b = Law400.partyWait(st, turn, PartyDecisions$Action.BAN);
                if (b > 0) cd.append(cd.length() > 0 ? " · " : "").append("封禁冷却 ").append(b).append(" 天");
            }
            h.effect = banned ? "已被封禁：只能解除封禁" : actions.isEmpty() ? "本党没有可办决议"
                    : cd.length() == 0 ? "决议没有冷却" : cd.toString();
            out.add(h);
            for (PartyDecisions$Action a : actions) {
                out.add(action(game, me, turn, st, snap, i, a, civ));
            }
        }
    }

    /** 本党支持率变化：取预览标题里的“A → B”一行（封禁、解除封禁也是实际结果），取不到才用目标点数。 */
    private static String ownRange(PartyDecisions$Preview p, PartyPolitics$State st, int idx) {
        String own = Law400.ownRange(p);
        return own.isEmpty() ? PartyPolitics.percent(st.shares[idx]) + " → " + PartyPolitics.percent(p.points) : own;
    }

    /** 关键后果：本党支持率、稳定度变化、封禁与解封的固定说明。 */
    private static String consequence(PartyDecisions$Preview p, PartyPolitics$State st, int idx, Civilization civ,
                                      PartyDecisions$Action a) {
        StringBuilder sb = new StringBuilder("本党 ").append(ownRange(p, st, idx));
        String stab = Law400.stabilityLine(p);
        if (!stab.isEmpty()) sb.append("；").append(stab);
        String hint = Law400.banHint(civ, a);
        if (!hint.isEmpty()) sb.append("；").append(hint);
        return sb.toString();
    }

    private static String effectOf(PartyDecisions$Preview p, PartyPolitics$State st, int idx, Civilization civ,
                                   PartyDecisions$Action a) {
        StringBuilder sb = new StringBuilder(consequence(p, st, idx, civ, a));
        for (Object line : p.effects) sb.append("；").append(Law400.flat(String.valueOf(line)));
        return sb.toString();
    }

    /** 冷却栏：封禁写“冷却 N 回合”，宣传与削弱写“共用冷却 N 回合”（N 取实际值）；剩余回合在状态里说。 */
    private static String coolOf(Civilization civ, PartyDecisions$Action a) {
        if (a == PartyDecisions$Action.BAN) return "冷却 " + PartyDecisions.cooldown(civ, a) + " 天";
        if (a == PartyDecisions$Action.CAMPAIGN || a == PartyDecisions$Action.OPPOSE) {
            return "共用冷却 " + PartyDecisions.cooldown(civ, a) + " 天";
        }
        return "无冷却";
    }

    private static Item action(Game game, int me, int turn, PartyPolitics$State st, PartyPolitics$State snap, int idx,
                               PartyDecisions$Action a, Civilization civ) {
        Item it = new Item("p" + idx + "a" + a.ordinal());
        boolean route = Law400.isRoute(a);
        String r = Law400.partyReason(me, st, idx, turn, a);
        int price = Law400.partyPrice(me, st, idx, a);
        it.name = a.label;
        it.status = r == null ? "可执行" : why(r);
        it.tone = r == null ? TONE_GOOD : TONE_BAD;
        it.cost = a == PartyDecisions$Action.MAJORITY_WAR ? Law400.pp(price) + " · 需支持率过半" : Law400.pp(price);
        it.cool = coolOf(civ, a);
        String party = PartyPolitics.displayName(st, idx);
        PartyAct pa = new PartyAct();
        pa.game = game;
        pa.me = me;
        pa.turn = turn;
        pa.st = st;
        pa.snap = snap;
        pa.name = st.parties[idx];
        pa.idx = idx;
        pa.action = a;
        pa.price = price;
        if (route) {
            it.effect = Law400.flat(PartyRoutes.preview(game, me, st, idx, a.route()));
            it.btn(new Btn(ACT_PARTY_ROUTE, idx, "选择 ›", r == null, r, null, true).with(pa));
        } else {
            PartyDecisions$Preview p = Law400.partyPreview(me, st, idx, turn, a);
            pa.price = p.price;
            pa.points = p.points;
            it.cost = Law400.pp(p.price);
            it.effect = effectOf(p, st, idx, civ, a);
            it.btn(new Btn(ACT_PARTY_DO, idx, "执行", r == null, r, a.label + " · " + party, true)
                    .ask(Law400.pp(p.price), Law400.pp(p.price)).then(consequence(p, st, idx, civ, a)).with(pa));
        }
        return it;
    }
}
