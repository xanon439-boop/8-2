package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import java.util.Collections;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;

public class EditorReloadProbe {
    static void field(Object object, String name, Object value) throws Exception {
        Field f = object.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(object, value);
    }
    public static void main(String[] argv) throws Exception {
        CFG.game = new Game();
        CFG.map = new AoCMap();
        CFG.province_Cores_GameData = new Province_Cores_GameData();
        Province p=CFG.game.getProvince(0);
        p.buildProvinceCore();
        p.c.addNewCore(2, 3, Province_CoreType.CoreArea);
        CFG.province_Cores_GameData.addCore(0,1,100,Province_CoreType.CoreArea);
        CFG.province_Cores_GameData.addCore(0,2,30,Province_CoreType.CoreArea);
        CoreBatch400.setType(0,0,Province_CoreType.Colony);
        CoreBatch400.setType(0,1,Province_CoreType.Occupy);
        FileHandle file = new FileHandle(argv[0] + "/test_C");
        file.writeBytes(CFG.serialize(CFG.province_Cores_GameData),false);
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(),new Class<?>[] { Files.class }, (o,m,a)->{
            if(!a[0].equals("map/Earth/scenarios/test/test_C")) throw new AssertionError(a[0]);
            System.out.println(m.getName()+" "+a[0]);
            return file;
        });
        Field f=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object u=f.get(null);
        Game_Scenarios g=(Game_Scenarios)u.getClass().getMethod("allocateInstance",Class.class).invoke(u,Game_Scenarios.class);
        field(g,"lScenarios_TagsList",Collections.singletonList("test"));
        for(boolean internal : new boolean[]{true,false}) {
            field(g,"isInternal",Collections.singletonList(internal));
            p.buildProvinceCore();
            CFG.province_Cores_GameData=new Province_Cores_GameData();
            g.loadCoresData_Editor();
            System.out.println("owner="+p.c.getCoreType(0)+" second="+p.c.getCoreType(1)+" shares="+CFG.province_Cores_GameData.getPercOfPop(0,1)+"/"+CFG.province_Cores_GameData.getPercOfPop(0,2));
            if (p.c.getCoreType(0)!=Province_CoreType.Colony || p.c.getCoreType(1)!=Province_CoreType.Occupy || CFG.province_Cores_GameData.getPercOfPop(0,1)!=0.7f || CFG.province_Cores_GameData.getPercOfPop(0,2)!=0.3f) throw new AssertionError();
        }
    }
}
class Province {
    Province_Core c;
    Province_Core getCore(){return c;}
    void buildProvinceCore(){c=new Province_Core();c.addNewCore(1,1);c.increaseOwnership(1,0);}
}
class Game {
    final Province p=new Province();
    Province getProvince(int pid){return p;}
    int getScenarioID(){return 0;}
}
class AoCMap {String getFile_ActiveMap_Path(){return "Earth/";}}
class Game_Calendar {static int TURN_ID=1;}
class UnionFlagsToGenerate_Manager {}
