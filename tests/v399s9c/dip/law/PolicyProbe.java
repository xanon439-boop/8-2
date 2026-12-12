package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.io.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;
public final class PolicyProbe {
    private static final String PACKAGE = PolicyProbe.class.getPackageName() + ".";
    private static final int ME = 1;
    private static final int TURN = 100;
    private static final class DataFiles implements Files {
        final Map<String, String> internal = new HashMap<>();

        DataFiles(Path assets) throws Exception {
            String rule="map/Earth/scenarios/kaissreich/kaissreich_RULES.json";
            internal.put(rule,java.nio.file.Files.readString(assets.resolve(rule)));
            for (String name : List.of("parties.json", "political_rules.json", "advisors.json")) {
                internal.put("frontline/" + name,
                        java.nio.file.Files.readString(assets.resolve("frontline").resolve(name)));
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

    private static <T> T allocate(Class<T> owner) throws Exception {
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        return owner.cast(unsafe.allocateInstance(owner));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    // ------------------------------------------------------------------ 世界

    private static Civilization civilization(int id, String tag) throws Exception {
        Civilization civ = allocate(Civilization.class);
        Save_Civ_GameData data = new Save_Civ_GameData();
        data.sCivTag = tag;
        field(Civilization.class, "civGameData").set(civ, data);
        field(Civilization.class, "iCivID").setInt(civ, id);
        field(Civilization.class, "lProvinces").set(civ, new ArrayList<Integer>());
        return civ;
    }

    private static void world() throws Exception {
        List<Civilization> civs = new ArrayList<>();
        for (int id = 0; id <= 3; id++) civs.add(civilization(id, "law_" + id));
        Game game = allocate(Game.class);
        field(Game.class, "lCivs").set(game, civs);
        field(Game.class, "iCivsSize").setInt(game, civs.size());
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
        Game_Action action = allocate(Game_Action.class);
        Class<?> states = type("Game_Action$TurnStates");
        field(Game_Action.class, "activeTurnAction").set(action, field(states, "INPUT_ORDERS").get(null));
        CFG.gameAction = action;
        CFG.menuManager = new MenuManager();
        Game_Calendar.TURN_ID = TURN;
        OrderMenu.reset();
        FieldTouch.notes.clear();
        Law400.done = null;
    }

    private static Civilization me() {
        return CFG.game.getCiv(ME);
    }
    static double[] modifiers(){
        return new double[]{Law341.occComply(ME),Law341.occGarrison(ME),Law341.occManpower(ME),Law341.occOutput(ME),Law341.occResist(ME)};
    }
    static void reload(byte[] binary)throws Exception{
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(binary))) {
            me().civGameData.industry=(IndustryRules.Country) in.readObject();
        }
    }
    static void occ(Path old)throws Exception{
        world();
        reload(java.nio.file.Files.readAllBytes(old));
        check(Law341.occGarrison(ME)==1.5&&me().civGameData.industry.occStart399s9c==null,"s9b load");
        System.out.println("P01 PASS s9b serialized Country, UID 1, 50% occupation");

        for(int pass:new int[]{4,5,6,10}){
            world();
            check(Law400.doOcc(ME,2)==null,"enable strict");
            Game_Calendar.TURN_ID+=pass;
            double[] start=modifiers();
            double before=Law341.occGarrison(ME);
            System.out.printf("T=%d garrison=%.3f output=%.3f before=%s%n",pass,before,Law341.occOutput(ME),Law400.occCurrent(ME));
            check(Law400.doOcc(ME,1)==null,"switch towards lenient");
            System.out.printf("T=%d garrison=%.3f output=%.3f switched=%s%n",pass,Law341.occGarrison(ME),Law341.occOutput(ME),Law400.occCurrent(ME));
            check(Arrays.equals(start,modifiers()),"first switch");
            var rows=LawData400.rows(Law400.OCC,ME,Game_Calendar.TURN_ID);
            check(rows.get(2).status.equals(pass==10?"过渡来源":"上次选择"),"status");
            check(rows.get(2).buttons.get(0).after.contains("当前实际效果"),"confirm");
            check(LawData400.hint(Law400.OCC,ME).contains("实际效果"),"hint");
            check(LawData400.info(Law400.OCC,ME,Game_Calendar.TURN_ID).contains("上一选择"),"summary");
            check(Law400.doOcc(ME,2)==null,"back to strict");
            System.out.printf("T=%d garrison=%.3f reportedProgress=%.1f same-turn-back=%s%n",pass,Law341.occGarrison(ME),Law341.progress(ME),Law400.occCurrent(ME));
            check(Arrays.equals(start,modifiers()),"second switch");
            var bytes=new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
                out.writeObject(me().civGameData.industry);
            }
            reload(bytes.toByteArray());
            check(Arrays.equals(start,modifiers()),"reload");
            Game_Calendar.TURN_ID+=5;
            check(Math.abs(Law341.occGarrison(ME)-(before+2)/2)<1e-8,"halfway");
            Game_Calendar.TURN_ID+=5;
            check(Law341.occGarrison(ME)==2,"finish");
        }
    }
    static void advisors()throws Exception{
        world();
        Game_Scenarios rows=allocate(Game_Scenarios.class);
        field(Game_Scenarios.class,"lScenarios_TagsList").set(rows,List.of("kaissreich"));
        field(Game_Scenarios.class,"isInternal").set(rows,List.of(true));
        field(Game.class,"gameScenarios").set(CFG.game,rows);
        me().civGameData.sCivTag="ger";
        PoliticalPower.set(1,6000);
        System.out.printf("advisors=%d slots=%s tag=%s%n",Advisors.availableFor(1).size(),Arrays.toString(Advisors.slots(1)),me().getCivTag());
        check(Advisors.equip(1,0,"schacht"),"equip");
        check(PoliticalPower.get(1)==4800&&Math.abs(Advisors.ppGainBonus(1)-.12)<1e-6,"cost and bonus");
        check(Advisors.equip(1,2,"schacht"),"move");
        check(Advisors.equippedSlot(1,"schacht")==2&&Advisors.slots(1)[0]==null&&PoliticalPower.get(1)==4800,"move once");
        check(Advisors.equip(1,2,null)&&Advisors.ppGainBonus(1)==0.0,"unequip");
        Advisors.resetSession();
        check(Advisors.equip(1,2,"schacht")&&PoliticalPower.get(1)==4800,"rehire after reload");
        check(!Advisors.equip(1,1,"lin_sen"),"reject foreign");
        check(Advisors.equip(1,1,"adv_builder"),"builder");
        check(PoliticalPower.get(1)==3700&&Math.abs(Advisors.factorySpeedBonus(1)-.21)<1e-6,"sum and payment");
        System.out.printf("rehire slots=%s PP=%.1f gain=%.2f factory=%.2f%n",Arrays.toString(Advisors.slots(1)),PoliticalPower.get(1)/10.0,Advisors.ppGainBonus(1),Advisors.factorySpeedBonus(1));
    }
    static void custom(){
        String list="{\"maxSlots\":3,\"advisors\":[{\"id\":\"p\",\"name\":\"P\",\"country\":\"any\",\"costPP\":10,\"modifiers\":{\"ppGain\":-0.15,\"attack\":-0.07,\"factorySpeed\":-0.004}},{\"id\":\"q\",\"name\":\"Q\",\"country\":\"any\",\"costPP\":214748365},{\"id\":\"r\",\"name\":\"R\",\"country\":\"any\",\"costPP\":214748364}]}";
        try {
            Advisors.loadFromJson(list);
            throw new AssertionError("cost overflow accepted");
        } catch(IllegalArgumentException e) {
            if(!e.getMessage().contains("costPP")) throw e;
            System.out.println("PASS rejected costPP=214748365");
        }
        Advisors.loadFromJson(list.replace("214748365","120"));
        check(Advisors.equip(1,0,"p"),"custom");
        System.out.printf("custom UI='%s' actual ppGainBonus=%.4f attack=%.4f factorySpeed=%.4f%n", Advisors.effectsText(Advisors.get("p")), Advisors.ppGainBonus(1),Advisors.get("p").attack,Advisors.factorySpeedBonus(1));
        check(Advisors.effectsText(Advisors.get("p")).equals("PP -15% · 建造 -0.4% · 进攻 -7%"),"signs");
        String[] values=new String[4];Policy399s9c.metrics(1,values);
        System.out.println("P03 metrics="+Arrays.toString(values));
        check(values[2].equals("-15% / -0.4%")&&values[3].equals("0% / -7%"),"aggregate");
        check(Policy399s9c.signed(.21).equals("+21%")&&Policy399s9c.signed(-.000001).equals("-0.0001%"),"small");
        PoliticalPower.set(1,0);
        for(String id:List.of("r","q")){
            int cost=Advisors.get(id).costPP;
            boolean equipped=Advisors.equip(1,1,id);
            check(!equipped&&!Advisors.isHired(1,id),"rejected when broke");
            System.out.printf("custom costPP=%d tenths=%d from zero PP equipped=%s hired=%s ppAfter=%d%n",cost,cost*10,equipped,Advisors.isHired(1,id),PoliticalPower.get(1));
        }
    }
    static void playerDecision()throws Exception{
        Class<?> status=type("DecisionDesk$Status"),decision=type("DecisionDesk$Decision");
        Object militia=field(decision,"MILITIA").get(null);
        var requirement=status.getDeclaredMethod("requirement",decision);
        for(long occupied:new long[]{0,5000}){
            Object snapshot=allocate(status);
            field(status,"wartime").setBoolean(snapshot,true);
            field(status,"committed").setLong(snapshot,occupied);
            Object reason=requirement.invoke(snapshot,militia);
            System.out.printf("player wartime=true committed=%d MILITIA requirement=%s%n",occupied,reason);
            check((reason==null)==(occupied>0),"requirement");
            check(requirement.invoke(snapshot,field(decision,"FORCED_MILITIA").get(null))==null,"forced militia still available");
        }
    }
    public static void main(String[] args)throws Exception{
        Gdx.files=new DataFiles(Path.of(args[0]));occ(Path.of(args[1]));advisors();custom();playerDecision();
    }
}
