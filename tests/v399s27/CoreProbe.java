package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.OffensiveProbe.map;
import static age.of.civilizations2.jakowski.lukasz.OffensiveProbe.unit;

/** Compare a fresh attack pass with a fresh AI turn, including domestic movements. */
public final class CoreProbe {
    private static Map<Long, Integer> destinations(DivisionModel.State state) {
        Map<Long, Integer> sent = new HashMap<>();
        for (DivisionModel.Order o : state.orders) {
            assert !o.divisions.isEmpty() && BattlePlans.adjacent(o.from, o.to);
            assert o.from == 10 || o.from == 11;
            assert o.to == 20 || o.to == 10 || o.to == 11 || o.to == 40;
            for (long id : o.divisions) {
                Integer earlier = sent.put(id, o.to);
                assert earlier == null : "duplicate division " + id;
                DivisionModel.Division d = DivisionModel.find(state, id);
                assert d != null && d.province == o.from && d.moving && d.stability > 0;
            }
        }
        for (DivisionModel.Division d : state.divisions) assert d.moving == sent.containsKey(d.id);
        assert PlanOrders.issuing398u() == null;
        return sent;
    }

    private static void run(int left, int right, int defense, boolean whole) {
        map(0, defense);
        Game_Calendar.TURN_ID = 45;
        for (int i = 0; i < left; i++) unit(10);
        for (int i = 0; i < right; i++) unit(11);
        DivisionModel.State state = DivisionRuntime.state(1);
        List<DivisionModel.Division> roster = new ArrayList<>(state.divisions);
        double[] stock = Equipment.ensure(1).equipmentStock.clone();
        if (whole) BattlePlans.aiCore(1);
        else AiFront399s19.prepareAttack(1, state.divisions);
        Map<Long, Integer> sent = destinations(state);
        if (whole) {
            List<DivisionModel.Order> orders = new ArrayList<>(state.orders);
            BattlePlans.aiCore(1);
            assert state.orders.equals(orders) && sent.equals(destinations(state)) : "orders changed on repeat";
        }
        assert roster.equals(state.divisions) && roster.size() == left + right;
        assert Arrays.equals(stock, Equipment.ensure(1).equipmentStock);
        int offense = Collections.frequency(sent.values(), 20);
        System.out.println(left + "," + right + "," + defense + "," + (whole ? "core" : "front")
                + "," + offense + "," + (sent.size() - offense));
    }

    public static void main(String[] args) {
        System.out.println("left,right,defense,mode,offense,redeploy");
        for (int left : new int[]{1, 2, 3, 6, 9})
            for (int right : new int[]{0, 1, 3})
                for (int defense : new int[]{1, 2, 4, 8}) {
                    run(left, right, defense, false);
                    run(left, right, defense, true);
                }
    }
}
