package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.lang.reflect.*;
import static age.of.civilizations2.jakowski.lukasz.TradeProbe.*;

class GameProbe {
    static Fixture build(int law,int oil) throws Exception {
        Fixture f=new Fixture(law,0);
        Province province = alloc(Province.class);
        province.saveProvinceData = alloc(Save_Provinces_GameData.class);
        province.saveProvinceData.wastelandLevel = -1;
        var army = alloc(Province_Army.class);
        army.setCivID(SELLER);
        set(province.saveProvinceData, "lArmies", List.of(army));
        set(province.saveProvinceData, "iTrueOwnerOfProvince", SELLER);
        set(f.game, "lProvinces", List.of(province));
        set(f.game, "iProvincesSize", 1);
        set(f.seller, "lProvinces", List.of(0));
        set(f.seller, "iNumOfProvinces", 1);
        set(f.seller.civGameData, "iCapitalProvinceID", 0);
        f.game.resourceDeposits = new LinkedHashMap<>();
        f.game.resourceDeposits.put(0, new int[]{0, oil, 0, 0, 0, 0});

        f.seller.civGameData.sCivTag="AAA";
        f.buyer.civGameData.sCivTag="BBB";
        Player pl=alloc(Player.class);
        pl.savePlayer=alloc(Save_Player_GameData.class);
        pl.savePlayer.iCivID=SELLER;
        set(f.game,"lPlayers",new ArrayList<>(List.of(pl)));
        set(f.game,"iPlayersSize",1);
        return f;
    }
    static void oil() throws Exception {
        for(int law:new int[]{0,1,2,3}) for (int oil:new int[]{1,2,3,4}){
            Fixture f=build(law,oil);
            var estimate=CampaignTrade.productionEstimate(SELLER);
            Class<?> dt=Class.forName("age.of.civilizations2.jakowski.lukasz.CampaignTrade$Desk");
            Object desk=alloc(dt); set(desk,"turn",TURN);
            Object fig=call(null,TradePanels399s.class,"figures",new Class[]{dt,CampaignTrade.Result.class,int.class},desk,estimate,1);
            String[] labels=(String[])call(null,TradeDeskView400.class,"figureNames",new Class[]{fig.getClass()},fig);
            String[] values=(String[])call(null,TradeDeskView400.class,"figureValues",new Class[]{fig.getClass(),boolean.class},fig,false);
            double trueGross=estimate.domestic[1]+((estimate.domesticHalfMask390&2)==0?0:.5);
            eq(trueGross,Double.parseDouble(values[4]),"gross oil");
            eq(trueGross,estimate.reservedExport399s[1]+estimate.inputs()[1],"oil split");
            int target=(int)Math.floor(trueGross*Law341.exportShare(SELLER)+1.e-8);
            System.out.printf("rawOil=%d law=%s share=%s gross=%.1f displayed=%s targetIfFullGross=%d legal=%d home=%.1f ui=%s%n",oil,Law341.TRADE[law],Law341.exportShare(SELLER),trueGross,values[4],target,estimate.reservedExport399s[1],estimate.inputs()[1],Arrays.toString(values));
        }
    }

    static void prediction() throws Exception {
        for (String mode:new String[]{"normal","embargo","noRoute","noFactories","autoOnly","newManual","manualPaused","pauseAll"}){
            Fixture f=build(0,0);
            var c=f.sellerIndustry;
            IndustryWork370.available=mode.equals("noFactories")?0:8;
            boolean disconnected=mode.equals("noRoute");
            Province a=f.game.getProvince(0);
            Province b=alloc(Province.class);
            b.saveProvinceData=alloc(Save_Provinces_GameData.class);
            var army=alloc(Province_Army.class); army.setCivID(2);
            set(b.saveProvinceData,"lArmies",List.of(army));
            set(b.saveProvinceData,"iTrueOwnerOfProvince",2);
            b.saveProvinceData.wastelandLevel=-1;
            set(f.game,"lProvinces",List.of(a,b));
            set(f.game,"iProvincesSize",2);
            set(f.buyer,"lProvinces",List.of(1));
            set(f.buyer,"iNumOfProvinces",1);
            set(f.buyer.civGameData,"iCapitalProvinceID",1);
            for (int i=0;i<2;i++) {
                Province province=f.game.getProvince(i);
                set(province,"lNeighboringProvinces",List.of((short)(1-i)));
                set(province,"iNeighboringProvincesSize", disconnected?0:1);
            }
            c.tradeIdentity="AAA";
            for(var civ:List.of(f.seller,f.buyer))set(civ,"lMilitirayAccess",List.of((byte)0,(byte)0,(byte)0));
            f.buyerIndustry.tradeIdentity="BBB";
            f.game.resourceDeposits.put(1,new int[]{0,40,0,0,0,0});
            f.buyer.civGameData.lRelation=new ArrayList<>(Arrays.asList(0f,0f,0f));
            f.seller.civGameData.lRelation=new ArrayList<>(Arrays.asList(0f,0f,0f));
            c.materialResult=f.sold;
            int prev=mode.equals("newManual")?0:3;
            int lots=mode.equals("autoOnly")?0:mode.equals("manualPaused")?-1:1;
            f.sold.deliveries.put("BBB",new int[]{0,prev,0,0,0,0});
            f.sold.imports[1]=prev;
            if(lots!=0)c.materialOrders=new HashMap<>(Map.of("BBB",new int[]{0,lots,0,0,0,0}));
            c.tradeManual323= !mode.equals("autoOnly");
            c.materialPaused=mode.equals("pauseAll");
            if(mode.equals("embargo"))f.buyerIndustry.embargo345=new HashSet<>(List.of(1));
            CampaignTrade.invalidatePreview();
            double fc=CampaignTrade.forecastFuel(SELLER);
            var cold=CampaignTrade.productionEstimate(SELLER);
            var mk=new CampaignTrade.Market(f.game,TURN+1);
            mk.allocate();
            var r=mk.results[1];
            CampaignTrade.preview(f.game,TURN);
            var warm=CampaignTrade.productionEstimate(SELLER);
            double fw=CampaignTrade.forecastFuel(SELLER);
            System.out.printf("mode=%s prev=%d lots=%d embargo=%s coldOil=%d coldFuel=%.2f marketOil=%d marketFuel=%.2f warmOil=%d warmFuel=%.2f factories=%d offer=%d route=%s%n",mode,prev,lots,Dip345.blocked(1,2),cold.imports[1],fc,r.imports[1],r.autoFuelOutput(),warm.imports[1],fw,mk.initialFactories[1],mk.results[2].domestic[1],mk.routeInfo(1,2,1)==TradeRoutes.LAND);
            boolean open=mode.equals("normal")||mode.equals("autoOnly")||mode.equals("newManual");
            eq(open?18:0,fc,"fuel output "+mode);
            eq(r.autoFuelOutput(),fc,"cold vs market");
            eq(fc,fw,"cold vs warm");
            if (open) {
                f.buyerIndustry.embargo345=new HashSet<>(List.of(1));
                CampaignTrade.invalidateCountryPreview(2);
                eq(0,CampaignTrade.forecastFuel(1),"embargo after warm preview");
                f.buyerIndustry.embargo345.clear();
                CampaignTrade.invalidateMarketPolicy399s();
                eq(18,CampaignTrade.forecastFuel(1),"resumed after embargo");
            }
        }
    }
    public static void main(String[] args)throws Exception{ oil(); prediction(); }
}
