package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.Arrays;
import sun.misc.Unsafe;

final class TradeProbe {
    static final int SELLER = 1;
    static final int BUYER = 2;
    static final int TURN = 42;
    static final Unsafe UNSAFE = unsafe();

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

    static <T> T alloc(Class<T> type) throws Exception {
        return type.cast(UNSAFE.allocateInstance(type));
    }

    static final class Fixture {
        final Game game;
        final Civilization seller;
        final Civilization buyer;
        final IndustryRules.Country sellerIndustry;
        final IndustryRules.Country buyerIndustry;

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
        }
    }
}
