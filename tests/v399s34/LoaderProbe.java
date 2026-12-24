package age.of.civilizations2.jakowski.lukasz;

import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.*;
import java.lang.reflect.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;

class Province_Army { Province_Army(int civ,int army,int province){} }
class Map_BG { int getMapScale(){return 5;} }
class Map_Continents { int getContinentsSize(){return 7;} }
class AoCMap {
    Map_BG bg=new Map_BG();
    Map_Continents continents=new Map_Continents();
    int getActiveMapID(){return 0;}
    int getNumOfMaps(){return 1;}
    int getMapDefaultScale(int n){return 5;}
    int getMapScale(int n){return 5;}
    String getFile_ActiveMap_Path(){return "Earth/";}
    String getMapTag(int i){return "Earth";}
    Map_BG getMapBG(){return bg;}
    Map_Continents getMapContinents(){return continents;}
}
class TerrainTypesManager {
    List<String> tags=new ArrayList<>();
    int getTerrainTypeID(String tag) {
        int n=tags.indexOf(tag);if(n<1)throw new AssertionError(tag);return n;
    }
    String getName(int id){return tags.get(id);}
    String getTag(int id){return tags.get(id);}
    int getTerrainsSize(){return tags.size();}
}
class Game {
    boolean isProvinceLoading(){return false;}
    java.util.concurrent.atomic.AtomicBoolean isProvinceLoading2=new java.util.concurrent.atomic.AtomicBoolean(false);
    static int MAX_BELOW_ZERO_POINT_X=0;
    Province[] ps=new Province[10596];
    int getProvincesSize(){return ps.length;}
    Province getProvince(int n){return ps[n];}
}
class CFG {
    static boolean LOGS=false;
    static AoCMap map=new AoCMap();
    static Game game=new Game();
    static TerrainTypesManager terrainTypesManager=new TerrainTypesManager();
    static Object deserialize(byte[] b)throws Exception{return MapIO.read(b);}
    static FileHandle eqFileRead(String s){return Gdx.files.internal(s);}
    static void exceptionStack(Exception e){throw new AssertionError(e);}
}
class FrontlineRules {
    static boolean valid(int civ){return false;}
    static Province province(int i){return CFG.game.getProvince(i);}
}
public class LoaderProbe {
    static int total;
    static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static void files(String path){
        Gdx.files=(com.badlogic.gdx.Files)Proxy.newProxyInstance(LoaderProbe.class.getClassLoader(),
            new Class[]{com.badlogic.gdx.Files.class},(proxy,m,args)->new FileHandle(new File(path,
            (m.getName().equals("local")?"local/":"assets/")+args[0])));
        Gdx.app=(com.badlogic.gdx.Application)Proxy.newProxyInstance(LoaderProbe.class.getClassLoader(),
            new Class[]{com.badlogic.gdx.Application.class},(proxy,m,args)->{
                if(m.getName().equals("error") || String.valueOf(args[1]).contains("ERROR"))
                    throw new AssertionError(Arrays.toString(args));
                return null;
            });
    }
    static void load()throws Exception {
        Game game=CFG.game;
        List<String> tags=CFG.terrainTypesManager.tags;
        tags.add("");
        Json json=new Json();
        json.setSerializer(Color_GameData.class,new ColorSerializer());
        for(String tag:CFG.eqFileRead("game/terrain_types/Age_of_Civilizations").readString("UTF-8").split(";")){
            Terrain_GameData3 t=json.fromJson(Terrain_GameData3.class,
                 CFG.eqFileRead("game/terrain_types/"+tag+".json").readString("UTF-8"));
            tags.add(tag);
            CombatWidth.loaded(CFG.terrainTypesManager,t,tags.size()-1);
        }
        require(tags.size()==13,"terrain count");
        Object job=new Object();
        EarthAlignment386.begin(job,game,CFG.map,game.ps.length);
        FileHandle file=EarthAlignment386.geometryPack("map/Earth/data/Earth.dat",job);
        require(file.exists() && file.name().equals("Earth_10596.dat"),"DAT resolution "+file);
        int land=0;
        try(DataInputStream din=new DataInputStream(file.read())){
            require(din.readInt()==game.ps.length && din.readBoolean(),"DAT header");
            for(int i=0;i<game.ps.length;i++){
                int count=din.readInt();
                byte[] buffer=new GZIPInputStream(new ByteArrayInputStream(din.readNBytes(count))).readAllBytes();
                require(Arrays.equals(buffer,CFG.eqFileRead("map/Earth/data/provinces/"+i).readBytes()),"loose "+i);
                Province_GameData2 p=(Province_GameData2)CFG.deserialize(buffer);
                Province_GameData2 loaded=EarthAlignment386.packedGeometry(i,p,job);
                require(loaded==p,"changed on load "+i);
                game.ps[i]=new Province(i,loaded);
                if(!game.ps[i].getSeaProvince())land++;
            }
            require(din.read()==-1,"DAT trailing");
        }
        require(land==10315,"land "+land);
        require(EarthAlignment386.recover(10595,job)!=null,"last cell recovery");
        EarthAlignment386.published(job);
        System.out.println("PASS real DEX loader, 10596 native provinces, 10315 land, 281 sea, 12 terrain JSON");
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        for(int s:new int[]{1,3,4,5,7}){
            for(int i=0;i<game.ps.length;i++){
                if(game.ps[i].getSeaProvince())continue;
                byte[] raw=EarthMasks399s34.read(s,i);
                require(raw!=null && EarthAlignment386.acceptPacked(game,raw,s,i),"mask "+i+" scale "+s);
                require(!EarthAlignment386.skipCached(game,i,s),"texture "+i);
                com.badlogic.gdx.graphics.Pixmap pixmap=EarthAlignment386.loose(
                        "map/Earth/data/scales/provinces/"+s+"/"+i,game.ps[i]);
                require(pixmap!=null && pixmap.getWidth()>0 && pixmap.getHeight()>0,"decode "+i);
                pixmap.dispose();
                total++;
            }
        }
        require(EarthMasks399s34.read(2,50)==null && EarthMasks399s34.read(5,10596)==null,"bounds");
        System.out.println("PASS "+total+" native libGDX CIM decodes and DEX index checks");
        String name="map/Earth/scenarios/kaissreich/kaissreich";
        Scenario_GameData sc=(Scenario_GameData)CFG.deserialize(CFG.eqFileRead(name).readBytes());
        String[] key=sc.depositsMapKey.split("\\|");
        String hash=ResourceDeposits.computeStableGeometry(game);
        require(key[0].equals("Earth:10596:shape-"+hash),"map hash "+hash);
        require(sc.resourceDeposits.size()==406 && sc.supplyHubs.size()==475,"resources");
        for(String item:key[1].split(",")){
            int id=Integer.parseInt(item.split(":")[0]);
            require(item.split(":")[1].equals(ResourceDeposits.depositShape(game,id)),"deposit "+item);
        }
        require(ScenarioMapFiles.hubs(game,sc)==sc.supplyHubs,"hub layout");
        System.out.println("PASS DEX map signature "+hash+", 406 resource rows, 475 supply hub records");
    }
    public static void main(String[] args)throws Exception{files(args[0]);load();}
}
