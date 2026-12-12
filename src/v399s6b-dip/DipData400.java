package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v400：外交整屏面板的数据层。把游戏状态整理成国家列表和所选国家的行动表（每个行动一行，
 * 名称 / 状态 / 代价 / 效果 / 冷却或剩余 / 按钮），效果和代价直接写在行里。只读游戏数据，不写任何东西。
 */
final class DipData400 {
    static final int ACT_VOL_MINUS = 1;
    static final int ACT_VOL_PLUS = 2;
    static final int ACT_VOL_SEND = 3;
    static final int ACT_VOL_RECALL = 4;
    static final int ACT_VOL_COMMAND = 5;
    static final int ACT_VOL_SELF = 6;
    static final int ACT_GUARANTEE = 7;
    static final int ACT_GUARANTEE_REVOKE = 8;
    static final int ACT_ATTACHE = 9;
    static final int ACT_ATTACHE_RECALL = 10;
    static final int ACT_EMBARGO = 11;
    static final int ACT_LIFT = 12;
    static final int ACT_PARTY_TOGGLE = 13;
    static final int ACT_PARTY_PICK = 14;
    static final int ACT_TRADE = 15;
    static final int ACT_EQ_MINUS = 16;
    static final int ACT_EQ_PLUS = 17;
    static final int ACT_EQ_GAP = 18;
    static final int ACT_EQ_ALL = 19;
    static final int ACT_LEND_SEND = 20;
    static final int ACT_LEND_CLEAR = 21;

    static final int TONE_NORMAL = 0;
    static final int TONE_GOOD = 1;
    static final int TONE_BAD = 2;
    static final int TONE_DIM = 3;

    static final int STYLE_TEXT = 0;
    static final int STYLE_SIGN = 1;
    static final int STYLE_QUICK = 2;

    static final int EQUIPMENT = 6;

    private DipData400() {}

    /**
     * 一个按钮：不可用时 reason 是点按后给出的原因；confirm 不为空表示需要二次确认，内容是“动作说明”
     * （写明后果）；cost 是代价（免费动作为 null）；sure 是确认态按钮第二行的短文字。
     */
    static final class Btn {
        final int code;
        final int param;
        final String label;
        final boolean enabled;
        final String reason;
        final String confirm;
        final int style;
        String cost;
        String sure;

        Btn(int code, int param, String label, boolean enabled, String reason, String confirm, int style) {
            this.code = code;
            this.param = param;
            this.label = label;
            this.enabled = enabled;
            this.reason = reason;
            this.confirm = confirm;
            this.style = style;
        }

        /** 登记确认态的代价和按钮短文字。 */
        Btn ask(String cost, String sure) {
            this.cost = cost;
            this.sure = sure;
            return this;
        }

        /** 需要二次确认的按钮要放得下“再点一次确认”，宽；其余文字按钮只放两三个字，窄。 */
        int widthDp() {
            return style == STYLE_SIGN ? DipLayout400.SIGN_BUTTON_DP
                    : style == STYLE_QUICK || confirm == null ? DipLayout400.QUICK_BUTTON_DP
                    : DipLayout400.TEXT_BUTTON_DP;
        }
    }

    /** 行动表的一行。 */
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

    static final class Country {
        int civ;
        String name = "";
        float relation;
        boolean war;
        boolean ally;
        boolean neighbor;
        int provinces;
        String tag = "";
    }

    // ------------------------------------------------------------------ 国家列表

    static final int SORT_NEAR = 0;
    static final int SORT_RELATION = 1;
    static final int SORT_WAR = 2;
    static final String[] SORT_NAMES = {"接壤", "关系", "战争"};
    static final String[] FILTER_NAMES = {"全部", "邻国", "交战", "盟友"};

    static boolean visible(Game g, int id) {
        try {
            return CFG.FOG_OF_WAR < 2 || g.getPlayer(CFG.PLAYER_TURNID).getMetCivilization(id);
        } catch (RuntimeException ex) {
            return true;
        }
    }

    static Set<Integer> neighbors(Game g, int me) {
        Set<Integer> out = new HashSet<Integer>();
        try {
            Civilization c = g.getCiv(me);
            for (int i = 0; i < c.getNumOfProvinces(); i++) {
                Province p = g.getProvince(c.getProvinceID(i));
                if (p == null) continue;
                for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                    Province q = g.getProvince(p.getNeighboringProvinces(k));
                    if (q != null && !q.getSeaProvince() && q.getCivID() > 0 && q.getCivID() != me) out.add(q.getCivID());
                }
            }
        } catch (RuntimeException ex) {
            // 取不到邻国时按非接壤处理
        }
        return out;
    }

    static List<Country> countries(int me, Set<Integer> near, int sort, int filter) {
        List<Country> out = new ArrayList<Country>();
        Game g = CFG.game;
        if (g == null) return out;
        for (int id = 1; id < g.getCivsSize(); id++) {
            try {
                if (id == me || !Dip400.live(id) || !visible(g, id)) continue;
                Country c = new Country();
                c.civ = id;
                c.name = Dip345.name(id);
                c.relation = g.getCivRelation_OfCivB(me, id);
                c.war = g.getCivsAtWar(me, id);
                c.ally = g.isAlly(me, id);
                c.neighbor = near != null && near.contains(id);
                c.provinces = g.getCiv(id).getNumOfProvinces();
                if (c.war) c.tag = "交战";
                else if (c.ally) c.tag = "同盟";
                else if (c.neighbor) c.tag = "邻国";
                if (filter == 1 && !c.neighbor) continue;
                if (filter == 2 && !c.war) continue;
                if (filter == 3 && !c.ally) continue;
                out.add(c);
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
        final int mode = sort;
        Collections.sort(out, new Comparator<Country>() {
            public int compare(Country a, Country b) {
                if (mode == SORT_RELATION) {
                    int r = Float.compare(b.relation, a.relation);
                    if (r != 0) return r;
                } else if (mode == SORT_WAR) {
                    if (a.war != b.war) return a.war ? -1 : 1;
                    int r = Float.compare(a.relation, b.relation);
                    if (r != 0) return r;
                } else {
                    int ra = a.war ? 0 : a.neighbor ? 1 : 2;
                    int rb = b.war ? 0 : b.neighbor ? 1 : 2;
                    if (ra != rb) return ra - rb;
                }
                if (a.provinces != b.provinces) return b.provinces - a.provinces;
                return a.civ - b.civ;
            }
        });
        return out;
    }

    // ------------------------------------------------------------------ 概况

    static String signed(float v) {
        int n = Math.round(v);
        return (n > 0 ? "+" : "") + n;
    }

    static String tenths(int v) {
        return (v / 10) + "." + Math.abs(v % 10);
    }

    static String points(int me) {
        String pp;
        try {
            pp = PoliticalPower.display(me);
        } catch (RuntimeException ex) {
            pp = "?";
        }
        int dip = 0;
        try {
            dip = CFG.game.getCiv(me).getDiplomacyPoints();
        } catch (RuntimeException ex) {
            dip = 0;
        }
        StringBuilder sb = new StringBuilder("政治点 ").append(pp).append(" · 外交点 ").append(tenths(dip));
        // 世界紧张度与志愿军名额是外交部门原菜单里的信息；优先级低，放在最后（头部放不下时 fit 先截掉它们）。
        try {
            sb.append(" · 世界紧张度 ").append(Math.round(WorldTension.get())).append('%');
        } catch (RuntimeException ex) {
            // 取不到时不写这一段
        }
        try {
            int limit = Vol340.limit(me);
            if (limit > 0) sb.append(" · 志愿军 ").append(Vol340.abroad(me)).append('/').append(limit);
        } catch (RuntimeException ex) {
            // 取不到时不写这一段
        }
        return sb.toString();
    }

    /** 所选国家的一行概况：关系、交战 / 同盟、禁运、武官、志愿军。 */
    static String info(int me, int t) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append(Dip345.name(t)).append(" · 关系 ").append(signed(CFG.game.getCivRelation_OfCivB(me, t)));
            if (Dip400.war(me, t)) sb.append(" · 交战中");
            else if (Dip400.ally(me, t)) sb.append(" · 同盟");
            if (Dip345.blocked(me, t)) sb.append(Dip345.embargoed(me, t) ? " · 禁运中" : " · 被禁运");
            if (Dip345.attache(me, t)) sb.append(" · 武官驻在");
            int left = Dip400.guaranteeLeft(me, t);
            if (left > 0) sb.append(" · 保障 ").append(left).append(" 回合");
        } catch (RuntimeException ex) {
            // 取不到时只显示国名
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 志愿军

    static int volunteersAt(int me, int t) {
        int n = 0;
        try {
            for (Object o : DivisionRuntime.state(t).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == me) n++;
            }
        } catch (RuntimeException ex) {
            n = 0;
        }
        return n;
    }

    static int volunteersMoving(int me, int t) {
        int n = 0;
        try {
            for (Object o : DivisionRuntime.state(t).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d != null && d.volunteerFrom340 == me && d.volunteerTransit343 > 0) n++;
            }
        } catch (RuntimeException ex) {
            n = 0;
        }
        return n;
    }

    /** 不能派志愿军的原因（null 为可以），文字与 Dip345.volunteers 一致。 */
    static String volunteerWhy(int me, int t) {
        if (!Dip400.atWar(t)) return "对方没有在打仗";
        if (Vol340.limit(me) <= 0) return "本国不足 " + Vol340.REQUIRED + " 个师";
        if (Dip400.war(me, t)) return "两国正在交战";
        if (Vol340.involved(me, t)) {
            Game g = CFG.game;
            for (int e = 1; e < g.getCivsSize(); e++) {
                if (e == me || e == t || !g.getCivsAtWar(t, e)) continue;
                if (g.getCivsAtWar(me, e)) return "本国正与对方共同对敌作战";
            }
            return "对方的敌国与本国有盟约或从属关系";
        }
        if (Vol340.room(me, t) <= 0) return "已达上限（本国每 20 个师 1 个，对方每 7 省 1 个）";
        return null;
    }

    // ------------------------------------------------------------------ 行动表

    static String shortWhy(String why) {
        return "不能：" + Dip345.shorten(why);
    }

    /** 构建所选国家 t 的全部行（本国 me）。volN 为志愿军数量，qty 为各装备类的赠送数量，partyOpen 为政党列表是否展开。 */
    static List<Item> rows(int me, int t, int volN, int[] qty, boolean partyOpen) {
        List<Item> out = new ArrayList<Item>();
        volunteers(out, me, t, volN);
        guarantee(out, me, t);
        attache(out, me, t);
        embargo(out, me, t);
        party(out, me, t, partyOpen);
        trade(out, me, t);
        lend(out, me, t, qty);
        return out;
    }

    private static void volunteers(List<Item> out, int me, int t, int volN) {
        String why = null;
        int room = 0;
        try {
            why = volunteerWhy(me, t);
            room = why == null ? Vol340.room(me, t) : 0;
        } catch (RuntimeException ex) {
            why = "暂时无法判断";
        }
        Item a = new Item("vol");
        a.name = "派遣志愿军";
        a.cost = "免费";
        a.effect = "本国补给，每 20 个师可派 1 个，派出后 " + Vol340.TRANSIT + " 回合到达";
        a.cool = "";
        if (why == null) {
            int n = Math.max(1, Math.min(volN, room));
            a.status = "可派 " + room + " 个师";
            a.tone = TONE_GOOD;
            a.effect = "派 " + n + " 个师，本国补给，" + Vol340.TRANSIT + " 回合后到达";
            a.btn(new Btn(ACT_VOL_MINUS, 0, "−", n > 1, "已是最少 1 个师", null, STYLE_SIGN));
            a.btn(new Btn(ACT_VOL_PLUS, 0, "+", n < room, "已达可派上限", null, STYLE_SIGN));
            a.btn(new Btn(ACT_VOL_SEND, n, "派出", true, null, null, STYLE_TEXT));
        } else {
            a.status = shortWhy(why);
            a.tone = TONE_BAD;
            a.btn(new Btn(ACT_VOL_SEND, 0, "派出", false, why, null, STYLE_TEXT));
        }
        out.add(a);
        int total = volunteersAt(me, t);
        if (total > 0) {
            int moving = volunteersMoving(me, t);
            int self = 0;
            try {
                self = Vol343.count(me, t);
            } catch (RuntimeException ex) {
                self = 0;
            }
            Item b = new Item("volAt");
            b.name = "在该国的志愿军";
            b.status = total + " 个师" + (moving > 0 ? " · 在途 " + moving : "");
            b.tone = TONE_GOOD;
            b.cost = "免费";
            b.effect = self > 0 ? "你在地图上指挥，可召回或交给对方" : "对方电脑指挥，可收回指挥权";
            b.cool = "召回 " + Vol340.TRANSIT + " 回合";
            b.btn(new Btn(ACT_VOL_RECALL, total, "召回", true, null,
                    "召回 " + total + " 个师，" + Vol340.TRANSIT + " 回合后回国", STYLE_TEXT)
                    .ask(null, "召回 " + total + " 个师"));
            if (self > 0) b.btn(new Btn(ACT_VOL_COMMAND, 0, "指挥", true, null, null, STYLE_TEXT));
            b.btn(new Btn(ACT_VOL_SELF, 0, self > 0 ? "交对方" : "收回", true, null, null, STYLE_TEXT));
            out.add(b);
        }
    }

    private static void guarantee(List<Item> out, int me, int t) {
        String why = Dip400.blockGuarantee(me, t);
        int left = Dip400.guaranteeLeft(me, t);
        int turns = left > 0 || why == null ? Dip400.guaranteeTurns() : 0;
        Item a = new Item("guarantee");
        a.name = "保障独立";
        a.cost = "0.5 外交点";
        a.effect = "对方被宣战时，你被召唤参战";
        a.cool = left > 0 ? "剩 " + left + " 回合" : turns > 0 ? "有效 " + turns + " 回合" : "";
        boolean full = left > 0 && left >= turns;
        if (left > 0) {
            a.status = "保障中";
            a.tone = TONE_GOOD;
        } else if (why == null) {
            a.status = "可保障";
            a.tone = TONE_GOOD;
        } else {
            a.status = shortWhy(why);
            a.tone = TONE_BAD;
        }
        String reason = why != null ? why : full ? "当前保障已超过一次完整期限" : null;
        a.btn(new Btn(ACT_GUARANTEE, 0, left > 0 ? "延长" : "保障", reason == null, reason,
                left > 0 ? "延长对方的独立保障" : "保障对方独立", STYLE_TEXT).ask("0.5 外交点", "0.5 外交点"));
        if (left > 0) {
            a.btn(new Btn(ACT_GUARANTEE_REVOKE, 0, "撤销", true, null, "撤销保障，已投入的 0.5 外交点不退",
                    STYLE_TEXT).ask(null, "撤销保障"));
        }
        out.add(a);
    }

    private static void attache(List<Item> out, int me, int t) {
        boolean has = Dip345.attache(me, t);
        Item a = new Item("attache");
        a.name = has ? "武官已驻在" : "派遣武官";
        a.cost = has ? "免费" : Dip345.ATTACHE_PP + " PP";
        a.effect = "关系 +10 · 看到精确情报";
        a.cool = "对方停战后回国";
        if (has) {
            a.status = "已派驻";
            a.tone = TONE_GOOD;
            a.btn(new Btn(ACT_ATTACHE_RECALL, 0, "召回", true, null,
                    "召回武官，放弃已投入的 " + Dip345.ATTACHE_PP + " PP", STYLE_TEXT).ask(null, "召回武官"));
        } else {
            String why = Dip400.blockAttache(me, t);
            a.status = why == null ? "可派驻" : shortWhy(why);
            a.tone = why == null ? TONE_GOOD : TONE_BAD;
            a.btn(new Btn(ACT_ATTACHE, 0, "派驻", why == null, why, "派驻武官", STYLE_TEXT)
                    .ask(Dip345.ATTACHE_PP + " PP", Dip345.ATTACHE_PP + " PP"));
        }
        out.add(a);
    }

    private static void embargo(List<Item> out, int me, int t) {
        boolean on = Dip345.embargoed(me, t);
        Item a = new Item("embargo");
        a.name = on ? "禁运中" : "禁运";
        a.cost = on ? "免费解除" : Dip345.EMBARGO_PP + " PP";
        a.effect = "关系 −20 · 断双方原料贸易";
        a.cool = Dip345.embargoed(t, me) ? "对方也在禁运" : "盟友间自动解除";
        if (on) {
            a.status = "已禁运";
            a.tone = TONE_BAD;
            a.btn(new Btn(ACT_LIFT, 0, "解禁", true, null,
                    "解除禁运，禁运作废，已付的 " + Dip345.EMBARGO_PP + " PP 不退", STYLE_TEXT).ask(null, "解除禁运"));
        } else {
            String why = Dip400.blockEmbargo(me, t);
            a.status = why == null ? "可禁运" : shortWhy(why);
            a.tone = why == null ? TONE_GOOD : TONE_BAD;
            a.btn(new Btn(ACT_EMBARGO, 0, "禁运", why == null, why, "禁运该国，断双方原料贸易", STYLE_TEXT)
                    .ask(Dip345.EMBARGO_PP + " PP", Dip345.EMBARGO_PP + " PP"));
        }
        out.add(a);
    }

    private static void party(List<Item> out, int me, int t, boolean open) {
        String why = Dip400.blockParty(me, t);
        int wait = Dip400.partyWait(me, t);
        Item a = new Item("party");
        a.name = "支持政党";
        a.cost = Dip345.PARTY_PP + " PP";
        a.effect = "支持率 +3% · 非执政党关系 −5";
        a.cool = wait > 0 ? "冷却 " + wait + " 回合" : "每 " + Dip345.PARTY_COOLDOWN + " 回合 1 次";
        a.status = why == null ? "可支持" : shortWhy(why);
        a.tone = why == null ? TONE_GOOD : TONE_BAD;
        a.btn(new Btn(ACT_PARTY_TOGGLE, 0, open ? "收起" : "选政党", why == null, why, null, STYLE_TEXT));
        out.add(a);
        if (!open || why != null) return;
        PartyPolitics$State st = Dip400.party(t);
        if (st == null) return;
        int inc = PartyPolitics.incumbent(st);
        for (int i = 0; i < st.parties.length && i < st.shares.length; i++) {
            if (!Dip400.partyOk(st, i)) continue;
            String n;
            try {
                n = PartyPolitics.displayName(st, i);
            } catch (RuntimeException ex) {
                n = st.parties[i];
            }
            Item p = new Item("party" + i);
            p.name = (i == inc ? "执政 · " : "") + n;
            p.status = "支持率 " + PartyPolitics.percent(st.shares[i]);
            p.cost = Dip345.PARTY_PP + " PP";
            p.effect = i == inc ? "+3% · 关系不变" : "+3% · 关系 −5";
            p.tone = i == inc ? TONE_GOOD : TONE_NORMAL;
            p.btn(new Btn(ACT_PARTY_PICK, i, "支持", true, null, "支持「" + n + "」", STYLE_TEXT)
                    .ask(Dip345.PARTY_PP + " PP", Dip345.PARTY_PP + " PP"));
            out.add(p);
        }
    }

    private static void trade(List<Item> out, int me, int t) {
        String why = !Dip400.known(me, t) ? "尚未与该国接触" : Dip400.war(me, t) ? "两国正在交战"
                : Dip345.blocked(me, t) ? "两国之间有禁运" : null;
        Item a = new Item("trade");
        a.name = "原材料贸易";
        a.cost = "免费";
        a.effect = "打开贸易面板，按资源签进口合同";
        a.cool = "合同下回合生效";
        a.status = why == null ? "可贸易" : shortWhy(why);
        a.tone = why == null ? TONE_GOOD : TONE_BAD;
        a.btn(new Btn(ACT_TRADE, 0, "贸易", why == null, why, null, STYLE_TEXT));
        out.add(a);
    }

    static String blockGap(int me, int t, String why) {
        if (why != null) return why;
        return DiplomaticIntel.exact(me, t) ? null : "没有对方的精确情报";
    }

    static int gap(double[] d, int k) {
        return d != null && k < d.length ? (int) Math.max(0, Math.floor(d[k])) : 0;
    }

    static long total(int[] qty) {
        long n = 0;
        for (int v : qty) n += Math.max(0, v);
        return n;
    }

    private static void lend(List<Item> out, int me, int t, int[] qty) {
        String why = Dip400.blockLend(me, t);
        String gapBlock = blockGap(me, t, why);
        double[] def = gapBlock == null ? Ai355.deficit(t) : null;
        long picked = total(qty);
        Item h = new Item("lend");
        h.head = true;
        h.name = "租借法案";
        h.cost = "转出库存";
        h.effect = "逐类选数量，再点本行“赠送”";
        h.cool = "不可退回";
        h.status = why == null ? "已选 " + picked + " 件" : shortWhy(why);
        h.tone = why == null ? TONE_GOOD : TONE_BAD;
        boolean anyGap = false;
        for (int k = 0; k < EQUIPMENT && k < Equipment.NAMES.length; k++) {
            if (Dip400.stock(me, k) >= 1 && gap(def, k) > 0) anyGap = true;
        }
        h.btn(new Btn(ACT_EQ_GAP, -1, "按缺口", anyGap,
                gapBlock != null ? gapBlock : "对方没有缺口，或本国没有对应库存", null, STYLE_QUICK));
        h.btn(new Btn(ACT_LEND_CLEAR, 0, "清零", picked > 0, "还没有选数量", null, STYLE_QUICK));
        String reason = why != null ? why : picked <= 0 ? "先用 + 或 按缺口 选数量" : null;
        h.btn(new Btn(ACT_LEND_SEND, 0, "赠送", reason == null, reason,
                "赠送 " + picked + " 件装备，库存转出不可退回", STYLE_TEXT).ask(null, "赠送 " + picked + " 件"));
        out.add(h);
        int shown = 0;
        for (int k = 0; k < EQUIPMENT && k < Equipment.NAMES.length; k++) {
            int stock = Dip400.stock(me, k);
            if (stock < 1) continue;
            shown++;
            int q = Math.max(0, Math.min(qty[k], stock));
            int gap = gap(def, k);
            Item e = new Item("eq" + k);
            e.name = Equipment.NAMES[k];
            e.status = "库存 " + stock;
            e.cost = gapBlock == null ? "缺口 " + gap : "缺口未知";
            e.effect = "赠 " + q + " 件";
            e.tone = q > 0 ? TONE_GOOD : TONE_NORMAL;
            // 紧凑排布：每行只放 − + 全部，“按缺口”一键放在租借标题行，避免按钮占满整行文字区。
            e.btn(new Btn(ACT_EQ_MINUS, k, "−", q > 0, "已是 0 件", null, STYLE_SIGN));
            e.btn(new Btn(ACT_EQ_PLUS, k, "+", q < stock, "已是全部库存", null, STYLE_SIGN));
            e.btn(new Btn(ACT_EQ_ALL, k, "全部", true, null, null, STYLE_QUICK));
            out.add(e);
        }
        if (shown == 0) {
            Item none = new Item("eqNone");
            none.name = "没有可赠送的装备";
            none.status = "库存不足 1 件";
            none.tone = TONE_DIM;
            out.add(none);
        }
    }
}
