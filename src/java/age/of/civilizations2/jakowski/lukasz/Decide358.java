package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * v358：文明视图左边原来是空的（原版预算面板的金钱内容已被隐藏），改成“决议”面板：
 *  - 国家决议：逐条列出，能执行的点一下弹出确认（效果、花费），不能执行的显示原因；
 *  - 政党决议：可执行数量，点开政党决议；
 *  - 整合领土：可整合的省份数量与进行中的整合，点开整合列表；
 *  只对本国显示可执行内容；查看别国时提示“决议只对本国可用”。
 *
 *  同时：顶栏燃油改成进度条（Fuel 部分）。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Decide358 {
    private Decide358() {}

    private static SliderMenu panel;
    private static int panelW, panelH;

    /** Menu_InGame_FlagAction_Bot_Left 构造时：替换原版（已被隐藏的）预算内容。 */
    static void rows(List list, int w, int h) {
        panelW = w;
        panelH = h;
        list.clear();
        list.addAll(build(w));
    }

    /** 构造完成后记下面板，执行决议后用于刷新。 */
    static void attach(SliderMenu m) {
        panel = m;
    }

    private static List build(int w) {
        List out = new ArrayList();
        int pad = Math.max(2, CFG.PADDING);
        int x = pad;
        int rw = Math.max(10, w - pad * 2);
        int rh = Math.max(CFG.TEXT_HEIGHT + pad * 3, CFG.BUTTON_HEIGHT * 2 / 3);
        int y = pad;
        int me = FrontRoster.country();
        int viewed = Menu_InGame_CivilizationView.iCivID;
        if (me <= 0) {
            out.add(row("决议 · 没有可操作的国家", x, y, rw, rh, null));
            return out;
        }
        if (viewed > 0 && viewed != me) {
            out.add(row("决议只对本国可用 · 返回本国视图后查看", x, y, rw, rh, null));
            return out;
        }
        out.add(row(Hi341.KEY + "决议 · 政治点数 " + PoliticalPower.get(me), x, y, rw, rh, null));
        y += rh;

        // 国家决议
        out.add(row("—— 国家决议 ——", x, y, rw, rh, null));
        y += rh;
        try {
            final DecisionDesk$Status st = new DecisionDesk$Status(me);
            for (final DecisionDesk$Decision d : DecisionDesk$Decision.values()) {
                final boolean ok = st.ready(d);
                String why = ok ? null : st.reason(d);
                String text = (ok ? Hi341.GOOD : "") + d.title + " · " + (ok ? d.price : short1(why)) + (ok ? " ›" : "");
                out.add(row(text, x, y, rw, rh, new Runnable() {
                    public void run() { national(d); }
                }));
                y += rh;
            }
        } catch (RuntimeException ex) {
            out.add(row("国家决议暂时无法读取", x, y, rw, rh, null));
            y += rh;
        }

        // 政党决议
        out.add(row("—— 政党决议 ——", x, y, rw, rh, null));
        y += rh;
        int pn = 0;
        try {
            pn = PartyDecisions.readyCount(me);
        } catch (RuntimeException ex) {
            pn = 0;
        }
        out.add(row((pn > 0 ? Hi341.GOOD : "") + "政党决议 · " + (pn > 0 ? pn + " 项可执行" : "暂无可执行") + " ›", x, y, rw, rh,
                new Runnable() { public void run() { PartyDecisions.open(); } }));
        y += rh;

        // 整合领土
        out.add(row("—— 整合领土 ——", x, y, rw, rh, null));
        y += rh;
        final int civ = me;
        int ready = Core357.list(me, false).size();
        int running = Core357.list(me, true).size();
        String t = ready > 0 ? Hi341.GOOD + "可整合 " + ready + " 省" : "暂无可整合的领土";
        if (running > 0) t += " · 整合中 " + running + " 省";
        out.add(row(t + " ›", x, y, rw, rh, new Runnable() { public void run() { Core357.open(civ); } }));
        y += rh;
        out.add(row("全部决议页 ›", x, y, rw, rh, new Runnable() { public void run() { DecisionDesk.open(); } }));
        return out;
    }

    private static String short1(String why) {
        if (why == null || why.isEmpty()) return "暂不可用";
        int k = why.indexOf('\n');
        String s = k > 0 ? why.substring(0, k) : why;
        return s.length() > 18 ? s.substring(0, 18) + "…" : s;
    }

    private static EventEditorUi$Row row(String text, int x, int y, int w, int h, Runnable r) {
        return new EventEditorUi$Row(text, x, y, w, h, r == null ? new Runnable() { public void run() {} } : r);
    }

    private static void national(final DecisionDesk$Decision d) {
        final int me = FrontRoster.country();
        DecisionDesk$Status st = new DecisionDesk$Status(me);
        final boolean ok = st.ready(d);
        List<String> rows = new ArrayList<String>();
        rows.add(d.title + " · " + d.price);
        try {
            String e = st.effect(d);
            if (e != null && !e.isEmpty()) rows.add(e);
        } catch (RuntimeException ex) {
            // 忽略
        }
        if (ok) rows.add(Hi341.KEY + "执行 ›");
        else rows.add(Hi341.WARN + "不能执行：" + st.reason(d));
        final int go = ok ? rows.size() - 1 : -1;
        OrderMenu.show("国家决议", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i != go) return;
                DecisionDesk$Status now = new DecisionDesk$Status(me);
                if (!now.ready(d)) {
                    FieldTouch.note("条件已变化，无法执行");
                    return;
                }
                boolean done;
                try {
                    done = DecisionDesk.apply(now, d);
                } catch (RuntimeException ex) {
                    done = false;
                }
                FieldTouch.note(done ? "已执行 · " + d.title : "执行失败");
                refresh();
            }
        }, null);
    }

    static void refresh() {
        SliderMenu m = panel;
        if (m == null) return;
        try {
            m.initMenu(null, m.getPosX(), m.getPosY(), panelW, panelH, build(panelW), false, false);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    /** Bot_Left.actionElement 开头：点到的是本面板的行就执行。 */
    static boolean click(SliderMenu m, int i) {
        if (i < 0 || i >= m.getMenuElementsSize()) return true;
        MenuElement e = m.getMenuElement(i);
        if (e instanceof EventEditorUi$Row) {
            panel = m;
            e.actionElement(i);
        }
        return true;
    }

    // ------------------------------------------------------------------ 燃油进度条

    private static final Color BACK = new Color(0.10f, 0.11f, 0.12f, 0.85f);
    private static final Color EDGE = new Color(0.35f, 0.37f, 0.40f, 0.9f);

    /** 替换 FuelHud$Top.draw：整格是一条进度条（库存 / 容量），上面写“燃油 xx%”，净消耗时加剩余天数。 */
    static void fuel(FuelHud$Top top, SpriteBatch b, int ox, int oy) {
        FuelHud$Reading r = top.data;
        if (r == null) return;
        int pad = Math.max(1, CFG.PADDING / 2);
        int x = top.getPosX() + ox + pad;
        int y = top.getPosY() + oy + pad * 2;
        int w = Math.max(4, top.getWidth() - pad * 2);
        int h = Math.max(4, top.getHeight() - pad * 4);
        double ratio = r.capacity > 0 ? Math.max(0, Math.min(1, r.stock / r.capacity)) : 0;
        IndustryUi$StockCard.rect(b, x - 1, y - 1, w + 2, h + 2, EDGE);
        IndustryUi$StockCard.rect(b, x, y, w, h, BACK);
        int fw = (int) Math.round(w * ratio);
        if (fw > 0) {
            Color c = r.color();
            IndustryUi$StockCard.rect(b, x, y, fw, h, new Color(c.r, c.g, c.b, 0.85f));
        }
        String s = "燃油 " + Math.round(ratio * 100) + "%";
        if (r.daily < -1e-6 && r.days > 0) s += " · " + r.days + "天";
        else if (r.daily > 1e-6 && ratio < 0.999) s += " ↑";
        b.setColor(Color.WHITE);
        UiLayout.text(b, s, top.getPosX() + ox, top.getPosY() + oy, top.getWidth(), top.getHeight(), Color.WHITE, true);
        b.setColor(Color.WHITE);
    }
}
