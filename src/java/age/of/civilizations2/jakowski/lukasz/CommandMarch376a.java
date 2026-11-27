package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** 下令和扣费共用报价；已接受的命令在国库存锁内按同一份报价结算。 */
final class CommandMarch376a {
    private static final double EPS = 1e-7;

    private CommandMarch376a() {}

    static boolean canMarch(Collection<DivisionModel$Division> divisions, DivisionModel$Resources resources) {
        if (!(resources instanceof DivisionRuntime$World))
            return DivisionModel.marchCost(divisions) <= resources.stock() + EPS;
        return quote(divisions, (DivisionRuntime$World) resources, null);
    }

    private static boolean quote(Collection<DivisionModel$Division> divisions, DivisionRuntime$World world, double[] costs) {
        double stock = world.stock();
        double draw = 0;
        int i = 0;
        for (DivisionModel$Division d : divisions) {
            if (!Equipment.movable(d)) return false;
            double cost = Command375.marchCost(d, world.c);
            double shortage = Math.max(0, cost - DivisionLogistics.carried(d));
            if (!DivisionLogistics.access(world, d.province) && shortage > EPS) return false;
            if (costs != null) costs[i++] = cost;
            draw += shortage;
        }
        return draw <= stock + EPS;
    }

    static boolean march(List<DivisionCombat$Force> forces, int civ) {
        List<DivisionModel$Division> divisions = new ArrayList<DivisionModel$Division>(forces.size());
        for (DivisionCombat$Force force : forces)
            if (force.c == civ) divisions.add(force.d);
        DivisionRuntime$World w = new DivisionRuntime$World(civ);
        synchronized (Equipment.ensure(civ)) {
            double[] costs = new double[divisions.size()];
            if (!quote(divisions, w, costs)) return false;
            for (int i = 0; i < costs.length; i++) {
                DivisionModel$Division d = divisions.get(i);
                double held = DivisionLogistics.carried(d);
                double shortage = Math.max(0, costs[i] - held);
                if (shortage > 0) d.supplies = held + w.takeGear(shortage);
            }
            for (int i = 0; i < costs.length; i++) {
                DivisionModel$Division d = divisions.get(i);
                d.supplies = Math.max(0, DivisionLogistics.carried(d) - costs[i]);
                FuelLogistics.landAction(d, w, 1);
            }
            for (DivisionModel$Division d : divisions) DivisionLogistics.fill(d, w);
            return true;
        }
    }
}
