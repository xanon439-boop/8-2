package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/** v321：舰种效果与隐藏的旧科研项目兼容。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Research321 {
    private Research321() {}

    static String[] effects(String[] old) {
        String[] out = Arrays.copyOf(old, 17);
        String[] added = {"ship_dd", "ship_cl", "ship_bb", "ship_ss"};
        System.arraycopy(added, 0, out, 13, 4);
        return out;
    }

    static String[] labels(String[] old) {
        String[] out = Arrays.copyOf(old, 17);
        String[] added = {"驱逐舰战斗力", "巡洋舰战斗力", "主力舰战斗力", "潜艇战斗力"};
        System.arraycopy(added, 0, out, 13, 4);
        return out;
    }

    static boolean hidden(Research$Project p) {
        return p != null && p.n != null && ("plot".equals(p.n.id)
                || "escorts".equals(p.n.id) || "liaison".equals(p.n.id));
    }

    static void legacy() {
        String[] ids = {"plot", "escorts", "liaison"};
        String[] names = {"海图测绘", "护航研究", "舰岸联络"};
        int[] years = {1937, 1940, 1944};
        int[] work = {18, 22, 32};
        double[] bonus = {14, 5, 22};
        for (int i = 0; i < ids.length; i++) {
            Research$Project p = (Research$Project) Research.catalog.get(ids[i]);
            if (p == null) {
                p = new Research$Project();
                p.n = new FocusTrees$Node();
                p.n.id = ids[i];
                p.n.name = names[i];
                p.n.turns = work[i];
                p.work = work[i];
                p.year = years[i];
                p.yearLabel = String.valueOf(years[i]);
                p.bonus = bonus[i];
                p.group = "海军";
                p.groupId = "dock1";
                Research.catalog.put(ids[i], p);
            }
            p.kind = 7;
        }
        for (Object value : Research.branches.values()) {
            Iterator it = ((List) value).iterator();
            while (it.hasNext()) {
                FocusTrees$Node n = (FocusTrees$Node) it.next();
                if (hidden((Research$Project) Research.catalog.get(n.id))) it.remove();
            }
        }
    }

    /** 新舰种按同一行从左向右进阶；旧科研继续按原有行号校验。 */
    static boolean prior(Research$Project before, Research$Project after) {
        if (after.kind >= 13) return before.kind == after.kind
                && before.n.row == after.n.row && before.n.col < after.n.col;
        return before.n.row < after.n.row;
    }
}
