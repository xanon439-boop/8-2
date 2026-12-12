package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class MapGestureProbe {
    private static final class Overlay extends SliderMenu {
        public void onBackPressed() { setVisible(false); }
    }
    private static void ok(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);

    }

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
        Field f = bean instanceof Class<?> ? ((Class<?>)bean).getDeclaredField(name) : bean.getClass().getDeclaredField(name);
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
        MenuManager manager = (MenuManager) UNSAFE.allocateInstance(MenuManager.class);
        SliderMenu keyboard = new Overlay();
        keyboard.setVisible(false);
        SliderMenu dialog = new Overlay();
        dialog.setVisible(false);
        put(manager, "keyboard", keyboard);
        put(manager, "dialogMenu", dialog);
        put(manager, "viewID", 1);
        put(manager, "menus", new ArrayList<>(List.of(List.of(dialog), List.of(keyboard))));
        CFG.menuManager = manager;
        CFG.editorManager = new EditorManager();
        Field render = CFG.class.getDeclaredField("renderUpdate_3");
        render.setAccessible(true);
        render.set(null, Proxy.newProxyInstance(render.getType().getClassLoader(),
                new Class<?>[] {render.getType()}, (proxy, method, values) -> null));
        AoCGame game = new AoCGame(null);

        CFG.map=(AoCMap)UNSAFE.allocateInstance(AoCMap.class);
        put(CFG.map,"mapScale",UNSAFE.allocateInstance(Map_Scale.class));
        put(CFG.map,"mapCoordinates",UNSAFE.allocateInstance(Map_Coordinates.class));
        put(CFG.map,"mapTouchManager",new Map_TouchManager());
        put(CFG.map,"mapScroll",UNSAFE.allocateInstance(Map_Scroll.class));
        put(manager,"activeSliderMenuID",-1);
        put(manager,"activeMenuElementID",-1);
        put(manager,"INGAME",1);
        put(manager,"fromViewID",-1);
        put(manager,"colorPicker", UNSAFE.allocateInstance(ColorPicker_AoC.class));
        CFG.GAME_WIDTH=1280; CFG.GAME_HEIGHT=720; CFG.TEXT_HEIGHT=16; CFG.PADDING=6; Touch399s6b.densityOverride=1;
        CFG.fontMain = new com.badlogic.gdx.graphics.g2d.BitmapFont(new com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData(), new com.badlogic.gdx.graphics.g2d.TextureRegion(), false);
        Gdx.files=(com.badlogic.gdx.Files)Proxy.newProxyInstance(com.badlogic.gdx.Files.class.getClassLoader(),new Class<?>[]{com.badlogic.gdx.Files.class}, (p,m,a) -> new com.badlogic.gdx.files.FileHandle(m.getName().equals("internal")?"/data/probe/"+a[0]:"nosound"));
        CFG.soundsManager=(SoundsManager)UNSAFE.allocateInstance(SoundsManager.class);
        put(CFG.soundsManager,"lSounds",new ArrayList<>());
        CFG.game=(Game)UNSAFE.allocateInstance(Game.class);
        Civilization nation=(Civilization)UNSAFE.allocateInstance(Civilization.class);
        nation.civGameData=(Save_Civ_GameData)UNSAFE.allocateInstance(Save_Civ_GameData.class);
        CivBonus_GameData spirit=new CivBonus_GameData();
        spirit.BONUS_TYPE=CivBonus_Type.BONUS;
        put(nation.civGameData,"lBonuses",new ArrayList<>(java.util.Collections.nCopies(20,spirit)));
        put(CFG.game,"iCivsSize",2);
        put(CFG.game,"lCivs",new ArrayList<>(List.of(UNSAFE.allocateInstance(Civilization.class),nation)));
        put(CFG.class,"activeCivInfo",1);
        CFG.viewsManager=(ViewsManager)UNSAFE.allocateInstance(ViewsManager.class);
        CFG.gameAction=(Game_Action)UNSAFE.allocateInstance(Game_Action.class);
        CFG.gameAction.activeTurnAction=Game_Action.TurnStates.INPUT_ORDERS;
        CFG.SPECTATOR_MODE=true;
        Menu_InGame_MapModes panel=(Menu_InGame_MapModes)UNSAFE.allocateInstance(Menu_InGame_MapModes.class);
        Button_Transparent row=new Button_Transparent(0,0,174,96,true);
        panel.initMenu(null,1010,440,254,225,new ArrayList<>(List.of(row)),false,true);
        row.setClickable(true); row.setIsInView(true); row.setVisible(true);
        put(manager,"menus",new ArrayList<>(List.of(List.of(dialog),new ArrayList<>(List.of(panel)))));
        put(manager,"orderOfMenu",new ArrayList<>(List.of(List.of(0),new ArrayList<>(List.of(0)))));
        put(manager,"INGAME_MAP_MODES",0);
        Field contacts=MapPinch385.class.getDeclaredField("contacts"); contacts.setAccessible(true);
        Gdx.graphics=(com.badlogic.gdx.Graphics)Proxy.newProxyInstance(com.badlogic.gdx.Graphics.class.getClassLoader(),new Class<?>[]{com.badlogic.gdx.Graphics.class},(p,m,a)->{
            if (m.getReturnType()==float.class)return 0.016f;
            if (m.getReturnType()==int.class)return 0;
            if (m.getReturnType()==boolean.class)return false;
            if (m.getReturnType()==long.class)return 0L;
            return null;
        });
        put(CFG.map.getMapTouchManager(),"enableScaling",true);
        put(CFG.map.getMapScale(),"currentScale",1f);
        Field held=MapPinch385.class.getDeclaredField("held");held.setAccessible(true);
        Field target=MapPinch385.class.getDeclaredField("targetZoom");target.setAccessible(true);
        for (int mode=0; mode<7; mode++) {
            Gesture379a.systemCancel();
            manager.setVisible_InGame_MapModes(mode!=0);
            String trace="";
            game.touchDown(410,320,0,0); trace+=contacts.getInt(null);
            game.touchDown(610,320,1,0); trace+=contacts.getInt(null);
            game.touchDragged(660,320,1);
            boolean was=held.getBoolean(null);
            if (mode==0||mode==1) {
                game.touchUp(660,320,1,0);trace+=contacts.getInt(null);
                game.touchUp(410,320,0,0);trace+=contacts.getInt(null);
            }else{
                game.touchUp(410,320,0,0);trace+=contacts.getInt(null);
                int x=mode<4?435:1190,y=mode<4?320:550;
                if(mode!=2){game.touchDown(x,y,0,0); trace+=contacts.getInt(null);}
                if(mode>=4)game.touchDragged(1070,476,0);
                if(mode==5){game.touchUp(x,y,0,0);trace+=contacts.getInt(null);}
                if(mode==6){game.touchDragged(580,325,1);trace+=contacts.getInt(null);}
                game.touchUp(660,320,1,0);trace+=contacts.getInt(null);
                if(mode!=2 && mode!=5){game.touchUp(x,y,0,0);trace+=contacts.getInt(null);}
            }
            int end=contacts.getInt(null);
            boolean visible=panel.getVisible();
            manager.setVisible_InGame_MapModes(false);
            game.touchDown(420,400,0,0);
            int after=contacts.getInt(null);
            game.touchDragged(380,400,0);
            game.touchDragged(340,400,0);
            ok(was && end==0 && after==1 && !held.getBoolean(null),"T2 pointer ownership "+mode);
            System.out.printf("firstPinch=%s nextHeld=%s nextTarget=%.3f ",was,held.getBoolean(null),target.getFloat(null));
            game.touchCancelled(340,400,0,0);
            System.out.printf("mode=%d contacts=%s atEnd=%d visible=%s nextDown=%d nextCancel=%d%n",mode,trace,end,visible,after,contacts.getInt(null));
        }
        CFG.BUTTON_WIDTH=170;
        put(OccMap340.class,"view",2);
        put(OccMap340.class,"installed",CFG.viewsManager);
        put(CFG.viewsManager,"iActiveViewID",2);
        MenuElement navy=new Desk348.Mode(panel,true,12,66);
        List<MenuElement> buttons=new ArrayList<>();
        buttons.add(navy);
        for(int i=1;i<8;i++)buttons.add(new Button_Transparent(10,12+66*i,222,60,true));
        panel.initMenu(null,1010,440,254,225,buttons,false,true);
        for (int mode=0;mode<9;mode++) {
            Gesture379a.systemCancel();
            Desk348.navy=false;
            manager.setVisible_InGame_MapModes(true);
            panel.stopScrolling();panel.setMenuPosYNow399s9(440);panel.updateMenuElements_IsInView();
            int x=mode<3?510:1080, y=mode<3?340:480;
            game.touchDown(x,y,0,0);
            if(mode==2||mode==5)game.touchDragged(x+100,y+30,0);
            if(mode==6||mode==7||mode==8){
                if(mode==6){game.touchDragged(x-240,y,0); manager.update();}
                if(mode==7){game.touchDragged(x,y-120,0); manager.update();}
                if(mode==8){game.touchDragged(x,y-120,0); manager.update();}
                if(mode!=8){game.touchDragged(x,y,0);manager.update();}
            }
            game.touchUp((mode==1||mode==2||mode==4)?x+100:x,mode==8?y-120:y,0,0);
            ok(Desk348.navy==(mode==3) && panel.getVisible()==(mode!=0 && mode!=3),"T3 gesture "+mode);
            ok(panel.getPosY()-panel.getMenuPosY()==(mode==8?120:0),"T3 scroll "+mode);
            System.out.printf("motion=%d visible=%s switchedToNavy=%b scrollable=%b offset=%d contacts=%d%n",mode,panel.getVisible(),Desk348.navy,panel.getScrollableY(),panel.getPosY()-panel.getMenuPosY(),contacts.getInt(null));
        }
        manager.setVisible_InGame_MapModes(false);
        Gdx.input=(com.badlogic.gdx.Input)Proxy.newProxyInstance(com.badlogic.gdx.Input.class.getClassLoader(),new Class<?>[]{com.badlogic.gdx.Input.class}, (p,m,a)->null);
        int[] rect = new int[4];
        Touch399s6b.frame=new Touch399s6b.FrameReader() {
            @Override com.badlogic.gdx.graphics.Pixmap read(int x,int y,int w,int h) {
                rect[0]=x;rect[1]=y;rect[2]=w;rect[3]=h;
                System.out.printf("read=[%d,%d,%d,%d] ",x,y,w,h);
                return null;
            }
        };
        AoCGame.viewport=new TestView();
        int w=1198,h=588;
        CFG.GAME_WIDTH=w;CFG.GAME_HEIGHT=h;
        for(int[] dim:new int[][]{{1280,588},{682,588},{1280,480},{1450,588},{1280,588}}){
            MenuSurface.resize(AoCGame.viewport,dim[0],dim[1],41,0,41,0);
            com.badlogic.gdx.math.Rectangle area=new com.badlogic.gdx.math.Rectangle(0,h-100,192,100);
            MenuSurface.project(area);
            System.out.printf("screen=%dx%d expected=%s ",dim[0],dim[1],area.toString());
            Touch399s6b.minimap(h-100,192,100);
            ok(rect[0]==area.x && rect[1]==area.y && rect[2]==area.width && rect[3]==area.height,"T4 projection");
            System.out.println();
        }

        CFG.SPECTATOR_MODE=false;
        Player player=(Player)UNSAFE.allocateInstance(Player.class);
        Save_Player_GameData saved=(Save_Player_GameData)UNSAFE.allocateInstance(Save_Player_GameData.class);
        put(saved,"iCivID",1);put(player,"savePlayer",saved);
        put(CFG.game,"lPlayers",new ArrayList<>(List.of(player)));put(nation,"iCivID",1); CFG.PLAYER_TURNID=0;
        SliderMenu root=(SliderMenu)UNSAFE.allocateInstance(Class.forName("age.of.civilizations2.jakowski.lukasz.FocusTrees$Panel"));
        root.initMenu(null,0,50,1100,300,new ArrayList<>(),false,true);root.setVisible(true);
        put(manager,"menus",new ArrayList<>(List.of(List.of(dialog),new ArrayList<>(List.of(root)))));
        put(Dept397y.class,"header",root);put(Dept397y.class,"root",root);put(Dept397y.class,"activeTab",2);put(Dept397y.class,"left",0);put(Dept397y.class,"top",0);put(Dept397y.class,"width",1000);put(Dept397y.class,"height",48);
        Field sw=Dept397y.class.getDeclaredField("swallowed");sw.setAccessible(true);
        for(int m=0;m<3;m++) {
            Gesture379a.systemCancel();
            boolean d0=game.touchDown(250,20,0,0),d1=game.touchDown(500,300,1,0);
            ok(d0 && d1 && sw.getInt(null)==3,"T1 capture");
            System.out.printf("dept=%d d0=%b d1=%b before=%d ",m,d0,d1,sw.getInt(null));
            if(m==0) {game.touchUp(250,20,0,0);game.touchUp(500,300,1,0);}
            if(m==1)Gesture379a.systemCancel();
            if(m==2) {
                Object backend = UNSAFE.allocateInstance(Class.forName("com.badlogic.gdx.backends.android.DefaultAndroidInput"));
                int[] ids={101,102};
                put(backend,"realId",ids);put(backend,"touched",new boolean[]{true,true});put(backend,"button",new int[2]);put(backend,"pressure",new float[2]);
                put(backend,"deltaX",new int[2]);put(backend,"deltaY",new int[2]);put(backend,"touchEvents",new ArrayList<>());
                Gdx.input=(com.badlogic.gdx.Input)backend;
                MenuSurface.resize(AoCGame.viewport,682,588,41,0,41,0);
                ok(ids[0]==-1 && ids[1]==-1,"T1 Android pointer discard");
                System.out.printf("ids=%d,%d ",ids[0],ids[1]);
            }
            ok(sw.getInt(null)==0,"T1 release");
            System.out.printf("after=%d refused=",sw.getInt(null));
            for(int i=0;i<5;i++) {
                ok(!Dept397y.down(500,400,0,0) && !Dept397y.up(500,400,0),"T1 blocked");
                System.out.print(0);
            }
            System.out.printf(" end=%d%n",sw.getInt(null));
        }
        System.out.println("PASS T1-T4");
    }
    private static class TestView extends com.badlogic.gdx.utils.viewport.Viewport {
        @Override public void apply(boolean centered) {}
    }
}
