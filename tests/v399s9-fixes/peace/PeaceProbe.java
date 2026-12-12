package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.io.*;
class CFG {
    static Game game = new Game();
    static String extraRandomTag() { return "test"; }
}
class Game {
    ReleaseState releaseState162;
    boolean getCivsAtWar(int a,int b){return a!=b;}
    List<PeaceTreaty_GameData_MessageData> lPeaceTreaties = new ArrayList<>();
    private final Civilization[] civs = {null,new Civilization(),new Civilization()};
    int getCivsSize() { return civs.length; }
    Civilization getCiv(int id) { return civs[id]; }
    int getProvincesSize() { return 3; }
    Province getProvince(int id) { return new Province(id); }
}
class Civilization {
    String getCivTag(){return this == CFG.game.getCiv(1)?"a":"b";}
    int getRankPosition(){return this == CFG.game.getCiv(1)?1:2;}
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    int getNumOfProvinces() { return 1; }
    int getProvinceID(int i) { return this == CFG.game.getCiv(1)? 1: 2; }
}
class WarHistory {static void observeAll(){}}
class DivisionRuntime {static boolean active(int civ){return false;}}
class Province {
    int getWasteland(){return -1;}
    int getTrueOwnerOfProvince(){return civ;}
    void setCivID(int newCiv, boolean b){civ=newCiv;}
    Save_Provinces_GameData saveProvinceData;
    int civ;
    Province(int civ){ this.civ=civ; }
    int getCivID(){return civ;}
    boolean getSeaProvince(){return false;}
    int getNeighboringProvincesSize(){return 1;}
    int getNeighboringProvinces(int i){return 3-civ;}
}
class Save_Civ_GameData {
    IndustryRules.Country industry = new IndustryRules.Country();
}
class FrontlineRules {
    static Province province(int id) { return CFG.game.getProvince(id); }
    static boolean valid(int civ) { return civ==1 || civ==2; }
}
class CampaignTrade {
    static int invalidated;
    static void invalidateCountryPreview(int civ) { invalidated|=1<<civ; }
}
class Dip345 {
    static boolean allowed;
    static boolean lend(int from, int to){ return allowed; }
}
class Game_Calendar { static int TURN_ID=10; static int currentTurn(){return TURN_ID;} }
public class PeaceProbe {
    static boolean manual=false;
    static <T>T roundTrip(T original, Class<T> type) throws Exception {
        var bytes=new ByteArrayOutputStream();
        try(var out=new ObjectOutputStream(bytes)){out.writeObject(original);}
        try(var in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))){
            return type.cast(in.readObject());
        }
    }
    static void settle(boolean pay, int points1, int points2) throws Exception {
        settle(pay,points1,points2, -1);
    }
    static void settle(boolean pay, int points1, int points2, double atConfirmation) throws Exception {
        PeaceTreaty_GameData treaty=new PeaceTreaty_GameData();
        PeaceTreaty_Demands a=new PeaceTreaty_Demands(1,points1),b=new PeaceTreaty_Demands(2,points2);
        a.iTotalNumOfVicotryPoints=points1;
        b.iTotalNumOfVicotryPoints=points2;
        if(pay){ a.iPaysWarReparationsToCivID=2; b.lWarReparationsFromCivsID.add(1); }
        treaty.lCivsDemands_Aggressors.add(a);
        treaty.lCivsDemands_Defenders.add(b);
        PeaceTreaty_GameData_MessageData message = new PeaceTreaty_GameData_MessageData(treaty);

        PeaceTreatyTerms399s4 terms = PeaceTreatyTerms399s4.capture(treaty,null);

        if(manual){
            var zones=PeaceTreatyTerms399s4.class.getDeclaredField("manualDmz");
            zones.setAccessible(true);
            zones.set(terms, new HashSet<>(List.of(2)));
        }
        var termsField=PeaceTreaty_GameData.class.getDeclaredField("terms399s4");
        termsField.setAccessible(true);
        termsField.set(treaty,terms);
        message=roundTrip(message,PeaceTreaty_GameData_MessageData.class);
        CFG.game.lPeaceTreaties.add(message);
        var answering=PeaceIdentity399.class.getDeclaredField("answering");
        answering.setAccessible(true);
        answering.set(null,message);
        CampaignTrade.invalidated=0;
        if(atConfirmation>=0){
            var sender=IndustryRules.country(1);
            sender.equipmentStock[5]=sender.stock=atConfirmation;
        }
        PeaceIdentity399.nativeSucceeded();
        PeaceIdentity399.nativeSucceeded();
        answering.set(null,null);
    }
    static void assertFuel(IndustryRules.Country sender, IndustryRules.Country receiver, double start, double amount, double before) {
        if(sender.stock!=before-amount || receiver.stock!=start+amount ||
                sender.stock!=sender.equipmentStock[5] || receiver.stock!=receiver.equipmentStock[5] ||
                receiver.lastCaptured!=amount) throw new AssertionError("inventory or lastCaptured mismatch "+amount);
        if(amount>0) {
            if(CampaignTrade.invalidated!=6) throw new AssertionError("trade preview not invalidated");
            var out=Fuel391.period(sender,Game_Calendar.TURN_ID);
            var in=Fuel391.period(receiver,Game_Calendar.TURN_ID);
            if(out.adjustmentOut!=amount || in.adjustmentIn!=amount || out.aidOut!=0 || in.aidIn!=0)
                throw new AssertionError("fuel ledger mismatch "+out.adjustmentOut+" "+in.adjustmentIn);
            if(sender.fuelRevision391==0 || receiver.fuelRevision391==0)
                throw new AssertionError("unpublished inventory");
        }
        Game_Calendar.TURN_ID++;
        if(Equipment.stock(1,5)!=before-amount || Equipment.stock(2,5)!=start+amount)
            throw new AssertionError("fuel changed next turn");
        Game_Calendar.TURN_ID--;
    }
    static void testFrozenAmount(double atConfirmation) throws Exception {
        var sender=CFG.game.getCiv(1).civGameData.industry=new IndustryRules.Country();
        var receiver=CFG.game.getCiv(2).civGameData.industry=new IndustryRules.Country();
        sender.equipmentStock[5]=sender.stock=100;
        settle(true,0,10,atConfirmation);
        assertFuel(sender,receiver,0,Math.min(atConfirmation,30),atConfirmation);
        System.out.println("frozen=30 confirmationBalance="+atConfirmation+" paid="+receiver.lastCaptured);
    }
    static void testAid() {
        var sender=CFG.game.getCiv(1).civGameData.industry=new IndustryRules.Country();
        var receiver=CFG.game.getCiv(2).civGameData.industry=new IndustryRules.Country();
        sender.equipmentStock[5]=sender.stock=100;
        if(FuelAccounts.transfer(1,2,40)!=0) throw new AssertionError("aid gate ignored");
        Dip345.allowed=true;
        if(FuelAccounts.transfer(1,2,40)!=40) throw new AssertionError("aid declined");
        Dip345.allowed=false;
        var out=Fuel391.period(sender,Game_Calendar.TURN_ID);
        var in=Fuel391.period(receiver,Game_Calendar.TURN_ID);
        if(out.adjustmentOut!=0 || in.adjustmentIn!=0 || out.aidOut!=40 || in.aidIn!=40 || sender.stock!=60 || receiver.stock!=40)
            throw new AssertionError("aid ledger mismatch");
        System.out.println("aid permission and ledger OK");
    }
    static void check(double room, double fuel, double kit, int fromBase, int toBase) throws Exception {
        IndustryRules.Country p=CFG.game.getCiv(1).civGameData.industry=new IndustryRules.Country();
        IndustryRules.Country r=CFG.game.getCiv(2).civGameData.industry=new IndustryRules.Country();
        p.equipmentStock[5]=p.stock=fuel;
        int cap=FuelStorage.capacity(2);
        double start=cap-room;
        r.equipmentStock[5]=r.stock=start;
        p.equipmentStock[0]=kit;
        r.rifleBase350=toBase+1;
        p.rifleBase350=fromBase+1;
        r.rifleStock350=new double[5];
        p.rifleStock350=new double[5];
        p.rifleStock350[fromBase]=kit;
        settle(true,0,10);
        p=CFG.game.getCiv(1).civGameData.industry=roundTrip(p,IndustryRules.Country.class);
        r=CFG.game.getCiv(2).civGameData.industry=roundTrip(r,IndustryRules.Country.class);
        if (fuel>0) System.out.printf(Locale.ROOT,"capacity=%d receiverRoom=%.1f senderLoss=%.1f receiverGain=%.1f lastCaptured=%.1f totalLoss=%.1f%n",cap,room,fuel-p.stock,r.stock-start,r.lastCaptured,(fuel-p.stock)-(r.stock-start));
        if (fuel>0) assertFuel(p,r,start,Math.min(room,30),100);
        if (kit>0) System.out.printf("senderSlot=%d receiverBase=%d senderAfter=%s receiverAfter=%s%n",fromBase,toBase,Arrays.toString(p.rifleStock350),Arrays.toString(r.rifleStock350));
    }
    static void testCapitulation(double room) throws Exception {
        IndustryRules.Country p=CFG.game.getCiv(1).civGameData.industry=new IndustryRules.Country();
        IndustryRules.Country r=CFG.game.getCiv(2).civGameData.industry=new IndustryRules.Country();
        p.equipmentStock[5]=p.stock=100;
        double start=FuelStorage.capacity(2)-room;
        r.equipmentStock[5]=r.stock=start;
        War_GameData war=new War_GameData(2,1);
        var cls=Class.forName("age.of.civilizations2.jakowski.lukasz.WarDiplomacyRules$WarLedger");
        var ctor=cls.getDeclaredConstructor(String.class,int.class);
        ctor.setAccessible(true);
        Object ledger=ctor.newInstance("test",10);
        var m=WarDiplomacyRules.class.getDeclaredMethod("capitulateCountry",War_GameData.class,int.class,boolean.class,cls);
        m.setAccessible(true);
        CampaignTrade.invalidated=0;
        m.invoke(null,war,1,true,ledger);
        double afterWrite=p.equipmentStock[5], afterRead=Equipment.stock(1,5);
        p=CFG.game.getCiv(1).civGameData.industry=roundTrip(p,IndustryRules.Country.class);
        r=CFG.game.getCiv(2).civGameData.industry=roundTrip(r,IndustryRules.Country.class);
        if(Equipment.stock(1,5)!=afterRead) throw new AssertionError("Changed after serialization");
        System.out.printf(Locale.ROOT,"Capitulation room=%.1f senderBefore=100 senderArrayAfter=%.1f senderAfterQuery=%.1f recipientGain=%.1f lastCaptured=%.1f totalDelta=%.1f%n",room,afterWrite,afterRead,r.stock-start,r.lastCaptured,afterRead-100+(r.stock-start));
        assertFuel(p,r,start,Math.min(room,35),100);
    }
    public static void main(String[] args)throws Exception {
        var f=IndustryRules.class.getDeclaredField("indexedGame");
        f.setAccessible(true); f.set(null,CFG.game);
        for(double room:new double[]{0,0.5,35}) testCapitulation(room);
        for(double room:new double[]{0,0.5,30}) check(room,100,0,0,0);
        for(double balance:new double[]{0,15,130}) testFrozenAmount(balance);
        testAid();
        check(0,0,100,0,2);
        check(0,0,100,2,0);
        check(0,0,100,2,2);
        WarDiplomacyRules.ensure();
        for(boolean useBrush : new boolean[]{false,true}) for(int duration: new int[]{19,199,999999}){
            WarDiplomacyRules.DMZ_PROVINCES.clear();
            Game_Calendar.TURN_ID=1;
            ScenarioSetup.Data setup=new ScenarioSetup.Data();
            setup.initialDmzDuration=Map.of(2,duration);
            ScenarioDiplomacy.restoreDmz(setup,2);
            Object until=WarDiplomacyRules.DMZ_PROVINCES.get(2);
            Game_Calendar.TURN_ID=10;
            manual=useBrush;
            settle(false,10,1);
            manual=false;
            var country=IndustryRules.country(2);
            CFG.game.getCiv(2).civGameData.industry=roundTrip(country,IndustryRules.Country.class);
            WarDiplomacyRules.DMZ_PROVINCES.clear();
            var restore=WarDiplomacyRules.class.getDeclaredMethod("restoreFromSave");
            restore.setAccessible(true);
            restore.invoke(null);
            Game_Calendar.TURN_ID=41;
            System.out.println("turn=10 brush="+useBrush+" DMZ province=2 originalExpiry="+until+" afterTreaty="+WarDiplomacyRules.DMZ_PROVINCES+" saved="+IndustryRules.country(2).persistedDmz+" activeAt41="+WarDiplomacyRules.isDmz(2));
            Integer expected=Math.max((Integer)until,40);
            if(!expected.equals(WarDiplomacyRules.DMZ_PROVINCES.get(2)) ||
                    !expected.equals(IndustryRules.country(2).persistedDmz.get(2)) ||
                    WarDiplomacyRules.isDmz(2)!=(expected>41))
                throw new AssertionError("DMZ expiry mismatch "+expected);
        }
        WarDiplomacyRules.DMZ_PROVINCES.clear();
        Game_Calendar.TURN_ID=10;
        settle(false,0,0);
        System.out.println("0:0 no demands automatic DMZ applied "+WarDiplomacyRules.DMZ_PROVINCES);

    }
}
