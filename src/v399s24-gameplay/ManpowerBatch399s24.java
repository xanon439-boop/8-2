package age.of.civilizations2.jakowski.lukasz;

/**
 * The three synchronous unit operations below leave province ownership, cores
 * and population unchanged. Only mobilized0's core sum can be reused. Every
 * query still runs progress, mobilization, observation and the original ledger.
 */
final class ManpowerBatch399s24 {
    private static final ThreadLocal<ManpowerBatch399s24> LOCAL = new ThreadLocal<>();

    private int country;
    private Game game;
    private Civilization civ;
    private Save_Civ_GameData data;
    private ManpowerSupport$Cache entry;
    private int turn;
    private int provinces;
    private long population;

    private ManpowerBatch399s24() {}

    private static ManpowerBatch399s24 batch() {
        ManpowerBatch399s24 b = LOCAL.get();
        if (b == null) {
            b = new ManpowerBatch399s24();
            LOCAL.set(b);
        }
        return b;
    }

    // Nested operations restore only the caller's country. Both boundaries
    // invalidate the sum, and no game objects survive the outermost finally.
    private int reset(int next) {
        int previous = country;
        country = next;
        game = null;
        civ = null;
        data = null;
        entry = null;
        return previous;
    }

    static void replenish(DivisionModel$State state, DivisionModel$Resources resources) {
        ManpowerBatch399s24 b = batch();
        int previous = b.reset(resources instanceof DivisionRuntime$World
                ? ((DivisionRuntime$World) resources).c : 0);
        try {
            DivisionModel.replenish(state, resources);
        } finally {
            b.reset(previous);
        }
    }

    static void turn(int country) {
        ManpowerBatch399s24 b = batch();
        int previous = b.reset(country);
        try {
            AiRecruit380.turn(country);
        } finally {
            b.reset(previous);
        }
    }

    static int refit0(int country) {
        ManpowerBatch399s24 b = batch();
        int previous = b.reset(country);
        try {
            return Ai318.refit0(country);
        } finally {
            b.reset(previous);
        }
    }

    static long core(Civilization c) {
        ManpowerBatch399s24 b = LOCAL.get();
        if (b == null || b.country <= 0) return ManpowerSupport.core(c);
        if (c == null || c.getCivID() != b.country || c.civGameData == null || CFG.game == null) {
            b.reset(b.country);
            return ManpowerSupport.core(c);
        }

        // The native WeakHashMap also tracks observedTurn. Its removal or
        // replacement must trigger the original initialization before available.
        Game game = CFG.game;
        Save_Civ_GameData data = c.civGameData;
        int turn = Game_Calendar.TURN_ID;
        int provinces = c.getNumOfProvinces();
        if (b.entry != null && b.game == game && b.civ == c && b.data == data
                && b.turn == turn && b.provinces == provinces
                && ManpowerSupport.CACHE.get(b.data) == b.entry
                && b.entry.turn == b.turn && b.entry.provinces == b.provinces
                && b.entry.core == b.population) {
            return b.population;
        }

        b.reset(b.country);
        long result = ManpowerSupport.core(c);
        if (game == CFG.game && data == c.civGameData && turn == Game_Calendar.TURN_ID
                && provinces == c.getNumOfProvinces()) {
            b.game = game;
            b.civ = c;
            b.data = data;
            b.turn = turn;
            b.provinces = provinces;
            b.population = result;
            b.entry = (ManpowerSupport$Cache) ManpowerSupport.CACHE.get(data);
        }
        return result;
    }
}
