package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.TradeFixture.*;
public class Roll {
    static int[] arr(int i,int v){int[] a=new int[6];a[i]=v;return a;}
    static Fixture world(int t,int raw,int demand,int limit,int lots, boolean auto,boolean paused,int mask) throws Exception {
        Fixture f=new Fixture(t,84,limit,0,0,0,0f,0f);
        var c=f.countries[1];
        c.tradeManual323=!auto;
        c.materialPaused=paused;
        c.tradeNoAuto324=mask;
        c.materialOrders=new HashMap<>(Map.of("SELL",arr(raw,lots)));
        var r=f.receipts[1];
        f.receipts[3].domestic[raw]=168;
        f.receipts[3].reservedExport399s[raw]=84;
        if(raw==0) {r.workloads[0]=demand/2.0; r.equipmentLines[0]=true;}
        if(raw==1){r.workloads[5]=demand; r.fuelCapacity=500; r.fuelRoom=500; r.preciseOil234=true;}
        method(CampaignTrade.class,"finishDemand",CampaignTrade.Result.class).invoke(null,r);
        return f;
    }
    static void sailing() throws Exception {
        for (int raw:new int[]{0,1})for(double loss:new double[]{0,.25})for(int lots:new int[]{2,3}) {
            Fixture f=world(101,raw,16,4,lots,false,false,0);
            var route=new TradeRoutes.Route(11,22,13,loss);
            f.paths.put("1/3/false/",route);
            var r=f.receipts[1];
            if(raw==0) {
                r.domestic[0]=100; r.reservedExport399s[0]=50; r.workloads[0]=33;
                method(CampaignTrade.class,"finishDemand",CampaignTrade.Result.class).invoke(null,r);
            }
            int offer=f.market.purchaseOffers(1,raw).get(0).units;
            f.market.allocate();
            int landed=loss>0&&lots==2?12:16;
            equal(r.imports[raw],landed,"sea received");
            equal(f.receipts[3].exports[raw],loss>0&&lots==3?21:16,"sea dispatched");
            equal(r.importFactories,loss>0&&lots==3?3:2,"sea paid");
            System.out.printf("sea raw=%d loss=%.2f order=%d requested=16 offer=%d dispatched=%d buy=%d balance=%d hulls=%d paid=%d portRoom=%s%n",
                    raw,loss,lots,offer,f.receipts[3].exports[raw],r.imports[raw],r.balance(raw),20-f.market.ships[1],r.importFactories,f.market.routes.portRoom);
        }
    }
    static void reorder() throws Exception {
        Class<?> deskType=Class.forName(CampaignTrade.class.getName()+"$Desk");
        Class<?> cargo=Class.forName("age.of.civilizations2.jakowski.lukasz.TradeCargo9b");
        for(int raw:new int[]{0,1})for(int need:new int[]{6,16}) {
            Fixture f=world(102,raw,need,1,1,false,false,0);
            f.paths.put("1/3/false/",new TradeRoutes.Route(11,22,13,.30));
            f.market.ships[1]=2;
            f.market.allocate();
            equal(f.receipts[1].imports[raw],6,"prior sale");
            Object desk=allocate(deskType);
            set(desk,"market",f.market); set(desk,"civ",1);set(desk,"country",f.countries[1]);
            Object suggestion=method(cargo,"suggest",deskType,int.class,String.class).invoke(null,desk,raw,"SELL");
            String label=(String)method(cargo,"label",String.class).invoke(suggestion,"");
            String expected=need==6?"1 批":"3 批 · 预计可到 6/16";
            check(label.equals(expected),"order after 30% loss "+label);
            equal(f.market.ships[1],0,"quoted ships");
            equal(f.market.routes.portRoom.get(11),39,"quoted port");
            equal(f.market.factories[1],0,"quoted workers");
        }
        System.out.println("PASS reordering excludes old sea carry and retains real bookings");
    }
    static void prepaid() throws Exception {
        for(int raw:new int[]{0,1})for(boolean subject:new boolean[]{false,true})for(boolean paused:new boolean[]{false,true})for(boolean noShips:new boolean[]{false,true}) {
            Fixture f=world(102,raw,1,1,1,true,paused,0);
            if(subject) f.game.getCiv(3).civGameData.iPuppetOfCivID=1;
            f.countries[1].materialStockTargets148=arr(raw,5);
            var r=f.receipts[1]; if(raw==1)r.oilLimit235=6;
            f.paths.put("1/3/false/",new TradeRoutes.Route(11,22,13,.25));
            f.market.routes.portRoom.put(11,1);
            f.market.routes.portRoom.put(22,1);
            f.market.ships[1]=noShips?0:2;
            boolean blocked=paused||noShips;
            f.market.allocate();
            equal(r.imports[raw],blocked?0:6,"sea prepaid arrived");
            equal(f.receipts[3].exports[raw],blocked?0:8,"sea prepaid packed");
            equal(r.importFactories,blocked?0:1,"sea prepaid price");
            equal(f.market.ships[1],noShips?0:paused?2:0,"sea prepaid ships");
            equal(f.market.routes.portRoom.get(11),blocked?1:0,"sea prepaid from");
            equal(f.market.routes.portRoom.get(22),blocked?1:0,"sea prepaid to");
            CampaignTrade.saveStock(f.countries[1],r,false);
            check(stored(f.countries[1],raw)==(blocked?0:5),"sea stock");
        }
        System.out.println("PASS sea prepaid, paused and subject");
    }
    static void splitOrder() throws Exception {
        for(int raw:new int[]{0,1})for(int target:new int[]{0,7,8})for(int demand:new int[]{0,1,3,8})for(int lots:new int[]{1,2}) {
            var f=world(102,raw,demand,2,lots,false,false,0);
            var c=f.countries[1]; c.materialStockTargets148=arr(raw,target);
            var r=f.receipts[1]; if(raw==1) r.oilLimit235=target+1;
            if(raw==0) {
                r.domestic[0]=100; r.reservedExport399s[0]=50; r.workloads[0]=(50+demand)/2.0;
                method(CampaignTrade.class,"finishDemand",CampaignTrade.Result.class).invoke(null,r);
            }
            f.market.allocate();
            CampaignTrade.saveStock(c,r,false);
            double stock=(c.materialStock148==null?0:c.materialStock148[raw])+(raw==1?c.oilCarry234:0);
            int delivered=Math.min(demand+target,lots*8);
            equal(r.imports[raw],delivered,"stock received");
            equal(f.receipts[3].exports[raw],delivered,"stock dispatched");
            equal(r.importFactories,(delivered+7)/8,"stock price");
            check(stock==Math.max(0,delivered-demand),"stored");
            System.out.printf("split raw=%d need=%d reserve=%d order=%d max=%d packed=%d buy=%d stored=%.2f paid=%d%n",
                raw,demand,target,lots,Math.min(demand+target,lots*8),f.receipts[3].exports[raw],r.imports[raw],stock,r.importFactories);
        }
    }
    static double stored(IndustryRules.Country c,int raw){
        return (c.materialStock148==null?0:c.materialStock148[raw])+(raw==1?c.oilCarry234:0);
    }
    static void rolling(int raw) throws Exception {
        int packed=0,received=0,workers=0,hulls=0,blocked=0;
        double used=0,cut=0,local=0;
        IndustryRules.Country last=null;
        for(int turn=1; turn<=600; turn++){
            int target=turn%7+3;
            boolean embargo=turn%17==0, lostRoute=turn%11==0;
            boolean sea=!lostRoute && turn%3==0, pause=turn%13==0;
            int budget=turn%5;
            var f=world(100+turn,raw,turn%17+1,budget,3,false,pause,0);
            var c=f.countries[1];
            if(last!=null){
                c.materialStock148=last.materialStock148;
                c.oilCarry234=last.oilCarry234;
                c.materialResult=last.materialResult;
            }
            double opening=stored(c,raw);
            c.materialStockTargets148=arr(raw,target);
            if(embargo) f.countries[3].embargo345=new HashSet<>(List.of(1));
            if(lostRoute)f.paths.put("1/3/false/",null);
            if(sea)f.paths.put("1/3/false/",new TradeRoutes.Route(11,22,13,.25));
            var r=f.receipts[1];
            r.stockAtOpening=c.materialStock148;
            r.stockOilRemainder=c.oilCarry234;
            if(raw==1) {
                r.oilLimit235=target+1;
                r.workloads[5]-=.375;
                r.automaticFuel233=true;
            }
            r.domestic[raw]=turn%10;
            r.reservedExport399s[raw]=r.domestic[raw]/2;
            if(raw==1 && turn%2==1) r.domesticHalfMask390|=2;
            method(CampaignTrade.class,"finishDemand",CampaignTrade.Result.class).invoke(null,r);
            f.market.allocate();
            var s=f.receipts[3];
            check(r.importFactories==s.exportFactories && r.importFactories+f.market.factories[1]==budget,"factories "+turn);
            check(s.exports[raw]>=r.imports[raw] && s.exports[raw]<=84,"seller pool "+turn);
            int labour=r.importFactories;
            check(f.market.ships[1]+(sea?2*labour:0)==20,"convoys "+turn);
            check((Integer)f.market.routes.portRoom.get(11)+(sea?labour:0)==40 && (Integer)f.market.routes.portRoom.get(22)+(sea?labour:0)==40,"berths "+turn);
            if(embargo||lostRoute||pause||budget==0) { check(labour==0&&s.exports[raw]==0,"blocked "+turn); blocked++; }
            double spend=raw==1?r.workloads[5]*r.factors[5]:Math.ceil(r.workloads[0]*2*r.factors[0]-1e-8);
            check(Math.abs(r.autoFuelOutput()-(raw==1?6*spend:0))<1e-7,"fuel "+turn);
            double home=r.domestic[raw]-r.reservedExport399s[raw]+(raw==1 && turn%2==1?.5:0.0);
            double expected=opening+home+r.imports[raw]-spend;
            double cap=raw==1?target:Math.max(opening,target);
            check(expected>=-1e-7,"negative "+turn);
            cut+=Math.max(0,expected-cap);
            expected=Math.min(cap,Math.max(0,expected));
            c.materialResult=r;
            CampaignTrade.saveStock(c,r,false);
            check(Math.abs(stored(c,raw)-expected)<1e-7,"stock "+turn+" expected "+expected+" got "+stored(c,raw));
            CampaignTrade.saveStock(c,r,false);
            check(Math.abs(stored(c,raw)-expected)<1e-7,"resave "+turn);
            last=c;
            packed+=s.exports[raw];received+=r.imports[raw];workers+=labour;hulls+=20-f.market.ships[1];
            local+=home;used+=spend;
        }
        check(Math.abs(local+received-used-cut-stored(last,raw))<1e-7,"sum mismatch");
        System.out.printf("PASS 600 turns raw=%d blocked=%d packed=%d landed=%d losses=%d workers=%d hulls=%d home=%.3f spend=%.3f aboveCap=%.3f end=%.3f fuelOutput=%.3f%n",raw,blocked,packed,received,packed-received,workers,hulls,local,used,cut,stored(last,raw),raw==1?6*used:0.0);
    }
    public static void main(String[] args)throws Exception {
        for(int i:new int[]{0,1})for(boolean auto:new boolean[]{false,true})for(boolean p:new boolean[]{false,true})for(int lots:new int[]{2,-2,0})for(int mask:new int[]{0,1<<i}){
            Fixture f=world(101,i,16,3,lots,auto,p,mask);
            f.market.allocate();
            var r=f.receipts[1]; var s=f.receipts[3];
            int units=(!p&&(lots>0||auto&&mask==0))?16:0;
            equal(r.imports[i],units,"pause import");
            equal(s.exports[i],units,"pause export");
            equal(r.importFactories,units/8,"pause buyer labor");
            equal(s.exportFactories,units/8,"pause seller labor");
            System.out.printf("raw=%d auto=%b pauseAll=%b manual=%2d autoMask=%d demand=%d buy=%d sell=%d importFact=%d exportFact=%d idle=%d%n",i,auto,p,lots,mask,r.demand[i],r.imports[i],s.exports[i],r.importFactories,s.exportFactories,f.market.factories[1]);
        }
        sailing(); prepaid(); reorder();
        splitOrder();
        rolling(0); rolling(1);
    }
}
