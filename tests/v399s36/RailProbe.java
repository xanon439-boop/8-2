package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.io.*;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;

class MenuManager{
    boolean getInGameView(){return true;}
    boolean getVisible_InGame(){return true;}
    boolean getInGameView_Options(){return false;}
    boolean getInGameView_EndOfGame(){return false;}
    boolean getVisible_InGame_FlagAction(){return false;}
    boolean getVisible_InGame_FlagAction_Console(){return false;}
    boolean uiCanTopTouch(){return true;}
}
class HubSupply{ static boolean mode(){return true;} }
class SeaMap{static boolean specialPicking(){return false;} static String place(int n){return "p"+n;}}
class DivisionTouch {static boolean inputReady(){return true;}}
class Tilt381 {static int screenX,screenY;}
class AoCMap {Map_Scale getMapScale(){return new Map_Scale();}}
class Map_Scale {float getCurrentScale(){return 1;}}
class PBEditSafety{static void toast(String s){}}
class CampaignFix{static void selectHub(int n){}}
class Hoi4Hud{ static void invalidateAlerts(){} }
class OrderMenu { static OrderMenu active;
    interface Pick {void choose(int i);}
    static Pick action;
    static void show(String title,List list,Pick callback,Runnable cancel){action=callback;}
}
public class RailProbe {
    static void near(double a,double b){assert Math.abs(a-b)<1e-5:a+" != "+b;}
    static <T>T reload(T state)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ObjectOutputStream out=new ObjectOutputStream(bytes)){out.writeObject(state);}
        try(ObjectInputStream in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))){return (T)in.readObject();}
    }
    static void press(int index){
        Tilt381.screenX=SupplyMap399s36.x()+SupplyMap399s36.w()*index+3;
        Tilt381.screenY=SupplyMap399s36.y()+4;
        assert SupplyMap399s36.tap(0,0);
    }
    static void point(int n){
        Tilt381.screenX=n;Tilt381.screenY=300;
        assert SupplyMap399s36.tap(n,300);
    }
    static void rails()throws Exception{
        Game g=CFG.game;
        CFG.map=new AoCMap();
        // The two endpoints are two edges apart. The player chooses the longer of two routes.
        g.cells.put(10,new Province(1,11,13,20));
        g.cells.put(11,new Province(1,10,12));
        g.cells.put(12,new Province(1,11,14));
        g.cells.put(13,new Province(1,10,14));
        g.cells.put(14,new Province(1,12,13));
        IndustryRules.Country country=IndustryRules.country(1);
        CFG.SPECTATOR_MODE=true;
        assert !SupplyMap399s36.tap(10,200);
        CFG.SPECTATOR_MODE=false;
        press(0);point(10);point(14);point(20);
        assert SupplyMap399s36.draft.length==FIRST+1;
        point(13);press(1);point(11);point(12);point(11);point(14);
        int[] draft=SupplyMap399s36.draft;
        assert Arrays.equals(Arrays.copyOfRange(draft,FIRST,draft.length),new int[]{10,11,12,14});
        press(0);assert country.railJob36==null;
        press(0);point(10);point(11);point(12);point(14);press(2);
        assert country.railJob36==null;
        OrderMenu.action.choose(1);
        int[] j=country.railJob36;
        assert valid(1,j) && left(j)==18;
        near(preview(1,8),5);near(preview(1,.7),.7);
        near(reserve(1,8),5);finish(1);
        assert j[WORK]==3 && level(10,11)==0;
        near(reserve(1,8),8);finish(1);
        assert j[WORK]==3;
        g.cells.get(12).owner=2;Game_Calendar.TURN_ID++;
        near(reserve(1,8),8);finish(1);assert j[WORK]==3;
        g.cells.get(12).owner=1;
        country.railJob36=j=reload(country).railJob36;
        assert valid(1,j) && j[WORK]==3;
        near(reserve(1,3),0);finish(1);
        assert level(10,11)==1 && level(11,10)==1 && level(10,13)==0;
        assert level(11,12)==0;
        press(0);OrderMenu.action.choose(1);
        assert country.railJob36==null && level(10,11)==1;
        for(int tier=2;tier<=5;tier++){
            j=extend(1,extend(1,null,10,46),11,46);
            for(int t=46;left(j)>0 && t<60;t++)if(advance(j,t,3))break;
            assert level(10,11)==tier && level(11,10)==tier && province(10).saveProvinceData.rail361.length==2;
        }
        assert left(extend(1,extend(1,null,10,46),11,46))==0;
        System.out.println("PASS manual taps, invalid jumps, detour, undo, cancellation, factory budget, lost land, resume, tier cap");
        Province p=province(11);
        p.owner=2;p.saveProvinceData.iSupply=2;p.saveProvinceData.iTrueOwnerOfProvince=2;
        Game_Calendar.TURN_ID=70;capture(p,1);p.owner=1;
        p.saveProvinceData=reload(p.saveProvinceData);
        assert output(100,11)==0 && transport(10,11)==0;
        assert Rail361.flows(1)[11]<0;
        Game_Calendar.TURN_ID++;
        assert output(100,11)==30;near(Rail361.flows(1)[11],.5);
        Game_Calendar.TURN_ID++;
        assert output(100,11)==65;near(Rail361.flows(1)[11],1);
        Game_Calendar.TURN_ID++;
        assert output(100,11)==100;
        capture(p,2);assert railLeft(p)==1 && hubLeft(p)==2;
        System.out.println("PASS serialized occupation, automatic recovery, rail flow, home recapture");
    }
    static void combat()throws Exception{
        ThreeDayCampaign.setup();
        DivisionModel.Division d=ThreeDayCampaign.add(10,10,0,0,0);
        double org=d.stability;
        SupplyNetwork net=SupplyNetwork.published;
        for(int i=0;i<=10;i++){
            net.replacementDistances[10]=(byte)i;
            near(SupplyReplenishment.rate(1,10),new double[]{1,.95,.85,.75,.6,.45,.3,.25,.2,.15,.1}[i]);
        }
        net.coverage[0]=0;
        near(SupplyReplenishment.rate(1,10),0);
        for(int t=1;t<=5;t++){
            assert Logistics399s36.advance(d,t,100);
            assert !Logistics399s36.advance(d,t,100);
            near(Logistics399s36.factor(d,1,true),new double[]{0,.95,.85,.7,.55,.4}[t]);
            near(Logistics399s36.factor(d,1,false),new double[]{0,.98,.92,.85,.75,.6}[t]);
            near(Logistics399s36.recovery(d,100),new double[]{0,85,65,40,20,5}[t]);
            if(t<3)near(org,d.stability);
            if(t==3)d=reload(d);
        }
        assert d.stability<org;
        net.coverage[0]=1;
        Logistics399s36.advance(d,6,0);near(Logistics399s36.factor(d,1,true),.7);
        Logistics399s36.advance(d,7,0);near(Logistics399s36.factor(d,1,true),1);
        Logistics399s36.advance(d,8,50);near(Logistics399s36.factor(d,1,true),.975);
        System.out.println("PASS distance 0..10, five shortage stages, partial coverage, once per turn and two deliveries");
    }
    public static void main(String[] args)throws Exception{ThreeDayCampaign.setup();rails();combat();}
}
