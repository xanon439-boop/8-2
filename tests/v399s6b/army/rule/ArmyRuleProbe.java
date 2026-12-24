package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import sun.misc.Unsafe;

/**
 * v400 军队调拨面板的规则层回归（JVM 离线，Army378Ops / ArmySlots / Unassigned391 / ArmyGroups / Create379a / Generals / PoliticalPower 都是候选 DEX 里的真实类）：
 *  1. 未编师池：Army400.pool 与 Unassigned391.roster 一致，海省、荒原、志愿军、men=0、已失效集团军的师按旧规则处理；
 *  2. 调入矩阵：来源（未编 / 单一集团军 / 混合）× 目标（集团军 / 同源 / 移出）× 数量 × 计划状态（无 / 执行中 / 登陆锁定 / 已结束登陆），
 *     doAssign 与旧 Army378Ops.commit（私有，反射调用，Selection 取 onCard 路径）在两份相同世界上的写入逐项一致，提示文字一致；移出另按规则书写的预期核对；
 *  3. 编制：limit-1 / limit / limit+1 / 2*limit 的状态文字与 ArmyLimit389.status 一致，doAssign 本身不截断（截断在面板），超编后师数如实增加；
 *  4. 解散（正常 / 登陆锁定）、新建（编号递增、不碰 ArmyDesk.picks）；
 *  5. 将领任命：重复任职、首次聘用扣点、再次任命不扣、点数不足、卸任；
 *  6. 守恒：随机调拨序列里 池 + 各集团军 的师数恒等于总数；Army382Undo 的撤销令牌始终为空；
 *  7. 没有新增存档字段：Army400 只有静态字段，面板类不可序列化。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class ArmyRuleProbe {
    private static final String PACKAGE = ArmyRuleProbe.class.getPackageName() + ".";
    private static final int ME = 1;
    private static final int TURN = 100;
    private static int checks;

    private static final class DataFiles implements Files {
        final Map<String, String> internal = new HashMap<>();

        DataFiles(Path assets) throws Exception {
            for (String name : List.of("generals.json", "parties.json", "political_rules.json")) {
                java.nio.file.Path p = assets.resolve("frontline").resolve(name);
                if (java.nio.file.Files.exists(p)) internal.put("frontline/" + name, java.nio.file.Files.readString(p));
            }
        }

        @Override
        public FileHandle getFileHandle(String path, FileType type) {
            Map<String, String> contents = type == FileType.Internal ? internal : Map.of();
            return new FileHandle(path, type) {
                @Override public boolean exists() { return contents.containsKey(path); }
                @Override public long lastModified() { return 0; }
                @Override public long length() { return contents.getOrDefault(path, "").length(); }

                @Override
                public String readString(String charset) {
                    if (!exists()) throw new IllegalArgumentException(path);
                    return contents.get(path);
                }
            };
        }

        @Override public FileHandle classpath(String path) { return getFileHandle(path, FileType.Classpath); }
        @Override public FileHandle internal(String path) { return getFileHandle(path, FileType.Internal); }
        @Override public FileHandle external(String path) { return getFileHandle(path, FileType.External); }
        @Override public FileHandle absolute(String path) { return getFileHandle(path, FileType.Absolute); }
        @Override public FileHandle local(String path) { return getFileHandle(path, FileType.Local); }
        @Override public String getExternalStoragePath() { return ""; }
        @Override public boolean isExternalStorageAvailable() { return true; }
        @Override public String getLocalStoragePath() { return ""; }
        @Override public boolean isLocalStorageAvailable() { return true; }
    }

    // ------------------------------------------------------------------ 反射与断言

    private static Class<?> type(String name) {
        try {
            return Class.forName(PACKAGE + name);
        } catch (ClassNotFoundException error) {
            throw new AssertionError(name, error);
        }
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name, Class<?>... types) throws Exception {
        Method method = owner.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    private static Object call(Method m, Object receiver, Object... args) throws Exception {
        try {
            return m.invoke(receiver, args);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw error;
        }
    }

    private static <T> T allocate(Class<T> owner) throws Exception {
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        return owner.cast(unsafe.allocateInstance(owner));
    }

    private static Object construct(Class<?> owner) throws Exception {
        Constructor<?> c = owner.getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void eq(Object expected, Object actual, String message) {
        checks++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + "：期望 " + expected + "，实际 " + actual);
        }
    }

    // ------------------------------------------------------------------ 世界

    private static final int SEA = 8;
    private static final int WASTE = 9;
    private static DivisionModel.State st;
    private static long nextDiv;

    private static Civilization civilization(int id) throws Exception {
        Civilization civ = allocate(Civilization.class);
        Save_Civ_GameData data = new Save_Civ_GameData();
        data.sCivTag = id == ME ? "ger" : "army_" + id;
        field(Civilization.class, "civGameData").set(civ, data);
        field(Civilization.class, "iCivID").setInt(civ, id);
        field(Civilization.class, "lProvinces").set(civ, new ArrayList<Integer>());
        return civ;
    }

    private static Province province(boolean sea, int waste) throws Exception {
        Province p = allocate(Province.class);
        field(Province.class, "seaProvince").setBoolean(p, sea);
        Save_Provinces_GameData d = new Save_Provinces_GameData();
        d.wastelandLevel = waste;
        field(Province.class, "saveProvinceData").set(p, d);
        return p;
    }

    /** 全新世界：3 个国家、10 个省（8 是海、9 是荒原），本国 ME 的部队数据为空。 */
    private static void world() throws Exception {
        List<Civilization> civs = new ArrayList<>();
        for (int id = 0; id <= 3; id++) civs.add(civilization(id));
        Game game = allocate(Game.class);
        field(Game.class, "lCivs").set(game, civs);
        field(Game.class, "iCivsSize").setInt(game, civs.size());
        List<Province> provinces = new ArrayList<>();
        for (int i = 0; i < 10; i++) provinces.add(province(i == SEA, i == WASTE ? 1 : -1));
        field(Game.class, "lProvinces").set(game, provinces);
        field(Game.class, "iProvincesSize").setInt(game, provinces.size());
        Player player = allocate(Player.class);
        Save_Player_GameData saved = new Save_Player_GameData();
        saved.iCivID = ME;
        field(Player.class, "savePlayer").set(player, saved);
        field(Game.class, "lPlayers").set(game, new ArrayList<>(List.of(player)));
        CFG.game = game;
        CFG.map = allocate(AoCMap.class);
        field(AoCMap.class, "sMAP_TAGS").set(CFG.map, List.of("Earth"));
        CFG.PLAYER_TURNID = 0;
        CFG.SPECTATOR_MODE = false;
        FrontRoster.player = ME;
        Game_Action action = allocate(Game_Action.class);
        Class<?> states = type("Game_Action$TurnStates");
        field(Game_Action.class, "activeTurnAction").set(action, field(states, "INPUT_ORDERS").get(null));
        CFG.gameAction = action;
        Game_Calendar.TURN_ID = TURN;
        field(DivisionRuntime.class, "game").set(null, game);
        st = (DivisionModel.State) construct(DivisionModel.State.class);
        civs.get(ME).civGameData.divisionState = st;
        FieldTouch.notes.clear();
        Army400.done = "";
        nextDiv = 100;
        Generals.HIRED.clear();
        PoliticalPower.set(ME, 100000);
        ArmySlots.sync(st);
    }

    private static long newArmy() {
        return Create379a.empty(st);
    }

    private static DivisionModel.Division division(int province, int men) throws Exception {
        DivisionModel.Division d = (DivisionModel.Division) construct(DivisionModel.Division.class);
        d.id = nextDiv++;
        d.name = "师" + d.id;
        d.men = men;
        d.province = province;
        d.template = null;
        st.divisions.add(d);
        return d;
    }

    private static Long put(long army, DivisionModel.Division d) {
        Long id = Long.valueOf(d.id);
        if (army != 0) st.armyMembers.put(id, Long.valueOf(army));
        return id;
    }

    private static BattlePlans.Plan plan(long army, boolean enabled, Collection<Long> units) throws Exception {
        BattlePlans.Plan p = (BattlePlans.Plan) construct(BattlePlans.Plan.class);
        p.armySlot = army;
        p.enabled = enabled;
        p.units = new CopyOnWriteArrayList(units);
        p.status = "执行中";
        st.battlePlans.add(p);
        return p;
    }

    private static String sig() {
        StringBuilder sb = new StringBuilder();
        sb.append("members=").append(new TreeMap<Object, Object>(st.armyMembers));
        sb.append(";slots=").append(new TreeMap<Object, Object>(st.armySlots));
        for (Object o : st.battlePlans) {
            BattlePlans.Plan p = (BattlePlans.Plan) o;
            sb.append(";plan[").append(p.armySlot).append(',').append(p.units).append(',').append(p.enabled).append(',')
                    .append(p.status).append(',').append(p.launched).append(',').append(p.prepared).append(']');
        }
        sb.append(";orders=").append(st.orders.size());
        return sb.toString();
    }

    // ------------------------------------------------------------------ 1. 未编师池

    private static void pool() throws Exception {
        world();
        long a = newArmy();
        DivisionModel.Division d1 = division(1, 10000);
        DivisionModel.Division d2 = division(2, 10000);
        DivisionModel.Division d3 = division(3, 10000);
        DivisionModel.Division sea = division(SEA, 10000);
        DivisionModel.Division waste = division(WASTE, 10000);
        DivisionModel.Division dead = division(4, 0);
        DivisionModel.Division stale = division(5, 10000);
        put(a, d3);
        st.armyMembers.put(Long.valueOf(stale.id), Long.valueOf(9999));
        Set<Long> roster = Unassigned391.roster(ME);
        eq(new ArrayList<>(roster), Army400.pool(ME), "面板池与 Unassigned391.roster 一致（含顺序）");
        check(roster.contains(Long.valueOf(d1.id)) && roster.contains(Long.valueOf(d2.id)), "普通未编师在池里");
        check(!roster.contains(Long.valueOf(d3.id)), "已编入集团军的师不在池里");
        check(!roster.contains(Long.valueOf(sea.id)) && !roster.contains(Long.valueOf(waste.id)), "海省与荒原的师不在池里");
        check(!roster.contains(Long.valueOf(dead.id)), "men=0 的师不在池里");
        eq(Army400.pool(ME).size(), roster.size(), "池大小一致");
        eq(a, Army400.armyOf(st, Long.valueOf(d3.id)), "armyOf 读成员表");
        eq(0L, Army400.armyOf(st, Long.valueOf(d1.id)), "未编师的 armyOf 为 0");
        eq(null, Army400.state(0), "state 对无效国家返回 null");
        eq(st, Army400.state(ME), "state 返回现有数据");
        check(Army400.live(ME), "live：本国、运行中");
        FrontRoster.player = 2;
        check(!Army400.live(ME), "国家不一致时 live 为 false");
        check(Army400.writeBlock(ME) != null, "国家不一致时拒绝写入");
        FrontRoster.player = ME;
        eq(null, Army400.writeBlock(ME), "下令阶段可写");
        CFG.SPECTATOR_MODE = true;
        check(Army400.writeBlock(ME) != null, "观战拒绝写入");
        CFG.SPECTATOR_MODE = false;
    }

    // ------------------------------------------------------------------ 2. 调入矩阵

    private static Object legacySelection(Collection<Long> ids, long source, long target, Object panel) throws Exception {
        Constructor<?> c = type("Army378Ops$Selection").getDeclaredConstructor(int.class, DivisionModel.State.class);
        c.setAccessible(true);
        Object sel = c.newInstance(ME, st);
        field(sel.getClass(), "slot").setLong(sel, target);
        field(sel.getClass(), "panel").set(sel, panel);
        List units = (List) field(sel.getClass(), "units").get(sel);
        Constructor<?> u = type("Army378Ops$Unit").getDeclaredConstructor(DivisionModel.State.class, DivisionModel.Division.class);
        u.setAccessible(true);
        for (Long id : ids) units.add(u.newInstance(st, DivisionModel.find(st, id.longValue())));
        return sel;
    }

    /** 旧 commit（私有）：Selection 走 onCard 路径，ArmyDesk 的静态现场按它要求的摆好。 */
    private static int legacyCommit(Collection<Long> ids, long target) throws Exception {
        Object panel = allocate(DivisionUi.Panel.class);
        field(ArmyDesk.class, "panel").set(null, panel);
        field(ArmyDesk.class, "slot").setLong(null, target);
        field(ArmyDesk.class, "s").set(null, st);
        field(ArmyDesk.class, "c").setInt(null, ME);
        try {
            Object sel = legacySelection(ids, 0, target, panel);
            return (Integer) call(method(Army378Ops.class, "commit", sel.getClass(), long.class), null, sel, target);
        } finally {
            field(ArmyDesk.class, "panel").set(null, null);
            field(ArmyDesk.class, "s").set(null, null);
        }
    }

    private static final String[] PLAN_STATES = {"无计划", "目标执行中", "目标之外执行中", "登陆锁定", "已结束登陆"};

    /** 摆好一份固定世界：A、B 两个集团军，divs[0..1] 在 A，divs[2] 在 B，divs[3..4] 未编。返回 divs 的 id。 */
    private static Long[] layout(int planState, long[] arms) throws Exception {
        world();
        long a = newArmy();
        long b = newArmy();
        arms[0] = a;
        arms[1] = b;
        Long[] ids = new Long[5];
        long[] home = {a, a, b, 0, 0};
        for (int i = 0; i < 5; i++) ids[i] = put(home[i], division(1 + i % 3, 10000));
        switch (planState) {
            case 1: plan(b, true, List.of(ids[2])); break;
            case 2: plan(a, true, List.of(ids[0], ids[1])); break;
            case 3: {
                BattlePlans.Plan p = plan(a, false, List.of(ids[0]));
                p.marine = true;
                p.launched = true;
                p.status = "登陆中";
                break;
            }
            case 4: {
                BattlePlans.Plan p = plan(a, false, List.of(ids[1]));
                p.marine = true;
                p.launched = true;
                p.status = "全部师团已登陆";
                break;
            }
            default: break;
        }
        return ids;
    }

    private static void matrix() throws Exception {
        int cases = 0;
        int moved = 0;
        // 选取：每个下标子集 × 目标（A=0, B=1, 移出=2）
        for (int planState = 0; planState < PLAN_STATES.length; planState++) {
            for (int mask = 1; mask < 32; mask++) {
                for (int target = 0; target < 3; target++) {
                    long[] arms = new long[2];
                    Long[] ids = layout(planState, arms);
                    List<Long> pick = new ArrayList<>();
                    for (int i = 0; i < 5; i++) if ((mask >> i & 1) != 0) pick.add(ids[i]);
                    long to = target == 2 ? 0L : arms[target];
                    String tag = "计划=" + PLAN_STATES[planState] + " 选=" + pick.size() + "/掩码" + mask + " 目标=" + target;
                    String before = sig();
                    Map<Object, Object> members = new TreeMap<Object, Object>(st.armyMembers);
                    Set<Long> locks = new LinkedHashSet<Long>(Army378Ops.transferLocks(st));
                    int[] n = new int[1];
                    FieldTouch.notes.clear();
                    String result = Army400.doAssign(ME, st, to, pick, n);
                    String after = sig();
                    List<String> notes = new ArrayList<>(FieldTouch.notes);
                    if (result == null) {
                        check(n[0] > 0, tag + " 成功时 moved>0");
                        check(!Army400.done.isEmpty(), tag + " 成功时有提示");
                        check(Army400.done.startsWith(to == 0 ? "已移出 " + n[0] + " 个师" : "已编入 " + Army400.name(st, to) + " " + n[0] + " 个师"),
                                tag + " 提示文字：" + Army400.done);
                        eq(null, Army382Undo.token(), tag + " 面板写入不留撤销令牌");
                    } else {
                        eq(before, after, tag + " 失败时不改状态");
                    }
                    if (target == 2) {
                        // 移出：旧菜单没有“移出到未编池”的 onCard 路径，按规则书写的预期核对
                        if (result == null) {
                            int gone = 0;
                            for (Long id : pick) {
                                Object src = members.get(id);
                                boolean movable = src != null && !locks.contains(id);
                                if (movable) {
                                    eq(0L, Army400.armyOf(st, id), tag + " 被移出的师回到未编");
                                    gone++;
                                } else {
                                    eq(src == null ? 0L : ((Long) src).longValue(), Army400.armyOf(st, id), tag + " 其余师不变");
                                }
                            }
                            eq(gone, n[0], tag + " 移出数量");
                            moved++;
                        } else {
                            check(n[0] == 0, tag + " 失败时 moved 为 0");
                        }
                    } else {
                        // 旧 commit（Selection 走 onCard 路径）在第二份相同世界上执行，写入与提示逐项一致
                        long[] arms2 = new long[2];
                        Long[] ids2 = layout(planState, arms2);
                        List<Long> pick2 = new ArrayList<>();
                        for (int i = 0; i < 5; i++) if ((mask >> i & 1) != 0) pick2.add(ids2[i]);
                        eq(arms[0], arms2[0], tag + " 两份世界编号一致");
                        eq(before, sig(), tag + " 两份世界初始一致");
                        FieldTouch.notes.clear();
                        int legacy = legacyCommit(pick2, to);
                        eq(after, sig(), tag + " 面板与旧 commit 写入一致");
                        if (result == null) {
                            eq(legacy, n[0], tag + " 调动数一致");
                            eq(notes, new ArrayList<>(FieldTouch.notes), tag + " 提示与旧 commit 一致");
                            moved++;
                        } else {
                            eq(0, legacy, tag + " 旧 commit 同样拒绝");
                        }
                    }
                    cases++;
                }
            }
        }
        check(cases == 5 * 31 * 3, "矩阵用例数");
        check(moved > 100, "有足够多的成功用例：" + moved);
        System.out.println("调入矩阵 " + cases + " 例，其中成功 " + moved + " 例");
    }

    private static void assignEdges() throws Exception {
        long[] arms = new long[2];
        Long[] ids = layout(0, arms);
        String before = sig();
        eq("没有可调动的师", Army400.doAssign(ME, st, arms[0], List.of(ids[0]), new int[1]), "同源调入被过滤");
        eq("没有可调动的师", Army400.doAssign(ME, st, arms[0], List.of(), new int[1]), "空集合");
        eq("没有可调动的师", Army400.doAssign(ME, st, arms[0], List.of(Long.valueOf(424242L)), new int[1]), "不存在的师");
        eq("部队或集团军已变化，请重新选择", Army400.doAssign(ME, st, 777L, List.of(ids[3]), new int[1]), "目标集团军不存在");
        eq("部队或集团军已变化，请重新选择", Army400.doAssign(ME, null, arms[0], List.of(ids[3]), new int[1]), "状态为空");
        eq(before, sig(), "拒绝不改状态");
        DivisionModel.Division dead = division(1, 0);
        eq("没有可调动的师", Army400.doAssign(ME, st, arms[0], List.of(Long.valueOf(dead.id)), new int[1]), "men=0 的师不能调");
        // 来源集团军已失效（旧 commit 同样拒绝）
        DivisionModel.Division orphan = division(2, 10000);
        st.armyMembers.put(Long.valueOf(orphan.id), Long.valueOf(31337L));
        eq("没有可调动的师", Army400.doAssign(ME, st, arms[0], List.of(Long.valueOf(orphan.id)), new int[1]), "来源集团军失效的师不能调");
        // 提示文字与 Army382.transferNote 一致，且含编制状态
        int[] n = new int[1];
        FieldTouch.notes.clear();
        eq(null, Army400.doAssign(ME, st, arms[1], List.of(ids[3], ids[4]), n), "两师调入 B");
        eq(2, n[0], "moved");
        eq("已编入 " + Army400.name(st, arms[1]) + " 2 个师" + ArmyLimit389.status(Army400.count(st, arms[1])), Army400.done, "提示文字");
        eq(Army400.assignText(st, arms[1], 2, 0), Army400.done, "assignText 与 done 一致");
        check(Army400.assignText(st, arms[1], 2, 3).contains("，3 个师正在执行计划"), "被锁定的师数写进提示");
        eq(3, Army400.count(st, arms[1]), "B 现有 3 个师");
        eq(null, Army382Undo.token(), "无撤销令牌");
    }

    // ------------------------------------------------------------------ 3. 编制

    private static void limits() throws Exception {
        int limit = Army400.limit();
        check(limit >= 1, "limit 至少为 1");
        eq(Math.max(1, CatalogFilesAuthority.armyLimit()), limit, "limit 读 CatalogFilesAuthority.armyLimit");
        for (int count : new int[] {0, 1, limit - 1, limit, limit + 1, limit + 5, 2 * limit}) {
            String raw = ArmyLimit389.status(count);
            String expected = raw.startsWith(" · ") ? raw.substring(3) : raw;
            eq(expected, Army400.status(count), "状态文字 " + count);
            if (count <= limit) eq("", Army400.status(count), "编制内无状态文字 " + count);
            else check(!Army400.status(count).isEmpty(), "超编有状态文字 " + count);
        }
        // 超编之后：doAssign 本身不截断，师数如实增加
        for (int fill : new int[] {limit - 1, limit, limit + 1, 2 * limit}) {
            world();
            long a = newArmy();
            List<Long> all = new ArrayList<>();
            for (int i = 0; i < fill + 1; i++) all.add(put(i < fill ? a : 0, division(1 + i % 4, 10000)));
            Long extra = all.get(fill);
            eq(fill, Army400.count(st, a), "起始师数 " + fill);
            eq(null, Army400.doAssign(ME, st, a, List.of(extra), new int[1]), "调入第 " + (fill + 1) + " 个师");
            eq(fill + 1, Army400.count(st, a), "doAssign 不截断：" + fill + " -> " + (fill + 1));
            eq(ArmyLimit389.status(fill + 1), ArmyLimit389.status(Army400.count(st, a)), "状态读新师数");
            String preview = Army400.overPreview(Army400.count(st, a), 1);
            check(preview != null, "overPreview 非空");
            String raw = ArmyLimit389.preview(Army400.count(st, a), 1, 1, "");
            String tail = " · 编入 1 师";
            eq(raw.endsWith(tail) ? raw.substring(0, raw.length() - tail.length()) : raw, preview, "overPreview 是 ArmyLimit389.preview 去掉重复的“编入 N 师”");
            check(!preview.contains("编入"), "overPreview 不含重复的“编入 N 师”：" + preview);
        }
    }

    // ------------------------------------------------------------------ 4. 解散、新建

    private static void disbandCreate() throws Exception {
        world();
        long a = newArmy();
        long b = newArmy();
        check(a != 0 && b != 0 && b > a, "新建编号递增：" + a + " -> " + b);
        long c = newArmy();
        check(c > b, "新建编号继续递增：" + c);
        Set<Long> picks = (Set<Long>) field(ArmyDesk.class, "picks").get(null);
        picks.clear();
        picks.addAll(Arrays.asList(1L, 2L));
        long d = Army400.doCreate(ME, st);
        check(d > c, "doCreate 编号递增：" + d);
        eq(new LinkedHashSet<Long>(Arrays.asList(1L, 2L)), new LinkedHashSet<Long>((Set<Long>) field(ArmyDesk.class, "picks").get(null)), "新建不碰 ArmyDesk.picks");
        check(Army400.done.startsWith("已新建 "), "新建提示：" + Army400.done);
        check(Army400.done.contains("可在右栏调入师团") && !Army400.done.contains("框选"), "新建提示不再提框选：" + Army400.done);
        eq(Army400.done, FieldTouch.notes.get(FieldTouch.notes.size() - 1), "面板的新建提示覆盖旧提示（最后一条 note）");
        picks.clear();
        eq(0L, Army400.doCreate(ME, null), "状态为空时新建失败");
        FrontRoster.player = 2;
        eq(0L, Army400.doCreate(ME, st), "国家不一致时新建失败");
        FrontRoster.player = ME;
        // 解散
        Long x = put(a, division(1, 10000));
        Long y = put(a, division(2, 10000));
        Long z = put(b, division(3, 10000));
        check(Army400.canDisband(st, a), "普通集团军可解散");
        check(!Army400.canDisband(st, 31337L), "不存在的集团军不可解散");
        eq("集团军已变化，请重新选择", Army400.doDisband(ME, st, 31337L), "解散不存在的集团军");
        String name = Army400.name(st, a);
        eq(null, Army400.doDisband(ME, st, a), "解散 A");
        check(!st.armySlots.containsKey(Long.valueOf(a)), "A 已不存在");
        check(Army400.pool(ME).contains(x) && Army400.pool(ME).contains(y), "所属师回到未编池");
        eq(b, Army400.armyOf(st, z), "别的集团军不受影响");
        eq("已解散" + name + "，师团可重新编组", Army400.done, "解散提示");
        // 登陆锁定
        BattlePlans.Plan p = plan(b, false, List.of(z));
        p.marine = true;
        p.launched = true;
        p.status = "登陆中";
        check(ArmyGroups.locked(st, b), "构造的登陆计划使集团军锁定");
        check(!Army400.canDisband(st, b), "锁定的集团军不可解散");
        String before = sig();
        eq("这个集团军有正在执行的登陆任务", Army400.doDisband(ME, st, b), "锁定的集团军解散被拒");
        eq(before, sig(), "拒绝不改状态");
        eq(null, Army382Undo.token(), "无撤销令牌");
    }

    // ------------------------------------------------------------------ 5. 将领

    private static void generals() throws Exception {
        world();
        long a = newArmy();
        long b = newArmy();
        // 将领名册：直接把 assets 里的 generals.json 交给真实的 CatalogFilesAuthority.loadGenerals，并把“已加载 + 当前剧本范围”标好，避免 ensureLoaded 再去找剧本文件
        Generals.CATALOG.clear();
        Generals.BY_ID.clear();
        CatalogFilesAuthority.loadGenerals(Gdx.files.internal("frontline/generals.json").readString("UTF-8"));
        Generals.loaded = true;
        field(type("ScenarioCatalogs399s"), "generalScope").set(null, ScenarioRules399s.scope());
        Generals.resetSession();
        List<Generals.General> list = Army400.candidates(ME);
        check(list.size() >= 2, "有可任命的将领：" + list.size());
        Generals.General g1 = list.get(0);
        Generals.General g2 = list.get(1);
        int price = Army400.appointPrice(ME, g1);
        eq(Math.max(0, g1.costPP) * 10, price, "首次聘用的价格是 costPP 的十倍（十分位）");
        int start = PoliticalPower.get(ME);
        eq("集团军已变化，请重新选择", Army400.doAppoint(ME, st, 4242L, g1.id), "集团军不存在");
        eq("任命失败，请重新打开将领名单", Army400.doAppoint(ME, st, a, "no_such_general"), "将领不存在");
        // 复核名单：存在但已不在本国可任命名单（Generals.availableFor）里的将领被拒绝，不扣点、不写入
        Generals.General unlisted = null;
        for (Generals.General x : Generals.CATALOG) {
            boolean listed = false;
            for (Generals.General c : list) if (c.id.equals(x.id)) listed = true;
            if (!listed && Generals.get(x.id) != null) {
                unlisted = x;
                break;
            }
        }
        check(unlisted != null, "目录里有不在可任命名单中的将领");
        eq("该将领已不在可任命名单中，请重新打开将领名单", Army400.doAppoint(ME, st, a, unlisted.id), "不在名单中的将领被拒绝");
        eq("", Army400.generalId(st, a), "被拒绝不写入");
        eq(start, PoliticalPower.get(ME), "被拒绝不扣点");
        eq(start, PoliticalPower.get(ME), "失败不扣点");
        eq(null, Army400.doAppoint(ME, st, a, g1.id), "首次任命成功");
        eq(g1.id, Army400.generalId(st, a), "任命写入 armySlots");
        eq(start - price, PoliticalPower.get(ME), "首次聘用扣点 = 价格");
        check(Army400.generalName(st, a).length() > 0, "将领名");
        check(Army400.done.contains("已就任"), "任命提示：" + Army400.done);
        eq(0, Army400.appointPrice(ME, g1), "已聘用后价格为 0");
        String duplicate = Army400.doAppoint(ME, st, b, g1.id);
        check(duplicate != null && duplicate.startsWith("该将领已在"), "重复任职被拒：" + duplicate);
        eq(start - price, PoliticalPower.get(ME), "重复任职不扣点");
        // 卸任后再次任命不再扣点
        eq(null, Army400.doAppoint(ME, st, a, ""), "卸任");
        eq("", Army400.generalId(st, a), "卸任写入 \"\"");
        eq(start - price, PoliticalPower.get(ME), "卸任不退点");
        eq(null, Army400.doAppoint(ME, st, b, g1.id), "再次任命别处成功");
        eq(start - price, PoliticalPower.get(ME), "已聘用的将领再次任命不扣点");
        // 点数不足
        int price2 = Army400.appointPrice(ME, g2);
        if (price2 > 0) {
            PoliticalPower.set(ME, price2 - 1);
            String poor = Army400.doAppoint(ME, st, a, g2.id);
            eq("任命需要 " + Army400.pp(price2) + "，当前有 " + Army400.pp(price2 - 1), poor, "点数不足");
            eq("", Army400.generalId(st, a), "点数不足不改任命");
            eq(price2 - 1, PoliticalPower.get(ME), "点数不足不扣点");
            PoliticalPower.set(ME, price2);
            eq(null, Army400.doAppoint(ME, st, a, g2.id), "点数刚好够");
            eq(0, PoliticalPower.get(ME), "刚好扣光");
        }
        eq(null, Army382Undo.token(), "无撤销令牌");
    }

    // ------------------------------------------------------------------ 6. 守恒

    private static int total() {
        int n = Army400.pool(ME).size();
        for (Long slot : Army400.armies(st)) n += Army400.count(st, slot.longValue());
        return n;
    }

    private static void conservation() throws Exception {
        world();
        long[] slots = {newArmy(), newArmy(), newArmy()};
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(put(i % 4 == 3 ? 0 : slots[i % 3], division(1 + i % 7, 10000)));
        int all = total();
        eq(40, all, "总数 = 40");
        java.util.Random random = new java.util.Random(400);
        int ok = 0;
        for (int step = 0; step < 400; step++) {
            int kind = random.nextInt(10);
            if (kind < 7) {
                List<Long> pick = new ArrayList<>();
                for (int i = 0, k = 1 + random.nextInt(6); i < k; i++) pick.add(ids.get(random.nextInt(ids.size())));
                long to = random.nextInt(4) == 0 ? 0L : slots[random.nextInt(3)];
                if (Army400.doAssign(ME, st, to, pick, new int[1]) == null) ok++;
            } else if (kind == 7) {
                long to = Army400.doCreate(ME, st);
                if (to != 0L) {
                    long[] n = Arrays.copyOf(slots, slots.length + 1);
                    n[slots.length] = to;
                    slots = n;
                }
            } else if (kind == 8 && slots.length > 3) {
                long gone = slots[slots.length - 1];
                eq(null, Army400.doDisband(ME, st, gone), "守恒：解散空集团军");
                slots = Arrays.copyOf(slots, slots.length - 1);
            }
            eq(all, total(), "第 " + step + " 步后 池 + 各集团军 师数守恒");
            eq(null, Army382Undo.token(), "第 " + step + " 步后无撤销令牌");
            for (Long slot : Army400.armies(st)) check(st.armySlots.containsKey(slot), "集团军存在");
        }
        check(ok > 100, "随机序列有足够多的成功调拨：" + ok);
    }

    // ------------------------------------------------------------------ 7. 存档字段

    private static void fields() throws Exception {
        for (String name : List.of("Army400", "ArmyDesk400", "ArmyView400", "ArmyLayout400", "ArmyData400")) {
            Class<?> c = type(name);
            for (Field f : c.getDeclaredFields()) {
                check(java.lang.reflect.Modifier.isStatic(f.getModifiers()), name + "." + f.getName() + " 不应是实例字段");
            }
            check(!java.io.Serializable.class.isAssignableFrom(c), name + " 不应可序列化");
        }
        for (String name : List.of("Army400", "ArmyData400", "ArmyLayout400", "ArmyView400", "ArmyDesk400")) {
            for (Class<?> inner : type(name).getDeclaredClasses()) {
                check(!java.io.Serializable.class.isAssignableFrom(inner), inner.getName() + " 不应可序列化");
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Gdx.files = new DataFiles(Path.of(args[0]));
        pool();
        matrix();
        assignEdges();
        limits();
        disbandCreate();
        generals();
        conservation();
        fields();
        System.out.println("PASS ArmyRuleProbe " + checks + " 项断言");
    }
}
