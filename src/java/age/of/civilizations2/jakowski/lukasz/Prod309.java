package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/**
 * v309：生产页手感。
 * 1. 每条军工生产线加“全投”“清零”两个快捷按钮；
 * 2. 缺口最大的生产线标题加“· 最缺”；
 * 3. “按当前需求分配一次”后提示各线增减了几座；
 * 4. 地图提醒“闲置军工”（Touch304.extra 调用 idleAlert）。
 */
final class Prod309 {
    private Prod309() {}

    private static int reserve;

    /** ProductionBoard.row 在画“已分配”一行前调用；船坞行不加按钮。 */
    static void quick(IndustryUi$Panel p, final ProductionBoard$Allocation a, final int assigned, final int avail,
            boolean dock, int y) {
        reserve = 0;
        try {
            if (dock || a == null || p == null || p.rows == null) return;
            int pad = p.pad;
            int inner = p.w - pad * 2;
            int gap = Math.max(3, pad / 2);
            int unit = Math.max(24, Math.min(p.rh, inner / 6));
            int bw = Math.max(unit, CFG.TEXT_HEIGHT * 2 + gap);
            int bh = CFG.TEXT_HEIGHT * 2 + gap;
            int qx = pad + inner - bw;
            int x1 = qx - (bw + gap);
            int x2 = x1 - (bw + gap);
            if (x2 < pad + bw * 2) return;
            p.rows.add(new ProductionBoard$Control("全投", "把 " + avail + " 座闲置军工全部投入这条生产线",
                    x1, y, bw, bh, new Runnable() {
                        public void run() {
                            a.set(assigned + avail);
                        }
                    }, avail > 0));
            p.rows.add(new ProductionBoard$Control("清零", "这条生产线的 " + assigned + " 座军工全部放回闲置",
                    x2, y, bw, bh, new Runnable() {
                        public void run() {
                            a.set(0);
                        }
                    }, assigned > 0));
            reserve = (bw + gap) * 2;
        } catch (RuntimeException ex) {
            reserve = 0;
        }
    }

    static int reserve() {
        int r = reserve;
        reserve = 0;
        return r;
    }

    /** 生产线标题：缺口最大（且大于 0）的一条加“· 最缺”。unmet 为 [补员, 换装, 训练][装备类]。 */
    static String title(String name, double[][] unmet, int line) {
        try {
            if (unmet == null || line < 0 || line >= 5) return name;
            double mine = gap(unmet, line);
            if (mine <= 0.0) return name;
            for (int i = 0; i < 5; i++) if (i != line && gap(unmet, i) > mine) return name;
            return name + " · 最缺";
        } catch (RuntimeException ex) {
            return name;
        }
    }

    private static double gap(double[][] unmet, int i) {
        double s = 0.0;
        for (int k = 0; k < unmet.length && k < 3; k++) if (unmet[k] != null && i < unmet[k].length) s += unmet[k][i];
        return s;
    }

    /** 代替 ProductionLines$3.run：一键按需分配，并报告各线变化。 */
    static void autoOnce(IndustryUi$Panel p, IndustryRules$Country country) {
        int civ = p.country;
        int[] before = new int[6];
        for (int i = -1; i < 5; i++) before[i + 1] = Equipment.count(civ, i);
        Equipment.plan(civ, true);
        if (country != null) country.autoEquipment = false;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            int d = Equipment.count(civ, i) - before[i + 1];
            if (d == 0) continue;
            if (b.length() > 0) b.append("、");
            b.append(Equipment.NAMES[i]).append(d > 0 ? " +" : " ").append(d);
        }
        p.message = b.length() == 0 ? "已按需求核对，各线不需要调整；当前为手动模式"
                : "已按需求分配：" + b + "；闲置 " + Equipment.count(civ, -1) + " 座；当前为手动模式";
        p.rebuild();
    }

    /** 地图提醒：有闲置军工时提示，点击打开生产页。 */
    static void idleAlert(int civ, List alerts) {
        int idle = Equipment.count(civ, -1);
        if (idle <= 0) return;
        final int n = idle;
        alerts.add(new Hoi4Hud$AlertItem("闲置军工", IndustryUi$StockCard.GOLD, new Runnable() {
            public void run() {
                ProductionDesk.open();
                try {
                    FieldTouch.note("有 " + n + " 座军工没有分配生产线");
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
        }));
    }
}
