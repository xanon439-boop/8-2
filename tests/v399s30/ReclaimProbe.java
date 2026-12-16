package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.*;

/** A normal land move into a vacant occupied province, with a second cell as control. */
public final class ReclaimProbe {
    private static final class Occupied extends Province {
        Occupied() { super(2, 10); }
        @Override int getTrueOwnerOfProvince() { return 1; }
    }

    public static void main(String[] args) {
        ThreeDayCampaign.setup();
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[]{Application.class}, new InvocationHandler() {
            public Object invoke(Object p, Method m, Object[] a) {
                assert m.getName().equals("log");
                return null;
            }
        });
        Game game = CFG.game;
        Province target = new Occupied();
        Province control = new Occupied();
        game.cells.put(20, target);
        game.cells.put(22, control);
        game.getProvince(10).neighbors = new int[] {20, 22};
        WarDiplomacyRules.postPeaceCleanup();
        assert target.owner == 2 && control.owner == 2 : "wartime cleanup";

        // The DEX decides ownership. Neutral modifiers avoid graphics/config dependencies.
        Game_Action action = CFG.gameAction = new Game_Action() {
            public float turnMoves_MoveCurrentArmy_Attack_OffensiveModifiers(int i) { return 1; }
            public float turnMoves_MoveCurrentArmy_Attack_DefensiveModifiers(int i) { return 1; }
        };
        action.currentMoveUnits = new MoveUnits_TurnData(20);
        action.currentMoveUnits.addMoveUnits(new Move_Units(10, 20, 10000, false), 1);
        action.turnMoves_MoveCurrentArmy__ZetvlImprove();
        assert target.owner == 1 && target.men == 10000 : "original owner failed to reoccupy";
        assert control.owner == 2 && control.men == 0 : "unattacked cell changed";

        game.war = false;
        WarDiplomacyRules.postPeaceCleanup();
        assert control.owner == 1 : "peace cleanup failed";
        assert target.owner == 1 && target.men == 10000 : "peace disturbed restored cell";
        System.out.println("PASS wartime cleanup, unopposed recapture, post-peace return");
    }
}
