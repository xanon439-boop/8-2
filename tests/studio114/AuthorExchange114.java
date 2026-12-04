package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidFiles;
import com.badlogic.gdx.backends.android.DefaultAndroidFiles;
import com.badlogic.gdx.files.FileHandle;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.*;

public final class AuthorExchange114 {
    static final String TAG = "kaissreich";
    static final String DIR = "map/Earth/scenarios/";

    static void expect(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    static void configure(Path local, Path internal, boolean bundled) throws Exception {
        CFG.map.path = "Earth/";
        var backend = allocate(DefaultAndroidFiles.class);
        Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(
                AndroidFiles.class.getClassLoader(), new Class<?>[]{AndroidFiles.class}, (instance, method, args) -> {
                    if (method.getName().equals("getLocalStoragePath") || method.getName().equals("getExternalStoragePath"))
                        return local + "/";
                    String path = (String) args[0];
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
            Province province = ActualGameFailureProbe.allocate(Province.class);
            province.saveProvinceData = new Save_Provinces_GameData();
            province.saveProvinceData.wastelandLevel = -1;
            var x = new ArrayList<>(data.getPointsX());
            var y = new ArrayList<>(data.getPointsY());
            x.add(x.get(x.size()-1));
            y.add(y.get(y.size()-1));
            ActualGameFailureProbe.set(province, "iProvinceID", id);
            ActualGameFailureProbe.set(province, "iPointsSize", x.size());
            ActualGameFailureProbe.set(province, "lPointsX", x);
            ActualGameFailureProbe.set(province, "lPointsY", y);
            ActualGameFailureProbe.set(province, "seaProvince", data.getLevelOfPort() < -1);
            var neighbors = (List<?>) ActualGameFailureProbe.get(data,"lNeighboringProvinces");
            ActualGameFailureProbe.set(province,"lNeighboringProvinces",neighbors);
            ActualGameFailureProbe.set(province,"iNeighboringProvincesSize",neighbors==null?0:neighbors.size());
            provinces.add(province);
        }
        ActualGameFailureProbe.set(game, "lProvinces", provinces);
        ActualGameFailureProbe.set(game, "iProvincesSize", count);
        ResourceGeometryCache.invalidate();
        return provinces;
    }

    private static List<Province> loadFixture(Game game,Path path,int count) throws Exception {
        var provinces=new ArrayList<Province>(count);
        try(var input=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
            if(input.readInt()!=count)throw new AssertionError("fixture count");
            for(int id=0;id<count;id++){
                Province province=ActualGameFailureProbe.allocate(Province.class);
                province.saveProvinceData=new Save_Provinces_GameData();
                province.saveProvinceData.wastelandLevel=-1;
                boolean sea=input.readBoolean();
                int n=input.readUnsignedShort(),m=input.readUnsignedShort();
                var xs=new ArrayList<Short>(); var ys=new ArrayList<Short>(); var links=new ArrayList<Short>();
                for(int i=0;i<n;i++)xs.add(input.readShort());
                for(int i=0;i<n;i++)ys.add(input.readShort());
                for(int i=0;i<m;i++)links.add(input.readShort());
                xs.add(xs.get(n-1));ys.add(ys.get(n-1));
                ActualGameFailureProbe.set(province,"iProvinceID",id);
                ActualGameFailureProbe.set(province,"iPointsSize",n+1);
                ActualGameFailureProbe.set(province,"lPointsX",xs);
                ActualGameFailureProbe.set(province,"lPointsY",ys);
                ActualGameFailureProbe.set(province,"seaProvince",sea);
                ActualGameFailureProbe.set(province,"lNeighboringProvinces",links);
                ActualGameFailureProbe.set(province,"iNeighboringProvincesSize",m);
                provinces.add(province);
            }
        }
        ActualGameFailureProbe.set(game,"lProvinces",provinces);
        ActualGameFailureProbe.set(game,"iProvincesSize",count);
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

    static void reject(Path zip, String source, String error) throws Exception {
        try {
            apply(zip, source);
        } catch (IOException failure) {
            expect(failure.getMessage().contains(error), failure.getMessage());
            System.out.println("REJECT " + zip.getFileName() + " · " + failure.getMessage());
            return;
        }
        throw new AssertionError("unexpectedly imported " + zip);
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
    }

    static void select(String tag) {
        var rows = CFG.game.getGameScenarios();
        rows.loadGame_Scenarios(false);
        int index = rows.lScenarios_TagsList.indexOf(tag);
        expect(index >= 0 && !rows.getScenarioIsInternal(index), "missing local scenario " + tag);
        CFG.game.setScenarioID(index);
    }

    public static void main(String[] args) throws Exception {
        Path base = Paths.get(args[0]), internal = base.resolve("internal");
        boolean upgraded = args[1].equals("true");
        String source = args[2];
        Path local = base.resolve(upgraded ? "local-upgraded-"+source : "local-original-"+source);
        prepare(local, internal);
        Path pack = base.resolve(source+"-new-edited.zip");
        if (!upgraded) {
            reject(pack, source, "新剧本包与当前所选地图模板或新剧本标签不符");
            expect(!Files.exists(local.resolve(DIR + "offline-authored")), "old importer created new target");
        } else {
            reject(base.resolve(source+"-tampered.zip"), source, "改件校验不符");
            expect(!Files.exists(local.resolve(DIR + "offline-authored")), "bad hash published");
            if (source.equals("1440")) {
                reject(base.resolve(source+"-bad-template.zip"), source, "旧模板的原始校验不符");
                expect(!Files.exists(local.resolve(DIR + "offline-authored")), "wrong template published");
            }
            expect(apply(pack, source).equals("offline-authored"), "wrong new tag");
            select("offline-authored");
            var rows = CFG.game.getGameScenarios();
            var data = ScenarioMapFiles.loadStartupSelected(CFG.game, rows);
            expect(data.main.getCivSize() == 2 && data.main.getCivTag(0).equals("GER")
                    && data.main.getCivTag(1).equals("FRA"), "two nations lost");
            expect(data.owners.get(11) == 1 && data.owners.get(12) == 2 && data.owners.get(13) == 2,
                   "authored owners lost");
            String layout = ResourceDeposits.mapKey(CFG.game) + ":shape-" + ResourceDeposits.stableGeometry(CFG.game);
            expect(ScenarioStudioData.layout(data.main.depositsMapKey).equals(layout), "layout not stamped");
            if (source.equals("1440")) expect(data.main.resourceEdits148 != null
                    && ((int[]) data.main.resourceEdits148.get(13))[0] == -5, "edited resource amount lost");
            ScenarioEvents399s.load(rows);
            expect(CFG.eventsManager.eventsGD.lEvents.size() == 1, "authored event lost");
            var readback = base.resolve(source+"-new-edited-readback.zip");
            try (var output = Files.newOutputStream(readback)) {
                ScenarioStudioExport.write(Gdx.files.local(DIR + "offline-authored"), DIR, "offline-authored", output);
            }
            expect(!Files.exists(local.resolve(DIR+"offline-authored/author-attachment.dat")), "inherited private attachment");
            reject(pack, source, "新剧本标签已存在");
            System.out.println("NEW-EDITED " + source + " · " + layout + " · " + data.owners.size()
                    + " · 2 nations/3 authored provinces/1 native event");
        }
        expect(apply(base.resolve(source+"-copy.zip"), source).equals("author-clone"), "copy stopped working");
        expect(new String(Files.readAllBytes(local.resolve(DIR+"author-clone/author-attachment.dat")), java.nio.charset.StandardCharsets.UTF_8).equals("author attachment"),
                "copy lost the unknown author attachment");
        if (source.equals("kaissreich")) {
            expect(apply(base.resolve("blank-zip.zip"), TAG).equals("workflow_try"), "legacy blank stopped working");
            expect(apply(base.resolve("edited.zip"), TAG).equals(TAG), "legacy patch stopped working");
        }
        System.out.println("COMPAT " + source + " · selected game importer " + (upgraded ? "new" : "old"));
    }
}
