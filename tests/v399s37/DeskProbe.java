package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.SupplyMap399s36.*;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;

class AdaptiveUi {static class Theme {
    static void rect(SpriteBatch sb,int x,int y,int w,int h,Color c){
        assert x>=0 && y>=0 && x+w<=CFG.GAME_WIDTH && y+h<=CFG.GAME_HEIGHT;
    }
}}
class FactoryTotals380f {
    static double pool=3;
    static double consumers(int c, IndustryRules.Labor l,boolean preview){l.total=pool;return 0;}
}
class Kr398g {static double capacity(int c,double d){return d;}}
class Res340 {static double labor(int c,double d){return d;} static double book(int c,int t){return FactoryTotals380f.pool;}}
class Law341 {static double factoryBonus(int c){return 1;}}
class SpiritRules {static double industry(Civilization c,boolean b){return 0;}}
class StabilityFix {static boolean low(float f){return false;}}
class GrowthRules292 {static double factoryBuildRate(int c){return .5;}}
class FieldTouch {static void cancel(){}}
class LineDrag {static void cancel(){}}
class MapPinch385 {static boolean pinch;static boolean suppressMapTap(){return pinch;}}
class HarborRoutes {static int[] coast(int i){return new int[]{90};}}

public class DeskProbe {
    static ArrayList<String> labels=new ArrayList<>();
    static void paint(String expected){
        labels.clear();toolbar(new SpriteBatch());
        assert expected==null?labels.isEmpty():labels.contains(expected):labels;
    }
    static void setup(){
        IndustryRules.indexedGame=CFG.game;IndustryRules.controlDirty=false;
        IndustryRules.CONTROLLED.put(1,new ArrayList<IndustryRules.Site>());
    }
    static void test(){
        setup();CFG.map=new AoCMap();
        CFG.game.cells.put(10,new Province(1,11));CFG.game.cells.put(11,new Province(1,10));
        for(int[] dims:new int[][]{{1280,588},{854,480},{2340,1080}}){
            CFG.GAME_WIDTH=dims[0];CFG.GAME_HEIGHT=dims[1];
            paint("铺设铁路");
        }
        CFG.SPECTATOR_MODE=true;paint(null);CFG.SPECTATOR_MODE=false;
        OrderMenu.active=new OrderMenu();OrderMenu.active.open=true;paint(null);
        OrderMenu.active.open=false;paint("铺设铁路");OrderMenu.active=null;
        Tilt381.screenX=x()+2;Tilt381.screenY=y()+1;
        MapPinch385.pinch=true;assert !RailDesk399s37.first(10,123);MapPinch385.pinch=false;
        assert RailDesk399s37.first(10,123);paint("点起点");
        Tilt381.screenY=400;
        assert RailDesk399s37.first(10,400);paint("点相邻格");
        assert RailDesk399s37.first(11,400);paint("确认施工");reset();
        int[] chosen={-1};
        RailDesk399s37.menu("test",Arrays.asList("4","5","10"),i->chosen[0]=i,null,10);
        assert OrderMenu.options.size()==4;OrderMenu.action.choose(2);assert chosen[0]==2;
        OrderMenu.action.choose(3);assert editing && draft[FIRST]==10;
        RailProbe.point(11);
        for(int n=0;n<=3;n++){
            FactoryTotals380f.pool=n;
            RailProbe.press(2);
            assert OrderMenu.caption.contains(n==0?"等待可用民厂":"还需 "+(6/n)+" 回合"):OrderMenu.caption;
            OrderMenu.action.choose(0);
        }
        reset();
        System.out.println("PASS onscreen labels, hidden base HUD, modal, spectator, pinch, early taps, hub menu, rail estimates 0..3");
    }
    public static void main(String[] args){
        ThreeDayCampaign.setup();test();
    }
}
