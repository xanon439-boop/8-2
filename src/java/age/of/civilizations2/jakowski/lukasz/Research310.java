package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v310：科研手感。
 * 1. 地图提醒“空闲科研槽 N”，点击打开科技树；
 * 2. 统计页“科研”卡片：各槽项目与预计回合，点击打开科技树；
 * 3. “空槽自动选题”：按电脑的选题规则给所有空槽各开一个项目。
 */
final class Research310 {
    private Research310() {}

    static void idleAlert(int civ, List alerts) {
        if (CFG.SPECTATOR_MODE) return;
        int free = ResearchUi.free(civ);
        if (free <= 0) return;
        final int n = free;
        alerts.add(new Hoi4Hud$AlertItem("空闲科研", IndustryUi$StockCard.GOLD, new Runnable() {
            public void run() {
                TechView.open();
                try {
                    FieldTouch.note("有 " + n + " 个科研槽空闲");
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
        }));
    }

    /** 第 0 项为状态行，其余为各槽明细。 */
    static String[] summary(int civ) {
        Research$State st = Research.state(civ);
        int n = st == null ? 0 : st.slots;
        List<String> out = new ArrayList<String>();
        int free = 0;
        for (int i = 0; i < n; i++) {
            String key = st.running == null || i >= st.running.length ? null : st.running[i];
            if (key == null) {
                free++;
                out.add("槽" + (i + 1) + "：空闲");
                continue;
            }
            Research$Project p = (Research$Project) Research.catalog.get(key);
            String name = p != null && p.n != null && p.n.name != null ? p.n.name : key;
            int eta = -1;
            try {
                if (p != null) eta = Research.eta(civ, st, p);
            } catch (RuntimeException ex) {
                eta = -1;
            }
            out.add("槽" + (i + 1) + "：" + Panel304.clip(name, 10) + (eta > 0 ? " · 约 " + eta + " 回合" : ""));
        }
        out.add(0, (free > 0 ? "空闲 " + free + " 槽" : "全部在研") + " · 点击打开科技树");
        return out.toArray(new String[0]);
    }

    /** 给所有空槽按电脑规则各选一个项目，返回开工数。 */
    static int autoFill(int civ) {
        if (CFG.SPECTATOR_MODE || civ <= 0) return 0;
        Research$State st = Research.state(civ);
        Civilization c = CFG.game.getCiv(civ);
        if (st == null || c == null || st.running == null) return 0;
        int started = 0;
        int keep = st.cursor;
        try {
            for (int i = 0; i < st.slots && i < st.running.length; i++) {
                if (st.running[i] != null) continue;
                Research$Project p = Research.ai(st, c, i);
                if (p == null || p.n == null || p.n.id == null) continue;
                boolean dup = false;
                for (String r : st.running) if (p.n.id.equals(r)) dup = true;
                if (dup) continue;
                st.cursor = i;
                if (Research.start(civ, p.n.id)) started++;
            }
        } finally {
            st.cursor = keep;
        }
        return started;
    }
}
