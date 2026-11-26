package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v347：剧本编辑中心（剧本编辑器第一批 · 操作体验）。
 *
 *  国家编辑页（WarBaseMapEditor$MapPage，地图点选国家）最下方加一行“剧本编辑中心 ›”，
 *  把原版创建剧本的各步骤和模组加的编辑器集中到一个分组菜单里：
 *   地图：省份归属、核心、可选省份、荒地、殖民
 *   国家：国家列表与领导人、颜色、初始数值 / 工业 / 法案 / 装备、初始民族精神与开局政党、幸福度、初始资金
 *   军队：初始部队与师编制、原版军队设置
 *   剧本逻辑：事件、神圣罗马帝国、全局规则、剧本设置
 *   工具：搜索国家、搜索省份（名称或编号，跳到地图）、系统管理与剧本检查、预览
 *  需要先选国家的项，没选时直接弹出国家搜索。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Hub347 {
    private Hub347() {}

    static WarBaseMapEditor$MapPage page;

    /** MapPage.rebuild 主页面 initMenu 之前：在最后一行下面加入口。 */
    static void extend(WarBaseMapEditor$MapPage p) {
        try {
            page = p;
            if (p.rows == null || p.rows.isEmpty()) return;
            MenuElement last = (MenuElement) p.rows.get(p.rows.size() - 1);
            int y = last.getPosY() + last.getHeight() + p.pad;
            p.button(Hi341.KEY + "剧本编辑中心 · 全部编辑功能 / 搜索 / 检查  ›", p.pad, y, p.w - p.pad * 2,
                    new Runnable() { public void run() { open(); } });
        } catch (RuntimeException ex) {
            // 加不上时保持原页面
        }
    }

    private static int selected() {
        try {
            if (page != null && page.selected()) return page.selected;
        } catch (RuntimeException ex) {
            // 忽略
        }
        return -1;
    }

    private static String civName(int civ) {
        try {
            return CFG.game.getCiv(civ).getCivName();
        } catch (RuntimeException ex) {
            return "#" + civ;
        }
    }

    private static void view(Menu m) {
        try {
            CFG.menuManager.setViewID(m);
        } catch (RuntimeException ex) {
            FieldTouch.note("无法打开该编辑页");
        }
    }

    /** 原版“剧本设置”页上的步骤按钮：直接借用原按钮的点击逻辑（它们不读外部实例），保证原版的准备步骤都执行。 */
    private static void vanilla(int n) {
        try {
            MenuElement b;
            switch (n) {
                case 16: b = new Menu_CreateScenario_Settings$16(null, "", 0, 0, 0, 0, 0, true); break;
                case 18: b = new Menu_CreateScenario_Settings$18(null, 0, 0, 0, 0, true); break;
                case 19: b = new Menu_CreateScenario_Settings$19(null, "", 0, 0, 0, 0, 0, true); break;
                case 23: b = new Menu_CreateScenario_Settings$23(null, "", 0, 0, 0, 0, 0, true); break;
                case 24: b = new Menu_CreateScenario_Settings$24(null, "", 0, 0, 0, 0, 0, true); break;
                case 25: b = new Menu_CreateScenario_Settings$25(null, "", 0, 0, 0, 0, 0, true); break;
                case 26: b = new Menu_CreateScenario_Settings$26(null, "", 0, 0, 0, 0, 0, true); break;
                case 27: b = new Menu_CreateScenario_Settings$27(null, "", 0, 0, 0, 0, 0, true); break;
                case 28: b = new Menu_CreateScenario_Settings$28(null, "", 0, 0, 0, 0, 0, true); break;
                default: return;
            }
            b.actionElement(0);
        } catch (RuntimeException ex) {
            FieldTouch.note("无法直接打开，请从“剧本设置”进入");
        }
    }

    /** 与原版“剧本设置”顶栏返回同样的准备：保存设置、清空归属撤销、回到省份归属。 */
    private static void assign() {
        try {
            CFG.menuManager.saveCreateScenarioSettings_Data();
            CFG.lCreateScenario_UndoAssignProvincesCivID.clear();
            CFG.iCreateScenario_AssignProvinces_Civ = 0;
            CFG.menuManager.setViewID(Menu.eCREATE_SCENARIO_ASSIGN);
        } catch (RuntimeException ex) {
            FieldTouch.note("无法直接打开，请从“剧本设置”进入");
        }
    }

    private interface Item {
        void run();
    }

    private static final class Menu347 {
        final List<String> rows = new ArrayList<String>();
        final List<Runnable> acts = new ArrayList<Runnable>();

        void head(String s) {
            rows.add("—— " + s + " ——");
            acts.add(null);
        }

        void add(String s, Runnable r) {
            rows.add(s + " ›");
            acts.add(r);
        }

        void show(String title, Runnable back) {
            OrderMenu.show(title, rows, new OrderMenu$Pick() {
                public void choose(int i) {
                    if (i >= 0 && i < acts.size() && acts.get(i) != null) acts.get(i).run();
                }
            }, back);
        }
    }

    static void open() {
        Menu347 m = new Menu347();
        int civ = selected();
        m.rows.add(civ > 0 ? Hi341.KEY + "当前国家：" + civName(civ) + "（点地图或用搜索切换）" : Hi341.WARN + "还没选国家：点地图上的国家，或用下面的“搜索国家”");
        m.acts.add(new Runnable() { public void run() { searchCountry(); } });

        m.head("地图");
        m.add("省份归属（原版向导：归属 → 国家列表 → 荒地）", new Runnable() { public void run() { assign(); } });
        m.add("核心", new Runnable() { public void run() { vanilla(24); } });
        m.add("殖民规则", new Runnable() { public void run() { vanilla(28); } });

        m.head("国家");
        m.add("初始数值 / 工业 / 法案 / 装备", new Runnable() { public void run() { needCountry(new Item() { public void run() { industry(); } }); } });
        m.add("初始民族精神 / 开局政党", new Runnable() { public void run() { needCountry(new Item() { public void run() { setup(); } }); } });
        m.add("国家颜色", new Runnable() { public void run() { vanilla(19); } });
        m.add("幸福度", new Runnable() { public void run() { vanilla(25); } });
        m.add("初始资金", new Runnable() { public void run() { vanilla(23); } });

        m.head("军队");
        m.add("初始部队与师编制", new Runnable() { public void run() { needCountry(new Item() { public void run() { divisions(); } }); } });
        m.add("原版军队设置", new Runnable() { public void run() { vanilla(16); } });

        m.head("剧本逻辑");
        m.add("事件", new Runnable() { public void run() { vanilla(27); } });
        m.add("神圣罗马帝国", new Runnable() { public void run() { vanilla(26); } });
        m.add("全局规则（宣称 / 投降 / 和会）", new Runnable() {
            public void run() {
                if (page == null) return;
                page.rulesMode = true;
                page.rebuild();
            }
        });
        m.add("特殊音乐触发（某国占领目标省周边时播放）", new Runnable() { public void run() { Music358.editor(); } });
        m.add("剧本设置（名称、年份、全部原版步骤）", new Runnable() { public void run() { view(Menu.eCREATE_SCENARIO_SETTINGS); } });

        m.head("工具");
        m.add("搜索国家（名称 / 标签 / 编号）", new Runnable() { public void run() { searchCountry(); } });
        m.add("搜索省份（名称 / 编号）", new Runnable() { public void run() { searchProvince(); } });
        m.add("系统管理与剧本检查", new Runnable() {
            public void run() {
                try {
                    SystemHub.open(0);
                } catch (RuntimeException ex) {
                    FieldTouch.note("无法打开系统管理");
                }
            }
        });
        m.add("预览剧本", new Runnable() { public void run() { vanilla(18); } });
        m.show("剧本编辑中心", null);
    }

    // ------------------------------------------------------------------ 需要国家的编辑页

    private static Item pendingAfterPick;

    private static void needCountry(Item then) {
        if (selected() > 0) {
            then.run();
            return;
        }
        pendingAfterPick = then;
        searchCountry();
    }

    private static void industry() {
        int civ = selected();
        IndustryUi.open(true, null);
        IndustryUi$Panel p = (IndustryUi$Panel) IndustryUi.PANELS.get(CFG.menuManager);
        if (p == null) return;
        p.country = civ;
        p.mapReturn = true;
        p.rebuild();
    }

    private static void setup() {
        ScenarioSetup$Panel p = ScenarioSetup.open();
        p.civ = selected();
        p.delete = false;
        p.mapReturn = true;
        p.message = "";
        p.rebuild();
    }

    private static void divisions() {
        int civ = selected();
        Civilization c = CFG.game.getCiv(civ);
        if (c == null || c.getNumOfProvinces() <= 0) {
            FieldTouch.note("该国家暂无省份");
            return;
        }
        int prov = c.getProvinceID(0);
        try {
            int cap = c.getCapitalProvinceID();
            if (cap >= 0 && CFG.game.getProvince(cap).getCivID() == civ) prov = cap;
        } catch (RuntimeException ex) {
            // 用第一个省
        }
        DivisionUi.open(0, civ, prov);
    }

    // ------------------------------------------------------------------ 搜索

    static void searchCountry() {
        EditorKeyboard.open(0, "", new EditorKeyboard$Saved() {
            public void input(String q) {
                countryResults(q == null ? "" : q.trim());
            }
        }, false);
    }

    private static void countryResults(String q) {
        final List<Integer> hits = new ArrayList<Integer>();
        String lq = q.toLowerCase();
        Game g = CFG.game;
        for (int i = 1; i < g.getCivsSize(); i++) {
            try {
                Civilization c = g.getCiv(i);
                if (c == null) continue;
                String n = c.getCivName() == null ? "" : c.getCivName();
                String tag = c.getCivTag() == null ? "" : c.getCivTag();
                if (lq.isEmpty() || n.toLowerCase().contains(lq) || tag.toLowerCase().contains(lq) || String.valueOf(i).equals(lq)) hits.add(i);
            } catch (RuntimeException ex) {
                // 跳过
            }
            if (hits.size() >= 60) break;
        }
        List<String> rows = new ArrayList<String>();
        if (hits.isEmpty()) rows.add("没有找到「" + q + "」");
        for (int i : hits) {
            Civilization c = g.getCiv(i);
            rows.add(c.getCivName() + " · " + c.getCivTag() + " · #" + i + " · " + c.getNumOfProvinces() + " 省 ›");
        }
        OrderMenu.show("搜索国家：" + q, rows, new OrderMenu$Pick() {
            public void choose(int k) {
                if (k < 0 || k >= hits.size()) return;
                selectCountry(hits.get(k));
            }
        }, new Runnable() { public void run() { open(); } });
    }

    static void selectCountry(int civ) {
        try {
            if (page != null) {
                page.selected = civ;
                page.message = "";
                page.rebuild();
            }
            Civilization c = CFG.game.getCiv(civ);
            int cap = c.getCapitalProvinceID();
            if (cap < 0 && c.getNumOfProvinces() > 0) cap = c.getProvinceID(0);
            if (cap >= 0) CFG.map.getMapCoordinates().centerToProvinceID(cap);
        } catch (RuntimeException ex) {
            // 忽略
        }
        Item then = pendingAfterPick;
        pendingAfterPick = null;
        if (then != null) then.run();
        else FieldTouch.note("已选中 " + civName(civ));
    }

    static void searchProvince() {
        EditorKeyboard.open(0, "", new EditorKeyboard$Saved() {
            public void input(String q) {
                provinceResults(q == null ? "" : q.trim());
            }
        }, false);
    }

    private static void provinceResults(String q) {
        final List<Integer> hits = new ArrayList<Integer>();
        String lq = q.toLowerCase();
        Game g = CFG.game;
        for (int i = 0; i < g.getProvincesSize(); i++) {
            try {
                Province p = g.getProvince(i);
                if (p == null || p.getSeaProvince()) continue;
                String n = p.getName() == null ? "" : p.getName();
                if (String.valueOf(i).equals(lq) || !lq.isEmpty() && n.toLowerCase().contains(lq)) hits.add(i);
            } catch (RuntimeException ex) {
                // 跳过
            }
            if (hits.size() >= 60) break;
        }
        List<String> rows = new ArrayList<String>();
        if (hits.isEmpty()) rows.add("没有找到「" + q + "」");
        for (int i : hits) {
            Province p = g.getProvince(i);
            rows.add(p.getName() + " · #" + i + " · " + (p.getCivID() > 0 ? civName(p.getCivID()) : "无主") + " ›");
        }
        OrderMenu.show("搜索省份：" + q, rows, new OrderMenu$Pick() {
            public void choose(int k) {
                if (k < 0 || k >= hits.size()) return;
                int id = hits.get(k);
                try {
                    CFG.game.setActiveProvinceID(id);
                    CFG.map.getMapCoordinates().centerToProvinceID(id);
                    int owner = CFG.game.getProvince(id).getCivID();
                    if (owner > 0 && page != null) {
                        page.selected = owner;
                        page.rebuild();
                    }
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
        }, new Runnable() { public void run() { open(); } });
    }
}
