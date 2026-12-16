package age.of.civilizations2.jakowski.lukasz;

/** Reuse province values only during the scheduled city pass. */
final class Cities399s24 {
    private static final ThreadLocal<Cities399s24> ACTIVE = new ThreadLocal<>();
    private final Game game;
    private final int[] values;
    private final boolean[] known;

    private Cities399s24(Game game, int count) {
        this.game = game;
        values = new int[count];
        known = new boolean[count];
    }

    static void update(Game_NextTurnUpdate next) {
        Game game = CFG.game;
        // A nested pass invalidates the outer cache. Dynamic cities only read
        // each value once (in updateValueSort), so skip both arrays there.
        if (ACTIVE.get() != null) {
            ACTIVE.remove();
        } else if (game != null && CFG.settingsManager != null
                && !CFG.settingsManager.DYNAMIC_CITIES) {
            int count = game.getProvincesSize();
            if (count > 0) ACTIVE.set(new Cities399s24(game, count));
        }
        try {
            next.updateCities();
        } finally {
            ACTIVE.remove();
        }
    }

    static int value(Game game, int id) {
        Cities399s24 pass = ACTIVE.get();
        if (pass == null || pass.game != game || CFG.game != game
                || id < 0 || id >= pass.values.length) {
            return game.getProvinceValue(id);
        }
        // City levels and draw flags do not affect terrain, capital status,
        // growth or development. Keep the first native read and its ordering.
        if (!pass.known[id]) {
            pass.values[id] = game.getProvinceValue(id);
            pass.known[id] = true;
        }
        return pass.values[id];
    }
}
