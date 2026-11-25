package age.of.civilizations2.jakowski.lukasz;

import java.util.Iterator;
import java.util.Map;

/** v322：资源从 3 种扩到 6 种（0钢 1油 2胶 3铝 4钨 5铬），旧存档里的 3 项数组统一补齐。 */
final class Res322 {
    private Res322() {}

    static final int N = 6;
    static final int MIXED = 6;

    static int[] pad(int[] a) {
        if (a == null || a.length >= N) return a;
        int[] b = new int[N];
        System.arraycopy(a, 0, b, 0, a.length);
        return b;
    }

    static double[] pad(double[] a) {
        if (a == null || a.length >= N) return a;
        double[] b = new double[N];
        System.arraycopy(a, 0, b, 0, a.length);
        return b;
    }

    /** 替代 int[].clone()：复制并保证至少 6 项。 */
    static Object padClone(int[] a) {
        if (a == null) return null;
        int[] b = new int[Math.max(N, a.length)];
        System.arraycopy(a, 0, b, 0, a.length);
        return b;
    }

    /** 把 Map 里所有不足 6 项的 int[] 原地补齐。 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void padMap(Map m) {
        if (m == null || m.isEmpty()) return;
        try {
            for (Iterator it = m.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry e = (Map.Entry) it.next();
                Object v = e.getValue();
                if (v instanceof int[] && ((int[]) v).length < N) e.setValue(pad((int[]) v));
            }
        } catch (RuntimeException ignored) {
            // 只读 Map：保持原样，读取处另有越界保护
        }
    }

    static void fix(IndustryRules$Country c) {
        if (c == null) return;
        c.materialStock148 = pad(c.materialStock148);
        c.materialStockTargets148 = pad(c.materialStockTargets148);
        padMap(c.materialOrders);
        fix(c.materialResult);
        fix(c.industryWorkMaterials);
    }

    static void fix(CampaignTrade$Result r) {
        if (r == null) return;
        r.demand = pad(r.demand);
        r.domestic = pad(r.domestic);
        r.imports = pad(r.imports);
        r.exports = pad(r.exports);
        r.importLotsByMaterial = pad(r.importLotsByMaterial);
        r.hullsByMaterial = pad(r.hullsByMaterial);
        r.exactDemand = pad(r.exactDemand);
        r.stockAtOpening = pad(r.stockAtOpening);
        padMap(r.deliveries);
    }

    /** 资源分布图分组：单一资源返回其下标，多种返回 MIXED，没有返回 -1。 */
    static int group(int[] d, int filter) {
        if (d == null) return -1;
        if (filter >= 0) return filter < d.length && filter < N && d[filter] > 0 ? filter : -1;
        int found = -1;
        for (int i = 0; i < Math.min(N, d.length); i++) {
            if (d[i] > 0) {
                if (found >= 0) return MIXED;
                found = i;
            }
        }
        return found;
    }

    static long markerAmount(int[] d, int filter) {
        if (d == null) return 0;
        if (filter >= 0) return filter < d.length ? d[filter] : 0;
        long sum = 0;
        for (int i = 0; i < Math.min(N, d.length); i++) sum += Math.max(0, d[i]);
        return sum;
    }

    static int maxOf(int[] d) {
        int m = 0;
        if (d == null) return 0;
        for (int i = 0; i < Math.min(N, d.length); i++) m = Math.max(m, d[i]);
        return m;
    }

    /** 省份资源面板第 i 种资源的数字。 */
    static String provText(int cell, int i) {
        try {
            Object v = ResourceYield.perTurn(CFG.game).get(Integer.valueOf(cell));
            int[] d = v instanceof int[] ? (int[]) v : null;
            int n = d != null && i < d.length ? Math.max(0, d[i]) : 0;
            return CFG.getNumber_SHORT(n);
        } catch (RuntimeException ex) {
            return "0";
        }
    }

    /** 顶栏人力：1.9M、850K、1.2B 这样的简写。 */
    static String compact(long v) {
        long a = Math.abs(v);
        String sign = v < 0 ? "-" : "";
        if (a < 1000L) return sign + a;
        double x;
        String u;
        if (a < 1000000L) { x = a / 1000.0; u = "K"; }
        else if (a < 1000000000L) { x = a / 1000000.0; u = "M"; }
        else { x = a / 1000000000.0; u = "B"; }
        String t = x >= 100 ? String.valueOf((long) x) : (x >= 10 ? String.format(java.util.Locale.US, "%.1f", x) : String.format(java.util.Locale.US, "%.2f", x));
        if (t.indexOf('.') >= 0) { while (t.endsWith("0")) t = t.substring(0, t.length() - 1); if (t.endsWith(".")) t = t.substring(0, t.length() - 1); }
        return sign + t + u;
    }

    // ---- 资源分布图顶栏：[全部][◀][当前资源][▶][退出][收起] ----
    static final String[] SHORT_NAMES = {"钢铁", "石油", "橡胶", "铝", "钨", "铬"};

    static boolean hudSel(int filter, int index) {
        return filter < 0 ? index == 0 : index == 2;
    }

    static String hudLabel(int index, String old) {
        if (index == 1) return "◀";
        if (index == 3) return "▶";
        if (index == 2) return mapFilterName;
        return old;
    }

    static String mapFilterName = "资源";

    static int hudFilter(int id, int f) {
        int n;
        if (id == 0x28) n = -1;
        else if (id == 0x29) n = f < 0 ? N - 1 : (f + N - 1) % N;
        else n = f < 0 ? 0 : (f + 1) % N;
        mapFilterName = n < 0 ? "资源" : SHORT_NAMES[n];
        return n;
    }
}
