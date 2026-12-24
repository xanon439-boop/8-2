package age.of.civilizations2.jakowski.lukasz;

/** Reuse province values only during the scheduled city pass. */
final class Cities399s24 {
    private static final ThreadLocal<Cities399s24> ACTIVE = new ThreadLocal<>();
    private Game game;
    private int[] values;
    private int[] stamps;
    private int generation;
    private int depth;

    private void begin(Game game, int count) {
        if (values == null || values.length != count) {
            int[] fresh = new int[count];
            stamps = new int[count];
            values = fresh;
            generation = 1;
        } else if (++generation == 0) {
            java.util.Arrays.fill(stamps, 0);
            generation = 1;
        }
        this.game = game;
    }

    static void update(Game_NextTurnUpdate next) {
        Game game = CFG.game;
        Cities399s24 pass = ACTIVE.get();
        if (pass == null) {
            pass = new Cities399s24();
            ACTIVE.set(pass);
        }
        // Nested updates invalidate the outer pass for its remaining duration.
        pass.game = null;
        pass.depth++;
        try {
            if (pass.depth == 1 && game != null && CFG.settingsManager != null
                    && !CFG.settingsManager.DYNAMIC_CITIES) {
                int count = game.getProvincesSize();
                if (count > 0) pass.begin(game, count);
            }
            next.updateCities();
        } finally {
            pass.game = null;
            pass.depth--;
        }
    }

    static int value(Game game, int id) {
        Cities399s24 pass = ACTIVE.get();
        if (pass == null || pass.game == null || pass.game != game || CFG.game != game
                || id < 0 || id >= pass.values.length) {
            return game.getProvinceValue(id);
        }
        // City levels and draw flags do not affect terrain, capital status,
        // growth or development. Keep the first native read and its ordering.
        if (pass.stamps[id] != pass.generation) {
            pass.values[id] = game.getProvinceValue(id);
            pass.stamps[id] = pass.generation;
        }
        return pass.values[id];
    }
}
