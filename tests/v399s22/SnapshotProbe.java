package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.AbstractList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Collections;

// Headless game pointer only. Game, provinces, countries, industry, armies and snapshot
// are the converted DEX classes. Compile this probe separately from the menu probes.
class CFG {
    static Game game;
    static void exceptionStack(Throwable t) { throw new AssertionError("unexpected exception", t); }
}

public final class SnapshotProbe {
    // Build a tiny saved world without executing asset-loading or game-start constructors.
    private static <T> T blank(Class<T> type) throws Exception {
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object u = f.get(null);
        return type.cast(u.getClass().getMethod("allocateInstance", Class.class).invoke(u, type));
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Civilization country(int id, String name, Integer... provinces) throws Exception {
        Civilization civ = blank(Civilization.class);
        set(civ, "iCivID", id);
        set(civ, "iNumOfProvinces", provinces.length);
        set(civ, "lProvinces", Arrays.asList(provinces));
        civ.civGameData = blank(Save_Civ_GameData.class);
        civ.civGameData.sCivName = name;
        return civ;
    }

    private static IndustryRules.Site site(int province, int controller, IndustryRules.Factory... factories)
            throws Exception {
        IndustryRules.Site s = blank(IndustryRules.Site.class);
        s.controller = controller;
        s.province = province;
        s.factories = Arrays.asList(factories);
        IndustryRules.INDEX.put(province, s);
        return s;
    }

    private static Province province(int civ) throws Exception {
        Province p = blank(Province.class);
        p.saveProvinceData = blank(Save_Provinces_GameData.class);
        Province_Army a = blank(Province_Army.class);
        set(a, "iCivID", civ);
        p.saveProvinceData.lArmies = Collections.singletonList(a);
        return p;
    }

    private static int selected, reads;

    private static CountryData399s22 read(int id) {
        selected = id;
        reads = 0;
        CountryData399s22 row = CountryData399s22.read(id);
        if (row != null) assert row.id == id && reads == 1;
        return row;
    }

    private static void army(CountryData399s22 row, int staffing, int equipped, int supplied,
                             int reserve, int bottleneck) {
        assert row.staffing == staffing : row.staffing;
        assert row.equipped == equipped : row.equipped;
        assert row.supplied == supplied : row.supplied;
        assert row.reserve == reserve : row.reserve;
        assert row.bottleneck == bottleneck : row.bottleneck;
    }

    private static CountryData399s22 first() {
        return read(4);
    }

    private static void politics(Save_Civ_GameData d) {
        PartyPolitics.State p = d.partyPolitics184 = new PartyPolitics.State(
                new String[]{"banned", "small", "gov", "rival"}, new int[]{370, 150, 260, 220});
        p.incumbent = "gov";
        p.banned = Collections.singleton("banned");
        CountryData399s22 r = first();
        assert r.government == 260 && r.opposition == 220;
        assert p.shares[0] == 370 && p.banned.contains("banned") && p.validatedCatalog == null;
        p.shares[1]--;
        assert first().government == -1 && p.shares[1] == 149;
        p.shares[1] = -1;
        p.shares[3] = 371;
        assert first().opposition == -1;
        p.shares[1] = 150;
        p.shares[3] = 220;
        p.incumbent = "unknown";
        assert first().government == -1 && "unknown".equals(p.incumbent);
        p.incumbent = "gov";
        p.banned = new HashSet<String>(Arrays.asList("banned", "small", "rival"));
        CountryData399s22 alone = first();
        assert alone.government == 260 && alone.opposition == -1 && r.opposition == 220;
    }

    private static void regions(Civilization civ) throws Exception {
        Province a = CFG.game.getProvince(0), b = CFG.game.getProvince(1);
        set(a, "sProvinceName", "  北\n港 ");
        set(b, "sProvinceName", "南岸");
        Save_Provinces_GameData x = a.saveProvinceData, y = b.saveProvinceData;
        x.fHappiness = .375f;
        y.fHappiness = .5f;
        x.fRevolutionaryRisk = .05f;
        y.fRevolutionaryRisk = .725f;
        set(x.oPopulation = blank(Province_Population.class), "iPopulation", 700000000);
        set(y.oPopulation = blank(Province_Population.class), "iPopulation", 2100000000);
        // Province 2 has changed hands but remains on this country's list.
        set(civ, "lProvinces", Arrays.asList(0, 1, 2));
        set(civ, "iNumOfProvinces", 3);
        CountryData399s22 r = first();
        assert r.unhappyAreas == 1 && r.unhappyShare == 250;
        assert r.lowestHappiness == 375 && "北 港".equals(r.unhappyPlace);
        assert r.peakRisk == 725 && "南岸".equals(r.riskPlace);
        assert "  北\n港 ".equals(a.getName()) && civ.getNumOfProvinces() == 3;
        y.oPopulation = null;
        y.fRevolutionaryRisk = Float.NaN;
        CountryData399s22 partial = first();
        assert partial.unhappyAreas == 1 && partial.unhappyShare == -1 && y.oPopulation == null;
        assert partial.peakRisk == -1 && partial.riskPlace == null && partial.lowestHappiness == 375;
        x.fHappiness = -1;
        assert first().unhappyAreas == -1 && r.lowestHappiness == 375;
    }

    private static void project(String key, String name, int work) {
        Research.Project p = new Research.Project();
        p.n = new FocusTrees.Node();
        p.n.name = name;
        p.work = work;
        Research.catalog.put(key, p);
    }

    private static void research(Save_Civ_GameData d) {
        Research.State s = d.researchProjects = new Research.State();
        CountryData399s22 empty = first();
        assert empty.researchActive == 0 && empty.researchProgress == -1 && empty.leadingProject == null;
        project("a", "冶金", 300);
        project("b", "  机械\r化 ", 50);
        project("c", "电气", 150);
        s.running = new String[]{"a", null, "b", "c", "outside", null};
        s.slots = 4;
        s.progress.put("a", 150.0);
        s.progress.put("b", 80.0);
        CountryData399s22 r = first();
        assert r.researchActive == 3 && r.researchHalf == 2;
        assert r.researchProgress == 400; // (150 + 50 + 0) / (300 + 50 + 150)
        assert r.leadingProgress == 1000 && "机械 化".equals(r.leadingProject);
        assert s.progress.size() == 2 && s.progress.get("b") == 80 && s.running[1] == null;
        s.slots = 5;
        assert first().researchProgress == -1 && !Research.catalog.containsKey("outside");
        s.slots = 6;
        assert first().researchActive == -1 && s.slots == 6;
        s.running = Arrays.copyOf(s.running, 4);
        s.slots = 5;
        assert first().researchActive == -1 && s.running.length == 4;
        s.slots = 4;
        s.progress.put("b", Double.NaN);
        CountryData399s22 bad = first();
        assert bad.researchProgress == -1 && bad.leadingProject == null && bad.government == 260;
        s.progress.put("b", 32.5);
        assert first().leadingProgress == 650 && r.leadingProgress == 1000;
    }

    private static void production(IndustryRules.Country industry, IndustryRules.Site taken,
                                   IndustryRules.Site owned, IndustryRules.Site lost) {
        taken.job = new IndustryRules.Job(0, 4, 1, 0);
        owned.job = new IndustryRules.Job(1, 4, 1, 0);
        lost.job = new IndustryRules.Job(1, 4, 1, 0);
        taken.slots = taken.factories.size();
        owned.slots = owned.factories.size() + 1;
        industry.shortageTurns = 3;
        industry.rationTurns = 4;
        industry.overtimeTurns = 5;
        industry.consumerOutputPenalty = .125;
        industry.embargo345 = new HashSet<Integer>(Arrays.asList(-1, 0, 1, 2, 4, 9, null));
        industry.attache345 = new HashSet<Integer>();
        CountryData399s22 before = first();
        assert before.shortageTurns == -1 && before.consumerPenalty == -1 && !industry.initialized;
        industry.initialized = true;
        CountryData399s22 r = first();
        assert r.buildCivil == 1 && r.buildMilitary == 1 && r.blockedSites == 1;
        assert r.convertCivil == 0 && r.convertMilitary == 0;
        assert r.shortageTurns == 3 && r.rationTurns == 4 && r.overtimeTurns == 5;
        assert r.consumerPenalty == 125 && r.embargoes == 2 && r.attaches == 0;
        assert industry.embargo345.size() == 7 && taken.controller == 1 && taken.job.controller == 4;
        owned.job.controller = 1;
        CountryData399s22 local = first();
        assert local.buildCivil == 1 && local.buildMilitary == 0 && local.blockedSites == 1;
        taken.job.kind = 2;
        industry.shortageTurns = 0;
        industry.attache345 = new HashSet<Integer>(Arrays.asList(1, 4));
        CountryData399s22 convert = first();
        assert convert.convertMilitary == 1 && convert.convertCivil == 0 && convert.blockedSites == 0;
        assert convert.buildCivil == 0 && convert.buildMilitary == 0 && convert.attaches == 1;
        assert convert.shortageTurns == 0 && convert.consumerPenalty == 125;
        taken.job.kind = 3;
        industry.consumerOutputPenalty = .301;
        industry.overtimeTurns = -2;
        CountryData399s22 invalid = first();
        assert invalid.convertCivil == 1 && invalid.convertMilitary == 0;
        assert invalid.consumerPenalty == -1 && invalid.overtimeTurns == -1 && invalid.rationTurns == 4;
    }

    private static void wars(Save_Civ_GameData d) {
        WarHistory.Entry a = new WarHistory.Entry(), b = new WarHistory.Entry();
        a.army = 3000000000L;
        a.civilian = 31;
        b.army = 7;
        b.civilian = 210;
        HashMap<String, WarHistory.Entry> wars = new HashMap<String, WarHistory.Entry>();
        wars.put("one", a);
        wars.put("two", b);
        d.systemWars = Collections.unmodifiableMap(wars);
        d.systemWarRecoveryTurn = 46;
        d.systemPeaceBurden = 12.25f;
        d.frontlinePrisoners = 77;
        d.frontlineCaptured = 20;
        CountryData399s22 before = first();
        assert before.warRecords == -1 && before.armyLosses == -1 && !d.systemWarHistoryInitialized;
        assert before.prisoners == 77 && before.captured == 20;
        d.systemWarHistoryInitialized = true;
        CountryData399s22 r = first();
        assert r.warTurn == 46 && r.warRecords == 2 && r.peaceTurns == -1;
        assert r.armyLosses == 3000000007L && r.civilianDeaths == 241;
        assert d.systemWarRecoveryTurn == 46 && d.systemPeaceBurden == 12.25f && a.army == 3000000000L;
        a.army = Long.MAX_VALUE;
        assert first().armyLosses == -1 && r.armyLosses == 3000000007L;
        a.army = 0;
        b.civilian = -1;
        assert first().civilianDeaths == -1 && b.civilian == -1;
        wars.put("two", null);
        assert first().armyLosses == -1 && first().prisoners == 77;
        d.systemWars = null;
        assert first().peaceTurns == -1 && d.systemWars == null;
        d.systemWars = Collections.emptyMap();
        d.systemWarHistoryInitialized = false;
        assert first().peaceTurns == -1;
        d.systemWarHistoryInitialized = true;
        d.systemWasAtWar = true;
        assert first().peaceTurns == -1 && d.systemWasAtWar;
        d.systemWasAtWar = false;
        d.systemWarRecoveryTurn = -1;
        assert first().peaceTurns == -1;
        d.systemWarRecoveryTurn = 46;
        d.frontlineCaptured = -2;
        CountryData399s22 empty = first();
        assert empty.warRecords == 0 && empty.peaceTurns == 49;
        assert empty.captured == -1 && empty.prisoners == 77;
        assert d.systemPeaceBurden == 12.25f && d.systemWarRecoveryTurn == 46;
        d.systemPeaceBurden = 12.26f;
        assert first().peaceTurns == 50 && empty.peaceTurns == 49;
        d.systemPeaceBurden = 0;
        assert first().peaceTurns == 0;
        d.systemPeaceBurden = 100;
        assert first().peaceTurns == 400;
        for (float invalid : new float[]{-0.01f, 100.01f, Float.NaN, Float.POSITIVE_INFINITY}) {
            d.systemPeaceBurden = invalid;
            assert first().peaceTurns == -1;
        }
    }

    public static void main(String[] args) throws Exception {
        if (!SnapshotProbe.class.desiredAssertionStatus()) throw new IllegalStateException("use -ea");
        assert read(1) == null;
        Game game = CFG.game = blank(Game.class);
        assert read(1) == null;
        Civilization neutral = country(0, "neutral");
        Civilization one = country(1, "  \r\n ");
        Civilization two = country(2, "Gold Coast", 3);
        Civilization four = country(4, "  贷款\n共和\r国  ", 0, 1);
        Civilization five = country(5, "missing", 2);
        five.civGameData = null;
        final Civilization[] countries = {neutral, one, two, null, four, five, neutral, country(7, null)};
        set(game, "lCivs", new AbstractList<Civilization>() {
            public int size() { return countries.length; }
            public Civilization get(int i) {
                if (i >= size()) throw new IndexOutOfBoundsException();
                assert i == selected || (selected == 8 && i == 0) : "read another country " + i;
                reads++;
                return countries[i];
            }
        });
        set(game, "iCivsSize", 9); // The last slot falls back to neutral in Game.getCiv.

        for (int i : new int[]{-1, 0, 3, 6, 8, 9, 999}) assert read(i) == null;
        Province empty = province(4);
        empty.saveProvinceData.lArmies = Collections.emptyList();
        Province missing = province(4);
        missing.saveProvinceData.lArmies = null;
        set(game, "lProvinces", Arrays.asList(province(4), province(4), province(1), province(2),
                province(2), province(2), null, empty, missing, blank(Province.class)));
        set(game, "iProvincesSize", 10);

        Save_Civ_GameData d = four.civGameData;
        d.iR = 206;
        d.iG = 50;
        d.iB = 17;
        DivisionModel.Division a = new DivisionModel.Division();
        a.template = new DivisionModel.Template();
        a.template.line[0] = 0;
        a.template.line[1] = 2;
        a.template.support[0] = true;
        // Half strength, 900/1800. Excluding support leaves 50 infantry and 12 guns.
        a.men = 900;
        double[] issued = a.equipment = new double[]{42.5, 10.2, 0, 0, 0, Double.NaN};
        a.gear = 999; // Any sync would change the contents or mark.
        DivisionModel.Division b = new DivisionModel.Division();
        b.template = new DivisionModel.Template();
        b.template.legacyMen = 1000;
        b.template.legacyGear = 100;
        b.men = 1200;
        b.equipment = new double[]{60, 0, 0, 0, 0, 0};
        a.stability = 52.4;
        b.stability = 82;
        a.moving = true;
        a.exercising = b.exercising = true;
        b.exercisePaused = true;
        b.supplyShortage = 3;
        d.divisionState = blank(DivisionModel.State.class);
        d.divisionState.divisions = Arrays.asList(a, b, new DivisionModel.Division());
        d.divisionState.recruits = Collections.singletonList(blank(DivisionModel.Recruit.class));
        DivisionModel.Order paused = new DivisionModel.Order();
        paused.combatSuspended = true;
        d.divisionState.orders = Arrays.asList(paused, new DivisionModel.Order());
        BattlePlans.Plan waiting = blank(BattlePlans.Plan.class);
        BattlePlans.Plan enabled = blank(BattlePlans.Plan.class);
        BattlePlans.Plan disabled = blank(BattlePlans.Plan.class);
        waiting.enabled = enabled.enabled = true;
        waiting.holdUntilWar = disabled.holdUntilWar = true;
        d.divisionState.battlePlans = Arrays.asList(enabled, disabled, waiting);
        d.industry = new IndustryRules.Country();
        CampaignTrade.Result trade = d.industry.materialResult = new CampaignTrade.Result(17);
        trade.importFactories = 23;
        trade.exportFactories = 18;
        NavalRules.SavedState navy = d.industry.persistedNaval = new NavalRules.SavedState();
        SeaMap.Voyage home = blank(SeaMap.Voyage.class);
        SeaMap.Voyage outbound = blank(SeaMap.Voyage.class);
        home.home = true;
        home.fuelWaiting231 = outbound.fuelWaiting231 = true;
        navy.voyages = Arrays.asList(home, outbound);
        navy.dockProjects = Collections.singletonMap(5, 20);
        navy.dockPaused = new HashSet<Integer>(Arrays.asList(5, 9));
        navy.reserve = new int[]{1, 2, 3, 4};
        d.industry.equipmentOutput = new double[]{1.8, 2.2, 0, 0, 13.2, 9999};
        // Needs are 7.5 + 60 + 0.28 * 170 and 1.8 + 0.28 * 12.
        double[] stock = d.industry.equipmentStock = new double[]{57.55, 1.29, 0, 0, 23, Double.NaN};

        IndustryRules.Factory damaged = new IndustryRules.Factory(true);
        damaged.health = 0;
        IndustryRules.Factory intact = new IndustryRules.Factory(false);
        intact.health = 0.999999999;
        IndustryRules.Factory worn = new IndustryRules.Factory(false);
        worn.health = 0.999999998;
        IndustryRules.Site taken = site(0, 1, intact, damaged, worn);
        IndustryRules.Site owned = site(1, 4, new IndustryRules.Factory(true), new IndustryRules.Factory(false));
        IndustryRules.Site lost = site(2, 4, new IndustryRules.Factory(false));
        d.industry.sites = Collections.singletonMap(2, lost);
        IndustryRules.CONTROLLED.put(4, Collections.singletonList(lost));
        site(3, 2, new IndustryRules.Factory(false));
        site(4, 2).factories = null;
        site(5, 2, new IndustryRules.Factory(true));
        for (int bad : new int[]{-1, 6, 7, 8, 9, 10}) site(bad, 4, damaged);
        IndustryRules.controlDirty = true;
        Object oldGame = IndustryRules.indexedGame = new Object();
        assert Equipment.RECIPES.get().isEmpty();
        CountryData399s22 stale = first();
        assert stale.civilIntact == -1 && stale.militaryIntact == -1;
        assert stale.buildCivil == -1 && stale.blockedSites == -1;
        assert IndustryRules.indexedGame == oldGame;

        IndustryRules.indexedGame = game;
        CountryData399s22 r = first();
        assert r.name.equals("贷款 共和 国") && r.color == 0xCE3211FF;
        army(r, 679, 500, 500, 250, 1);
        assert r.understaffed == 1 && r.halfStrength == 0 && r.absentMen == 900;
        assert r.underEquipped == 1 && r.shortSupply == 1 && r.prolonged == 1;
        assert r.moving == 1 && r.training == 1 && r.meanOrg10 == 672;
        assert r.recruiting == 1 && r.orders == 2 && r.suspended == 1;
        assert r.enabledPlans == 2 && r.waitingPlans == 1;
        assert r.tradeTurn == 17 && r.importCost == 23 && r.exportGain == 18;
        assert r.voyages == 2 && r.homeward == 1 && r.waitingFuel == 2;
        assert r.dockProjects == 1 && r.pausedDocks == 1 && r.shipReserve == 10;
        assert Arrays.equals(r.using, new int[]{2, 1, 0, 0, 0});
        assert Arrays.equals(r.below, new int[]{1, 0, 0, 0, 0});
        assert Arrays.equals(r.coverage, new int[]{500, 250, -1, -1, -1});
        assert Arrays.equals(r.gap, new long[]{68, 2, 0, 0, 0});
        assert r.criticalItem == 1 && r.unmet == 1;
        assert Arrays.equals(r.target, new long[]{116, 6, 0, 0, 0});
        assert Arrays.equals(r.stock, new long[]{57, 1, 0, 0, 23});
        assert Arrays.equals(r.output, new long[]{1, 2, 0, 0, 13});
        assert r.civilIntact == 667 && r.militaryIntact == 500;
        assert r.civilDamaged == 1 && r.militaryDamaged == 1;
        assert taken.controller == 1 && lost.controller == 4 && IndustryRules.controlDirty;
        CountryData399s22 other = read(2);
        assert other.name.equals("Gold Coast") && other.civilIntact == -1 && other.militaryIntact == -1;
        assert other.orders == -1 && other.shipReserve == -1 && other.tradeTurn == -1;
        other = read(5);
        assert other.name.equals("国家 #5") && five.civGameData == null;
        army(other, -1, -1, -1, -1, -1);
        assert (other.color & 255) == 255 && read(5).color == other.color;
        other = read(1);
        assert other.name.equals("国家 #1");
        assert other.civilIntact == 1000 && other.militaryIntact == -1;
        assert read(7).name.equals("国家 #7");
        assert one.civGameData.divisionState == null && one.civGameData.industry == null;
        assert a.equipment == issued && issued[0] == 42.5 && a.gear == 999 && a.equipmentMark == 0;
        assert d.industry.equipmentStock == stock && stock[0] == 57.55 && Double.isNaN(stock[5]);
        assert IndustryRules.INDEX.size() == 12 && IndustryRules.CONTROLLED.get(4).get(0) == lost;

        trade.broken = true;
        navy.dockPaused = null;
        navy.reserve[1] = -1;
        navy.voyages = Arrays.asList(home, null);
        CountryData399s22 old = first();
        assert old.tradeTurn == -1 && old.importCost == -1 && old.exportGain == -1;
        assert old.dockProjects == 1 && old.pausedDocks == 0 && old.shipReserve == -1;
        assert old.voyages == -1 && old.homeward == -1 && old.waitingFuel == -1;
        assert navy.dockPaused == null && navy.reserve[1] == -1 && trade.broken;
        navy.dockProjects = null;
        navy.dockDue = 3;
        old = first();
        assert old.dockProjects == 1 && old.pausedDocks == 0;
        navy.dockProjects = new HashMap<Integer, Integer>();
        navy.dockProjects.put(5, 3);
        old = first();
        assert old.dockProjects == 2 && old.pausedDocks == 0;
        navy.dockPaused = Collections.singleton(-1);
        old = first();
        assert old.dockProjects == 2 && old.pausedDocks == 1;
        navy.dockProjects.put(-1, 7);
        navy.dockProjects.put(-2, 9);
        navy.dockProjects.put(null, 2);
        navy.dockProjects.put(0, 0);
        navy.dockProjects.put(4, null);
        old = first();
        assert old.dockProjects == 2 && old.pausedDocks == 1;
        navy.dockDue = 0;
        old = first();
        assert old.dockProjects == 1 && old.pausedDocks == 0;
        assert navy.dockProjects.size() == 6 && navy.dockPaused.contains(-1);
        // Stock covers 50% and 60% of immediate deficits. Reserve targets rank them differently.
        stock[0] = 33.75;
        stock[1] = 1.08;
        CountryData399s22 urgent = first();
        assert urgent.bottleneck == 1 && urgent.criticalItem == 0 && urgent.unmet == 34;
        stock[0] = 67.5;
        stock[1] = 1.8;
        CountryData399s22 enough = first();
        assert enough.bottleneck == 1 && enough.criticalItem == -1 && enough.unmet == -1;
        stock[0] = 57.55;
        stock[1] = 5.16;
        army(first(), 679, 500, 500, 500, 0);
        stock[0] = 0.00001;
        army(first(), 679, 500, 500, 1, 0);
        stock[0] = 115.1 * 0.99999;
        army(first(), 679, 500, 500, 999, 0);
        stock[0] = 115.1;
        army(first(), 679, 500, 500, 1000, -1);
        army(r, 679, 500, 500, 250, 1); // The snapshot is detached.
        issued[1] = 10.199;
        assert first().equipped == 0;
        issued[1] = 10.2;
        worn.health = Double.NaN;
        CountryData399s22 invalid = first();
        assert invalid.civilIntact == -1 && invalid.militaryIntact == 500;
        assert invalid.civilDamaged == -1 && invalid.militaryDamaged == 1;
        assert r.stock[0] == 57 && r.gap[0] == 68 && r.coverage[0] == 500;

        d.industry.equipmentReady = false;
        army(first(), 679, 500, 500, -1, -1);
        assert !d.industry.equipmentReady;
        d.industry.equipmentReady = true;
        d.industry.equipmentStock = new double[1];
        army(first(), 679, 500, 500, -1, -1);
        invalid = first();
        assert invalid.coverage[0] == 0 && invalid.coverage[1] == -1 && invalid.target[1] == 6;
        assert invalid.criticalItem == -1 && invalid.unmet == -1;
        d.industry.equipmentStock = stock;
        d.industry.equipmentOutput = new double[]{Double.NaN, 12};
        invalid = first();
        assert invalid.output[0] == -1 && invalid.output[1] == 12 && invalid.output[2] == -1;
        for (double bad : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -0.5}) {
            stock[0] = bad;
            army(first(), 679, 500, 500, -1, -1);
            stock[0] = 0;
            issued[1] = bad;
            army(first(), 679, -1, 500, -1, -1);
            invalid = first();
            assert invalid.gap[0] == 68 && invalid.coverage[0] == 0 && invalid.below[0] == 1;
            assert invalid.using[1] == 1 && invalid.below[1] == -1 && invalid.gap[1] == -1;
            assert invalid.target[1] == -1 && invalid.stock[1] == 5 && invalid.output[1] == 12;
            issued[1] = 10.2;
        }
        a.supplyShortage = -1;
        army(first(), 679, 500, -1, 0, 0);
        a.supplyShortage = 0;
        a.men = 899;
        assert first().halfStrength == 1;
        a.men = 900;
        a.equipment = null;
        army(first(), 679, -1, 500, -1, -1);
        assert a.equipment == null;
        a.template = null;
        army(first(), -1, -1, 500, -1, -1);

        b.template.legacyMen = 10000;
        b.men = 9999;
        b.equipment[0] = 100;
        d.divisionState.divisions = Collections.singletonList(b);
        army(first(), 999, 1000, 0, 0, 0);
        d.divisionState.divisions = Arrays.asList(b, null);
        army(first(), -1, -1, -1, -1, -1);
        d.divisionState.divisions = Collections.emptyList();
        army(first(), -1, -1, -1, -1, -1);
        invalid = first();
        assert invalid.understaffed == 0 && invalid.training == 0 && invalid.meanOrg10 == -1;
        assert invalid.absentMen == 0 && invalid.gap[0] == 0 && invalid.coverage[0] == -1;
        assert invalid.orders == 2 && invalid.using[1] == 0;
        politics(d);
        regions(four);
        research(d);
        production(d.industry, taken, owned, lost);
        wars(d);
        other = read(1);
        assert other.government == -1 && other.opposition == -1 && other.unhappyPlace == null;
        assert other.researchActive == -1 && other.leadingProject == null && other.warRecords == -1;
        assert other.prisoners == 0 && other.captured == 0 && other.embargoes == -1 && other.attaches == -1;
        assert one.civGameData.partyPolitics184 == null && one.civGameData.researchProjects == null;
        assert one.civGameData.systemWars == null && one.civGameData.industry == null;
        assert first().leadingProgress == 650;
        assert Equipment.RECIPES.get().isEmpty();
        System.out.println("PASS politics, regional mood, research, production, equipment shortages, war and diplomacy");
        System.out.println("PASS selected country, army, equipment, orders, trade, naval, province control and isolation");
    }
}
