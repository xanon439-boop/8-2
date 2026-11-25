package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 金钱系统退役（v291 建立，v292 重写）。
 * 类名和方法签名保持 v291 不变，原生代码里的调用点无需改动。
 * v292 修正：贸易栏按控件身份过滤、菜单重建检测、投资入口、价格清理、
 * 长按说明中的金币行、隐藏后的布局重排、旧金钱事件条件、经济等级与 AI 能力缓存。
 */
final class NoMoney291 {
    private NoMoney291() {}

    // ---------------------------------------------------------------- 菜单过滤

    /** 每个菜单上次处理完成后的签名；签名变化（重建、改文案、改位置、重新显示）就重新过滤。 */
    private static final WeakHashMap<SliderMenu, Long> menus = new WeakHashMap<SliderMenu, Long>();
    /** 被本模块移动过的元素：记录原始 Y 与本模块写入的 Y，保证重排是幂等的。 */
    private static final WeakHashMap<MenuElement, int[]> moved = new WeakHashMap<MenuElement, int[]>();

    private static final String PKG = "age.of.civilizations2.jakowski.lukasz.";

    static void ui(SliderMenu menu) {
        if (menu == null) return;
        int size = menu.getMenuElementsSize();
        Long old = menus.get(menu);
        long sig = signature(menu, size);
        if (old != null && old.longValue() == sig) return;
        try {
            filter(menu, size);
        } catch (RuntimeException ex) {
            // 过滤失败不能影响原生菜单
        }
        menus.put(menu, Long.valueOf(signature(menu, menu.getMenuElementsSize())));
    }

    private static long signature(SliderMenu menu, int size) {
        long h = 1125899906842597L + size;
        for (int i = 0; i < size; i++) {
            MenuElement e = menu.getMenuElement(i);
            if (e == null) { h = h * 31; continue; }
            h = h * 31 + System.identityHashCode(e);
            h = h * 31 + System.identityHashCode(e.getText());
            h = h * 31 + e.getPosY();
            h = h * 31 + (e.getVisible() ? 1 : 0);
        }
        return h;
    }

    private static void filter(SliderMenu menu, int size) {
        String menuName = menu.getClass().getName();
        String simple = menuName.startsWith(PKG) ? menuName.substring(PKG.length()) : menuName;
        boolean editor = simple.startsWith("Menu_CreateScenario_Events_");
        boolean editorList = simple.contains("AddCondition") || simple.contains("AddOutcome")
                || simple.contains("AddNewCondition") || simple.contains("AddNewOutcome")
                || simple.contains("Conditions") || simple.contains("Outcomes");
        boolean trade = simple.contains("TradeRequest");
        boolean hud = simple.equals("Menu_InGame");
        boolean budget = simple.equals("Menu_InGame_FlagAction_Budget") || simple.equals("Menu_InGame_FlagAction_Bot_Left");
        boolean graphs = simple.equals("Menu_InGame_FlagAction_GraphModes");
        boolean stats = simple.equals("Menu_InGame_FlagAction_Stats");
        List<MenuElement> hidden = new ArrayList<MenuElement>();
        for (int i = 0; i < size; i++) {
            MenuElement e = menu.getMenuElement(i);
            if (e == null) continue;
            String cls = e.getClass().getName();
            if (cls.startsWith(PKG)) cls = cls.substring(PKG.length());
            String text = e.getText();
            boolean hide = false;
            if ((!editor || editorList) && MoneyText292.financialLabel(text)) hide = true;
            if (cls.contains("TakeLoan") || cls.contains("RepayLoan") || cls.contains("SendGift")
                    || cls.contains("Action_Invest")) hide = true;
            // 建设菜单里的原生投资入口（匿名按钮），后端投资已退役
            if (cls.equals("Menu_InGame_Build$25") || cls.equals("Menu_InGame_Build$26")) hide = true;
            // 顶部 HUD 的余额按钮（按控件类识别，不再按序号）
            if (hud && cls.equals("Menu_InGame$2")) hide = true;
            // 贸易请求：只隐藏金币行（原生第 1 行是 Menu_InGame_TradeRequest_Side$1），省份、宣战保留
            if (trade && (cls.equals("Menu_InGame_TradeRequest_Side$1") || MoneyText292.goldWord(text))) hide = true;
            // 事件编辑器与剧本设置：v291 已核对过的金钱条目序号，保留
            if (simple.equals("Menu_CreateScenario_Events_AddNewCondition") && (i == 44 || i == 45)) hide = true;
            if (simple.equals("Menu_CreateScenario_Events_AddNewOutcome") && i == 32) hide = true;
            if (simple.equals("Menu_CreateScenario_Settings") && (i == 20 || i == 21 || i == 22)) hide = true;

            // 预算面板：收入、支出、余额、税率与各项开支滑条全部退役，只保留人口与经济两行
            if (budget && budgetMoneyRow(e)) hide = true;
            // 统计图表页签：收入（生产力）、余额（平衡）、军队维护三个金钱图表
            if (graphs && e instanceof Button_FlagAction_GraphModes) {
                int mode = e.getCurrent();
                if (mode == 100 || mode == 111 || mode == 102) hide = true;
            }
            // 国家信息栏：通货膨胀
            if (stats && cls.equals("Menu_InGame_FlagAction_Stats$9")) hide = true;

            if (hide) {
                e.setVisible(false);
                e.setClickable(false);
                hidden.add(e);
            } else if (!editor && text != null && MoneyText292.mentionsMoney(text)) {
                String cleaned = MoneyText292.price(text);
                if (cleaned != null && !cleaned.equals(text)) e.setText(cleaned);
            }
        }
        if (budget) {
            compact(menu, size);
        } else if (graphs || stats) {
            if (!hidden.isEmpty()) reflowX(menu, size, hidden);
        } else if (!hud && !hidden.isEmpty()) {
            reflow(menu, size, hidden);
        }
        if (graphs) {
            try {
                int g = Menu_InGame_GraphManager.iActiveGraphID;
                if (g == 100 || g == 111 || g == 102) Menu_InGame_GraphManager.setActiveGraphID(0);
            } catch (RuntimeException ex) {
                // 图表未初始化时忽略
            }
        }
    }

    private static final WeakHashMap<MenuElement, int[]> movedX = new WeakHashMap<MenuElement, int[]>();

    /** 横排（页签、信息栏）隐藏后，同一行右侧的元素左移补位；重复调用结果不变。 */
    private static void reflowX(SliderMenu menu, int size, List<MenuElement> hidden) {
        MenuElement[] all = new MenuElement[size];
        int[] ox = new int[size];
        for (int i = 0; i < size; i++) {
            MenuElement e = menu.getMenuElement(i);
            all[i] = e;
            if (e == null) continue;
            int[] rec = movedX.get(e);
            int x = e.getPosX();
            ox[i] = (rec != null && rec[1] == x) ? rec[0] : x;
        }
        Set<MenuElement> hiddenSet = new HashSet<MenuElement>(hidden);
        boolean changed = false;
        for (int i = 0; i < size; i++) {
            MenuElement e = all[i];
            if (e == null || hiddenSet.contains(e)) continue;
            int shift = 0;
            for (int k = 0; k < size; k++) {
                MenuElement h = all[k];
                if (h == null || !hiddenSet.contains(h)) continue;
                if (Math.abs(h.getPosY() - e.getPosY()) > 2) continue;
                if (ox[k] >= ox[i]) continue;
                int best = Integer.MAX_VALUE;
                for (int j = 0; j < size; j++) {
                    MenuElement n = all[j];
                    if (n == null || j == k || Math.abs(n.getPosY() - h.getPosY()) > 2) continue;
                    int d = ox[j] - ox[k];
                    if (d > 0 && d < best) best = d;
                }
                shift += best == Integer.MAX_VALUE ? h.getWidth() : best;
            }
            int target = ox[i] - shift;
            if (e.getPosX() != target) {
                e.setPosX(target);
                changed = true;
            }
            if (shift != 0) movedX.put(e, new int[] {ox[i], target});
        }
        if (changed) {
            try {
                menu.updateScrollableSafe();
            } catch (RuntimeException ex) {
                // 部分菜单没有滚动区
            }
        }
    }

    private static boolean extendsName(Object o, String... names) {
        for (Class c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            String n = c.getName();
            if (n.startsWith(PKG)) n = n.substring(PKG.length());
            for (String x : names) if (n.equals(x)) return true;
        }
        return false;
    }

    private static boolean budgetMoneyRow(MenuElement e) {
        return extendsName(e, "Text_EconomyTitle", "Text_Economy_Total", "Text_Economy_Value", "Text_Economy_Balance",
                "Text_BudgetTitle", "Text_Economy_SliderDesc_Research", "Slider_FlagAction");
    }

    /** 预算面板隐藏大部分行后，把剩下的行按原顺序从顶部依次排列；重复调用结果不变。 */
    private static void compact(SliderMenu menu, int size) {
        List<MenuElement> rows = new ArrayList<MenuElement>();
        int top = Integer.MAX_VALUE;
        final java.util.Map<MenuElement, Integer> orig = new java.util.HashMap<MenuElement, Integer>();
        for (int i = 0; i < size; i++) {
            MenuElement e = menu.getMenuElement(i);
            if (e == null) continue;
            int[] rec = moved.get(e);
            int y = e.getPosY();
            int o = (rec != null && rec[1] == y) ? rec[0] : y;
            orig.put(e, Integer.valueOf(o));
            top = Math.min(top, o);
            if (!e.getVisible() || extendsName(e, "Button_Transparent")) continue;
            rows.add(e);
        }
        if (rows.isEmpty() || top == Integer.MAX_VALUE) return;
        java.util.Collections.sort(rows, new java.util.Comparator<MenuElement>() {
            public int compare(MenuElement a, MenuElement b) {
                return orig.get(a).intValue() - orig.get(b).intValue();
            }
        });
        int y = top;
        int lastOrig = Integer.MIN_VALUE;
        int rowY = top;
        int rowH = 0;
        boolean changed = false;
        for (MenuElement e : rows) {
            int o = orig.get(e).intValue();
            if (o != lastOrig) {
                if (lastOrig != Integer.MIN_VALUE) y = rowY + rowH + 6;
                rowY = y;
                rowH = 0;
                lastOrig = o;
            }
            rowH = Math.max(rowH, e.getHeight());
            if (e.getPosY() != rowY) {
                e.setPosY(rowY);
                changed = true;
            }
            moved.put(e, new int[] {o, rowY});
        }
        if (changed) {
            try {
                menu.updateScrollableSafe();
            } catch (RuntimeException ex) {
                // 部分菜单没有滚动区
            }
        }
    }

    /** 隐藏整行后，把同一列下方的元素上移，避免留下空白；重复调用结果不变。 */
    private static void reflow(SliderMenu menu, int size, List<MenuElement> hidden) {
        int width = Math.max(1, menu.getWidth());
        int[] origY = new int[size];
        MenuElement[] all = new MenuElement[size];
        for (int i = 0; i < size; i++) {
            MenuElement e = menu.getMenuElement(i);
            all[i] = e;
            if (e == null) continue;
            int[] rec = moved.get(e);
            int y = e.getPosY();
            origY[i] = (rec != null && rec[1] == y) ? rec[0] : y;
        }
        Set<MenuElement> hiddenSet = new HashSet<MenuElement>(hidden);
        boolean changed = false;
        for (int i = 0; i < size; i++) {
            MenuElement e = all[i];
            if (e == null || hiddenSet.contains(e)) continue;
            int shift = 0;
            for (int k = 0; k < size; k++) {
                MenuElement h = all[k];
                if (h == null || !hiddenSet.contains(h)) continue;
                // 只处理整行宽度的元素，网格按钮不重排
                if (h.getWidth() * 10 < width * 6) continue;
                if (Math.abs(h.getPosX() - e.getPosX()) > 2) continue;
                if (origY[k] >= origY[i]) continue;
                shift += pitch(all, origY, hiddenSet, k);
            }
            int target = origY[i] - shift;
            if (e.getPosY() != target) {
                e.setPosY(target);
                changed = true;
            }
            if (shift != 0) moved.put(e, new int[] {origY[i], target});
        }
        if (changed) {
            try {
                menu.updateScrollableSafe();
            } catch (RuntimeException ex) {
                // 部分菜单没有滚动区
            }
        }
    }

    /** 被隐藏行原本占用的高度：到同列下一行顶部的距离；没有下一行时用自身高度。 */
    private static int pitch(MenuElement[] all, int[] origY, Set<MenuElement> hiddenSet, int k) {
        MenuElement h = all[k];
        int best = Integer.MAX_VALUE;
        for (int j = 0; j < all.length; j++) {
            MenuElement n = all[j];
            if (n == null || j == k) continue;
            if (Math.abs(n.getPosX() - h.getPosX()) > 2) continue;
            int d = origY[j] - origY[k];
            if (d > 0 && d < best) best = d;
        }
        if (best == Integer.MAX_VALUE) return Math.max(0, h.getHeight());
        return best;
    }

    static void text(MenuElement element, String text) {
        element.setText(price(text));
    }

    static String price(String text) {
        return MoneyText292.price(text);
    }

    static boolean financialLabel(String text) {
        return MoneyText292.financialLabel(text);
    }

    static String buildText(Button_Build button) {
        String text = button.getText();
        if (button.inConstruction) return text + " \u00b7 " + button.sConstruction;
        return text;
    }

    // ---------------------------------------------------------------- 长按说明

    /** 过滤悬浮说明：删掉金币图标及其前面的数值/标签；整行只剩标签时删整行。 */
    static List hover(List rows) {
        if (rows == null || rows.isEmpty()) return rows;
        int gold = Images.top_gold;
        int gold2 = Images.top_gold2;
        boolean touched = false;
        List out = new ArrayList(rows.size());
        for (Object o : rows) {
            if (!(o instanceof MenuElement_Hover_v2_Element2)) { out.add(o); continue; }
            MenuElement_Hover_v2_Element2 row = (MenuElement_Hover_v2_Element2) o;
            List parts = row.lElements;
            if (row.bImage || parts == null || parts.isEmpty()) { out.add(o); continue; }
            List kept = new ArrayList(parts);
            boolean rowChanged = false;
            for (int i = 0; i < kept.size(); i++) {
                Object p = kept.get(i);
                if (!(p instanceof MenuElement_Hover_v2_Element_Type_Image)) continue;
                int id = ((MenuElement_Hover_v2_Element_Type_Image) p).iImageID;
                if (id != gold && id != gold2) continue;
                int from = i;
                while (from > 0 && kept.get(from - 1) instanceof MenuElement_Hover_v2_Element_Type_Text) from--;
                for (int r = i; r >= from; r--) kept.remove(r);
                i = from - 1;
                rowChanged = true;
            }
            if (!rowChanged) {
                // 纯文字的金币描述
                for (int i = kept.size() - 1; i >= 0; i--) {
                    Object p = kept.get(i);
                    if (p instanceof MenuElement_Hover_v2_Element_Type_Text) {
                        String t = ((MenuElement_Hover_v2_Element_Type_Text) p).sText;
                        if (t != null && MoneyText292.mentionsMoney(t)) {
                            String c = MoneyText292.price(t);
                            if (c != null && !c.equals(t)) {
                                kept.set(i, new MenuElement_Hover_v2_Element_Type_Text(c));
                                rowChanged = true;
                            }
                        }
                    }
                }
            }
            if (!rowChanged) { out.add(o); continue; }
            touched = true;
            if (meaningful(kept)) out.add(new MenuElement_Hover_v2_Element2(kept));
        }
        return touched ? out : rows;
    }

    private static boolean meaningful(List parts) {
        for (Object p : parts) {
            if (p instanceof MenuElement_Hover_v2_Element_Type_Image) return true;
            if (p != null && p.getClass().getName().endsWith("_Type_Space")) continue;
            if (p instanceof MenuElement_Hover_v2_Element_Type_Text) {
                String t = ((MenuElement_Hover_v2_Element_Type_Text) p).sText;
                if (t == null) continue;
                String s = t.replaceAll("[\\s:\uff1a\u00b7\\-+]", "");
                if (s.length() == 0) continue;
                // 只剩“费用/花费”之类的标签，没有内容
                if (s.matches("^(?:Cost|\u8d39\u7528|\u82b1\u8d39|\u5efa\u9020\u8d39\u7528|\u6210\u672c|\u9020\u4ef7)$")) continue;
                return true;
            }
            // 旗帜等其他元素
            if (!(p instanceof MenuElement_Hover_v2_Element_Type_Text)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- 统计条目

    static boolean moneyMetric(String label) {
        return label != null && label.contains("\u8d44\u91d1");
    }

    static String[] metricText(String[] labels, String[] values) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < labels.length; i++) if (!moneyMetric(labels[i])) out.add(values[i]);
        return out.toArray(new String[out.size()]);
    }

    static Color[] metricColors(String[] labels, Color[] colors) {
        List<Color> out = new ArrayList<Color>();
        for (int i = 0; i < labels.length; i++) if (!moneyMetric(labels[i])) out.add(colors[i]);
        return out.toArray(new Color[out.size()]);
    }

    // ---------------------------------------------------------------- 事件

    static boolean moneyCondition(Event_Conditions c) {
        if (c instanceof Event_Conditions_Treasury || c instanceof Event_Conditions_Treasury_Low) return true;
        return c instanceof EventData$Condition && "money".equals(((EventData$Condition) c).key);
    }

    static boolean moneyOutcome(Event_Outcome o) {
        if (o instanceof Event_Outcome_Money) return true;
        return o instanceof EventData$Outcome && "money".equals(((EventData$Outcome) o).key);
    }

    static List specs(List specs) {
        List out = new ArrayList();
        for (Object o : specs) {
            EventData$Spec s = (EventData$Spec) o;
            if (!"money".equals(s.key)) out.add(s);
        }
        return out;
    }

    /**
     * v292：参考钢铁雄心4用工厂衡量经济实力，旧金钱门槛改按“工业实力折算值”判定，
     * 折算与 AI 能力权重一致：1 座有效工厂 ≈ 1000，1 点可用人力 ≈ 4（见 aiCapacity）。
     * “资金 ≥ X”与“资金 < X”互为补集，原本靠余额区分的两条路线仍然互斥；
     * 只靠攒钱等待的事件会在工业发展到对应水平时开放，不会永远卡住。
     */
    static long moneyEquivalent(int civ) {
        try {
            if (CFG.game == null || civ < 0) return 0L;
            return aiCapacity(CFG.game.getCiv(civ));
        } catch (RuntimeException ex) {
            return 0L;
        }
    }

    static boolean treasuryAtLeast(int civ, int value) {
        return moneyEquivalent(civ) >= value;
    }

    /** v292：触发组不再删除，金钱条件改为工业实力折算判定，这里不再改动事件。 */
    static void cleanEvent(Event_GameData event) {
    }

    static void retired() {
        PBEditSafety.toast("\u91d1\u94b1\u7cfb\u7edf\u5df2\u79fb\u9664\uff1b\u65e7\u91d1\u94b1\u6761\u4ef6\u6309\u5de5\u4e1a\u5b9e\u529b\u6298\u7b97\u5224\u5b9a\uff0c\u65e7\u91d1\u94b1\u5956\u52b1\u4e0d\u518d\u751f\u6548");
    }

    // ---------------------------------------------------------------- AI 能力权重

    private static int capGame;
    private static int capTurn = Integer.MIN_VALUE;
    private static double[] capFactories = new double[0];
    private static boolean[] capKnown = new boolean[0];

    /** 每回合每国只扫描一次工厂；换存档或换回合自动失效。 */
    private static double factoriesCached(int civ) {
        int game = System.identityHashCode(CFG.game);
        int turn = Game_Calendar.currentTurn();
        if (game != capGame || turn != capTurn) {
            capGame = game;
            capTurn = turn;
            int n = 0;
            try {
                n = CFG.game == null ? 0 : CFG.game.getCivsSize();
            } catch (RuntimeException ex) {
                n = 0;
            }
            int len = Math.max(n + 1, Math.max(civ + 1, 16));
            capFactories = new double[len];
            capKnown = new boolean[len];
        }
        if (civ < 0) return 0.0;
        if (civ >= capKnown.length) {
            int len = civ + 16;
            double[] f = new double[len];
            boolean[] k = new boolean[len];
            System.arraycopy(capFactories, 0, f, 0, capFactories.length);
            System.arraycopy(capKnown, 0, k, 0, capKnown.length);
            capFactories = f;
            capKnown = k;
        }
        if (!capKnown[civ]) {
            capFactories[civ] = IndustryRules.factories(civ, false) + IndustryRules.factories(civ, true);
            capKnown[civ] = true;
        }
        return capFactories[civ];
    }

    static long aiCapacity(Civilization civ) {
        if (civ == null) return 0L;
        double factories = factoriesCached(civ.getCivID());
        int manpower = Math.max(0, ManpowerSupport.available(civ));
        double v = manpower * 4.0 + factories * 1000.0;
        v = Math.min(1.0e8, v);
        v = Math.max(1000.0, v);
        return (long) v;
    }

    static long recruitmentCapacity(Civilization civ) {
        if (civ == null) return 0L;
        long m = Math.max(0L, (long) ManpowerSupport.available(civ));
        return Math.min(1000000000L, m * 8L);
    }

    // ---------------------------------------------------------------- 经济等级

    /**
     * 代替旧财政收入计算 League 等级：按有效工厂（民工 + 军工，占领区按 0.4 计）排名，
     * 最强国家的 90% 记为满级 10，与原版“预算 / 最高预算 × 10”的刻度一致。
     */
    static void league() {
        Game game = CFG.game;
        if (game == null) return;
        int n = game.getCivsSize();
        double[] score = new double[n];
        double max = 0.0;
        for (int c = 1; c < n; c++) {
            Civilization civ = game.getCiv(c);
            if (civ == null || civ.getNumOfProvinces() <= 0) continue;
            double s;
            try {
                s = IndustryRules.factories(c, false) + IndustryRules.factories(c, true);
            } catch (RuntimeException ex) {
                s = 0.0;
            }
            score[c] = Math.max(0.0, s);
            max = Math.max(max, score[c]);
        }
        double scale = Math.max(1.0, max * 0.9);
        for (int c = 1; c < n; c++) {
            Civilization civ = game.getCiv(c);
            if (civ == null || civ.getNumOfProvinces() <= 0) continue;
            civ.iLeague = Math.min(10, (int) (score[c] / scale * 10.0));
        }
    }
}
