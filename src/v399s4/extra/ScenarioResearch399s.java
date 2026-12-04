package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class ScenarioResearch399s {
    private static final String RESEARCH = "_RESEARCH.json";
    private static final String COMPAT = "_COMPAT.json";
    private static Source cached;
    private static volatile Set<String> retired = Collections.emptySet();
    private static volatile Set<String> legacyReactorProjects = Collections.emptySet();
    private static Map<String, String> legacyPrerequisites = Collections.emptyMap();

    private ScenarioResearch399s() {}

    static synchronized void load() {
        Source source = new Source(CFG.game);
        if (source.matches(cached)) return;
        reset();
        cached = source;
        ResearchSettlement.catalogRevision++;
        if (source.base == null || source.origin == CampaignIdentity399s.UNKNOWN) return;
        try {
            Map<?, ?> data = read(source.file(RESEARCH));
            List<?> projects = data.isEmpty() ? Collections.emptyList() : list(data, "projects");
            Set<String> legacy = new HashSet<>();
            if (data.containsKey("legacyReactorProjects")) {
                for (Object item : list(data, "legacyReactorProjects")) legacy.add(projectId(item));
            }
            if (data.containsKey("legacyResearchPrerequisites")) {
                Object table = data.get("legacyResearchPrerequisites");
                if (!(table instanceof Map)) throw new IllegalArgumentException("旧科研前置表须为对象");
                Map<String, String> links = new HashMap<>();
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) table).entrySet()) {
                    links.put(projectId(entry.getKey()), projectId(entry.getValue()));
                }
                legacyPrerequisites = links;
            }
            Research.install(projects);
            ResearchSettlement.configureAhead(projects);
            legacyReactorProjects = legacy;
        } catch (RuntimeException failure) {
            clearProjects();
            CatalogFilesAuthority.report(RESEARCH, source.file(RESEARCH), failure);
        }
        try {
            Map<?, ?> data = read(source.file(COMPAT));
            if (!data.containsKey("retiredResearch")) return;
            Set<String> ids = new HashSet<>();
            for (Object row : list(data, "retiredResearch")) {
                if (!(row instanceof Map)) throw new IllegalArgumentException("退休科研须为对象");
                ids.add(projectId(((Map<?, ?>) row).get("id")));
            }
            retired = ids;
        } catch (RuntimeException failure) {
            CatalogFilesAuthority.report(COMPAT, source.file(COMPAT), failure);
        }
    }

    static synchronized void reset() {
        cached = null;
        retired = Collections.emptySet();
        clearProjects();
    }

    private static void clearProjects() {
        legacyReactorProjects = Collections.emptySet();
        legacyPrerequisites = Collections.emptyMap();
        Research.catalog.clear();
        Research.branches.clear();
        synchronized (CatalogFilesAuthority.class) {
            CatalogFilesAuthority.clearLegacyResearch();
        }
        ResearchSettlement.configureAhead(Collections.emptyList());
    }

    static void beforeBonus(Research$State state) {
        int revision = ResearchSettlement.catalogRevision;
        if (state.catalog399s != revision) {
            state.catalog399s = revision;
            state.bonuses = null;
        }
    }

    static boolean missingLegacy(Object id) {
        return retired.contains(id) && !Research.catalog.containsKey(id);
    }

    @SuppressWarnings("unchecked")
    static List<?> migratePrerequisites(List<?> original, List<?> combined, Set<?> ids, Map<?, ?> scripted) {
        for (int i = original.size(); i < combined.size(); i++) {
            Map<String, Object> project = (Map<String, Object>) combined.get(i);
            String id = (String) project.get("id");
            String previous = legacyPrerequisites.get(id);
            if (previous == null || !ids.contains(previous)) continue;
            Object declared = project.get("prereq");
            if (declared == null || declared instanceof List && ((List<?>) declared).isEmpty()
                    && GuardResearch398n.legacyAuto(id, (Map<?, ?>) scripted.get(id))) {
                project.put("prereq", Collections.singletonList(previous));
            }
        }
        return combined.size() == original.size() ? original : combined;
    }

    static boolean reactorUnlocked(Research$State state) {
        if (state == null || state.done == null) return false;
        for (Object id : state.done) {
            Research$Project project = (Research$Project) Research.catalog.get(id);
            if (project != null && "reactor".equals(Research.effects[project.kind])) return true;
            if (legacyReactorProjects.contains(id)
                    && (state.reactorAppliedAlias != null || (project == null && state.reactorCatalogMigrated))) {
                return true;
            }
        }
        return false;
    }

    private static List<?> list(Map<?, ?> config, String name) {
        Object value = config.get(name);
        if (!(value instanceof List)) throw new IllegalArgumentException(name + " 须为数组");
        return (List<?>) value;
    }

    private static String projectId(Object value) {
        if (!(value instanceof String) || !((String) value).matches("[A-Za-z0-9_-]{1,48}")) {
            throw new IllegalArgumentException("科研编号无效 " + value);
        }
        return (String) value;
    }

    private static Map<?, ?> read(FileHandle file) {
        if (file == null || !file.exists()) return Collections.emptyMap();
        if (file.isDirectory()) throw new IllegalArgumentException("科研配置路径须为文件");
        Object value = PolicyFixes.parse(file.readString("UTF-8"));
        if (!(value instanceof Map)) throw new IllegalArgumentException("科研配置须为对象");
        return (Map<?, ?>) value;
    }

    private static final class Source {
        final Files files = Gdx.files;
        final String base;
        final int origin;
        final long researchModified;
        final long researchLength;
        final long compatModified;
        final long compatLength;

        Source(Game game) {
            String map = CFG.map == null ? null : CFG.map.getFile_ActiveMap_Path();
            String tag = null;
            int scope = CampaignIdentity399s.UNKNOWN;
            if (game != null && game.campaignIdentity399s != null && game.campaignIdentity399s.restored
                    && game.campaignIdentity399s.map.equals(map)) {
                tag = game.campaignIdentity399s.tag;
                scope = game.campaignIdentity399s.source;
            } else if (game != null) {
                Game_Scenarios rows = game.getGameScenarios();
                int row = game.getScenarioID();
                if (rows != null && row >= 0 && row < rows.lScenarios_TagsList.size()) {
                    tag = rows.getScenarioTag(row);
                    scope = rows.getScenarioIsInternal(row) ? CampaignIdentity399s.INTERNAL : CampaignIdentity399s.LOCAL;
                }
            }
            base = map == null || !ScenarioIndex399s.isTag(tag) ? null : "map/" + map + "scenarios/" + tag + "/" + tag;
            origin = scope;
            FileHandle research = origin == CampaignIdentity399s.LOCAL ? file(RESEARCH) : null;
            FileHandle compat = origin == CampaignIdentity399s.LOCAL ? file(COMPAT) : null;
            researchModified = research == null ? 0 : research.lastModified();
            researchLength = research == null ? 0 : research.length();
            compatModified = compat == null ? 0 : compat.lastModified();
            compatLength = compat == null ? 0 : compat.length();
        }

        FileHandle file(String suffix) {
            if (base == null || files == null) return null;
            if (origin == CampaignIdentity399s.INTERNAL) return files.internal(base + suffix);
            if (origin == CampaignIdentity399s.LOCAL && CFG.readLocalFiles()) return files.local(base + suffix);
            return null;
        }

        boolean matches(Source other) {
            return other != null && files == other.files && Objects.equals(base, other.base) && origin == other.origin
                    && researchModified == other.researchModified && researchLength == other.researchLength
                    && compatModified == other.compatModified && compatLength == other.compatLength;
        }
    }
}
