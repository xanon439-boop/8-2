package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.*;
import java.lang.reflect.Proxy;
import java.nio.file.Path;

class CFG {
    static boolean local;
    static final AoCMap map = new AoCMap();
    static Throwable diagnostic;
    static void exceptionStack(Throwable e) { diagnostic=e; }
    static boolean readLocalFiles(){return local;}
    static Object deserialize(byte[] data) throws IOException, ClassNotFoundException {
        try(var in=new UTF8ObjectInputStream(new ByteArrayInputStream(data))) {return in.readObject();}
    }
}
class AoCMap { String getFile_ActiveMap_Path(){return "Earth/";} }
class PBEditSafety { static void toast(String notice){} }
class SaveManager { static String saveTag; }

class AggressionRegression {
    static final String SLOT="saves/games/Earth/test/test_2";
    static final class TypedHandle extends FileHandle {
        final File actual;
        TypedHandle(String path,File file,Files.FileType type){super(path,type);actual=file;}
        @Override public File file(){return actual;}
        @Override public boolean exists(){return actual.exists();}
        @Override public InputStream read(){return new FileHandle(actual).read();}
    }
    static void write(Path file,Object value)throws IOException {
        try(var out=new ObjectOutputStream(java.nio.file.Files.newOutputStream(file))) {out.writeObject(value);}
    }
    static void run(boolean modern,float old,Float wanted,String name)throws Exception {
        SaveSafe.beginLoad();
        CFG.diagnostic=null;
        SaveManager.saveTag="test";
        Game_Calendar.AI_AGGRESSIVNESS=old;
        if(modern)SettingsPathProbe.modern(0,0);else SettingsPathProbe.legacy(0,0);
        float observed=Game_Calendar.AI_AGGRESSIVNESS;
        if (wanted!=null) {
            if(observed!=wanted || SaveSafe.loadFailed() || CFG.diagnostic!=null || !"test".equals(SaveManager.saveTag))
                throw new AssertionError("Expected success "+name+" actual="+observed);
        } else if(observed!=old||!SaveSafe.loadFailed()||CFG.diagnostic==null||SaveManager.saveTag!=null) {
            throw new AssertionError("Expected damage and no publication "+name+" actual="+observed);
        }
        System.out.println((CFG.local?"local":"internal")+" "+(modern?"modern":"legacy")+" "+name+" read="+observed+
            " failure="+SaveSafe.loadFailed());
    }
    public static void main(String[] args)throws Exception {
        Path root=Path.of(args[0]);
        boolean baseline=args[1].equals("baseline");
        Path local=root.resolve("local"),internal=root.resolve("internal");
        Gdx.files=(Files)Proxy.newProxyInstance(Files.class.getClassLoader(),new Class<?>[]{Files.class},(o,m,a)->{
            boolean useLocal=m.getName().equals("local");
            if(!(useLocal||m.getName().equals("internal")) || useLocal!=CFG.local)throw new AssertionError("Wrong source");
            String path=(String)a[0];
            if(!SLOT.equals(path))throw new AssertionError(path);
            return new TypedHandle(path,(useLocal?local:internal).resolve(path).toFile(),useLocal?Files.FileType.Local:Files.FileType.Internal);
        });
        for(boolean source:new boolean[]{false,true}){
            CFG.local=source;
            Path slot=(source?local:internal).resolve(SLOT);
            java.nio.file.Files.createDirectories(slot.getParent());
            for(boolean modern:new boolean[]{false,true}){
                java.nio.file.Files.deleteIfExists(slot);
                Float missingAfterLow=baseline?Float.valueOf(0.25f):(modern?null:Float.valueOf(0f));
                Float missingAfterHigh=baseline?Float.valueOf(2.5f):(modern?null:Float.valueOf(0f));
                run(modern,0.25f,missingAfterLow,"missing after low");
                run(modern,2.5f,missingAfterHigh,"missing after high");
                var data=new Save_GameData2();
                data.AI_AGGRESSIVNESS=0f;write(slot,data);run(modern,2.5f,0f,"saved zero");
                data.AI_AGGRESSIVNESS=1.7f;write(slot,data);run(modern,0.25f,1.7f,"saved positive");
                if(baseline) continue;
                java.nio.file.Files.write(slot,new byte[]{1,2,3});run(modern,2.5f,null,"bad stream");
                write(slot,"incorrect");run(modern,2.5f,null,"wrong type");
                write(slot,null);run(modern,2.5f,null,"null object");
                data.AI_AGGRESSIVNESS=Float.NaN;write(slot,data);run(modern,2.5f,null,"NaN value");
                java.nio.file.Files.delete(slot);
                java.nio.file.Files.createDirectory(slot);
                run(modern,2.5f,null,"directory instead of _2");
                java.nio.file.Files.delete(slot);
            }
        }
    }
}
