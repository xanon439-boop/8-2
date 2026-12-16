package age.of.civilizations2.jakowski.lukasz;

// A synthetic map with paired hostile neighbors. Use ArmyStrategy and Plan from the DEX.
class CFG { static Game game = new Game(); }
class Game {
    final Province[] map = new Province[6596];
    Game() {
        for (int id = 0; id < map.length; id++) map[id] = new Province(id);
    }
    int getProvincesSize() { return map.length; }
    Province getProvince(int id) { return map[id]; }
    Civilization getCiv(int civ) { return new Civilization(); }
    boolean getCivsAtWar(int a, int b) { return a != b; }
}
class Civilization { int getMoveUnitsSize() { return 0; } }
class DivisionRuntime { static boolean active(int civ) { return false; } }
class CombatSupply { static float factor(int id) { return 1f; } }
class CombatWidth { static int terrain(int id) { return 0; } }
class ArmyHealth {
    static int target(int civ, int id, int army) { return army; }
    static float equipped(int civ, int id, int army) { return 1f; }
}
class FrontlineRules {
    static class State { float value = 100f; }
    static Province province(int id) { return CFG.game.map[id]; }
    static State read(int civ, int id) { return new State(); }
    static boolean valid(int civ) { return civ > 0; }
}
class Province {
    final int id;
    int changedCiv, changedArmy;
    Province(int id) { this.id = id; }
    int getProvinceID() { return id; }
    boolean getSeaProvince() { return id % 23 == 0; }
    int getWasteland() { return id % 41 == 0 ? 1 : -1; }
    int getCivID() { return id % 100 + 1; }
    int getCivsSize() { return 1; }
    int getCivID(int i) { return getCivID(); }
    int getArmy(int i) { return getArmyCivID(getCivID()); }
    int getNeighboringProvincesSize() { return 1; }
    int getNeighboringProvinces(int i) { return id ^ 1; }
    int getArmyCivID(int civ) {
        if (civ == changedCiv) return changedArmy;
        if (id == 0) return Integer.MIN_VALUE;
        if (id == 1) return Integer.MAX_VALUE;
        if (id == 2) return -3;
        if (id == 3) return 1;
        if (civ == getCivID()) return id % 3 == 0 ? 0 : 400 + id;
        return id % 503 == civ ? 120 : 0;
    }
}

public final class StrategyProbe {
    public static void main(String[] args) {
        boolean baseline = args[0].equals("baseline");
        long entries = 0, moved = 0, held = 0, emptyHeld = 0, foreign = 0;
        for (int civ = 1; civ <= 100; civ++) {
            ArmyStrategy.Plan plan = new ArmyStrategy.Plan();
            plan.readiness = 1;
            ArmyStrategy.coverage(civ, plan);
            entries += plan.initial.size();
            for (Province p : CFG.game.map) {
                int id = p.id;
                int initial = Math.max(0, p.getArmyCivID(civ));
                assert plan.initial.containsKey(id) == (baseline || initial > 0);
                assert ArmyStrategy.number(plan.initial, id) == initial;
                assert ArmyStrategy.available(civ, id, plan) == initial;
                int hold = ArmyStrategy.holding(civ, id, plan);
                assert ArmyStrategy.number(plan.hold, id) == hold;
                assert plan.hold.containsKey(id) == (hold > 0);
                held += hold;
                if (hold > 0 && initial == 0) emptyHeld++;
                if (p.getCivID() != civ && initial > 0) foreign++;

                // Simulate outgoing orders followed by either reinforcement or attrition.
                int sent = Math.max(0, initial - hold) / 2;
                if (sent > 0) plan.outgoing.put(id, sent);
                p.changedCiv = civ;
                p.changedArmy = id % 2 == 0 ? Integer.MAX_VALUE : initial / 3;
                int left = ArmyStrategy.available(civ, id, plan);
                assert left == Math.min(p.changedArmy, initial - sent);
                moved += sent + (long) Math.max(0, left - hold);
                p.changedCiv = 0;
            }
        }
        assert moved > 0 && emptyHeld > 0 && foreign > 0;
        System.out.println(entries + " held=" + held + " emptyHeld=" + emptyHeld
                + " foreign=" + foreign + " moved=" + moved);
    }
}
