package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Called after orders, inside the native per-country turn and volunteer guards. */
final class AiRefit399s23 {
    private static final int INFANTRY = 1, MOTOR = 2, ARMOR = 3;
    private static final int TEMPLATE_CAP = 32;

    // Per-run reinforcement reserve. Never persist projected costs or debit stock here.
    private long pendingMen;
    private final double[] pending = new double[Equipment.N];

    private AiRefit399s23(DivisionModel$State state, DivisionModel$Division candidate) {
        for (Object item : state.divisions) {
            if (!(item instanceof DivisionModel$Division) || item == candidate) continue;
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d.men <= 0 || d.template == null || !ArmyRules399s9c.own(d)) continue;
            if (d.template.line == null || d.template.support == null) continue;
            // Include previous expansions even while moving, fighting or awaiting supply.
            account(d, 1);
        }
    }

    private void account(DivisionModel$Division d, int sign) {
        // The native cached base is the full-strength recipe. Read other units
        // without calling sync, since sync can migrate or rewrite their inventory.
        Equipment$Recipe recipe = Equipment.recipeOf(d.template);
        pendingMen += sign * Math.max(0, recipe.men - d.men);
        for (int i = 0; i < pending.length; i++) {
            double held = d.equipment != null && i < d.equipment.length ? d.equipment[i] : 0.0;
            pending[i] += sign * Math.max(0.0, recipe.base[i] - held);
        }
    }

    private boolean room(DivisionRuntime$World world, IndustryRules$Country country,
                         DivisionModel$Division d, DivisionModel$Template target) {
        Equipment$Recipe old = Equipment.recipeOf(d.template);
        Equipment$Recipe next = Equipment.recipeOf(target);
        int extra = Math.max(0, next.men - d.men);
        if (extra > Math.max(0, old.men - d.men)
                && world.manpower() < 2L * (pendingMen + extra)) return false;
        // Apply the original margins to growing deficits. An unrelated shortage
        // (for example, tanks when expanding infantry) must not block the change.
        for (int i = 0; i < pending.length; i++) {
            double need = Math.max(0.0, next.base[i] - d.equipment[i]);
            if (need > Math.max(0.0, old.base[i] - d.equipment[i])
                    && country.equipmentStock[i] < 1.25 * (pending[i] + need)) return false;
        }
        return true;
    }

    private static boolean enabled(int civ) {
        return CFG.game != null && civ > 0 && civ < CFG.game.getCivsSize()
                && CFG.game.getCiv(civ) != null && !AiWarfareConfig399s11.isHumanCiv(civ)
                && Ai318.ai(civ) && DivisionAi.enabled(civ) && GrowthRules292.aiRefit();
    }

    private static boolean ordinary(DivisionModel$Template t) {
        return t != null && t.legacyMen <= 0 && t.line != null && t.line.length == 25
                && t.support != null && t.support.length == 5 && t.specialists201 == 0
                && SpecialForces.specialists(t) == 0 && !TemplateSpecialties.hasAntitank(t);
    }

    private static boolean disabled(DivisionModel$Template t) {
        return LandWarfare399s14.shouldSkipDisabledAiTemplate(t)
                || AiForceProd399s15.shouldSkipDisabledAiTemplate(t);
    }

    /** Compare full-strength designs. Industry controls availability, never ranking:
     * a shortage next turn cannot turn a downgrade into an upgrade. */
    private static final class Design {
        final DivisionModel$Template template;
        final int role, guns, tanks, men;
        final double width, value;

        Design(DivisionModel$Template t) {
            template = t;
            int foot = 0, cavalry = 0, artillery = 0, motor = 0, armor = 0, count = 0;
            for (int type : t.line) {
                if (type == -1) continue;
                if (type == 0) foot++;
                else if (type == 1) cavalry++;
                else if (type == 2) artillery++;
                else if (type == 3) motor++;
                else if (type == 4) armor++;
                else throw new IllegalArgumentException("Unknown battalion");
                count++;
            }
            guns = artillery;
            tanks = armor;
            men = t.manpower();
            width = CombatWidth.template(t);
            double share = t.armorShare();
            // Keep cavalry, small detachments and dedicated artillery in their own roles.
            if (count < 4 || cavalry > 0) role = 0;
            else if (share > 0.25) role = ARMOR;
            else if (t.marchGear() > 10.0) role = motor > 0 ? MOTOR : 0;
            else role = foot * 2 >= count && motor == 0 && armor == 0 ? INFANTRY : 0;
            double combat = 0.6 * t.modifier(true) + 0.4 * t.modifier(false);
            value = Math.sqrt(men) * combat * (1.0 + 0.09 * Math.min(guns, 2) + 0.5 * share)
                    * (0.9 + 0.1 * Math.min(1.0, width / 30.0));
        }

        boolean improves(Design old) {
            return role == old.role && guns >= old.guns && tanks >= old.tanks
                    && value > old.value * 1.05;
        }

        boolean supported(double mil) {
            if (role == ARMOR) return mil >= CompleteConfig399s15.armorTemplateMinMilFactories;
            if (role == MOTOR) return mil >= 2;
            return role == INFANTRY && mil >= (width >= 30
                    ? CompleteConfig399s15.infArtyMinMilFactories : 1);
        }
    }

    // DivisionAi.template has already checked costs, shortages and role limits.
    static double recruit(int civ, DivisionModel$Template t, double score) {
        if (!(score > 0.0) || !enabled(civ) || !ordinary(t) || disabled(t)) return score;
        Design design = new Design(t);
        if (!design.supported(IndustryRules.factories(civ, true))) return score;
        double width = Math.min(1.0, Math.max(0.0, (design.width - 18.0) / 12.0));
        return score * (1.0 + 0.25 * width + 0.10 * Math.min(2, design.guns));
    }

    private static boolean reserved(DivisionModel$State state, DivisionModel$Template t) {
        return (t.id > 0 && t.id == state.garrisonTemplate348)
                || FormationRefit.current(state, t.id) != null;
    }

    private static ArrayList<Design> targets(DivisionModel$State state, double mil) {
        ArrayList<Design> list = new ArrayList<Design>();
        for (Object item : state.templates) {
            if (!(item instanceof DivisionModel$Template)) continue;
            DivisionModel$Template t = (DivisionModel$Template) item;
            if (!ordinary(t) || disabled(t) || reserved(state, t)) continue;
            try {
                // validate normalizes specialty data. Never edit the saved original.
                DivisionModel$Template copy = t.copy();
                copy.validate();
                Design choice = new Design(copy);
                if (!choice.supported(mil)) continue;
                int pos = 0;
                while (pos < list.size() && list.get(pos).value >= choice.value) pos++;
                list.add(pos, choice);
            } catch (IllegalArgumentException invalid) {
                // Ignore invalid designs as in DivisionAi.template.
            }
        }
        return list;
    }

    private static Set<Object> assigned(DivisionModel$State state) {
        Set<Object> ids = new HashSet<Object>();
        if (state.orders != null) for (Object item : state.orders) {
            if (!(item instanceof DivisionModel$Order)) continue;
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order.divisions != null) for (Object id : order.divisions) ids.add(id);
        }
        if (state.battlePlans != null) for (Object item : state.battlePlans) {
            if (!(item instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan plan = (BattlePlans$Plan) item;
            if (plan.units == null || !(plan.enabled || plan.launched || plan.holdUntilWar)) continue;
            for (Object id : plan.units) ids.add(id);
        }
        return ids;
    }

    private static boolean available(DivisionModel$Division d, Set<Object> orders) {
        return d.men > 0 && !d.moving && d.retreatPort == 0 && !d.exercising
                && d.retreatTurn != Game_Calendar.TURN_ID && d.ferryCoast == 0
                && d.retreatLanding == 0L && d.retreatPacket180 == 0L
                && d.rail398t == null && d.marchTarget == 0L && d.staged180 == 0L
                && d.stagingRoute180 == 0L && d.retreatRoute162 == 0L
                && d.volunteerFrom340 <= 0 && d.volunteerTransit343 <= 0
                && !d.volunteerSelf343 && d.volunteerOrigin358 == 0L
                && !orders.contains(d.id) && ordinary(d.template);
    }

    static int run(int civ) {
        if (!enabled(civ)) return 0;
        DivisionModel$State state = DivisionRuntime.state(civ);
        if (state == null || state.divisions == null || state.divisions.isEmpty()
                || state.templates == null) return 0;
        // The scenario loader can add three templates and has no cap of its own.
        boolean prepare = state.templates.size() <= TEMPLATE_CAP - 3;
        for (Object item : state.templates) {
            if (!(item instanceof DivisionModel$Template)) prepare = false;
        }
        if (prepare) DivisionAi.prepare(civ);
        AiForceProd399s15.ensureUpgradedAiTemplates(civ, state);
        LandWarfare399s14.ensureAiWideTemplates(civ, state);
        ArrayList<Design> choices = targets(state, IndustryRules.factories(civ, true));
        if (choices.isEmpty()) return 0;
        boolean war = CFG.game.getCiv(civ).isAtWar();
        int limit = war ? 1 : Math.max(1, Math.min(4, state.divisions.size() / 25));
        Set<Object> orders = assigned(state);
        DivisionRuntime$World world = new DivisionRuntime$World(civ);
        IndustryRules$Country country = Equipment.ensure(civ);
        if (country == null) return 0;
        int changed = 0;
        synchronized (country) {
            SpecialForces$Quota quota = null;
            AiRefit399s23 reserve = null;
            int lastProvince = -1;
            boolean unsafe = false;
            for (Object item : state.divisions) {
                if (!(item instanceof DivisionModel$Division)) continue;
                DivisionModel$Division d = (DivisionModel$Division) item;
                if (!available(d, orders) || reserved(state, d.template)) continue;
                Design old;
                try {
                    old = new Design(d.template);
                } catch (IllegalArgumentException invalid) {
                    continue;
                }
                boolean checked = false;
                for (Design choice : choices) {
                    if (!choice.improves(old)) continue;
                    if (!checked) {
                        if (war && lastProvince != d.province) {
                            unsafe = Ai318.nearEnemy(civ, d.province);
                            lastProvince = d.province;
                        }
                        if (unsafe || !TemplateWorkbench.canConvert(d, world)) break;
                        // Exclude this division while testing all its alternatives.
                        if (reserve != null) reserve.account(d, -1);
                        checked = true;
                    }
                    DivisionModel$Template t = choice.template;
                    if (!Ai318.affordable(civ, d, t, world)) continue;
                    // Scan the roster once, only if a safe, affordable upgrade exists.
                    if (reserve == null) reserve = new AiRefit399s23(state, d);
                    if (!reserve.room(world, country, d, t)) continue;
                    // One native transaction owns the quota, losses, refunds and actual issue.
                    if (quota == null) quota = SpecialForces.quota(state);
                    if (SpecialForces.applyRefit(d, t, world, country, quota)
                            && ++changed >= limit) return changed;
                    break;
                }
                // Reinsert exactly the actual remaining deficit, including a failed attempt.
                if (checked && reserve != null) reserve.account(d, 1);
            }
        }
        return changed;
    }
}
