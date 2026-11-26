package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * v361：铁路系统（参照钢铁雄心4）。
 *
 *  数据：剧本文件夹里的 <剧本>_RAIL.json（补给中心位置 + 铁路线）。新开局时读入：
 *    - 清掉剧本原有的补给中心，按文件重新放置；各国首都至少有 1 级补给中心；
 *    - 铁路写进每个省的存档数据（rail361：相邻省编号、等级成对存放），之后随存档保存。
 *  规则（钢铁雄心4）：
 *    - 补给从首都出发，沿本国控制的铁路送到各补给中心；
 *    - 一条线路能送多少由沿途最低的铁路等级决定（瓶颈）：1 级 55% · 2 级 70% · 3 级 85% · 4 级 95% · 5 级 100%；
 *    - 首都所在的补给中心 100%；
 *    - 没有铁路连到首都的补给中心：自身或铁路沿线有港口 → 50%（海运），否则 20%；
 *    - 铁路经过的省被敌人占领就会断开，占领敌方铁路和补给中心后可为己方所用。
 *  地图上画出铁路，等级越高越粗越亮；补给中心说明里显示铁路连通情况。
 *  v361c：补给地图模式下不论缩放都显示铁路，并按连通情况上色：
 *    本国连通首都 = 绿（越高级越亮）；本国但与首都断开 = 红；他国铁路 = 灰。
 *  v361e：和钢铁雄心4一样靠占领铁路沿线的省来切断补给：
 *    - 铁路路线经过的每个省都是铁路的一段；任何一段被敌人占领，后面的补给中心立刻断开首都（不用等下回合）。
 *    - 自己的、盟友的、宗主/附庸的、给了军事通行权的省可以走铁路；交战国和其他国家的省不行。
 *    - 点省份时显示：切断此省会让哪些补给中心与首都断开。
 *  v361d：像钢铁雄心4一样看出铁路经过哪些省：铁路经过的每个省中心画一个站点圆点
 *    （等级越高越大）；点省份时补给说明里写“铁路经过本省 · 几级 · 通往哪些省”。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Rail361 {
    private Rail361() {}

    static final float[] FLOW = {0.20f, 0.55f, 0.70f, 0.85f, 0.95f, 1.00f};
    static final float NAVAL = 0.50f;

    // ------------------------------------------------------------------ 读剧本

    /** HubSupply.restore 末尾：s 不为空表示新开局（读档时为空，铁路已在存档里）。 */
    static void scenario(Scenario_GameData s) {
        if (s == null) return;
        try {
            Game g = CFG.game;
            String tag = g.getGameScenarios().getScenarioTag(g.getScenarioID());
            String path = "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/" + tag + "/" + tag + "_RAIL.json";
            FileHandle f = Gdx.files.internal(path);
            if (!f.exists()) {
                FileHandle l = Gdx.files.local(path);
                if (l.exists()) f = l;
                else return;
            }
            apply(new JsonReader().parse(f.readString("UTF-8")));
        } catch (Throwable ex) {
            SystemEvents.log("铁路数据未能读取 · " + ex);
        }
    }

    static void apply(JsonValue root) {
        Game g = CFG.game;
        int n = g.getProvincesSize();
        JsonValue hubs = root.get("hubs");
        if (hubs != null && hubs.size > 0) {
            for (int i = 0; i < n; i++) {
                Province p = g.getProvince(i);
                if (p != null && !p.getSeaProvince() && p.getLevelOfSupply() > 0) p.setLevelOfSupply(0);
            }
            for (JsonValue h = hubs.child; h != null; h = h.next) {
                int id = h.getInt("p", -1);
                if (id < 0 || id >= n) continue;
                Province p = g.getProvince(id);
                if (p == null || p.getSeaProvince()) continue;
                p.setLevelOfSupply(Math.max(1, Math.min(5, h.getInt("l", 1))));
            }
        }
        for (int c = 1; c < g.getCivsSize(); c++) {
            try {
                Civilization civ = g.getCiv(c);
                if (civ == null || civ.getNumOfProvinces() <= 0) continue;
                int cap = civ.getCapitalProvinceID();
                if (cap >= 0 && cap < n && g.getProvince(cap).getLevelOfSupply() <= 0) g.getProvince(cap).setLevelOfSupply(1);
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
        List<int[]>[] adj = new List[n];
        JsonValue rails = root.get("rails");
        int lines = 0;
        if (rails != null) {
            for (JsonValue r = rails.child; r != null; r = r.next) {
                int lv = Math.max(1, Math.min(5, r.getInt("l", 1)));
                int[] path = r.get("path") == null ? null : r.get("path").asIntArray();
                if (path == null) continue;
                lines++;
                for (int k = 0; k + 1 < path.length; k++) link(adj, n, path[k], path[k + 1], lv);
            }
        }
        for (int i = 0; i < n; i++) {
            Province p = g.getProvince(i);
            if (p == null || p.saveProvinceData == null) continue;
            List<int[]> e = adj[i];
            if (e == null || e.isEmpty()) {
                p.saveProvinceData.rail361 = null;
                continue;
            }
            int[] a = new int[e.size() * 2];
            for (int k = 0; k < e.size(); k++) {
                a[k * 2] = e.get(k)[0];
                a[k * 2 + 1] = e.get(k)[1];
            }
            p.saveProvinceData.rail361 = a;
        }
        changed();
        SystemEvents.log("铁路已载入 · " + lines + " 条线路");
    }

    private static void link(List<int[]>[] adj, int n, int a, int b, int lv) {
        if (a < 0 || b < 0 || a >= n || b >= n || a == b) return;
        put(adj, a, b, lv);
        put(adj, b, a, lv);
    }

    private static void put(List<int[]>[] adj, int a, int b, int lv) {
        if (adj[a] == null) adj[a] = new ArrayList<int[]>();
        for (int[] e : adj[a]) {
            if (e[0] == b) {
                e[1] = Math.max(e[1], lv);
                return;
            }
        }
        adj[a].add(new int[] {b, lv});
    }

    // ------------------------------------------------------------------ 补给计算

    private static int version;
    private static Object cacheGame;
    private static int cacheTurn = Integer.MIN_VALUE, cacheVersion = -1, cacheStamp;
    private static int[] railProv;
    private static Object railProvGame;
    private static int railProvVersion = -1;

    /** 所有铁路省的控制者指纹：有省份易手就重新计算。 */
    private static int stamp(Game g) {
        if (railProvGame != g || railProvVersion != version || railProv == null) {
            int n = g.getProvincesSize(), c = 0;
            int[] tmp = new int[n];
            for (int i = 0; i < n; i++) if (rails(g.getProvince(i)) != null) tmp[c++] = i;
            railProv = Arrays.copyOf(tmp, c);
            railProvGame = g;
            railProvVersion = version;
        }
        int h = 17;
        for (int i : railProv) h = h * 31 + g.getProvince(i).getCivID();
        return h;
    }

    /** 某国的铁路能不能走这个省（钢铁雄心4：本国、盟友、宗主/附庸、通行权）。 */
    private static boolean passable(Game g, int civ, Province pv) {
        int o = pv.getCivID();
        if (o == civ) return true;
        if (o <= 0) return false;
        try {
            if (g.getCivsAtWar(civ, o)) return false;
            Civilization a = g.getCiv(civ), b = g.getCiv(o);
            if (a.getAllianceID() > 0 && a.getAllianceID() == b.getAllianceID()) return true;
            if (a.getPuppetOfCivID() == o || b.getPuppetOfCivID() == civ) return true;
            if (a.getPuppetOfCivID() == b.getPuppetOfCivID() && a.getPuppetOfCivID() != civ && a.getPuppetOfCivID() != o
                    && a.getPuppetOfCivID() > 0 && a.getPuppetOfCivID() != a.getCivID()) return true;
            return g.getMilitaryAccess(o, civ) > 0;
        } catch (RuntimeException ex) {
            return false;
        }
    }
    private static final Map<Integer, float[]> FLOWS = new HashMap<Integer, float[]>();

    static void changed() {
        version++;
        FLOWS.clear();
    }

    private static int[] rails(Province p) {
        return p == null || p.saveProvinceData == null ? null : p.saveProvinceData.rail361;
    }

    /** 某国各省的铁路供给系数（只算该国控制的省）。 */
    static float[] flows(int civ) {
        Game g = CFG.game;
        int turn = Game_Calendar.TURN_ID;
        int st = stamp(g);
        if (cacheGame != g || cacheTurn != turn || cacheVersion != version || cacheStamp != st) {
            cacheStamp = st;
            FLOWS.clear();
            cacheGame = g;
            cacheTurn = turn;
            cacheVersion = version;
        }
        float[] f = FLOWS.get(civ);
        if (f != null) return f;
        f = compute(civ, -1);
        FLOWS.put(civ, f);
        return f;
    }

    /** 计算某国各省铁路系数；cutProv ≥ 0 时假设该省被切断。 */
    private static float[] compute(int civ, int cutProv) {
        Game g = CFG.game;
        float[] f;
        int n = g.getProvincesSize();
        int[] best = new int[n];
        Arrays.fill(best, 0);
        int cap = -1;
        try {
            cap = g.getCiv(civ).getCapitalProvinceID();
        } catch (RuntimeException ex) {
            cap = -1;
        }
        if (cap >= 0 && cap < n && cap != cutProv && g.getProvince(cap).getCivID() == civ) {
            // 最宽路径：瓶颈等级尽量高
            best[cap] = 9;
            PriorityQueue<int[]> pq = new PriorityQueue<int[]>(64, new java.util.Comparator<int[]>() {
                public int compare(int[] x, int[] y) {
                    return y[1] - x[1];
                }
            });
            pq.add(new int[] {cap, 9});
            while (!pq.isEmpty()) {
                int[] cur = pq.poll();
                if (cur[1] < best[cur[0]]) continue;
                int[] e = rails(g.getProvince(cur[0]));
                if (e == null) continue;
                for (int k = 0; k + 1 < e.length; k += 2) {
                    int v = e[k];
                    if (v < 0 || v >= n) continue;
                    Province pv = g.getProvince(v);
                    if (pv == null || v == cutProv || !passable(g, civ, pv)) continue;
                    int b = Math.min(cur[1], e[k + 1]);
                    if (b > best[v]) {
                        best[v] = b;
                        pq.add(new int[] {v, b});
                    }
                }
            }
        }
        f = new float[n];
        for (int i = 0; i < n; i++) {
            if (best[i] >= 9) f[i] = 1f;
            else if (best[i] > 0) f[i] = FLOW[Math.min(5, best[i])];
            else f[i] = -1f; // 未连通，交给 scale 判断港口
        }
        return f;
    }

    /** 未连通首都的补给中心：自身或它所在的本国铁路网里有港口 → 海运。 */
    private static boolean naval(int prov, int civ) {
        Game g = CFG.game;
        int n = g.getProvincesSize();
        boolean[] seen = new boolean[n];
        java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<Integer>();
        q.add(prov);
        seen[prov] = true;
        int steps = 0;
        while (!q.isEmpty() && steps++ < 400) {
            int u = q.poll();
            Province p = g.getProvince(u);
            if (p != null && p.getLevelOfPort() > 0) return true;
            int[] e = rails(p);
            if (e == null) continue;
            for (int k = 0; k + 1 < e.length; k += 2) {
                int v = e[k];
                if (v < 0 || v >= n || seen[v]) continue;
                Province pv = g.getProvince(v);
                if (pv == null || pv.getCivID() != civ) continue;
                seen[v] = true;
                q.add(v);
            }
        }
        return false;
    }

    /** 补给中心系数。没有铁路数据（旧剧本）时保持 1，不影响原有补给。 */
    static float factor(int prov, int civ) {
        try {
            if (!hasRails()) return 1f;
            float[] f = flows(civ);
            if (prov < 0 || prov >= f.length) return 1f;
            if (f[prov] >= 0f) return f[prov];
            return naval(prov, civ) ? NAVAL : FLOW[0];
        } catch (RuntimeException ex) {
            return 1f;
        }
    }

    /** SupplyNetwork.addCenter：补给中心产量乘铁路系数。 */
    static long scale(long production, int prov, Civilization c) {
        if (c == null) return production;
        return (long) (production * factor(prov, c.getCivID()));
    }

    private static Object railsGame;
    private static int railsVersion = -1;
    private static boolean railsAny;

    static boolean hasRails() {
        Game g = CFG.game;
        if (railsGame == g && railsVersion == version) return railsAny;
        railsGame = g;
        railsVersion = version;
        railsAny = false;
        for (int i = 0; i < g.getProvincesSize(); i++) {
            if (rails(g.getProvince(i)) != null) {
                railsAny = true;
                break;
            }
        }
        return railsAny;
    }

    /** HubSupply.detail 末尾：补给中心说明里写铁路情况。 */
    static void detail(StringBuilder sb, int prov) {
        try {
            if (!hasRails() || prov < 0) return;
            Province p = CFG.game.getProvince(prov);
            int civ = p.getCivID();
            if (civ <= 0) return;
            int[] e = rails(p);
            int best = 0;
            if (e != null) for (int k = 1; k < e.length; k += 2) best = Math.max(best, e[k]);
            sb.append("\n铁路：").append(best > 0 ? "本省最高 " + best + " 级" : "本省没有铁路");
            if (p.getLevelOfSupply() > 0) {
                float f = factor(prov, civ);
                float[] fl = flows(civ);
                String how = fl[prov] >= 1f ? "首都" : fl[prov] > 0f ? "铁路连通首都" : f >= NAVAL ? "未连通首都 · 走海运" : "未连通首都";
                sb.append("\n补给中心效率 ").append(Math.round(f * 100)).append("% · ").append(how);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    // ------------------------------------------------------------------ 地图绘制

    private static Texture tex;
    private static final Color[] COL = {
        new Color(0.35f, 0.35f, 0.35f, 0.9f),
        new Color(0.55f, 0.52f, 0.46f, 0.9f),
        new Color(0.68f, 0.62f, 0.48f, 0.92f),
        new Color(0.80f, 0.70f, 0.46f, 0.95f),
        new Color(0.88f, 0.76f, 0.44f, 0.95f),
        new Color(0.95f, 0.83f, 0.45f, 1f)};
    private static final Color SHADE = new Color(0.08f, 0.07f, 0.06f, 0.75f);
    private static final Color CUT = new Color(0.90f, 0.25f, 0.20f, 0.95f);
    private static final Color OTHER = new Color(0.55f, 0.55f, 0.55f, 0.75f);
    private static final Color[] LINKED = {
        new Color(0.30f, 0.60f, 0.30f, 0.95f),
        new Color(0.35f, 0.68f, 0.33f, 0.95f),
        new Color(0.40f, 0.76f, 0.36f, 0.95f),
        new Color(0.46f, 0.84f, 0.40f, 0.95f),
        new Color(0.54f, 0.92f, 0.45f, 0.95f),
        new Color(0.64f, 1.00f, 0.52f, 1f)};

    /** FieldTouch.draw：在地图上画铁路。 */
    static void draw(SpriteBatch b) {
        try {
            if (!hasRails()) return;
            if (tex == null) tex = ImageManager.getImage(Images.pix255_255_255).getTexture();
            Game g = CFG.game;
            float scale = CFG.map.getMapScale().getCurrentScale();
            boolean supplyMap = false;
            try {
                supplyMap = HubSupply.mode();
            } catch (RuntimeException ex) {
                supplyMap = false;
            }
            if (scale < 0.35f && !supplyMap) return;
            int me = supplyMap ? FrontRoster.country() : -1;
            float[] fl = me > 0 ? flows(me) : null;
            int W = CFG.GAME_WIDTH, H = CFG.GAME_HEIGHT;
            int n = g.getProvincesSize();
            float base = Math.max(supplyMap ? 1.5f : 1f, scale * (supplyMap ? 1.6f : 1.2f));
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < n; i++) {
                    Province p = g.getProvince(i);
                    int[] e = rails(p);
                    if (e == null) continue;
                    int x1 = SeaMap.x(p, scale), y1 = SeaMap.y(p, scale);
                    for (int k = 0; k + 1 < e.length; k += 2) {
                        int v = e[k];
                        if (v <= i || v >= n) continue;
                        Province q = g.getProvince(v);
                        int x2 = SeaMap.x(q, scale), y2 = SeaMap.y(q, scale);
                        if (Math.abs(x2 - x1) > W) continue; // 跨地图边缘
                        if (Math.max(x1, x2) < -20 || Math.min(x1, x2) > W + 20 || Math.max(y1, y2) < -20 || Math.min(y1, y2) > H + 20) continue;
                        int lv = Math.max(1, Math.min(5, e[k + 1]));
                        float t = base * (0.7f + lv * 0.35f);
                        if (pass == 0) {
                            line(b, x1, y1, x2, y2, t + 2f, SHADE);
                            continue;
                        }
                        Color c = COL[lv];
                        if (fl != null) {
                            boolean mine = p.getCivID() == me && q.getCivID() == me;
                            if (!mine) c = OTHER;
                            else if (fl[i] > 0f && fl[v] > 0f) c = LINKED[lv];
                            else c = CUT;
                        }
                        line(b, x1, y1, x2, y2, t, c);
                    }
                }
            }
            // 站点：铁路经过的每个省
            float r0 = Math.max(supplyMap ? 2f : 1.5f, scale * (supplyMap ? 2.2f : 1.6f));
            for (int i = 0; i < n; i++) {
                Province p = g.getProvince(i);
                int[] e = rails(p);
                if (e == null) continue;
                int x = SeaMap.x(p, scale), y = SeaMap.y(p, scale);
                if (x < -20 || x > W + 20 || y < -20 || y > H + 20) continue;
                int lv = 1;
                for (int k = 1; k < e.length; k += 2) lv = Math.max(lv, Math.min(5, e[k]));
                Color c = COL[lv];
                if (fl != null) c = p.getCivID() != me ? OTHER : fl[i] > 0f ? LINKED[lv] : CUT;
                int rad = Math.max(1, Math.round(r0 + lv * 0.4f * Math.max(1f, scale)));
                FrontlineRules.circle(b, x, y, rad + 1, SHADE);
                FrontlineRules.circle(b, x, y, rad, c);
            }
            b.setColor(Color.WHITE);
        } catch (RuntimeException ex) {
            // 不影响地图
        }
    }

    /** 省份补给说明（CampaignOps.supplyDetail）末尾：铁路经过情况。 */
    static String provinceDetail(String base, int prov) {
        try {
            if (!hasRails() || prov < 0 || prov >= CFG.game.getProvincesSize()) return base;
            Province p = CFG.game.getProvince(prov);
            if (p == null || p.getSeaProvince()) return base;
            int[] e = rails(p);
            StringBuilder sb = new StringBuilder(base == null ? "" : base);
            if (e == null) {
                sb.append("\n铁路：没有经过本省");
                return sb.toString();
            }
            int lv = 0;
            StringBuilder to = new StringBuilder();
            for (int k = 0; k + 1 < e.length; k += 2) {
                lv = Math.max(lv, e[k + 1]);
                if (to.length() > 0) to.append("、");
                try {
                    to.append(CFG.game.getProvince(e[k]).getName()).append("（").append(e[k + 1]).append(" 级）");
                } catch (RuntimeException ex) {
                    to.append("#").append(e[k]);
                }
            }
            sb.append("\n铁路：经过本省 · 最高 ").append(lv).append(" 级");
            int civ = p.getCivID();
            if (civ > 0) {
                float[] fl = flows(civ);
                sb.append(fl[prov] > 0f ? " · 连通首都" : " · 与首都断开");
            }
            sb.append("\n通往：").append(to);
            if (civ > 0) {
                float[] now = flows(civ), cut = compute(civ, prov);
                StringBuilder lost = new StringBuilder();
                int cnt = 0;
                Game g = CFG.game;
                for (int i = 0; i < now.length; i++) {
                    if (i == prov || now[i] <= 0f || cut[i] > 0f) continue;
                    Province q = g.getProvince(i);
                    if (q.getCivID() != civ || q.getLevelOfSupply() <= 0) continue;
                    if (cnt < 6) lost.append(cnt > 0 ? "、" : "").append(q.getName());
                    cnt++;
                }
                String who = g.getCiv(civ).getCivName();
                if (cnt == 0) sb.append("\n切断本省：").append(who).append("的补给中心都还有别的铁路连到首都");
                else sb.append("\n切断本省（占领）：").append(who).append(" 的 ").append(cnt).append(" 个补给中心与首都断开：")
                        .append(lost).append(cnt > 6 ? " 等" : "");
            }
            return sb.toString();
        } catch (RuntimeException ex) {
            return base;
        }
    }

    private static void line(SpriteBatch b, float x1, float y1, float x2, float y2, float t, Color c) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.5f) return;
        float ang = (float) Math.toDegrees(Math.atan2(-dy, dx));
        b.setColor(c);
        b.draw(tex, x1, -y1 - t / 2f, 0f, t / 2f, len, t, 1f, 1f, ang, 0, 0, 1, 1, false, false);
    }
}
