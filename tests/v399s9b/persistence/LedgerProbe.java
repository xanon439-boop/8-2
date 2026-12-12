package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.io.*;
class CFG {
    static Game game = new Game();
    static String extraRandomTag() { return "independent"; }
}
class Game {
    ReleaseState releaseState162;
    List<War_GameData> wars=new ArrayList<>();
    boolean getCivsAtWar(int a,int b){return (a==1)!=(b==1);}
    private final Civilization[] civs={null,new Civilization(1),new Civilization(2),new Civilization(3)};
    private final Province[] provinces={new Province(1),new Province(1),new Province(2),new Province(3),new Province(1),new Province(1),new Province(1),new Province(1)};
    int getCivsSize() { return civs.length; }
    Civilization getCiv(int id) { return civs[id]; }
    int getProvincesSize() { return provinces.length; }
    Province getProvince(int id) { return provinces[id]; }
    int getWarsSize(){return wars.size();}
    War_GameData getWar(int i){return wars.get(i);}
}
class Civilization {
    int id;
    Civilization(int id){this.id=id;}
    String getCivTag(){return "c"+id;}
    int getRankPosition(){return id;}
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    int getNumOfProvinces() { return 1; }
    int getProvinceID(int i) { return id; }
    int getPuppetOfCivID(){return id;}
}
class SpiritRules { static double extra(Civilization civ,int index){return 0;} }
class Hoi4Hud {static void invalidateAlerts(){}}
class WarHistory {static void observeAll(){}}
class DivisionRuntime {static boolean active(int civ){return false;}}
class Province {
    int getWasteland(){return -1;}
    int getTrueOwnerOfProvince(){return owner;}
    void setCivID(int newCiv, boolean b){civ=newCiv;}
    Save_Provinces_GameData saveProvinceData;
    int owner,civ;
    Province(int civ){owner=this.civ=civ;}
    int getCivID(){return civ;}
    boolean getSeaProvince(){return false;}
    int getNeighboringProvincesSize(){return 0;}
}
class CampaignTrade {static void invalidateCountryPreview(int civ){}}
class Game_Calendar { static int TURN_ID=1200; static int currentTurn(){return TURN_ID;} }
public class LedgerProbe {
    static void expect(boolean ok, String reason) { if(!ok) throw new AssertionError(reason); }
    static <T>T roundTrip(T original, Class<T> type) throws Exception {
        var bytes=new ByteArrayOutputStream();
        try(var out=new ObjectOutputStream(bytes)){out.writeObject(original);}
        try(var in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))){
            return type.cast(in.readObject());
        }
    }
    static void fresh() throws Exception {
        Game_Calendar.TURN_ID=1200;
        CFG.game = new Game();
        var f=IndustryRules.class.getDeclaredField("indexedGame");
        f.setAccessible(true); f.set(null,CFG.game);
        WarDiplomacyRules.reset();
        WarDiplomacyRules.ensure();
    }
    static void reload() throws Exception {
        Save_GameData_2 civs=new Save_GameData_2();
        civs.buildData();
        Save_GameData_7 wars=new Save_GameData_7();
        wars.buildData();
        civs=roundTrip(civs,Save_GameData_2.class);
        wars=roundTrip(wars,Save_GameData_7.class);
        for(int i=1;i<CFG.game.getCivsSize();i++) CFG.game.getCiv(i).civGameData=civs.lCivsData.get(i-1);
        CFG.game.wars=wars.lWars;
        WarDiplomacyRules.reset();
        WarDiplomacyRules.ensure();
    }
    static void changes(boolean sync,boolean remove) throws Exception {
        fresh();
        WarDiplomacyRules.grantReadyClaim(2,3);
        WarDiplomacyRules.setDmz(2,1500);
        if(remove) {
            WarDiplomacyRules.syncPersistence();
            WarDiplomacyRules.removeClaim(2,3);
            WarDiplomacyRules.removeDmz(2);
        }
        if(sync) WarDiplomacyRules.syncPersistence();
        System.out.print("sync="+sync+" remove="+remove+" before claim="+WarDiplomacyRules.hasValidClaim(2,3)+" DMZ="+WarDiplomacyRules.isDmz(2));
        reload();
        expect(WarDiplomacyRules.hasValidClaim(2,3)!=remove && WarDiplomacyRules.isDmz(2)!=remove, "claim or DMZ changed");
        if(!remove) {
            expect(WarDiplomacyRules.DMZ_PROVINCES.get(2)==1500,"DMZ expiry changed");
            WarDiplomacyRules.consumeClaim(2,3);
            reload();
            expect(!WarDiplomacyRules.hasValidClaim(2,3),"consumed claim restored");
        }
        System.out.println(" after consumption check claim="+WarDiplomacyRules.hasValidClaim(2,3)+" DMZ="+WarDiplomacyRules.isDmz(2));
    }
    static void capitulate(boolean reload,boolean reverse) throws Exception {
        fresh();
        var game=CFG.game;
        War_GameData war=reverse?new War_GameData(1,2):new War_GameData(2,1);
        if(reverse) war.addDefender(3); else war.addAggressor(3);
        game.wars.add(war);
        var p=IndustryRules.country(1);
        p.stock=p.equipmentStock[5]=100;
        for(int province:new int[]{0,4,5}){
            game.getProvince(province).setCivID(3,false);
            WarDiplomacyRules.recordOccupation(3,1,province);
        }
        WarDiplomacyRules.syncPersistence();
        if(reload) {
            reload();
            reload();
        }
        war=game.getWar(0);
        Game_Calendar.TURN_ID=1201;
        for(int province:new int[]{6,7}){
            game.getProvince(province).setCivID(2,false);
            WarDiplomacyRules.recordOccupation(2,1,province);
        }
        System.out.println("threshold="+WarDiplomacyRules.CAPITULATION_LOST_FRACTION+" lost="+WarDiplomacyRules.lostVPFraction(1));
        var cls=Class.forName("age.of.civilizations2.jakowski.lukasz.WarDiplomacyRules$WarLedger");
        var ledger=WarDiplomacyRules.ledger(war);
        var occ=cls.getDeclaredField("occupationBy");
        occ.setAccessible(true);
        var score=cls.getDeclaredField("score");
        score.setAccessible(true);
        System.out.println("reload="+reload+" tag="+war.WAR_TAG+" score="+score.get(ledger)+" occupation="+occ.get(ledger));
        var m=WarDiplomacyRules.class.getDeclaredMethod("checkSideCapitulations",War_GameData.class,boolean.class,cls);
        m.setAccessible(true);
        m.invoke(null,war,reverse,ledger);
        System.out.println("remaining province -> "+game.getProvince(1).getCivID()+" captured by 2="+IndustryRules.country(2).lastCaptured+" 3="+IndustryRules.country(3).lastCaptured);
        expect(game.getProvince(1).getCivID()==3 && IndustryRules.country(2).lastCaptured==0
                && IndustryRules.country(3).lastCaptured==35,"wrong capitulation recipient");
    }
    public static void main(String[] args)throws Exception {
        fresh();
        if(args[0].equals("base")){
            try(var stream=new ObjectOutputStream(new FileOutputStream(args[1]))){
                stream.writeObject(new War_GameData(2,1));
            }
            return;
        }
        try(var stream=new ObjectInputStream(new FileInputStream(args[1]))){
            var war=(War_GameData)stream.readObject();
            CFG.game.wars.add(war);
            var ledger=WarDiplomacyRules.ledger(war);
            expect(ledger.occupationBy.isEmpty(),"invented legacy occupation");
            WarDiplomacyRules.recordOccupation(2,1,0);
            reload();
            expect(WarDiplomacyRules.ledger(CFG.game.getWar(0)).occupationBy.get(1).get(2)==1,
                    "legacy war did not begin recording");
        }
        changes(false,false);
        changes(false,true);
        changes(true,false);
        changes(true,true);
        for(boolean reverse:new boolean[]{false,true}){
            capitulate(false,reverse);
            capitulate(true,reverse);
        }
        System.out.println("PASS legacy war, claim/DMZ, capitulation on both sides");
    }
}
