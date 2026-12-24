package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

public final class TurnPerf399s15 {
    private TurnPerf399s15() {}

    private static int[] queue = new int[0];
    private static Game idleGame;
    private static int idleTurn;
    private static int[] provinceCounts = new int[0];
    private static int[] provinceHashes = new int[0];
    private static int[] forceRefreshTurn = new int[0];
    private static boolean bfsInUse;
    private static int[] touched = new int[0];
    private static int touchedCount;
    private static AiGarrisons$Paths touchedPaths;

    public static AiGarrisons$Paths fastPaths(int civId, int startProv, int maxProvinces) {
        return fastPaths(civId, startProv, maxProvinces, null);
    }

    public static AiGarrisons$Paths fastPaths(
            int civId, int startProv, int maxProvinces, AiGarrisons$Paths reuse) {
        if (maxProvinces <= 0 || startProv < 0 || startProv >= maxProvinces) return null;
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.turnPerfEnabled || !CompleteConfig399s15.fastGarrisonBfs) {
            return null;
        }
        synchronized (TurnPerf399s15.class) {
            if (bfsInUse) return null;
            bfsInUse = true;
            int rejected = maxProvinces;
            AiGarrisons$Paths paths = null;
            try {
                boolean reusable = reuse != null && reuse.distance != null && reuse.next != null
                        && reuse.distance.length == maxProvinces
                        && reuse.next.length == maxProvinces;
                if (reusable) {
                    paths = reuse;
                    if (touchedPaths == paths) {
                        for (int i = 0; i < touchedCount; i++) {
                            int id = touched[i];
                            paths.distance[id] = -1;
                            paths.next[id] = 0;
                        }
                    } else {
                        Arrays.fill(paths.distance, -1);
                        Arrays.fill(paths.next, 0);
                    }
                } else {
                    paths = new AiGarrisons$Paths(maxProvinces);
                }
                if (reusable && touched.length < maxProvinces) touched = new int[maxProvinces];
                if (queue.length < maxProvinces) queue = new int[maxProvinces];
                if (reusable) {
                    touchedCount = 0;
                    touchedPaths = paths;
                }
                int head = 0;
                int tail = 0;
                // Each id leaves -1 once. The FIFO and rejected suffix are disjoint.
                queue[tail++] = startProv;
                paths.distance[startProv] = 0;
                if (reusable) touched[touchedCount++] = startProv;
                while (head < tail) {
                    int current = queue[head++];
                    Province province = FrontlineRules.province(current);
                    if (province == null) continue;
                    int distance = paths.distance[current] + 1;
                    int neighbors = province.getNeighboringProvincesSize();
                    for (int i = 0; i < neighbors; i++) {
                        int id = province.getNeighboringProvinces(i);
                        if (id < 0 || id >= maxProvinces || paths.distance[id] != -1) continue;
                        if (!ownedLand(FrontlineRules.province(id), civId)
                                || !FrontlineRules.safe(civId, id)) {
                            paths.distance[id] = -2;
                            queue[--rejected] = id;
                            continue;
                        }
                        if (reusable) touched[touchedCount++] = id;
                        paths.distance[id] = distance;
                        paths.next[id] = current;
                        if (distance < 10) queue[tail++] = id;
                    }
                }
                return paths;
            } finally {
                // Rejected ids never enter touched, even on an interrupted search.
                while (rejected < maxProvinces) paths.distance[queue[rejected++]] = -1;
                bfsInUse = false;
            }
        }
    }

    private static boolean ownedLand(Province p, int civId) {
        return p != null && !p.getSeaProvince() && p.getWasteland() < 0 && p.getCivID() == civId;
    }

    public static boolean shouldSkipIdleGarrison(int civId) {
        CompleteConfig399s15.ensureLoaded();
        Game game = CFG.game;
        int interval = CompleteConfig399s15.peaceIdleGarrisonInterval;
        if (!CompleteConfig399s15.turnPerfEnabled || interval <= 1 || game == null
                || civId <= 0 || civId >= game.getCivsSize()) return false;
        Civilization civ = game.getCiv(civId);
        if (civ == null || civ.getControlledByPlayer() || civ.isAtWar()) return false;

        int turn = Game_Calendar.TURN_ID;
        int size = game.getCivsSize();
        if (game != idleGame || turn < idleTurn) {
            idleGame = game;
            provinceCounts = new int[size];
            provinceHashes = new int[size];
            forceRefreshTurn = new int[size];
            Arrays.fill(provinceCounts, -1);
        } else if (size > provinceCounts.length) {
            int oldSize = provinceCounts.length;
            provinceCounts = Arrays.copyOf(provinceCounts, size);
            provinceHashes = Arrays.copyOf(provinceHashes, size);
            forceRefreshTurn = Arrays.copyOf(forceRefreshTurn, size);
            Arrays.fill(provinceCounts, oldSize, size, -1);
        }
        idleTurn = turn;
        int count = civ.getNumOfProvinces();
        int provinceHash = 0;
        for (int i = 0; i < count; i++) {
            int mixed = civ.getProvinceID(i) * 0x9e3779b9;
            provinceHash += mixed ^ (mixed >>> 16);
        }
        if (provinceCounts[civId] != count || provinceHashes[civId] != provinceHash) {
            provinceCounts[civId] = count;
            provinceHashes[civId] = provinceHash;
            // BattlePlans may call assign again after the first check.
            forceRefreshTurn[civId] = turn;
        }
        return forceRefreshTurn[civId] != turn && (turn + civId) % interval != 0;
    }
}
