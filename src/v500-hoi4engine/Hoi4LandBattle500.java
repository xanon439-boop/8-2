package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/** Main-thread hourly snapshots. Multipliers describe outgoing hits. */
public final class Hoi4LandBattle500 {
    private Hoi4LandBattle500() {}

    private static final int SIZE = 64;
    private static final int[] provinces = new int[SIZE];
    private static final int[] defenders = new int[SIZE];
    private static final int[] attackers = new int[SIZE];
    private static final int[] directions = new int[SIZE];
    private static final int[] lineCiv = new int[SIZE * 2];
    private static final int[] lineDay = new int[SIZE * 2];
    private static final double[] lineFactor = new double[SIZE * 2];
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

    private static final int[] origins = new int[6];

    private static int attackOrigins(Game game, int attacker, int target) {
        try {
            DivisionModel$State state = game.getCiv(attacker).civGameData.divisionState;
            if (state == null || state.divisions == null) return 1;
            int count = 0;
            for (int n = 0; n < state.divisions.size(); n++) {
                DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
                if (d == null || d.men <= 0 || !d.moving || !d.marchAttack || d.marchTarget != target
                        || d.province == target || d.province < 0 || d.province >= game.getProvincesSize()) continue;
                int j = 0;
                while (j < count && origins[j] != d.province) j++;
                if (j == count) origins[count++] = d.province;
                if (count == origins.length) break;
            }
            return Math.max(1, count);
        } catch (RuntimeException | LinkageError unavailable) {
            return 1;
        }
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
        int axes = attacker > 0 && attacker != defender && attacker < game.getCivsSize()
                ? attackOrigins(game, attacker, id) : 1;
        for (int n = 1; n <= used; n++) {
            int i = (next - n) & (SIZE - 1);
            if (provinces[i] == id && defenders[i] == defender
                    && (attacker == -1 || attackers[i] == attacker)) {
                if (attacker != -1 && directions[i] != axes) {
                    directions[i] = axes;
                    lineCiv[i] = lineCiv[i + SIZE] = 0;
                }
                return i;
            }
        }
        Province p = province(id);
        if (p == null || p.getSeaProvince()) return -1;
        boolean escape = p.getLevelOfPort() > 0;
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
                if (!enemy && !escape && (game.getCivsAreAllied(defender, owner)
                        || game.getMilitaryAccess(owner, defender) > 0)) escape = true;
            }
        }
        int slot = next;
        lineCiv[slot] = lineCiv[slot + SIZE] = 0;
        provinces[slot] = id;
        defenders[slot] = defender;
        attackers[slot] = attacker;
        directions[slot] = axes;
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
        // Combat follows the supplied hour, independent of the renderer's solar phase.
        return hourOfDay >= 20 || hourOfDay < 5;
    }

    private static int fortLevel(Province p) {
        long fort = (long) Math.max(0, p.getLevelOfBunker()) + Math.max(0, p.getLevelOfFort());
        return (int) Math.min(Integer.MAX_VALUE, fort);
    }

    // The hit callback exposes targets only. Estimate the firing side from its
    // existing roster once per province, side and combat hour, without creating state.
    private static double lineMultiplier(int slot, int civ, boolean attack, int dayStep, String tag) {
        if (civ <= 0 || civ >= CFG.game.getCivsSize()) return 1.0;
        int key = attack ? slot : slot + SIZE;
        if (lineCiv[key] == civ && lineDay[key] == dayStep) return lineFactor[key];
        int target = provinces[slot];
        double baseWidth = Hoi4CombatMath400.terrainBaseWidth(tag);
        double effWidth = Hoi4CombatMath400.effectiveCombatWidth(baseWidth, directions[slot]);
        double usedWidth = 0.0, riverLoss = 0.0;
        try {
            DivisionModel$State state = CFG.game.getCiv(civ).civGameData.divisionState;
            if (state != null && state.divisions != null) {
                for (int n = 0; n < state.divisions.size(); n++) {
                    DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
                    if (d == null || d.men <= 0) continue;
                    if (attack) {
                        if (!d.moving || !d.marchAttack || d.marchTarget != target) continue;
                    } else if (d.province != target || d.moving) continue;
                    double width = CombatWidth.unit(d);
                    if (!(width > 0.0) || !finite(width)) continue;
                    usedWidth += width;
                    if (attack) {
                        try {
                            int level = RiverCombat397j.crossingLevel(d.province, target);
                            riverLoss += width * (1.0 - Hoi4CombatMath400.riverAttackMultiplier(
                                    level == 1, level >= 2));
                        } catch (RuntimeException | LinkageError ignored) {}
                    }
                }
            }
        } catch (RuntimeException | LinkageError unavailable) {
            return 1.0;
        }
        double factor = Hoi4CombatMath400.overwidthMultiplier(usedWidth, effWidth);
        if (usedWidth > 0.0) factor *= 1.0 - riverLoss / usedWidth;
        lineCiv[key] = civ;
        lineDay[key] = dayStep;
        lineFactor[key] = factor;
        return factor;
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
            int civ = forAttacker ? attackerCiv : defenderCiv;
            mult *= lineMultiplier(i, civ, forAttacker, dayStep, tag);
            if (civ > 0 && civ < CFG.game.getCivsSize()) {
                try {
                    int gap = forAttacker ? attackerSupplyGap(p, provinceId, attackerCiv)
                            : Logistics399s36.gap(provinceId, defenderCiv);
                    double supply = 1.0 - gap / 100.0;
                    mult *= Math.max(Hoi4Defines400.MIN_SUPPLY_MULT, Math.min(1.0, supply));
                } catch (RuntimeException | LinkageError ignored) {}
            }
            if (!finite(mult)) return 1.0;
            double floor = forAttacker ? Hoi4Defines400.MIN_PROVINCE_ATTACK_MULT : 0.45;
            mult = Math.max(floor, Math.min(1.55, mult));
            if (surrounded[i]) mult *= forAttacker ? 1.30 : Hoi4Defines400.ENCIRCLEMENT_MULT;
            mult = Math.max(floor, Math.min(1.55, mult));
            if (attackerCiv > 0) {
                try {
                    // Defender damage never depends on these two display fields.
                    if (!forAttacker) {
                        fort = fortLevel(p);
                        night = isProvinceNight(provinceId, hourOfDay);
                    }
                    Hoi4CombatSnapshot520.recordProvinceEval(provinceId, attackerCiv, defenderCiv,
                            Game_Calendar.TURN_ID, hourOfDay, HourlyWarfare399s60.currentSessionId(),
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

    private static int attackerSupplyGap(Province target, int provinceId, int attackerCiv) {
        long totalGap = 0;
        int count = 0;
        try {
            DivisionModel$State state = DivisionRuntime.state(attackerCiv);
            if (state != null) {
                List dueOrders = DivisionModel.due(state, Game_Calendar.TURN_ID);
                for (int i = 0; dueOrders != null && i < dueOrders.size(); i++) {
                    DivisionModel$Order o = (DivisionModel$Order) dueOrders.get(i);
                    if (o != null && o.to == provinceId && o.from >= 0) {
                        try {
                            totalGap += Logistics399s36.gap(o.from, attackerCiv);
                            count++;
                        } catch (RuntimeException | LinkageError unavailable) {
                            // Continue with other orders before consulting divisions.
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError unavailable) {
            // Retain any measured origins if the order list becomes unavailable.
        }
        if (count == 0) {
            try {
                Game game = CFG.game;
                DivisionModel$State state = game.getCiv(attackerCiv).civGameData.divisionState;
                if (state == null || state.divisions == null) return 0;
                // Prefer confirmed attackers. Only estimate from neighbors if none were measured.
                for (int pass = 0; pass < 2 && count == 0; pass++) {
                    int neighbors = pass == 0 ? 0 : target.getNeighboringProvincesSize();
                    for (int n = 0; n < state.divisions.size(); n++) {
                        DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
                        if (d == null || d.men <= 0 || d.province == provinceId
                                || d.province < 0 || d.province >= game.getProvincesSize()) continue;
                        if (pass == 0) {
                            if (!d.moving || !d.marchAttack || d.marchTarget != provinceId) continue;
                        } else {
                            if (d.moving && d.marchAttack && d.marchTarget != provinceId) continue;
                            int k = 0;
                            while (k < neighbors && target.getNeighboringProvinces(k) != d.province) k++;
                            if (k >= neighbors) continue;
                        }
                        try {
                            totalGap += Logistics399s36.gap(d.province, attackerCiv);
                            count++;
                        } catch (RuntimeException | LinkageError ignored) {}
                    }
                }
            } catch (RuntimeException | LinkageError unavailable) {
                // Preserve any divisions already measured.
            }
        }
        return count == 0 ? 0 : (int) Math.round((double) totalGap / count);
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
