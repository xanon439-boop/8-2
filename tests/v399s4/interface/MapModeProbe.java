package age.of.civilizations2.jakowski.lukasz;
import java.lang.reflect.Field;
import java.util.List;
import sun.misc.Unsafe;
public final class MapModeProbe {
    public static void main(String[] args) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe u = (Unsafe) f.get(null);
        CFG.GAME_WIDTH=1280;
        CFG.GAME_HEIGHT=720;
        CFG.TEXT_HEIGHT=28;
        CFG.PADDING=5;
        CFG.game=(Game)u.allocateInstance(Game.class);
        CFG.viewsManager=(ViewsManager)u.allocateInstance(ViewsManager.class);
        CFG.gameAction=(Game_Action)u.allocateInstance(Game_Action.class);
        CFG.gameAction.activeTurnAction = Game_Action.TurnStates.INPUT_ORDERS;
        MenuManager manager = (MenuManager)u.allocateInstance(MenuManager.class);
        CFG.menuManager = manager;
        Menu_InGame_MapModes modes = (Menu_InGame_MapModes)u.allocateInstance(Menu_InGame_MapModes.class);
        MenuElement row = (MenuElement)u.allocateInstance(MenuElement.class);
        modes.initMenu(null,1010,440,254,225,List.of(row),false,true);
        modes.setVisible(true);
        ModalProbe.set(MenuManager.class,manager,"viewID",0);
        ModalProbe.set(MenuManager.class,manager,"fromViewID",-1);
        ModalProbe.set(MenuManager.class,manager,"menus", List.of(List.of(modes)));
        ModalProbe.set(MenuManager.class,manager,"orderOfMenu",List.of(List.of(0)));
        SliderMenu none = new SliderMenu();
        none.initMenu(null,0,0,1,1,List.of(),false,false);
        none.setVisible(false);
        ModalProbe.set(MenuManager.class,manager,"keyboard",none);
        ModalProbe.set(MenuManager.class,manager,"dialogMenu",none);
        ModalProbe.set(MenuManager.class,manager,"colorPicker",u.allocateInstance(ColorPicker_AoC.class));
        boolean allow=FieldTouch.permitted();
        boolean modal=FormationDockUi.modalExcept378(manager,null);
        System.out.printf("map mode visible=%s formation modal=%s field permitted=%s%n",
            manager.getVisible_InGame_MapModes(),modal,allow);
        if (allow || !modal) throw new AssertionError("map mode and field input overlap");
        modes.setVisible(false);
        if (!FieldTouch.permitted()) throw new AssertionError("field did not recover");
        System.out.printf("map mode visible=%s formation modal=%s field permitted=%s%n",
            manager.getVisible_InGame_MapModes(),FormationDockUi.modalExcept378(manager,null),FieldTouch.permitted());
    }
}
