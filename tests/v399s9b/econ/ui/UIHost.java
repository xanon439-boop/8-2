package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 离线宿主：只提供面板会读到的屏幕参数、世界对象和绘制记录，其余沿用真实的贸易类。 */
final class CFG {
    static final Game game = new Game();
    static final Toast toast = new Toast();
    static int GAME_WIDTH = 2400;
    static int GAME_HEIGHT = 1080;
    static int TEXT_HEIGHT = 38;
    static int PADDING = 8;
    static int BUTTON_HEIGHT = 120;
    static float DENSITY = 2.75f;
    static BitmapFont fontMain;
    static int redraws;
    static int footerMeasures;
    /** 保守字宽：每个字都按一个汉字宽计，英文数字和空格也不例外。 */
    static int frontTextWidth(String text) {
        if (text.startsWith("1 座民工")) footerMeasures++;
        return text.length() * TEXT_HEIGHT;
    }
    static void setRender_3(boolean on) { if (on) redraws++; }
}
final class MenuSurface {
    static boolean fail;
    static float tradeScale400() {
        if (fail) throw new IllegalStateException("模拟输入布局失败");
        return 1f;
    }
}
final class AoCGame {
    static int LEFT;
    static int RIGHT;
    static int TOP;
    static int BOTTOM;
}
final class Game {
    static final Set<Long> WAR = new HashSet<>();
    final Civilization[] nations = {
        null, new Civilization("买方"), new Civilization("卖方甲"), new Civilization("卖方乙"),
        new Civilization("一个名字特别特别长的远方联合王国"), new Civilization("卖方丁"), new Civilization("卖方戊")
    };
    Civilization getCiv(int id) { return nations[id]; }
    int getCivsSize() { return nations.length; }
    int getProvincesSize() { return 0; }
    boolean getCivsAtWar(int first, int second) { return WAR.contains((long) first * 100 + second); }
    float getCivRelation_OfCivB(int first, int second) { return first * 10; }
}
final class Civilization {
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    final String name;
    boolean war;
    int puppetOf;
    Civilization(String name) { this.name = name; }
    boolean isAtWar() { return war; }
    String getCivName() { return name; }
    int getNumOfProvinces() { return 1; }
    int getAllianceID() { return 0; }
    int getPuppetOfCivID() { return puppetOf; }
    int legacyPointBalance() { return 0; }
    boolean getFlag_IsNull() { return true; }
    boolean loadFlag() { return false; }
    Image getFlag() { return null; }
}
final class Save_Civ_GameData {
    IndustryRules.Country industry = new IndustryRules.Country();
    int iEconomyLaw;
    final List<CivBonus_GameData> lBonuses = new ArrayList<>();
}
final class Equipment {
    static IndustryRules.Country ensure(int id) { return IndustryRules.country(id); }
}
final class FrontlineRules {
    static Province province(int id) { return null; }
    static boolean valid(int nation) { return nation > 0 && nation < CFG.game.getCivsSize(); }
}
final class FrontRoster {
    static int country() { return 1; }
}
final class Game_Calendar {
    static int TURN_ID = 100;
    static int currentTurn() { return TURN_ID; }
}
final class EventData {
    static Civilization civ(int id) { return CFG.game.getCiv(id); }
}
final class PartyGovernment {
    static int effectiveLaw(Civilization nation, int selected) { return selected; }
}
final class Toast {
    String message;
    void setInView(String text) { message = text; }
}
final class OrderMenu {
    interface Pick { void choose(int entry); }
    static OrderMenu active;
    boolean open;
    static Pick onPick;
    static String title;
    static List<String> rows;
    static List<Boolean> clickable;
    static Runnable back;
    static void show(String title, List<String> rows, Pick choose, Runnable back) {
        active = new OrderMenu();
        active.open = true;
        OrderMenu.title = title;
        OrderMenu.rows = List.copyOf(Hi341.prepare(rows));
        OrderMenu.clickable = OrderMenu.rows.stream().map(FieldTouch::firstLine)
                .map(NavalCommand::enabledRow).collect(java.util.stream.Collectors.toList());
        OrderMenu.onPick = choose;
        OrderMenu.back = back;
    }
}

/** 绘制记录：面板的每一次矩形和文字都落在这里，供几何断言使用。 */
final class Draw {
    static final List<int[]> rects = new ArrayList<>();
    static final List<Object[]> texts = new ArrayList<>();
    static boolean explode;
    /** 1 运行时异常，2 链接错误，3 栈溢出。 */
    static int bomb;
    static void clear() { rects.clear(); texts.clear(); }
}
final class IndustryUi$StockCard {
    static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (Draw.explode || Draw.bomb == 1) throw new IllegalStateException("模拟绘制失败");
        if (Draw.bomb == 2) throw new NoSuchMethodError("模拟链接失败");
        if (Draw.bomb == 3) throw new StackOverflowError();
        Draw.rects.add(new int[] {x, y, w, h});
    }
}
final class UiLayout {
    static void text(SpriteBatch b, String s, int x, int y, int w, int h, Color c, boolean center) {
        Draw.texts.add(new Object[] {s, x, y, w, h});
    }
}
final class ResourceUi {
    static void draw(SpriteBatch b, int index, int x, int y, int size) {
        Draw.rects.add(new int[] {x, y, size, size});
    }
    static String row(int index, String text) { return text; }
    static String display(String text) { return text; }
}
