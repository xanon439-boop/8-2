package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class MilitaryRegression {
    private static final int TURN = 19;
    private static final int COUNTRY = 1;
    private static final int FROM = 0;
    private static final int VIA = 1;
    private static final int TO = 2;
    private static final int SEA = 3;
    private static final int OFFSHORE = 4;
    private static final int ALTERNATE = 5;
    private static final Province[] provinces = new Province[6];
    private static final double[] terrain = new double[6];
    private static final NavalRules.SavedState navy = new NavalRules.SavedState();
    private static DivisionModel.State state;
    private static double supremacy = 1;
    private static boolean alternateAllowed;
    private static boolean directAllowed;
    private static final List<String> messages = new ArrayList<>();

    public static Province province(int id) { return id >= 0 && id < provinces.length ? provinces[id] : null; }
    public static NavalRules.SavedState navy(int country) { require(country == COUNTRY, "naval country"); return navy; }
    public static double supremacy(int country, int zone) { return supremacy; }
    public static int zoneOf(int id) { return id == SEA ? 0 : id == OFFSHORE ? 1 : -1; }
    public static boolean unexpectedTouch(int a, int b, int c, int d) { throw new AssertionError("touch UI"); }
    public static int turn() { return TURN; }
    public static DivisionModel.State state(int country) { require(country == COUNTRY, "army country"); return state; }
    public static boolean moveAllowed(int from, int to) {
        return from == FROM && to == VIA || from == VIA && to == TO || directAllowed && from == FROM && to == TO
            || alternateAllowed && (from == FROM && to == ALTERNATE || from == ALTERNATE && to == TO);
    }
    public static double roughness(int id) { return terrain[id]; }
    public static boolean own(int country, int id) {
        return country == COUNTRY && List.of(FROM, VIA, TO, ALTERNATE).contains(id);
    }
    public static void beforeCombatWrite() {}
    public static void ignore(int timer) {}
    public static int player(int country) { return country == COUNTRY ? 0 : -1; }
    public static void toast(String message) { messages.add(message); }

    public static void main(String[] args) throws Exception {
        require(args.length == 1 && List.of("baseline", "candidate").contains(args[0]), "choose baseline or candidate");
        boolean patched = args[0].equals("candidate");
        provinces[FROM] = makeProvince(false, List.of((short) VIA), List.of((short) SEA));
        provinces[VIA] = makeProvince(false, List.of((short) FROM, (short) TO), List.of());
        provinces[TO] = makeProvince(false, List.of((short) VIA), List.of());
        provinces[SEA] = makeProvince(true, List.of(), List.of());
        provinces[OFFSHORE] = makeProvince(true, List.of(), List.of());
        provinces[ALTERNATE] = makeProvince(false, List.of(), List.of());
        testShoreSupport(patched);
        testRoutes(patched);
    }

    private static Province makeProvince(boolean sea, List<Short> landNeighbors, List<Short> seaNeighbors)
            throws ReflectiveOperationException {
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        Province province = (Province) unsafe.allocateInstance(Province.class);
        field(province, "seaProvince", sea);
        field(province, "lNeighboringProvinces", landNeighbors);
        field(province, "lNeighboringSeaProvinces", seaNeighbors);
        field(province, "iNeighboringProvincesSize", landNeighbors.size());
        field(province, "iNeighboringSeaProvincesSize", seaNeighbors.size());
        return province;
    }

    private static void field(Object object, String name, Object value) throws ReflectiveOperationException {
        var member = object.getClass().getDeclaredField(name);
        member.setAccessible(true);
        if (member.getType() == byte.class && value instanceof Integer number) member.setByte(object, number.byteValue());
        else member.set(object, value);
    }

    private static NavalRules.Fleet fleet(int mission, int cruisers, int battleships, double supplied, int position) {
        var fleet = new NavalRules.Fleet();
        fleet.mission = mission;
        fleet.ships[1] = cruisers;
        fleet.ships[2] = battleships;
        fleet.mapPositionPlusOne = position + 1;
        fleet.fuel230 = new FuelLogistics.Usage();
        fleet.fuel230.turn = TURN;
        fleet.fuel230.wanted = 100;
        fleet.fuel230.supplied = supplied;
        return fleet;
    }

    private static void testShoreSupport(boolean patched) throws ReflectiveOperationException {
        var fleet = fleet(1, 0, 6, 100, SEA);
        navy.fleets.put(0, fleet);
        checkShore(.15, "full");
        fleet.fuel230.supplied = 0;
        checkShore(patched ? 0 : .15, "dry");
        fleet.fuel230.supplied = 25;
        checkShore(patched ? .0375 : .15, "quarter");
        fleet.fuel230.supplied = 100;
        fleet.fuel230.blocked235 = true;
        checkShore(patched ? 0 : .15, "blocked");
        fleet.fuel230.blocked235 = false;
        fleet.mission = 0;
        checkShore(0, "withdrawn");
        fleet.mission = 1;
        supremacy = .49;
        checkShore(0, "insufficient supremacy");
        supremacy = .5;
        checkShore(.15, "supremacy boundary");
        supremacy = 1;
        navy.fleets.clear();
        navy.fleets.put(1, fleet(1, 0, 6, 100, OFFSHORE));
        checkShore(0, "non-neighboring sea");
        navy.fleets.clear();
        navy.fleets.put(0, fleet(1, 2, 4, 25, SEA));
        provinces[FROM] = makeProvince(false, List.of((short) VIA), List.of((short) SEA, (short) OFFSHORE));
        navy.fleets.put(1, fleet(1, 0, 4, 100, OFFSHORE));
        checkShore(patched ? .13 : .15, "per-fleet scaling before cap");
        System.out.println("PASS shore support at 0%, 25%, 100%, mixed fleets and valid-control constraints");
    }

    private static void checkShore(double expected, String label) {
        double output = NavalRules.shoreBombardment(COUNTRY, FROM);
        require(Math.abs(output - expected) < 1e-10, label + " produced " + output + ", expected " + expected);
    }

    private static DivisionModel.Division motorized(long id, double vehicles, int origin) {
        var unit = new DivisionModel.Division();
        unit.id = id;
        unit.template = new DivisionModel.Template();
        Arrays.fill(unit.template.line, -1);
        unit.template.line[0] = 3;
        unit.men = 500;
        unit.province = origin;
        setVehicleReadiness(unit, vehicles);
        return unit;
    }

    private static void setVehicleReadiness(DivisionModel.Division unit, double readiness) {
        unit.equipment = Equipment.recipe(unit.template, unit.men);
        unit.equipment[2] *= readiness;
        unit.gear = Equipment.total(unit.equipment);
        unit.equipmentMark = unit.gear;
    }

    private static void testRoutes(boolean patched) throws ReflectiveOperationException {
        testRoute(patched, VIA, .875, .8749, false);
        testRoute(patched, TO, .875, .8749, false);
        testRoute(patched, VIA, 1, .875, true);
        testRoute(patched, TO, 1, .875, true);
        testRoute(patched, -1, .875, .5, true);
        testRoute(patched, -1, .875, .49, false);
        testRoute(patched, VIA, .875, .49, true, true);
        testAlternateAndGroup(patched);
        System.out.println("PASS queued march equipment recheck, both rough legs, threshold and direct comparison");
    }

    private static void testRoute(boolean patched, int rough, double atOrder, double atSettlement, boolean expectRoute) {
        testRoute(patched, rough, atOrder, atSettlement, expectRoute, false);
    }

    private static void testRoute(boolean patched, int rough, double atOrder, double atSettlement, boolean expectRoute,
                                  boolean direct) {
        directAllowed = direct;
        Arrays.fill(terrain, 0);
        if (rough >= 0) terrain[rough] = .45;
        state = new DivisionModel.State();
        state.ensureLists();
        messages.clear();
        var unit = motorized(44, atOrder, FROM);
        state.divisions.add(unit);
        var world = new DivisionRuntime.World(COUNTRY);
        require(MobileReserve.allowed(world, FROM, TO, List.of(unit)), "order preview");
        var plan = new DivisionModel.Order();
        plan.from = FROM;
        plan.to = TO;
        plan.viaPlusOne = direct ? 0 : VIA + 1;
        plan.divisions = new ArrayList<>(List.of(unit.id, 1234L)); // stale IDs cannot contribute to the readiness check.
        state.orders.add(plan);
        unit.moving = true;
        setVehicleReadiness(unit, atSettlement);
        require(MobileReserve.allowed(world, FROM, TO, List.of(unit)) == expectRoute, "repeat preview");
        var jobs = new ArrayList<DivisionCombat.Job>();
        jobs.add(new DivisionCombat.Job(COUNTRY, plan));
        MobileReserve.checkRoutes(jobs);
        boolean retained = !patched || expectRoute;
        require(jobs.isEmpty() != retained, "job retained");
        require(state.orders.contains(plan) == retained && unit.moving == retained, "reservation released");
        require(unit.province == FROM && plan.to == TO && plan.viaPlusOne == (direct ? 0 : VIA + 1), "route redirected");
        require(messages.size() == (retained ? 0 : 1), "equipment stop reason");
    }

    private static void testAlternateAndGroup(boolean patched) throws ReflectiveOperationException {
        directAllowed = false;
        alternateAllowed = true;
        provinces[FROM] = makeProvince(false, List.of((short) VIA, (short) ALTERNATE), List.of((short) SEA));
        terrain[VIA] = .45;
        state = new DivisionModel.State();
        messages.clear();
        var first = motorized(44, .875, FROM);
        var second = motorized(45, .875, FROM);
        state.divisions.add(first);
        state.divisions.add(second);
        var order = new DivisionModel.Order();
        order.from = FROM;
        order.to = TO;
        order.viaPlusOne = VIA + 1;
        order.divisions = new ArrayList<>(List.of(first.id, second.id));
        state.orders.add(order);
        first.moving = second.moving = true;
        first.supplies = second.supplies = 80;

        Equipment.wear(second, Equipment.total(second.equipment) * .10);
        require(CrossProvinceMarch.roughLegs(first) == 1 && CrossProvinceMarch.roughLegs(second) == 0,
            "maintenance wear must invalidate one member only");
        var group = List.of(first, second);
        require(MobileReserve.allowed(new DivisionRuntime.World(COUNTRY), FROM, TO, group), "alternate path preview");
        var jobs = new ArrayList<>(List.of(new DivisionCombat.Job(COUNTRY, order)));
        if (patched) DivisionCombat.resolve(jobs, TO);
        else MobileReserve.checkRoutes(jobs);
        require(jobs.isEmpty() == patched, "queued route cannot choose a new intermediate province");
        require(order.to == TO && order.viaPlusOne == VIA + 1, "saved path changed");
        require(state.orders.isEmpty() == patched && first.moving != patched && second.moving != patched,
            "both reservations released after one member loses readiness");
        require(first.province == FROM && second.province == FROM && first.fuel230 == null && second.fuel230 == null,
            "rejected job moved or spent fuel");
        require(first.supplies == 80 && second.supplies == 80, "rejected job spent supplies");
        require(messages.size() == (patched ? 1 : 0), "equipment stop reason for whole group");
    }

    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
