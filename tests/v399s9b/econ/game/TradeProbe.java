package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import sun.misc.Unsafe;

final class TradeProbe {
    static final int STEEL = 0;
    static final int OIL = 1;
    static final int SELLER = 1;
    static final int BUYER = 2;
    static final int TURN = 42;
    static final Unsafe UNSAFE = unsafe();
    static final Class<?> RESERVATION = reservationClass();

    static Class<?> reservationClass() {
        try {
            return Class.forName("age.of.civilizations2.jakowski.lukasz" + ".TradeMarket399s");
        } catch (ClassNotFoundException baseline) {
            return null;
        }
    }

    static Class<?> lawClass() throws ClassNotFoundException {
        return Class.forName("age.of.civilizations2.jakowski.lukasz" + ".TradeLaw399s");
    }

    static boolean enact(int law) throws Exception {
        return (boolean) call(null, lawClass(), "enact", new Class<?>[]{int.class, int.class}, SELLER, law);
    }

    static void reserve(CampaignTrade.Result result, int owner) throws Exception {
        if (RESERVATION != null) {
            call(null, RESERVATION, "reserve", new Class<?>[]{CampaignTrade.Result.class, int.class}, result, owner);
        }
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    static int intValue(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getInt(target);
    }

    static <T> T alloc(Class<T> type) throws Exception {
        return type.cast(UNSAFE.allocateInstance(type));
    }

    static Object call(Object target, Class<?> type, String name, Class<?>[] types, Object... arguments) throws Exception {
        Method method = type.getDeclaredMethod(name, types);
        method.setAccessible(true);
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException wrapper) {
            if (wrapper.getCause() instanceof Exception) throw (Exception) wrapper.getCause();
            throw wrapper;
        }
    }

    static void eq(double expected, double actual, String description) {
        if (!(Math.abs(expected - actual) < 1e-7)) {
            throw new AssertionError(description + " expected " + expected + ", got " + actual);
        }
    }

    static final class Fixture {
        final Game game;
        final Civilization seller;
        final Civilization buyer;
        final IndustryRules.Country sellerIndustry;
        final IndustryRules.Country buyerIndustry;
        final CampaignTrade.Result sold;
        final CampaignTrade.Result bought;
        final CampaignTrade.Market market;
        final Map<Integer, Integer> portBudget = new HashMap<>();

        Fixture(int sellerLaw, int buyerLaw) throws Exception {
            game = alloc(Game.class);
            seller = alloc(Civilization.class);
            buyer = alloc(Civilization.class);
            seller.civGameData = alloc(Save_Civ_GameData.class);
            buyer.civGameData = alloc(Save_Civ_GameData.class);
            sellerIndustry = new IndustryRules.Country();
            buyerIndustry = new IndustryRules.Country();
            set(seller.civGameData, "industry", sellerIndustry);
            set(buyer.civGameData, "industry", buyerIndustry);
            sellerIndustry.tradeLaw341 = sellerLaw;
            buyerIndustry.tradeLaw341 = buyerLaw;
            set(game, "lCivs", Arrays.asList(null, seller, buyer));
            set(game, "iCivsSize", 3);
            set(game, "lProvinces", Arrays.asList((Object) null));
            set(seller.civGameData, "politicalStability370", 0.75f);
            set(buyer.civGameData, "politicalStability370", 0.75f);
            CFG.game = game;
            Field indexedGame = IndustryRules.class.getDeclaredField("indexedGame");
            indexedGame.setAccessible(true);
            indexedGame.set(null, game);
            Game_Calendar.TURN_ID = TURN;
            sold = new CampaignTrade.Result(TURN);
            bought = new CampaignTrade.Result(TURN);
            market = alloc(CampaignTrade.Market.class);
            set(market, "game", game);
            set(market, "turn", TURN);
            set(market, "results", new CampaignTrade.Result[]{null, sold, bought});
            set(market, "countries", new IndustryRules.Country[]{null, sellerIndustry, buyerIndustry});
            set(market, "factories", new int[]{0, 20, 20});
            set(market, "ships", new int[]{0, 20, 20});
            set(market, "locked", new BitSet());
            set(market, "changedSeller", new BitSet());
            set(market, "marketKeys", new String[]{"", "seller", "buyer"});
            portBudget.put(3, 20);
            portBudget.put(4, 20);
            var routes = alloc(TradeRoutes.class);
            set(routes, "portRoom", portBudget);
            set(routes, "berthRoutes", new HashMap<>());
            set(market, "routes", routes);
            reserve(bought, BUYER);
        }

    }
}
