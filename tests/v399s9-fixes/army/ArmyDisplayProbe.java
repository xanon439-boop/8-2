package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import sun.misc.Unsafe;

@SuppressWarnings({"unchecked", "rawtypes"})
public final class ArmyDisplayProbe {
    private static final String PACKAGE = ArmyDisplayProbe.class.getPackageName() + ".";
    private static final int ME = 1;
    private static final int TURN = 100;
    private static int checks;

    private static final class DataFiles implements Files {
        final Map<String, String> internal = new HashMap<>();

        DataFiles(Path assets) throws Exception {
            for (String name : List.of("generals.json", "parties.json", "political_rules.json")) {
                java.nio.file.Path p = assets.resolve("frontline").resolve(name);
                if (java.nio.file.Files.exists(p)) internal.put("frontline/" + name, java.nio.file.Files.readString(p));
            }
        }

        @Override
        public FileHandle getFileHandle(String path, FileType type) {
            Map<String, String> contents = type == FileType.Internal ? internal : Map.of();
            return new FileHandle(path, type) {
                @Override public boolean exists() { return contents.containsKey(path); }
                @Override public long lastModified() { return 0; }
                @Override public long length() { return contents.getOrDefault(path, "").length(); }

                @Override
                public String readString(String charset) {
                    if (!exists()) throw new IllegalArgumentException(path);
                    return contents.get(path);
                }
            };
        }

        @Override public FileHandle classpath(String path) { return getFileHandle(path, FileType.Classpath); }
        @Override public FileHandle internal(String path) { return getFileHandle(path, FileType.Internal); }
        @Override public FileHandle external(String path) { return getFileHandle(path, FileType.External); }
        @Override public FileHandle absolute(String path) { return getFileHandle(path, FileType.Absolute); }
        @Override public FileHandle local(String path) { return getFileHandle(path, FileType.Local); }
        @Override public String getExternalStoragePath() { return ""; }
        @Override public boolean isExternalStorageAvailable() { return true; }
        @Override public String getLocalStoragePath() { return ""; }
        @Override public boolean isLocalStorageAvailable() { return true; }
    }

    // ------------------------------------------------------------------ 反射与断言

    private static Class<?> type(String name) {
        try {
            return Class.forName(PACKAGE + name);
        } catch (ClassNotFoundException error) {
            throw new AssertionError(name, error);
        }
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name, Class<?>... types) throws Exception {
        Method method = owner.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    private static Object call(Method m, Object receiver, Object... args) throws Exception {
        try {
            return m.invoke(receiver, args);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw error;
        }
    }

    private static <T> T allocate(Class<T> owner) throws Exception {
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        return owner.cast(unsafe.allocateInstance(owner));
    }

    private static Object construct(Class<?> owner) throws Exception {
        Constructor<?> c = owner.getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void eq(Object expected, Object actual, String message) {
        checks++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + "：期望 " + expected + "，实际 " + actual);
        }
    }

    // ------------------------------------------------------------------ 世界

    private static final int SEA = 8;
    private static final int WASTE = 9;
    private static DivisionModel.State st;
    private static long nextDiv;

    private static Civilization civilization(int id) throws Exception {
        Civilization civ = allocate(Civilization.class);
        Save_Civ_GameData data = new Save_Civ_GameData();
        data.sCivTag = id == ME ? "ger" : "army_" + id;
        field(Civilization.class, "civGameData").set(civ, data);
        field(Civilization.class, "iCivID").setInt(civ, id);
        field(Civilization.class, "lProvinces").set(civ, new ArrayList<Integer>());
        return civ;
    }

    private static Province province(boolean sea, int waste) throws Exception {
        Province p = allocate(Province.class);
        field(Province.class, "seaProvince").setBoolean(p, sea);
        Save_Provinces_GameData d = new Save_Provinces_GameData();
        d.wastelandLevel = waste;
        field(Province.class, "saveProvinceData").set(p, d);
        return p;
    }

    private static void world() throws Exception {
        List<Civilization> civs = new ArrayList<>();
        for (int id = 0; id <= 3; id++) civs.add(civilization(id));
        Game game = allocate(Game.class);
        field(Game.class, "lCivs").set(game, civs);
        field(Game.class, "iCivsSize").setInt(game, civs.size());
        List<Province> provinces = new ArrayList<>();
        for (int i = 0; i < 10; i++) provinces.add(province(i == SEA, i == WASTE ? 1 : -1));
        field(Game.class, "lProvinces").set(game, provinces);
        field(Game.class, "iProvincesSize").setInt(game, provinces.size());
        Player player = allocate(Player.class);
        Save_Player_GameData saved = new Save_Player_GameData();
        saved.iCivID = ME;
        field(Player.class, "savePlayer").set(player, saved);
        field(Game.class, "lPlayers").set(game, new ArrayList<>(List.of(player)));
        CFG.game = game;
        CFG.map = allocate(AoCMap.class);
        field(AoCMap.class, "sMAP_TAGS").set(CFG.map, List.of("Earth"));
        CFG.PLAYER_TURNID = 0;
        CFG.SPECTATOR_MODE = false;
        FrontRoster.player = ME;
        Game_Action action = allocate(Game_Action.class);
        Class<?> states = type("Game_Action$TurnStates");
        field(Game_Action.class, "activeTurnAction").set(action, field(states, "INPUT_ORDERS").get(null));
        CFG.gameAction = action;
        Game_Calendar.TURN_ID = TURN;
        field(DivisionRuntime.class, "game").set(null, game);
        st = (DivisionModel.State) construct(DivisionModel.State.class);
        civs.get(ME).civGameData.divisionState = st;
        FieldTouch.notes.clear();
        Army400.done = "";
        nextDiv = 100;
        Generals.HIRED.clear();
        PoliticalPower.set(ME, 100000);
        ArmySlots.sync(st);
    }

    private static long newArmy() {
        return Create379a.empty(st);
    }

    private static DivisionModel.Division division(int province, int men) throws Exception {
        DivisionModel.Division d = (DivisionModel.Division) construct(DivisionModel.Division.class);
        d.id = nextDiv++;
        d.name = "师" + d.id;
        d.men = men;
        d.province = province;
        d.template = null;
        st.divisions.add(d);
        return d;
    }

    private static Long put(long army, DivisionModel.Division d) {
        Long id = Long.valueOf(d.id);
        if (army != 0) st.armyMembers.put(id, Long.valueOf(army));
        return id;
    }

    public static void main(String[] args)throws Exception {
        Gdx.files = new DataFiles(Path.of(args[0]));
        world();
        long a = newArmy(), b = newArmy();
        CatalogFilesAuthority.loadGenerals(Gdx.files.internal("frontline/generals.json").readString("UTF-8"));
        Generals.loaded = true;
        field(type("ScenarioCatalogs399s"), "generalScope").set(null, ScenarioRules399s.scope());
        Generals.resetSession();
        List<Generals.General> list = Army400.candidates(ME);
        Generals.General g1=list.get(0),g2=list.get(1);
        ArmyData400.Snap snap=ArmyData400.build(ME);
        for(ArmyData400.Row row : ArmyData400.generalRows(snap, a)){
            Generals.General g=(Generals.General)row.data;
            System.out.println(g.name+" atk="+g.attack+" def="+g.defense+" UI="+row.c2+" "+row.c3);
        }
        eq(null,Army400.doAppoint(ME,st,a,g1.id),"任命");
        DivisionModel.Division active=division(1,10000); put(a,active);
        for(int i=2;i<=30;i++){
            put(a,division(1,10000));
            if(i<24)continue;
            System.out.println("n="+i+" "+ArmyLimit389.bonus(i)+" realAttack="+CommandStrength376a.resolve(ME,active,true).power);
        }
        eq(null,Army400.doAppoint(ME,st,a,""),"卸任");
        System.out.println("KR scenario COMMANDERS:");
        Object catalog=field(Command375.class,"current").get(null);
        String kr=java.nio.file.Files.readString(Path.of(args[0],"map/Earth/scenarios/kaissreich/kaissreich_COMMANDERS.json"));
        call(method(Command375.class,"parse",catalog.getClass(),com.badlogic.gdx.utils.JsonValue.class),null,catalog,new com.badlogic.gdx.utils.JsonReader().parse(kr));
        Command375.CMDS=(Map)field(catalog.getClass(),"commands").get(catalog);
        Command375.TRAITS=(Map)field(catalog.getClass(),"traits").get(catalog);
        String marshal=Command375.roster(ME,'F').get(0).id;
        g1=Generals.get(marshal);
        snap=ArmyData400.build(ME);
        for(ArmyData400.Row row:ArmyData400.generalRows(snap,a)){
            Generals.General g=(Generals.General)row.data;
            if(g.id.equals(marshal)||g.id.contains("guderian")||g.id.contains("manstein"))
                System.out.println(g.name+" atk="+g.attack+" def="+g.defense+" UI="+row.c2+" "+row.c3+" correct="+Command375Ui.pct(g.attack)+","+Command375Ui.pct(g.defense));
        }
        Command375.State cmd=new Command375.State();
        Command375.Group group=new Command375.Group();
        group.armies.add(b);group.id=1L;group.marshal=g1.id;
        cmd.groups.add(group);st.command375=cmd;
        PoliticalPower.set(ME,0);
        snap=ArmyData400.build(ME);
        for(ArmyData400.Row row : ArmyData400.generalRows(snap,a)){
            Generals.General g=(Generals.General)row.data;
            if(!g.id.equals(g1.id) && g.costPP<1)continue;
            ArmyData400.Op op=ArmyData400.operations(snap,a,b,0,0,null,true,g,a).get(0);
            System.out.println(g.name+" actingMarshal="+Command375Ui.actingMarshal(ME,g.id)+" PP="+PoliticalPower.get(ME)+" row="+row.status+" row.usable="+row.usable+" op.enabled="+op.enabled+" result="+Army400.doAppoint(ME,st,a,g.id));
        }

        ArmyData400.Key key0=ArmyData400.key(ME);
        PoliticalPower.set(ME,150);
        ArmyData400.Key key1=ArmyData400.key(ME);
        if(key0.equals(key1))throw new AssertionError("政治点未刷新");
        group.marshal="";
        if(key1.equals(ArmyData400.key(ME)))throw new AssertionError("元帅未刷新");
        snap=ArmyData400.build(ME);
        boolean found=false;
        for (ArmyData400.Row row: ArmyData400.generalRows(snap,a)){
            Generals.General g=(Generals.General)row.data;
            if(g.costPP!=15 || Generals.isHired(ME,g.id))continue;
            ArmyData400.Op op=ArmyData400.operations(snap,a,b,0,0,null,true,g,a).get(0);
            if(!row.usable||!op.enabled||op.confirm==null)throw new AssertionError("刚好够应可任免");
            eq(null,Army400.doAppoint(ME,st,a,g.id),"聘用");
            eq(0,PoliticalPower.get(ME),"扣费一次");
            eq(null,Army400.doAppoint(ME,st,a,""),"卸任");
            eq(null,Army400.doAppoint(ME,st,b,g.id),"已聘用的将领可以换部队");
            eq(0,PoliticalPower.get(ME),"未重复扣费");
            found=true;
            break;
        }
        if(!found)throw new AssertionError("未完成复用");
        System.out.println("PASS PP + marshal cache, exact price and reappointment");
    }
}
