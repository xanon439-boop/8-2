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
    private static int[][] bfsMark = new int[0][];
    private static int[] bfsQueue = new int[0], bfsStamp = new int[0];
    private static long bfsHour;
    private static int bfsDayStep = -1;
    private static int stamp;
    private static final boolean[] tacticsReady = new boolean[SIZE];
    private static final boolean[] attackArmor = new boolean[SIZE], dugIn = new boolean[SIZE];

    public static void resetSession() {
        clearCache();
    }

    public static void clearCache() {
        next = used = 0;
        clearPublications();
        java.util.Arrays.fill(bfsStamp, 0);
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

    private static boolean friendly(Game game, int civ, int owner) {
        return owner == civ || (owner > 0 && owner < game.getCivsSize()
                && !game.getCivsAtWar(civ, owner) && (game.getCivsAreAllied(civ, owner)
                || game.getMilitaryAccess(owner, civ) > 0));
    }

    private static boolean outlet(Game game, int civ, Province p) {
        return p != null && !p.getSeaProvince()
                && (p.getIsCapital() || p.getLevelOfSupply() > 0 || p.getLevelOfPort() > 0)
                && friendly(game, civ, p.getCivID());
    }

    // Positive stamps identify a completed flood. Negative stamps cache no anchors.
    private static boolean cutOff(Game game, int civ, int target, boolean localPocket) {
        int size = game.getProvincesSize();
        if (CFG.map == null || size <= 0) return localPocket;
        if (size > bfsQueue.length) {
            bfsQueue = new int[size];
            java.util.Arrays.fill(bfsStamp, 0);
        }
        if (game.getCivsSize() > bfsMark.length) {
            bfsMark = java.util.Arrays.copyOf(bfsMark, game.getCivsSize());
            bfsStamp = java.util.Arrays.copyOf(bfsStamp, bfsMark.length);
        }
        if (stamp == Integer.MAX_VALUE) {
            java.util.Arrays.fill(bfsStamp, 0);
            for (int[] row : bfsMark) if (row != null) java.util.Arrays.fill(row, 0);
            stamp = 0;
        }
        int[] marks = bfsMark[civ];
        if (marks == null || marks.length < size) marks = bfsMark[civ] = new int[size];
        int key = bfsStamp[civ];
        if (key != 0) return key > 0 ? marks[target] != key : localPocket;
        key = ++stamp;
        int end = 0;
        for (int id = 0; id < size; id++) {
            Province p = game.getProvince(id);
            if (outlet(game, civ, p)) {
                marks[id] = key;
                bfsQueue[end++] = id;
            }
        }
        if (end == 0) {
            bfsStamp[civ] = -key;
            return localPocket;
        }
        for (int head = 0; head < end; head++) {
            Province p = game.getProvince(bfsQueue[head]);
            int neighbors = p.getNeighboringProvincesSize();
            if (neighbors < 0 || neighbors > size) return localPocket;
            for (int k = 0; k < neighbors; k++) {
                int id = p.getNeighboringProvinces(k);
                if (id < 0 || id >= size || marks[id] == key) continue;
                Province q = game.getProvince(id);
                if (q == null || q.getSeaProvince() || !friendly(game, civ, q.getCivID())) continue;
                marks[id] = key;
                bfsQueue[end++] = id;
            }
        }
        bfsStamp[civ] = key;
        return marks[target] != key;
    }

    private static int attackOrigins(Game game, int attacker, int target) {
        try {
            DivisionModel$State state = roster(game, attacker);
            if (state == null || state.divisions == null) return 1;
            int count = 0;
            for (int n = 0; n < state.divisions.size(); n++) {
                DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
                if (d == null || d.men <= 0 || !d.moving || !d.marchAttack || (int) d.marchTarget != target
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
        return snapshot(id, attacker, defender, h, -1);
    }

    private static int snapshot(int id, int attacker, int defender, int h, int dayStep) {
        Game game = CFG.game;
        if (game == null || defender <= 0 || defender >= game.getCivsSize()
                || id < 0 || id >= game.getProvincesSize()) return -1;
        int session = HourlyWarfare399s60.currentSessionId();
        long now = Hoi4CombatSnapshot520.resolveAbsHour(Game_Calendar.TURN_ID, h, session);
        if (cachedGame != CFG.game || cachedMap != CFG.map || cachedSession != session
                || turn != Game_Calendar.TURN_ID || hour != h || bfsHour != now
                || (dayStep >= 0 && bfsDayStep != dayStep)) {
            java.util.Arrays.fill(bfsStamp, 0);
            bfsHour = now;
            bfsDayStep = dayStep;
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
                    tacticsReady[i] = false;
                    lineCiv[i] = lineCiv[i + SIZE] = 0;
                }
                return i;
            }
        }
        Province p = province(id);
        if (p == null || p.getSeaProvince()) return -1;
        boolean escape = outlet(game, defender, p);
        int neighbors = p.getNeighboringProvincesSize();
        if (neighbors < 0 || neighbors > game.getProvincesSize()) return -1;
        for (int k = 0; !escape && k < neighbors; k++) {
            int other = p.getNeighboringProvinces(k);
            Province q = province(other);
            if (other == id || q == null || q.getSeaProvince()) continue;
            escape = friendly(game, defender, q.getCivID());
        }
        boolean pocket = !escape;
        try {
            pocket = cutOff(game, defender, id, pocket);
        } catch (RuntimeException | LinkageError unavailable) {
            // A distant map lookup must not invalidate the local escape check.
        }
        int slot = next;
        tacticsReady[slot] = false;
        lineCiv[slot] = lineCiv[slot + SIZE] = 0;
        provinces[slot] = id;
        defenders[slot] = defender;
        attackers[slot] = attacker;
        directions[slot] = axes;
        surrounded[slot] = pocket;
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

    private static DivisionModel$State roster(Game game, int civ) {
        if (game == null || civ <= 0 || civ >= game.getCivsSize()
                || game.getCiv(civ) == null || game.getCiv(civ).civGameData == null) return null;
        return game.getCiv(civ).civGameData.divisionState;
    }

    private static boolean participating(DivisionModel$Division d, int target, boolean attack) {
        if (d == null || d.men <= 0) return false;
        return attack ? d.moving && d.marchAttack && (int) d.marchTarget == target
                && d.province != target && d.province >= 0 && d.province < CFG.game.getProvincesSize()
                : d.province == target && !d.moving;
    }

    private static boolean tacticCondition(int civ, int target, boolean attack) {
        DivisionModel$State state = roster(CFG.game, civ);
        if (state == null || state.divisions == null) return false;
        for (int n = 0; n < state.divisions.size(); n++) {
            DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
            if (!participating(d, target, attack)) continue;
            if (attack ? d.template != null && fraction(d.template.armorShare()) > 0.0
                    : finite(d.entrenchment) && d.entrenchment >= 1.0) return true;
        }
        return false;
    }

    private static double tacticFactor(int slot, boolean attack) {
        if (slot < 0) return 1.0;
        double value = Hoi4CombatTick500.tacticMultiplier538(slot, attack);
        return finite(value) ? Math.max(0.80, Math.min(1.25, value)) : 1.0;
    }

    private static double hourlyTactic(int i, int fort, int h, boolean attack) {
        if (attackers[i] <= 0 || attackers[i] >= CFG.game.getCivsSize()
                || attackers[i] == defenders[i]) return 1.0;
        try {
            if (!tacticsReady[i]) {
                attackArmor[i] = tacticCondition(attackers[i], provinces[i], true);
                dugIn[i] = tacticCondition(defenders[i], provinces[i], false);
                tacticsReady[i] = true;
            }
            int slot = Hoi4CombatTick500.ensureTactics538(provinces[i], attackers[i], defenders[i],
                    bfsHour, attackArmor[i], directions[i], fort > 0 || dugIn[i]);
            return tacticFactor(slot, attack);
        } catch (RuntimeException | LinkageError unavailable) {
            return 1.0;
        }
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
            DivisionModel$State state = roster(CFG.game, civ);
            if (state != null && state.divisions != null) {
                for (int n = 0; n < state.divisions.size(); n++) {
                    DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
                    if (d == null || d.men <= 0) continue;
                    if (attack) {
                        if (!d.moving || !d.marchAttack || (int) d.marchTarget != target) continue;
                    } else if (d.province != target || d.moving) continue;
                    double width = d.template == null ? 0.0 : CombatWidth.unit(d);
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
        // Native widthFactor already applies CombatWidth.attackFactor to attacking fire.
        double factor = attack ? 1.0 : Hoi4CombatMath400.overwidthMultiplier(usedWidth, effWidth);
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
            int i = snapshot(provinceId, Math.max(0, attackerCiv), defenderCiv, hourOfDay, dayStep);
            if (i < 0) return 1.0;
            Province p = province(provinceId);
            if (p == null) return 1.0;
            int terrain = p.getTerrainTypeID();
            String tag = terrainTag(terrain);
            double mult, terrainMult;
            int fort = fortLevel(p);
            boolean night = false;
            double fortMult = 1.0, nightMult = 1.0;
            if (forAttacker) {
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
            double tacticMult = hourlyTactic(i, fort, hourOfDay, forAttacker);
            mult *= tacticMult;
            if (!finite(mult)) return 1.0;
            double floor = forAttacker ? Hoi4Defines400.MIN_PROVINCE_ATTACK_MULT : 0.45;
            mult = Math.max(floor, Math.min(1.55, mult));
            if (surrounded[i]) mult *= forAttacker ? 1.30 : Hoi4Defines400.ENCIRCLEMENT_MULT;
            mult = Math.max(floor, Math.min(1.55, mult));
            if (attackerCiv > 0) {
                try {
                    if (!forAttacker) night = isProvinceNight(provinceId, hourOfDay);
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
                DivisionModel$State state = roster(game, attackerCiv);
                if (state == null || state.divisions == null) return 0;
                // Prefer confirmed attackers. Only estimate from neighbors if none were measured.
                for (int pass = 0; pass < 2 && count == 0; pass++) {
                    int neighbors = pass == 0 ? 0 : target.getNeighboringProvincesSize();
                    for (int n = 0; n < state.divisions.size(); n++) {
                        DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
                        if (d == null || d.men <= 0 || d.province == provinceId
                                || d.province < 0 || d.province >= game.getProvincesSize()) continue;
                        if (pass == 0) {
                            if (!d.moving || !d.marchAttack || (int) d.marchTarget != provinceId) continue;
                        } else {
                            if (d.moving && d.marchAttack && (int) d.marchTarget != provinceId) continue;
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

    private static String terrainTag(int terrain) {
        return CFG.terrainTypesManager != null && terrain >= 0
                && terrain < CFG.terrainTypesManager.getTerrainsSize()
                ? CFG.terrainTypesManager.getTag(terrain) : null;
    }

    private static final int[] EXT_INTS = new int[48], FRONT9 = new int[9];
    private static final String[] EXT_NAMES = new String[6];
    private static final BattleSide atk = new BattleSide(), def = new BattleSide();

    private static double fraction(double value) {
        return finite(value) ? Math.max(0.0, Math.min(1.0, value)) : 0.0;
    }

    private static int percent(double value) {
        return (int) Math.round(100.0 * value);
    }

    // One bounded publication slot per observed battle. A new sequence can
    // reflect casualties even within the same hour.
    private static final class Publication {
        int province = -1, attacker, defender, pocketCount;
        long time;
        DivisionModel$Division[] trapped = new DivisionModel$Division[4];

        void forgetPocket() {
            java.util.Arrays.fill(trapped, 0, pocketCount, null);
            pocketCount = 0;
        }

        boolean eliminated() {
            if (pocketCount <= 0) return false;
            for (int i = 0; i < pocketCount; i++) {
                DivisionModel$Division d = trapped[i];
                if (d == null || d.men > 0 || d.province != province) return false;
            }
            return true;
        }
    }

    private static final Publication[] cards = new Publication[Hoi4CombatTick500.MAX_BATTLES];
    private static Publication[] byProvince = new Publication[0];
    private static long[] attemptSeq = new long[0], attemptHour = new long[0];
    private static int cardCursor, cardSession;
    private static Object cardGame, cardMap;
    static {
        for (int i = 0; i < cards.length; i++) cards[i] = new Publication();
    }

    private static void clearPublications() {
        java.util.Arrays.fill(attemptSeq, 0L);
        java.util.Arrays.fill(attemptHour, 0L);
        for (Publication card : cards) {
            if (card.province >= 0) byProvince[card.province] = null;
            card.province = -1;
            card.time = 0L;
            card.attacker = card.defender = 0;
            card.forgetPocket();
        }
        cardGame = cardMap = null;
        cardCursor = 0;
    }

    private static double[] originWidths = new double[0];
    private static long[] originMen = new long[0];

    private static final class BattleSide {
        int count, source;
        long totalMen;
        DivisionModel$Division[] live = new DivisionModel$Division[4];
        int liveCount;
        double width, armor, piercing, readiness, supply, fuel, entrench, plan, river;
        final int[] strength = new int[3];

        private void rank(DivisionModel$Division d, boolean attack, double org, double hp, double share) {
            int pos = Math.min(count, 3);
            while (pos > 0 && strength[pos - 1] < d.men) pos--;
            if (pos == 3) return;
            int row = (attack ? 0 : 3) + pos;
            int base = 30 + 3 * row;
            int shift = Math.min(count, 2) - pos;
            if (shift > 0) {
                System.arraycopy(strength, pos, strength, pos + 1, shift);
                System.arraycopy(EXT_NAMES, row, EXT_NAMES, row + 1, shift);
                System.arraycopy(EXT_INTS, base, EXT_INTS, base + 3, shift * 3);
            }
            strength[pos] = d.men;
            EXT_NAMES[row] = d.name != null && !d.name.isEmpty()
                    ? d.name : d.template == null ? null : d.template.name;
            EXT_INTS[base] = percent(org);
            EXT_INTS[base + 1] = percent(hp);
            EXT_INTS[base + 2] = share > 0.0 ? 1 : 0;
        }

        void collect(int civ, int target, boolean attack, Province p) {
            int neighbors = attack ? p.getNeighboringProvincesSize() : 0;
            if (neighbors > originMen.length) {
                originMen = new long[neighbors];
                originWidths = new double[neighbors];
            }
            java.util.Arrays.fill(originMen, 0, neighbors, 0L);
            java.util.Arrays.fill(originWidths, 0, neighbors, 0.0);
            count = 0;
            totalMen = 0L;
            source = -1;
            width = armor = piercing = readiness = supply = fuel = entrench = plan = river = 0.0;
            DivisionModel$State state = roster(CFG.game, civ);
            if (state == null || state.divisions == null) return;
            for (int n = 0; n < state.divisions.size(); n++) {
                DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
                if (!participating(d, target, attack)) continue;
                totalMen += d.men;
                if (!attack) {
                    if (liveCount == live.length) live = java.util.Arrays.copyOf(live, liveCount * 2);
                    live[liveCount++] = d;
                }
                double w = d.template == null ? 0.0 : CombatWidth.unit(d);
                if (!(w > 0.0) || !finite(w) || !finite(width + w)) w = 0.0;
                width += w;
                if (attack) {
                    for (int j = 0; j < neighbors; j++) {
                        if (p.getNeighboringProvinces(j) != d.province) continue;
                        originMen[j] += d.men;
                        originWidths[j] += w;
                        break;
                    }
                    int level = RiverCombat397j.crossingLevel(d.province, target);
                    river += w * (Hoi4CombatMath400.riverAttackMultiplier(level == 1, level >= 2) - 1.0);
                }
                double share = d.template == null ? 0.0 : fraction(d.template.armorShare());
                double cap = d.template == null ? 0.0 : d.template.stabilityCap();
                double org = finite(cap) && cap > 0.0 && finite(d.stability)
                        ? fraction(d.stability / cap) : 0.0;
                double hp = d.template == null ? 0.0 : fraction((double) d.men / Math.max(1, d.maximum()));
                armor = Math.max(armor, share * 45.0);
                double pierce = d.template == null ? 0.0 : d.piercing();
                if (finite(pierce)) piercing = Math.max(piercing, pierce);
                if (finite(d.entrenchment)) entrench = Math.max(entrench, d.entrenchment);
                if (finite(d.planning)) plan += Math.min(Hoi4Defines400.MAX_PLANNING_BONUS,
                        fraction(d.planning / 100.0));
                double capacity = d.template == null ? 0.0 : DivisionLogistics.capacity(d);
                if (finite(d.supplies) && finite(capacity) && capacity > 0.0)
                    supply += fraction(d.supplies / capacity);
                fuel += d.fuel230 == null ? 1.0 : fraction(d.fuel230.ratio());
                readiness += org * hp;
                rank(d, attack, org, hp, share);
                count++;
            }
            int best = -1;
            for (int j = 0; j < neighbors; j++) {
                if (originMen[j] <= 0) continue;
                int id = p.getNeighboringProvinces(j);
                if (best < 0 || originMen[j] > originMen[best]
                        || (originMen[j] == originMen[best] && (originWidths[j] > originWidths[best]
                        || (originWidths[j] == originWidths[best] && id < source)))) {
                    best = j;
                    source = id;
                }
            }
            if (count > 0) {
                plan /= count;
                supply /= count;
                fuel /= count;
            }
            if (width > 0.0) river /= width;
        }
    }

    private static int shield(BattleSide side, BattleSide enemy) {
        return side.armor <= 0.0 ? 0 : side.armor > enemy.piercing ? 1 : 2;
    }

    // An empty province alone cannot distinguish destruction from retreat.
    public static synchronized void noteConfirmedPocketWipe538(int provId, int atkCiv, int defCiv, long absHour) {
        if (provId < 0 || provId >= byProvince.length || cardGame != CFG.game || cardMap != CFG.map
                || cardSession != HourlyWarfare399s60.currentSessionId()) return;
        Publication card = byProvince[provId];
        if (card == null || card.pocketCount == 0 || card.attacker != atkCiv || card.defender != defCiv
                || absHour < card.time || absHour - card.time > 1L) return;
        DivisionModel$State state = roster(CFG.game, defCiv);
        if (state == null || state.divisions == null) return;
        for (int n = 0; n < state.divisions.size(); n++) {
            DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(n);
            if (d != null && d.province == provId && d.men > 0) return;
        }
        card.forgetPocket();
        if (Hoi4CombatTick500.claimPocketWipe538(provId, atkCiv, defCiv, absHour))
            Hoi4CombatFx515.notePocketWipe(provId);
    }

    public static synchronized void publishExtendedBattle538(int provId, int atkCiv, int defCiv,
            int turn, int hour, int generation, int dayStep) {
        try {
            long expectedSeq = Hoi4CombatSnapshot520.currentSeq538(provId, atkCiv, defCiv, turn, hour, generation);
            if (expectedSeq == 0L) return;
            long absHour = Hoi4CombatSnapshot520.resolveAbsHour(turn, hour, generation);
            if (absHour < 0 || CFG.game == null || provId < 0 || provId >= CFG.game.getProvincesSize()) return;
            if (cardGame != CFG.game || cardMap != CFG.map || generation != cardSession) {
                clearPublications();
                cardGame = CFG.game;
                cardMap = CFG.map;
                cardSession = generation;
            }
            int size = CFG.game.getProvincesSize();
            if (byProvince.length < size) {
                attemptSeq = java.util.Arrays.copyOf(attemptSeq, size);
                attemptHour = java.util.Arrays.copyOf(attemptHour, size);
                byProvince = java.util.Arrays.copyOf(byProvince, size);
            }
            if (attemptSeq[provId] == expectedSeq && attemptHour[provId] == absHour) return;
            Province p = province(provId);
            if (p == null || p.getSeaProvince() || atkCiv <= 0 || defCiv <= 0 || atkCiv == defCiv) return;
            // snapshot() already scans attack origins. Gate the attempt before that first scan.
            attemptSeq[provId] = expectedSeq;
            attemptHour[provId] = absHour;
            Publication card = byProvince[provId];
            int i = snapshot(provId, atkCiv, defCiv, hour, dayStep);
            if (i < 0) return;
            boolean encircled = surrounded[i];
            int axes = directions[i];
            java.util.Arrays.fill(EXT_INTS, 0);
            atk.collect(atkCiv, provId, true, p);
            def.collect(defCiv, provId, false, p);
            if (card != null && card.pocketCount > 0) {
                if (!encircled || card.attacker != atkCiv || card.defender != defCiv
                        || absHour < card.time || absHour - card.time > 1L) {
                    card.forgetPocket();
                } else if (def.count == 0 || def.totalMen <= 0L) {
                    // A moving survivor or a missing roster is not proof of destruction.
                    if (card.eliminated() && expectedSeq == Hoi4CombatSnapshot520.currentSeq538(
                            provId, atkCiv, defCiv, turn, hour, generation)) {
                        noteConfirmedPocketWipe538(provId, atkCiv, defCiv, absHour);
                    }
                    return;
                }
            }
            if (atk.count == 0 || def.count == 0 || def.totalMen <= 0L) return;
            int fort = fortLevel(p);
            int slot = Hoi4CombatTick500.ensureTactics538(provId, atkCiv, defCiv, absHour,
                    atk.armor > 0.0, axes, fort > 0 || def.entrench >= 1.0);
            if (slot < 0) return;
            String tag = terrainTag(p.getTerrainTypeID());
            double maxW = Hoi4CombatMath400.effectiveCombatWidth(
                    Hoi4CombatMath400.terrainBaseWidth(tag), axes) * Hoi4CombatTick500.tacticWidthFactor538(slot);
            if (!(maxW > 0.0) || !finite(maxW)) return;
            Hoi4CombatTick500.updateFrontlineReserves538(slot, absHour, maxW,
                    atk.width, atk.count, atk.supply, def.width, def.count, def.supply);
            Hoi4CombatTick500.readFrontlineState538(slot, FRONT9);
            if (FRONT9[0] <= 0) return;
            double atkOver = Hoi4CombatMath400.overwidthMultiplier(atk.width, maxW);
            double defOver = Hoi4CombatMath400.overwidthMultiplier(def.width, maxW);
            double atkPower = atk.readiness * tacticFactor(slot, true) * atkOver * (1.0 + atk.river)
                    * Hoi4CombatMath400.terrainAttackMult(tag) * Hoi4CombatMath400.fortAttackMultiplier(fort, axes);
            double defPower = def.readiness * tacticFactor(slot, false) * defOver
                    * Hoi4CombatMath400.terrainDefenseMult(tag);
            if (isProvinceNight(provId, hour)) atkPower *= 0.5 + 0.5 * Hoi4Defines400.NIGHT_ATTACK_MULT;
            if (encircled) {
                atkPower *= 1.30;
                defPower *= Hoi4Defines400.ENCIRCLEMENT_MULT;
            }
            double total = atkPower + defPower;
            int atkWinPct = total > 0.0 ? percent(fraction(atkPower / total)) : 50;
            EXT_INTS[0] = atkWinPct;
            EXT_INTS[1] = 100 - atkWinPct;
            EXT_INTS[2] = atk.source;
            EXT_INTS[3] = FRONT9[1];
            EXT_INTS[4] = FRONT9[2];
            EXT_INTS[5] = FRONT9[0];
            System.arraycopy(FRONT9, 3, EXT_INTS, 6, 6);
            EXT_INTS[12] = Hoi4CombatTick500.getAtkTactic538(slot);
            EXT_INTS[13] = Hoi4CombatTick500.getDefTactic538(slot);
            EXT_INTS[14] = Hoi4CombatTick500.getCounteredSide538(slot);
            EXT_INTS[15] = Hoi4CombatTick500.getTacticHoursLeft538(slot);
            EXT_INTS[16] = shield(atk, def);
            EXT_INTS[17] = shield(def, atk);
            EXT_INTS[18] = percent(atk.river);
            EXT_INTS[19] = percent(Math.max(Hoi4Defines400.MIN_SUPPLY_MULT, atk.supply) - 1.0);
            EXT_INTS[20] = percent(Math.max(Hoi4Defines400.MIN_SUPPLY_MULT, def.supply) - 1.0);
            EXT_INTS[21] = percent(atk.fuel - 1.0);
            EXT_INTS[22] = percent(def.fuel - 1.0);
            EXT_INTS[23] = percent(Math.min(def.entrench, Hoi4Defines400.MAX_ENTRENCH_POINTS)
                    * Hoi4Defines400.ENTRENCH_PER_POINT);
            EXT_INTS[24] = percent(atk.plan);
            EXT_INTS[25] = percent(atkOver - 1.0);
            EXT_INTS[26] = percent(defOver - 1.0);
            EXT_INTS[27] = Math.min(3, atk.count);
            EXT_INTS[28] = Math.min(3, def.count);
            EXT_INTS[29] = Hoi4CombatSnapshot520.EXT_MASK_PROGRESS | Hoi4CombatSnapshot520.EXT_MASK_WIDTH
                    | Hoi4CombatSnapshot520.EXT_MASK_TACTICS | Hoi4CombatSnapshot520.EXT_MASK_SHIELD
                    | Hoi4CombatSnapshot520.EXT_MASK_MODS | Hoi4CombatSnapshot520.EXT_MASK_DIVS;
            if (expectedSeq != Hoi4CombatSnapshot520.currentSeq538(
                    provId, atkCiv, defCiv, turn, hour, generation)) return;
            if (!Hoi4CombatSnapshot520.recordExtended538(provId, atkCiv, defCiv, turn, hour,
                    generation, expectedSeq, EXT_INTS, EXT_NAMES)) return;
            if (card == null) {
                card = cards[cardCursor];
                cardCursor = (cardCursor + 1) % cards.length;
                if (card.province >= 0) byProvince[card.province] = null;
                byProvince[provId] = card;
            }
            card.province = provId;
            card.attacker = atkCiv;
            card.defender = defCiv;
            card.time = absHour;
            card.forgetPocket();
            if (encircled && def.count > 0 && def.totalMen > 0L) {
                if (card.trapped.length < def.liveCount)
                    card.trapped = new DivisionModel$Division[def.live.length];
                System.arraycopy(def.live, 0, card.trapped, 0, def.liveCount);
                card.pocketCount = def.liveCount;
            }
            Hoi4CombatFx515.noteDirectionalBattle(provId, atk.source, atkCiv, defCiv,
                    atkWinPct, encircled, atk.armor > 0.0 || def.armor > 0.0);
        } catch (RuntimeException | LinkageError ignored) {
        } finally {
            java.util.Arrays.fill(def.live, 0, def.liveCount, null);
            def.liveCount = 0;
            java.util.Arrays.fill(EXT_NAMES, null);
        }
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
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
