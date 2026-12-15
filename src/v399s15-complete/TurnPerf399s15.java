package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

public final class TurnPerf399s15 {
    private TurnPerf399s15() {}

    private static int[] queue = new int[0];
    private static Game idleGame;
    private static int idleTurn;
    private static int[] provinceCounts = new int[0];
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
            Arrays.fill(provinceCounts, -1);
        } else if (size > provinceCounts.length) {
            int oldSize = provinceCounts.length;
            provinceCounts = Arrays.copyOf(provinceCounts, size);
            Arrays.fill(provinceCounts, oldSize, size, -1);
        }
        idleTurn = turn;
        int count = civ.getNumOfProvinces();
        if (provinceCounts[civId] != count || (turn + civId) % interval == 0) {
            provinceCounts[civId] = count;
            return false;
        }
        return true;
    }
}