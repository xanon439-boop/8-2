package age.of.civilizations2.jakowski.lukasz;

import java.util.Iterator;
import java.util.List;

/** A division must have more than a fifth of its current cap to start a move. */
final class Organization399s28 {
    private Organization399s28() {}

    static boolean ready(DivisionModel$Division d) {
        return d != null && readyAt(d, d.stability);
    }

    static boolean readyAt(DivisionModel$Division d, double organization) {
        if (d == null || d.template == null || !(organization > 0)
                || organization >= Double.POSITIVE_INFINITY) return false;
        // Spare healthy units a second inventory pass. The effective cap never
        // exceeds the template ceiling, even with a surplus of equipment.
        double ceiling = d.template.stabilityCap();
        if (!(ceiling > 0) || ceiling >= Double.POSITIVE_INFINITY) return false;
        return organization > ceiling / 5.0 || organization > capacity(d) / 5.0;
    }

    // cap() can migrate an old inventory. A movement preview and the save
    // reader must leave equipment, its origin markers and template untouched.
    static double capacity(DivisionModel$Division d) {
        if (d.armorScale229 && Equipment.reconciled(d.equipment, d.gear, d.equipmentMark,
                Equipment.recipeOf(d.template), d.men)) return d.cap();
        DivisionModel$Division view = new DivisionModel$Division();
        view.template = d.template.copy();
        view.men = d.men;
        view.gear = d.gear;
        view.equipment = d.equipment == null ? null : d.equipment.clone();
        view.equipmentMark = d.equipmentMark;
        view.armorScale229 = d.armorScale229;
        view.rifles350 = d.rifles350 == null ? null : d.rifles350.clone();
        return view.cap();
    }

    static void loaded(DivisionModel$State state) {
        for (Object entry : state.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) entry;
            if (ArmyStats399s26.legacy(d) || d.men <= 0) continue;
            double cap = capacity(d);
            if (d.stability > cap) d.stability = cap;
        }
    }

    // Keep the relative opening thresholds of the original 88-point infantry.
    // Readiness for an attack can be stricter than the movement gate.
    static double threshold(DivisionModel$Division d, double old) {
        double cap = d.cap();
        if (ArmyStats399s26.legacy(d)) return Math.min(old, .85 * cap);
        return Math.min(.85, old / 88.0) * cap;
    }

    static double normal(DivisionModel$Division d) {
        return Math.max(1.0, threshold(d, 40.0));
    }

    static boolean cover(DivisionModel$Division d) {
        return attack(d, 40.0);
    }

    static boolean attack(DivisionModel$Division d, double old) {
        return ready(d) && d.stability >= threshold(d, old);
    }

    // ArmyTransit.underway already checked the beach, sea cell and ferry
    // assignment. A division cannot recover at sea. Use the normal failed
    // ferry return for that division alone, before grouping its companions.
    static boolean ferry(int country, DivisionModel$Division d, int[] beach) {
        if (ready(d)) return true;
        if (d.retreatPort == 0) {
            int port = beach[1];
            LandingCombat.beginRetreat(d, SeaMap.port(port, country) ? port : -1);
        }
        return false;
    }

    // Exact orders are atomic. Refuse before creating an order or spending resources.
    static void guard(List<DivisionModel$Division> units) {
        for (int i = 0; i < units.size(); i++) {
            if (!ready(units.get(i))) {
                throw new IllegalArgumentException("组织度不高于上限的20%，请先休整");
            }
        }
    }

    // Recheck pending orders before route validation and formation of combat
    // forces. Only the particular order already in combat may continue at or below 20%.
    static void filter(List<DivisionCombat$Job> jobs) {
        for (Iterator<DivisionCombat$Job> it = jobs.iterator(); it.hasNext();) {
            DivisionCombat$Job job = it.next();
            DivisionModel$Order order = job.order;
            if (order.battleDays397k > 0) continue;
            DivisionModel$State state = DivisionRuntime.state(job.c);
            // PlanOrders.remove replaces the list and refreshes movement and
            // plan sources. Removing the last ID detaches the order from state.
            for (int i = order.divisions.size() - 1; i >= 0; i--) {
                long id = (Long) order.divisions.get(i);
                DivisionModel$Division d = DivisionModel.find(state, id);
                if (d == null || ready(d)) continue;
                TurnRecovery.beforeCombatWrite();
                int size = order.divisions.size();
                PlanOrders.remove(state, id, order);
                // A detached order retains its previous list. Never settle
                // that stale job, even if another combat already removed it.
                if (size == 1 || order.divisions.size() == size) {
                    it.remove();
                    break;
                }
            }
        }
    }
}
