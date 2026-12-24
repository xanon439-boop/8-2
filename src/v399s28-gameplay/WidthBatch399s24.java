package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/** An uncommitted search for one target, with origins in fixed insertion order. */
final class WidthBatch399s24 {
    private final int civ, to;
    private final List<DivisionCombat$Force> queued;
    private final int[] widths;
    private final double rawBudget;
    final double booked;

    @SuppressWarnings("unchecked")
    WidthBatch399s24(int civ, int to, int origins, double rawBudget) {
        this.civ = civ;
        this.to = to;
        this.rawBudget = rawBudget;
        queued = DivisionAi.queuedForces(civ, to);
        booked = CombatWidth.total(queued);
        widths = new int[origins];
    }

    List<DivisionCombat$Force> copyQueued() {
        return new ArrayList<DivisionCombat$Force>(queued);
    }

    int width(int index, int from) {
        if (widths[index] == 0)
            widths[index] = Math.max(1, withOrigin(civ, from, to, copyQueued(), true, rawBudget));
        return widths[index];
    }

    // Ordinary calls always read the current orders, including newly issued legs.
    @SuppressWarnings("unchecked")
    static int potentialWidth(int civ, int from, int to) {
        return withOrigin(civ, from, to, DivisionAi.queuedForces(civ, to), false, 0.0);
    }

    private static int withOrigin(int civ, int from, int to, List<DivisionCombat$Force> forces,
                                  boolean hasBudget, double rawBudget) {
        // Use the complete post, including guards. DivisionModel.at filters by
        // province and men, so every eligible division has the same supply route.
        boolean checked = false;
        double budget = 0.0;
        for (Object item : DivisionModel.at(DivisionRuntime.state(civ), from)) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d.moving || !AttackReadiness.stable(d, 40.0) || !(d.yellow() >= 0.55) || !Equipment.movable(d))
                continue;
            double cost = Command375.marchCost(d, civ);
            double carried = DivisionLogistics.carried(d);
            if (!checked) {
                if (DivisionLogistics.access(new DivisionRuntime$World(civ), from))
                    budget = hasBudget ? rawBudget : DivisionAi.budget(civ);
                checked = true;
            }
            // Match availableFuel, including raw non-finite budgets and addition order.
            if (cost <= carried + budget + 1.0e-7) forces.add(new DivisionCombat$Force(civ, d));
        }
        return CombatWidth.battleWidth(forces, to);
    }
}
