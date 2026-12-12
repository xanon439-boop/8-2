package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;

/**
 * v400 法律与政党面板的规则层回归（JVM 离线，Law341 / TradeLaw399s / PartyDecisions / PartyPolitics / PoliticalPower 等都是候选 DEX 里的真实类）：
 *  1. 贸易法：4 部法 × 政治点（够 / 不够）× 动员 0–3 × 战争 / 和平 × 起始法，Law400.doTrade 与旧菜单回调 Law341$1.choose 的写入逐项一致，
 *     tradeReason 与 TradeLaw399s.reason 一致且与规则书写的预期一致；
 *  2. 占领法：Law400.doOcc 与旧菜单回调 Law341$2.choose 对 occLaw341 / occLawPrev341 / occLawTurn341 / Occ340.version 的写入一致；
 *  3. 政党：partyActions 与旧 PartyDecisions.choose 的行表一致，partyPrice / partyReason 与 price / unavailable 逐项相等，
 *     doParty 与旧确认回调 lambda$6 在克隆状态上对 shares / banned / nextDecision / nextBan / supportBeforeBan253 / 政治点 / 历史的写入一致；
 *     旧确认回调 lambda$6 已改道到 doParty，所以与它互比只能证明“改道没改行为”；独立断言另外按规则书写的预期核对：
 *     政治点减少量等于价格、宣传/削弱之后 nextDecision == TURN + 冷却、封禁之后 nextBan 同理、shares[idx] == targetShare(原值, supportChange)、
 *     封禁集合只增减本党、历史条数每个支持率变化的党加 1；边界：冷却 TURN-3..TURN+2、同一预览重复执行、宣传后立即削弱（共用冷却）、
 *     封禁后立即封禁另一党、canBan 与“民选政体须保留两个合法政党”、doParty 参数越界、Law341.occ 越界值与没有国家数据；
 *  3b. 展示层 LawData400：tradeEffect 与 TradeLaw399s.rows 一致，占领法效果在进度 0 / 0.5 / 1 的值，cost / status / cool 各栏内容与 MAJORITY_WAR 代价；
 *  4. 没有新增存档字段：IndustryRules$Country、PartyPolitics$State、Save_Civ_GameData 的实例字段集合与基线一致。
 */
public final class LawRuleProbe {
    private static final String PACKAGE = LawRuleProbe.class.getPackageName() + ".";
    private static final Class<?> STATE = type("PartyPolitics$State");
    private static final Class<?> ACTION = type("PartyDecisions$Action");
    private static final Class<?> PREVIEW = type("PartyDecisions$Preview");
    private static final int ME = 1;
    private static final int TURN = 100;
    private static final String[] NAMES = {"labor_front", "civic_alliance", "national_bloc", "reform_coalition"};
    private static int checks;

    private static final class DataFiles implements Files {
        final Map<String, String> internal = new HashMap<>();

        DataFiles(Path assets) throws Exception {
            for (String name : List.of("parties.json", "political_rules.json")) {
                internal.put("frontline/" + name,
                        java.nio.file.Files.readString(assets.resolve("frontline").resolve(name)));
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

    private static Civilization civilization(int id, String tag) throws Exception {
        Civilization civ = allocate(Civilization.class);
        Save_Civ_GameData data = new Save_Civ_GameData();
        data.sCivTag = tag;
        field(Civilization.class, "civGameData").set(civ, data);
        field(Civilization.class, "iCivID").setInt(civ, id);
        field(Civilization.class, "lProvinces").set(civ, new ArrayList<Integer>());
        return civ;
    }

    private static void world() throws Exception {
        List<Civilization> civs = new ArrayList<>();
        for (int id = 0; id <= 3; id++) civs.add(civilization(id, "law_" + id));
        Game game = allocate(Game.class);
        field(Game.class, "lCivs").set(game, civs);
        field(Game.class, "iCivsSize").setInt(game, civs.size());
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
        Game_Action action = allocate(Game_Action.class);
        Class<?> states = type("Game_Action$TurnStates");
        field(Game_Action.class, "activeTurnAction").set(action, field(states, "INPUT_ORDERS").get(null));
        CFG.gameAction = action;
        CFG.menuManager = new MenuManager();
        Game_Calendar.TURN_ID = TURN;
        OrderMenu.reset();
        FieldTouch.notes.clear();
        Law400.done = null;
    }

    private static Civilization me() {
        return CFG.game.getCiv(ME);
    }

    private static Object country() {
        return Equipment.ensure(ME);
    }

    private static int geti(Object owner, String name) throws Exception {
        return field(owner.getClass(), name).getInt(owner);
    }

    private static void seti(Object owner, String name, int value) throws Exception {
        field(owner.getClass(), name).setInt(owner, value);
    }

    private static void setWar(boolean war) throws Exception {
        field(Civilization.class, "isAtWar").setBoolean(me(), war);
    }

    private static void setMobilization(int level) {
        me().civGameData.iEconomyLaw = level;
    }

    // ------------------------------------------------------------------ 1. 贸易法

    private static String tradeState() throws Exception {
        Object c = country();
        return geti(c, "tradeLaw341") + "/" + geti(c, "tradeLawTurn341") + "/pp=" + PoliticalPower.get(ME);
    }

    private static void legacyTrade(int law) throws Exception {
        Constructor<?> c = type("Law341$1").getDeclaredConstructor(int.class, Runnable.class);
        c.setAccessible(true);
        Object pick = c.newInstance(ME, null);
        call(method(pick.getClass(), "choose", int.class), pick, law + 2);
    }

    private static String expectedTradeReason(int law, int start, int pp, int mobilization, boolean war) {
        if (law == start) return null;
        if (law == 3 && !war) return "需要处于战争";
        if (law == 3 && mobilization < 2) return "需要战时动员或总动员";
        if (law == 2 && mobilization < 1) return "需要部分动员、战时动员或总动员";
        if (pp < 1500) return "政治点数不足，需要 150 PP";
        return null;
    }

    private static void tradeWorld(int start, int pp, int mobilization, boolean war) throws Exception {
        world();
        seti(country(), "tradeLaw341", start);
        PoliticalPower.set(ME, pp);
        setMobilization(mobilization);
        setWar(war);
    }

    private static void trade() throws Exception {
        int cases = 0;
        int wins = 0;
        for (int start = 0; start < 4; start++) {
            for (int pp : new int[] {0, 1499, 1500, 4000}) {
                for (int mobilization = 0; mobilization <= 3; mobilization++) {
                    for (boolean war : new boolean[] {false, true}) {
                        for (int law = 0; law < 4; law++) {
                            String tag = "贸易法 起始" + start + " 新法" + law + " 点数" + pp + " 动员" + mobilization
                                    + (war ? " 战争" : " 和平");
                            tradeWorld(start, pp, mobilization, war);
                            String reason = Law400.tradeReason(ME, law);
                            eq(TradeLaw399s.reason(ME, law), reason, tag + " tradeReason 与 TradeLaw399s.reason 一致");
                            String expected = expectedTradeReason(law, start, pp, mobilization, war);
                            eq(expected, reason, tag + " 原因与规则一致");
                            String before = tradeState();
                            String result = Law400.doTrade(ME, law);
                            String after = tradeState();
                            tradeWorld(start, pp, mobilization, war);
                            if (law != start && expected == null) {
                                legacyTrade(law);
                                eq(tradeState(), after, tag + " 面板与旧菜单回调写入一致");
                                eq(null, result, tag + " 应成功");
                                eq(law + "/" + TURN + "/pp=" + (pp - 1500), after, tag + " 换法写入、扣 150 PP、记录回合");
                                wins++;
                            } else {
                                eq(before, after, tag + " 失败时不改状态");
                                eq(law == start ? "已是当前贸易法" : expected, result, tag + " 失败原因");
                                Law341.setTrade(ME, law);
                                eq(before, tradeState(), tag + " 旧入口失败时同样不改状态");
                            }
                            cases++;
                        }
                    }
                }
            }
        }
        for (int bad : new int[] {-1, 4, 99}) {
            tradeWorld(0, 4000, 3, true);
            String before = tradeState();
            eq("无效的贸易法", Law400.doTrade(ME, bad), "无效贸易法 " + bad);
            eq("无效的贸易法", Law400.tradeReason(ME, bad), "无效贸易法原因 " + bad);
            eq(before, tradeState(), "无效贸易法不改状态");
        }
        eq("无效的贸易法", Law400.doTrade(0, 0), "无效国家 0");
        tradeWorld(0, 4000, 3, true);
        List<String> rows = Law400.tradeRows(ME);
        check(rows.size() == 2 && rows.get(0).startsWith("当前：") && rows.get(0).contains("更换 150 PP"), "tradeRows 只取头两行：" + rows);
        check(wins > 40, "贸易法成功组合不应太少：" + wins);
        System.out.println("ok 贸易法 " + cases + " 种组合（成功 " + wins + "）：面板与旧菜单回调一致，原因与规则一致，无效参数拒绝");
    }

    // ------------------------------------------------------------------ 2. 占领法

    private static String occState() throws Exception {
        Object c = country();
        return geti(c, "occLaw341") + "/" + geti(c, "occLawPrev341") + "/" + geti(c, "occLawTurn341") + "/v" + Occ340.version;
    }

    private static void legacyOcc(int law) throws Exception {
        Constructor<?> c = type("Law341$2").getDeclaredConstructor(int.class, Runnable.class);
        c.setAccessible(true);
        Object pick = c.newInstance(ME, null);
        call(method(pick.getClass(), "choose", int.class), pick, law + 1);
    }

    private static void occWorld(int start, int prev, int turn) throws Exception {
        world();
        Object c = country();
        seti(c, "occLaw341", start);
        seti(c, "occLawPrev341", prev);
        seti(c, "occLawTurn341", turn);
        Occ340.version = 7;
    }

    private static void occ() throws Exception {
        int cases = 0;
        for (int start = 0; start < 3; start++) {
            for (int prev = 0; prev < 3; prev++) {
                for (int turn : new int[] {0, TURN - 3, TURN - 5, TURN - 20}) {
                    for (int law = 0; law < 3; law++) {
                        String tag = "占领法 起始" + start + " 前一部" + prev + " 换法回合" + turn + " 新法" + law;
                        occWorld(start, prev, turn);
                        String before = occState();
                        String result = Law400.doOcc(ME, law);
                        String after = occState();
                        occWorld(start, prev, turn);
                        legacyOcc(law);
                        eq(occState(), after, tag + " 面板与旧菜单回调写入一致");
                        if (law == start) {
                            eq("已是当前占领法", result, tag + " 相同法");
                            eq(before, after, tag + " 相同法不改状态");
                        } else {
                            eq(null, result, tag + " 应成功");
                            check(Law341.occ(ME) == law, tag + " 当前法已换");
                            check(Law341.progress(ME) == 0.0, tag + " 过渡从 0 开始");
                            check(after.endsWith("/v8"), tag + " Occ340.version 加一：" + after);
                            eq(String.valueOf(TURN), after.split("/")[2], tag + " 记录回合");
                        }
                        cases++;
                    }
                }
            }
        }
        for (int bad : new int[] {-1, 3, 99}) {
            occWorld(1, 2, TURN - 2);
            String before = occState();
            eq("无效的占领法", Law400.doOcc(ME, bad), "无效占领法 " + bad);
            eq(before, occState(), "无效占领法不改状态");
        }
        eq("无效的占领法", Law400.doOcc(0, 1), "无效国家 0");
        System.out.println("ok 占领法 " + cases + " 种组合：面板与旧菜单回调写入一致，相同法与无效参数拒绝");
    }

    // ------------------------------------------------------------------ 3. 政党

    private static final String[] ACTIONS = {"CAMPAIGN", "OPPOSE", "BAN", "REPEAL", "REFERENDUM", "WAR", "MAJORITY_WAR"};
    private static final Method ACTIONS_OF = lawMethod("partyActions", STATE, int.class);
    private static final Method PRICE = lawMethod("partyPrice", int.class, STATE, int.class, ACTION);
    private static final Method REASON = lawMethod("partyReason", int.class, STATE, int.class, int.class, ACTION);
    private static final Method PREVIEW_OF = lawMethod("partyPreview", int.class, STATE, int.class, int.class, ACTION);
    private static final Method DO_PARTY = lawMethod("doParty", Game.class, int.class, int.class, STATE, STATE,
            String.class, int.class, ACTION, int.class, int.class);
    private static final Method IS_ROUTE = lawMethod("isRoute", ACTION);
    private static final Method WAIT = lawMethod("partyWait", STATE, int.class, ACTION);

    private static Method lawMethod(String name, Class<?>... types) {
        try {
            return method(Law400.class, name, types);
        } catch (Exception error) {
            throw new AssertionError(name, error);
        }
    }

    private static Object action(String name) throws Exception {
        return field(ACTION, name).get(null);
    }

    private static Object state(int[] shares, String incumbent, int... banned) throws Exception {
        Constructor<?> c = STATE.getDeclaredConstructor(String[].class, int[].class);
        c.setAccessible(true);
        Object st = c.newInstance(NAMES.clone(), shares.clone());
        field(STATE, "incumbent").set(st, incumbent);
        for (int i : banned) call(method(PartyPolitics.class, "ban", STATE, int.class), null, st, i);
        return st;
    }

    private static Object clone(Object st) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(out)) {
            stream.writeObject(st);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            return in.readObject();
        }
    }

    private static void install(Object st) throws Exception {
        field(Save_Civ_GameData.class, "partyPolitics184").set(me().civGameData, st);
    }

    private static Method decision(String name, Class<?>... types) throws Exception {
        return method(PartyDecisions.class, name, types);
    }

    private static int[] ints(Object st) throws Exception {
        return ((int[]) field(STATE, "shares").get(st)).clone();
    }

    private static String banned(Object st) throws Exception {
        java.util.Set<?> set = (java.util.Set<?>) field(STATE, "banned").get(st);
        return set == null ? "[]" : new java.util.TreeSet<>(set).toString();
    }

    private static String partyState(Object st) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append(Arrays.toString(ints(st))).append(" banned=").append(banned(st))
                .append(" nextDecision=").append(geti(st, "nextDecision")).append(" nextBan=").append(geti(st, "nextBan"))
                .append(" before253=").append(String.valueOf(field(STATE, "supportBeforeBan253").get(st)))
                .append(" pp=").append(PoliticalPower.get(ME));
        Method detail = method(PartyHistory.class, "detail", STATE, int.class, int.class);
        for (int i = 0; i < NAMES.length; i++) sb.append(" h").append(i).append('=').append(call(detail, null, st, i, TURN));
        return sb.toString();
    }

    /** 同一份起始数据，建出新世界：本国装入状态副本。 */
    private static Object partyWorld(Object template, int pp) throws Exception {
        world();
        Object st = clone(template);
        install(st);
        PoliticalPower.set(ME, pp);
        return st;
    }

    private static List<Object[]> scenarios() throws Exception {
        List<Object[]> out = new ArrayList<>();
        out.add(new Object[] {"四党均分", state(new int[] {400, 300, 200, 100}, NAMES[0])});
        out.add(new Object[] {"执政党在后", state(new int[] {100, 200, 300, 400}, NAMES[3])});
        out.add(new Object[] {"封禁一党", state(new int[] {500, 300, 200, 0}, NAMES[0], 3)});
        out.add(new Object[] {"只剩一个合法党", state(new int[] {1000, 0, 0, 0}, NAMES[0], 1, 2, 3)});
        out.add(new Object[] {"支持率到边界", state(new int[] {1000, 0, 0, 0}, NAMES[0], 3)});
        Object cool = state(new int[] {400, 300, 200, 100}, NAMES[0]);
        seti(cool, "nextDecision", TURN + 4);
        seti(cool, "nextBan", TURN + 9);
        out.add(new Object[] {"冷却中", cool});
        return out;
    }

    private static String rowFor(Object st, int idx, Object action, int pp) throws Exception {
        String label = (String) field(ACTION, "label").get(action);
        int price = (Integer) call(PRICE, null, ME, st, idx, action);
        String reason = (String) call(REASON, null, ME, st, idx, TURN, action);
        String cost = action == action("MAJORITY_WAR") ? "支持率超过 50%" : PoliticalPower.fmt(price) + " PP";
        return label + " · " + cost + " ›" + (reason == null ? "" : "\n暂不可执行 · " + reason);
    }

    private static void tables() throws Exception {
        int rows = 0;
        Method choose = decision("choose", Game.class, int.class, int.class, STATE, int.class);
        for (Object[] scenario : scenarios()) {
            for (int pp : new int[] {100000, 0}) {
                for (int idx = 0; idx < NAMES.length; idx++) {
                    String tag = scenario[0] + " 点数" + pp + " 第" + idx + "党";
                    Object st = partyWorld(scenario[1], pp);
                    List<?> mine = (List<?>) call(ACTIONS_OF, null, st, idx);
                    OrderMenu.reset();
                    call(choose, null, CFG.game, ME, TURN, st, idx);
                    check(OrderMenu.rows != null, tag + " 旧菜单应弹出行表");
                    List<String> legacy = OrderMenu.rows;
                    if (mine.isEmpty()) {
                        eq(List.of("目前只有一个合法政党 · 返回"), legacy, tag + " 无动作时旧菜单只有返回行");
                        continue;
                    }
                    eq(mine.size(), legacy.size(), tag + " 动作数量与旧菜单一致");
                    for (int k = 0; k < mine.size(); k++) {
                        eq(rowFor(st, idx, mine.get(k), pp), legacy.get(k), tag + " 第" + k + "行（" + mine.get(k) + "）与旧菜单一致");
                        rows++;
                    }
                    // 规则书写的预期：被封禁只有解除封禁；合法党多于一个时有宣传与削弱；非执政党再有封禁与三种路线。
                    List<String> expected = new ArrayList<>();
                    boolean banned = (Boolean) call(method(PartyPolitics.class, "banned", STATE, int.class), null, st, idx);
                    int legal = (Integer) call(method(PartyPolitics.class, "legalCount", STATE), null, st);
                    int incumbent = (Integer) call(method(PartyPolitics.class, "incumbent", STATE), null, st);
                    if (banned) expected.add("REPEAL");
                    else {
                        if (legal > 1) expected.addAll(List.of("CAMPAIGN", "OPPOSE"));
                        if (idx != incumbent) expected.addAll(List.of("BAN", "REFERENDUM", "WAR", "MAJORITY_WAR"));
                    }
                    List<String> names = new ArrayList<>();
                    for (Object a : mine) names.add(a.toString());
                    eq(expected, names, tag + " 动作表与规则书写的预期一致");
                    for (Object a : mine) {
                        boolean route = a == action("REFERENDUM") || a == action("WAR") || a == action("MAJORITY_WAR");
                        eq(route, call(IS_ROUTE, null, a), tag + " " + a + " 是否路线类");
                    }
                }
            }
        }
        System.out.println("ok 政党动作表：" + rows + " 行与旧 choose 菜单逐行一致（含价格、原因、点数不足）");
    }

    private static void prices() throws Exception {
        Method price = decision("price", int.class, STATE, int.class, ACTION);
        Method unavailable = decision("unavailable", int.class, STATE, int.class, int.class, ACTION);
        int n = 0;
        for (Object[] scenario : scenarios()) {
            for (int pp : new int[] {100000, 700, 0}) {
                Object st = partyWorld(scenario[1], pp);
                for (int idx = 0; idx < NAMES.length; idx++) {
                    for (String name : ACTIONS) {
                        Object a = action(name);
                        String tag = scenario[0] + " 点数" + pp + " 第" + idx + "党 " + name;
                        eq(call(price, null, ME, st, idx, a), call(PRICE, null, ME, st, idx, a), tag + " 价格");
                        eq(call(unavailable, null, ME, st, idx, TURN, a), call(REASON, null, ME, st, idx, TURN, a), tag + " 原因");
                        n++;
                    }
                }
            }
        }
        // 已知结果：官方价 75 PP / 50 PP / 200 PP / 60 PP；封禁党不能宣传；冷却只读。
        Object st = partyWorld(scenarios().get(0)[1], 100000);
        eq(750, call(PRICE, null, ME, st, 1, action("CAMPAIGN")), "宣传官方价 75 PP");
        eq(500, call(PRICE, null, ME, st, 1, action("OPPOSE")), "削弱官方价 50 PP");
        eq(2000, call(PRICE, null, ME, st, 1, action("BAN")), "封禁官方价 200 PP");
        st = partyWorld(scenarios().get(2)[1], 100000);
        eq(600, call(PRICE, null, ME, st, 3, action("REPEAL")), "解除封禁官方价 60 PP");
        eq("须先解除封禁", call(REASON, null, ME, st, 3, TURN, action("CAMPAIGN")), "封禁党不能宣传");
        st = partyWorld(scenarios().get(5)[1], 100000);
        eq("宣传冷却还剩 4 回合", call(REASON, null, ME, st, 1, TURN, action("CAMPAIGN")), "宣传冷却原因");
        eq("封禁冷却还剩 9 回合", call(REASON, null, ME, st, 1, TURN, action("BAN")), "封禁冷却原因");
        eq(4, call(WAIT, null, st, TURN, action("CAMPAIGN")), "宣传冷却剩余");
        eq(4, call(WAIT, null, st, TURN, action("OPPOSE")), "削弱与宣传共用冷却");
        eq(9, call(WAIT, null, st, TURN, action("BAN")), "封禁冷却剩余");
        eq(0, call(WAIT, null, st, TURN, action("REPEAL")), "解除封禁无冷却");
        st = partyWorld(scenarios().get(0)[1], 100);
        check(((String) call(REASON, null, ME, st, 1, TURN, action("CAMPAIGN"))).startsWith("需要 "), "点数不足的原因");
        System.out.println("ok 政党价格与原因：" + n + " 项与 PartyDecisions.price / unavailable 相等，已知官方价与冷却原因成立");
    }

    private static Object preview(Object st, int idx, Object action) throws Exception {
        return call(PREVIEW_OF, null, ME, st, idx, TURN, action);
    }

    private static Constructor<?> previewConstructor() throws Exception {
        Constructor<?> c = PREVIEW.getDeclaredConstructor(int.class, STATE, int.class, int.class, ACTION);
        c.setAccessible(true);
        return c;
    }

    /** 面板路径：与旧确认菜单同样先快照、取预览，再调 doParty。 */
    private static String viaPanel(Object st, int idx, Object action, String name) throws Exception {
        Object snap = call(decision("snapshot", STATE), null, st);
        Object p = preview(st, idx, action);
        int price = geti(p, "price");
        int points = geti(p, "points");
        return (String) call(DO_PARTY, null, CFG.game, ME, TURN, st, snap, name, idx, action, price, points);
    }

    /** 旧路径：真实 lambda$6（旧确认菜单的执行回调），尾部会重开决议菜单，OrderMenu 替身吃掉。 */
    private static void viaLegacy(Object st, int idx, Object action, String name) throws Exception {
        Object snap = call(decision("snapshot", STATE), null, st);
        Object p = previewConstructor().newInstance(ME, st, idx, TURN, action);
        Method confirm = decision("lambda$6", PREVIEW, Game.class, int.class, int.class, STATE, String.class, int.class,
                STATE, ACTION, int.class);
        java.io.PrintStream err = System.err;
        System.setErr(new java.io.PrintStream(new ByteArrayOutputStream()));
        try {
            OrderMenu.reset();
            call(confirm, null, p, CFG.game, ME, TURN, st, name, idx, snap, action, 0);
        } finally {
            System.setErr(err);
        }
    }

    private static void execute() throws Exception {
        int cases = 0;
        Map<String, Integer> wins = new HashMap<>();
        String[] plain = {"CAMPAIGN", "OPPOSE", "BAN", "REPEAL"};
        for (Object[] scenario : scenarios()) {
            for (int pp : new int[] {100000, 0}) {
                for (int idx = 0; idx < NAMES.length; idx++) {
                    for (String name : plain) {
                        Object a = action(name);
                        String tag = scenario[0] + " 点数" + pp + " 第" + idx + "党 " + name;
                        Object st = partyWorld(scenario[1], pp);
                        String before = partyState(st);
                        Snapshot pre = Snapshot.of(st);
                        int price = (Integer) call(PRICE, null, ME, st, idx, a);
                        String result = viaPanel(st, idx, a, NAMES[idx]);
                        String after = partyState(st);
                        String done = Law400.done;
                        Object legacyState = partyWorld(scenario[1], pp);
                        viaLegacy(legacyState, idx, a, NAMES[idx]);
                        eq(partyState(legacyState), after, tag + " 面板与旧确认回调写入一致");
                        if (result == null) {
                            independent(tag, pre, st, idx, a, price);
                            check(!before.equals(after), tag + " 成功应改变状态");
                            wins.merge(name, 1, Integer::sum);
                            check(OrderMenu.shown == 1, tag + " 旧回调结束后重开决议菜单：面板放不下时回落旧菜单（本测试宿主没有屏幕）");
                            check(FieldTouch.notes.contains(done), tag + " 旧回调的完成提示与面板一致：" + done + " / " + FieldTouch.notes);
                            check(done.contains("完成 · −") && done.contains(" PP · 支持率 "), tag + " 完成提示格式：" + done);
                        } else {
                            eq(before, after, tag + " 失败不改状态");
                        }
                        // 只有旧菜单里本来就能点到的组合才有意义：不可执行时两边都不改状态即可。
                        cases++;
                    }
                }
            }
        }
        for (String name : plain) check(wins.getOrDefault(name, 0) > 0, name + " 至少有一种成功的组合，测试不是空转");
        // 路线类不在面板里执行。
        for (String name : new String[] {"REFERENDUM", "WAR", "MAJORITY_WAR"}) {
            Object st = partyWorld(scenarios().get(0)[1], 100000);
            String before = partyState(st);
            eq("该决议需要选择路线", viaPanel(st, 1, action(name), NAMES[1]), name + " 不在面板里执行");
            eq(before, partyState(st), name + " 不改状态");
        }
        // 预览之后状态变化：面板拒绝，旧回调同样拒绝，且都不扣点。
        Object[] changes = new Object[4];
        for (int variant = 0; variant < 4; variant++) {
            Object st = partyWorld(scenarios().get(0)[1], 100000);
            Object a = action("CAMPAIGN");
            Object snap = call(decision("snapshot", STATE), null, st);
            Object p = preview(st, 1, a);
            int price = geti(p, "price");
            int points = geti(p, "points");
            String name = NAMES[1];
            String tag = "预览后变化 " + variant;
            if (variant == 0) ((int[]) field(STATE, "shares").get(st))[2] += 1;
            else if (variant == 1) PoliticalPower.set(ME, price - 1);
            else if (variant == 2) Game_Calendar.TURN_ID = TURN + 1;
            else name = NAMES[2];
            String before = partyState(st);
            String result = (String) call(DO_PARTY, null, CFG.game, ME, variant == 2 ? TURN : TURN, st, snap, name, 1, a, price, points);
            check(result != null, tag + " 面板应拒绝");
            eq(before, partyState(st), tag + " 面板拒绝时不改状态、不扣点");
            Game_Calendar.TURN_ID = TURN;
            changes[variant] = result;
        }
        eq("政党支持率、资格或点数已变化 · 请重新查看预览", changes[0], "支持率变了");
        eq("政党支持率、资格或点数已变化 · 请重新查看预览", changes[1], "点数不够了");
        eq("确认已跨回合或国家切换", changes[2], "跨回合");
        eq("政党支持率、资格或点数已变化 · 请重新查看预览", changes[3], "党名变了");
        // 徽标同源
        Object st = partyWorld(scenarios().get(0)[1], 100000);
        eq(PartyDecisions.readyCount(ME), Law400.ready(ME), "可办数量与 HUD 徽标同源");
        check(Law400.ready(ME) > 0, "点数足时有可办决议");
        System.out.println("ok 政党执行 " + cases + " 种组合（成功 " + wins + "）：面板与旧确认回调（lambda$6）写入一致，路线类与预览后变化被拒绝");
    }


    // ------------------------------------------------------------------ 3b. 政党执行的独立断言（不拿面板与旧回调互比）

    /** 执行前的状态摘要。 */
    private static final class Snapshot {
        int[] shares;
        java.util.Set<Object> banned;
        int nextDecision;
        int nextBan;
        int pp;
        Map<String, Integer> causes;

        static Snapshot of(Object st) throws Exception {
            Snapshot s = new Snapshot();
            s.shares = ints(st);
            java.util.Set<?> set = (java.util.Set<?>) field(STATE, "banned").get(st);
            s.banned = new java.util.TreeSet<Object>(set == null ? java.util.Set.of() : set);
            s.nextDecision = geti(st, "nextDecision");
            s.nextBan = geti(st, "nextBan");
            s.pp = PoliticalPower.get(ME);
            s.causes = causes(st);
            return s;
        }
    }

    /** 当前回合历史里每个政党已有的原因条数（PartyHistory.current 的 Round.changes[党].causes）。 */
    private static Map<String, Integer> causes(Object st) throws Exception {
        Map<String, Integer> out = new HashMap<>();
        Object history = field(STATE, "history").get(st);
        if (history == null) return out;
        for (String slot : new String[] {"current", "previous"}) {
            Object round = field(PartyHistory.class, slot).get(history);
            if (round == null) continue;
            Map<?, ?> changes = (Map<?, ?>) field(round.getClass(), "changes").get(round);
            for (Map.Entry<?, ?> e : changes.entrySet()) {
                Map<?, ?> causes = (Map<?, ?>) field(e.getValue().getClass(), "causes").get(e.getValue());
                out.merge(slot + "/" + e.getKey(), causes.size(), Integer::sum);
            }
        }
        return out;
    }

    private static int total(Map<String, Integer> m) {
        int n = 0;
        for (int v : m.values()) n += v;
        return n;
    }

    private static int cooldown(Object action) throws Exception {
        return (Integer) call(decision("cooldown", Civilization.class, ACTION), null, me(), action);
    }

    private static int supportChange(Object action) throws Exception {
        return (Integer) call(method(ACTION, "supportChange", Civilization.class), action, me());
    }

    private static int targetShare(int now, int delta) throws Exception {
        return (Integer) call(decision("targetShare", int.class, int.class), null, now, delta);
    }

    /** 成功执行后的独立核对：点数、冷却回合、支持率、封禁集合、历史条数都按规则书写的预期，不与任何旧路径比。 */
    private static void independent(String tag, Snapshot pre, Object st, int idx, Object a, int price)
            throws Exception {
        Snapshot now = Snapshot.of(st);
        eq(pre.pp - price, now.pp, tag + " 政治点减少量等于价格");
        check(price > 0, tag + " 价格为正");
        boolean timed = a == action("CAMPAIGN") || a == action("OPPOSE");
        if (timed) {
            eq(TURN + cooldown(a), now.nextDecision, tag + " 宣传/削弱之后 nextDecision == TURN + 冷却");
            eq(pre.nextBan, now.nextBan, tag + " 宣传/削弱不动 nextBan");
            eq(targetShare(pre.shares[idx], supportChange(a)), now.shares[idx], tag + " 支持率 == targetShare(原值, supportChange)");
            eq(pre.banned, now.banned, tag + " 宣传/削弱不改封禁集合");
        } else if (a == action("BAN")) {
            eq(TURN + cooldown(a), now.nextBan, tag + " 封禁之后 nextBan == TURN + 冷却");
            eq(pre.nextDecision, now.nextDecision, tag + " 封禁不动 nextDecision");
            java.util.Set<Object> expected = new java.util.TreeSet<Object>(pre.banned);
            expected.add(NAMES[idx]);
            eq(expected, now.banned, tag + " 封禁集合只多出本党");
        } else {
            eq(pre.nextDecision, now.nextDecision, tag + " 解除封禁不动 nextDecision");
            eq(pre.nextBan, now.nextBan, tag + " 解除封禁不动 nextBan");
            java.util.Set<Object> expected = new java.util.TreeSet<Object>(pre.banned);
            expected.remove(NAMES[idx]);
            eq(expected, now.banned, tag + " 封禁集合只少本党");
        }
        // 历史：每个支持率变了的政党，该决议的原因恰好多一条；没变的党不多。
        int changed = 0;
        for (int i = 0; i < now.shares.length; i++) if (now.shares[i] != pre.shares[i]) changed++;
        eq(changed, total(now.causes) - total(pre.causes), tag + " 历史条数：每个支持率变化的政党加 1，共 " + changed);
        if (now.shares[idx] != pre.shares[idx]) {
            String key = "current/" + NAMES[idx];
            eq(pre.causes.getOrDefault(key, 0) + 1, now.causes.getOrDefault(key, 0), tag + " 本党历史加 1");
        }
    }

    private static void edges() throws Exception {
        Object base = scenarios().get(0)[1];
        // nextDecision 边界：小于 TURN、等于 TURN 可以；等于 TURN+1 被挡（还剩 1 回合）。
        for (int delta : new int[] {-3, -1, 0, 1, 2}) {
            Object st = partyWorld(base, 100000);
            seti(st, "nextDecision", TURN + delta);
            seti(st, "nextBan", TURN + delta);
            for (String name : new String[] {"CAMPAIGN", "OPPOSE"}) {
                String reason = (String) call(REASON, null, ME, st, 1, TURN, action(name));
                eq(delta <= 0 ? null : "宣传冷却还剩 " + delta + " 回合", reason, name + " nextDecision=TURN+" + delta);
                eq(delta <= 0 ? 0 : delta, call(WAIT, null, st, TURN, action(name)), name + " 剩余回合 TURN+" + delta);
            }
            String reason = (String) call(REASON, null, ME, st, 1, TURN, action("BAN"));
            eq(delta <= 0 ? null : "封禁冷却还剩 " + delta + " 回合", reason, "BAN nextBan=TURN+" + delta);
            if (delta <= 0) check(viaPanel(st, 1, action("CAMPAIGN"), NAMES[1]) == null, "冷却已过可执行 TURN+" + delta);
            else {
                String refuse = viaPanel(st, 1, action("CAMPAIGN"), NAMES[1]);
                check(refuse != null, "冷却中 doParty 拒绝 TURN+" + delta);
            }
        }
        // 成功后用同一份预览再执行一次：拒绝，不再扣点，不再改状态。
        for (String name : new String[] {"CAMPAIGN", "BAN"}) {
            Object st = partyWorld(base, 100000);
            Object a = action(name);
            Object snap = call(decision("snapshot", STATE), null, st);
            Object p = preview(st, 1, a);
            int price = geti(p, "price");
            int points = geti(p, "points");
            eq(null, call(DO_PARTY, null, CFG.game, ME, TURN, st, snap, NAMES[1], 1, a, price, points), name + " 第一次成功");
            String after = partyState(st);
            String again = (String) call(DO_PARTY, null, CFG.game, ME, TURN, st, snap, NAMES[1], 1, a, price, points);
            eq("政党支持率、资格或点数已变化 · 请重新查看预览", again, name + " 同一份预览再执行被拒绝");
            eq(after, partyState(st), name + " 再次执行不改状态、不扣点");
        }
        // 宣传之后立即削弱：共用冷却拒绝；宣传两次同理。
        Object st = partyWorld(base, 100000);
        eq(null, viaPanel(st, 1, action("CAMPAIGN"), NAMES[1]), "先宣传成功");
        int cool = cooldown(action("CAMPAIGN"));
        eq(TURN + cool, geti(st, "nextDecision"), "宣传冷却起点");
        String after = partyState(st);
        eq("宣传冷却还剩 " + cool + " 回合", call(REASON, null, ME, st, 2, TURN, action("OPPOSE")), "宣传后削弱被共用冷却挡住");
        check(viaPanel(st, 2, action("OPPOSE"), NAMES[2]) != null, "doParty 拒绝宣传后立即削弱");
        eq(after, partyState(st), "被拒绝不改状态");
        check(viaPanel(st, 2, action("CAMPAIGN"), NAMES[2]) != null, "宣传后立即再宣传也被拒绝");
        // 封禁之后立即封禁另一党：冷却拒绝。
        st = partyWorld(base, 100000);
        eq(null, viaPanel(st, 3, action("BAN"), NAMES[3]), "先封禁成功");
        int banCool = cooldown(action("BAN"));
        eq(TURN + banCool, geti(st, "nextBan"), "封禁冷却起点");
        after = partyState(st);
        eq("封禁冷却还剩 " + banCool + " 回合", call(REASON, null, ME, st, 2, TURN, action("BAN")), "封禁后立即封禁另一党被冷却挡住");
        check(viaPanel(st, 2, action("BAN"), NAMES[2]) != null, "doParty 拒绝连续封禁");
        eq(after, partyState(st), "连续封禁被拒绝不改状态");
        // canBan 条件。
        Method canBan = method(PartyPolitics.class, "canBan", STATE, int.class);
        st = partyWorld(base, 100000);
        eq(false, call(canBan, null, st, 0), "执政党不能封禁");
        eq("只能封禁尚未封禁的在野党", call(REASON, null, ME, st, 0, TURN, action("BAN")), "执政党封禁的原因");
        eq(true, call(canBan, null, st, 1), "在野党可以封禁");
        st = partyWorld(scenarios().get(2)[1], 100000);
        eq(false, call(canBan, null, st, 3), "已封禁的党不能再封禁");
        eq("只能封禁尚未封禁的在野党", call(REASON, null, ME, st, 3, TURN, action("BAN")), "已封禁党的封禁原因");
        st = partyWorld(scenarios().get(3)[1], 100000);
        eq(false, call(canBan, null, st, 1), "只剩一个合法党时在野（已封禁）党不能封禁");
        // 民选政体必须保留两个合法党：只剩两个合法党时，在野党的封禁被挡。
        st = partyWorld(state(new int[] {500, 300, 0, 0}, NAMES[0], 2, 3), 100000);
        boolean elected = (Boolean) call(method(PartyElections.class, "allowed", Civilization.class), null, me());
        eq(true, call(canBan, null, st, 1), "两个合法党时 canBan 本身为真");
        eq(elected ? "民选政体须保留两个合法政党" : null, call(REASON, null, ME, st, 1, TURN, action("BAN")), "民选政体须保留两个合法政党");
        if (elected) {
            check(viaPanel(st, 1, action("BAN"), NAMES[1]) != null, "doParty 拒绝把合法党压到一个");
            eq(2, call(method(PartyPolitics.class, "legalCount", STATE), null, st), "合法党数量不变");
        }
        // doParty 的参数边界。
        st = partyWorld(base, 100000);
        Object snap = call(decision("snapshot", STATE), null, st);
        for (int bad : new int[] {-1, 4, 99}) {
            eq("政党数据已更新，请重新查看", call(DO_PARTY, null, CFG.game, ME, TURN, st, snap, NAMES[0], bad, action("CAMPAIGN"), 750, 480),
                    "越界党序号 " + bad);
        }
        eq("政党数据已更新，请重新查看", call(DO_PARTY, null, CFG.game, ME, TURN, null, snap, NAMES[0], 0, action("CAMPAIGN"), 750, 480), "状态为空");
        eq("政党数据已更新，请重新查看", call(DO_PARTY, null, CFG.game, ME, TURN, st, null, NAMES[0], 0, action("CAMPAIGN"), 750, 480), "快照为空");
        eq("政党数据已更新，请重新查看", call(DO_PARTY, null, CFG.game, ME, TURN, st, snap, null, 0, action("CAMPAIGN"), 750, 480), "党名为空");
        System.out.println("ok 政党边界：冷却 TURN-3..TURN+2、同一预览重复执行、共用冷却、连续封禁、canBan 与保留两党、参数越界");
    }

    // ------------------------------------------------------------------ 3c. 占领法越界值与展示层

    private static void occRange() throws Exception {
        // Law341.occ / occPrev 对越界值回落到 0；国家数据为空时同样安全。
        for (int bad : new int[] {-5, -1, 3, 99}) {
            occWorld(1, 2, TURN - 20);
            seti(country(), "occLaw341", bad);
            seti(country(), "occLawPrev341", bad);
            eq(0, Law341.occ(ME), "occLaw341=" + bad + " 回落 0");
            eq(0, Law341.occPrev(ME), "occLawPrev341=" + bad + " 回落 0");
            eq(null, Law400.doOcc(ME, 1), "越界存档值下换到合法法 " + bad);
            eq(1, Law341.occ(ME), "越界值之后换法成功");
        }
        occWorld(1, 2, TURN - 20);
        seti(country(), "occLaw341", 99);
        eq("已是当前占领法", Law400.doOcc(ME, 0), "越界值读作 0，换 0 号法是“已是当前”");
        eq(0, Law341.occ(0), "国家编号 0 的占领法为 0");
        eq(0, Law341.occ(-1), "负国家编号的占领法为 0");
        eq(1.0, Law341.progress(0), "国家编号 0 的过渡进度为 1");
        eq(0, Law341.occ(9), "没有国家数据的编号：占领法读作 0");
        eq(0, Law341.occPrev(9), "没有国家数据的编号：前一部法读作 0");
        eq(1.0, Law341.progress(9), "没有国家数据的编号：过渡进度读作 1");
        eq(null, Law400.country(0), "country(0) 为空");
        eq("无效的占领法", Law400.doOcc(-1, 1), "负国家编号被拒绝");
        eq("无效的占领法", Law400.doOcc(ME, 3), "法号越界");
        System.out.println("ok 占领法越界存档值回落为 0，没有国家数据的编号读作默认值，无效国家与法号被拒绝");
    }

    private static LawData400.Item item(List<LawData400.Item> rows, String key) {
        for (LawData400.Item it : rows) if (it.key.equals(key)) return it;
        throw new AssertionError("没有行 " + key);
    }

    private static void display() throws Exception {
        // 贸易：tradeEffect 与 TradeLaw399s.rows 的效果行一致。
        tradeWorld(0, 4000, 3, true);
        List<String> all = TradeLaw399s.rows(ME);
        for (int law = 0; law < 4; law++) {
            String line = all.get(2 + law);
            eq(Law400.tradeEffect(ME, law), line.substring(line.indexOf('\n') + 1), "tradeEffect 与 rows 第 " + law + " 部一致");
        }
        List<LawData400.Item> rows = LawData400.rows(Law400.TRADE, ME, TURN);
        eq("当前", item(rows, "trade0").status, "当前法状态");
        eq("—", item(rows, "trade0").cost, "当前法代价");
        for (int law = 1; law < 4; law++) {
            eq("可颁布", item(rows, "trade" + law).status, "可颁布状态 " + law);
            eq("150.0 PP", item(rows, "trade" + law).cost, "贸易法代价 " + law);
            eq(Law400.tradeEffect(ME, law), item(rows, "trade" + law).effect, "效果栏 " + law);
            eq("无冷却", item(rows, "trade" + law).cool, "冷却栏 " + law);
        }
        tradeWorld(0, 100, 0, false);
        rows = LawData400.rows(Law400.TRADE, ME, TURN);
        eq("不能：政治点数不足，需要 150 PP", item(rows, "trade1").status, "点数不足原因完整");
        eq("不能：需要部分动员、战时动员或总动员", item(rows, "trade2").status, "动员条件完整");
        eq("不能：需要处于战争", item(rows, "trade3").status, "战争条件完整");
        for (int law = 1; law < 4; law++) {
            check(!item(rows, "trade" + law).buttons.get(0).enabled, "不可用按钮 " + law);
            check(item(rows, "trade" + law).status.length() > 8, "状态不再被截成 8 个字：" + item(rows, "trade" + law).status);
        }
        // 占领法：progress 为 0 与 1 时的效果与现行值。
        occWorld(1, 0, TURN);
        eq(0.0, Law341.progress(ME), "进度 0");
        rows = LawData400.rows(Law400.OCC, ME, TURN);
        String eff0 = item(rows, "occ1").effect;
        eq(Law400.occEffect(1) + "；现行（过渡插值）：" + Law400.occText(Law341.O_RESIST[0], Law341.O_COMPLY[0], Law341.O_GARRISON[0],
                Law341.O_OUTPUT[0], Law341.O_MANPOWER[0]), eff0, "进度 0：现行值就是上一部法");
        eq("过渡中 0%", item(rows, "occ1").status, "进度 0 的状态");
        eq("免费", item(rows, "occ1").cost, "占领法免费");
        eq(Law400.occEffect(0), item(rows, "occ0").effect, "非当前行只显示法定效果");
        eq("过渡来源", item(rows, "occ0").status, "过渡来源状态");
        occWorld(1, 0, TURN - 5);
        double mid = Law341.progress(ME);
        eq(0.5, mid, "进度 0.5");
        rows = LawData400.rows(Law400.OCC, ME, TURN);
        eq(Law400.occEffect(1) + "；现行（过渡插值）：" + Law400.occText(
                (Law341.O_RESIST[0] + Law341.O_RESIST[1]) / 2, (Law341.O_COMPLY[0] + Law341.O_COMPLY[1]) / 2,
                (Law341.O_GARRISON[0] + Law341.O_GARRISON[1]) / 2, (Law341.O_OUTPUT[0] + Law341.O_OUTPUT[1]) / 2,
                (Law341.O_MANPOWER[0] + Law341.O_MANPOWER[1]) / 2), item(rows, "occ1").effect, "进度 0.5：现行是两法中点");
        occWorld(1, 0, TURN - 10);
        eq(1.0, Law341.progress(ME), "进度 1");
        rows = LawData400.rows(Law400.OCC, ME, TURN);
        eq(Law400.occEffect(1), item(rows, "occ1").effect, "进度 1：只显示法定效果，没有现行");
        eq("当前", item(rows, "occ1").status, "进度 1 的状态");
        eq("可更换", item(rows, "occ0").status, "进度 1 后其余法可更换");
        eq(Law400.occCurrent(ME), Law400.occEffect(1), "进度 1 时现行值等于法定值");
        // 政党：MAJORITY_WAR 代价栏带点数，数值与 PartyDecisions.price / PartyRoutes.cost 一致；各栏内容。
        Object st = partyWorld(scenarios().get(0)[1], 100000);
        Object maj = action("MAJORITY_WAR");
        int price = (Integer) call(PRICE, null, ME, st, 1, maj);
        Method routeCost = method(PartyRoutes.class, "cost", Civilization.class, type("PartyRoutes$Route"));
        Object route = call(method(ACTION, "route"), maj);
        eq(call(routeCost, null, me(), route), price, "partyPrice 与 PartyRoutes.cost 一致");
        check(price > 0, "多数派内战有价格：" + price);
        rows = LawData400.rows(Law400.PARTY, ME, TURN);
        eq(Law400.pp(price) + " · 需支持率过半", item(rows, "p1a" + ((Enum<?>) maj).ordinal()).cost, "MAJORITY_WAR 代价栏");
        check(item(rows, "p1a" + ((Enum<?>) maj).ordinal()).cost.startsWith(PoliticalPower.fmt(price)), "代价栏以点数开头");
        LawData400.Item camp = item(rows, "p1a" + ((Enum<?>) action("CAMPAIGN")).ordinal());
        eq("可执行", camp.status, "宣传状态");
        eq(Law400.pp(750), camp.cost, "宣传代价");
        eq("共用冷却 " + cooldown(action("CAMPAIGN")) + " 回合", camp.cool, "宣传冷却栏");
        eq("冷却 " + cooldown(action("BAN")) + " 回合", item(rows, "p1a" + ((Enum<?>) action("BAN")).ordinal()).cool, "封禁冷却栏");
        check(camp.effect.startsWith("本党 ") && camp.effect.contains("→"), "宣传效果以本党支持率变化开头：" + camp.effect);
        check(camp.effect.contains("稳定度"), "效果含稳定度变化：" + camp.effect);
        String banEffect = item(rows, "p1a" + ((Enum<?>) action("BAN")).ordinal()).effect;
        check(banEffect.contains("暂停参选") && banEffect.contains("再次封禁需等 " + cooldown(action("BAN")) + " 回合")
                && banEffect.contains("可花 " + PoliticalPower.fmt(1 * (Integer) call(PRICE, null, ME, st, 1, action("REPEAL"))) + " PP"),
                "封禁预览的固定说明：" + banEffect);
        // 党头冷却只在有宣传行时显示。
        seti(st, "nextDecision", TURN + 3);
        rows = LawData400.rows(Law400.PARTY, ME, TURN);
        check(item(rows, "party1").effect.contains("宣传冷却 3 回合"), "有宣传行时党头显示冷却：" + item(rows, "party1").effect);
        System.out.println("ok 展示层：tradeEffect 与 rows 一致，占领法进度 0 / 0.5 / 1 的效果，cost/status/cool 各栏，MAJORITY_WAR 代价");
    }

    // ------------------------------------------------------------------ 4. 存档字段

    private static void fields() throws Exception {
        for (String name : new String[] {"Law400", "LawData400", "LawDesk400", "LawLayout400", "LawView400"}) {
            Class<?> type = type(name);
            for (Field f : type.getDeclaredFields()) {
                check(java.lang.reflect.Modifier.isStatic(f.getModifiers()), name + "." + f.getName() + " 不应是实例字段");
            }
            check(!java.io.Serializable.class.isAssignableFrom(type), name + " 不应可序列化");
        }
        System.out.println("ok 面板类只有静态字段，不可序列化");
    }

    private static void auditRouteCooldown() throws Exception {
        Object st = partyWorld(state(new int[] {230, 660, 70, 40}, NAMES[0]), 100000);
        Object ledger = call(method(PartyGovernment.class, "ledger", STATE), null, st);
        for (int[] extra : new int[][]{{12,23},{1,1},{0,0},{-1,72}}) {
            seti(ledger, "routeUntil", TURN + extra[0]);
            seti(ledger, "civilWarUntil", TURN + extra[1]);
            List<LawData400.Item> rows = LawData400.rows(Law400.PARTY, ME, TURN);
            for (String name : new String[] {"REFERENDUM", "WAR", "MAJORITY_WAR"}) {
                int turns = name.equals("REFERENDUM") ? extra[0] : extra[1];
                LawData400.Item route = item(rows, "p1a" + ((Enum<?>) action(name)).ordinal());
                if (turns > 0) check(route.status.contains("冷却还剩 " + turns + " 回合"), name + " actual status: " + route.status);
                check(route.cool.equals(turns > 0 ? "冷却还剩 " + turns + " 回合" : "无冷却"), name + " actual cool column: " + route.cool);
                System.out.println("PASS " + name + " status=" + route.status + " cool=" + route.cool);
            }
        }
        Object withoutLedger = partyWorld(state(new int[] {230, 660, 70, 40}, NAMES[0]), 100000);
        Field government = field(STATE, "government");
        government.set(withoutLedger, null);
        LawData400.rows(Law400.PARTY, ME, TURN);
        System.out.println("Panel-only government ledger initialized: " + (government.get(withoutLedger) != null));
    }

    public static void main(String[] args) throws Exception {
        Gdx.files = new DataFiles(Path.of(args[0]));
        trade();
        occ();
        tables();
        prices();
        execute();
        edges();
        occRange();
        display();
        fields();
        auditRouteCooldown();
        System.out.println("PASS LawRuleProbe " + checks + " 项断言");
    }
}
