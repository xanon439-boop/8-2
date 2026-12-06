package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v399s6j：外交、法律、军队、看板整屏面板的显示层缓存与节流参数。
 *
 * 所有状态都是本类的静态变量（只存在内存里，换局、换回合、换国或面板重开时由键比对作废），不新增任何存档字段，
 * 也不给任何已有类（含可序列化类）加字段：被覆盖的面板类只调用本类的方法，字段全部放在这里。本类不可序列化。
 */
final class Perf400s6j {
    private Perf400s6j() {}

    // ------------------------------------------------------------------ fit / wrap 缓存

    private static final int CACHE_MAX = 512;
    private static final LinkedHashMap<String, String> FIT = new LinkedHashMap<String, String>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > CACHE_MAX;
        }
    };
    private static final LinkedHashMap<String, List<String>> WRAP =
            new LinkedHashMap<String, List<String>>(128, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
                    return size() > CACHE_MAX;
                }
            };
    private static int envTextHeight = Integer.MIN_VALUE;
    private static float envDensity;
    private static int envWidth;
    private static int envHeight;

    /** 字体或屏幕尺寸（文字高度、密度、画面宽高）变了就清空两张缓存；调用方已持有 FIT 的锁。 */
    private static void checkEnv() {
        if (envTextHeight != CFG.TEXT_HEIGHT || envDensity != CFG.DENSITY || envWidth != CFG.GAME_WIDTH
                || envHeight != CFG.GAME_HEIGHT) {
            envTextHeight = CFG.TEXT_HEIGHT;
            envDensity = CFG.DENSITY;
            envWidth = CFG.GAME_WIDTH;
            envHeight = CFG.GAME_HEIGHT;
            FIT.clear();
            WRAP.clear();
        }
    }

    static void clearText() {
        synchronized (FIT) {
            FIT.clear();
            WRAP.clear();
            envTextHeight = Integer.MIN_VALUE;
        }
    }

    /** 等同 DipView400.fitRaw（原 fit 算法），结果按 (宽度, 文本) 缓存。 */
    static String fit(String s, int width) {
        if (s == null) return "";
        synchronized (FIT) {
            checkEnv();
            String key = width + ":" + s;
            String hit = FIT.get(key);
            if (hit != null) return hit;
            String out = DipView400.fitRaw(s, width);
            FIT.put(key, out);
            return out;
        }
    }

    /** 等同 DipView400.wrapRaw（原 wrap 算法），结果按 (行数, 宽度, 文本) 缓存；返回副本，调用方可随意修改。 */
    static List<String> wrap(String s, int width, int lines) {
        if (s == null || s.isEmpty() || width <= 0) return new ArrayList<String>();
        synchronized (FIT) {
            checkEnv();
            String key = lines + ":" + width + ":" + s;
            List<String> hit = WRAP.get(key);
            if (hit == null) {
                hit = DipView400.wrapRaw(s, width, lines);
                WRAP.put(key, hit);
            }
            return new ArrayList<String>(hit);
        }
    }

    // ------------------------------------------------------------------ 外交面板

    private static final long TEXT_TTL_MS = 1000L;
    /** rebuildCountries / rebuildRows（含 refreshAll）每次加一，使下面两个字符串缓存作废。 */
    static int dipSeq;
    private static Object statsGame;
    private static int statsTurn;
    private static int statsMe;
    private static int statsSeq;
    private static long statsAt;
    private static String statsText;
    private static Object infoGame;
    private static int infoTurn;
    private static int infoMe;
    private static int infoTarget;
    private static int infoSeq;
    private static long infoAt;
    private static String infoText;
    private static DipView400.Cols dipCols;
    private static DipLayout400.Layout dipColsLayout;
    private static List<DipData400.Item> dipColsRows;

    private static long nowMs() {
        return System.nanoTime() / 1000000L;
    }

    /**
     * 标题栏右侧的“政治点 · 外交点 …”，等同 DipData400.points(me)。points 每次两遍全世界师团扫描（Vol340.limit/abroad），
     * 原先每帧调两次；键 = (CFG.game 引用, 回合, me, 刷新计数)，另有 1000ms 时间兜底（面板外的变化也能跟上）。
     */
    static String stats() {
        long t = nowMs();
        int me = DipDesk400.me;
        if (statsText == null || statsGame != CFG.game || statsTurn != Game_Calendar.TURN_ID || statsMe != me
                || statsSeq != dipSeq || t - statsAt >= TEXT_TTL_MS || t < statsAt) {
            statsText = DipData400.points(me);
            statsGame = CFG.game;
            statsTurn = Game_Calendar.TURN_ID;
            statsMe = me;
            statsSeq = dipSeq;
            statsAt = t;
        }
        return statsText;
    }

    /** 右栏顶部的国家信息，等同 DipData400.info(me, target)；键再加上 target。 */
    static String info() {
        long t = nowMs();
        int me = DipDesk400.me;
        int target = DipDesk400.target;
        if (infoText == null || infoGame != CFG.game || infoTurn != Game_Calendar.TURN_ID || infoMe != me
                || infoTarget != target || infoSeq != dipSeq || t - infoAt >= TEXT_TTL_MS || t < infoAt) {
            infoText = DipData400.info(me, target);
            infoGame = CFG.game;
            infoTurn = Game_Calendar.TURN_ID;
            infoMe = me;
            infoTarget = target;
            infoSeq = dipSeq;
            infoAt = t;
        }
        return infoText;
    }

    /** 行动表三列宽度：布局对象和行表都没换时复用（布局随字体、屏幕、滚动变化会换对象）。 */
    static DipView400.Cols dipColumns(DipLayout400.Layout l, List<DipData400.Item> rows) {
        if (dipCols == null || dipColsLayout != l || dipColsRows != rows) {
            dipCols = DipView400.columns(l, rows);
            dipColsLayout = l;
            dipColsRows = rows;
        }
        return dipCols;
    }

    // ------------------------------------------------------------------ 法律面板

    /** 随 LawDesk400.layout() 缓存的每行详情折行与“效果是否放在效果列内”。 */
    static List<LawView400.Detail> lawDetails = new ArrayList<LawView400.Detail>();
    static boolean[] lawInlines = new boolean[0];

    // ------------------------------------------------------------------ 军队面板

    /** 绘制路径比对缓存键的最小间隔，以及上次比对（或重建）的时刻。 */
    static final long ARMY_FRESH_MS = 250L;
    static long armyFreshAt;

    // ------------------------------------------------------------------ 剧本编辑器归属页按钮条

    /** AssignBar400.computeLayout 的上次输入（画面宽高、四边安全区、按钮高度、内边距、文字高度、小地图高度）、密度与结果。 */
    static int[] barKey;
    static float barDensity;
    static boolean barOk;

    // ------------------------------------------------------------------ 看板

    /** 看板重取数据的最小间隔。 */
    static final long BOARD_REFRESH_MS = 3000L;
}
