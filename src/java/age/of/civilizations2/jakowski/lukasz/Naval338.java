package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * v338：简化的海军面板（钢铁雄心4 式）。
 *  顶部“海军”按钮 → 舰队列表（每行：番号、位置、舰数、组织度/耐久、当前任务）
 *  点一支舰队 → 只有几个按钮：制海 / 护航 / 破交 / 返港 / 接敌规则 / 停止任务 / 在地图上指挥（高级）
 *  选任务后直接进入地图选海域（任务类型已选好），确认即开始。
 *  原来的完整舰队界面保留在列表底部“完整舰队界面 ›”。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Naval338 {
    private Naval338() {}

    private static final String[] RULES = {"有利时接战", "仅侦察", "主动接战"};

    private static final class Item {
        final NavalRules$Fleet fleet;
        final int slot;
        final int pos;
        Item(NavalRules$Fleet f, int slot, int pos) { this.fleet = f; this.slot = slot; this.pos = pos; }
    }

    static void open() {
        try {
            if (!FleetDesk.ready()) {
                SeaMap.note("请先完成当前地图操作");
                return;
            }
            final int civ = FrontRoster.country();
            if (civ <= 0) return;
            final NavalRules$SavedState s = NavalRules.state(civ);
            final List<Item> items = new ArrayList<Item>();
            Map<NavalRules$Fleet, Boolean> seen = new IdentityHashMap<NavalRules$Fleet, Boolean>();
            synchronized (NavalRules.class) {
                if (s.voyages != null) {
                    for (Object o : s.voyages) {
                        SeaMap$Voyage v = (SeaMap$Voyage) o;
                        if (v == null || v.fleet == null || v.fleet.total() <= 0 || seen.containsKey(v.fleet)) continue;
                        seen.put(v.fleet, Boolean.TRUE);
                        items.add(new Item(v.fleet, v.slot, v.here()));
                    }
                }
                if (s.fleets != null) {
                    for (Object o : s.fleets.entrySet()) {
                        Map.Entry e = (Map.Entry) o;
                        NavalRules$Fleet f = (NavalRules$Fleet) e.getValue();
                        if (f == null || f.total() <= 0 || seen.containsKey(f)) continue;
                        seen.put(f, Boolean.TRUE);
                        int slot = ((Integer) e.getKey()).intValue();
                        items.add(new Item(f, slot, SeaMap.position(f, slot)));
                    }
                }
            }
            final int reserve = s.reserve == null ? 0 : SeaMap.count(s.reserve);
            List<String> rows = new ArrayList<String>();
            final List<Runnable> acts = new ArrayList<Runnable>();
            for (final Item it : items) {
                rows.add(line(it) + " ›");
                acts.add(new Runnable() { public void run() { fleet(civ, s, it); } });
            }
            if (items.isEmpty()) {
                rows.add("暂无在役舰队");
                acts.add(null);
            }
            final Game g = CFG.game;
            final int turn = Game_Calendar.TURN_ID;
            if (reserve > 0) {
                rows.add("预备舰出航 · " + reserve + " 艘 ›");
                acts.add(new Runnable() { public void run() { FleetDesk.ports(g, civ, turn, s); } });
                if (!items.isEmpty()) {
                    rows.add("预备舰全部补入现有舰队 · " + reserve + " 艘 ›");
                    acts.add(new Runnable() { public void run() { FleetDesk.reinforce(g, civ, turn, s); } });
                }
            }
            rows.add("完整舰队界面（编队、将领等）›");
            acts.add(new Runnable() { public void run() { FleetDesk.open(); } });
            OrderMenu.show("海军 · 在役 " + items.size() + " 支 · 预备 " + reserve + " 艘", rows, new OrderMenu$Pick() {
                public void choose(int i) {
                    if (i < 0 || i >= acts.size() || acts.get(i) == null) return;
                    acts.get(i).run();
                }
            }, null);
        } catch (RuntimeException ex) {
            FleetDesk.open();
        }
    }

    private static String line(Item it) {
        NavalRules$Fleet f = it.fleet;
        StringBuilder b = new StringBuilder(SeaAreas.name(f));
        b.append(" · ").append(it.pos >= 0 ? SeaMap.place(it.pos) : "未定位");
        b.append(" · ").append(f.total()).append(" 艘");
        SeaBattle$Status st = SeaBattle.status(f);
        b.append(" · 组织 ").append(st.org).append("% 耐久 ").append(SeaBattle.integrity(f)).append("%");
        String t = SeaMap.task(f);
        if (t != null && t.length() > 0) b.append(" · ").append(t);
        return b.toString();
    }

    private static void fleet(final int civ, final NavalRules$SavedState s, final Item it) {
        final NavalRules$Fleet f = it.fleet;
        final SeaBattle$Status st = SeaBattle.status(f);
        List<String> rows = new ArrayList<String>();
        final List<Runnable> acts = new ArrayList<Runnable>();
        rows.add(line(it));
        acts.add(null);
        rows.add("制海 · 在海域巡逻，夺取制海权（支援登陆）›");
        acts.add(new Runnable() { public void run() { mission(civ, it, 1); } });
        rows.add("护航 · 保护本国运输线 ›");
        acts.add(new Runnable() { public void run() { mission(civ, it, 3); } });
        rows.add("破交 · 袭击敌方运输线 ›");
        acts.add(new Runnable() { public void run() { mission(civ, it, 2); } });
        if (SeaAreas.tasked(f)) {
            rows.add("停止当前任务");
            acts.add(new Runnable() { public void run() { SeaAreas.confirmStop(civ, Collections.singletonList(f)); } });
        }
        rows.add("返港整补");
        acts.add(new Runnable() { public void run() { HarborOrders.confirm(civ, Collections.singletonList(f), back(civ)); } });
        int r = st.engagement < 0 || st.engagement > 2 ? 0 : st.engagement;
        rows.add("接敌规则 · " + RULES[r] + "（点击切换）");
        acts.add(new Runnable() {
            public void run() {
                st.engagement = (st.engagement == 0) ? 2 : (st.engagement == 2 ? 1 : 0);
                fleet(civ, s, it);
            }
        });
        rows.add("在地图上指挥（航向、进港、高级）›");
        acts.add(new Runnable() { public void run() { FleetDesk.select(f, it.slot); } });
        OrderMenu.show(SeaAreas.name(f), rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= acts.size() || acts.get(i) == null) return;
                acts.get(i).run();
            }
        }, back(civ));
    }

    private static Runnable back(final int civ) {
        return new Runnable() { public void run() { open(); } };
    }

    /** 打开地图并进入选海域，任务类型已选好。 */
    private static void mission(int civ, Item it, int job) {
        FleetDesk.select(it.fleet, it.slot);
        OrderMenu card = OrderMenu.active; // select 会弹出旧的舰队卡片，先收起
        if (card != null) card.close();
        SeaAreas.begin(civ, Collections.singletonList(it.fleet));
        SeaAreas$Draft d = SeaAreas.draft;
        if (d != null) d.job = job;
        String name = job == 1 ? "制海" : (job == 3 ? "护航" : "破交");
        FieldTouch.note("点选" + name + "海域（可选多格），再点下方按钮确认");
    }
}
