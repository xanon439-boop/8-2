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
public final class ArmyProbe {
    private static final String PACKAGE = ArmyProbe.class.getPackageName() + ".";
    private static final int ME = 1;
    private static final int TURN = 100;
    private static int checks;

    private static final class DataFiles implements Files {
        final Map<String, String> internal = new HashMap<>();

        DataFiles(Path assets) throws Exception {
            for (String name : List.of("generals.json", "parties.json", "political_rules.json", "formation_rules.json")) {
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
        field(Save_Civ_GameData.class,"lRelation").set(data,new ArrayList<>(java.util.Collections.nCopies(4,0f)));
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
        ArmyDesk.turnStart(ME);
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

    static void rejected(String label, Runnable operation, String reason) {
        try {
            operation.run();
            throw new AssertionError(label+" was accepted");
        } catch (IllegalArgumentException error) {
            check(error.getMessage().contains(reason), label+" wrong refusal: "+error);
            System.out.println("refused "+label+" "+error.getMessage());
        }
    }

    static DivisionModel.State roundTrip() throws Exception {
        java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        try (java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(data)) {
            out.writeObject(st);
        }
        try (java.io.ObjectInputStream in = new java.io.ObjectInputStream(
                new java.io.ByteArrayInputStream(data.toByteArray()))) {
            return (DivisionModel.State) in.readObject();
        }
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
        Generals.General g1=list.get(0);
        eq(null, Army400.doAppoint(ME,st,a,g1.id),"任命");
        DivisionModel.Template t=DivisionModel.standard("步兵",9,0);
        t.id=1234;
        int full=t.manpower();
        System.out.println("Template full="+full);
        DivisionModel.Division first=null,second=null;
        for(int i=0;i<25;i++){
            DivisionModel.Division d=division(1,i<2?full/3:full);
            put(a,d);d.template=t;d.equipment=Equipment.recipe(t,d.men);Equipment.commit(d);
            if(i==0)first=d;
            if(i==1)second=d;
        }
        BattlePlans.Plan plan=new BattlePlans.Plan();
        plan.armySlot=a; plan.id=9001;
        plan.units.add(first.id); plan.units.add(second.id);
        st.battlePlans.add(plan); ArmySlots.sync(st);
        Province province=CFG.game.getProvince(1);
        field(Province.class,"iProvinceID").setInt(province,1);
        Province_Army owner=allocate(Province_Army.class);
        field(Province_Army.class,"iCivID").setInt(owner,ME);
        field(Province_Army.class,"iArmy").setInt(owner,213000);
        field(Save_Provinces_GameData.class,"iCivsSize").setInt(province.saveProvinceData,1);
        field(Save_Provinces_GameData.class,"lArmies").set(province.saveProvinceData,new ArrayList<>(List.of(owner)));
        field(IndustryRules.class,"indexedGame").set(null,CFG.game);
        field(SupplyRules.class,"freeze").setInt(null,1);
        field(SupplyRules.class,"transport").set(null,new boolean[]{false,true});
        field(SupplyRules.class,"supplied").set(null,new boolean[]{false,true});
        DivisionRuntime.World r=new DivisionRuntime.World(ME);
        System.out.println("Fixture connected="+r.connected(1)+" safe="+r.safe(1)+" supplied="+r.supplied(1));
        report("before",a,plan,first,second);
        double before=CommandStrength376a.resolve(ME,first,true).power;
        DivisionModel.merge(st,first.id,second.id,r);
        double immediate=CommandStrength376a.resolve(ME,first,true).power;
        check(ArmyLimit389.rosterCount(st,a)==24 && !st.armyMembers.containsKey(second.id)
                && !plan.units.contains(second.id) && immediate>before,"immediate roster/command update");
        check(first.men==6000 && first.equipment[0]==600,"surviving division");
        DivisionModel.State restored=roundTrip();
        check(ArmyLimit389.rosterCount(restored,a)==24 && !restored.armyMembers.containsKey(second.id)
                && !restored.battlePlans.get(0).units.contains(second.id),"merged ID persisted after save/reload");
        DivisionModel.clean(st);
        DivisionRuntime.project(ME);
        report("afterMergeCleanProject",a,plan,first,second);
        check(st.divisions.size()==24 && ArmyLimit389.rosterCount(st,a)==24 && !plan.units.contains(second.id),"unexpected post-merge status");
        Game_Calendar.TURN_ID+=1;
        report("nextTurnPreSync",a,plan,first,second);
        ArmyDesk.turnStart(ME);
        report("afterTurnStart",a,plan,first,second);
        check(ArmyLimit389.rosterCount(st,a)==24&&!plan.units.contains(second.id),"sync did not repair");
        check(immediate==CommandStrength376a.resolve(ME,first,true).power,"command multiplier drift");
        DivisionModel.Division visitor=division(1,full/3);
        visitor.template=t.copy(); visitor.equipment=Equipment.recipe(t,visitor.men);Equipment.commit(visitor);
        visitor.volunteerFrom340=2; visitor.volunteerSelf343=true;visitor.volunteerTransit343=3;
        System.out.println("incoming visitor in DivisionModel.at="+DivisionModel.at(st,1).contains(visitor)+" native deploy="+Vol343.deployedOwn(st)+" all="+DivisionModel.deployed(st)+" volunteer="+visitor.volunteerFrom340+" transit="+visitor.volunteerTransit343+" controllable="+Army378Ops.fieldUnit(visitor,ME,ME)+" canDisband="+DivisionModel.canDisband275(visitor,r));
        System.out.println("try Army400.doAssign="+Army400.doAssign(ME,st,a,List.of(visitor.id),new int[1]));
        final DivisionModel.Division own=first;
        Save_Civ_GameData data=CFG.game.getCiv(ME).civGameData;
        data.mpInitialized=true; data.mpCommitted=216000;
        double stock=Equipment.stock(ME,0);
        rejected("guest into own",()->DivisionModel.merge(st,own.id,visitor.id,r),"志愿军");
        rejected("own into guest",()->DivisionModel.merge(st,visitor.id,own.id,r),"志愿军");
        check(Vol343.deployedOwn(st)==213000 && DivisionModel.find(st,visitor.id)==visitor
                && visitor.volunteerFrom340==2 && visitor.men==3000 && own.men==6000
                && visitor.equipment[0]==300 && own.equipment[0]==600 && plan.units.contains(own.id),
                "visitor merged or mutated");
        DivisionModel.Division persisted=DivisionModel.find(roundTrip(),visitor.id);
        check(persisted.volunteerFrom340==2 && persisted.volunteerTransit343==3 && persisted.volunteerSelf343
                && persisted.equipment[0]==300 && persisted.men==3000,"visitor state lost on serialization");
        Map<Long,DivisionModel.Division> batch=new java.util.LinkedHashMap<>();
        batch.put(own.id,own);
        check(ArmyEdits399s9b.unchanged(st,r,batch),"domestic preview");
        batch.put(visitor.id,visitor);
        check(!ArmyEdits399s9b.unchanged(st,r,batch) && own.men==6000 && st.divisions.contains(own),
                "mixed batch must reject before first change");
        for(int i=0;i<4;i++){
            DivisionModel.Division guest=division(1,full);
            guest.template=t.copy();guest.equipment=Equipment.recipe(t,guest.men);Equipment.commit(guest);
            guest.volunteerFrom340=2;guest.volunteerSelf343=(i&1)==0;guest.volunteerTransit343=(i&2)==0?0:3;
            check(!DivisionModel.canDisband275(guest,r),"visitor appears in disband preview");
            rejected("guest self="+guest.volunteerSelf343+" transit="+guest.volunteerTransit343,
                    ()->DivisionModel.disband(st,guest.id,r),"志愿军");
            check(DivisionModel.find(st,guest.id)==guest && guest.men==full && guest.equipment[0]==900
                    && Equipment.stock(ME,0)==stock && data.mpCommitted==216000,"visitor equipment/manpower changed");
        }
        DivisionModel.Division returning=division(1,full/3);
        returning.template=t.copy();returning.equipment=Equipment.recipe(t,returning.men);Equipment.commit(returning);
        returning.volunteerTransit343=3;
        rejected("return transit",()->DivisionModel.disband(st,returning.id,r),"志愿军");
        returning.volunteerTransit343=0;
        check(DivisionModel.canDisband275(returning,r),"return completed but cannot disband");
        DivisionModel.disband(st,returning.id,r);
        check(Equipment.stock(ME,0)==stock+300 && !st.divisions.contains(returning),"own disband refund");
        DivisionModel.Division local=division(1,full/3),locked=division(1,full/3);
        for(DivisionModel.Division d:new DivisionModel.Division[]{local,locked}){
            d.template=t.copy();d.equipment=Equipment.recipe(t,d.men);Equipment.commit(d);
        }
        put(a,local);put(b,locked);
        BattlePlans.Plan active=new BattlePlans.Plan();
        active.armySlot=b; active.id=9002; active.enabled=true; active.front.add(1);
        active.units.add(locked.id); st.battlePlans.add(active); ArmySlots.sync(st);
        String blocked=Army400.doAssign(ME,st,a,List.of(locked.id),new int[1]);
        System.out.println("active source plan enabled="+active.enabled+" moving="+locked.moving+" assign="+blocked);
        check(blocked!=null&&blocked.contains("暂停计划"),"assignment lock");
        rejected("locked source",()->DivisionModel.merge(st,local.id,locked.id,r),"暂停");
        rejected("locked destination",()->DivisionModel.merge(st,locked.id,local.id,r),"暂停");
        check(active.enabled && active.units.contains(locked.id) && local.men==3000 && locked.men==3000
                && local.equipment[0]==300 && locked.equipment[0]==300 && st.armyMembers.get(locked.id).equals(b)
                && st.armyMembers.get(local.id).equals(a),"blocked cross-army merge changed state");
        active.enabled=false;
        DivisionModel.merge(st,local.id,locked.id,r);
        check(active.units.isEmpty() && !active.enabled && local.men==6000 && local.equipment[0]==600
                && !st.armyMembers.containsKey(locked.id),"paused cross-army merge failed");
        DivisionModel.Division x=division(1,full/3),y=division(1,full/3);
        for (DivisionModel.Division v:new DivisionModel.Division[]{x,y}) {
            v.template=t.copy();v.equipment=Equipment.recipe(t,v.men);Equipment.commit(v);
        }
        DivisionModel.merge(st,x.id,y.id,r);
        check(x.men==6000 && x.equipment[0]==600 && !st.divisions.contains(y),"unassigned merge failed");
        DivisionModel.Division loss=division(1,full);
        loss.template=t.copy();loss.equipment=Equipment.recipe(t,loss.men);Equipment.commit(loss);loss.supplies=1;
        for(int i=1;i<=10;i++) {
            int old=loss.men;
            double gear=loss.gear, carried=loss.supplies;
            int lost=DivisionModel.battleLoss(loss,old,0,0);
            Equipment.sync(loss);
            check(old-loss.men==lost && lost<=old/5 && loss.gear<=gear && loss.gear>=0 && loss.supplies<=carried && loss.supplies>=0,"battle loss consistency");
            check(Math.abs(loss.gear-.1*loss.men)<1e-6 && Math.abs(loss.supplies-loss.men/(double)full)<1e-6,"equipment proportion");
            if(i==1||i==10)System.out.println("loss pass="+i+" remaining="+loss.men+" gear="+loss.gear+" carried="+loss.supplies);
        }
        DivisionModel.State single=(DivisionModel.State)construct(DivisionModel.State.class);
        single.divisions.add(first);
        first.supplies=0;
        for(int i=1;i<=16;i++){
            Game_Calendar.TURN_ID++;
            boolean available=i>14;
            field(SupplyRules.class,"transport").set(null,new boolean[]{false,available});
            field(SupplyRules.class,"supplied").set(null,new boolean[]{false,available});
            double prev=first.gear;
            DivisionLogistics.maintain(single,r);
            check(first.supplyShortage==(available?0:Math.min(12,i)),"shortage clock");
            check(available?first.gear==prev:first.gear<prev,"shortage wear");
            if(i==1||i>=12)System.out.println("upkeep turn="+Game_Calendar.TURN_ID+" connected="+available+" shortage="+first.supplyShortage+" gear="+first.gear+" carried="+first.supplies);
        }
        int expected=25;
        for (DivisionModel.Division survivor : new DivisionModel.Division[]{own,local}) {
            DivisionModel.Division remnant=DivisionModel.find(st,expected==25?102:103);
            remnant.men=full/3;
            remnant.equipment=Equipment.recipe(t,remnant.men);
            Equipment.commit(remnant);
            check(ArmyLimit389.rosterCount(st,a)==expected,"baseline count before repeated merge");
            double totalGear=survivor.equipment[0]+remnant.equipment[0];
            DivisionModel.merge(st,survivor.id,remnant.id,r);
            expected--;
            check(ArmyLimit389.rosterCount(st,a)==expected && !st.armyMembers.containsKey(remnant.id)
                    && survivor.men==full && survivor.equipment[0]==totalGear,"repeat merge roster and equipment");
            check(CommandStrength376a.resolve(ME,own,true).power==immediate,"below-cap command changed");
        }
        System.out.println("PASS A1 A2 A3 and battle/supply controls checks="+checks);
    }
    static void report(String tag,long a,BattlePlans.Plan plan,DivisionModel.Division first, DivisionModel.Division second) {
        System.out.println(tag+" turn="+Game_Calendar.TURN_ID+" live="+st.divisions.size()+" roster="+ArmyLimit389.rosterCount(st,a)+" removedMember="+st.armyMembers.get(second.id)+" plan="+plan.units+" attack="+CommandStrength376a.resolve(ME,first,true).power+" first.men="+first.men);
    }
}
