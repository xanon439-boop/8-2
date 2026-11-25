package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** v322：新开 KR 剧本时，按 kr_resources.json 的地图坐标把 KR 各州资源放到对应省份。 */
final class Kr322 {
    private Kr322() {}

    private static final class Dep {
        String owner;
        String name;
        int state;
        float x, y;
        int[] amounts = new int[Res322.N];
    }

    private static String readFile() {
        try {
            if (Gdx.files == null) return null;
            FileHandle f = Gdx.files.external("AoC2_Frontline/kr_resources.json");
            if (f != null && f.exists()) return f.readString("UTF-8");
        } catch (RuntimeException ignored) {
            // 继续读安装包
        }
        try {
            if (Gdx.files == null) return null;
            FileHandle f = Gdx.files.internal("frontline/kr_resources.json");
            if (f != null && f.exists()) return f.readString("UTF-8");
        } catch (RuntimeException ignored) {
            // 没有文件
        }
        return null;
    }

    private static List<Dep> load() {
        String text = readFile();
        if (text == null) return null;
        JsonValue root = new JsonReader().parse(text);
        JsonValue list = root == null ? null : root.get("deposits");
        if (list == null || !list.isArray()) return null;
        List<Dep> out = new ArrayList<Dep>();
        for (JsonValue c = list.child(); c != null; c = c.next()) {
            Dep d = new Dep();
            d.owner = c.getString("owner", "").toUpperCase(Locale.ROOT);
            d.name = c.getString("name", "");
            d.state = c.getInt("state", 0);
            d.x = c.getFloat("x", 0f);
            d.y = c.getFloat("y", 0f);
            JsonValue a = c.get("amounts");
            if (a == null || !a.isArray()) continue;
            for (int i = 0; i < Res322.N && i < a.size; i++) d.amounts[i] = Math.max(0, a.getInt(i));
            out.add(d);
        }
        return out;
    }

    private static boolean kaiserreich() {
        try {
            return "kaissreich".equals(CFG.game.getGameScenarios().getScenarioTag(CFG.game.getScenarioID()));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static String tag(Scenario_GameData sd, int civ) {
        if (civ <= 0) return "";
        try {
            String t = sd.getCivTag(civ - 1);
            if (t == null) return "";
            int k = t.indexOf('_');
            if (k >= 0) t = t.substring(0, k);
            return t.toUpperCase(Locale.ROOT);
        } catch (RuntimeException ex) {
            return "";
        }
    }

    /** 返回 KR 坐标资源表；不是 KR 剧本或数据不可用时原样返回 fallback。 */
    static Map deposits(Scenario_GameData sd, Map fallback) {
        try {
            if (sd == null || CFG.game == null || !kaiserreich()) return fallback;
            List<Dep> deps = load();
            if (deps == null || deps.isEmpty()) {
                SystemEvents.log("KR资源坐标表读取失败，沿用原有开局资源");
                return fallback;
            }
            Game g = CFG.game;
            int n = g.getProvincesSize();
            float[] px = new float[n], py = new float[n];
            boolean[] land = new boolean[n];
            String[] owner = new String[n];
            for (int i = 0; i < n; i++) {
                Province p = g.getProvince(i);
                if (p == null) continue;
                land[i] = HubSupply.land(p);
                if (!land[i]) continue;
                px[i] = p.getCenterX() + p.getShiftX();
                py[i] = p.getCenterY() + p.getShiftY();
                owner[i] = tag(sd, p.getCivID());
            }
            // 省份坐标 = 城市坐标 × 地图缩放；缩放取命中本国省份最多的一个，避免缩放读错。
            int mapScale = 1;
            try {
                mapScale = Math.max(1, CFG.map.getMapBG().getMapScale());
            } catch (RuntimeException ignored) {
                mapScale = 1;
            }
            int[] scales = {mapScale, 1, 2, 3, 4};
            float best = mapScale;
            int bestHits = -1;
            for (int s : scales) {
                int hits = 0;
                for (Dep d : deps) {
                    int k = nearest(px, py, land, owner, d.x * s, d.y * s, d.owner, 40f * s);
                    if (k >= 0) hits++;
                }
                if (hits > bestHits) {
                    bestHits = hits;
                    best = s;
                }
            }
            Map<Integer, int[]> out = new LinkedHashMap<Integer, int[]>();
            int placedOwn = 0, placedNear = 0, placedFar = 0, missed = 0;
            for (Dep d : deps) {
                float x = d.x * best, y = d.y * best;
                int k = nearest(px, py, land, owner, x, y, d.owner, 60f * best);
                if (k >= 0) placedOwn++;
                else {
                    k = nearest(px, py, land, owner, x, y, null, 25f * best);
                    if (k >= 0) placedNear++;
                    else {
                        k = nearest(px, py, land, owner, x, y, d.owner, 150f * best);
                        if (k >= 0) placedFar++;
                    }
                }
                if (k < 0) {
                    missed++;
                    SystemEvents.log("KR资源未落地：州 " + d.state + " " + d.name);
                    continue;
                }
                Integer key = Integer.valueOf(k);
                int[] a = out.get(key);
                if (a == null) {
                    a = new int[Res322.N];
                    out.put(key, a);
                }
                for (int i = 0; i < Res322.N; i++) a[i] = (int) Math.min(100000L, (long) a[i] + d.amounts[i]);
            }
            SystemEvents.log("已按 KR 坐标摆放资源：" + deps.size() + " 条（本国 " + placedOwn + "，就近 " + placedNear
                    + "，远距 " + placedFar + "，未落地 " + missed + "），地图缩放 " + (int) best);
            return out;
        } catch (RuntimeException ex) {
            try {
                SystemEvents.log("KR资源坐标摆放出错，沿用原有开局资源：" + ex);
            } catch (RuntimeException ignored) {
                // 日志失败不影响开局
            }
            return fallback;
        }
    }

    private static int nearest(float[] px, float[] py, boolean[] land, String[] owner, float x, float y,
                               String tag, float radius) {
        int best = -1;
        float bestD = radius * radius;
        for (int i = 0; i < px.length; i++) {
            if (!land[i]) continue;
            if (tag != null && !tag.equals(owner[i])) continue;
            float dx = px[i] - x, dy = py[i] - y;
            float dd = dx * dx + dy * dy;
            if (dd <= bestD) {
                bestD = dd;
                best = i;
            }
        }
        return best;
    }
}
