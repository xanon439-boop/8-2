package age.of.civilizations2.jakowski.lukasz;

import java.util.HashSet;
import java.util.List;

/** Feed a spectator hit into the same validated target as Markers397r.tap. */
final class BattleViewer399s27 {
    private BattleViewer399s27() {}

    static boolean open(DivisionMap$CombatBubble battle) {
        if (!CFG.SPECTATOR_MODE || battle == null || CFG.game == null) return false;
        boolean active = battle.days397k > 0 && battle.ongoing397k != null
                && !battle.ongoing397k.isEmpty();
        Markers397r$Target target = new Markers397r$Target(active ? 1 : 2, battle.province, battle);
        if (!target.valid()) return false;
        target.open();
        return true;
    }

    // Only the two native battle validation sites use this test. Target.valid
    // still checks session, record identity, age and live orders as applicable.
    static boolean visible(int cell) {
        return CFG.SPECTATOR_MODE ? FrontlineRules.province(cell) != null
                : FrontlineRules.visible(cell);
    }

    // The usual roster and index accessors run ensureLists, which can migrate
    // a saved state. Read existing lists directly for the spectator panel.
    private static DivisionModel$State existing(int country) {
        return FrontlineRules.valid(country) ? CFG.game.getCiv(country).civGameData.divisionState : null;
    }

    static DivisionModel$State state(int country) {
        if (!CFG.SPECTATOR_MODE) return DivisionRoster.state(country);
        DivisionModel$State state = existing(country);
        return state == null || state.orders == null ? null : state;
    }

    static DivisionModel$Division find(DivisionModel$State state, long id) {
        if (!CFG.SPECTATOR_MODE) return DivisionModel.find(state, id);
        if (state.divisions != null) {
            for (Object unit : state.divisions) {
                DivisionModel$Division division = (DivisionModel$Division) unit;
                if (division != null && division.id == id) return division;
            }
        }
        return null;
    }

    // Match collectDefenders' country order and eligibility. The force objects
    // belong to the native panel's temporary list, never the saved armies.
    static void defenders(List<DivisionCombat$Force> out, int attacker, int cell) {
        if (!CFG.SPECTATOR_MODE) {
            DivisionCombat.collectDefenders(out, attacker, cell);
            return;
        }
        Province province = FrontlineRules.province(cell);
        if (province == null) return;
        HashSet<Integer> seen = new HashSet<Integer>();
        for (int i = 0; i < province.getCivsSize(); i++) {
            int c = province.getCivID(i);
            if (!seen.add(c) || !DivisionRuntime.active(c) || !CFG.game.getCivsAtWar(attacker, c)) continue;
            DivisionModel$State state = existing(c);
            if (state == null || state.divisions == null) continue;
            for (Object unit : state.divisions) {
                DivisionModel$Division division = (DivisionModel$Division) unit;
                if (division != null && division.province == cell && division.men > 0) {
                    out.add(new DivisionCombat$Force(c, division));
                }
            }
        }
    }

    // CombatPanel.layout runs once, in its constructor. At this point load()
    // has deduplicated both sides using the original division identities.
    // Preserve those same front-line members before detaching the panel's
    // temporary forces. Never replace the roster in Roster397r.saved.
    static Roster397r snapshot(BattleDesk397p desk, Roster397r roster) {
        if (!CFG.SPECTATOR_MODE) return roster;
        List<DivisionCombat$Force> attack = roster == null ? null
                : Roster397r.selected(desk.attack, roster.attack);
        List<DivisionCombat$Force> defense = roster == null ? null
                : Roster397r.selected(desk.defense, roster.defense);
        detach(desk.attack);
        detach(desk.defense);
        return roster == null ? null : Roster397r.capture(attack, defense, roster.width);
    }

    // cap(), piercing() and breakthrough() can migrate legacy equipment.
    // Copy only panel inputs, including the mutable template and inventories.
    private static void detach(List<DivisionCombat$Force> forces) {
        for (DivisionCombat$Force force : forces) {
            force.d = copy(force.d);
        }
    }

    static DivisionModel$Division copy(DivisionModel$Division unit) {
        DivisionModel$Division view = new DivisionModel$Division();
        view.id = unit.id;
        view.name = unit.name;
        view.template = unit.template == null ? null : unit.template.copy();
        view.men = unit.men;
        view.stability = unit.stability;
        view.gear = unit.gear;
        view.equipment = unit.equipment == null ? null : unit.equipment.clone();
        view.equipmentMark = unit.equipmentMark;
        view.armorScale229 = unit.armorScale229;
        view.rifles350 = unit.rifles350 == null ? null : unit.rifles350.clone();
        view.province = unit.province;
        view.moving = unit.moving;
        view.withdrawDue397l = unit.withdrawDue397l;
        view.withdrawFrom397l = unit.withdrawFrom397l;
        view.withdrawTo397l = unit.withdrawTo397l;
        view.lastCombat = unit.lastCombat;
        view.lastAdvanceTurn = unit.lastAdvanceTurn;
        view.exercising = unit.exercising;
        view.entrenchment = unit.entrenchment;
        view.supplies = unit.supplies;
        view.planning = unit.planning;
        view.serviceXP = unit.serviceXP;
        view.priority350 = unit.priority350;
        view.readyPlan398t = unit.readyPlan398t;
        view.readyProvince398t = unit.readyProvince398t;
        view.ferryCoast = unit.ferryCoast;
        view.staged180 = unit.staged180;
        view.stagingRoute180 = unit.stagingRoute180;
        view.retreatLanding = unit.retreatLanding;
        if (unit.fuel230 != null) {
            FuelLogistics$Usage usage = new FuelLogistics$Usage();
            usage.turn = unit.fuel230.turn;
            usage.supplied = unit.fuel230.supplied;
            usage.wanted = unit.fuel230.wanted;
            usage.baseline235 = unit.fuel230.baseline235;
            usage.blocked235 = unit.fuel230.blocked235;
            view.fuel230 = usage;
        }
        return view;
    }

    // Restored battles without a recorded line use the native width preview.
    // Avoid the combat scorer here: it can initialize a country's research.
    static List<DivisionCombat$Force> defending(List<DivisionCombat$Force> forces, int cell, int width) {
        return CFG.SPECTATOR_MODE ? BattleLineRepair.fit(forces, width)
                : BattleLineRepair.defending(forces, cell, width);
    }
}
