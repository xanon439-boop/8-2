package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.SupplyMap399s36.*;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;

class ViewsManager {int id=-1; int getActiveViewID(){return id;}}
class Images {static int b_supply=11;}
class MenuElement {
    int posY=6,height=48,width;
    boolean enabled;
    String text;
    int getPosY(){return posY;}
    void setPosY(int n){posY=n;}
    int getHeight(){return height;}
    int getWidth(){return width;}
    void setClickable(boolean v){enabled=v;}
    void setText(String s){text=s;}
    protected void actionElement(int n){}
}
class Button_Build extends MenuElement {
    protected boolean inConstruction;
    protected String sConstruction;
    protected int iConstructionWidth;
    Button_Build(String label,int image,int price,int movement,int x,int y,int w,boolean a,boolean b,int t,float f){
        assert price==0 && movement==0 && image==11;
        width=w;posY=y;
    }
}
class RailPos362 {
    static int x(Province p,float z){return p.getProvinceID()*10;}
    static int y(Province p,float z){return 180;}
}
class Map382 {
    static com.badlogic.gdx.graphics.Color[] railPalette(){return new com.badlogic.gdx.graphics.Color[6];}
    static int segments;
    static void railSegment(SpriteBatch b,float x,float y,float u,float v,float w,com.badlogic.gdx.graphics.Color color){segments++;}
}
public class BuildProbe {
    static boolean selecting;
    static List<MenuElement> rows(int id){
        selecting=true;
        BuildingsManager.iBuildInProvinceID=id;
        List<MenuElement> rows=new ArrayList<>();
        MenuElement old=new MenuElement(),side=new MenuElement(),below=new MenuElement();
        below.posY=60;rows.add(old);rows.add(side);rows.add(below);
        RailConstruction399s38.append(rows,280);
        RailConstruction399s38.append(rows,280);
        assert rows.size()==3 || rows.size()==4;
        assert rows.get(0)==old && rows.get(1)==side && rows.get(2)==below;
        assert old.posY==side.posY && below.posY-old.posY==54;
        if(rows.size()==4){
            MenuElement build=rows.get(3);
            assert build.getWidth()==280 && build.enabled && build.posY>=0 && build.posY+build.height<=old.posY;
        }else assert old.posY==6;
        return rows;
    }
    static void start(){
        List<MenuElement> entries=rows(10);
        assert entries.size()==4;
        MenuElement row=entries.get(3);
        assert row.text.equals(IndustryRules.country(1).railJob36==null?"铺设铁路":"铁路施工");
        CFG.menuManager.visible=true;
        row.actionElement(3);
        assert !CFG.menuManager.visible;
    }
    static void hit(int id){
        int u=100+id;
        assert !RailTouch399s39.begin(u,320,0);
        assert RailTouch399s39.map(u,320);
        assert RailTouch399s39.move(u+9,323,0);
        assert RailTouch399s39.up(u+10,325,0);
        assert !RailTouch399s39.up(u,320,0);
    }
    static void mode(int view){
        CFG.viewsManager.id=view;
        DeskProbe.paint(null);
        assert !tap(10,300) && !RailDesk399s37.first(10,300);
        assert rows(20).size()==3;
        CFG.SPECTATOR_MODE=true;assert rows(10).size()==3;CFG.SPECTATOR_MODE=false;
        MenuElement stale=rows(10).get(3);
        BuildingsManager.iBuildInProvinceID=11;stale.actionElement(3);assert !editing;
        start();
        assert editing && draft.length==FIRST+1 && draft[FIRST]==10 && CFG.viewsManager.id==view;
        DeskProbe.paint("点亮格");
        RailProbe.press(1);assert draft[FIRST]==10;
        RailProbe.press(2);assert draft.length==FIRST+1;
        assert !RailTouch399s39.begin(111,320,0);
        assert !RailTouch399s39.up(111,320,0); // native menu took down
        assert !RailTouch399s39.begin(111,320,0);
        assert RailTouch399s39.map(111,320);
        assert !RailTouch399s39.move(205,320,0);
        assert !RailTouch399s39.up(111,320,0);
        assert !tap(11,320);
        assert !RailTouch399s39.begin(111,320,0);
        assert RailTouch399s39.map(111,320);
        MapPinch385.pinch=true;assert !RailTouch399s39.up(111,320,0);MapPinch385.pinch=false;
        assert draft.length==FIRST+1;
        hit(12);assert draft.length==FIRST+1;
        Touch touch=new Touch();
        touch.actionDown(111,320,0);
        touch.actionMove(120,323,0);
        touch.actionUp(121,325,0);
        assert draft.length==FIRST+2 && draft[FIRST+1]==11;
        assert RailConstruction399s38.showNetwork();
        Map382.segments=0;
        RailConstruction399s38.ordinaryPreview(new SpriteBatch());
        assert Map382.segments==(view<0?1:0);
        hubs(new SpriteBatch());
        assert Map382.segments==1;
        touch.actionDown(x()+w()+4,y()+4,0);
        touch.actionUp(x()+w()+10,y()+7,0);
        assert draft.length==FIRST+1;
        RailProbe.point(11);DeskProbe.paint("确认施工");
        RailProbe.press(2);OrderMenu.action.choose(0);assert editing;
        RailProbe.press(2);OrderMenu.action.choose(1);
        assert !editing && IndustryRules.country(1).railJob36!=null;
        DeskProbe.paint(null);assert !tap(11,300);
        session=null;builder=0;
        Map382.segments=0;hubs(new SpriteBatch());
        assert Map382.segments==(view<0?0:1);
        start();assert OrderMenu.options.contains("取消施工");
        OrderMenu.action.choose(1);assert IndustryRules.country(1).railJob36==null;
        start();RailProbe.press(0);assert !editing;
        start();Game_Calendar.TURN_ID++;DeskProbe.paint(null);assert !editing;
        assert view==CFG.viewsManager.id;
    }
    public static void main(String[] args){
        ThreeDayCampaign.setup();DeskProbe.setup();CFG.map=new AoCMap();
        CFG.game.cells.put(10,new Province(1,11));CFG.game.cells.put(11,new Province(1,10,12));
        CFG.game.cells.put(12,new Province(1,11));CFG.game.cells.put(20,new Province(2,10));
        HubSupply.game=CFG.game;mode(-1);mode(8);
        RailDesk399s37.menu("范围",Arrays.asList("4","5","10"),i->{},null,10);
        assert OrderMenu.options.size()==3;
        assert !editing;
        System.out.println("PASS DEX Touch and Map_TouchManager, projected rail taps, touch drift, pinch, drag back, menu, double release, native construction row, layout, idle input, normal/supply routes, segment preview, undo, confirm, cancel, stale site, spectator, cross-turn reset, original hub menu");
    }
}
