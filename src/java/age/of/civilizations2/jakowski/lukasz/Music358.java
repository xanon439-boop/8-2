package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * v358：特殊音乐触发。
 *  规则：某国（按国家标签）占领目标省份周围 N 圈内的任意一个省（含目标省本身），就播放指定音乐一次，
 *  播完自动回到正常的音乐列表（使用原版事件“播放音乐”的同一套强制播放机制，音乐放在 music/ 目录下）。
 *  例：RUS · 柏林 · 1 圈 · berlin_falls.ogg —— 俄国占领柏林或与柏林相邻的任意一个省就播放。
 *
 *  规则保存在目标省份上（随存档），剧本编辑器里设置后随剧本保存（Scenario_GameData.music358）。
 *  每条规则一局只触发一次；同一回合有多条满足时，按顺序一回合放一首。
 *  编辑入口：剧本编辑中心 → 剧本逻辑 → 特殊音乐触发。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Music358 {
    private Music358() {}

    /** 一条规则：标签|圈数|音乐|是否已触发(0/1) */
    static String encode(String tag, int radius, String file, boolean fired) {
        return tag + "|" + radius + "|" + file + "|" + (fired ? 1 : 0);
    }

    static String[] decode(String s) {
        String[] a = s == null ? new String[0] : s.split("\\|", -1);
        if (a.length < 3) return null;
        String[] r = new String[4];
        r[0] = a[0];
        r[1] = a[1];
        r[2] = a[2];
        r[3] = a.length > 3 ? a[3] : "0";
        return r;
    }

    static List<String> rules(Province p) {
        if (p == null || p.saveProvinceData == null) return null;
        return p.saveProvinceData.music358;
    }

    static int civByTag(String tag) {
        Game g = CFG.game;
        for (int i = 1; i < g.getCivsSize(); i++) {
            try {
                Civilization c = g.getCiv(i);
                if (c != null && c.getNumOfProvinces() > 0 && tag.equalsIgnoreCase(c.getCivTag())) return i;
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
        return -1;
    }

    static Set<Integer> ring(int center, int radius) {
        Set<Integer> seen = new HashSet<Integer>();
        ArrayDeque<int[]> q = new ArrayDeque<int[]>();
        seen.add(center);
        q.add(new int[] {center, 0});
        while (!q.isEmpty()) {
            int[] cur = q.removeFirst();
            if (cur[1] >= radius) continue;
            Province p = CFG.game.getProvince(cur[0]);
            if (p == null) continue;
            for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                int nb = p.getNeighboringProvinces(k);
                Province q2 = CFG.game.getProvince(nb);
                if (q2 == null || q2.getSeaProvince() || !seen.add(nb)) continue;
                q.add(new int[] {nb, cur[1] + 1});
            }
        }
        return seen;
    }

    /** 每回合（Dip345.advance）检查。 */
    static void tick(Game g) {
        try {
            if (PBMusic.isForced()) return;
        } catch (RuntimeException ex) {
            // 忽略
        }
        for (int i = 0; i < g.getProvincesSize(); i++) {
            Province p = g.getProvince(i);
            List<String> list = rules(p);
            if (list == null || list.isEmpty()) continue;
            for (int k = 0; k < list.size(); k++) {
                String[] r = decode(list.get(k));
                if (r == null || "1".equals(r[3])) continue;
                int civ = civByTag(r[0]);
                if (civ <= 0) continue;
                int radius;
                try {
                    radius = Math.max(0, Integer.parseInt(r[1].trim()));
                } catch (NumberFormatException ex) {
                    radius = 1;
                }
                boolean hit = false;
                for (int id : ring(i, radius)) {
                    Province q = g.getProvince(id);
                    if (q != null && q.getCivID() == civ) {
                        hit = true;
                        break;
                    }
                }
                if (!hit) continue;
                list.set(k, encode(r[0], radius, r[2], true));
                boolean ok;
                try {
                    ok = PBMusic.playForce(r[2]);
                } catch (RuntimeException ex) {
                    ok = false;
                }
                if (!ok) SystemEvents.log("特殊音乐未能播放 · " + r[2]);
                return; // 一回合只放一首
            }
        }
    }

    /**
     * 音乐文件位置（PBMusic.playForce 用，事件“播放音乐”也一样）：
     *  - 只写文件名（berlin.ogg）→ 游戏内 music/berlin.ogg（原来的行为）；
     *  - 带目录的相对路径（mods/kr/sound/berlin.ogg）→ 依次找游戏内、本地、外部存储；
     *  - 以 / 开头的完整路径（/sdcard/AoC2/berlin.ogg）→ 直接用这个文件。
     *  传入的是原版拼好的 "music/" + 名字。
     */
    static com.badlogic.gdx.files.FileHandle handle(String built) {
        com.badlogic.gdx.Files fs = com.badlogic.gdx.Gdx.files;
        String name = built == null ? "" : built.trim();
        if (name.startsWith("music/")) name = name.substring(6).trim();
        try {
            if (name.startsWith("/")) return fs.absolute(name);
            if (name.indexOf('/') >= 0) {
                com.badlogic.gdx.files.FileHandle h = fs.internal(name);
                if (h.exists()) return h;
                try {
                    h = fs.local(name);
                    if (h.exists()) return h;
                } catch (RuntimeException ex) {
                    // 忽略
                }
                try {
                    h = fs.external(name);
                    if (h.exists()) return h;
                } catch (RuntimeException ex) {
                    // 忽略
                }
                com.badlogic.gdx.files.FileHandle m = fs.internal("music/" + name);
                if (m.exists()) return m;
                return fs.internal(name);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return fs.internal("music/" + name);
    }

    // ------------------------------------------------------------------ 剧本保存 / 读取

    static void capture(Scenario_GameData s) {
        try {
            Map<Integer, ArrayList<String>> out = new HashMap<Integer, ArrayList<String>>();
            Game g = CFG.game;
            for (int i = 0; i < g.getProvincesSize(); i++) {
                List<String> list = rules(g.getProvince(i));
                if (list == null || list.isEmpty()) continue;
                ArrayList<String> copy = new ArrayList<String>();
                for (String x : list) {
                    String[] r = decode(x);
                    if (r != null) copy.add(encode(r[0], parse(r[1]), r[2], false));
                }
                if (!copy.isEmpty()) out.put(i, copy);
            }
            s.music358 = out.isEmpty() ? null : out;
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    static void restore(Scenario_GameData s) {
        try {
            Game g = CFG.game;
            for (int i = 0; i < g.getProvincesSize(); i++) {
                Province p = g.getProvince(i);
                if (p != null && p.saveProvinceData != null) p.saveProvinceData.music358 = null;
            }
            if (s == null || s.music358 == null) return;
            for (Object o : s.music358.entrySet()) {
                Map.Entry e = (Map.Entry) o;
                int id = ((Integer) e.getKey()).intValue();
                Province p = id >= 0 && id < g.getProvincesSize() ? g.getProvince(id) : null;
                if (p == null || p.saveProvinceData == null) continue;
                p.saveProvinceData.music358 = new ArrayList<String>((List<String>) e.getValue());
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    private static int parse(String s) {
        try {
            return Math.max(0, Integer.parseInt(s.trim()));
        } catch (RuntimeException ex) {
            return 1;
        }
    }

    // ------------------------------------------------------------------ 编辑器

    static void editor() {
        final List<int[]> refs = new ArrayList<int[]>();
        List<String> rows = new ArrayList<String>();
        rows.add(Hi341.KEY + "新增规则（目标省 = 当前在地图上选中的省）›");
        refs.add(null);
        Game g = CFG.game;
        for (int i = 0; i < g.getProvincesSize(); i++) {
            List<String> list = rules(g.getProvince(i));
            if (list == null) continue;
            for (int k = 0; k < list.size(); k++) {
                String[] r = decode(list.get(k));
                if (r == null) continue;
                rows.add(r[0] + " 占领 " + g.getProvince(i).getName() + " 周围 " + r[1] + " 圈 → " + r[2] + " · 点按修改/删除");
                refs.add(new int[] {i, k});
            }
        }
        OrderMenu.show("特殊音乐触发", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i == 0) {
                    add();
                    return;
                }
                if (i < 0 || i >= refs.size() || refs.get(i) == null) return;
                rule(refs.get(i));
            }
        }, null);
    }

    private static void rule(final int[] ref) {
        final List<String> list = rules(CFG.game.getProvince(ref[0]));
        if (list == null || ref[1] >= list.size()) return;
        final String[] r = decode(list.get(ref[1]));
        if (r == null) return;
        List<String> rows = new ArrayList<String>();
        rows.add("更换音乐路径（当前：" + r[2] + "）›");
        rows.add("删除这条规则");
        rows.add("返回");
        OrderMenu.show(r[0] + " → " + Music358Names.province(ref[0]), rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i == 0) {
                    FieldTouch.note("文件名 = music/ 下的文件；带目录 = 相对路径；/ 开头 = 完整路径");
                    EditorKeyboard.open(0, r[2], new EditorKeyboard$Saved() {
                        public void input(String file) {
                            if (file == null || file.trim().isEmpty()) return;
                            if (ref[1] < list.size()) list.set(ref[1], encode(r[0], parse(r[1]), file.trim(), "1".equals(r[3])));
                            FieldTouch.note("音乐已改为：" + file.trim());
                            editor();
                        }
                    }, false);
                    return;
                }
                if (i == 1 && ref[1] < list.size()) list.remove(ref[1]);
                editor();
            }
        }, null);
    }

    private static void add() {
        final int prov = CFG.game.getActiveProvinceID();
        Province p = prov >= 0 ? CFG.game.getProvince(prov) : null;
        if (p == null || p.getSeaProvince()) {
            FieldTouch.note("请先在地图上点选目标省份（例如柏林）");
            return;
        }
        FieldTouch.note("输入占领国的国家标签，例如 RUS");
        EditorKeyboard.open(0, "RUS", new EditorKeyboard$Saved() {
            public void input(final String tag) {
                if (tag == null || tag.trim().isEmpty()) return;
                final String t = tag.trim().toUpperCase(java.util.Locale.ROOT);
                List<String> rows = new ArrayList<String>();
                for (int r = 0; r <= 3; r++) rows.add(r == 0 ? "只算目标省本身" : "目标省周围 " + r + " 圈");
                OrderMenu.show("占领范围 · " + t + " → " + Music358Names.province(prov), rows, new OrderMenu$Pick() {
                    public void choose(final int radius) {
                        if (radius < 0 || radius > 3) return;
                        FieldTouch.note("音乐：只写文件名 = music/ 下；带目录 = 相对路径；/ 开头 = 完整路径");
                        EditorKeyboard.open(0, ".ogg", new EditorKeyboard$Saved() {
                            public void input(String file) {
                                if (file == null || file.trim().isEmpty()) return;
                                Province pp = CFG.game.getProvince(prov);
                                if (pp.saveProvinceData.music358 == null) pp.saveProvinceData.music358 = new ArrayList<String>();
                                pp.saveProvinceData.music358.add(encode(t, radius, file.trim(), false));
                                FieldTouch.note("已添加：" + t + " 占领 " + pp.getName() + " 周围 " + radius + " 圈时播放 " + file.trim());
                                editor();
                            }
                        }, false);
                    }
                }, null);
            }
        }, false);
    }
}

final class Music358Names {
    private Music358Names() {}

    static String province(int id) {
        try {
            return CFG.game.getProvince(id).getName();
        } catch (RuntimeException ex) {
            return "#" + id;
        }
    }
}
