package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
public class SlotProbe {
 static final File root=new File("/data/kr");
 static Method method(String name,Class<?>...types)throws Exception{
   Method m=ScenarioStudioImport.class.getDeclaredMethod(name,types);m.setAccessible(true);return m;
 }
 static void trial(String label)throws Exception{
    File cur=new File(root,label); cur.mkdirs();

    for(File f:root.listFiles()) if(f.getName().startsWith("base-"))new FileHandle(f).copyTo(new FileHandle(new File(cur,f.getName().substring(5))));
    for(int pass=1;pass<=(label.equals("del2")?2:1);pass++){
    String file=pass==2?"followup":label;
    File tmp=new File(root,"tmp-"+label+pass);tmp.mkdirs();
    Map archive=new LinkedHashMap();
    try(InputStream in=new FileInputStream(new File(root,file+".zip"))){
      method("read",InputStream.class,File.class,Map.class).invoke(null,in,tmp,archive);
    }
    Map parts=(Map)method("targetParts",Map.class,String.class,String.class).invoke(null,archive,"Earth","test");
    Object meta=archive.get("studio-base.json");
    Field f=meta.getClass().getDeclaredField("file");f.setAccessible(true);
    JsonValue json=(JsonValue)method("json",File.class).invoke(null,f.get(meta));
    Method apply=method("applyToStage",File.class,String.class,String.class,JsonValue.class,Map.class,boolean.class,boolean.class,boolean.class);

     try{apply.invoke(null,cur,"Earth","test",json,parts,false,false,false);}
     catch(InvocationTargetException ex){
        if(pass!=2||!(ex.getCause() instanceof IOException)||!ex.getCause().getMessage().contains("剧本文件自导出后已改变")) throw ex;
        System.out.println("PASS already changed target protected");continue;
     }
     if(pass==2)throw new AssertionError("Conflicting ZIP was not rejected");
     System.out.println(label+" import="+file+" pass="+pass+" ACCEPT");
     examine(cur,"test");
    }
 }
 static void examine(File stage,String name)throws Exception{
   Scenario_GameData main=(Scenario_GameData)CFG.deserialize(new FileHandle(new File(stage,name)).readBytes());
   ScenarioSetup.Data first=(ScenarioSetup.Data)main.initialCountrySetup.get(0);
   if(!main.lCivsTags.contains("RUS")){
     if(!first.initialClaimTargets.isEmpty()||!first.initialClaimProgress.isEmpty())throw new AssertionError("Removed claimant target remains");
     System.out.println("PASS removed target and progress");
     return;
   }
   int id=(Integer)first.initialClaimTargets.get(0);
   if(!"RUS".equals(main.getCivTag(id-1))||!Arrays.equals(new int[]{60,20,-1},(int[])first.initialClaimProgress.get(id)))
       throw new AssertionError("Claim identity or progress changed");
   System.out.println(name+" tags="+main.lCivsTags+" target="+id+" tag="+(id<=main.getCivSize()?main.getCivTag(id-1):"OUT OF RANGE")+" progress="+Arrays.toString((int[])first.initialClaimProgress.get(id)));
   ScenarioStudioNative.validateOpening(main,12,main.getCivSize());
 }
 public static void main(String[] args)throws Exception{
   CFG.gameAges=new Game_Ages();
   for(String label:new String[]{"del2","del3","del4","followup"})trial(label);
   examine(root,"flood2");examine(root,"flood9");
 }
}
class UnionFlagsToGenerate_Manager{}
class Game_Ages { int getAgesSize(){return 14;} }
