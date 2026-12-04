package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class RosterRegression extends TradeFixture {
    private static final int NATION = 1;
    private static final int LAND = 1;
    private static final int SEA = 2;

    private static Field field(Class<?> owner, String name) throws Exception {
        Field item = owner.getDeclaredField(name);
        item.setAccessible(true);
        return item;
    }

    private static void equal(Object expected, Object actual, String name) {
        if (!expected.equals(actual)) throw new AssertionError(name + ": expected " + expected + ", got " + actual);
    }

    private static void ships(NavalRules.SavedState state, int... expected) {
        if (!Arrays.equals(state.reserve, expected)) {
            throw new AssertionError("Expected fleet " + Arrays.toString(expected) + ", got " + Arrays.toString(state.reserve));
        }
        check(state.fleets.isEmpty(), "opening reserves do not deploy themselves");
    }

    private static Province province(int id, int owner, boolean sea, int troops) throws Exception {
        Province province = allocate(Province.class);
        Save_Provinces_GameData data = allocate(Save_Provinces_GameData.class);
        set(data, "iPort", sea ? 0 : 1);
        set(data, "wastelandLevel", -1);
        List<Province_Army> armies = new ArrayList<>();
        if (owner > 0) {
            Province_Army army = allocate(Province_Army.class);
            set(army, "iCivID", owner);
            set(army, "iArmy", troops);
            armies.add(army);
        }
        set(data, "iCivsSize", armies.size());
        set(data, "lArmies", armies);
        set(province, "saveProvinceData", data);
        set(province, "iProvinceID", id);
        set(province, "seaProvince", sea);
        set(province, "lNeighboringProvinces", Collections.emptyList());
        set(province, "lNeighboringSeaProvinces", Collections.singletonList((short) (sea ? LAND : SEA)));
        set(province, "iNeighboringSeaProvincesSize", 1);
        return province;
    }

    private static Civilization world(String scenario, String tag, boolean internal, int troops) throws Exception {
        Game game = allocate(Game.class);
        Game_Scenarios rows = allocate(Game_Scenarios.class);
        set(rows, "lScenarios_TagsList", Collections.singletonList(scenario));
        set(rows, "isInternal", Collections.singletonList(internal));
        set(game, "gameScenarios", rows);
        set(game, "scenarioID", 0);
        Civilization country = allocate(Civilization.class);
        set(country, "iCivID", NATION);
        set(country, "iNumOfProvinces", 1);
        set(country, "lProvinces", Collections.singletonList(LAND));
        set(country, "lMoveUnits", new ArrayList<>());
        set(country, "lCurrentRegroupArmyLine", new ArrayList<>());
        country.civGameData = allocate(Save_Civ_GameData.class);
        country.civGameData.sCivTag = tag;
        set(country.civGameData, "lRegroupArmy", new ArrayList<>());
        country.civGameData.industry = new IndustryRules.Country();
        set(country.civGameData, "iCapitalProvinceID", LAND);
        set(game, "lCivs", Arrays.asList(null, country));
        set(game, "iCivsSize", 2);
        set(game, "lPlayers", Collections.emptyList());
        set(game, "lProvinces", Arrays.asList(province(0, 0, true, 0), province(LAND, NATION, false, troops), province(SEA, 0, true, 0)));
        set(game, "iProvincesSize", 3);
        CFG.game = game;
        Game_Calendar.TURN_ID = 100;
        field(NavalRules.class, "cachedGame").set(null, game);
        field(NavalRules.class, "provinceZone").set(null, new int[]{-1, -1, 0});
        NavalRules.STATES.clear();
        IndustryRules.reset();
        return country;
    }

    private static void clearSelectedNavy() {
        NavalRules.STATES.clear();
    }

    private static void legacy(String filename) throws Exception {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(filename))) {
            out.writeObject(new IndustryRules.Country());
            IndustryRules.Country explicit = new IndustryRules.Country();
            explicit.persistedNaval = new NavalRules.SavedState();
            out.writeObject(explicit);
        }
    }

    private static int factories(IndustryRules.Country country) {
        int count = 0;
        for (Object entry : country.sites.values()) count += ((IndustryRules.Site) entry).factories.size();
        return count;
    }

    private static void equipment(IndustryRules.Country country, double fuel, double rifles) {
        IndustryRules.Country loaded = Equipment.ensure(NATION);
        check(loaded == country, "loaded equipment belongs to the selected country");
        equal(fuel, loaded.equipmentStock[5], "fuel");
        equal(rifles, loaded.equipmentStock[0], "rifles");
    }

    private static void assertGenuineScenarioData(String authorMain) throws Exception {
        try (ObjectInputStream input = new ObjectInputStream(new FileInputStream(authorMain))) {
            Scenario_GameData scenario = (Scenario_GameData) input.readObject();
            List<?> rows = (List<?>) field(Scenario_GameData.class, "initialCountrySetup").get(scenario);
            int configured = 0;
            int noIndustry = 0;
            int explicitEmpty = 0;
            if (rows != null) for (Object row : rows) {
                if (row == null || ((ScenarioSetup.Data) row).industry == null) {
                    noIndustry++;
                } else {
                    IndustryRules.Country industry = ((ScenarioSetup.Data) row).industry;
                    if (industry.sites.isEmpty()) explicitEmpty++;
                    else configured++;
                }
            }
            System.out.printf("KR author data: industry rows configured=%d absent=%d explicit-empty=%d%n",
                    configured, noIndustry, explicitEmpty);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("make-legacy")) {
            legacy(args[1]);
            return;
        }
        Path workspace = Paths.get(args[1]);
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (proxy, method, values) -> new FileHandle(workspace.resolve(method.getName()).resolve((String) values[0]).toFile()));

        Civilization blank = world("blank", "GER_ZZ", false, 0);
        IndustryRules.apply(null, blank);
        equal(1, NavalRules.countPorts(NATION), "real port in blank scenario");
        NavalRules.SavedState navy = NavalRules.state(NATION);
        equal(0, navy.dockyards, "empty authored scenario has no dockyard");
        ships(navy, 0, 0, 0, 0);
        equipment(blank.civGameData.industry, 0d, 0d);
        equal(0, factories(blank.civGameData.industry), "empty scenario has no factories");
        equal(0d, Works398o.target(blank.civGameData.industry, 0), "no default gear target");
        DivisionRuntime.migrate(NATION);
        DivisionModel.State division = DivisionRuntime.state(NATION);
        check(division.divisions.isEmpty(), "empty map has no divisions after migration");
        field(DivisionRuntime.class, "game").set(null, CFG.game);
        DivisionAi.prepare(NATION);
        for (Object template : division.templates) {
            check(!((DivisionModel.Template) template).name.startsWith("AI·"), "missing AI recipe is empty");
        }

        Civilization original = world("kaissreich", "GER_ZZ", true, 0);
        IndustryRules.apply(null, original);
        navy = NavalRules.state(NATION);
        ships(navy, 75, 22, 8, 31);
        equal(12, navy.dockyards, "KR author navy by scenario");
        equipment(original.civGameData.industry, 0d, 0d);
        equal(4, factories(original.civGameData.industry), "optional KR industrial generation");
        equal(200d, Works398o.target(original.civGameData.industry, 0), "KR equipment policy");
        DivisionModel.State ai = new DivisionModel.State();
        ai.ensureLists();
        original.civGameData.divisionState = ai;
        field(DivisionRuntime.class, "game").set(null, CFG.game);
        int initialTemplates = DivisionRuntime.state(NATION).templates.size();
        DivisionAi.prepare(NATION);
        equal(initialTemplates + 3, ai.templates.size(), "KR AI recipes load from author file");
        check(((DivisionModel.Template) ai.templates.get(initialTemplates)).supportSlots()[0] == 4, "author's logistics support");
        DivisionAi.prepare(NATION);
        equal(initialTemplates + 3, ai.templates.size(), "replayed AI recipes do not multiply templates");
        Class<?> roster = Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioRoster399s");
        equal("AI·炮兵步兵师", method(roster, "aiRefitTemplate").invoke(null), "author-selected AI refit");
        DivisionModel.Division existing = new DivisionModel.Division();
        existing.men = 100;
        DivisionModel.Template source = new DivisionModel.Template();
        Arrays.fill(source.line, -1);
        Arrays.fill(source.line, 0, 4, 0);
        existing.template = source;
        source.name = "AI·炮兵步兵师";
        check(!Ai318.candidate(existing, source), "configured AI template is not refitted");
        source.name = "AI·作者自定义";
        check(Ai318.candidate(existing, source), "same display prefix does not control refit");

        Civilization coastal = world("kaissreich", "NEW_TAG", true, 0);
        IndustryRules.apply(null, coastal);
        navy = NavalRules.state(NATION);
        ships(navy, 2, 0, 0, 1);
        equal(1, navy.dockyards, "explicit opt-in to coastal generation");

        Civilization explicit = world("kaissreich", "GER", true, 0);
        ScenarioSetup.Data opening = new ScenarioSetup.Data();
        opening.industry = new IndustryRules.Country();
        opening.industry.persistedNaval = new NavalRules.SavedState();
        Settings398o.targets(opening.industry, new double[0]);
        IndustryRules.apply(opening, explicit);
        ships(NavalRules.state(NATION), 0, 0, 0, 0);
        equal(0, NavalRules.state(NATION).dockyards, "explicit empty fleet beats same author tag");
        equipment(explicit.civGameData.industry, 0d, 0d);
        equal(0, factories(explicit.civGameData.industry), "explicit empty industry beats optional formula");
        equal(0d, Works398o.target(explicit.civGameData.industry, 0), "explicit empty equipment targets stay empty");

        Civilization unassigned = world("kaissreich", "GER", true, 0);
        ScenarioSetup.Data authoredFactories = new ScenarioSetup.Data();
        authoredFactories.industry = new IndustryRules.Country();
        IndustryRules.Site site = new IndustryRules.Site(LAND, NATION);
        site.factories.add(new IndustryRules.Factory(true));
        authoredFactories.industry.sites.put(LAND, site);
        IndustryRules.apply(authoredFactories, unassigned);
        equipment(unassigned.civGameData.industry, 0d, 0d);
        equal(1, factories(unassigned.civGameData.industry), "explicit unassigned factory count is preserved");
        check(unassigned.civGameData.industry.opening398o, "author's unassigned factory uses opening production planning");

        Civilization local = world("kaissreich", "GER", false, 0);
        IndustryRules.apply(null, local);
        ships(NavalRules.state(NATION), 0, 0, 0, 0);
        equipment(local.civGameData.industry, 0d, 0d);
        equal(0, factories(local.civGameData.industry), "same-named local blank rows beat bundled scenario");
        equal(0d, Works398o.target(local.civGameData.industry, 0), "explicit local gear policy is empty");
        check(method(roster, "aiRefitTemplate").invoke(null) == null, "same-named blank scenario has no refit choice");

        Civilization saved = world("kaissreich", "GER", true, 0);
        CFG.game.campaignIdentity399s = new CampaignIdentity399s.Identity("Earth/", "kaissreich",
                CampaignIdentity399s.LOCAL, 19360101, true);
        equal(0d, Works398o.target(saved.civGameData.industry, 0), "restored local campaign selects its own empty policy");
        check(method(roster, "aiRefitTemplate").invoke(null) == null, "restored local campaign does not use visible bookmark policy");
        try (ObjectInputStream input = new ObjectInputStream(new FileInputStream(args[2]))) {
            for (int old = 0; old < 2; old++) {
                saved.civGameData.industry = (IndustryRules.Country) input.readObject();
                clearSelectedNavy();
                IndustryRules.reset();
                ships(NavalRules.state(NATION), 0, 0, 0, 0);
                equal(0, NavalRules.state(NATION).dockyards, "legacy save keeps no ships even with a matching author tag");
                equipment(saved.civGameData.industry, 0d, 0d);
                equal(0, factories(saved.civGameData.industry), "legacy empty industry retained");
            }
        }
        assertGenuineScenarioData(args[3]);
        System.out.println("PASS empty/selected/global-shadow/local/explicit and genuine legacy roster states");
    }
}
