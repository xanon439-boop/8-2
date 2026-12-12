package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.io.*;
class CFG {
    static Game game = new Game();
    static MenuManager menuManager;
    static HistoryManager historyManager = new HistoryManager();
    static String extraRandomTag() { return "independent"; }
}
class HistoryManager { void addHistoryLog(HistoryLog log){} }
class HistoryLog {}
class HistoryLog_Peace extends HistoryLog { HistoryLog_Peace(int a,int b){} }
class Game {
    int getWarID(int a,int b){return wars.indexOf(WarDiplomacyRules.findWar(a,b));}
    ReleaseState releaseState162;
    TensionBalance.Snapshot campaignTension = new TensionBalance.Snapshot();
    List<War_GameData> wars=new ArrayList<>();
    final float[][] rel=new float[6][6];
    float getCivRelation_OfCivB(int a,int b){return rel[a][b];}
    void setCivRelation_OfCivB(int a,int b,float r) {rel[a][b]=r;if(r==-100)rel[b][a]=r;}
    void whitePeace(int a,int b){setCivRelation_OfCivB(a,b,0);setCivRelation_OfCivB(b,a,0);ArmyTransit.checkAll();}
    boolean getCivsAtWar(int a,int b){return rel[a][b]<=-100;}
    void removeWarData(int id){throw new AssertionError("lost whole war");}
    private final Civilization[] civs={null,new Civilization(1),new Civilization(2),new Civilization(3),new Civilization(4),new Civilization(5)};
    private final Province[] provinces={new Province(1),new Province(1),new Province(2),new Province(3),new Province(1),new Province(1),new Province(1),new Province(1),new Province(4),new Province(5),new Province(4),new Province(5)};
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
    int getNumOfProvinces() {
        int count=0;
        for(int i=0;i<CFG.game.getProvincesSize();i++) if(CFG.game.getProvince(i).getCivID()==id) count++;
        return count;
    }
    int getProvinceID(int index) {
        for(int i=0;i<CFG.game.getProvincesSize();i++) if(CFG.game.getProvince(i).getCivID()==id && index--==0) return i;
        throw new IndexOutOfBoundsException("invalid province");
    }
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
public class StoreProbe {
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
    static void occupation(boolean load,int mode,boolean reverse)throws Exception {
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
        if(mode==3) {
            // 双边停火，但 3 号仍保留在阵营名单上。
            game.whitePeace(3,1);
        } else if(mode!=0) {
            if(mode==2) war.updateAfterUnion(2,3);
            else {
                var peace=new Event_Outcome_WhitePeace();
                peace.setCivID(3);
                peace.setCivID2(1);
                expect(peace.canMakeAction(),"white peace not available");
                peace.outcomeAction();
                expect(!game.getCivsAtWar(3,1),"3 and 1 remain enemies");
            }
            expect(!war.getIsDefender(3)&&!war.getIsAggressor(3),"not removed");
            if(mode==2) for(int province:new int[]{0,4,5}) game.getProvince(province).setCivID(2,false);
        }
        if(load) reload();
        war=game.getWar(0);
        Game_Calendar.TURN_ID=1201;
        for(int province:new int[]{6,7}){
            int c=2;
            game.getProvince(province).setCivID(c,false);
            WarDiplomacyRules.recordOccupation(c,1,province);
        }
        var cls=Class.forName("age.of.civilizations2.jakowski.lukasz.WarDiplomacyRules$WarLedger");
        var ledger=WarDiplomacyRules.ledger(war);
        var m=WarDiplomacyRules.class.getDeclaredMethod("checkSideCapitulations",War_GameData.class,boolean.class,cls);
        m.setAccessible(true);
        m.invoke(null,war,reverse,ledger);
        expect((mode==0 || mode==3) == (war.getIsDefender(3)||war.getIsAggressor(3)), "war member 3 invalid");
        System.out.print("member3="+(war.getIsDefender(3)||war.getIsAggressor(3))+" reload="+load+" mode="+mode+" reverse="+reverse+" score="+ledger.score+" occupation="+ledger.occupationBy);
        int winner=mode==0?3:2;
        int other=mode==0?2:3;
        expect(game.getProvince(1).getCivID()==winner, "wrong occupation");
        expect(IndustryRules.country(winner).lastCaptured==35 && IndustryRules.country(other).lastCaptured==0,
                "wrong recipient");
        expect(ledger.score.containsKey(3),"historical credit erased");
        if(mode==2) expect(ledger.occupationBy.get(1).get(2)>2, "union did not inherit contribution");
        if(mode==1 || mode==2) expect(!ledger.occupationBy.get(1).containsKey(3),"retired member has current credit");
        System.out.println(" remaining province -> "+game.getProvince(1).getCivID()+" captured by 2="+IndustryRules.country(2).lastCaptured+" 3="+IndustryRules.country(3).lastCaptured);
    }
    static void dmz(int other,boolean load)throws Exception {
        fresh();
        var game=CFG.game;
        game.getProvince(2).setCivID(0,false);
        game.getProvince(2).owner=0;
        var event=new EventData.DiplomacyEffect();
        event.kind=2; event.turns=300; event.province=2;
        event.mapCells=other>0?new int[]{2,3}:new int[]{2};
        event.outcomeAction();
        expect(WarDiplomacyRules.isDmz(2), "DMZ not set");
        System.out.print("DMZ reload="+load+" neutral + owned="+other+" before="+WarDiplomacyRules.DMZ_PROVINCES+" blocked="+WarDiplomacyRules.isDmz(2));
        if(load) reload();
        game.getProvince(2).setCivID(2,false);
        expect(WarDiplomacyRules.isDmzFor(2,2),"neutral zone lost");
        if(other>0) expect(WarDiplomacyRules.isDmz(3),"owned zone lost");
        System.out.println(" after="+WarDiplomacyRules.DMZ_PROVINCES+" blocked="+WarDiplomacyRules.isDmz(2)+" after acquisition by C2 = "+WarDiplomacyRules.isDmzFor(2,2));
    }
    static void multiwar(boolean load,boolean alternate)throws Exception {
        fresh();
        var game=CFG.game;
        var warA=new War_GameData(2,4);
        warA.addDefender(1);
        var warB=new War_GameData(3,5);
        warB.addDefender(1);
        game.wars.add(alternate?warB:warA);
        game.wars.add(alternate?warA:warB);
        var p=IndustryRules.country(1);
        p.stock=p.equipmentStock[5]=100;
        for(int province:new int[]{0,4,5,6,7}) {
            game.getProvince(province).setCivID(2,false);
            WarDiplomacyRules.recordOccupation(2,1,province);
        }
        if(load) reload();
        Game_Calendar.TURN_ID++;
        WarDiplomacyRules.rebuildTurnVPLookup();
        expect(WarDiplomacyRules.lostVPFraction(1)>.8,"not at threshold");
        expect(WarDiplomacyRules.ledger(game.getWar(alternate?0:1)).occupationBy.isEmpty(),"3 already occupied land");
        WarDiplomacyRules.checkAllWarsCapitulation();
        System.out.println("dual-war reload="+load+" reversed="+alternate+" remaining province -> "+game.getProvince(1).getCivID()+" captured by 2="+IndustryRules.country(2).lastCaptured+" 3="+IndustryRules.country(3).lastCaptured+" left="+IndustryRules.country(1).equipmentStock[5]);
        expect(game.getProvince(1).getCivID()==2 && IndustryRules.country(2).lastCaptured==35
                && IndustryRules.country(3).lastCaptured==0 && IndustryRules.country(1).equipmentStock[5]==65,
                "multiwar loot or province duplicated");
        reload();
        for(int i=0;i<2;i++)expect(WarDiplomacyRules.ledger(game.getWar(i)).capitulated.contains(1),
                "missing persistent surrender flag");
        Game_Calendar.TURN_ID++;
        WarDiplomacyRules.rebuildTurnVPLookup();
        WarDiplomacyRules.checkAllWarsCapitulation();
        expect(IndustryRules.country(1).equipmentStock[5]==65,"post-load surrender paid twice");
    }

    static void restored()throws Exception {
        fresh();
        var game=CFG.game;
        var war=new War_GameData(2,4);
        war.addDefender(1);
        game.wars.add(war);
        var stock=IndustryRules.country(1);
        stock.stock=stock.equipmentStock[5]=100;
        for(int cycle=0;cycle<2;cycle++){
            for(int province:new int[]{0,4,5,6,7}){
                game.getProvince(province).setCivID(2,false);
                WarDiplomacyRules.recordOccupation(2,1,province);
            }
            Game_Calendar.TURN_ID++;
            WarDiplomacyRules.rebuildTurnVPLookup();
            WarDiplomacyRules.checkAllWarsCapitulation();
            expect(stock.equipmentStock[5]==(cycle==0?65:42.25),"real defeat not settled");
            war.removeDefender(1);
            expect(!WarDiplomacyRules.ledger(war).capitulated.contains(1),"former surrender leaked");
            for(int province:new int[]{0,1,4,5,6,7}) game.getProvince(province).setCivID(1,false);
            war.addDefender(1);
        }
    }

    static void localCapitulation()throws Exception {
        fresh();
        var game=CFG.game;
        var first=new War_GameData(2,4);
        first.addDefender(1);
        var other=new War_GameData(3,5);
        other.addDefender(1);
        game.wars.add(first);
        game.wars.add(other);
        var country=IndustryRules.country(1);
        country.stock=country.equipmentStock[5]=100;
        // 随一场战争的盟主投降，不会使该国在另一场战争也立即投降。
        var a=WarDiplomacyRules.ledger(first);
        var b=WarDiplomacyRules.ledger(other);
        var m=WarDiplomacyRules.class.getDeclaredMethod("forceMinorCapitulations",War_GameData.class,
                boolean.class,a.getClass());
        m.setAccessible(true);
        m.invoke(null,first,false,a);
        expect(a.capitulated.contains(1) && !b.capitulated.contains(1),"forced peace leaked to independent war");
        expect(country.equipmentStock[5]==65 && IndustryRules.country(2).lastCaptured==35,"local settlement");
        m.invoke(null,other,false,b);
        expect(b.capitulated.contains(1) && country.equipmentStock[5]==65,"second forced settlement paid again");
    }

    public static void main(String[] args)throws Exception {
        for(int mode=0;mode<4;mode++) for(boolean load:new boolean[]{false,true})for(boolean reverse:new boolean[]{false,true})occupation(load,mode,reverse);
        dmz(0,false);dmz(0,true);dmz(1,true);
        for(boolean load:new boolean[]{false,true})for(boolean alt:new boolean[]{false,true})multiwar(load,alt);
        restored();
        localCapitulation();
        System.out.println("PASS member, union, DMZ, simultaneous settlement and re-entry");
    }
}
