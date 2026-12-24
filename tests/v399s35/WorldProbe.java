package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.*;
import java.util.*;

// Supply transport hooks are held neutral to isolate geographic reach.
class Province_Army {
    int civ;
    Province_Army(int civ,int army,int id){this.civ=civ;}
    int getCivID(){return civ;}
    int getArmy(){return 0;}
}
class Civilization { int capital=-1; int getCapitalProvinceID(){return capital;} }
class Rail361 {
    static int denied=-1;
    static boolean landBlocked(int id){return id==denied;}
    static boolean hasRails(){return false;}
}
class MaritimePlans { static Game supplyGame; static boolean[] denied; }
class RailFactors { RailFactors(int n){} static long scale(long n,int i,Civilization c,RailFactors r){return n;} }
class TurnTiming { static void profileIn(int n){} static void profileOut(int n){} }
class Supply312 { static double local(Province p){return 0;} }
class WorldProbe {
    static void check(boolean ok,String msg){ if(!ok)throw new AssertionError(msg); }
    static void borders(Game game){
        int count=0,land=0;
        for(Province p:game.ps){
            if(p.getSeaProvince())continue;
            int i=p.getProvinceID();
            land++;
            List<Province_Border> list=p.lProvinceBordersLandByLand;
            check(p.iProvinceBordersLandByLandSize==(list==null?0:list.size()),"edge count "+i);
            if(list!=null)for(Province_Border b:list){
                int j=b.getWithProvinceID();
                check(j>i && p.getProvinceBordersLandByLand(j)==b,"native lookup "+i+" "+j);
                count++;
            }
        }
        check(count==27085 && land==10315,"shared "+count+" land "+land);
        EarthBorders399s35.normalize(game);
        long loops=0;
        com.badlogic.gdx.graphics.g2d.SpriteBatch sb=new com.badlogic.gdx.graphics.g2d.SpriteBatch();
        for(int scale:new int[]{1,3,4,5,7}){
            CFG.map.bg.scale=scale;
            for(Province p:game.ps){
                if(p.getSeaProvince())continue;
                Province_Border ring=EarthBorders399s35.ring(p);
                check(ring!=null && ring==EarthBorders399s35.ring(p),"cache");
                List<Short> x=ring.lPointsX,y=ring.lPointsY;
                int k=x.size()-1;
                check(k>=3 && x.get(k).equals(x.get(0)) && y.get(k).equals(y.get(0)),"closed");
                check(k==ring.iProvinceBorderLineSize,"strokes");
                int at=0;
                for(int n=0;n<p.getPointsSize();n++){
                    if(n>0 && p.getPointsX_Real(n-1)==p.getPointsX_Real(n)
                        && p.getPointsY_Real(n-1)==p.getPointsY_Real(n))continue;
                    check(x.get(at)==p.getPointsX_Real(n) && y.get(at)==p.getPointsY_Real(n),"vertex");
                    at++;
                }
                check(at==k || at==k+1,"closing edge");
                game.active=p.getProvinceID();
                p.setDrawProvince(true);
                long start=Image.draws;
                EarthBorders399s35.draw(game,sb);
                check(Image.draws-start==k,"draw count "+game.active);
                p.setDrawProvince(false);
                EarthBorders399s35.draw(game,sb);
                check(Image.draws-start==k,"offscreen cull");
                loops++;
            }
        }
        game.active=-1;
        EarthBorders399s35.draw(game,sb);
        check(sb.colors==loops,"color/clear");
        System.out.println("PASS "+Image.draws+" active strokes, off-screen culling, deselect");
        CFG.map.bg.scale=5;
        System.out.println("PASS "+count+" native land borders, "+loops+" closed rings at five scales");
    }
    static BitSet reach(Game game,int id,int radius){
        BitSet seen=new BitSet();
        int civ=game.ps[id].getCivID();
        ArrayDeque<Integer> q=new ArrayDeque<>();
        q.add(id);seen.set(id);
        for(int n=0;n<radius;n++){
            for(int k=q.size();k>0;k--){
                Province p=game.ps[q.remove()];
                for(int j=0;j<p.getNeighboringProvincesSize();j++){
                    int other=p.getNeighboringProvinces(j);
                    Province v=game.ps[other];
                    if(!seen.get(other) && !v.getSeaProvince() && v.getCivID()==civ){
                        q.add(other);seen.set(other);
                    }
                }
            }
        }
        return seen;
    }
    static void network(Game game,BitSet want)throws Exception{
        Method m=SupplyNetwork.class.getDeclaredMethod("footprints",Game.class,int.class);
        m.setAccessible(true);
        Object fp=m.invoke(null,game,game.ps.length);
        int[] nodes=(int[])fp.getClass().getDeclaredField("node").get(fp);
        BitSet got=new BitSet();
        for(int i=0;i<nodes.length;i++)if(nodes[i]>=0)got.set(i);
        int n=got.cardinality();
        got.xor(want);
        check(got.isEmpty(),"network="+n+" expected="+want.cardinality()+" diff="+got.cardinality()+" first="+got.nextSetBit(0));
    }
    static void supply(Game game,Scenario_GameData sc,Scenario_GameData_Province2 pd)throws Exception{
        for(int i=1;i<game.civs.length;i++){
            game.civs[i]=new Civilization();
            if(i<=sc.lCivsCapitals.size())game.civs[i].capital=sc.getCivCapital(i-1);
        }
        for(int i=0;i<game.ps.length;i++){
            Province p=game.ps[i];
            int owner=(Integer)pd.lProvinceOwners.get(i);
            p.saveProvinceData.lArmies=new ArrayList<>(List.of(new Province_Army(owner,0,i)));
            p.saveProvinceData.iTrueOwnerOfProvince=owner;
            p.saveProvinceData.iSupply=0;
            p.saveProvinceData.hubRange=0;
            p.saveProvinceData.wastelandLevel=-1;
        }
        HubSupply.game=game;
        HubSupply.coverage=new int[game.ps.length];
        BitSet old=new BitSet(),now=new BitSet();
        Map<Integer,int[]> hubs=sc.supplyHubs;
        for(int i:hubs.keySet()){
            Province p=game.ps[i];
            int[] record=hubs.get(i);
            p.saveProvinceData.iSupply=record[0];
            p.saveProvinceData.hubRange=record[1];
        }
        int centers=0;
        boolean prior=Boolean.getBoolean("prior");
        int bonus=prior?1:3;
        for(int i=0;i<game.ps.length;i++){
            Province p=game.ps[i];
            if(p.getLevelOfSupply()<=0)continue;
            centers++;
            int setting=hubs.containsKey(i)?hubs.get(i)[1]:1;
            int r=setting+bonus;
            check(HubSupply.radius(p)==r,"radius "+i);
            old.or(reach(game,i,setting+1));
            BitSet want=reach(game,i,r);
            now.or(want);
            List<Integer> preview=HubSupply.footprint(i);
            BitSet got=new BitSet();
            for(int v:preview)got.set(v);
            check(got.equals(want) && got.cardinality()==preview.size(),"preview "+i);
        }
        System.out.println("475 hub records plus automatic capitals, active centers="+centers+", reach "+old.cardinality()+" -> "+now.cardinality());
        check(centers==504 && old.cardinality()==5401 && now.cardinality()==(prior?5401:8149),"opening centers");
        MarchLinks.enter();
        network(game,now);
        network(game,now);
        // Disable all but one inland hub so another center cannot conceal an off-by-one.
        for(Civilization civ:game.civs)if(civ!=null)civ.capital=-1;
        for(int i:hubs.keySet())game.ps[i].saveProvinceData.iSupply=0;
        int isolated=-1;
        for(int i:hubs.keySet())if(reach(game,i,7).cardinality()>reach(game,i,6).cardinality()){
            isolated=i;break;
        }
        check(isolated>=0,"test area");
        Province solo=game.ps[isolated];
        solo.saveProvinceData.iSupply=1;
        for(int setting:new int[]{1,3,2,1}){
            solo.saveProvinceData.hubRange=setting;
            BitSet target=reach(game,isolated,setting+bonus);
            network(game,target);
            check(HubSupply.footprint(isolated).size()==target.cardinality(),"single hub");
            System.out.println("hub "+isolated+" setting="+setting+" reach="+target.cardinality());
        }
        MaritimePlans.supplyGame=game;
        MaritimePlans.denied=new boolean[game.ps.length];
        MaritimePlans.denied[isolated]=true;
        network(game,new BitSet());
        MarchLinks.exit();
        int id=hubs.keySet().iterator().next();
        Province sample=game.ps[id];
        for(int setting:new int[]{-1,0,1,2,3,4}){
            sample.saveProvinceData.hubRange=setting;
            check(HubSupply.radius(sample)==Math.max(1,Math.min(3,setting))+bonus,"range clamp");
        }
        sample.saveProvinceData.hubRange=hubs.get(id)[1];
        Rail361.denied=id;
        check(HubSupply.footprint(id).isEmpty(),"blocked center");
        Rail361.denied=-1;
        System.out.println("PASS DEX supply preview, cold and cached footprint, blocked hub and settings");
    }
}

class GameHost {
    Civilization[] civs=new Civilization[256];
    int getCivsSize(){return civs.length;}
    Civilization getCiv(int i){return civs[i];}
    boolean getCivsAtWar(int a,int b){return false;}
    boolean isAlly(int a,int b){return false;}
    int getMilitaryAccess(int a,int b){return 0;}
    int active=-1;
    int getActiveProvinceID(){return active;}
    Province_Animation2 getProvinceAnimation_Active_Data(){return new Province_Animation2();}
}
class MenuManager { boolean getInGameView(){return true;} }
class ViewsManager { static int VIEW_DIPLOMACY_MODE=7; int view; int getActiveViewID(){return view;} }
class Province_Animation2 { int getBorderAlpha(){return 255;} }
class Map_Coordinates { int getPosY(){return 0;} }
class MapHost { Map_Coordinates getMapCoordinates(){return new Map_Coordinates();} }
class RenderHost {
    static int PROVINCE_BORDER_THICKNESS=1;
    static com.badlogic.gdx.graphics.Color COLOR_PROVINCE_ACTIVE_PROVINCE_BORDER=com.badlogic.gdx.graphics.Color.YELLOW;
    static MenuManager menuManager=new MenuManager();
    static ViewsManager viewsManager=new ViewsManager();
}
class Images { static int pix255_255_255_2; }
class ImageManager { static Image line=new Image(); static Image getImage(int id){return line;} }
class Image {
    static long draws;
    int getHeight(){return 1;}
    void draw(com.badlogic.gdx.graphics.g2d.SpriteBatch sb,int x,int y,int w,int h,float a){
        WorldProbe.check(w>0 && Float.isFinite(a),"line");
        draws++;
    }
}
