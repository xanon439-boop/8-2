package age.of.civilizations2.jakowski.lukasz;

import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class OpeningEconomy399s6 {
    private OpeningEconomy399s6() {}

    static void resetSlotBaselines(IndustryRules$Country country) {
        if (country.sites == null) return;
        for (Object value : country.sites.values()) {
            if (value instanceof IndustryRules$Site) ((IndustryRules$Site) value).slotBase292 = 0;
        }
    }

    static void initializeOpeningSlots(Game game) {
        for (int id = 1; id < game.getCivsSize(); id++) {
            Civilization civ = game.getCiv(id);
            if (civ == null || civ.civGameData == null) continue;
            IndustryRules$Country country = civ.civGameData.industry;
            if (country == null || country.sites == null) continue;
            for (Object value : country.sites.values()) {
                if (!(value instanceof IndustryRules$Site)) continue;
                IndustryRules$Site site = (IndustryRules$Site) value;
                if (site.slotBase292 != 0 || site.province < 0 || site.province >= game.getProvincesSize()) continue;
                Province province = game.getProvince(site.province);
                if (province != null && province.getCivID() == id) site.slotBase292 = SlotRules292.target(site.province, id);
            }
        }
    }

    static void receiveOverrides(Game game) {
        if (game.resourceDeposits == null && hasOverrides(game)) {
            game.resourceDeposits = new LinkedHashMap<>();
            game.resourceRestorePending = true;
        }
    }

    static String openingSignature(Game game, String signature, Scenario_GameData scenario) {
        if ((signature == null || signature.isEmpty()) && scenario.resourceEdits148 != null
                && !scenario.resourceEdits148.isEmpty()) {
            ResourceDeposits$Survey survey = ResourceDeposits.readSurvey(scenario);
            if (survey == null || survey.shape == null || !survey.shape.equals(ResourceDeposits.stableGeometry(game))) {
                return null;
            }
        }
        return ScenarioMapFiles.resourceSignature(game, signature);
    }

    static boolean matchesOpeningSignature(Game game) {
        String signature = game.resourceMapSignature;
        String map = ResourceDeposits.mapKey(game);
        if (signature == null || map == null || !signature.startsWith(map + ":shape-")) return false;
        String shape = ResourceDeposits.stableGeometry(game);
        if (shape == null) return false;
        int records = signature.indexOf('|');
        String header = records < 0 ? signature : signature.substring(0, records);
        return header.equals(map + ":shape-" + shape);
    }

    static boolean hasOverrides(Game game) {
        return game.resourceEdits148 != null && !game.resourceEdits148.isEmpty();
    }

    @SuppressWarnings("unchecked")
    static void install(Game game, Map<Integer, int[]> base, Map<Integer, int[]> overrides) {
        game.resourceDeposits = base;
        game.resourceEdits148 = overrides;
        ResourceDeposits$Survey survey = ResourceDeposits.survey(game);
        survey.shapes.clear();
        survey.shape = hasOverrides(game) ? ResourceDeposits.stableGeometry(game) : null;
        if (survey.shape != null) {
            for (Object key : game.resourceEdits148.keySet()) {
                Integer id = (Integer) key;
                survey.shapes.put(id, ResourceDeposits.depositShape(game, id));
            }
        }
    }

    static ResourceDeposits$Survey surveyForCapture(Game game) {
        return game.resourceRestorePending || hasOverrides(game) ? ResourceDeposits.survey(game) : null;
    }

    @SuppressWarnings("unchecked")
    static Set<Integer> signedProvinces(Game game) {
        Set<Integer> ids = new LinkedHashSet<>(game.resourceDeposits.keySet());
        if (hasOverrides(game)) ids.addAll(game.resourceEdits148.keySet());
        return ids;
    }

    @SuppressWarnings("unchecked")
    static Map<Integer, int[]> activeDeposits(Game game) {
        Map<Integer, int[]> base = game.resourceDeposits;
        if (!hasOverrides(game)) return base;
        if (ResourceDeposits.previewGame.get() != game || ResourceDeposits.previewRevision != ResourceDeposits.revision) {
            ResourceDeposits.preview = ResourceDeposits.applyOverrides(new LinkedHashMap<>(base),
                    ResourceDeposits.copyOverrides(game, game.resourceEdits148));
            ResourceDeposits.previewGame = new WeakReference<>(game);
            ResourceDeposits.previewRevision = ResourceDeposits.revision;
        }
        return ResourceDeposits.preview;
    }

    @SuppressWarnings("unchecked")
    static Map<Integer, int[]> editableDeposits(Game game) {
        return new LinkedHashMap<>(ResourceDeposits.data(game));
    }

    @SuppressWarnings("unchecked")
    static void storeEdits(Game game, Map<Integer, int[]> desired) {
        Map<Integer, int[]> base = game.resourceDeposits;
        Map<Integer, int[]> current = ResourceDeposits.data(game);
        Map<Integer, int[]> previous = game.resourceEdits148;
        Set<Integer> ids = new LinkedHashSet<>(desired.keySet());
        ids.addAll(current.keySet());
        if (previous != null) ids.addAll(previous.keySet());
        Map<Integer, int[]> overrides = new LinkedHashMap<>();
        for (int id : ids) {
            int[] wanted = desired.get(id);
            int[] original = base == null ? null : base.get(id);
            int[] before = current.get(id);
            int[] oldOverride = previous == null ? null : previous.get(id);
            int[] row = oldOverride == null ? new int[ResourceDeposits.TYPES] : oldOverride.clone();
            boolean hasValue = false;
            for (int raw = 0; raw < row.length; raw++) {
                int next = Math.min(ResourceDeposits.MAX, Math.max(0, ResourceDeposits.at(wanted, raw)));
                if (next != ResourceDeposits.at(before, raw)) {
                    row[raw] = next == ResourceDeposits.at(original, raw) ? 0 : ResourceDeposits.override(next);
                }
                hasValue |= row[raw] != 0;
            }
            if (hasValue) overrides.put(id, row);
        }
        if (base == null) base = new LinkedHashMap<>();
        install(game, base, overrides);
    }
}
