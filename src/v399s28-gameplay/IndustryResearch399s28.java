package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Per-project percentage points. The cached bonus lives only in Research.State's transient array. */
final class IndustryResearch399s28 {
    private static final String KR = "map/Earth/scenarios/kaissreich/kaissreich";
    private static final int INDUSTRY = 4;
    private static volatile Map<Research$Project, Integer> points;

    private IndustryResearch399s28() {}

    static void clear() {
        points = null;
    }

    private static List<?> defaults() {
        if (Gdx.files == null) return Collections.emptyList();
        try {
            FileHandle file = Gdx.files.internal("frontline/research.json");
            if (file != null && file.exists()) {
                Object raw = PolicyFixes.parse(file.readString("UTF-8"));
                if (raw instanceof Map) {
                    Object projects = ((Map<?, ?>) raw).get("projects");
                    if (projects instanceof List) return (List<?>) projects;
                }
            }
        } catch (RuntimeException ignored) {
            // Optional defaults must never clear a valid scenario or replace its tree.
        }
        return Collections.emptyList();
    }

    private static void read(List<?> rows, Map<Research$Project, Integer> data) {
        for (int i = 0; i < rows.size(); i++) {
            Object row = rows.get(i);
            if (!(row instanceof Map)) continue;
            Map<?, ?> fields = (Map<?, ?>) row;
            Object id = fields.get("id");
            Object value = fields.get("efficiencyCap");
            if (!(id instanceof String) || !(value instanceof Number)
                    || !"industry".equals(fields.get("effect"))) continue;
            Research$Project project = (Research$Project) Research.catalog.get(id);
            if (project == null || project.kind != INDUSTRY) continue;
            double n = ((Number) value).doubleValue();
            if (n >= 0 && n <= 40 && n == (int) n) data.put(project, (int) n);
        }
    }

    static void configure(List<?> projects, String base, int origin) {
        Map<Research$Project, Integer> data = new IdentityHashMap<>();
        // Built-in KR alone can inherit missing fields from the shared catalog.
        // Match installed projects only. Never import projects or dependency links.
        if (origin == CampaignIdentity399s.INTERNAL && KR.equals(base)) read(defaults(), data);
        read(projects, data);
        points = data;
    }

    static void add(double[] bonuses, Research$Project project) {
        if (project.kind != INDUSTRY) return;
        Map<Research$Project, Integer> data = points;
        Integer n = data == null ? null : data.get(project);
        if (n != null) bonuses[Research.effects.length] += n;
    }

    static double cap(int civ) {
        // Keep the original limit on maps without this rule. The underlying catalog
        // is reset when the scenario changes. A preview must not instantiate a state.
        if (points == null && Gdx.files != null && CFG.game != null) Research.load();
        Map<Research$Project, Integer> data = points;
        if (data == null || data.isEmpty()) return 1.0;
        if (CFG.game == null || civ <= 0 || civ >= CFG.game.getCivsSize()) return .60;
        Research$State state = CFG.game.getCiv(civ).civGameData.researchProjects;
        if (state == null || state.done == null) return .60;
        return Math.min(100.0, 60.0 + Research.bonus(state, Research.effects.length)) / 100.0;
    }

    static String summary(Research$Project project, String normal) {
        Map<Research$Project, Integer> data = points;
        Integer n = data == null ? null : data.get(project);
        if (n == null) return normal;
        return project.year + " · 产出+" + (int) project.bonus + "% 上限+" + n + "%";
    }
}
