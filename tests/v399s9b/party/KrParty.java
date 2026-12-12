package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;
import java.util.*;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Application;
public class KrParty {
    static Object read(String suffix)throws Exception {
        return CFG.deserialize(new FileHandle("/data/kr/test"+suffix).readBytes());
    }
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static <T> T allocate(Class<T> type)throws Exception{
        Field f=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true); Object unsafe=f.get(null);
        return type.cast(unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,type));
    }
    static void init(Object host,String name,Object value)throws Exception{
        Field f=host.getClass().getDeclaredField(name);f.setAccessible(true);f.set(host,value);
    }
    static String message="";
    static void load(Scenario_GameData main,Scenario_GameData_Province2 pd)throws Exception{
        Gdx.files=(Files)Proxy.newProxyInstance(Files.class.getClassLoader(),new Class[]{Files.class},
            (o,m,a)->new FileHandle("/data/kr/"+new java.io.File((String)a[0]).getName()));
        Gdx.app=(Application)Proxy.newProxyInstance(Application.class.getClassLoader(),new Class[]{Application.class},
            (o,m,a)->{if(m.getName().equals("log"))message=""+a[1];return null;});
        CFG.game=allocate(Game.class); CFG.map=allocate(AoCMap.class);
        init(CFG.game,"iProvincesSize",pd.getProvinceOwners().size());
        init(CFG.map,"sMAP_TAGS",Collections.singletonList("Earth"));
        ResourceDeposits.layout=main.depositsMapKey.split("[|]")[0].split(":shape-");
        Game_Scenarios list=allocate(Game_Scenarios.class);
        init(list,"isInternal",Collections.singletonList(true));
        init(list,"lScenarios_TagsList",Collections.singletonList("test"));
        ScenarioMapFiles.FillData loaded=ScenarioMapFiles.loadStartupSelected(CFG.game,list);
        check(loaded.owners.equals(pd.getProvinceOwners()),"whole owner table");
        check(ScenarioMapFiles.loadSelected(CFG.game,list)!=null,"runtime selection "+message);
        System.out.println("PASS KR startup and runtime ScenarioMapFiles, map fingerprint supplied by fixture");
        FileHandle copy=new FileHandle("/data/kr/bad"); copy.writeBytes(CFG.serialize(main),false);
        init(list,"lScenarios_TagsList",Collections.singletonList("bad"));
        check(ScenarioMapFiles.loadSelected(CFG.game,list)==null && message.contains("shares"),"damaged file not reported "+message);
        check(loaded.owners.equals(pd.getProvinceOwners()),"previous selection retained");
        System.out.println("PASS bad file rejected by ScenarioMapFiles "+message);
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception {
        for(String name:new String[]{"Dip345","DipData400","Vol340","PartyElections","WarDiplomacyRules","ScenarioStudioExport","VolunteerRecall399s9b","PartyModels399s6"}){
            Class.forName(KrParty.class.getPackage().getName()+"."+name,true,KrParty.class.getClassLoader());
        }
        Scenario_GameData kr=(Scenario_GameData)read("");
        Scenario_GameData_Province2 pd=(Scenario_GameData_Province2)read("_PD");
        Scenario_WastelandProvinces_GameData w=(Scenario_WastelandProvinces_GameData)read("_W");
        int count=0, none=0, diff=0;
        for(Object row:kr.initialCountrySetup){
            ScenarioSetup.Data d=(ScenarioSetup.Data)row;
            if(d==null||d.partyOpening185==null)continue;
            PartyPolitics.State s=d.partyOpening185;
            count++;
            if(s.incumbent==null || !Arrays.asList(s.parties).contains(s.incumbent))none++;
            int sum=0;
            for(int v:s.shares)sum+=v;
            if(sum!=1000)diff++;
        }
        System.out.println("KR countries="+kr.getCivSize()+" owners="+pd.getProvinceOwners().size()+" W="+w.lWastelandProvincesIDs.size()+" party rows="+count+" unresolved="+none+" incorrect totals="+diff);
        PartyOpening399s9b.validate(kr);
        ScenarioStudioNative.validateOpening(kr,pd.getProvinceOwners().size(),kr.getCivSize());
        Scenario_GameData fromStudio=ScenarioStudioData.decode(new FileHandle("/data/kr/test"),Scenario_GameData.class);
        PartyOpening399s9b.validate(fromStudio);
        System.out.println("PASS KR native main and workbench main");
        ScenarioSetup.Data bad=new ScenarioSetup.Data();
        bad.partyOpening185=new PartyPolitics.State(new String[]{"probe"},null);
        kr.initialCountrySetup.set(0,bad);
        load(kr,pd);
        try {
            ScenarioStudioNative.validateOpening(kr,pd.getProvinceOwners().size(),kr.getCivSize());
            throw new AssertionError("missing shares");
        } catch(IOException invalid) {
            check(invalid.getMessage().contains("#1") && invalid.getMessage().contains("shares"),invalid.toString());
            System.out.println("PASS damaged copy rejected "+invalid);
        }
    }
}
class UnionFlagsToGenerate_Manager {}
class ResourceDeposits {
    static String[] layout;
    static String mapKey(Game game){return layout[0];}
    static String stableGeometry(Game game){return layout[1];}
}
