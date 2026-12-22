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

    public static void resetSession() {
        next = used = 0;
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
        if (turn != Game_Calendar.TURN_ID || hour != h) {
            resetSession();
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

    public static double provinceCombatMultiplier(int provinceId, int attackerCiv,
            int defenderCiv, int hourOfDay, boolean forAttacker) {
        try {
            int i = snapshot(provinceId, Math.max(0, attackerCiv), defenderCiv, hourOfDay);
            if (i < 0) return 1.0;
            Province p = province(provinceId);
            if (p == null) return 1.0;
            int terrain = p.getTerrainTypeID();
            String tag = CFG.terrainTypesManager != null && terrain >= 0
                    && terrain < CFG.terrainTypesManager.getTerrainsSize()
                    ? CFG.terrainTypesManager.getTag(terrain) : null;
            double mult;
            if (forAttacker) {
                long fort = (long) Math.max(0, p.getLevelOfBunker()) + Math.max(0, p.getLevelOfFort());
                mult = Hoi4CombatMath400.terrainAttackMult(tag)
                        * Hoi4CombatMath400.fortAttackMultiplier(
                                (int) Math.min(Integer.MAX_VALUE, fort), directions[i]);
                double night = isProvinceNight(provinceId, hourOfDay) ? Hoi4Defines400.NIGHT_ATTACK_MULT : 1.0;
                mult *= 0.5 + 0.5 * night;
            } else {
                mult = Hoi4CombatMath400.terrainDefenseMult(tag);
            }
            if (!finite(mult)) return 1.0;
            mult = Math.max(0.45, Math.min(1.55, mult));
            if (surrounded[i]) mult *= forAttacker ? 1.30 : Hoi4Defines400.ENCIRCLEMENT_MULT;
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
