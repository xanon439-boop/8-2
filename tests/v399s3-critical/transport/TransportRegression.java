package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.IntPredicate;

public final class TransportRegression {
    private static final int TURN = 19;
    private static final int TROOPS = 1000;
    private static final int SEA = 0;
    private static final int COUNTRIES = 4;
    private static final Province[] provinces = new Province[COUNTRIES];
    private static final NavalRules.SavedState[] fleet = new NavalRules.SavedState[COUNTRIES];
    private static final DivisionModel.State[] armies = new DivisionModel.State[COUNTRIES];
    private static final int[] deliveries = new int[COUNTRIES];
    private static final int[] retreats = new int[COUNTRIES];
    private static final int[] retreatTurn = new int[COUNTRIES];
    private static HarborRoutes.Graph graph;
    private static boolean fault;

    public static final class DeliveryException extends IllegalStateException {}

    public static boolean valid(int country) { return country > 0 && country < COUNTRIES; }
    public static Province province(int id) { return id >= 0 && id < COUNTRIES ? provinces[id] : null; }
    public static NavalRules.SavedState navy(int country) { return fleet[country]; }
    public static DivisionModel.State army(int country) { return armies[country]; }
    public static boolean hasPort(int country) { return country == 1 || country == 2; }
    public static int docks(int country, NavalRules.SavedState navy) {
        deliveries[country]++;
        if (country == 1 && fault) throw new DeliveryException();
        return 1;
    }
    public static int transportDocks(int country, NavalRules.SavedState navy, int docks, int turn, int reserved) { return 1; }
    public static int[] workingLines(int country, NavalRules.SavedState navy, int docks, int turn, int reserved) { return new int[4]; }
    public static CampaignTrade.Result trade(int country) {
        var result = new CampaignTrade.Result(country);
        result.transportBooked398z = 1;
        return result;
    }
    public static int tradeShips(int country) { return 0; }
    public static void noop() {}
    public static List<NavalRules.SeaZone> noZones() { return List.of(); }
    public static int player(int country) { return 0; }
    public static void project(int country) { }
    public static void failed(RuntimeException exception) { }
    public static void moved(DivisionModel.Division unit) { }
    public static boolean phasePaid(DivisionModel.State army, ReleaseState.Work work, int step) { return true; }

    public static CombatCheckpoint checkpoint(DivisionModel.State army, DivisionModel.Division unit, int country) {
        retreats[country]++;
        retreatTurn[country] = PhaseClock.turn();
        return null;
    }
    public static HarborRoutes.Graph graph(Game game) { return graph; }
    public static int[] toPorts(int country) { return new int[]{country, -1, -1, -1}; }
    public static int[] toCoasts(int country, IntPredicate allowed) { return new int[]{-1, -1, -1, -1}; }

    public static void main(String[] args) throws Exception {
        require(args.length == 1 && List.of("baseline", "candidate").contains(args[0]), "choose baseline or candidate");
        boolean patched = args[0].equals("candidate");
        testScheduler(patched);
        testCurrentTurn(patched);
        testArchivedRetreat(patched);
        testFinalArchiveApproval(patched);
        if (patched) testLegacyReceipts();
    }

    private static void newWorld(boolean enableFault) throws ReflectiveOperationException {
        fault = enableFault;
        Game_Calendar.TURN_ID = TURN;
        graph = allocate(HarborRoutes.Graph.class);
        CFG.game = new Game();
        field(CFG.game, "iCivsSize", COUNTRIES);
        field(CFG.game, "iProvincesSize", COUNTRIES);
        var civs = new ArrayList<Civilization>();
        for (int country = 0; country < COUNTRIES; country++) {
            deliveries[country] = retreats[country] = retreatTurn[country] = 0;
            provinces[country] = allocate(Province.class);
            field(provinces[country], "iProvinceID", country);
            field(provinces[country], "seaProvince", country == SEA);
            provinces[country].saveProvinceData = new Save_Provinces_GameData();
            provinces[country].saveProvinceData.iTrueOwnerOfProvince = country;
            var owner = allocate(Province_Army.class);
            field(owner, "iCivID", country);
            provinces[country].saveProvinceData.lArmies.add(owner);
            var civ = allocate(Civilization.class);
            civ.civGameData = new Save_Civ_GameData();
            field(civ, "iCivID", country);
            field(civ, "iNumOfProvinces", country == 0 ? 0 : 1);
            civs.add(civ);
            if (country == 0) continue;
            fleet[country] = new NavalRules.SavedState();
            fleet[country].transports = 0;
            fleet[country].dockyards = hasPort(country) ? 1 : 0;
            fleet[country].transportDue = hasPort(country) ? 1 : 0;
            fleet[country].transportFraction398z = 1;
            armies[country] = new DivisionModel.State();
            var troop = new DivisionModel.Division();
            troop.id = country;
            troop.men = TROOPS;
            troop.template = new DivisionModel.Template();
            troop.province = SEA;
            troop.retreatTurn = TURN;
            troop.retreatPort = country + 1;
            troop.retreatWait = 3;
            armies[country].divisions.add(troop);
        }
        field(CFG.game, "lCivs", civs);
        field(CFG.game, "lProvinces", List.of(provinces));
    }

    public static void noLog(String message) {}
    public static void navalAdvance(NavalSettlement.Blocked blocked) {
        try {
            fault = false;
            var work = CFG.game.navalTurnWork;
            work.set(33, 40);
            work.set(43, 45);
            method(NavalSettlement.class, "fleets", BitSet.class, int.class).invoke(null, work, 1);
            work.set(3);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void testScheduler(boolean patched) throws Exception {
        newWorld(true);
        Game_Calendar.TURN_ID = TURN;
        CFG.game.campaignPhaseTurnPlusOne = TURN + 1;
        // The independent land, economy and diplomatic phases already settled in this fixture.
        CFG.game.campaignPhaseMask = 0x7fff & ~(0x400 | 0x10);
        PhaseSettlement.advance();
        expect(1, patched ? 1000 : 750, patched ? 0 : 4, 1, patched ? 1 : SEA);
        require(fleet[1].transports == 4 && deliveries[1] == 2, "scheduler retry and retreat in the same call");
        System.out.printf("scheduler: country1 %d troops, %d ships, %d deliveries, %d retreats%n",
            unit(1).men, fleet[1].transports, deliveries[1], retreats[1]);
    }

    private static void testCurrentTurn(boolean patched) throws Exception {
        newWorld(true);
        var blocked = new NavalSettlement.Blocked();
        var deferred = new BitSet();
        NavalSettlement.deliverTransports(CFG.game, blocked);
        require(deliveries[1] == 1 && deliveries[2] == 1 && deliveries[3] == 0, "one country fault isolated from others");
        require(fleet[1].transports == 0 && fleet[2].transports == 4, "pre-pass delivery result");
        retire(patched, deferred, false);
        expect(1, patched ? 1000 : 750, patched ? 3 : 4, patched ? 0 : 1, SEA);
        expect(2, 1000, 0, 1, 2);
        expect(3, 750, 4, 1, SEA);
        require(deferred.get(1) == patched, "pending receipt");
        require(!deferred.get(2) && !deferred.get(3), "healthy countries do not wait");

        fault = false;
        var work = CFG.game.navalTurnWork;
        work.set(33, 40);
        work.set(43, 45);
        var fleets = method(NavalSettlement.class, "fleets", BitSet.class, int.class);
        fleets.invoke(null, work, 1);

        retire(patched, deferred, true);
        expect(1, patched ? 1000 : 750, patched ? 0 : 4, 1, patched ? 1 : SEA);
        require(fleet[1].transports == 4, "successful same-turn delivery added exactly four transports");

        NavalSettlement.deliverTransports(CFG.game, blocked);
        fleets.invoke(null, work, 1);
        retire(patched, deferred, true);
        require(deliveries[1] == 2 && deliveries[2] == 1 && deliveries[3] == 0, "no repeated delivery");
        expect(1, patched ? 1000 : 750, patched ? 0 : 4, 1, patched ? 1 : SEA);
        expect(2, 1000, 0, 1, 2);
        expect(3, 750, 4, 1, SEA);
        System.out.printf("current: country1 %d troops, %d ships, %d deliveries, %d retreats%n",
            unit(1).men, fleet[1].transports, deliveries[1], retreats[1]);
    }

    private static void testArchivedRetreat(boolean patched) throws Exception {
        newWorld(true);
        var blocked = new NavalSettlement.Blocked();
        NavalSettlement.deliverTransports(CFG.game, blocked);
        var saved = new ReleaseState.Work(TURN, new BitSet(), new BitSet(), new BitSet(), CFG.game.navalTurnWork);
        saved.retreat = new BitSet();
        saved.retreat.set(1, 4);
        // The current global naval receipt must not satisfy a pending archived turn.
        CFG.game.navalTurnWork = new BitSet();
        CFG.game.navalTurnWork.set(3);
        replayCountry(saved, 1);
        replayCountry(saved, 2);
        replayCountry(saved, 3);
        expect(1, patched ? 1000 : 750, patched ? 3 : 4, patched ? 0 : 1, SEA);
        expect(2, 1000, 0, 1, 2);
        expect(3, 750, 4, 1, SEA);
        require(saved.retreat.get(1) == patched, "archived pending retreat preserved");
        require(!saved.retreat.get(2) && !saved.retreat.get(3), "other archived retreats completed");

        fault = false;
        CFG.game.navalTurnWork = saved.naval;
        NavalSettlement.deliverTransports(CFG.game, blocked);
        replayCountry(saved, 1);
        replayCountry(saved, 1);
        expect(1, patched ? 1000 : 750, patched ? 0 : 4, 1, patched ? 1 : SEA);
        require(!saved.retreat.get(1) && fleet[1].transports == 4 && deliveries[1] == 2, "archived delivery receipt");
        System.out.printf("archived: country1 %d troops, %d ships, %d deliveries, %d retreats%n",
            unit(1).men, fleet[1].transports, deliveries[1], retreats[1]);
    }

    private static void testFinalArchiveApproval(boolean patched) throws Exception {
        newWorld(true);
        var blocked = new NavalSettlement.Blocked();
        NavalSettlement.deliverTransports(CFG.game, blocked);
        var saved = new ReleaseState.Work(TURN, new BitSet(), new BitSet(), new BitSet(), CFG.game.navalTurnWork);
        saved.retreat = new BitSet();
        saved.retreat.set(1, 4);
        PendingTurnReplay.capture(saved);
        int lastApprovedTurn = TURN + 4;
        method(WorkReview.class, "request", ReleaseState.Work.class, int.class).invoke(null, saved, lastApprovedTurn);
        require(PendingTurnReplay.retryWindow(saved, lastApprovedTurn)
            && !PendingTurnReplay.retryWindow(saved, lastApprovedTurn + 1), "last eligible archived replay");
        require(PendingTurnReplay.completeReceipt(saved), "real archived receipt");

        // This country changed after the receipt. It cannot replay even once its transport is available.
        unit(2).men = 990;
        Game_Calendar.TURN_ID = lastApprovedTurn;
        var currentReceipts = new BitSet();
        currentReceipts.set(2);
        CFG.game.navalTurnWork = currentReceipts;
        PendingTurnReplay.replay(saved, lastApprovedTurn, blocked);

        expect(1, patched ? 1000 : 750, patched ? 0 : 4, 1, patched ? 1 : SEA);
        expect(2, 990, 3, 0, SEA);
        expect(3, 750, 4, 1, SEA);
        require(retreatTurn[1] == TURN && retreatTurn[3] == TURN && PhaseClock.turn() == lastApprovedTurn,
            "archived retreat uses its own turn and restores the current clock");
        require(PendingTurnReplay.reviewed(saved) && !saved.retreat.get(1) && saved.retreat.get(2)
            && !saved.retreat.get(3), "only authorized archived retreats clear");
        require(fleet[1].transports == 4 && deliveries[1] == 2 && CFG.game.navalTurnWork == currentReceipts,
            "no duplicate ship and current naval receipt restored");
        PendingTurnReplay.replay(saved, lastApprovedTurn + 1, blocked);
        require(retreats[1] == 1 && deliveries[1] == 2, "expired approval cannot execute another action");
        System.out.printf("final archive approval: country1 %d troops, %d ships, %d deliveries, %d retreats%n",
            unit(1).men, fleet[1].transports, deliveries[1], retreats[1]);
    }

    private static void testLegacyReceipts() throws Exception {
        newWorld(false);
        Method current = method(NavalSettlement.class, "retreatReady", Game.class, int.class);
        Method saved = method(NavalSettlement.class, "retreatReceiptReady", BitSet.class, int.class);
        require(!(boolean) current.invoke(null, CFG.game, 1), "fresh turn without a receipt must wait");
        require((boolean) current.invoke(null, CFG.game, 3), "landlocked country need not wait");
        CFG.game.phaseNavyUnresolved = true;
        require((boolean) current.invoke(null, CFG.game, 1), "old unresolved state without bitset preserves migration");
        CFG.game.phaseNavyUnresolved = false;
        CFG.game.campaignPhaseMask = 0x10;
        require((boolean) current.invoke(null, CFG.game, 1), "previously completed navy");
        CFG.game.campaignPhaseMask = 0;
        var bits = new BitSet();
        bits.set(16);
        require((boolean) saved.invoke(null, bits, 1) && !(boolean) saved.invoke(null, bits, 2),
            "legacy positional receipt belongs to one country");
        bits.set(2);
        require(!(boolean) saved.invoke(null, bits, 1), "legacy bit is not a current-format country receipt");
        bits.set(32);
        require((boolean) saved.invoke(null, bits, 1) && !(boolean) saved.invoke(null, bits, 2),
            "current receipt belongs to one country");
        System.out.println("PASS old null, migrated format, per-country receipt and no port");
    }

    private static void retire(boolean patched, BitSet deferred, boolean retry) throws Exception {
        if (patched) {
            method(PhaseSettlement.class, "settleRetreats", Game.class, int.class, BitSet.class, boolean.class)
                .invoke(null, CFG.game, TURN, deferred, retry);
        } else {
            method(PhaseSettlement.class, "settleArmyPhase", Game.class, BitSet.class, BitSet.class, int.class, boolean.class)
                .invoke(null, CFG.game, new BitSet(), new BitSet(), TURN, false);
        }
    }

    private static void replayCountry(ReleaseState.Work saved, int country) throws Exception {
        method(PendingTurnReplay.class, "lambda$0", ReleaseState.Work.class, int.class,
            DivisionModel.State.class, boolean.class, boolean[].class)
            .invoke(null, saved, country, armies[country], false, new boolean[1]);
    }

    private static DivisionModel.Division unit(int country) { return armies[country].divisions.get(0); }

    private static void expect(int country, int men, int waits, int times, int position) {
        var unit = unit(country);
        require(unit.men == men && unit.retreatWait == waits && retreats[country] == times && unit.province == position,
            "country " + country + " actual men/wait/count/position " + unit.men + "/" + unit.retreatWait
             + "/" + retreats[country] + "/" + unit.province);
    }
    private static Method method(Class<?> owner, String name, Class<?>... args) throws ReflectiveOperationException {
        Method result = owner.getDeclaredMethod(name, args);
        result.setAccessible(true);
        return result;
    }
    private static void field(Object object, String name, Object value) throws ReflectiveOperationException {
        var member = object.getClass().getDeclaredField(name);
        member.setAccessible(true);
        member.set(object, value);
    }
    private static <T> T allocate(Class<T> type) throws ReflectiveOperationException {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return type.cast(((sun.misc.Unsafe) field.get(null)).allocateInstance(type));
    }
    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
