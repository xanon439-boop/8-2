package age.of.civilizations2.jakowski.lukasz;

/** Main-thread hourly snapshots. Multipliers describe outgoing hits. */
public final class Hoi4LandBattle500 {
    private Hoi4LandBattle500() {}

    private static final int SIZE = 64;
    private static final int[] provinces = new int[SIZE];
    private static final int[] defenders = new int[SIZE];
    private static final int[] extraAttackers = new int[SIZE];
    private static final int[] directions = new int[SIZE];
    private static final boolean[] surrounded = new boolean[SIZE];
    private static int turn, hour, next, used;
    private static Object cachedGame, cachedMap;
    private static int cachedSession = Integer.MIN_VALUE;

    public static void resetSession() {
        clearCache();
    }

    public static void clearCache() {
        next = used = 0;
        cachedGame = cachedMap = null;
        try {
            Hoi4CombatSnapshot520.clear();
        } catch (RuntimeException | LinkageError ignored) {}
    }

    private static Province province(int id) {
        Game game = CFG.game;
        return game != null && id >= 0 && id < game.getProvincesSize()
                ? game.getProvince(id) : null;
    }

    private static int snapshot(int id, int attacker, int defender, int h) {
        Game game = CFG.game;
        if (game == null || defender <= 0 || defender >= game.getCivsSize()
                || id < 0 || id >= game.getProvincesSize()) return -1;
        int session = HourlyWarfare399s60.currentSessionId();
        if (cachedGame != CFG.game || cachedMap != CFG.map || cachedSession != session
                || turn != Game_Calendar.TURN_ID || hour != h) {
            // Only the neighbor cache expires hourly. Combat snapshots span midnight.
            next = used = 0;
            cachedGame = CFG.game;
            cachedMap = CFG.map;
            cachedSession = session;
            turn = Game_Calendar.TURN_ID;
            hour = h;
        }
        // Declared enemies are already counted, regardless of the leading attacker.
        int extra = attacker > 0 && attacker < game.getCivsSize() && attacker != defender
                && !game.getCivsAtWar(defender, attacker) ? attacker : 0;
        for (int n = 1; n <= used; n++) {
            int i = (next - n) & (SIZE - 1);
            if (provinces[i] == id && defenders[i] == defender
                    && (attacker == -1 || extraAttackers[i] == extra)) return i;
        }
        Province p = province(id);
        if (p == null || p.getSeaProvince()) return -1;
        boolean escape = p.getLevelOfPort() > 0;
        int count = 0;
        int neighbors = p.getNeighboringProvincesSize();
        if (neighbors < 0 || neighbors > game.getProvincesSize()) return -1;
        for (int k = 0; k < neighbors; k++) {
            int other = p.getNeighboringProvinces(k);
            Province q = province(other);
            if (other == id || q == null || q.getSeaProvince()) continue;
            int owner = q.getCivID();
            if (owner == defender) {
                escape = true;
            } else if (owner > 0 && owner < game.getCivsSize()) {
                boolean enemy = game.getCivsAtWar(defender, owner);
                if (enemy || owner == extra) count++;
                if (!enemy && !escape && (game.getCivsAreAllied(defender, owner)
                        || game.getMilitaryAccess(owner, defender) > 0)) escape = true;
            }
        }
        int slot = next;
        provinces[slot] = id;
        defenders[slot] = defender;
        extraAttackers[slot] = extra;
        directions[slot] = Math.max(1, Math.min(6, count));
        surrounded[slot] = !escape;
        next = (next + 1) & (SIZE - 1);
        if (used < SIZE) used++;
        return slot;
    }

    public static boolean isProvinceEncircled(int provinceId, int defenderCiv) {
        try {
            int i = snapshot(provinceId, -1, defenderCiv, Clock399s43.hour());
            return i >= 0 && surrounded[i];
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    public static int countAttackDirections(int provinceId, int attackerCiv, int defenderCiv) {
        try {
            int i = snapshot(provinceId, Math.max(0, attackerCiv), defenderCiv, Clock399s43.hour());
            return i < 0 ? 1 : directions[i];
        } catch (RuntimeException | LinkageError unavailable) {
            return 1;
        }
    }

    public static boolean isProvinceNight(int provinceId, int hourOfDay) {
        boolean fallback = hourOfDay >= 20 || hourOfDay < 5;
        try {
            Province p = province(provinceId);
            if (p == null || CFG.map == null || CFG.map.getMapBG() == null) return fallback;
            double width = CFG.map.getMapBG().getWidth();
            double real = CFG.map.getMapBG().getWidth_Real();
            double height = CFG.map.getMapBG().getHeight();
            if (!(width > 0 && real > 0 && height > 0)) return fallback;
            double lat = Math.max(-1.35, Math.min(1.35, (0.5 - p.getCenterY() / height) * 2.4));
            double sun = Math.sin(lat) * Light397.sunSinDec() + Math.cos(lat)
                    * Light397.sunCosDec() * Light397.hourCos(p.getCenterX() * real / width);
            return finite(sun) ? sun < 0.0 : fallback;
        } catch (RuntimeException | LinkageError unavailable) {
            return fallback;
        }
    }

    private static int fortLevel(Province p) {
        long fort = (long) Math.max(0, p.getLevelOfBunker()) + Math.max(0, p.getLevelOfFort());
        return (int) Math.min(Integer.MAX_VALUE, fort);
    }

    public static double provinceCombatMultiplier(int provinceId, int attackerCiv,
            int defenderCiv, int hourOfDay, boolean forAttacker) {
        return provinceCombatMultiplier(provinceId, attackerCiv, defenderCiv, hourOfDay, forAttacker, -1);
    }

    public static double provinceCombatMultiplier(int provinceId, int attackerCiv,
            int defenderCiv, int hourOfDay, boolean forAttacker, int dayStep) {
        try {
            int i = snapshot(provinceId, Math.max(0, attackerCiv), defenderCiv, hourOfDay);
            if (i < 0) return 1.0;
            Province p = province(provinceId);
            if (p == null) return 1.0;
            int terrain = p.getTerrainTypeID();
            String tag = CFG.terrainTypesManager != null && terrain >= 0
                    && terrain < CFG.terrainTypesManager.getTerrainsSize()
                    ? CFG.terrainTypesManager.getTag(terrain) : null;
            double mult, terrainMult;
            int fort = 0;
            boolean night = false;
            double fortMult = 1.0, nightMult = 1.0;
            if (forAttacker) {
                fort = fortLevel(p);
                terrainMult = Hoi4CombatMath400.terrainAttackMult(tag);
                fortMult = Hoi4CombatMath400.fortAttackMultiplier(fort, directions[i]);
                mult = terrainMult * fortMult;
                night = isProvinceNight(provinceId, hourOfDay);
                nightMult = 0.5 + 0.5 * (night ? Hoi4Defines400.NIGHT_ATTACK_MULT : 1.0);
                mult *= nightMult;
            } else {
                terrainMult = Hoi4CombatMath400.terrainDefenseMult(tag);
                mult = terrainMult;
            }
            if (!finite(mult)) return 1.0;
            mult = Math.max(0.45, Math.min(1.55, mult));
            if (surrounded[i]) mult *= forAttacker ? 1.30 : Hoi4Defines400.ENCIRCLEMENT_MULT;
            if (attackerCiv > 0) {
                try {
                    // Defender damage never depends on these two display fields.
                    if (!forAttacker) {
                        fort = fortLevel(p);
                        night = isProvinceNight(provinceId, hourOfDay);
                    }
                    Hoi4CombatSnapshot520.recordProvinceEval(provinceId, attackerCiv, defenderCiv,
                            Game_Calendar.TURN_ID, Clock399s43.hour(), HourlyWarfare399s60.currentSessionId(),
                            terrain, fort, directions[i], night, surrounded[i],
                            terrainMult, fortMult, nightMult, mult, forAttacker, dayStep);
                } catch (RuntimeException | LinkageError unavailable) {
                    // Missing display data must not replace the computed multiplier.
                }
            }
            return mult;
        } catch (RuntimeException | LinkageError unavailable) {
            return 1.0;
        }
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    public static double combineWithDailyScale(double baseScale, double tacticMult) {
        double base = finite(baseScale) ? Math.max(0.0, baseScale) : 1.0;
        double tactic = finite(tacticMult) ? Math.max(0.0, tacticMult) : 1.0;
        return Math.max(0.15, Math.min(2.20, base * tactic));
    }
}
