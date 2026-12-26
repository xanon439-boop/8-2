package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

public final class Hoi4State539 {
    private Hoi4State539() {}

    /** One-time workspace. Only the three result arrays survive installation. */
    private static final class Partition {
        final int[] stateOf;
        final int[][] members;
        final String[] stateNames;

        private static final int LIMIT = 12;
        private final int[][] edges;
        private final int[] region, component, queue, distance, sizes;
        private int count;

        Partition(int n, boolean[] sea, int[] regionIds, int[][] landAdj, String[] names) {
            stateOf = new int[n];
            Arrays.fill(stateOf, -1);
            region = regionIds == null ? new int[n] : Arrays.copyOf(regionIds, n);
            edges = normalize(n, sea, landAdj);
            component = new int[n];
            queue = new int[n];
            distance = new int[n];
            sizes = new int[n];
            boolean[] seen = new boolean[n];
            for (int p = 0; p < n; p++) {
                if (edges[p] == null || seen[p]) continue;
                int length = 1;
                component[0] = p;
                seen[p] = true;
                for (int head = 0; head < length; head++) {
                    for (int q : edges[component[head]]) {
                        if (!seen[q] && region[q] == region[p]) {
                            seen[q] = true;
                            component[length++] = q;
                        }
                    }
                }
                if (length <= LIMIT) {
                    for (int i = 0; i < length; i++) stateOf[component[i]] = count;
                    sizes[count++] = length;
                } else {
                    split(length);
                }
            }

            // First encounter in ascending province order is the State's minimum ID.
            members = new int[count][];
            stateNames = new String[count];
            int[] remap = new int[count];
            Arrays.fill(remap, -1);
            int next = 0;
            for (int p = 0; p < n; p++) {
                int old = stateOf[p];
                if (old < 0) continue;
                if (remap[old] < 0) {
                    remap[old] = next;
                    members[next++] = new int[sizes[old]];
                    sizes[old] = 0;
                }
                int s = remap[old];
                stateOf[p] = s;
                members[s][sizes[old]++] = p;
            }
            for (int s = 0; s < count; s++) stateNames[s] = nameOf(s, names);
        }

        // Treat land borders as undirected. Null rows in the result denote excluded tiles.
        private static int[][] normalize(int n, boolean[] sea, int[][] input) {
            int[][] result = new int[n][];
            int[] used = new int[n];
            for (int pass = 0; pass < 2; pass++) {
                for (int p = 0; input != null && p < n && p < input.length; p++) {
                    if (input[p] == null || (sea != null && p < sea.length && sea[p])) continue;
                    for (int q : input[p]) {
                        if (q < 0 || q >= n || q == p || (sea != null && q < sea.length && sea[q])) continue;
                        if (pass == 0) {
                            used[p]++;
                            used[q]++;
                        } else {
                            result[p][used[p]++] = q;
                            result[q][used[q]++] = p;
                        }
                    }
                }
                for (int p = 0; p < n; p++) {
                    if (sea != null && p < sea.length && sea[p]) continue;
                    if (pass == 0) {
                        result[p] = new int[used[p]];
                        used[p] = 0;
                    } else {
                        int[] row = result[p];
                        Arrays.sort(row);
                        int length = 0;
                        for (int q : row) {
                            if (length == 0 || row[length - 1] != q) row[length++] = q;
                        }
                        if (length != row.length) result[p] = Arrays.copyOf(row, length);
                    }
                }
            }
            return result;
        }

        private void split(int length) {
            Arrays.sort(component, 0, length);
            for (int i = 0; i < length; i++) distance[component[i]] = Integer.MAX_VALUE;
            int k = (length + 8) / 9;
            for (int i = 0; i < k; i++) {
                int seed = component[0];
                for (int j = 1; j < length; j++) {
                    int p = component[j];
                    if (distance[p] > distance[seed] || (distance[p] == distance[seed]
                            && edges[p].length > edges[seed].length)) seed = p;
                }
                stateOf[seed] = count;
                sizes[count++] = 1;
                // Only visit provinces whose nearest-seed distance actually improves.
                distance[seed] = 0;
                queue[0] = seed;
                int tail = 1;
                for (int head = 0; head < tail; head++) {
                    int p = queue[head];
                    for (int q : edges[p]) {
                        if (region[q] == region[p] && distance[q] > distance[p] + 1) {
                            distance[q] = distance[p] + 1;
                            queue[tail++] = q;
                        }
                    }
                }
            }
            int tail = 0;
            for (int i = 0; i < length; i++) {
                int p = component[i];
                if (stateOf[p] >= 0) queue[tail++] = p;
            }
            expand(tail);
            // A saturated cut vertex can isolate pockets. Keep each new group connected.
            for (int i = 0; i < length; i++) {
                int p = component[i];
                if (stateOf[p] >= 0) continue;
                stateOf[p] = count;
                sizes[count++] = 1;
                queue[0] = p;
                expand(1);
            }
        }

        private void expand(int tail) {
            int head = 0;
            while (head < tail) {
                int end = tail;
                Arrays.sort(queue, head, end);
                while (head < end) {
                    int p = queue[head++];
                    int s = stateOf[p];
                    for (int q : edges[p]) {
                        if (sizes[s] >= LIMIT) break;
                        if (region[q] != region[p] || stateOf[q] >= 0) continue;
                        stateOf[q] = s;
                        sizes[s]++;
                        queue[tail++] = q;
                    }
                }
            }
        }

        private String nameOf(int s, String[] names) {
            // Port levels and capitals may change during a campaign.
            String best = null;
            int degree = -1;
            for (int p : members[s]) {
                if (names == null || p >= names.length || names[p] == null || edges[p].length <= degree) continue;
                String label = names[p].trim();
                if (label.length() == 0) continue;
                best = label;
                degree = edges[p].length;
            }
            if (best == null) return "第" + (s + 1) + "地区";
            return best.endsWith("地区") ? best : best + "地区";
        }
    }

    public static final int DIRTY_CONTROL = 1, DIRTY_FACTORY = 2, DIRTY_POPULATION = 4,
            DIRTY_RESOURCE = 8, DIRTY_CONSTRUCTION = 16, DIRTY_INFRA = 32,
            DIRTY_SUPPLY = 64, DIRTY_BORDER = 128, DIRTY_ALL = 255;
    public static final int BUILD_CIV = 0, BUILD_MIL = 1, BUILD_DOCK = 2, BUILD_INFRA = 3;

    private static final class NativeReads {
        void industry(int[] row, Province p, int id, int civ) {
            if (p == null || row == null || row.length < 12) return;
            IndustryRules$Site site = IndustryRules.site(id);
            if (site != null) {
                row[3] += site.slots;
                if (site.job != null) row[11]++;
                if (site.factories != null) {
                    int count = site.factories.size();
                    row[4] += count;
                    for (int i = 0; i < count; i++) {
                        Object item = site.factories.get(i);
                        if (item instanceof IndustryRules$Factory) {
                            row[((IndustryRules$Factory) item).military ? 6 : 5]++;
                        }
                    }
                }
            }
            if (civ <= 0 || !NavalDockWorks.atPort(civ, id)) return;
            NavalRules$SavedState ns = NavalRules.state(civ);
            if (ns == null) return;
            row[7] += NavalDockWorks.built(ns, id);
            if (NavalDockWorks.pending(ns, id)) row[11]++;
        }

        int population(Province p) {
            Province_Population data = p == null ? null : p.getPopulationData();
            return data == null ? 0 : data.getPopulation();
        }

        boolean coastal(Province p, int civ) {
            return p.getNeighboringSeaProvincesSize() > 0
                    || (civ > 0 && NavalDockWorks.atPort(civ, p.getProvinceID()));
        }
    }

    private static Game activeGame;
    private static Object mapAnchor;
    private static NativeReads reads;
    private static int[] stateOf, controllerOf, stateMemberController, provinceDirty;
    // Unpublished workspace for one synchronized State refresh.
    private static final int[] scratchSummary = new int[12];
    private static int[] scratchControllers;
    private static int[][] members, summaries;
    private static String[] stateNames;
    private static int[] dirtyQueue, queueIndex, stateDirty;
    private static boolean[] inDirtyQueue, explicitControl;
    private static int queued;
    private static long ownerRevision, syncedRevision, lastFlushProvinceVisits, totalIncrementalFlushes;
    private static long[] civTerritoryRevision;

    static {
        resetSession();
    }

    public static synchronized void resetSession() {
        activeGame = null;
        mapAnchor = null;
        reads = null;
        stateOf = controllerOf = stateMemberController = scratchControllers = provinceDirty = new int[0];
        members = summaries = new int[0][];
        stateNames = new String[0];
        dirtyQueue = queueIndex = stateDirty = new int[0];
        inDirtyQueue = explicitControl = new boolean[0];
        queued = 0;
        ownerRevision = syncedRevision = lastFlushProvinceVisits = totalIncrementalFlushes = 0L;
        civTerritoryRevision = new long[0];
    }

    private static void install(Partition part) {
        resetSession();
        stateOf = part.stateOf;
        members = part.members;
        stateNames = part.stateNames;
        int n = members.length;
        summaries = new int[n][12];
        controllerOf = new int[stateOf.length];
        stateMemberController = new int[stateOf.length];
        provinceDirty = new int[stateOf.length];
        explicitControl = new boolean[stateOf.length];
        dirtyQueue = new int[n];
        queueIndex = new int[n];
        stateDirty = new int[n];
        inDirtyQueue = new boolean[n];
        civTerritoryRevision = new long[stateOf.length + 1];
        int largest = 0;
        for (int s = 0; s < n; s++) {
            summaries[s][0] = members[s].length;
            largest = Math.max(largest, members[s].length);
        }
        scratchControllers = new int[largest];
    }

    public static synchronized int buildFromGraphForTest(int numProvinces, boolean[] sea,
            int[] regionIds, int[][] landAdj, String[] names) {
        install(new Partition(Math.max(0, numProvinces), sea, regionIds, landAdj, names));
        return members.length;
    }

    public static synchronized boolean ensureBuilt(Game game) {
        if (game == null) return false;
        try {
            int n = game.getProvincesSize();
            if (n <= 0) return false;
            Province first = game.getProvince(0);
            if (first == null) return false;
            if (activeGame == game && mapAnchor == first && stateOf.length == n) return true;

            boolean[] excluded = new boolean[n];
            int[] regions = new int[n];
            int[][] land = new int[n][];
            String[] names = new String[n];
            for (int id = 0; id < n; id++) {
                Province p = game.getProvince(id);
                if (p == null) return false;
                excluded[id] = p.getSeaProvince() || p.getWasteland() >= 0;
                if (excluded[id]) continue;
                regions[id] = p.getRegion();
                names[id] = p.getName();
                land[id] = new int[p.getNeighboringProvincesSize()];
                for (int j = 0; j < land[id].length; j++) land[id][j] = p.getNeighboringProvinces(j);
            }
            Partition part = new Partition(n, excluded, regions, land, names);
            NativeReads nativeReads = new NativeReads();
            install(part);
            activeGame = game;
            mapAnchor = first;
            reads = nativeReads;
            // Only now take the initial live snapshot. It is not an incremental flush.
            for (int s = 0; s < members.length; s++) {
                stateDirty[s] = DIRTY_ALL;
                if (!refresh(s, true)) {
                    for (int id : members[s]) provinceDirty[id] = DIRTY_ALL;
                    enqueueState(s);
                }
            }
            return true;
        } catch (Throwable unavailable) {
            resetSession();
            return false;
        }
    }

    public static synchronized int stateCount() {
        return members.length;
    }

    public static synchronized int stateOf(int provId) {
        return provId >= 0 && provId < stateOf.length ? stateOf[provId] : -1;
    }

    public static synchronized String stateName(int stateId) {
        return valid(stateId) ? stateNames[stateId] : "";
    }

    private static boolean valid(int stateId) {
        return stateId >= 0 && stateId < members.length;
    }

    public static synchronized int stateMemberCount(int stateId) {
        return valid(stateId) ? members[stateId].length : 0;
    }

    public static synchronized int readStateMembers(int stateId, int[] outProvs) {
        if (!valid(stateId) || outProvs == null) return 0;
        int n = Math.min(outProvs.length, members[stateId].length);
        System.arraycopy(members[stateId], 0, outProvs, 0, n);
        return n;
    }

    public static synchronized boolean readStateSummary(int stateId, int viewerCiv, int[] out12) {
        if (!valid(stateId) || out12 == null || out12.length < 12) return false;
        System.arraycopy(summaries[stateId], 0, out12, 0, 12);
        int held = 0;
        if (viewerCiv > 0) {
            for (int id : members[stateId]) if (stateMemberController[id] == viewerCiv) held++;
        }
        out12[2] = held * 100 / out12[0];
        return true;
    }

    public static synchronized long ownerRevision() {
        return ownerRevision;
    }

    public static synchronized long civTerritoryRevision(int civId) {
        return civId >= 0 && civId < civTerritoryRevision.length ? civTerritoryRevision[civId] : 0L;
    }

    public static synchronized long lastFlushProvinceVisits() {
        return lastFlushProvinceVisits;
    }

    public static synchronized long totalIncrementalFlushes() {
        return totalIncrementalFlushes;
    }

    private static void bumpTerritory(int civId) {
        if (civId <= 0) return;
        if (civId >= civTerritoryRevision.length) {
            civTerritoryRevision = Arrays.copyOf(civTerritoryRevision,
                    Math.max(civId + 1, civTerritoryRevision.length * 2));
        }
        civTerritoryRevision[civId]++;
    }

    public static synchronized void markProvinceDirty(int provId, int mask) {
        int s = stateOf(provId);
        mask &= DIRTY_ALL;
        if (s < 0 || mask == 0) return;
        if ((mask & DIRTY_CONTROL) != 0) ownerRevision++;
        provinceDirty[provId] |= mask;
        stateDirty[s] |= mask;
        enqueueState(s);
    }

    private static void enqueueState(int s) {
        if (!inDirtyQueue[s]) {
            inDirtyQueue[s] = true;
            queueIndex[s] = queued;
            dirtyQueue[queued++] = s;
        }
    }

    public static synchronized void onControlChanged(int provId, int oldCiv, int newCiv) {
        if (oldCiv < 0 || oldCiv >= 65536 || newCiv < 0 || newCiv >= 65536) return;
        if (provId < 0 || provId >= controllerOf.length) return;
        controllerOf[provId] = newCiv;
        // Excluded provinces still need idempotent reconciliation but have no State to refresh.
        if (stateOf[provId] < 0) return;
        // A callback can arrive before the native owner field is committed.
        explicitControl[provId] = true;
        bumpTerritory(oldCiv);
        if (newCiv != oldCiv) bumpTerritory(newCiv);
        markProvinceDirty(provId, DIRTY_CONTROL | DIRTY_FACTORY | DIRTY_BORDER);
    }

    public static synchronized boolean reconcileControl(int provId, int liveCiv) {
        if (liveCiv < 0 || liveCiv >= 65536) return false;
        if (controllerOf == null || provId < 0 || provId >= controllerOf.length
                || controllerOf[provId] == liveCiv) return false;
        // A new live transfer supersedes even an unflushed callback for this province.
        onControlChanged(provId, controllerOf[provId], liveCiv);
        return true;
    }

    // Swap removal also lets a quick build refresh exactly one State in a busy queue.
    private static boolean popState(int s) {
        if (!inDirtyQueue[s] || !refresh(s, false)) return false;
        int index = queueIndex[s];
        int last = dirtyQueue[--queued];
        dirtyQueue[index] = last;
        queueIndex[last] = index;
        inDirtyQueue[s] = false;
        lastFlushProvinceVisits += members[s].length;
        return true;
    }

    public static synchronized int flushDirty() {
        lastFlushProvinceVisits = 0L;
        int count = 0;
        // Visit each entry once. Failed entries remain queued for the next flush.
        for (int i = queued - 1; i >= 0; i--) {
            if (popState(dirtyQueue[i])) count++;
        }
        if (count > 0) totalIncrementalFlushes++;
        if (queued == 0) syncedRevision = ownerRevision;
        return count;
    }

    public static synchronized int syncIncrementalFromGame(Game game) {
        if (!ensureBuilt(game)) return 0;
        // Control hooks supply the delta, including multiple changes within one turn.
        if (syncedRevision == ownerRevision && queued == 0) {
            lastFlushProvinceVisits = 0L;
            return 0;
        }
        return flushDirty();
    }

    private static boolean refresh(int s, boolean initial) {
        int[] ids = members[s];
        int[] row = scratchSummary;
        int[] controllers = scratchControllers;
        System.arraycopy(summaries[s], 0, row, 0, 12);
        try {
            readSummary(s, initial, row, controllers);
        } catch (Throwable unavailable) {
            // Retry with the original dirty masks and any explicit transfers intact.
            return false;
        }

        // No native reads past this point. Publish the row and its votes together.
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            int civ = controllers[i];
            if (!initial && controllerOf[id] != civ) {
                bumpTerritory(controllerOf[id]);
                bumpTerritory(civ);
            }
            controllerOf[id] = stateMemberController[id] = civ;
        }
        System.arraycopy(row, 0, summaries[s], 0, 12);
        for (int id : ids) {
            provinceDirty[id] = 0;
            explicitControl[id] = false;
        }
        stateDirty[s] = 0;
        return true;
    }

    private static void readSummary(int s, boolean initial, int[] row, int[] controllers) {
        int[] ids = members[s];
        int mask = stateDirty[s];
        boolean industry = (mask & (DIRTY_FACTORY | DIRTY_CONSTRUCTION | DIRTY_CONTROL)) != 0;
        boolean infra = (mask & (DIRTY_INFRA | DIRTY_SUPPLY | DIRTY_CONSTRUCTION)) != 0;
        if (industry) {
            Arrays.fill(row, 3, 8, 0);
            row[11] = 0;
        }
        if ((mask & DIRTY_BORDER) != 0) row[10] = 0;
        long population = 0L;
        double supply = 0.0;
        int primary = 0, most = 0;
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            int civ = controllerOf[id];
            if (activeGame != null) {
                Province p = activeGame.getProvince(id);
                if (p == null) throw new IllegalStateException();
                if (!explicitControl[id] && (initial || (provinceDirty[id] & DIRTY_CONTROL) != 0)) {
                    civ = p.getCivID();
                }
                if (industry) reads.industry(row, p, id, civ);
                if (infra) supply += p.getLevelOfSupply();
                if ((mask & DIRTY_POPULATION) != 0) population += reads.population(p);
                if ((mask & DIRTY_BORDER) != 0 && reads.coastal(p, civ)) row[10] = 1;
            }
            // At most twelve members. Count votes without a map or per-flush scratch objects.
            controllers[i] = civ;
            if (civ > 0) {
                int votes = 1;
                for (int j = 0; j < i; j++) if (controllers[j] == civ) votes++;
                if (votes > most || (votes == most && civ < primary)) {
                    primary = civ;
                    most = votes;
                }
            }
        }
        row[1] = primary;
        if (infra) row[8] = (int) Math.round(supply * 10.0 / ids.length);
        if ((mask & DIRTY_POPULATION) != 0) row[9] = (int) (population / 1000L);
    }

    /** Split factories by positive weight. Equal remainders favor the lower index. */
    public static void allocateFactoriesByWeight(int totalFactories, int[] weights, int[] outAllocated) {
        if (outAllocated == null) return;
        int n = weights == null ? 0 : Math.min(weights.length, outAllocated.length);
        if (weights == outAllocated) weights = Arrays.copyOf(weights, n);
        Arrays.fill(outAllocated, 0);
        if (totalFactories <= 0) return;
        long sum = 0L;
        for (int i = 0; i < n; i++) if (weights[i] > 0) sum += weights[i];
        if (sum == 0L) return;

        int left = totalFactories;
        long[] remainders = new long[n];
        for (int i = 0; i < n; i++) {
            if (weights[i] <= 0) continue;
            long product = (long) totalFactories * weights[i];
            outAllocated[i] = (int) (product / sum);
            remainders[i] = product % sum;
            left -= outAllocated[i];
        }
        if (left == 0) return;

        // Reserve awards above the cutoff before resolving ties in input order.
        Arrays.sort(remainders);
        long cutoff = remainders[n - left];
        int ties = left;
        for (int i = n - 1; i >= 0 && remainders[i] > cutoff; i--) ties--;
        for (int i = 0; i < n; i++) {
            if (weights[i] <= 0) continue;
            long remainder = (long) totalFactories * weights[i] % sum;
            if (remainder > cutoff) outAllocated[i]++;
            else if (remainder == cutoff && ties > 0) {
                outAllocated[i]++;
                ties--;
            }
        }
    }

    public static synchronized int bestSite(int stateId, int civId, int buildKind) {
        if (civId <= 0 || CFG.game == null || stateId < 0 || stateId >= members.length
                || buildKind < BUILD_CIV || buildKind > BUILD_INFRA) return -1;
        int[] ids = members[stateId];
        if (ids == null) return -1;
        int best = -1;
        double bestPrimary = 0, bestSecondary = 0;
        for (int i = 0; i < ids.length && i < 12; i++) {
            int pId = ids[i];
            try {
                Province p = CFG.game.getProvince(pId);
                if (p == null || p.getCivID() != civId || p.getSeaProvince()
                        || p.getWasteland() >= 0) continue;

                // Minimize both keys, then use the province ID for a stable tie-break.
                double primary, secondary;
                if (buildKind == BUILD_CIV || buildKind == BUILD_MIL) {
                    IndustryRules$Site site = IndustryRules.site(pId);
                    if (site == null || site.job != null || site.factories == null) continue;
                    int used = site.factories.size();
                    if (used >= site.slots) continue;
                    primary = used - site.slots;
                    secondary = -p.getLevelOfSupply();
                } else if (buildKind == BUILD_DOCK) {
                    if (!NavalDockWorks.atPort(civId, pId)
                            || NavalDockWorks.pending(NavalRules.state(civId), pId)) continue;
                    primary = NavalDockWorks.built(NavalRules.state(civId), pId);
                    secondary = 0;
                } else {
                    primary = p.getLevelOfSupply();
                    secondary = p.getLevelOfWorkshop();
                }
                if (best < 0 || primary < bestPrimary || (primary == bestPrimary
                        && (secondary < bestSecondary || (secondary == bestSecondary && pId < best)))) {
                    best = pId;
                    bestPrimary = primary;
                    bestSecondary = secondary;
                }
            } catch (Throwable ignored) {
                // Skip this province if its native data is unavailable.
            }
        }
        return best;
    }

    public static synchronized String requestBuild(int stateId, int civId, int buildKind) {
        if (civId <= 0 || CFG.game == null) return "当前国家或游戏无效";
        if (CFG.SPECTATOR_MODE) return "观察者模式下无法建造";
        if (stateId < 0 || stateId >= members.length || members[stateId] == null) return "地区无效";
        if (buildKind < BUILD_CIV || buildKind > BUILD_INFRA) return "建造类型无效";
        int site = bestSite(stateId, civId, buildKind);
        if (site < 0) return buildKind == BUILD_DOCK ? "该地区无可用沿海船坞位" : "该地区暂无可建槽位";

        String result;
        int before;
        try {
            if (buildKind == BUILD_INFRA) {
                Province p = CFG.game.getProvince(site);
                if (p == null) return "无法定位地区基建地块";
                String name = p.getName();
                CFG.game.setActiveProvinceID(site);
                return "已定位地区基建地块：" + (name == null || name.length() == 0 ? String.valueOf(site) : name);
            }
            if (buildKind == BUILD_DOCK) {
                before = NavalDockWorks.built(NavalRules.state(civId), site);
                result = NavalDockWorks.start(civId, site);
            } else {
                before = IndustryRules.site(site).factories.size();
                result = IndustryRules.start(civId, site, buildKind == BUILD_CIV ? 0 : 1, 5);
            }
        } catch (Throwable ignored) {
            if (site >= 0) markProvinceDirty(site, DIRTY_FACTORY | DIRTY_CONSTRUCTION | DIRTY_INFRA);
            return buildKind == BUILD_INFRA ? "无法定位地区基建地块" : "建造请求未能完成";
        }

        // bestSite excluded pending jobs. Check the actual change, not the message.
        boolean mutated;
        try {
            if (buildKind == BUILD_DOCK) {
                NavalRules$SavedState ns = NavalRules.state(civId);
                mutated = NavalDockWorks.pending(ns, site) || NavalDockWorks.built(ns, site) > before;
            } else {
                IndustryRules$Site after = IndustryRules.site(site);
                mutated = after.job != null || after.factories.size() > before;
            }
        } catch (Throwable unavailable) {
            // The request returned but its effect is unknown. Defer the read to a later flush.
            markProvinceDirty(site, DIRTY_FACTORY | DIRTY_CONSTRUCTION | DIRTY_INFRA);
            mutated = false;
        }
        if (mutated) {
            markProvinceDirty(site, DIRTY_FACTORY | DIRTY_CONSTRUCTION | DIRTY_INFRA);
            lastFlushProvinceVisits = 0L;
            if (popState(stateId)) totalIncrementalFlushes++;
            if (queued == 0) syncedRevision = ownerRevision;
        }
        return result == null || result.length() == 0 ? "请查看地块建造状态" : result;
    }
}
