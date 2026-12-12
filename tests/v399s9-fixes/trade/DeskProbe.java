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
        var migration = Class.forName(CampaignTrade.class.getPackageName() + ".TradeMarket399s");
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
            if (i != BUYER) cache.put(BUYER + "/" + i + "/false/", TradeRoutes.LAND);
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
        set(type, market, "ships", new int[n]);
        set(type, market, "routeCache", cache);
        var routes = ((Unsafe) memory.get(null)).allocateInstance(TradeRoutes.class);
        set(TradeRoutes.class, routes, "portRoom", new HashMap<>());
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
        fresh();
        var r = market.results[BUYER];
        country(BUYER).tradeManual323=true;
        r.imports[STEEL]=0;
        for (int demand : new int[]{80,50,110}) {
            r.demand[STEEL] = demand;
            r.workloads[0] = demand / 2.0; r.equipmentLines[0] = true; ((Map<?,?>) get(deskType,desk,"shownOffers")).clear();
            call(desk,"overview",new Class[]{});
            System.out.println("overview="+OrderMenu.rows.get(0).replace("\n"," "));
            OrderMenu.onPick.choose(0);
            int index=-1;
            for(int i=0;i<OrderMenu.rows.size();i++)if(OrderMenu.rows.get(i).contains("卖方甲"))index=i;
            System.out.println("seller="+OrderMenu.rows.get(index).replace("\n"," "));
            OrderMenu.onPick.choose(index);
            int gap = (int)call(r,"purchaseGap",new Class[]{int.class,int.class},0,0);
            System.out.printf("gross=%d reserved=%d home=%d demand=%d gap=%d expectedLots=%d menu=%s%n",r.domestic[0],r.marketReserve399s(0),r.homeOutput399s(0),demand,gap,(gap+7)/8,OrderMenu.rows);
            if(demand==110){ OrderMenu.onPick.choose(0); System.out.println("confirm="+OrderMenu.title); }
        }
        r.demand[STEEL] = 80; r.workloads[0] = 40;
        var actual=country(BUYER).materialResult;
        for(int received:new int[]{0,16,24}) for(int lots:new int[]{-2,2}) {
            actual.imports[0]=received;
            actual.deliveries.put(KEYS[2],new int[]{received,0,0,0,0,0});
            country(BUYER).materialOrders=new HashMap<>(Map.of(KEYS[2],new int[]{lots,0,0,0,0,0}));
            actual.ordersAtOpening399s4=Map.of(KEYS[2],new int[]{2,0,0,0,0,0});
            Method build = TradeDeskData400.class.getDeclaredMethod("sellers", deskType,int.class);
            build.setAccessible(true);
            for(var row: (List<TradeDeskData400.Seller>)build.invoke(null,desk,0))if(row.civ==2) {
               System.out.printf("signedLots=%d mine=%d current=%d reason=%s limit=%s text=%s compact=%s%n",lots,row.mine,row.ordered,row.reason,row.limit,TradeDeskView400.orderLine(row),TradeDeskView400.compactSellerLine(row,true));
            }
        }
        r.imports[0]=0;
        r.demand[0]=50; r.workloads[0]=25;
        actual.deliveries.clear(); actual.imports[0]=0; actual.demand[0]=50;
        for(int target:new int[]{16,0}) {
            country(BUYER).materialStockTargets148 = new int[]{target,0,0,0,0,0};
            market.factories[BUYER]=0;
            Method build = TradeDeskData400.class.getDeclaredMethod("sellers", deskType,int.class);
            build.setAccessible(true);
            for(var row: (List<TradeDeskData400.Seller>)build.invoke(null,desk,0))if(row.civ==2) {
                int gap=(int)call(r,"purchaseGap",new Class[]{int.class,int.class},0,target);
                System.out.printf("demand=50 target=%d deficit=%d factories=0 text=%s%n",target,gap,TradeDeskView400.orderLine(row));
            }
        }

        var c=country(BUYER);
        var gapMethod=Class.forName(CampaignTrade.class.getPackageName()+".TradeLimit400s6f").getDeclaredMethod("gap",deskType,int.class,String.class);
        gapMethod.setAccessible(true);
        c.materialStockTargets148=new int[6];
        c.materialOrders=new HashMap<>(Map.of(
            KEYS[2],new int[]{3,0,0,0,0,0},
            KEYS[3],new int[]{2,0,0,0,0,0},
            KEYS[4],new int[]{-2,0,0,0,0,0},
            KEYS[5],new int[]{1,0,0,0,0,0}));
        r.demand[0]=110;
        r.stockAtOpening=new int[]{5,2,0,0,0,0};
        r.deliveries.put(KEYS[2],new int[]{24,0,0,0,0,0});
        r.deliveries.put(KEYS[3],new int[]{10,0,0,0,0,0});
        r.deliveries.put(KEYS[4],new int[]{16,0,0,0,0,0});
        r.deliveries.put(KEYS[5],new int[]{24,0,0,0,0,0});
        long net = (Long)gapMethod.invoke(null,desk,0,KEYS[2]);
        if(net!=37)throw new AssertionError("预订应扣 50+5+10+8, 缺 37 得到 "+net);
        r.imports[0]=55;
        if((Long)gapMethod.invoke(null,desk,0,null)!=0L)throw new AssertionError("含自动额应补至目标");
        r.preciseOil234=true;
        r.exactDemand=new double[]{0,10.85,0,0,0,0};
        r.stockOilRemainder=0.3;
        r.domesticHalfMask390=2;
        long oil=(Long)gapMethod.invoke(null,desk,1,KEYS[2]);
        if(oil!=9L)throw new AssertionError("10.85 - 2.8 = 8.05 应向上取整至 9 得到 "+oil);
        r.exactDemand[1]=10.8;
        oil=(Long)gapMethod.invoke(null,desk,1,KEYS[2]);
        if(oil!=8L)throw new AssertionError("10.8 - 2.8 = 8.0 应取整至 8 得到 "+oil);
        for(int raw=0; raw<6; raw++) for (int amount:new int[]{0,1,25,61}) for(int imp:new int[]{0,2,16,35,200}) {
            c.materialStockTargets148[raw]=amount;
            r.imports[raw]=imp;
            long a=(Long)gapMethod.invoke(null,desk,raw,null);
            int b=(Integer)call(r,"purchaseGap",new Class[]{int.class,int.class},raw,amount);
            if(a!=b)throw new AssertionError("gap "+a+" purchaseGap "+b);
        }
        System.out.println("PASS reserve, own reorder, multi, pause, auto, exact oil, 120 comparisons to purchaseGap");
    }
}
