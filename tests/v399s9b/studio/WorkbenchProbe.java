package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.*;
import java.util.*;
import java.io.*;
@SuppressWarnings({"unchecked","rawtypes"})
public class WorkbenchProbe {
    static final File stage=new File("/data/kr");
    static Map input=new HashMap();
    static void add(String name,Object object)throws Exception{
        File file=new File("/data/delta_"+name);
        new FileHandle(file).writeBytes(CFG.serialize(object),false);
        Constructor<?> c=Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport$Part").getDeclaredConstructor(String.class,String.class,File.class);
        c.setAccessible(true);
        input.put(name,c.newInstance(name,name,file));
    }
    static void test(String tag,boolean accept) throws Exception{
        try{
            ScenarioStudioData.validate(stage,"test",input,null,false,false);
            if(!accept)throw new AssertionError("unexpected accept "+tag); System.out.println(tag+" ACCEPT");
        }catch(IOException e){if(accept)throw e; System.out.println(tag+" REJECT "+e.getMessage());}
        input.clear();
    }
    static Object allocate(Class<?> type) throws Exception {
        Field f=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object unsafe=f.get(null);
        return unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,type);
    }
    static void verifyTotal(Province_Population pop,int a,int b) {
        if(pop.getPopulation()!=a+b ||pop.getPopulationOfCivID(1)!=a ||pop.getPopulationOfCivID(2)!=b)
            throw new AssertionError("total="+pop.getPopulation()+" expected "+a+"+"+b);
        System.out.println("total="+pop.getPopulation()+" groups="+a+"+"+b);
    }
    static void totals() throws Exception {
        Province p=(Province)allocate(Province.class);
        p.saveProvinceData=(Save_Provinces_GameData)allocate(Save_Provinces_GameData.class);
        Province_Population pop=p.saveProvinceData.oPopulation=new Province_Population();
        Province_Army owner=(Province_Army)allocate(Province_Army.class);
        Field id=Province_Army.class.getDeclaredField("iCivID");id.setAccessible(true);
        id.setInt(owner,1);
        p.saveProvinceData.lArmies=Arrays.asList(owner);
        pop.setPopulationOfCivID(1,700);pop.setPopulationOfCivID(2,300);
        Class<?> menu=Class.forName(WorkbenchProbe.class.getPackage().getName()+".IndustryUi$Panel$53");
        Constructor<?> ctor=menu.getDeclaredConstructors()[0];ctor.setAccessible(true);
        Object callback=ctor.newInstance(allocate(ctor.getParameterTypes()[0]),p);
        Method set=menu.getDeclaredMethod("set",double.class);set.setAccessible(true);
        Method apply=ScenarioStudioProvinceStats.class.getDeclaredMethod("apply",Province.class,int.class,double.class);
        apply.setAccessible(true);
        set.invoke(callback,2000d);verifyTotal(pop,1400,600);
        apply.invoke(null,p,1,2000d);verifyTotal(pop,1400,600);
        apply.invoke(null,p,1,1001d);verifyTotal(pop,701,300);
        apply.invoke(null,p,1,0d);verifyTotal(pop,0,0);
        apply.invoke(null,p,1,23d);verifyTotal(pop,23,0);
        pop.clearData();pop.setPopulationOfCivID(1,60000000);pop.setPopulationOfCivID(2,30000000);
        apply.invoke(null,p,1,100000000d);verifyTotal(pop,66666667,33333333);
        pop.clearData();id.setInt(owner,0);
        apply.invoke(null,p,1,12d);
        if(pop.getPopulation()!=12||pop.getPopulationOfCivID(0)!=12)throw new AssertionError("neutral");
        System.out.println("neutral=12");
    }
    public static void main(String[] argv)throws Exception{
        totals();
        Scenario_GameData d=(Scenario_GameData)CFG.deserialize(new FileHandle(new File(stage,"test")).readBytes());
        Scenario_GameData_Province2 pd=(Scenario_GameData_Province2)CFG.deserialize(new FileHandle(new File(stage,"test_PD")).readBytes());
        add("test_C",CFG.deserialize(new FileHandle(new File(stage,"C")).readBytes()));
        test("original KR _C",true);
        add("test_W",CFG.deserialize(new FileHandle(new File(stage,"test_W")).readBytes()));
        test("original KR _W",true);
        int c=0;List<Integer> owners=pd.getProvinceOwners();
        while(c<d.getCivSize()&&(d.getCivCapital(c)<0||owners.get(d.getCivCapital(c))!=c+1))c++;
        int cap=d.getCivCapital(c);
        System.out.println("KR chosen civ="+(c+1)+" capital="+cap+" owner="+owners.get(cap)+" civs="+d.getCivSize());
        add("test_PD",pd);test("unchanged owners",true);
        owners.set(cap,0);add("test_PD",pd);test("PD-only removes ownership of existing capital",false);
        owners.set(cap,d.getCivSize()+1);add("test_PD",pd);test("PD-only invalid slot",false);
        owners.set(cap,c+1);
        add("test_W",new Scenario_WastelandProvinces_GameData(Arrays.asList(cap)));test("W-only capital becomes wasteland",false);
        Province_Cores_GameData cores=new Province_Cores_GameData();cores.addCore(0,1,100,Province_CoreType.CoreArea);
        Province_Cores_Civs_GameData entry=cores.lProvinces.get(0).lCores.get(0);
        for(float x:new float[]{1.0f,0,.23f,1.5f,-0.5f,Float.NaN,Float.POSITIVE_INFINITY}){entry.fPercPop=x;add("test_C",cores);test("C-only share="+x,x>=0f&&x<=1f);}
        entry.fPercPop=.5f;
        cores.lProvinces.get(0).lCores.add(new Province_Cores_Civs_GameData(1,50,Province_CoreType.Occupy));
        add("test_C",cores);test("C-only duplicate civ",false);
        cores.lProvinces.get(0).lCores.remove(1);entry.fPercPop=1f;
        cores.lProvinces.add(new Province_Cores_Provinces_GameData(0,2,100,Province_CoreType.Colony));add("test_C",cores);test("C-only duplicate province",false);
    }
}
class UnionFlagsToGenerate_Manager{}
