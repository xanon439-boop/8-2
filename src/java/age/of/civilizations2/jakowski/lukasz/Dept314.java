package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v315：参照钢铁雄心4的界面组织。
 *  - 左侧常驻部门栏（v317 起只留常用的四个）：政治、科研、生产、框选师；
 *    外交走顶栏“外交”，征兵走底栏“募集”，建设在生产页里，舰队点地图上的舰队；
 *  - 提醒栏直接显示最紧急的两条，其余收进“更多”；
 *  - 新提醒“可执行决议”“可任命顾问”；“宣称就绪”点开直接宣战；
 *  - 地图提示按内容分色：出错红色、完成绿色、其余米白。
 */
final class Dept314 {
    private Dept314() {}

    // ------------------------------------------------------------------ 部门栏

    /** 显示顺序。 */
    static String[] labels() {
        return new String[] {"政治", "科研", "生产", "框选师"};
    }

    /** 显示序号 → MapRail.apply 的原有编号（0 框选、1 生产），新按钮用 10 起的编号。12、13、15 已无按钮，open 中保留分支。 */
    static int code(int display) {
        switch (display) {
            case 0: return 10;
            case 1: return 11;
            case 2: return 1;
            case 3: return 0;
            default: return -1;
        }
    }

    static void open(int code) {
        try {
            int civ = FrontRoster.country();
            if (civ <= 0) return;
            switch (code) {
                case 10:
                    DomesticDesk.open();
                    break;
                case 11:
                    TechView.open();
                    break;
                case 12:
                    diplomacy(civ);
                    break;
                case 13:
                    IndustryUi.open(false, null);
                    break;
                case 15: {
                    int p = Hoi4Hud.activeProvinceFor(civ);
                    if (p >= 0) DivisionUi.open(0, civ, p);
                    else FieldTouch.note("没有可用的本国省份，无法打开征兵");
                    break;
                }
                default:
                    break;
            }
        } catch (RuntimeException ex) {
            FieldTouch.note("暂时无法打开该页面");
        }
    }

    // ------------------------------------------------------------------ 外交页

    static void diplomacy(final int civ) {
        final List<String> rows = new ArrayList<String>();
        final List<Runnable> acts = new ArrayList<Runnable>();
        try {
            int pct = Math.round(WorldTension.get());
            rows.add("世界紧张度 " + pct + "% · " + WorldTension.shortLabel() + " ›");
            acts.add(new Runnable() {
                public void run() {
                    WorldTension.open();
                }
            });
        } catch (RuntimeException ex) {
            // 跳过
        }
        for (final int t : claimTargets(civ)) {
            rows.add("宣称就绪 · 对 " + name(t) + " 宣战 ›");
            acts.add(new Runnable() {
                public void run() {
                    declare(t);
                }
            });
        }
        try {
            Civilization c = CFG.game.getCiv(civ);
            if (c != null && c.isAtWar()) {
                rows.add("当前处于战争中 · 点敌国查看战况与议和");
                acts.add(null);
            }
        } catch (RuntimeException ex) {
            // 跳过
        }
        rows.add("对某国的外交行动：在地图上点该国领土");
        acts.add(null);
        OrderMenu.show("外交", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= acts.size()) return;
                Runnable r = acts.get(i);
                if (r != null) r.run();
                else FieldTouch.note("在地图上点一个国家，再选“外交行动”");
            }
        }, null);
    }

    static List<Integer> claimTargets(int civ) {
        List<Integer> out = new ArrayList<Integer>();
        try {
            List l = WarDiplomacyRules.claimsFrom(civ);
            if (l == null) return out;
            for (Object o : l) {
                if (!(o instanceof Integer)) continue;
                int t = ((Integer) o).intValue();
                if (FrontlineRules.valid(t) && !out.contains(t)) out.add(t);
            }
        } catch (RuntimeException ex) {
            // 返回已有部分
        }
        return out;
    }

    static String name(int civ) {
        try {
            return CFG.game.getCiv(civ).getCivName();
        } catch (RuntimeException ex) {
            return "#" + civ;
        }
    }

    /** 打开原版宣战确认窗口。 */
    static void declare(int target) {
        try {
            CFG.menuManager.rebuildInGame_DeclareWar(target);
        } catch (RuntimeException ex) {
            FieldTouch.note("无法打开宣战窗口，请在地图上点 " + name(target) + " 后选外交行动");
        }
    }

    /** “宣称就绪”提醒：一个目标直接打开宣战窗口，多个目标先选。 */
    static void claims() {
        int civ = FrontRoster.country();
        final List<Integer> t = claimTargets(civ);
        if (t.isEmpty()) {
            FieldTouch.note("这条提醒已处理");
            return;
        }
        if (t.size() == 1) {
            declare(t.get(0));
            return;
        }
        List<String> rows = new ArrayList<String>();
        for (int x : t) rows.add("对 " + name(x) + " 宣战 ›");
        OrderMenu.show("宣称就绪 · 选择目标", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i >= 0 && i < t.size()) declare(t.get(i));
            }
        }, null);
    }

    // ------------------------------------------------------------------ 提醒

    /** Hoi4Hud.collectAlerts 返回前调用。 */
    static void alerts(List alerts) {
        try {
            int civ = FrontRoster.country();
            if (civ <= 0 || alerts == null) return;
            final int ready = DecisionDesk.readyCount(civ);
            if (ready > 0) {
                alerts.add(new Hoi4Hud$AlertItem("可执行决议", IndustryUi$StockCard.GOOD, new Runnable() {
                    public void run() {
                        DecisionsUi.open();
                        FieldTouch.note("有 " + ready + " 项决议可以执行");
                    }
                }));
            }
            if (canAppoint(civ)) {
                alerts.add(new Hoi4Hud$AlertItem("可任命顾问", IndustryUi$StockCard.GOOD, new Runnable() {
                    public void run() {
                        Advisors.open();
                        FieldTouch.note("内阁有空位，政治点数足够任命顾问");
                    }
                }));
            }
        } catch (RuntimeException ex) {
            // 提醒失败不影响界面
        }
    }

    static boolean canAppoint(int civ) {
        String[] slots = Advisors.slots(civ);
        if (slots == null) return false;
        boolean empty = false;
        for (String s : slots) if (s == null || s.length() == 0) empty = true;
        if (!empty) return false;
        List l = Advisors.availableFor(civ);
        if (l == null) return false;
        for (Object o : l) {
            Advisors$Advisor a = (Advisors$Advisor) o;
            if (a == null || Advisors.isHired(civ, a.id)) continue;
            if (PoliticalPower.canAfford(civ, a.costPP)) return true;
        }
        return false;
    }

    private static int rank(Hoi4Hud$AlertItem a) {
        if (a.tone == IndustryUi$StockCard.DANGER) return 0;
        if (a.tone == IndustryUi$StockCard.GOLD) return 1;
        return 2;
    }

    static Map<String, Hoi4Hud$AlertItem> unique(List list) {
        Map<String, Hoi4Hud$AlertItem> m = new LinkedHashMap<String, Hoi4Hud$AlertItem>();
        if (list == null) return m;
        List<Hoi4Hud$AlertItem> sorted = new ArrayList<Hoi4Hud$AlertItem>();
        for (Object o : list) if (o instanceof Hoi4Hud$AlertItem) sorted.add((Hoi4Hud$AlertItem) o);
        // 稳定排序：危险、待办、可选
        for (int r = 0; r <= 2; r++) {
            for (Hoi4Hud$AlertItem a : sorted) {
                if (rank(a) == r && a.label != null && !m.containsKey(a.label)) m.put(a.label, a);
            }
        }
        return m;
    }

    /** 代替 HudAlerts.summary：最多直接显示两条，其余合并为“更多 N”。 */
    static List summary(List list) {
        Map<String, Hoi4Hud$AlertItem> m = unique(list);
        List out = new ArrayList();
        if (m.isEmpty()) return out;
        List<Hoi4Hud$AlertItem> all = new ArrayList<Hoi4Hud$AlertItem>(m.values());
        if (all.size() <= 3) {
            out.addAll(all);
            return out;
        }
        out.add(all.get(0));
        out.add(all.get(1));
        int rest = all.size() - 2;
        Color tone = all.get(2).tone;
        out.add(new Hoi4Hud$AlertItem("更多 " + rest, tone, new Runnable() {
            public void run() {
                openAll();
            }
        }));
        return out;
    }

    static void openAll() {
        final int civ = FrontRoster.country();
        if (civ <= 0) return;
        final int turn = Game_Calendar.currentTurn();
        Map<String, Hoi4Hud$AlertItem> m = unique(Hoi4Hud.collectAlerts(civ));
        if (m.isEmpty()) {
            Hoi4Hud.invalidateAlerts();
            FieldTouch.note("当前没有提醒");
            return;
        }
        final List<String> keys = new ArrayList<String>(m.keySet());
        OrderMenu.show("当前提醒 · " + keys.size() + " 项", keys, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= keys.size()) return;
                if (FrontRoster.country() != civ || Game_Calendar.currentTurn() != turn) return;
                Hoi4Hud$AlertItem a = unique(Hoi4Hud.collectAlerts(civ)).get(keys.get(i));
                if (a != null && a.action != null) a.action.run();
                else {
                    Hoi4Hud.invalidateAlerts();
                    FieldTouch.note("这条提醒已处理");
                }
            }
        }, null);
    }

    // ------------------------------------------------------------------ 提示分色

    private static final Color OK = new Color(0.55f, 0.85f, 0.45f, 1f);
    private static final Color INFO = new Color(0.94f, 0.90f, 0.78f, 1f);
    private static final String[] BAD = {"无法", "不能", "不可", "失败", "请先", "没有", "不足", "已满", "过期", "已变化",
        "不通", "耗尽", "冲突", "失效", "未成立", "尚未", "不再", "已沉没", "离开", "暂时", "错误", "无效", "超出", "缺少", "被拒"};
    private static final String[] GOOD = {"已下令", "已保存", "已执行", "已完成", "已开工", "已任命", "已分配", "已编入",
        "已返港", "已选定", "已设置", "已开启", "已建立", "已恢复", "已还原", "已绑定", "成功"};

    static Color tone(String s) {
        Color bad = CFG.COLOR_TEXT_MODIFIER_NEGATIVE;
        if (s == null) return bad != null ? bad : INFO;
        for (String k : BAD) if (s.contains(k)) return bad != null ? bad : INFO;
        for (String k : GOOD) if (s.contains(k)) return OK;
        return INFO;
    }
}
