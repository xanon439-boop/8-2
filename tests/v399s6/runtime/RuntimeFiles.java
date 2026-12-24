package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidFiles;
import com.badlogic.gdx.backends.android.DefaultAndroidFiles;
import com.badlogic.gdx.files.FileHandle;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RuntimeFiles {
    static final String TAG = "kaissreich";
    static final String DIR = "map/Earth/scenarios/";

    static void expect(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    static Field field(Class<?> owner, String name) throws Exception {
        Field result = owner.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    static void set(Object owner, String name, Object value) throws Exception {
        field(owner.getClass(), name).set(owner, value);
    }

    static Object get(Object owner, String name) throws Exception {
        return field(owner.getClass(), name).get(owner);
    }

    static boolean recordStart(Game game) throws Exception {
        var method = CampaignIdentity399s.class.getDeclaredMethod("recordStart", Game.class);
        method.setAccessible(true);
        return (Boolean) method.invoke(null, game);
    }

    static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field singleton = field(unsafe, "theUnsafe");
        return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(singleton.get(null), type));
    }

    static void configure(Path local, Path internal, boolean bundled) throws Exception {
        var backend = allocate(DefaultAndroidFiles.class);
        Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(
                AndroidFiles.class.getClassLoader(), new Class<?>[]{AndroidFiles.class}, (instance, method, args) -> {
                    if (method.getName().equals("getLocalStoragePath") || method.getName().equals("getExternalStoragePath"))
                        return local + "/";
                    String path = (String) args[0];
                    if (method.getName().equals("getFileHandle") && args[1] == com.badlogic.gdx.Files.FileType.Local) return backend.local(path);
                    if (method.getName().equals("local")) return backend.local(path);
                    if (method.getName().equals("internal")) return new AssetFile(path, internal.resolve(path).toFile());
                    if (method.getName().equals("external")) return new FileHandle(local.resolve(".external").resolve(path).toFile());
                    throw new AssertionError(method);
                });
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[]{Application.class}, (instance, method, args) -> {
                    if (method.getName().equals("getType")) return Application.ApplicationType.Android;
                    return null;
                });
        CFG.map = allocate(AoCMap.class);
        set(CFG.map, "sMAP_TAGS", List.of("Earth"));
        Game game = allocate(Game.class);
        Game_Scenarios rows = allocate(Game_Scenarios.class);
        set(rows, "lScenarios_TagsList", List.of(TAG));
        set(rows, "isInternal", List.of(bundled));
        set(game, "gameScenarios", rows);
        set(game, "iActiveProvince", -1);
        set(game, "isProvinceLoading", new AtomicBoolean());
        set(game, "isProvinceLoading2", new AtomicBoolean());
        CFG.game = game;
    }

    static final class AssetFile extends FileHandle {
        final File target;
        AssetFile(String path, File target) {
            super(path, com.badlogic.gdx.Files.FileType.Internal);
            this.target = target;
        }
        @Override public File file() { return target; }
        @Override public boolean exists() { return target.exists(); }
        @Override public boolean isDirectory() { return target.isDirectory(); }
        @Override public FileHandle child(String name) {
            return new AssetFile(path() + "/" + name, new File(target, name));
        }
        @Override public FileHandle sibling(String name) { return parent().child(name); }
        @Override public FileHandle parent() {
            int separator = path().lastIndexOf('/');
            return new AssetFile(separator < 0 ? "" : path().substring(0, separator), target.getParentFile());
        }
        @Override public FileHandle[] list() {
            File[] entries = target.listFiles();
            if (entries == null) return new FileHandle[0];
            FileHandle[] children = new FileHandle[entries.length];
            for (int i = 0; i < entries.length; i++) children[i] = child(entries[i].getName());
            return children;
        }
        @Override public java.io.InputStream read() { return new FileHandle(target).read(); }
    }

    static List<Province> loadGeometry(Game game, Path root, int count) throws Exception {
        Path fixture=root.resolve("studio-test-geometry.bin");
        if(Files.isRegularFile(fixture))return loadFixture(game,fixture,count);
        Class<?> format = Class.forName("age.of.civilizations2.jakowski.lukasz.EarthAlignment386$Table");
        var constructor = format.getDeclaredConstructor(FileHandle.class, FileHandle.class);
        constructor.setAccessible(true);
        Object table = constructor.newInstance(new FileHandle(root.resolve("Earth_6596.idx").toFile()),
            new FileHandle(root.resolve("Earth_6596.dat").toFile()));
        var original = format.getDeclaredMethod("original", int.class);
        original.setAccessible(true);
        List<Province> provinces = new ArrayList<>(count);
        for (int id = 0; id < count; id++) {
            Province_GameData2 data = (Province_GameData2) original.invoke(table, id);
            Province province = allocate(Province.class);
            province.saveProvinceData = new Save_Provinces_GameData();
            province.saveProvinceData.wastelandLevel = -1;
            var x = new ArrayList<>(data.getPointsX());
            var y = new ArrayList<>(data.getPointsY());
            x.add(x.get(x.size()-1));
            y.add(y.get(y.size()-1));
            set(province, "iProvinceID", id);
            set(province, "iPointsSize", x.size());
            set(province, "lPointsX", x);
            set(province, "lPointsY", y);
            set(province, "seaProvince", data.getLevelOfPort() < -1);
            var neighbors = (List<?>) get(data,"lNeighboringProvinces");
            set(province,"lNeighboringProvinces",neighbors);
            set(province,"iNeighboringProvincesSize",neighbors==null?0:neighbors.size());
            provinces.add(province);
        }
        set(game, "lProvinces", provinces);
        set(game, "iProvincesSize", count);
        ResourceGeometryCache.invalidate();
        return provinces;
    }

    private static List<Province> loadFixture(Game game,Path path,int count) throws Exception {
        var provinces=new ArrayList<Province>(count);
        try(var input=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
            if(input.readInt()!=count)throw new AssertionError("fixture count");
            for(int id=0;id<count;id++){
                Province province=allocate(Province.class);
                province.saveProvinceData=new Save_Provinces_GameData();
                province.saveProvinceData.wastelandLevel=-1;
                boolean sea=input.readBoolean();
                int n=input.readUnsignedShort(),m=input.readUnsignedShort();
                var xs=new ArrayList<Short>(); var ys=new ArrayList<Short>(); var links=new ArrayList<Short>();
                for(int i=0;i<n;i++)xs.add(input.readShort());
                for(int i=0;i<n;i++)ys.add(input.readShort());
                for(int i=0;i<m;i++)links.add(input.readShort());
                xs.add(xs.get(n-1));ys.add(ys.get(n-1));
                set(province,"iProvinceID",id);
                set(province,"iPointsSize",n+1);
                set(province,"lPointsX",xs);
                set(province,"lPointsY",ys);
                set(province,"seaProvince",sea);
                set(province,"lNeighboringProvinces",links);
                set(province,"iNeighboringProvincesSize",m);
                provinces.add(province);
            }
        }
        set(game,"lProvinces",provinces);
        set(game,"iProvincesSize",count);
        ResourceGeometryCache.invalidate();
        return provinces;
    }
    static String apply(Path zip, String selected) throws Exception {
        return apply(zip, selected, true);
    }

    static String apply(Path zip, String selected, boolean internal) throws Exception {
        try (var input = Files.newInputStream(zip)) {
            return ScenarioStudioImport.apply(DIR, selected, internal, input);
        }
    }

    static void prepare(Path local, Path internal) throws Exception {
        configure(local, internal, true);
        Files.createDirectories(local);
        loadGeometry(CFG.game, internal.resolve("map/Earth/data"), 6596);
        CFG.ideologiesManager = allocate(Ideologies_Manager.class);
        Ideology ideology = allocate(Ideology.class);
        set(ideology, "extraTag", "");
        set(CFG.ideologiesManager, "lIdeologies", new ArrayList<>(List.of(ideology)));
        CFG.gameAges = allocate(Game_Ages.class);
        set(CFG.gameAges, "iAgesSize", 32);
        CFG.palletManager = allocate(Pallet_Manager.class);
        CFG.eventsManager = new EventsManager();
    }

    static void select(String tag) {
        var rows = CFG.game.getGameScenarios();
        rows.loadGame_Scenarios(false);
        int index = rows.lScenarios_TagsList.indexOf(tag);
        expect(index >= 0 && !rows.getScenarioIsInternal(index), "missing local scenario " + tag);
        CFG.game.setScenarioID(index);
    }

}
