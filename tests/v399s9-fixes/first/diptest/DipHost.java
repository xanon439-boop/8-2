package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 离线宿主：同名替身排在游戏 JAR 之前，只提供外交面板、Dip400 与 Dip345 旧回调会读写到的成员。
// Dip345、Dip400、DipDesk400 等被测类来自候选 DEX 转出的 JAR，不是替身。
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
        if (turns <= 0) return GUARANTEE.remove(key(a, b)) != null;
        // Match the real Civilization setter: positive writes return false whether or not the optimization index already contained the target.
        GUARANTEE.put(key(a, b), turns);
        return false;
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
        // The test fixture gives the recipient a 10-unit fuel depot. Actual FuelAccounts.transfer also clips at free capacity.
        if (k == 5) moved = Math.min(moved, Math.max(0.0, 10.0 - stock(to, k)));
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
}
final class PartyPolitics {
    static PartyPolitics$State existing(Civilization c) { return c == null ? null : c.party; }
    static boolean banned(PartyPolitics$State s, int i) { return s.banned.contains(i); }
    static int legalCount(PartyPolitics$State s) { return s.parties.length - s.banned.size(); }
    static int incumbent(PartyPolitics$State s) { return s.incumbent; }
    static String displayName(PartyPolitics$State s, int i) { return s.parties[i]; }
    static String percent(int v) { return (v / 10) + "%"; }
    static void setShare(PartyPolitics$State s, int i, int v) { s.shares[i] = v; }
    static int[] normalize(int[] a) { return a; }
}
final class PartyPolitics$State {
    String[] parties = {"工党", "保守党", "自由党"};
    int[] shares = {400, 350, 250};
    final Set<Integer> banned = new HashSet<>();
    int incumbent = 0;
}
final class DiplomaticIntel {
    static boolean exact(int a, int b) { return a == b || CFG.SPECTATOR_MODE || Dip345.exact(a, b); }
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
    static int reads; static double[] deficit(int t) { reads++; return gap; }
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
    static void close() { open = false; }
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
