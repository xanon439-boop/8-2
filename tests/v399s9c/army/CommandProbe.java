package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Collections;

@SuppressWarnings({"unchecked", "rawtypes"})
public final class CommandProbe {
    private static final String PACKAGE = CommandProbe.class.getPackage().getName() + ".";
    private static final int ME = 1;
    private static final int TURN = 100;

    private static final class DataFiles implements Files {
        final Map<String, String> internal = new HashMap<>();

        DataFiles(String config)throws Exception {
            internal.put("frontline/formation_rules.json",new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(config)),"UTF-8"));
        }
        @Override
        public FileHandle getFileHandle(String path, FileType type) {
            Map<String, String> contents = type == FileType.Internal ? internal : Collections.emptyMap();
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

    private static <T> T allocate(Class<T> owner) throws Exception {
        Class<?> cl = Class.forName("sun.misc.Unsafe"); Object unsafe=field(cl,"theUnsafe").get(null);
        return owner.cast(cl.getMethod("allocateInstance", Class.class).invoke(unsafe, owner));
    }

    private static Object construct(Class<?> owner) throws Exception {
        Constructor<?> c = owner.getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }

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
        field(Game.class, "lPlayers").set(game, new ArrayList<>(java.util.Collections.singletonList(player)));
        CFG.game = game;
        CFG.map = allocate(AoCMap.class);
        field(AoCMap.class, "sMAP_TAGS").set(CFG.map, java.util.Collections.singletonList("Earth"));
        CFG.PLAYER_TURNID = 0;
        CFG.SPECTATOR_MODE = false;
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

    public static void main(String[] args)throws Exception {
        Gdx.files = new DataFiles(args[0]);
        CFG.fontArmy=new com.badlogic.gdx.graphics.g2d.BitmapFont(new com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData(),new com.badlogic.gdx.graphics.g2d.TextureRegion(),false);
        Zetvl.Configuration=allocate(Zetvl_Configuration.class);
        for(int i=0;i<=7;i++) trial(i,false);
        for(int i=0;i<=7;i++) trial(i,true);
        System.out.println("PASS A1 A2 G2 G3");
    }

    static void check(boolean ok,String label) {
        if(!ok)throw new AssertionError(label);
    }

    static void trial(int i,boolean lines)throws Exception {
        world();
        DivisionModel.Template t=DivisionModel.standard("步兵",9,0);
        t.id=1234;
        int full=t.manpower();
        System.out.println("Template full="+full);
        Province province=CFG.game.getProvince(1);
        field(Province.class,"iProvinceID").setInt(province,1);
        Province_Army owner=allocate(Province_Army.class);
        field(Province_Army.class,"iCivID").setInt(owner,ME);
        field(Province_Army.class,"iArmy").setInt(owner,9000);
        field(Save_Provinces_GameData.class,"iCivsSize").setInt(province.saveProvinceData,1);
        field(Save_Provinces_GameData.class,"lArmies").set(province.saveProvinceData,new ArrayList<>(java.util.Collections.singletonList(owner)));
        field(IndustryRules.class,"indexedGame").set(null,CFG.game);
        field(SupplyRules.class,"freeze").setInt(null,1);
        field(SupplyRules.class,"transport").set(null,new boolean[]{false,true});
        field(SupplyRules.class,"supplied").set(null,new boolean[]{false,true});
        DivisionRuntime.World r=new DivisionRuntime.World(ME);
        check(r.connected(1)&&r.safe(1)&&r.supplied(1),"fixture");
        if(lines){ line(i,full,t);return; }
        Save_Civ_GameData data=CFG.game.getCiv(ME).civGameData;
        data.mpInitialized=true;data.mpCommitted=0;
        var small=DivisionModel.standard("新三营",3,0);
        small.id=2345;
        small.validate();
        st.templates.add(small);
        var civ=CFG.game.getCiv(ME);
        province.saveProvinceData.iTrueOwnerOfProvince=ME;
        province.saveProvinceData.oPopulation=new Province_Population();
        province.saveProvinceData.oPopulation.setPopulationOfCivID(ME,1000000);
        province.saveProvinceData.oProvinceCore=new Province_Core();
        province.saveProvinceData.oProvinceCore.addNewCore(ME,0,Province_CoreType.CoreArea);
        field(Civilization.class,"iNumOfProvinces").setInt(civ,1);
        field(Civilization.class,"lProvinces").set(civ,new ArrayList<>(Collections.singletonList(1)));
        var home=division(1,full);
        home.template=t.copy();home.equipment=Equipment.recipe(t,full);Equipment.commit(home);
        data.mpCommitted=full;
        data.mpMobilizedInitialized=true;data.mpMobilizedRate=0.01;data.mpMobilizedTurn=TURN;
        if(i>=5){
            Manpower321.opening(civ);
            var trained=division(1,full); trained.template=t.copy();trained.equipment=Equipment.recipe(t,full);Equipment.commit(trained);
            data.mpCommitted+=full;
        }
        ManpowerSupport.ensure(CFG.game.getCiv(ME));
        ManpowerSupport.available(CFG.game.getCiv(ME));
        {
           var v=i>=4?home:division(1,full);
           v.template=t.copy();v.equipment=Equipment.recipe(t,v.men);Equipment.commit(v);
           v.volunteerFrom340=i>=4?0:2; v.volunteerSelf343=i<4&&(i&1)==0; v.volunteerTransit343=i>1&&i<4?3:0;
           var stock=Equipment.stock(ME,0);
           System.out.printf("case=%d before charged=%d occupiedByOpening=%d available=%d deployedOwn=%d%n",i,data.mpCommitted,Manpower321.occupiedReadOnly(IndustryRules.country(ME)),ManpowerSupport.available(civ),Vol343.deployedOwn(st));
           var mp=data.mpCommitted;
           System.out.printf("civ=%d self=%s transit=%d canDisband=%s canConvert=%s before men=%d equip=%.0f countryStock=%.0f mpCommitted=%d\n",v.volunteerFrom340,v.volunteerSelf343,v.volunteerTransit343, DivisionModel.canDisband275(v,r),TemplateWorkbench.canConvert(v,r),v.men,v.equipment[0],stock,mp);
           Class<?> panel=type("DivisionUi$Panel");
           var target=allocate(panel);
           field(panel,"c").setInt(target,ME);
           field(panel,"editor").setBoolean(target,false);
           DivisionUi.templateIndex=0;
           Class<?> outer=type("DivisionUi$Panel$44");
           var button=outer.getDeclaredConstructor(panel,DivisionModel.Division.class);
           button.setAccessible(true);
           var commit=type("DivisionUi$Panel$44$1").getDeclaredConstructor(outer,DivisionModel.Division.class);
           commit.setAccessible(true);
           var action=(Runnable)commit.newInstance(button.newInstance(target,v),v);

           var country=IndustryRules.country(ME);
           if(i<4) {
               check(!TemplateWorkbench.canConvert(v,r),"guest shown eligible");
               check(!Ai318.candidate(v,small),"AI guest eligible");
               try {
                   action.run();
                   throw new AssertionError("guest refit");
               } catch(IllegalArgumentException error) {
                   check(error.getMessage().contains("志愿军"),error.getMessage());
               }
               check(!RefitTransfer.apply(v,small,r,country,true),"batch guest commit");
               check(v.men==full&&v.equipment[0]==900&&Equipment.stock(ME,0)==stock&&data.mpCommitted==mp,"guest transfer");
               var targetBatch=small.copy();
               targetBatch.id=t.id;
               targetBatch.revision=t.revision+1;
               st.templates.add(targetBatch);
               var preview=FormationRefit.preview(ME,st,targetBatch,r);
               check(preview.total==1&&preview.candidates.containsKey(home.id)&&!preview.candidates.containsKey(v.id),"batch preview");
               FormationRefit.begin(ME,st,targetBatch,r,20);
               var batch=FormationRefit.current(st,targetBatch.id);
               check(batch.pending.containsKey(home.id)&&!batch.pending.containsKey(v.id),"batch eligibility");
               home.volunteerFrom340=2;
               check(!FormationRefit.validReview(preview,ME,st,targetBatch,r.turn()),"stale batch confirmation");
               FormationRefit.maintain(ME,st,r);
               check(!batch.pending.containsKey(home.id)&&home.men==full,"stale queued conversion");
               home.volunteerFrom340=0;
               v.volunteerFrom340=0;v.volunteerSelf343=false;v.volunteerTransit343=0;
               check(TemplateWorkbench.canConvert(v,r),"returned guest");
               check(Ai318.candidate(v,small),"AI home division blocked");
               return;
           }
           if(i==7) {
               data.mpEventLedgerInitialized=true;
               data.mpEventSpent=800;
           }
           action.run();
           DivisionRuntime.project(ME);
           long now=ManpowerSupport.available(civ);
           check(v.men==3000&&v.equipment[0]==300&&Equipment.stock(ME,0)-stock==600,"domestic equipment");
           check(data.mpCommitted==mp-6000,"committed");
           check(now==(i==4?7000:i==7?1800:1000),"available after shrink "+now);
           System.out.println("refit="+i+" available="+now+" committed="+data.mpCommitted+" free="+Manpower321.occupiedReadOnly(country));
           if(i==4)return;
           if(i==6)Manpower321.cleanup();
           check(Manpower321.occupiedReadOnly(country)==3000,"opening free");
           if(i==7)check(data.mpEventSpent==800&&data.mpEventAdjustment==0,"event refund");
           try {
               DivisionModel.recruit(st,small,1,2,r);
               throw new AssertionError("overrecruit");
           } catch(IllegalArgumentException error) {
               check(error.getMessage().contains("人力不足"),error.getMessage());
           }
           check(DivisionModel.reserved(st)==0,"reserved");
           DivisionModel.convert(st,v.id,t,r);
           check(ManpowerSupport.available(civ)==now&&Manpower321.refillAvailable(r,v)==now,"free after re-expansion");
           Manpower321.cleanup();
           check(ManpowerSupport.available(civ)==now,"cleanup");
        }
    }

    static void line(int i,int full,DivisionModel.Template t)throws Exception {
        long a=Create379a.empty(st),b=Create379a.empty(st);
        var d=division(1,full);
        d.template=t.copy();d.equipment=Equipment.recipe(t,full);Equipment.commit(d);
        if(i==1||i==2||i==4){d.volunteerFrom340=2;d.volunteerSelf343=i==1;d.volunteerTransit343=i==2?3:0;}
        var p=new BattlePlans.Plan();p.armySlot=a;p.id=9001;p.enabled=i==3;p.front.add(1);p.goals.add(2);p.enemy=2;p.units.add(d.id);
        if(i==3||i==5||i==6){st.battlePlans.add(p);st.armyMembers.put(d.id,a);}
        var q=new BattlePlans.Plan();q.armySlot=b;q.id=9002;q.front.add(1);q.enemy=2;
        var local=division(1,full);local.template=t.copy();local.equipment=Equipment.recipe(t,full);Equipment.commit(local);
        q.units.add(local.id);st.armyMembers.put(local.id,b);
        st.battlePlans.add(q);
        ArmySlots.sync(st);
        FrontRoster.open(null,q);
        boolean planned=i==3||i==5||i==6;
        String source=planned?"从战线 #9001":"从未分配师团";
        if(i==3) {
            check(OrderMenu.rows.stream().noneMatch(x->x.contains(source)),"active source shown");
        } else {
            OrderMenu.select(source);
            if(i==1||i==2) {
                check(OrderMenu.rows.stream().noneMatch(x->x.contains("师100")),"guest listed");
            } else {
                OrderMenu.select("师100");
                if(i==6)p.enabled=true;
                if(i==7)d.volunteerTransit343=3;
                OrderMenu.select("确认");
            }
        }
        boolean moved=i==0||i==4||i==5;
        check(q.units.contains(d.id)==moved,"line permission "+i);
        check(Long.valueOf(b).equals(st.armyMembers.get(d.id))==moved,"army slot "+i);
        if(i==3||i==6)check(p.enabled&&p.units.contains(d.id)&&Long.valueOf(a).equals(st.armyMembers.get(d.id)),"plan stopped");
        System.out.println("line="+i+" target="+q.units+" members="+st.armyMembers);
    }
}
