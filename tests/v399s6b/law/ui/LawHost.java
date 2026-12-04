package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 离线宿主：同名替身排在游戏 JAR 之前，只提供法律与政党面板、外交面板与贸易面板互斥检查会读写到的成员。
// Law400、LawDesk400、LawData400、DipDesk400、Dip345 等被测类来自候选 DEX 转出的 JAR，不是替身；
// Law341、TradeLaw399s、PartyDecisions 等规则类在这里是简化替身（规则本身由 LawRuleProbe 用真实类逐项核对）。
final class CFG {
    static Game game = new Game();
    static MenuManager menuManager = new MenuManager();
    static int GAME_WIDTH = 2400;
    static int GAME_HEIGHT = 1080;
    static int TEXT_HEIGHT = 38;
    static int PADDING = 8;
    static float DENSITY = 2.75f;
    static int FOG_OF_WAR;
    static int PLAYER_TURNID;
    static boolean SPECTATOR_MODE;
    static AoCMap map;
    static int activeCiv;
    static int redraws;

    static int frontTextWidth(String text) { return text.length() * TEXT_HEIGHT; }
    static void setRender_3(boolean on) { if (on) redraws++; }
    static int getActiveCivInfo() { return activeCiv; }
    static void setActiveCivInfo(int id) { activeCiv = id; }
}
final class MenuManager {
    void rebuildInGame_Civ_Info_Actions() {}
    void rebuildInGame_Civ_Info_Diplomacy() {}
}
final class MenuSurface {
    static float tradeScale400() { return 1f; }
}
final class AoCGame {
    static int LEFT;
    static int RIGHT;
    static int TOP;
    static int BOTTOM;
}
final class Game_Calendar {
    static int TURN_ID = 100;
    static int currentTurn() { return TURN_ID; }
}
final class FrontRoster {
    static int player = 1;
    static int country() { return player; }
}
final class FrontlineRules {
    static boolean valid(int nation) { return nation > 0 && nation < CFG.game.getCivsSize(); }
}
final class FieldTouch {
    static final List<String> notes = new ArrayList<>();
    static void note(String text) { notes.add(text); }
    static void cancel() {}
    static String last() { return notes.isEmpty() ? null : notes.get(notes.size() - 1); }
}
final class Dept314 {
    static String name(int civ) { return CFG.game.getCiv(civ).getCivName(); }
}
final class Images {
    static int diplo_message = 1;
}
final class Image {
    int getHeight() { return 1; }
    void draw(SpriteBatch b, int x, int y, int w, int h) {}
}
final class Pick368 {
    static void flagFrame372(Image f, SpriteBatch b, int x, int y, int w, int h) {}
}
final class Player {
    int civ;
    Player(int civ) { this.civ = civ; }
    int getCivID() { return civ; }
    boolean getMetCivilization(int id) { return Game.met.contains(id); }
}
final class Province {
    final int owner;
    final int[] near;
    Province(int owner, int... near) { this.owner = owner; this.near = near; }
    int getNeighboringProvincesSize() { return near.length; }
    int getNeighboringProvinces(int k) { return near[k]; }
    boolean getSeaProvince() { return false; }
    int getCivID() { return owner; }
}
final class Game {
    static final Set<Integer> met = new HashSet<>();
    static final Set<Long> WAR = new HashSet<>();
    static final Set<Long> ALLY = new HashSet<>();
    static final Map<Long, Integer> GUARANTEE = new HashMap<>();
    static final Map<Long, Float> REL = new HashMap<>();
    static boolean setGuaranteeFails;
    final Civilization[] nations = new Civilization[8];
    final List<Province> provinces = new ArrayList<>();
    Game() {
        String[] names = {null, "本国", "邻国甲", "战国乙", "盟国丙", "远国丁", "附庸戊", "一个名字特别特别长的远方联合王国"};
        for (int i = 1; i < nations.length; i++) nations[i] = new Civilization(i, names[i]);
        nations[6].puppetOf = 1;
        // 省份：1 号国（省 0）与 2 号、3 号国接壤。
        provinces.add(new Province(1, 1, 2));
        provinces.add(new Province(2, 0));
        provinces.add(new Province(3, 0));
        nations[1].provinceIds = new int[] {0};
        nations[2].provinceIds = new int[] {1};
        nations[3].provinceIds = new int[] {2};
    }
    static long key(int a, int b) { return (long) a * 100 + b; }
    Civilization getCiv(int id) { return nations[id]; }
    int getCivsSize() { return nations.length; }
    Province getProvince(int id) { return provinces.get(id); }
    Player getPlayer(int i) { return new Player(FrontRoster.player); }
    boolean getCivsAtWar(int a, int b) { return WAR.contains(key(a, b)) || WAR.contains(key(b, a)); }
    boolean isAlly(int a, int b) { return ALLY.contains(key(a, b)) || ALLY.contains(key(b, a)); }
    float getCivRelation_OfCivB(int a, int b) { return REL.getOrDefault(key(a, b), 0f); }
    void setCivRelation_OfCivB(int a, int b, float v) { REL.put(key(a, b), v); }
    int getGuarantee(int a, int b) { return GUARANTEE.getOrDefault(key(a, b), 0); }
    boolean setGuarantee(int a, int b, int turns) {
        if (setGuaranteeFails) return false;
        if (turns <= 0) GUARANTEE.remove(key(a, b)); else GUARANTEE.put(key(a, b), turns);
        return true;
    }
}
final class Civilization {
    final int id;
    final String name;
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    boolean war;
    int puppetOf;
    int diplomacy = 20;
    int[] provinceIds = {};
    int provinces = 10;
    PartyPolitics$State party;
    Civilization(int id, String name) { this.id = id; this.name = name; this.puppetOf = id; }
    boolean isAtWar() { return war; }
    String getCivName() { return name; }
    String getCivTag() { return "T" + id; }
    int getNumOfProvinces() { return provinces; }
    int getProvinceID(int i) { return provinceIds[i]; }
    int getPuppetOfCivID() { return puppetOf; }
    int getDiplomacyPoints() { return diplomacy; }
    void setDiplomacyPoints(int v) { diplomacy = v; }
    boolean getFlag_IsNull() { return true; }
    boolean loadFlag() { return false; }
    Image getFlag() { return null; }
}
final class Save_Civ_GameData {
    IndustryRules.Country industry = new IndustryRules.Country();
}
final class Equipment {
    static final String[] NAMES = {"步兵武器", "火炮", "运输车辆", "装甲车辆", "支援器材", "燃油"};
    static final Map<Long, Double> STOCK = new HashMap<>();
    static boolean failStock;
    static double stock(int civ, int k) {
        if (failStock) throw new IllegalStateException("库存读取失败（测试注入）");
        return STOCK.getOrDefault((long) civ * 10 + k, 0.0);
    }
    static double lendLease(int from, int to, int k, double amount) {
        if (!Dip345.lend(from, to) || k < 0 || k >= 6 || amount <= 0) return 0;
        double have = stock(from, k);
        double moved = Math.min(have, amount);
        STOCK.put((long) from * 10 + k, have - moved);
        STOCK.put((long) to * 10 + k, stock(to, k) + moved);
        return moved;
    }
    static IndustryRules.Country ensure(int civ) { return CFG.game.getCiv(civ).civGameData.industry; }
}
final class PoliticalPower {
    static final Map<Integer, Integer> PP = new HashMap<>();
    static int get(int civ) { return PP.getOrDefault(civ, 0); }
    static void set(int civ, int v) { PP.put(civ, v); }
    static boolean canAfford(int civ, int cost) { return get(civ) >= cost; }
    static boolean spend(int civ, int cost) {
        if (!canAfford(civ, cost)) return false;
        PP.put(civ, get(civ) - cost);
        return true;
    }
    static String display(int civ) { return (get(civ) / 10) + "." + (get(civ) % 10); }
    static String fmt(int tenths) { return (tenths / 10) + "." + (tenths % 10); }
}
final class PartyPolitics {
    static PartyPolitics$State existing(Civilization c) { return c == null ? null : c.party; }
    static PartyPolitics$State state(int civ) { return civ > 0 && civ < CFG.game.getCivsSize() ? CFG.game.getCiv(civ).party : null; }
    static boolean banned(PartyPolitics$State s, int i) { return s.banned.contains(i); }
    static boolean canBan(PartyPolitics$State s, int i) { return !s.banned.contains(i) && i != s.incumbent && legalCount(s) > 1; }
    static int legalCount(PartyPolitics$State s) { return s.parties.length - s.banned.size(); }
    static int incumbent(PartyPolitics$State s) { return s.incumbent; }
    static String displayName(PartyPolitics$State s, int i) { return s.parties[i]; }
    static String percent(int v) { return (v / 10) + "%"; }
    static String status(PartyPolitics$State s, int i, int incumbent) {
        return s.banned.contains(i) ? " · 已封禁" : i == incumbent ? " · 执政" : "";
    }
    static int index(PartyPolitics$State s, String name) {
        for (int i = 0; i < s.parties.length; i++) if (s.parties[i].equals(name)) return i;
        return -1;
    }
    static void setShare(PartyPolitics$State s, int i, int v) { s.shares[i] = v; }
    static int[] normalize(int[] a) { return a; }
}
final class PartyPolitics$State {
    String[] parties = {"工党", "保守党", "自由党", "民族阵线"};
    int[] shares = {400, 300, 200, 100};
    final Set<Integer> banned = new HashSet<>();
    int incumbent = 0;
    int nextDecision;
    int nextBan;
}
final class DiplomaticIntel {
    static boolean fail;
    static boolean known(int a, int b) {
        if (fail) throw new IllegalStateException("接触判断失败（测试注入）");
        return b != 6;
    }
}
final class DiplomacyTransition {
    static int guaranteeTurns() { return 120; }
}
final class Ai355 {
    static double[] gap = {0, 7, 0, 3, 0, 0};
    static double[] deficit(int t) { return gap; }
}
final class DivisionModel$Division {
    int volunteerFrom340;
    int volunteerTransit343;
}
final class DivisionModel$State {
    final List<DivisionModel$Division> divisions = new ArrayList<>();
}
final class DivisionRuntime {
    static final Map<Integer, DivisionModel$State> STATES = new HashMap<>();
    static DivisionModel$State state(int civ) { return STATES.computeIfAbsent(civ, k -> new DivisionModel$State()); }
}
final class Vol340 {
    static final int REQUIRED = 20;
    static final int TRANSIT = 3;
    static int limit = 3;
    static int roomValue = 2;
    static boolean involved;
    static int sent;
    static int recalled;
    static final List<String> calls = new ArrayList<>();
    static int limit(int civ) { return limit; }
    static int room(int civ, int t) { return roomValue; }
    static boolean involved(int civ, int t) { return involved; }
    static int send(int civ, int t, int n) { calls.add("send " + n); sent += n; return n; }
    static int recall(int civ, int t) { calls.add("recall"); recalled++; return 1; }
    static void setSelf(int civ, int t, boolean self) { calls.add("self " + self); }
}
final class Vol343 {
    static int count = 1;
    static int entered;
    static int count(int civ, int t) { return count; }
    static void enter(int t) { entered = t; }
}
final class CampaignTrade {
    static void invalidateCountryPreview(int civ) {}
}
final class IndustryUi$Panel {}
final class CampaignTrade$Desk {
    boolean valid = true;
    CampaignTrade$Desk(IndustryUi$Panel p) {}
    boolean valid() { return valid; }
}
final class DivisionTouch {
    static boolean ready = true;
    static boolean inputReady() { return ready; }
}
final class Top397w {
    static final Map<CampaignTrade$Desk, Runnable> origins = new java.util.WeakHashMap<>();
}
/** 贸易面板替身：真实 TradeDesk400.show 在开头调用 DipDesk400.exclusive()，这里同样照做。 */
final class TradeDesk400 {
    static boolean open;
    static CampaignTrade$Desk desk;
    /** 关闭时同步运行一次的钩子，模拟关闭贸易面板经返回入口重入法律面板。 */
    static Runnable onClose;
    static void close() {
        open = false;
        if (onClose != null) {
            Runnable r = onClose;
            onClose = null;
            r.run();
        }
    }
    /** 取消链调用次数：真实 HudInput399s.cancel 先调这里，面板打开后清手势要走到它。 */
    static int cancels;
    /** 模拟贸易面板打不开：enter 什么都不做（真实实现失败时会回调返回入口，这里连返回入口也不走）。 */
    static boolean failEnter;
    static void cancelInteraction() { cancels++; }
    static void enter(CampaignTrade$Desk d) {
        if (failEnter) return;
        DipDesk400.exclusive();
        open = true;
        desk = d;
    }
}
final class Draw {
    static final List<int[]> rects = new ArrayList<>();
    static final List<Object[]> texts = new ArrayList<>();
    static void clear() { rects.clear(); texts.clear(); }
}
final class IndustryUi$StockCard {
    static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) { Draw.rects.add(new int[] {x, y, w, h}); }
}
final class UiLayout {
    static void text(SpriteBatch b, String s, int x, int y, int w, int h, Color c, boolean center) {
        Draw.texts.add(new Object[] {s, x, y, w, h});
    }
}

// ---------------------------------------------------------------- 法律与政党规则替身

final class Law341 {
    static final String[] TRADE = {"出口导向", "自由贸易", "有限出口", "封闭经济"};
    static final String[] OCC = {"标准占领", "宽松占领", "严厉镇压"};
    static final double[] FACTORY = {0.1, 0.15, 0.05, 0.0};
    static final double[] RESEARCH = {0.05, 0.1, 0.01, 0.0};
    static final double[] O_RESIST = {0.0, 10.0, -15.0};
    static final double[] O_COMPLY = {1.0, 1.5, 0.5};
    static final double[] O_GARRISON = {1.0, 0.5, 2.0};
    static final double[] O_OUTPUT = {1.0, 0.85, 1.15};
    static final double[] O_MANPOWER = {0.7, 1.0, 0.4};
    static int tradeLaw;
    static int occLaw;
    static int occPrev;
    static double progress = 1.0;
    static int occSets;
    static int trade(int civ) { return tradeLaw; }
    static int occ(int civ) { return occLaw; }
    static int occPrev(int civ) { return occPrev; }
    static double progress(int civ) { return progress; }
    static void setOcc(int civ, int law) { if (law != occLaw) { occPrev = occLaw; occLaw = law; progress = 0.0; occSets++; } }
    /** 与真实 Law341.eff 一致：按进度在上一部法与当前法之间线性插值。 */
    static double eff(double[] a, int civ) { return a[occPrev] + (a[occLaw] - a[occPrev]) * progress; }
    static double occResist(int civ) { return eff(O_RESIST, civ); }
    static double occComply(int civ) { return eff(O_COMPLY, civ); }
    static double occGarrison(int civ) { return eff(O_GARRISON, civ); }
    static double occOutput(int civ) { return eff(O_OUTPUT, civ); }
    static double occManpower(int civ) { return eff(O_MANPOWER, civ); }
    static String pct(double d) { long n = Math.round(d * 100); return n == 0 ? "±0" : (n > 0 ? "+" : "") + n + "%"; }
}
final class TradeMarket399s {
    static String exportPercent(int civ, int law) { return (50 + law * 10) + "%"; }
}
final class TradeLaw399s {
    static final int COST = 1500;
    static boolean war = true;
    static int mobilization = 3;
    static String reason(int civ, int law) {
        if (law == Law341.tradeLaw) return null;
        if (law == 3 && !war) return "需要处于战争";
        if (law == 3 && mobilization < 2) return "需要战时动员或总动员";
        if (law == 2 && mobilization < 1) return "需要部分动员、战时动员或总动员";
        if (!PoliticalPower.canAfford(civ, COST)) return "政治点数不足，需要 150 PP";
        return null;
    }
    static String trySet(int civ, int law) {
        if (law < 0 || law >= Law341.TRADE.length) throw new IllegalArgumentException("贸易法 " + law);
        if (law == Law341.tradeLaw) return "已是当前贸易法";
        String r = reason(civ, law);
        if (r != null) return r;
        if (!PoliticalPower.spend(civ, COST)) return "政治点数不足，需要 150 PP";
        Law341.tradeLaw = law;
        return null;
    }
    static List<String> rows(int civ) {
        List<String> out = new ArrayList<>();
        out.add("当前：" + Law341.TRADE[Law341.tradeLaw] + " · 更换 150 PP · 持有 " + PoliticalPower.fmt(PoliticalPower.get(civ)) + " PP");
        out.add("每种国产原料按法律预留出口，未售份额也留在市场。实际发货才能换得民工。");
        return out;
    }
}
final class PartyRoutes$Route {
    static final PartyRoutes$Route REFERENDUM = new PartyRoutes$Route();
    static final PartyRoutes$Route WAR = new PartyRoutes$Route();
    static final PartyRoutes$Route MAJORITY_WAR = new PartyRoutes$Route();
}
enum PartyDecisions$Action {
    CAMPAIGN("宣传拉支持"), OPPOSE("削弱支持度"), BAN("封禁政党"), REPEAL("解除封禁"),
    REFERENDUM("政体公投"), WAR("发动内战"), MAJORITY_WAR("多数派内战");
    final String label;
    PartyDecisions$Action(String label) { this.label = label; }
    PartyRoutes$Route route() {
        return this == REFERENDUM ? PartyRoutes$Route.REFERENDUM : this == WAR ? PartyRoutes$Route.WAR
                : this == MAJORITY_WAR ? PartyRoutes$Route.MAJORITY_WAR : null;
    }
    int supportChange(Civilization civ) { return this == CAMPAIGN ? 80 : this == OPPOSE ? -50 : 0; }
    int basePrice(Civilization civ) { return this == REPEAL ? 600 : this == BAN ? 2000 : this == CAMPAIGN ? 750 : 500; }
}
final class PartyDecisions$Preview {
    static int created;
    final List effects = new ArrayList();
    final int points;
    final int price;
    final String reason;
    final String title;
    PartyDecisions$Preview(int me, PartyPolitics$State st, int idx, int turn, PartyDecisions$Action a) {
        created++;
        this.price = PartyDecisions.price(me, st, idx, a);
        this.reason = PartyDecisions.unavailable(me, st, idx, turn, a);
        this.points = PartyDecisions.targetShare(st.shares[idx], a.supportChange(CFG.game.getCiv(me)));
        for (int i = 0; i < st.parties.length; i++) {
            if (i != idx && a.supportChange(null) != 0) effects.add(st.shares[i] / 10 + "% → " + (st.shares[i] / 10 - 1) + "% · " + st.parties[i]);
        }
        // 与真实 Preview 的标题同形：第 0 行动作与党名，第 1 行本党支持率变化，随后是消耗、稳定度和固定说明。
        int after = a == PartyDecisions$Action.BAN ? 0 : a == PartyDecisions$Action.REPEAL ? 0 : points;
        this.title = a.label + " · " + st.parties[idx] + "\n" + st.shares[idx] / 10 + "% → " + after / 10 + "%（"
                + (after - st.shares[idx]) / 10 + " 个百分点）\n消耗 " + PoliticalPower.fmt(price) + " PP\n稳定度不变 · 基础 50%"
                + (a == PartyDecisions$Action.BAN ? "\n暂停参选 · 可花 60.0 PP 随时解除\n封禁持续至解禁 · 再次封禁需等 20 回合"
                : a == PartyDecisions$Action.REPEAL ? "\n立即恢复参选资格，支持率从 0% 开始" : "\n宣传与削弱共用 10 回合冷却");
    }
}
final class PartyDecisions {
    static int applied;
    static int ready = 2;
    static int price(int me, PartyPolitics$State st, int idx, PartyDecisions$Action a) {
        switch (a) {
            case CAMPAIGN: return 750;
            case OPPOSE: return 500;
            case BAN: return 2000;
            case REPEAL: return 600;
            default: return 3000;
        }
    }
    static String unavailable(int me, PartyPolitics$State st, int idx, int turn, PartyDecisions$Action a) {
        // 与真实 PartyDecisions.blocked 同序：封禁先看资格与“民选政体须保留两个合法党”，再看冷却。
        if (a == PartyDecisions$Action.REPEAL && !PartyPolitics.banned(st, idx)) return "该党已恢复参选资格";
        if (a == PartyDecisions$Action.BAN) {
            if (!PartyPolitics.canBan(st, idx)) return "只能封禁尚未封禁的在野党";
            if (PartyPolitics.legalCount(st) <= 2) return "民选政体须保留两个合法政党";
            if (st.nextBan > turn) return "封禁冷却还剩 " + (st.nextBan - turn) + " 回合";
        }
        if (a == PartyDecisions$Action.CAMPAIGN || a == PartyDecisions$Action.OPPOSE) {
            if (PartyPolitics.banned(st, idx)) return "须先解除封禁";
            if (PartyPolitics.legalCount(st) <= 1) return "只剩一个合法政党，支持率为 100%";
            if (st.nextDecision > turn) return "宣传冷却还剩 " + (st.nextDecision - turn) + " 回合";
        }
        int p = price(me, st, idx, a);
        return PoliticalPower.get(me) < p ? "需要 " + PoliticalPower.fmt(p) + " PP" : null;
    }
    static boolean current(Game game, int me, int turn, PartyPolitics$State st) {
        return CFG.game == game && FrontRoster.country() == me && Game_Calendar.TURN_ID == turn && PartyPolitics.state(me) == st;
    }
    static boolean matches(PartyPolitics$State a, PartyPolitics$State b) {
        return Arrays.equals(a.shares, b.shares) && a.banned.equals(b.banned) && a.incumbent == b.incumbent;
    }
    static int targetShare(int now, int delta) { return Math.max(0, Math.min(1000, now + delta)); }
    static void apply(Civilization civ, PartyPolitics$State st, int idx, int turn, PartyDecisions$Action a, int points) {
        applied++;
        st.shares[idx] = points;
        if (a == PartyDecisions$Action.CAMPAIGN || a == PartyDecisions$Action.OPPOSE) st.nextDecision = turn + 10;
        if (a == PartyDecisions$Action.BAN) { st.banned.add(idx); st.nextBan = turn + 20; }
        if (a == PartyDecisions$Action.REPEAL) st.banned.remove(idx);
    }
    static PartyPolitics$State snapshot(PartyPolitics$State st) {
        PartyPolitics$State c = new PartyPolitics$State();
        c.parties = st.parties.clone();
        c.shares = st.shares.clone();
        c.banned.addAll(st.banned);
        c.incumbent = st.incumbent;
        return c;
    }
    static int cooldown(Civilization civ, PartyDecisions$Action a) { return a == PartyDecisions$Action.BAN ? 20 : 10; }
    static int readyCount(int me) { return ready; }
}
final class PartyRoutes {
    static final List<String> confirmed = new ArrayList<>();
    /** 为真时 confirm 同步调回 PartyDecisions.open() 的入口（模拟“确认已过期”路径），验证不会递归。 */
    static boolean reenter;
    /** 非空时作为路线预览返回（测试窄屏折行与超长文字）。 */
    static String longPreview;
    static String preview(Game game, int me, PartyPolitics$State st, int idx, PartyRoutes$Route route) {
        if (longPreview != null) return longPreview;
        return "路线预览\n第二行 " + idx;
    }
    static void confirm(Game game, int me, int turn, PartyPolitics$State st, int idx, PartyRoutes$Route route) {
        confirmed.add(me + "/" + turn + "/" + idx);
        if (reenter) LawDesk400.openParties();
    }
}
final class PartyElections {
    static final List<String> confirmed = new ArrayList<>();
    static String blocked = "";
    static String schedule(Game game, int me, PartyPolitics$State st) { return "下次大选 12 回合后"; }
    static int opposition(PartyPolitics$State st) { return 1; }
    static String earlyBlocked(Game game, int me, PartyPolitics$State st, int cand) { return blocked; }
    static int cost(Civilization civ) { return 3000; }
    static void confirm(Game game, int me, int turn, PartyPolitics$State st, int cand) { confirmed.add(me + "/" + turn + "/" + cand); }
}
final class PartyGovernment {
    static String stabilitySummary(Civilization civ, PartyPolitics$State st) { return "稳定度 +2\n执政党偏好稳定"; }
}
