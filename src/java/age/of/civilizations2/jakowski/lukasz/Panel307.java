package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * v307：国家统计页左侧加入“内阁”“决议”两张卡片（查看本国时显示），点击打开原有的内阁、决议面板。
 * 卡片是真正的菜单元素（PolicyCards$Card），由 Panel304.draw 在每帧开头同步；
 * 点击由菜单的 actionElement 开头转交给 action()。
 */
final class Panel307 {
    private Panel307() {}

    /** 每个菜单实例：{原生元素数, 内阁卡, 决议卡, 科研卡, 自动选题卡}。 */
    private static final Map<SliderMenu, int[]> STATE = new WeakHashMap<SliderMenu, int[]>();
    private static final Map<SliderMenu, String> SIG = new WeakHashMap<SliderMenu, String>();
    /** 内阁、决议数据每 0.5 秒最多重算一次。 */
    private static int dataCiv = -1;
    private static long dataAt;
    private static String[] dataCab;
    private static String[] dataDec;
    private static String[] dataRes;

    /** Panel304.draw 开头调用。 */
    static void sync(SliderMenu menu) {
        PopExport320.maybe();
        try {
            if (menu == null || !Panel304.target(menu)) return;
            int[] st = STATE.get(menu);
            if (st == null) {
                int n = menu.getMenuElementsSize();
                st = new int[] {n, n, n + 1, n + 2, n + 3};
                for (int k = 1; k <= 4; k++) {
                    menu.industryAttach(card("", "", new String[0], 0, 0, 10, k));
                    menu.getMenuElement(st[k]).setVisible(false);
                }
                menu.updateMenuElements_IsInView();
                STATE.put(menu, st);
            }
            int player = FrontRoster.country();
            int viewed = CFG.getActiveCivInfo();
            boolean show = player > 0 && viewed == player;
            int w = menu.getWidth();
            int h = menu.getHeight();
            int top = 0;
            for (int i = 0; i < st[0] && i < menu.getMenuElementsSize(); i++) {
                MenuElement e = menu.getMenuElement(i);
                if (e == null || !e.getVisible()) continue;
                if (e instanceof Button_Transparent || e.getHeight() > h / 2) continue;
                top = Math.max(top, e.getPosY() + e.getHeight());
            }
            int pad = Math.max(4, CFG.PADDING * 2);
            int cw = Math.max(40, (w - pad * 3) / 2);
            long now = System.currentTimeMillis();
            if (show && (player != dataCiv || now - dataAt > 500L || dataCab == null)) {
                dataCiv = player;
                dataAt = now;
                dataCab = cabinet(player);
                dataDec = decisions(player);
                dataRes = Research310.summary(player);
            }
            String[] cab = show ? dataCab : new String[0];
            String[] dec = show ? dataDec : new String[0];
            String[] res = show && dataRes != null ? dataRes : new String[0];
            String sig = show + "|" + top + "|" + w + "|" + Game_Calendar.TURN_ID + "|" + join(cab) + "|" + join(dec) + "|" + join(res);
            if (sig.equals(SIG.get(menu))) return;
            SIG.put(menu, sig);
            int y = top + pad;
            MenuElement a = card("内阁", cab.length > 0 ? cab[0] : "", rest(cab), pad, y, cw, 1);
            MenuElement b = card("决议", dec.length > 0 ? dec[0] : "", rest(dec), pad * 2 + cw, y, cw, 2);
            int y2 = y + Math.max(a.getHeight(), b.getHeight()) + pad;
            MenuElement r = card("科研", res.length > 0 ? res[0] : "", rest(res), pad, y2, cw, 3);
            boolean idle = res.length > 0 && res[0].startsWith("空闲");
            MenuElement q = card("空槽自动选题", idle ? "按电脑的选题规则给每个空槽开一个项目" : "没有空闲科研槽",
                    new String[0], pad * 2 + cw, y2, cw, 4);
            a.setVisible(show);
            b.setVisible(show);
            r.setVisible(show);
            q.setVisible(show && idle);
            menu.setMenuElement(st[1], a);
            menu.setMenuElement(st[2], b);
            menu.setMenuElement(st[3], r);
            menu.setMenuElement(st[4], q);
            menu.updateMenuElements_IsInView();
        } catch (RuntimeException ex) {
            // 卡片失败不影响统计页
        }
    }

    /** 菜单 actionElement 开头调用；是本类卡片时执行并返回 true。 */
    static boolean action(SliderMenu menu, int i) {
        try {
            int[] st = STATE.get(menu);
            if (st == null || (i != st[1] && i != st[2] && i != st[3] && i != st[4])) return false;
            MenuElement e = menu.getMenuElement(i);
            if (e != null && e.getVisible()) e.actionElement(i);
            return true;
        } catch (RuntimeException ex) {
            return true;
        }
    }

    private static MenuElement card(String title, String state, String[] lines, int x, int y, int w, final int kind) {
        Runnable run = new Runnable() {
            public void run() {
                switch (kind) {
                    case 1: Advisors.open(); break;
                    case 2: DecisionsUi.open(); break;
                    case 3: TechView.open(); break;
                    default:
                        int n = Research310.autoFill(FrontRoster.country());
                        dataCab = null;
                        try {
                            FieldTouch.note(n > 0 ? "已为 " + n + " 个空槽开始科研" : "没有可开始的项目");
                        } catch (RuntimeException ex) {
                            // 忽略提示失败
                        }
                }
            }
        };
        Color tone = Panel304.title();
        PolicyCards$Card c = new PolicyCards$Card(title, state, lines, tone, 0, run, x, y, w);
        c.setPosX(x);
        c.setPosY(y);
        return c;
    }

    /** 第 0 项为状态行，其余为明细。 */
    static String[] cabinet(int civ) {
        String[] slots = Advisors.slots(civ);
        int n = slots == null ? 0 : slots.length;
        java.util.List<String> names = new java.util.ArrayList<String>();
        for (int i = 0; i < n; i++) {
            Advisors$Advisor a = slots[i] == null || slots[i].length() == 0 ? null : Advisors.get(slots[i]);
            if (a != null) names.add((a.role == null ? "" : a.role + "：") + a.name);
        }
        // v314：精简，只列已任命的顾问，最多 3 行
        java.util.List<String> out = new java.util.ArrayList<String>();
        out.add("已任命 " + names.size() + " / " + n + " · 点击管理");
        for (int i = 0; i < names.size() && i < 3; i++) out.add(names.get(i));
        return out.toArray(new String[0]);
    }

    static String[] decisions(int civ) {
        DecisionDesk$Status s = new DecisionDesk$Status(civ);
        java.util.List<String> ready = new java.util.ArrayList<String>();
        for (DecisionDesk$Decision d : DecisionDesk$Decision.values()) {
            try {
                if (s.ready(d)) ready.add(d.title);
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
        int total = DecisionDesk.readyCount(civ);
        // v314：精简，最多列 2 项，其余合并为“等 N 项”
        java.util.List<String> out = new java.util.ArrayList<String>();
        out.add((total > 0 ? "可执行 " + total + " 项" : "暂无可执行") + " · 点击打开");
        if (!ready.isEmpty()) {
            String line = ready.get(0) + (ready.size() > 1 ? "、" + ready.get(1) : "");
            if (total > 2) line += " 等";
            out.add(line);
        }
        return out.toArray(new String[0]);
    }

    private static String[] rest(String[] a) {
        if (a.length <= 1) return new String[0];
        String[] r = new String[a.length - 1];
        System.arraycopy(a, 1, r, 0, r.length);
        return r;
    }

    private static String join(String[] a) {
        StringBuilder b = new StringBuilder();
        for (String s : a) b.append(s).append(';');
        return b.toString();
    }
}
