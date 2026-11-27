package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/**
 * v369：大纲每一项改成“上面一行标题，下面一行内容和操作”。
 * 原来的每项是“标题　内容”，这里拆成两行：第一行只有标题，第二行是内容加上点了会去哪。
 * 列表项里的换行由菜单自动画成下方的小字行，两行点哪一行都进入同一个页面。
 */
final class Ui369 {
    private Ui369() {}

    private static final String[][] ACTION = {
        {"陆军", "进入征兵与编制"},
        {"海军", "进入海军司令部"},
        {"生产", "进入生产线"},
        {"建设", "进入工厂建设"},
        {"科研", "进入科技树"},
        {"国策", "进入国策树"},
        {"贸易", "进入贸易"},
        {"占领区", "查看占领区"},
        {"志愿军", "管理志愿军"},
    };

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void outline(List labels) {
        if (labels == null) return;
        for (int i = 0; i < labels.size(); i++) {
            Object o = labels.get(i);
            if (!(o instanceof String)) continue;
            labels.set(i, split((String) o));
        }
    }

    static String split(String s) {
        if (s == null || s.isEmpty() || s.indexOf('\n') >= 0) return s;
        String prefix = "";
        char c0 = s.charAt(0);
        if (c0 >= 1 && c0 <= 3) {
            prefix = String.valueOf(c0);
            s = s.substring(1);
        }
        String title = s, body = "";
        int k = s.indexOf('　');
        if (k > 0) {
            title = s.substring(0, k).trim();
            body = s.substring(k + 1).trim();
        }
        String act = "";
        for (String[] a : ACTION) {
            if (title.equals(a[0])) {
                act = a[1];
                break;
            }
        }
        StringBuilder sb = new StringBuilder(prefix).append(title).append('\n');
        if (!body.isEmpty()) sb.append(body);
        if (!act.isEmpty()) sb.append(body.isEmpty() ? "" : "　·　").append(act).append(" ›");
        return sb.toString();
    }
}
