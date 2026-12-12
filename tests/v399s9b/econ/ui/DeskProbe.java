package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import sun.misc.Unsafe;

/** 用项目贸易测试宿主记录高级预订和卖家状态。 */
public final class DeskProbe {
    private static final int BUYER = 1;
    private static final int STEEL = 0;
    private static final int TURN = 100;
    private static final int PRICE = 1500;
    private static final int[] SELLERS = {2, 3, 4, 5, 6};
    private static final String[] KEYS = {"", "ID1", "ID2", "ID3", "ID4", "ID5", "ID6"};
    private static final String[] TAGS = {"", "T1", "T2", "T3", "T4", "T5", "T6"};
    private static final int[] DOMESTIC = {0, 100, 200, 90, 60, 150, 0};
    private static CampaignTrade.Market market;
    private static Object desk;
    private static Class<?> deskType;
    private static final LinkedBlockingQueue<Runnable> POSTS = new LinkedBlockingQueue<>();

    // ------------------------------------------------------------------ 反射小工具

    private static void set(Class<?> type, Object target, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object get(Class<?> type, Object target, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    // ------------------------------------------------------------------ 夹具

    private static CampaignTrade.Result result(int turn, int domestic, int imported, int exported) {
        var result = new CampaignTrade.Result(turn);
        result.domestic[STEEL] = domestic;
        result.fixedSteel = domestic;
        result.imports[STEEL] = imported;
        result.exports[STEEL] = exported;
        result.demand[STEEL] = 5;
        return result;
    }

    private static void reserve(CampaignTrade.Result result, int nation) throws Exception {
        var migration = Class.forName("age.of.civilizations2.jakowski.lukasz" + ".TradeMarket399s");
        var reserve = migration.getDeclaredMethod("reserve", CampaignTrade.Result.class, int.class);
        reserve.setAccessible(true);
        reserve.invoke(null, result, nation);
    }

    private static void pinPreview() throws Exception {
        set(CampaignTrade.class, null, "preview", market);
        set(CampaignTrade.class, null, "previewGame", CFG.game);
        set(CampaignTrade.class, null, "previewTurn", Game_Calendar.TURN_ID);
    }

    private static IndustryRules.Country country(int nation) {
        return CFG.game.getCiv(nation).civGameData.industry;
    }

    /** 每次都从零重建：买方 + 五个卖家（其中 6 号没有余量）。 */
    static boolean atSea;
    static double loss;
    private static void fresh() throws Exception {
        TradeDesk400.close();
        MenuSurface.fail = false;
        for (int i = 1; i < CFG.game.getCivsSize(); i++) CFG.game.getCiv(i).civGameData.industry = new IndustryRules.Country();
        Game.WAR.clear();
        Game_Calendar.TURN_ID = TURN;
        AoCGame.LEFT = AoCGame.RIGHT = AoCGame.TOP = AoCGame.BOTTOM = 0;
        var memory = Unsafe.class.getDeclaredField("theUnsafe");
        memory.setAccessible(true);
        market = (CampaignTrade.Market) ((Unsafe) memory.get(null)).allocateInstance(CampaignTrade.Market.class);
        int n = CFG.game.getCivsSize();
        var results = new CampaignTrade.Result[n];
        var countries = new IndustryRules.Country[n];
        var tags = new HashMap<String, Integer>();
        var identities = new HashMap<String, Integer>();
        var cache = new HashMap<String, Object>();
        for (int i = 1; i < n; i++) {
            countries[i] = country(i);
            CampaignTrade.Result actual = i == BUYER ? result(TURN, 100, 27, 20) : result(TURN, DOMESTIC[i], 0, 16);
            if (i == BUYER) actual.demand[STEEL] = 80;
            var preview = result(TURN + 1, DOMESTIC[i], 0, 16);
            reserve(actual, i);
            if (preview != actual) reserve(preview, i);
            countries[i].materialResult = actual;
            results[i] = preview;
            countries[i].tradeIdentity = KEYS[i];
            tags.put(TAGS[i], i);
            identities.put(KEYS[i], i);
            if (i != BUYER) cache.put(BUYER + "/" + i + "/false/", i==2 && atSea ? new TradeRoutes.Route(11,22,13,loss) : TradeRoutes.LAND);
        }
        var type = CampaignTrade.Market.class;
        set(type, market, "game", CFG.game);
        set(type, market, "turn", TURN + 1);
        set(type, market, "results", results);
        set(type, market, "countries", countries);
        set(type, market, "marketKeys", KEYS);
        set(type, market, "countryTags", TAGS);
        set(type, market, "tags", tags);
        set(type, market, "identities", identities);
        int[] factories = new int[n];
        java.util.Arrays.fill(factories, 20);
        factories[0] = 0;
        set(type, market, "factories", factories);
        set(type, market, "initialFactories", factories.clone());
        set(type, market, "ships", new int[]{0,20,0,0,0,0,0});
        set(type, market, "routeCache", cache);
        var routes = ((Unsafe) memory.get(null)).allocateInstance(TradeRoutes.class);
        set(TradeRoutes.class, routes, "portRoom", new HashMap<>(Map.of(11,40,22,40)));
        set(type, market, "routes", routes);
        set(type, market, "openOrders", Map.of());
        set(type, market, "locked", new java.util.BitSet());
        set(type, market, "receiptZones", Map.of());
        pinPreview();
        deskType = Class.forName(CampaignTrade.class.getName() + "$Desk");
        var constructor = deskType.getDeclaredConstructor(IndustryUi.Panel.class);
        constructor.setAccessible(true);
        desk = constructor.newInstance((Object) null);
        TradeDesk400.subpage = 0;
        TradeDesk400.open = false;
        TradeDesk400.tab = 0;
        TradeDesk400.sortMode = 0;
        TradeDesk400.scroll = 0;
        CFG.toast.message = null;
        PoliticalPower.set(BUYER, 0);
        CFG.game.getCiv(BUYER).civGameData.iEconomyLaw = 0;
        CFG.game.getCiv(BUYER).war = false;
    }

    public static void main(String[] args) throws Exception {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[] {Application.class}, (self, method, values) -> {
                    if (method.getName().equals("postRunnable")) POSTS.add((Runnable) values[0]);
                    return null;
                });
        for (String mode:new String[]{"sea","short","safe","land","limited"}) {
            atSea=!mode.equals("land")&&!mode.equals("limited");
            loss=mode.equals("safe")?0:.25;
            int demand=atSea?66:51;
            int target=atSea?0:7;
            int expected=atSea?(loss>0?3:2):1;
            fresh();
            if(mode.equals("short"))market.ships[BUYER]=4;
            if(mode.equals("limited"))market.results[2].reservedExport399s[0]=20;
            var r = market.results[BUYER];
            country(BUYER).tradeManual323=true;
            r.imports[STEEL]=0;
            country(BUYER).materialStockTargets148=new int[]{target,0,0,0,0,0};
            r.demand[STEEL] = demand;
            r.workloads[0] = demand / 2.0; r.equipmentLines[0] = true; ((Map<?,?>) get(deskType,desk,"shownOffers")).clear();
            call(desk,"overview",new Class[]{});
            System.out.println("overview="+OrderMenu.rows.get(0).replace("\n"," "));
            OrderMenu.onPick.choose(0);
            int index=-1;
            for(int i=0;i<OrderMenu.rows.size();i++)if(OrderMenu.rows.get(i).contains("卖方甲"))index=i;
            System.out.println("seller="+OrderMenu.rows.get(index).replace("\n"," "));
            OrderMenu.onPick.choose(index);
            int gap = (int)call(r,"purchaseGap",new Class[]{int.class,int.class},0,target);
            System.out.printf("gross=%d reserved=%d home=%d demand=%d gapInclTarget=%d netLots=%d menu=%s%n",r.domestic[0],r.marketReserve399s(0),r.homeOutput399s(0),demand,gap,(gap+7)/8,OrderMenu.rows);
            String title="按缺口预订 "+expected+" 批";
            if(mode.equals("short"))title+=" · 预计可到 12/16";
            if(mode.equals("limited"))title+=" · 预计可到 4/8";
            if(!OrderMenu.rows.get(0).equals(title))throw new AssertionError(title);
            OrderMenu.onPick.choose(0);
            if(!OrderMenu.title.contains("预订 "+expected+" 批"))throw new AssertionError("confirmation");
            System.out.println("confirm="+OrderMenu.title);
        }
    }
}
