package age.of.civilizations2.jakowski.lukasz;
import java.lang.reflect.Field;
import java.util.List;
import sun.misc.Unsafe;
public final class ModalProbe {
    static void set(Class<?> type,Object obj,String name,Object value) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        f.set(obj,value);
    }
    public static void main(String[] args) throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe u = (Unsafe) f.get(null);
        CFG.GAME_WIDTH=1280;
        CFG.GAME_HEIGHT=720;
        CFG.TEXT_HEIGHT=28;
        CFG.PADDING=5;
        MenuManager manager = (MenuManager)u.allocateInstance(MenuManager.class);
        CFG.menuManager = manager;
        int width = CampaignWindow.width(1280,720,28,5);
        int left = (1280-width)/2;
        OrderMenu order = new OrderMenu();
        order.open = true;
        order.origin = 0;
        order.initMenu(null,left,260,width,200,List.of(),true,false);
        order.setVisible(true);
        OrderMenu.active=order;
        OrderMenu.group=1;
        OrderMenu.owner=manager;
        set(MenuManager.class,manager,"viewID",1);
        set(MenuManager.class,manager,"fromViewID",-1);
        set(MenuManager.class,manager,"activeMenuElementID",-1);
        set(MenuManager.class,manager,"activeSliderMenuID",-1);
        set(MenuManager.class,manager,"menus", List.of(List.of(),List.of(order)));
        set(MenuManager.class,manager,"orderOfMenu",List.of(List.of(),List.of(0)));
        SliderMenu none = new SliderMenu();
        none.initMenu(null,0,0,1,1,List.of(),false,false);
        none.setVisible(false);
        set(MenuManager.class,manager,"keyboard",none);
        set(MenuManager.class,manager,"dialogMenu",none);
        set(MenuManager.class,manager,"colorPicker",u.allocateInstance(ColorPicker_AoC.class));
        int x=32,y=300;
        boolean down=manager.actionDown(x,y);
        boolean move=manager.actionMove(x+48,y+25);
        boolean up=manager.actionUp(x+48,y+25);
        System.out.printf("order view=%d bounds=[%d,%d..%d,%d) blank=(%d,%d) down=%s move=%s up=%s%n",
            manager.getViewID(),left,260,left+width,460,x,y,down,move,up);
        if (!down || !move || !up) throw new AssertionError("OrderMenu leaked background input");
        AoCMap map = (AoCMap)u.allocateInstance(AoCMap.class);
        Map_Scale scale = (Map_Scale)u.allocateInstance(Map_Scale.class);
        Map_Coordinates coords = (Map_Coordinates)u.allocateInstance(Map_Coordinates.class);
        Map_TouchManager touch = (Map_TouchManager)u.allocateInstance(Map_TouchManager.class);
        set(Map_Scale.class,scale,"currentScale",1f);
        set(AoCMap.class,map,"mapCoordinates",coords);
        set(AoCMap.class,map,"mapScale",scale);
        CFG.map = map;
        touch.buildReversePosX();
        touch.buildReversePosY();
        touch.buildReversePosX2();
        touch.buildReversePosY2();
        set(Map_TouchManager.class,touch,"iStartMovePosX",x);
        set(Map_TouchManager.class,touch,"iStartMovePosY",y);
        if (!move) touch.actionMoveMap(x+48,y+25);
        System.out.printf("background pan pending=(%d,%d) while order.open=%s%n",coords.getNewPosX(),coords.getNewPosY(),order.open);
        if (coords.getNewPosX() != 0 || coords.getNewPosY() != 0) throw new AssertionError("background map moved");
        none.setVisible(true);
        down=manager.actionDown(x,y);
        move=manager.actionMove(x+48,y+25);
        up=manager.actionUp(x+48,y+25);
        System.out.printf("native dialog at same blank down=%s move=%s up=%s%n",down,move,up);
        if (!down || !move || !up) throw new AssertionError("native modal leaked to map");
    }
}
