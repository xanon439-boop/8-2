package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

public final class TurnPerf399s15 {
    private TurnPerf399s15() {}

    private static int[] queue = new int[0];
    private static final Object IDLE_LOCK = new Object();
    private static Game idleGame;
    private static int idleTurn;
    private static int[] provinceCounts;
    private static int[] provinceHashes;
    private static int[][] provinceIds;
    private static int[] hashTurns;
    private static long[] hashRevisions;
    private static boolean[] hashValid;
    private static int[] forceRefreshTurn;
    private static boolean bfsInUse;

    public static AiGarrisons$Paths fastPaths(int civId, int startProv, int maxProvinces) {
        if (maxProvinces <= 0 || startProv < 0 || startProv >= maxProvinces) return null;
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.turnPerfEnabled || !CompleteConfig399s15.fastGarrisonBfs) {
            return null;
        }
        synchronized (TurnPerf399s15.class) {
            if (bfsInUse) return null;
            bfsInUse = true;
            try {
                AiGarrisons$Paths paths = new AiGarrisons$Paths(maxProvinces);
                if (queue.length < maxProvinces) queue = new int[maxProvinces];
                int head = 0;
                int tail = 0;
                queue[tail++] = startProv;
                paths.distance[startProv] = 0;
                while (head < tail) {
                    int current = queue[head++];
                    if (paths.distance[current] >= 10) continue;
                    Province province = FrontlineRules.province(current);
                    if (province == null) continue;
                    for (int i = 0; i < province.getNeighboringProvincesSize(); i++) {
                        int id = province.getNeighboringProvinces(i);
                        if (id < 0 || id >= maxProvinces || paths.distance[id] >= 0) continue;
                        if (!ownedLand(FrontlineRules.province(id), civId)
                                || !FrontlineRules.safe(civId, id)) continue;
                        paths.distance[id] = paths.distance[current] + 1;
                        paths.next[id] = current;
                        queue[tail++] = id;
                    }
                }
                return paths;
            } finally {
                bfsInUse = false;
            }
        }
    }

    private static boolean ownedLand(Province p, int civId) {
        return p != null && !p.getSeaProvince() && p.getWasteland() < 0 && p.getCivID() == civId;
    }

    public static void resetIdleGarrisonCache() {
        synchronized (IDLE_LOCK) {
            idleGame = null;
            idleTurn = -1;
            provinceCounts = provinceHashes = hashTurns = forceRefreshTurn = null;
            provinceIds = null;
            hashRevisions = null;
            hashValid = null;
        }
    }

    public static boolean shouldSkipIdleGarrison(int civId) {
        CompleteConfig399s15.ensureLoaded();
        Game game = CFG.game;
        int interval = CompleteConfig399s15.peaceIdleGarrisonInterval;
        if (!CompleteConfig399s15.turnPerfEnabled || interval <= 1 || game == null
                || civId <= 0 || civId >= game.getCivsSize()) return false;
        Civilization civ = game.getCiv(civId);
        if (civ == null || civ.getControlledByPlayer() || civ.isAtWar()) return false;

        synchronized (IDLE_LOCK) {
            return skipIdleGarrison(game, civ, civId, interval);
        }
    }

    private static boolean skipIdleGarrison(Game game, Civilization civ, int civId, int interval) {
        int turn = Game_Calendar.TURN_ID;
        int size = game.getCivsSize();
        if (game != idleGame || turn < idleTurn) {
            idleGame = game;
            provinceCounts = new int[size];
            provinceHashes = new int[size];
            provinceIds = new int[size][];
            hashTurns = new int[size];
            hashRevisions = new long[size];
            hashValid = new boolean[size];
            forceRefreshTurn = new int[size];
            Arrays.fill(provinceCounts, -1);
        } else if (size > provinceCounts.length) {
            int oldSize = provinceCounts.length;
            provinceCounts = Arrays.copyOf(provinceCounts, size);
            provinceHashes = Arrays.copyOf(provinceHashes, size);
            provinceIds = Arrays.copyOf(provinceIds, size);
            hashTurns = Arrays.copyOf(hashTurns, size);
            hashRevisions = Arrays.copyOf(hashRevisions, size);
            hashValid = Arrays.copyOf(hashValid, size);
            forceRefreshTurn = Arrays.copyOf(forceRefreshTurn, size);
            Arrays.fill(provinceCounts, oldSize, size, -1);
        }
        idleTurn = turn;
        boolean tracked = Hoi4State539.stateCount() > 0;
        long revision = tracked ? Hoi4State539.civTerritoryRevision(civId) : 0L;
        int count = civ.getNumOfProvinces();
        if (!tracked || !hashValid[civId] || hashTurns[civId] != turn
                || hashRevisions[civId] != revision || provinceCounts[civId] != count) {
            hashValid[civId] = false;
            boolean idsChanged = provinceCounts[civId] != count;
            int[] ids = provinceIds[civId];
            if (ids == null || ids.length < count) {
                ids = provinceIds[civId] = new int[count];
            }
            // Keep a partial scan invalid until the count and revision checks pass.
            provinceCounts[civId] = -1;
            int provinceHash = 0;
            try {
                for (int i = 0; i < count; i++) {
                    int id = civ.getProvinceID(i);
                    if (ids[i] != id) {
                        idsChanged = true;
                        ids[i] = id;
                    }
                    int mixed = id * 0x9e3779b9;
                    provinceHash += mixed ^ (mixed >>> 16);
                }
            } catch (IndexOutOfBoundsException changed) {
                forceRefreshTurn[civId] = turn;
                return false;
            }
            if (tracked && (Hoi4State539.civTerritoryRevision(civId) != revision
                    || civ.getNumOfProvinces() != count)) {
                forceRefreshTurn[civId] = turn;
                return false;
            }
            provinceCounts[civId] = count;
            if (idsChanged || provinceHashes[civId] != provinceHash) {
                provinceHashes[civId] = provinceHash;
                // BattlePlans may call assign again after the first check.
                forceRefreshTurn[civId] = turn;
            }
            hashTurns[civId] = turn;
            hashRevisions[civId] = revision;
            hashValid[civId] = tracked;
        }
        return forceRefreshTurn[civId] != turn && (turn + civId) % interval != 0;
    }
}
