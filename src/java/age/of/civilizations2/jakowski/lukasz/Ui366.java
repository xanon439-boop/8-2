package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v366：界面整理。
 *  - 大纲各行统一成“名称　要点”，去掉显示不出来的 › 符号、点击提示和截断的长句。
 *  - 外交第三行改成真正的“选择国家 · 外交行动”列表。
 *  - 从贸易返回时关掉底下的生产界面，回到大纲。
 */
final class Ui366 {
    private Ui366() {}

    /** 大纲 · 建设行：民工 / 军工 数量。 */
    static String build(int civ) {
        try {
            int civil = (int) Math.round(EventData.read("factories.civilian", civ));
            int mil = (int) Math.round(EventData.read("factories.military", civ));
            return "民工 " + civil + " · 军工 " + mil;
        } catch (RuntimeException ex) {
            return "工厂与船坞";
        }
    }

    /** 去掉“· 点击…”之类的操作提示。 */
    static String clean(String s) {
        if (s == null) return "";
        int i = s.indexOf(" · 点击");
        if (i < 0) i = s.indexOf("·点击");
        if (i >= 0) s = s.substring(0, i);
        return s.replace(" ›", "").replace("›", "").trim();
    }

    /** 大纲 · 国策行。 */
    static String focus(int civ) {
        try {
            FocusTrees$CountryState st = FocusTrees.state(civ);
            if (st != null && st.activeId != null && st.activeId.length() > 0) {
                FocusTrees$Node n = FocusTrees.findNode(FocusTrees.treeFor(civ), st.activeId);
                if (n != null && n.name != null) return "国策　进行中：" + n.name;
            }
            return "国策　未选择";
        } catch (RuntimeException ex) {
            return "国策";
        }
    }

    /** 贸易主页的返回：关掉生产界面，回到大纲。从外交里打开的贸易保持原样。 */
    static Runnable tradeBack(final CampaignTrade$Desk desk) {
        if (desk == null || desk.diplomacy != null) return null;
        return new Runnable() {
            public void run() {
                try {
                    if (desk.panel != null) desk.panel.close();
                } catch (RuntimeException ex) {
                    // 忽略
                }
                try {
                    Outline340.open();
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
        };
    }

    /** 外交菜单：选择一个国家，打开它的外交面板（和在地图上点它的领土一样）。 */
    static Runnable countryPicker(final int me) {
        return new Runnable() {
            public void run() {
                pick(me);
            }
        };
    }

    static void pick(final int me) {
        final Game g = CFG.game;
        if (g == null) return;
        final Set<Integer> neigh = new HashSet<Integer>();
        try {
            Civilization c = g.getCiv(me);
            for (int i = 0; i < c.getNumOfProvinces(); i++) {
                Province p = g.getProvince(c.getProvinceID(i));
                for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                    Province q = g.getProvince(p.getNeighboringProvinces(k));
                    if (q != null && !q.getSeaProvince() && q.getCivID() > 0 && q.getCivID() != me) neigh.add(q.getCivID());
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        final List<Integer> ids = new ArrayList<Integer>();
        for (int i = 1; i < g.getCivsSize(); i++) {
            try {
                if (i != me && g.getCiv(i).getNumOfProvinces() > 0) ids.add(i);
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
        Collections.sort(ids, new Comparator<Integer>() {
            public int compare(Integer a, Integer b) {
                int ra = rank(g, me, a, neigh), rb = rank(g, me, b, neigh);
                if (ra != rb) return ra - rb;
                return g.getCiv(b).getNumOfProvinces() - g.getCiv(a).getNumOfProvinces();
            }
        });
        while (ids.size() > 80) ids.remove(ids.size() - 1);
        List<String> labels = new ArrayList<String>();
        for (int id : ids) {
            String tag = "";
            try {
                if (g.getCivsAtWar(me, id)) tag = "（交战）";
                else if (neigh.contains(id)) tag = "（邻国）";
            } catch (RuntimeException ex) {
                tag = "";
            }
            labels.add(g.getCiv(id).getCivName() + tag);
        }
        OrderMenu.show("选择国家 · 外交行动", labels, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= ids.size()) return;
                try {
                    CFG.setActiveCivInfo(ids.get(i));
                    CFG.menuManager.setVisible_InGame_CivInfo(true);
                } catch (RuntimeException ex) {
                    FieldTouch.note("暂时打不开该国外交面板，请在地图上点它的领土");
                }
            }
        }, new Runnable() {
            public void run() {
                Vol340.diplomacy(me);
            }
        });
    }

    private static int rank(Game g, int me, int id, Set<Integer> neigh) {
        try {
            if (g.getCivsAtWar(me, id)) return 0;
        } catch (RuntimeException ex) {
            // 忽略
        }
        return neigh.contains(id) ? 1 : 2;
    }
}
