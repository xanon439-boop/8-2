package age.of.civilizations2.jakowski.lukasz;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class ResourceMigration399s {
    private static final String LEGACY_MAP = "Earth:4397";
    private static final String EXPANDED_MAP = "Earth:6596";
    private static final String LEGACY_SHAPE = "334f2fdc239896c8";
    private static final String EXPANDED_SHAPE = "afe27708bf02fd6";
    private static final String SHAPE = ":shape-";
    private static volatile Check last;
    private static volatile long checkRevision;

    private ResourceMigration399s() {}

    static void invalidate() {
        ++checkRevision;
        last = null;
    }

    static void reviewChanged() {
        invalidate();
        ResourceDeposits.previewRevision = Long.MIN_VALUE;
        CampaignTrade.invalidatePreview();
    }

    static boolean ready(Game game) {
        AoCMap map = CFG.map;
        return map != null && game.getProvincesSize() > 0
                && !game.isProvinceLoading() && !game.isProvinceLoading2.get();
    }

    static boolean restore(Game game) {
        Check check = check(game);
        if (check == null || check.deposits == null || check.remaining != 0) return false;
        ResourceDeposits$Survey survey = ResourceDeposits.survey(game);
        if (hasReviewNotes(survey)) return false;
        game.resourceDeposits = check.deposits;
        game.resourceEdits148 = null;
        game.resourceMapSignature = null;
        game.resourceRestorePending = false;
        game.resourceReviewRequired = false;
        survey.shape = null;
        survey.shapes.clear();
        ++ResourceDeposits.revision;
        CampaignTrade.invalidatePreview();
        return true;
    }

    static Map<Integer, int[]> preview(Game game, Map<Integer, int[]> nativePreview) {
        Check check = check(game);
        if (check == null || check.deposits == null || hasImported(ResourceDeposits.survey(game))) return nativePreview;
        return new LinkedHashMap<>(check.deposits);
    }

    static String reviewMessage(Game game) {
        Check check = check(game);
        if (check != null && check.deposits != null && check.accepted > 0) {
            if (check.remaining == 0) return "资源已显示 " + check.accepted + " 条已核实记录 · 已保留原审核记录";
            return "资源已显示 " + check.accepted + " 条已核实记录，另有 " + check.remaining + " 条待审核 · 原表已保留";
        }
        return "资源暂未导入 · 地图布局不匹配 · 原表已保留";
    }

    static boolean suggested(Game game, int oldId, int reviewRow) {
        Check check = check(game);
        if (check == null || check.deposits == null) return false;
        return (reviewRow < 0 ? check.verifiedEdits : check.verifiedRows).contains(oldId);
    }

    static boolean hasReviewNotes(Game game) {
        return hasReviewNotes(ResourceDeposits.survey(game));
    }

    private static Check check(Game game) {
        String signature = game.resourceMapSignature;
        if (signature == null || game.resourceDeposits == null || !ready(game)) return null;
        AoCMap map = CFG.map;
        if (map == null) return null;
        int mapId = map.getActiveMapID();
        int provinceCount = game.getProvincesSize();
        long revision = ResourceDeposits.revision;
        long layout = checkRevision;
        Check previous = last;
        if (previous != null && previous.matches(game, map, mapId, provinceCount, revision, layout)) return previous;
        String liveMap = ResourceDeposits.mapKey(game);
        if (liveMap == null) return null;
        Check found = new Check(game, map, mapId, provinceCount, revision, layout);
        int split = signature.indexOf('|');
        String sourceKey = split < 0 ? signature : signature.substring(0, split);
        int shapeAt = sourceKey.lastIndexOf(SHAPE);
        if (shapeAt >= 0) {
            String sourceMap = sourceKey.substring(0, shapeAt);
            String sourceShape = sourceKey.substring(shapeAt + SHAPE.length());
            boolean sameMap = liveMap.equals(sourceMap);
            boolean expanding = sourceMap.equals(LEGACY_MAP) && sourceShape.equals(LEGACY_SHAPE) && liveMap.equals(EXPANDED_MAP);
            boolean shrinking = sourceMap.equals(EXPANDED_MAP) && sourceShape.equals(EXPANDED_SHAPE) && liveMap.equals(LEGACY_MAP);
            if (validShape(sourceShape) && (sameMap || expanding || shrinking)) {
                String liveShape = ResourceDeposits.stableGeometry(game);
                if (liveShape == null) return null;
                boolean pair = expanding && EXPANDED_SHAPE.equals(liveShape) || shrinking && LEGACY_SHAPE.equals(liveShape);
                ResourceDeposits$Survey survey = ResourceDeposits.survey(game);
                if ((sameMap || pair) && !hasImported(survey)) {
                    found.classify(game, signature, sourceShape, liveShape, expanding, pair, survey);
                }
            }
        }
        if (revision != ResourceDeposits.revision || layout != checkRevision) return null;
        last = found;
        if (found.accepted != 0 || previous != null && previous.accepted != 0) {
            ResourceDeposits.previewRevision = Long.MIN_VALUE;
            CampaignTrade.invalidatePreview();
        }
        return found;
    }

    private static boolean hasImported(ResourceDeposits$Survey survey) {
        return survey.imported != null || survey.importShape != null
                || survey.pendingImports != null && !survey.pendingImports.isEmpty();
    }

    private static boolean hasReviewNotes(ResourceDeposits$Survey survey) {
        return hasImported(survey) || survey.discarded != null && !survey.discarded.isEmpty()
                || !survey.pairs.isEmpty();
    }

    private static boolean alreadyReviewed(ResourceDeposits$Survey survey, int row, int[] amounts, String signature) {
        return survey.pairs.containsKey(row)
                || survey.discarded != null && !survey.discarded.isEmpty()
                && survey.discarded.contains(signature + ":" + row + ":" + Arrays.toString(amounts));
    }

    static Map<Integer, String> savedShapes(String signature) {
        Map<Integer, String> shapes = new LinkedHashMap<>();
        int split = signature.indexOf('|');
        if (split < 0) return shapes;
        for (String row : signature.substring(split + 1).split(",")) {
            int divider = row.indexOf(':');
            if (divider <= 0) continue;
            String number = row.substring(0, divider);
            int id = provinceNumber(number);
            if (id < 0) continue;
            String shape = row.substring(divider + 1);
            shapes.put(id, !shapes.containsKey(id) && validShape(shape) ? shape : "");
        }
        return shapes;
    }

    private static int provinceNumber(String value) {
        if (value.length() > 10) return -1;
        long number = 0;
        for (int i = 0; i < value.length(); ++i) {
            char digit = value.charAt(i);
            if (digit < '0' || digit > '9') return -1;
            number = number * 10 + (digit - '0');
        }
        return number <= Integer.MAX_VALUE ? (int) number : -1;
    }

    private static boolean validShape(String shape) {
        if (shape == null || shape.isEmpty() || shape.length() > 16) return false;
        for (int i = 0; i < shape.length(); ++i) {
            char digit = shape.charAt(i);
            if ((digit < '0' || digit > '9') && (digit < 'a' || digit > 'f')) return false;
        }
        return true;
    }

    private static boolean verified(Game game, int id, String from, boolean pair, boolean expanding) {
        if (!validShape(from) || pair && id >= 4397) return false;
        String current = ResourceDeposits.depositShape(game, id);
        if (from.equals(current)) return true;
        if (!pair) return false;
        int index = Arrays.binarySearch(EarthResourcePairs399s.IDS, id);
        if (index < 0) return false;
        String[] before = expanding ? EarthResourcePairs399s.LEGACY : EarthResourcePairs399s.EXPANDED;
        String[] after = expanding ? EarthResourcePairs399s.EXPANDED : EarthResourcePairs399s.LEGACY;
        return from.equals(before[index]) && after[index].equals(current);
    }

    private static final class Check {
        final WeakReference<Game> game;
        final WeakReference<AoCMap> map;
        final int mapId;
        final int provinceCount;
        final long revision;
        final long layout;
        Map<Integer, int[]> deposits;
        Set<Integer> verifiedRows;
        Set<Integer> verifiedEdits;
        int accepted;
        int remaining;

        Check(Game game, AoCMap map, int mapId, int provinceCount, long revision, long layout) {
            this.game = new WeakReference<>(game);
            this.map = new WeakReference<>(map);
            this.mapId = mapId;
            this.provinceCount = provinceCount;
            this.revision = revision;
            this.layout = layout;
        }

        boolean matches(Game game, AoCMap map, int mapId, int provinceCount, long revision, long layout) {
            return this.game.get() == game && this.map.get() == map && this.mapId == mapId
                    && this.provinceCount == provinceCount && this.revision == revision && this.layout == layout;
        }

        void classify(Game game, String signature, String sourceShape, String liveShape, boolean expanding,
                      boolean pair, ResourceDeposits$Survey survey) {
            Map<Integer, String> shapes = savedShapes(signature);
            Map<Integer, int[]> rows = new LinkedHashMap<>();
            Map<Integer, int[]> edits = new LinkedHashMap<>();
            boolean exact = !pair && sourceShape.equals(liveShape);
            Map<?, ?> rawRows = game.resourceDeposits;
            Map<?, ?> rawEdits = game.resourceEdits148;
            for (Map.Entry<?, ?> entry : rawRows.entrySet()) {
                int id = editableId(game, entry.getKey());
                int[] values = values(entry.getValue(), false);
                if (id < 0 || values == null || alreadyReviewed(survey, id, values, signature)
                        || !exact && !verified(game, id, shapes.get(id), pair, expanding)) {
                    ++remaining;
                    continue;
                }
                rows.put(id, values);
                ++accepted;
            }
            if (rawEdits != null) {
                for (Map.Entry<?, ?> entry : rawEdits.entrySet()) {
                    int id = editableId(game, entry.getKey());
                    int[] values = values(entry.getValue(), true);
                    Object storedShape = survey.shapes.get(id);
                    String oldEditShape = storedShape instanceof String ? (String) storedShape : null;
                    if (id < 0 || values == null || alreadyReviewed(survey, ~id, values, signature)
                            || !liveShape.equals(survey.shape)
                            && !verified(game, id, oldEditShape, pair && sourceShape.equals(survey.shape), expanding)) {
                        ++remaining;
                        continue;
                    }
                    edits.put(id, values);
                    ++accepted;
                }
            }
            // Raw and review data remain intact until every row and edit has a verified position.
            verifiedRows = rows.keySet();
            verifiedEdits = edits.keySet();
            deposits = new LinkedHashMap<>(rows);
            ResourceDeposits.applyOverrides(deposits, edits);
        }

        private static int editableId(Game game, Object key) {
            if (!(key instanceof Integer)) return -1;
            int id = (Integer) key;
            return id >= 0 && id < game.getProvincesSize() && ResourceDeposits.editable(game, id) ? id : -1;
        }

        private static int[] values(Object raw, boolean override) {
            if (!(raw instanceof int[])) return null;
            int[] row = Res322.pad((int[]) raw);
            if (row.length != 6) return null;
            int minimum = override ? -100001 : 0;
            for (int amount : row) {
                if (amount < minimum || amount > 100000) return null;
            }
            return row.clone();
        }
    }
}
