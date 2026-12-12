package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class FocusProbe {
    private static final Unsafe UNSAFE;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static void put(Object bean, String name, Object value) throws Exception {
        Field f = bean instanceof Class<?> type ? type.getDeclaredField(name) : bean.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(bean, value);
    }

    public static void main(String[] args) throws Exception {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[] {Application.class}, (proxy, method, values) -> {
                    if (method.getName().equals("getType")) return Application.ApplicationType.Android;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 0;
                    return null;
                });
        Civilization nation = (Civilization)UNSAFE.allocateInstance(Civilization.class);
        nation.civGameData = (Save_Civ_GameData)UNSAFE.allocateInstance(Save_Civ_GameData.class);
        Game game = (Game) UNSAFE.allocateInstance(Game.class);
        put(game, "lCivs", new ArrayList<>(java.util.Arrays.asList(null,nation)));
        put(game, "iCivsSize", 2);
        CFG.game=game;
        CFG.gameAges=null;
        FocusTrees.Panel panel = (FocusTrees.Panel) UNSAFE.allocateInstance(FocusTrees.Panel.class);
        panel.cid=1;
        Method label = CountryPanelChrome399s9.class.getDeclaredMethod("focusProgressLabel",FocusTrees.CountryState.class, FocusTrees.Node.class, int.class);
        label.setAccessible(true);
        for (int days : new int[]{7,35,42,-1}) {
            FocusTrees.Node node = new FocusTrees.Node();
            node.id=days>0?"sample"+days:"custom";
            node.turns=6;
            if(days>0) FocusClock391.readDays(node,java.util.Collections.singletonMap("krDays",days));
            FocusTrees.CountryState st = new FocusTrees.CountryState();
            st.activeId=node.id;
            panel.st=st;
            System.out.println(node.id+" duration="+FocusClock391.durationLabel(node));
            for (int step=1;step<=FocusClock391.displayTurns(node);step++) {
                Game_Calendar.TURN_ID++;
                FocusRewards.advanceProgress(1,st);
                int actual=CountryPanelChrome399s9.focusDays(1,st);
                int treeTurn=Tempo390.focusTurns(panel);
                int elapsed=st.progress*6+IndustryRules.country(1).focusDayCarry148;
                System.out.printf("tree=%d/%d turns elapsed=%d days badge=%s reached=%s%n",treeTurn,FocusClock391.displayTurns(node), elapsed, label.invoke(null,st,node,actual),FocusClock391.reached(1,st,node));
                String expected=days>0 ? Math.min(days,elapsed)+"/"+days+"天" : step+"/12回合";
                if (!expected.equals(label.invoke(null,st,node,actual)) || actual!=elapsed || FocusClock391.reached(1,st,node)!=(step==FocusClock391.displayTurns(node))) throw new AssertionError(expected);
                if(elapsed!=3*step || treeTurn!=step) throw new AssertionError(step);
            }
        }
    }
}
