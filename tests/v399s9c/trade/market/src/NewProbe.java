package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.TradeFixture.*;
public class NewProbe {
    static String suggest(Fixture f,String key) throws Exception {
        Class<?> deskType=Class.forName(CampaignTrade.class.getName()+"$Desk");
        Class<?> cargo=Class.forName("age.of.civilizations2.jakowski.lukasz.TradeCargo9b");
        Object desk=allocate(deskType);
        set(desk,"market",f.market);set(desk,"civ",1);set(desk,"country",f.countries[1]);
        Object suggestion=method(cargo,"suggest",deskType,int.class,String.class).invoke(null,desk,0,key);
        return (String)method(cargo,"label",String.class).invoke(suggestion,"");
    }
    static int arrived(Fixture f,String key,int lots) throws Exception {
        Class<?> deskType=Class.forName(CampaignTrade.class.getName()+"$Desk");
        Class<?> cargo=Class.forName("age.of.civilizations2.jakowski.lukasz.TradeCargo9b");
        Object desk=allocate(deskType);
        set(desk,"market",f.market);set(desk,"civ",1);set(desk,"country",f.countries[1]);
        Object quote=method(cargo,"estimate9c",deskType,int.class,String.class,int.class).invoke(null,desk,0,key,lots);
        return cargo.getDeclaredField("arrived").getInt(quote);
    }
    static Fixture build(int turn,int demand,int target,int budget, int lots, int supply, boolean auto,double loss) throws Exception {
        var f=Roll.world(turn,0,demand,budget,lots,auto,false,0);
        f.countries[1].materialStockTargets148=Roll.arr(0,target);
        f.receipts[3].domestic[0]=2*supply;
        f.receipts[3].reservedExport399s[0]=supply;
        if(loss>=0) f.paths.put("1/3/false/",new TradeRoutes.Route(11,22,13,loss));
        return f;
    }
    static void beforeAuto() throws Exception {
        for(int automatic:new int[]{1,0}) for(int lots:new int[]{0,1,2}) {
            var f=build(101,16,0,2,lots,40,automatic==1,-1);
            f.market.allocate();
            if (!suggest(f,"SELL").equals("2 批")) throw new AssertionError("M2 auto/manual");
            equal(arrived(f,"SELL",1),8,"M2 1-lot quote");
            equal(arrived(f,"SELL",2),16,"M2 2-lot quote");
            equal(f.receipts[1].imports[0], automatic==1?16:8*lots, "M2 arrived");
            System.out.printf("auto=%s manual=%d gap=16, offered=40 labor=2 actual=%d paid=%d suggested=%s%n",automatic==1,lots,f.receipts[1].imports[0],f.receipts[1].importFactories,suggest(f,"SELL"));
        }
    }
    static void sameGap(int supply2,int lots3) throws Exception {
        var f=build(102,16,0,2,lots3,11,false,-1);
        f.receipts[2].domestic[0]=2*supply2;
        f.receipts[2].reservedExport399s[0]=supply2;
        f.paths.put("1/2/false/",TradeRoutes.LAND);
        f.countries[1].materialOrders=new LinkedHashMap<>();
        f.countries[1].materialOrders.put("SELL",Roll.arr(0,lots3));
        f.countries[1].materialOrders.put("BBB",Roll.arr(0,2));
        f.market.allocate(); var r=f.receipts[1];
        equal(r.imports[0],16,"M1 two suppliers");
        equal(r.importFactories,2,"M1 labor");
        if (r.factors[0]!=1 || r.balance(0)!=0) throw new AssertionError("M1 capacity");
        if (!suggest(f,"SELL").equals("1 批")) throw new AssertionError("M2 preserve other buyer order");
        System.out.printf("two suppliers steel=16 labor=2 same priority, s3=11 s2=%d orders=(%d,2) delivered=(%d,%d) paid=%d net=%d rate=%.4f%n",supply2,lots3,f.receipts[3].exports[0],f.receipts[2].exports[0],r.importFactories,r.balance(0),r.factors[0]);
    }
    static void stock() throws Exception {
        for(boolean rev:new boolean[]{false,true}) for(int budget:new int[]{1,2}) {
            var f=build(102,1,7,budget,1,4,false,-1);
            f.receipts[2].domestic[0]=16;
            f.receipts[2].reservedExport399s[0]=8;
            f.paths.put("1/2/false/",TradeRoutes.LAND);
            var c=f.countries[1]; c.materialOrders=new LinkedHashMap<String,int[]>();
            if(rev)c.materialOrders.put("BBB",Roll.arr(0,1));
            c.materialOrders.put("SELL",Roll.arr(0,1));
            if(!rev)c.materialOrders.put("BBB",Roll.arr(0,1));
            f.market.allocate();
            CampaignTrade.saveStock(c,f.receipts[1],false);
            equal(f.receipts[1].importFactories,1,"M1 stock labor");
            equal(f.receipts[2].exports[0],8,"M1 stock yield");
            if (Roll.stored(c,0)!=7) throw new AssertionError("M1 stock target");
            System.out.printf("stock s3=4 s2=8 demand=1 target=7 labor=%d orders=(1,1) mapReversed=%b delivered=(%d,%d) paid=%d stock=%.0f%n",budget,rev,f.receipts[3].exports[0],f.receipts[2].exports[0],f.receipts[1].importFactories,Roll.stored(c,0));
        }
    }
    static void competition() throws Exception {
        for(int turn:new int[]{100,101,102})for(float score:new float[]{0,75,100}){
            Fixture f=new Fixture(turn,8,1,1,8,8,score,-score);
            f.market.allocate();
            var r=f.receipts;
            equal(r[1].imports[0]+r[2].imports[0],8,"competition");
            equal(r[3].exports[0],8,"competition exports");
            equal(r[3].exportFactories,r[1].importFactories+r[2].importFactories,"competition labor");
            System.out.printf("competition turn=%d opinions=(%.0f,%.0f) demand=8+8 supply=8 imports=(%d,%d) sales=%d paid=%d sellerReceives=%d%n",turn,score,-score,r[1].imports[0],r[2].imports[0],r[3].exports[0],r[1].importFactories+r[2].importFactories,r[3].exportFactories);
        }
    }
    static void priority() throws Exception {
        var f=build(102,16,0,2,2,11,false,-1);
        f.receipts[2].domestic[0]=16;
        f.receipts[2].reservedExport399s[0]=8;
        f.paths.put("1/2/false/",TradeRoutes.LAND);
        f.countries[1].materialOrders=new LinkedHashMap<>();
        f.countries[1].materialOrders.put("BBB",Roll.arr(0,2));
        f.countries[1].materialOrders.put("SELL",Roll.arr(0,2));
        f.countries[1].materialPriority=new LinkedHashSet<>(List.of("SELL/0"));
        f.market.allocate();
        equal(f.receipts[3].exports[0],11,"M1 priority");
        equal(f.receipts[1].importFactories,2,"M1 priority labor");
        System.out.println("PASS explicit priority");
    }
    static void sea() throws Exception {
        for(int lots=0;lots<=3;lots++) {
            var f=build(101,16,0,3,lots,21,true,.25);
            f.market.routes.portRoom.put(11,3);
            f.market.routes.portRoom.put(22,3);
            f.market.allocate();
            int before=f.market.routes.portRoom.get(11);
            equal(f.receipts[1].imports[0],16,"M2 port arrived");
            String suggestion=suggest(f,"SELL");
            if (!suggestion.equals("3 批")) throw new AssertionError("M2 port release "+suggestion);
            equal(arrived(f,"SELL",1),6,"M2 limited sea quote");
            equal(arrived(f,"SELL",2),12,"M2 limited sea quote");
            equal(arrived(f,"SELL",3),16,"M2 full sea quote");
            equal(f.market.routes.portRoom.get(11),before,"M2 read only");
        }
        System.out.println("PASS manual replacement of automatic sea cargo");
    }
    public static void main(String[] args) throws Exception {
        for(int supply2:new int[]{8,16})for(int lots:new int[]{2,1})sameGap(supply2,lots);
        stock(); beforeAuto(); competition(); priority(); sea();
    }
}
