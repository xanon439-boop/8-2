package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * v400：看板三页（政治、建设、海军）的取数与按钮动作。详情交给原窗口，快捷操作调用原有规则。
 * 每张卡片单独取数，一张出错只把那张换成“暂时无法读取”，不影响其他卡片。
 */
final class BoardData400 {
    static final int POLITICS = 0;
    static final int INDUSTRY = 1;
    static final int NAVY = 2;

    static final int ACT_FOCUS = 1;
    static final int ACT_ADVISORS = 2;
    static final int ACT_DECISIONS = 3;
    static final int ACT_ECONOMY = 4;
    static final int ACT_CONSCRIPTION = 5;
    static final int ACT_LAWS = 6;
    static final int ACT_OCC = 7;
    static final int ACT_BUILD = 11;
    static final int ACT_PRODUCTION = 12;
    static final int ACT_SHIPS = 13;
    static final int ACT_TRADE = 14;
    static final int ACT_RESERVE_LAUNCH = 21;
    static final int ACT_RESERVE_MERGE = 22;
    static final int ACT_FLEET_UI = 23;
    static final int ACT_AUTO_CIV = 31;
    static final int ACT_AUTO_MIL = 32;
    static final int ACT_AUTO_DOCK = 33;
    static final int ACT_REF_QUEUE = 34;
    static final int ACT_REF_CANCEL = 35;
    static final int ACT_AUTO_RESEARCH = 36;
    static final int ACT_PARTY = 41;
    static final int ACT_SPIRITS = 42;
    static final int ACT_INTEL = 43;
    static final int ACT_LAW_ALL = 44;
    static final int ACT_LAW_TRADE = 45;
    static final int ACT_TECH = 46;
    static final int ACT_DIP = 47;
    static final int ACT_ARMY = 48;
    /** 第 i 支舰队的“指挥”是 ACT_FLEET + i。 */
    static final int ACT_FLEET = 100;

    private static final int T = BoardLayout400.TONE_TEXT;
    private static final int DIM = BoardLayout400.TONE_DIM;
    private static final int GOOD = BoardLayout400.TONE_GOOD;
    private static final int BAD = BoardLayout400.TONE_BAD;
    private static final int GOLD = BoardLayout400.TONE_GOLD;

    private BoardData400() {}

    /** 一页的快照：概况一行、卡片，以及海军页按钮要用到的舰队条目。 */
    static final class Page {
        int page;
        int civ;
        int turn;
        String stats = "";
        final List<BoardLayout400.Card> cards = new ArrayList<BoardLayout400.Card>();
        final List<Naval338$Item> fleets = new ArrayList<Naval338$Item>();
        NavalRules$SavedState naval;
    }

    static Page build(int page, int civ) {
        Page p = new Page();
        p.page = page;
        p.civ = civ;
        p.turn = Game_Calendar.TURN_ID;
        if (page == POLITICS) politics(p);
        else if (page == INDUSTRY) industry(p);
        else navy(p);
        return p;
    }

    private static BoardLayout400.Card broken(String title) {
        BoardLayout400.Card c = new BoardLayout400.Card(title);
        c.add("暂时无法读取", "").tone(DIM);
        return c;
    }

    private static Civilization civ(int id) {
        return CFG.game.getCiv(id);
    }

    static String pct(double v) {
        return Math.round(v * 1000.0) / 10.0 + "%";
    }

    static String num(double v) {
        try {
            return IndustryRules.countText(v);
        } catch (RuntimeException ex) {
            return String.valueOf(Math.round(v));
        }
    }

    // ------------------------------------------------------------------ 政治

    private static void politics(Page p) {
        int me = p.civ;
        String pp;
        try {
            pp = PoliticalPower.display(me);
        } catch (RuntimeException ex) {
            pp = "?";
        }
        p.stats = "政治 · " + Dept314.name(me) + " · 政治点 " + pp;
        try {
            p.cards.add(government(me, pp));
        } catch (RuntimeException ex) {
            p.cards.add(broken("政府"));
        }
        try {
            p.cards.add(focus(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("国策"));
        }
        try {
            p.cards.add(laws(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("法案"));
        }
        try {
            p.cards.add(advisors(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("内阁顾问"));
        }
        try {
            p.cards.add(decisions(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("决议"));
        }
        p.cards.add(research(me));
    }

    private static BoardLayout400.Card government(int me, String pp) {
        BoardLayout400.Card c = new BoardLayout400.Card("政府").button("国力情报 ›", ACT_INTEL);
        String name = "查看政党";
        String share = "";
        PartyPolitics$State st = Law400.partyState(me);
        if (st != null) {
            int ruling = PartyPolitics.incumbent(st);
            if (ruling >= 0) {
                name = PartyPolitics.displayName(st, ruling);
                if (st.shares != null && ruling < st.shares.length) share = PartyPolitics.percent(st.shares[ruling]);
            }
        }
        c.add("执政党", name).tone(GOLD).action(ACT_PARTY).detail(share.isEmpty() ? null : "支持率 " + share);
        int count = 0;
        Civilization country = civ(me);
        if (country != null) {
            for (int i = 0; i < country.getBonusesSize(); i++) {
                CivBonus_GameData b = country.getBonus(i);
                if (b != null && b.BONUS_TYPE == CivBonus_Type.BONUS) count++;
            }
        }
        c.add("民族精神", count > 0 ? count + " 项" : "暂无").action(ACT_SPIRITS);
        int gain = 0;
        try {
            gain = PoliticalPower.gainPerTurn(me);
        } catch (RuntimeException ex) {
            gain = 0;
        }
        c.add("政治点", pp + (gain != 0 ? " · 每回合 " + (gain > 0 ? "+" : "") + PoliticalPower.fmt(gain) : ""));
        try {
            String s = Top397w.stability(civ(me));
            if (s != null && !s.isEmpty()) c.add("民心", "").detail(s);
        } catch (RuntimeException ex) {
            // 民心读不到时不显示这一行
        }
        return c;
    }

    private static BoardLayout400.Card focus(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("国策").button("国策树 ›", ACT_FOCUS);
        FocusTrees$CountryState st = FocusTrees.state(me);
        List tree = FocusTrees.treeFor(me);
        FocusTrees$Node node = st.activeId == null || tree == null ? null : FocusTrees.findNode(tree, st.activeId);
        if (node == null) {
            c.add("当前国策", "未选择").tone(BAD).detail("国策树里选一项开始，完成后获得奖励。");
        } else {
            BoardLayout400.Line l = c.add("当前国策", node.name).tone(GOLD);
            String dur = "";
            try {
                dur = FocusClock391.durationLabel(node);
            } catch (RuntimeException ex) {
                dur = "";
            }
            if (node.krDays391 < 0 && node.turns > 0) {
                l.bar(st.progress / (float) node.turns, GOLD);
                dur = st.progress + " / " + node.turns + " 回合" + (dur.isEmpty() ? "" : " · " + dur);
            }
            String effects = "";
            try {
                effects = FocusTrees.effectsSummary(node);
            } catch (RuntimeException ex) {
                effects = "";
            }
            l.detail(join(dur, effects));
        }
        int done = st.completed == null ? 0 : st.completed.size();
        int total = tree == null ? 0 : tree.size();
        c.add("已完成", (total > 0 ? done + " / " + total : String.valueOf(done)) + " 项").tone(DIM)
                .bar(total > 0 ? done / (float) total : -1f, GOOD);
        return c;
    }

    private static BoardLayout400.Card laws(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("法案").button("法案总台 ›", ACT_LAW_ALL);
        Civilization civ = civ(me);
        int eco = EconomyRules.law(civ);
        String ecoName = eco >= 0 && eco < EconomyRules.NAMES.length ? EconomyRules.NAMES[eco] : "?";
        int cool = 0;
        try {
            cool = EconomyRules.cooldown(civ);
        } catch (RuntimeException ex) {
            cool = 0;
        }
        String ecoEffect = "";
        try {
            ecoEffect = EconomyRules.effects(eco);
        } catch (RuntimeException ex) {
            ecoEffect = "";
        }
        c.add("经济法案", ecoName).tone(GOLD).action(ACT_ECONOMY)
                .detail(join(cool > 0 ? "冷却 " + cool + " 回合" : "", ecoEffect));
        int con = ManpowerSupport.law(civ);
        String conName = con >= 0 && con < ManpowerSupport.LAWS.length ? ManpowerSupport.LAWS[con] : "?";
        String rate = con >= 0 && con < ManpowerSupport.RATES.length ? "可征人口 " + pct(ManpowerSupport.RATES[con]) : "";
        c.add("征兵法案", conName).tone(GOLD).action(ACT_CONSCRIPTION).detail(rate.isEmpty() ? null : rate);
        String trade = "";
        String occ = "";
        try {
            for (LawData400.Cat cat : LawData400.categories(me)) {
                if (cat.name.startsWith("贸易")) trade = cat.value;
                else if (cat.name.startsWith("占领")) occ = cat.value;
            }
        } catch (RuntimeException ex) {
            trade = "";
        }
        c.add("贸易法", trade).tone(GOLD).action(ACT_LAW_TRADE);
        c.add("占领法", occ).tone(GOLD).action(ACT_OCC);
        return c;
    }

    private static BoardLayout400.Card advisors(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("内阁顾问").button("顾问 ›", ACT_ADVISORS);
        String[] slots = Advisors.slots(me);
        int filled = 0;
        if (slots != null) {
            for (int i = 0; i < slots.length; i++) {
                String id = slots[i];
                Advisors$Advisor a = id == null || id.isEmpty() ? null : Advisors.get(id);
                if (a == null) {
                    c.add("槽位 " + (i + 1), "空缺").tone(DIM);
                    continue;
                }
                filled++;
                String eff = "";
                try {
                    eff = Advisors.effectsText(a);
                } catch (RuntimeException ex) {
                    eff = "";
                }
                c.add(a.role == null || a.role.isEmpty() ? "槽位 " + (i + 1) : a.role, a.name).tone(GOLD)
                        .detail(eff.isEmpty() ? null : eff);
            }
        }
        if (slots == null || slots.length == 0) c.add("顾问", "没有槽位").tone(DIM);
        else if (filled == 0) c.lines.get(0).detail("点“顾问 ›”任命，首次聘用要花政治点。");
        return c;
    }

    private static BoardLayout400.Card decisions(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("决议").button("决议 ›", ACT_DECISIONS);
        int ready = 0;
        try {
            ready = DecisionDesk.readyCount(me);
        } catch (RuntimeException ex) {
            ready = 0;
        }
        c.add("可执行的决议", ready > 0 ? ready + " 项" : "暂无").tone(ready > 0 ? GOOD : DIM);
        boolean hasParty = Law400.partyState(me) != null;
        int party = hasParty ? Law400.ready(me) : 0;
        BoardLayout400.Line partyLine = c.add("本国政党决议", hasParty && party > 0 ? party + " 项" : "暂无")
                .tone(hasParty && party > 0 ? GOOD : DIM);
        if (hasParty) partyLine.action(ACT_LAWS);
        return c;
    }

    private static BoardLayout400.Card research(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("科研快捷").button("科技树 ›", ACT_TECH);
        try {
            String[] summary = Research310.summary(me);
            if (summary != null) {
                for (String line : summary) {
                    if (line != null && !line.isEmpty()) c.add("", "").detail(line);
                }
            }
        } catch (RuntimeException ex) {
            c.add("暂时无法读取", "").tone(DIM);
        }
        c.add("一键安排空闲科研", "自动填槽").tone(GOOD).action(ACT_AUTO_RESEARCH)
                .detail("点按自动填满全部空闲科研槽位");
        return c;
    }

    // ------------------------------------------------------------------ 建设

    private static void industry(Page p) {
        int me = p.civ;
        IndustryRules$Labor labor = IndustryRules.labor(me);
        p.stats = "建设 · " + Dept314.name(me) + " · 民工空闲 " + num(labor.idle) + " / " + num(labor.total)
                + " · 施工速度 " + pct(IndustryRules.factorySpeed(me));
        try {
            p.cards.add(civilian(me, labor));
        } catch (RuntimeException ex) {
            p.cards.add(broken("民用工厂（民工）"));
        }
        try {
            p.cards.add(autoConstruction(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("自动施工总控"));
        }
        try {
            p.cards.add(military(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("军工与船坞"));
        }
        try {
            p.cards.add(stocks(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("库存与产出"));
        }
        try {
            p.cards.add(queue(me));
        } catch (RuntimeException ex) {
            p.cards.add(broken("建造队列"));
        }
    }

    private static BoardLayout400.Card civilian(int me, IndustryRules$Labor l) {
        BoardLayout400.Card c = new BoardLayout400.Card("民用工厂（民工）").button("建造 ›", ACT_BUILD);
        double total = Math.max(0.0001, l.total + l.consumer);
        double build = l.factoryBuild + l.nativeBuild + l.dockBuild;
        BoardLayout400.Line bar = c.add("民工去向", num(l.total + l.consumer) + " 座");
        bar.segs = new float[] {(float) (l.consumer / total), (float) (build / total), (float) (l.repair / total),
                (float) (l.idle / total)};
        bar.segTones = new int[] {DIM, GOLD, BAD, GOOD};
        bar.detail("灰：消费品 " + num(l.consumer) + " · 金：施工 " + num(build) + " · 红：修复 " + num(l.repair)
                + " · 绿：空闲 " + num(l.idle));
        c.add("消费品占用", pct(IndustryRules.consumerRate(me))).tone(DIM)
                .detail("维持民生要占用一部分民工，经济法案越偏战时占用越少。");
        c.add("空闲民工", num(l.idle) + " / " + num(l.total) + " 座").tone(l.idle > 0.5 ? GOOD : DIM)
                .bar((float) (l.idle / Math.max(0.0001, l.total)), GOOD);
        c.add("工厂施工速度", pct(IndustryRules.factorySpeed(me)));
        return c;
    }

    private static BoardLayout400.Line toggle(BoardLayout400.Card c, String label, boolean enabled, int action) {
        return c.add(label, enabled ? "开" : "关").tone(enabled ? GOOD : DIM).action(action);
    }

    private static BoardLayout400.Card autoConstruction(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("自动施工总控").button("建造 ›", ACT_BUILD);
        toggle(c, "自动建民用工厂", IndustryRules.autoEnabled(me, false), ACT_AUTO_CIV)
                .detail("点按原地切换，下次结算自动排单");
        toggle(c, "自动建军用工厂", IndustryRules.autoEnabled(me, true), ACT_AUTO_MIL);
        toggle(c, "自动扩建船坞", NavalRules.autoDockyardEnabled(me), ACT_AUTO_DOCK);
        try {
            String status = IndustryRules.autoStatus(me);
            if (status != null && !status.isEmpty()) c.add("", "").detail(status);
        } catch (RuntimeException ex) {
            // 状态说明读不到时仍可切换。
        }
        return c;
    }

    private static BoardLayout400.Card military(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("军工与船坞").button("生产 ›", ACT_PRODUCTION);
        double ready = IndustryRules.factories(me, true);
        int built = IndustryRules.physical(me, true);
        c.add("军用工厂", num(ready) + " / " + built + " 座").bar(built > 0 ? (float) (ready / built) : -1f, GOLD)
                .detail("生产装备，在“生产”里安排生产线。");
        NavalRules$SavedState s = NavalRules.state(me);
        int used = NavalRules.usedDockyards(s);
        c.add("船坞", used + " / " + s.dockyards + " 座").bar(s.dockyards > 0 ? used / (float) s.dockyards : -1f, GOLD)
                .action(ACT_SHIPS).detail("造军舰和运输船，点这一行打开造舰。");
        return c;
    }

    private static BoardLayout400.Card stocks(int me) {
        BoardLayout400.Card c = new BoardLayout400.Card("库存与产出").button("贸易 ›", ACT_TRADE);
        c.add("装备总库存", IndustryRules.fmt(Equipment.sumStock(me)));
        c.add("燃油", IndustryRules.fmt(IndustryRules.stock(me)));
        c.add("上回合产量", IndustryRules.fmt(IndustryRules.country(me).lastOutput));
        c.add("占领区产能", "40%").tone(DIM);
        try {
            int built = Res340.built(me);
            int queued = Res340.queued(me);
            int cap = Res340.cap(me);
            c.add("新建合成炼油厂", "已建 " + built + " · 在建 " + queued + " / 上限 " + cap)
                    .tone(built + queued < cap ? GOOD : DIM).action(ACT_REF_QUEUE)
                    .detail("提供合成石油与橡胶，点按原地排队 +1 座");
            if (queued > 0) c.add("取消 1 座在建炼油厂", "在建 " + queued + " 座").tone(BAD).action(ACT_REF_CANCEL);
        } catch (RuntimeException ex) {
            // 炼油厂数据读不到时仍显示库存。
        }
        return c;
    }

    private static BoardLayout400.Card queue(int me) {
        ConstructionOverview$Snapshot snap = ConstructionOverview.snapshot(me);
        int n = snap == null || snap.entries == null ? 0 : snap.entries.size();
        BoardLayout400.Card c = new BoardLayout400.Card("建造队列 · " + n + " 项").button("建造 ›", ACT_BUILD);
        if (n == 0) {
            c.add("暂无建造或修复项目", "").tone(DIM).detail("点“建造 ›”选省份和建筑。");
            return c;
        }
        int shown = 0;
        for (Object o : snap.entries) {
            ConstructionOverview$Entry e = (ConstructionOverview$Entry) o;
            String where = "";
            try {
                where = ConstructionOverview.province(e.province);
            } catch (RuntimeException ex) {
                where = "";
            }
            String title = e.title == null ? "" : e.title;
            String alloc = ConstructionOverview.number(e.allocated) + " / " + ConstructionOverview.number(e.limit);
            BoardLayout400.Line l = c.add(title.isEmpty() ? where : title, "产能 " + alloc)
                    .tone(e.allocated > 1e-7 ? T : BAD);
            if (e.limit > 1e-7) l.bar((float) (e.allocated / e.limit), e.allocated > 1e-7 ? GOLD : BAD);
            l.detail(join(title.isEmpty() ? "" : where, join(e.status, e.detail)));
            if (++shown >= 40 && n > shown) {
                c.add("还有 " + (n - shown) + " 项", "").tone(DIM).action(ACT_BUILD);
                break;
            }
        }
        return c;
    }

    // ------------------------------------------------------------------ 海军

    private static void navy(Page p) {
        int me = p.civ;
        NavalRules$SavedState s = NavalRules.state(me);
        p.naval = s;
        collectFleets(s, p.fleets);
        int reserve = s.reserve == null ? 0 : SeaMap.count(s.reserve);
        int ships = 0;
        for (Naval338$Item it : p.fleets) ships += it.fleet.total();
        p.stats = "海军 · " + Dept314.name(me) + " · 在役 " + p.fleets.size() + " 支 · " + ships + " 艘 · 预备 " + reserve + " 艘";
        BoardLayout400.Card sum = new BoardLayout400.Card("海军概况").button("舰队界面 ›", ACT_FLEET_UI);
        sum.add("在役舰队", p.fleets.size() + " 支 · " + ships + " 艘");
        sum.add("预备舰", reserve + " 艘").tone(reserve > 0 ? GOLD : DIM);
        try {
            int used = NavalRules.usedDockyards(s);
            sum.add("造舰", used + " / " + s.dockyards + " 座").action(ACT_SHIPS).detail("点按打开造舰与船坞分配");
        } catch (RuntimeException ex) {
            // 船坞读不到时不显示
        }
        toggle(sum, "自动扩建船坞", NavalRules.autoDockyardEnabled(me), ACT_AUTO_DOCK);
        if (reserve > 0) {
            sum.add("预备舰出航", reserve + " 艘").action(ACT_RESERVE_LAUNCH).detail("编成新舰队出港。");
            if (!p.fleets.isEmpty()) {
                sum.add("预备舰补入现有舰队", reserve + " 艘").action(ACT_RESERVE_MERGE);
            }
        }
        p.cards.add(sum);
        BoardLayout400.Card list = new BoardLayout400.Card("舰队 · " + p.fleets.size() + " 支");
        if (p.fleets.isEmpty()) {
            list.add("暂无在役舰队", "").tone(DIM).detail(reserve > 0 ? "可以让预备舰出航编成舰队。" : "点上方“造舰”一行安排造舰。");
        }
        for (int i = 0; i < p.fleets.size(); i++) {
            Naval338$Item it = p.fleets.get(i);
            String name = it.fleet.identifier == null || it.fleet.identifier.isEmpty() ? "舰队 " + (i + 1) : it.fleet.identifier;
            String line;
            try {
                line = Naval338.line(it);
            } catch (RuntimeException ex) {
                line = it.fleet.total() + " 艘";
            }
            list.add(name, it.fleet.total() + " 艘").tone(GOLD).action(ACT_FLEET + i).detail(line);
        }
        p.cards.add(list);
    }

    /** 与 Naval338.open 相同的取法：先收航行中的舰队，再补港内的舰队，同一支只收一次。 */
    static void collectFleets(NavalRules$SavedState s, List<Naval338$Item> out) {
        Map<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>();
        if (s.voyages != null) {
            for (Object o : s.voyages) {
                SeaMap$Voyage v = (SeaMap$Voyage) o;
                if (v == null || v.fleet == null || seen.containsKey(v.fleet)) continue;
                seen.put(v.fleet, Boolean.TRUE);
                out.add(new Naval338$Item(v.fleet, v.slot, v.here()));
            }
        }
        if (s.fleets != null) {
            for (Object o : s.fleets.entrySet()) {
                Map.Entry e = (Map.Entry) o;
                NavalRules$Fleet f = (NavalRules$Fleet) e.getValue();
                if (f == null || seen.containsKey(f)) continue;
                seen.put(f, Boolean.TRUE);
                int slot = ((Integer) e.getKey()).intValue();
                out.add(new Naval338$Item(f, slot, SeaMap.position(f, slot)));
            }
        }
    }

    // ------------------------------------------------------------------ 动作

    static boolean inPlace(int action) {
        switch (action) {
            case ACT_AUTO_CIV:
            case ACT_AUTO_MIL:
            case ACT_AUTO_DOCK:
            case ACT_REF_QUEUE:
            case ACT_REF_CANCEL:
            case ACT_AUTO_RESEARCH:
                return true;
            default:
                return false;
        }
    }

    static String runInPlace(int me, int action) {
        switch (action) {
            case ACT_AUTO_CIV:
                String msg = IndustryRules.toggleAuto(me, false);
                if (msg != null && !msg.isEmpty()) return msg;
                return IndustryRules.autoEnabled(me, false) ? "已开启自动建民用工厂" : "已关闭自动建民用工厂";
            case ACT_AUTO_MIL:
                return IndustryRules.toggleAuto(me, true);
            case ACT_AUTO_DOCK:
                return NavalRules.toggleAutoDockyard(me);
            case ACT_REF_QUEUE:
                return Res340.queue(me) ? "已排队新建 1 座合成炼油厂" : "当前无法新建合成炼油厂（可能已达上限或条件不足）";
            case ACT_REF_CANCEL:
                return Res340.cancel(me) ? "已取消 1 座在建合成炼油厂" : "当前没有可取消的在建炼油厂";
            case ACT_AUTO_RESEARCH:
                int n = Research310.autoFill(me);
                return n > 0 ? "已自动安排 " + n + " 项空闲科研" : "本次未安排科研（无空闲槽位或暂无可研项目）";
            default:
                throw new IllegalArgumentException(String.valueOf(action));
        }
    }

    static void openConscription(Game g, int me) {
        DomesticDesk.openChild(g, me, 6, new Runnable() {
            public void run() {
                CFG.menuManager.openConscriptionLaw();
            }
        });
    }

    /** 执行按钮动作（面板已先关闭）；返回失败原因，null 表示已交给原窗口。 */
    static String run(Page p, int action) {
        Game g = CFG.game;
        int me = p.civ;
        switch (action) {
            case ACT_PARTY:
                if (PartyPolitics.state(me) == null) return "本国暂无政党数据";
                PartyPanel399s9.open(g, me);
                return null;
            case ACT_SPIRITS:
                SpiritPanel399s9.open(me, 0);
                return null;
            case ACT_INTEL:
                return IntelPanel399s9.openForCiv(me) ? null : "当前无法打开国力情报";
            case ACT_LAW_ALL:
                return LawDesk400.openLaws() ? null : "当前无法打开法律面板";
            case ACT_LAW_TRADE:
                return LawDesk400.openTradeLaw() ? null : "当前无法打开贸易法";
            case ACT_TECH:
                TechView.open();
                return null;
            case ACT_DIP:
                return DipDesk400.openTab(me) ? null : "当前无法打开外交面板";
            case ACT_ARMY:
                return ArmyDesk400.openPool() ? null : "当前无法打开陆军调拨面板";
            case ACT_FOCUS:
                FocusTrees.open();
                return null;
            case ACT_ADVISORS:
                DomesticDesk.openChild(g, me, 3, new Runnable() {
                    public void run() {
                        Advisors.open();
                    }
                });
                return null;
            case ACT_DECISIONS:
                DecisionsUi.open();
                return null;
            case ACT_ECONOMY:
                DomesticDesk.openChild(g, me, 5, new Runnable() {
                    public void run() {
                        CFG.menuManager.rebuildInGame_EconomyLaw();
                    }
                });
                return null;
            case ACT_CONSCRIPTION:
                openConscription(g, me);
                return null;
            case ACT_LAWS:
                return LawDesk400.openParties() ? null : "法律面板在当前屏幕放不下";
            case ACT_OCC:
                return LawDesk400.openOcc(me, null) ? null : "法律面板在当前屏幕放不下";
            case ACT_BUILD:
                Top397w.industry(0, false);
                return null;
            case ACT_PRODUCTION:
                Top397w.industry(1, false);
                return null;
            case ACT_SHIPS:
                Top397w.industry(2, false);
                return null;
            case ACT_TRADE:
                CommandHud326.trade();
                return null;
            case ACT_RESERVE_LAUNCH:
                if (p.naval == null) return "海军数据已变化";
                new Naval338$2(g, me, p.turn, p.naval).run();
                return null;
            case ACT_RESERVE_MERGE:
                if (p.naval == null) return "海军数据已变化";
                new Naval338$3(g, me, p.turn, p.naval).run();
                return null;
            case ACT_FLEET_UI:
                new Naval338$4().run();
                return null;
            default:
                int i = action - ACT_FLEET;
                if (action >= ACT_FLEET && p.naval != null && i < p.fleets.size()) {
                    Naval338.fleet(me, p.naval, p.fleets.get(i));
                    return null;
                }
                return "这一项已变化，请重新打开";
        }
    }

    static String join(String a, String b) {
        boolean ha = a != null && !a.isEmpty();
        boolean hb = b != null && !b.isEmpty();
        if (ha && hb) return a + " · " + b;
        return ha ? a : hb ? b : "";
    }
}
