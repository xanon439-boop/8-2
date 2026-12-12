package age.of.civilizations2.jakowski.lukasz;
import static age.of.civilizations2.jakowski.lukasz.TradeFixture.*;
import static age.of.civilizations2.jakowski.lukasz.NewProbe.*;
import java.util.*;

public class ExtraMarket {
    static Fixture competition(int supply, int need, int lots, float score, boolean prio) throws Exception {
        var f = new Fixture(101,supply,1,1,8,8,score,-score);
        var c = f.countries[1];
        c.materialStockTargets148=Roll.arr(0,need);
        c.tradeManual323=true;
        c.materialOrders.put("SELL",Roll.arr(0,lots));
        if (prio) c.materialPriority=new LinkedHashSet<>(List.of("SELL/0"));
        f.market.allocate();
        return f;
    }
    static void shares() throws Exception {
        for(int total:new int[]{8,10,12,16}) for(int existing:new int[]{0,1}) for(float rel:new float[]{0,100}) {
            var base=competition(total,8,existing,rel,false);
            String offer=suggest(base,"SELL");
            int arrive=arrived(base,"SELL",1);
            equal(arrived(base,"SELL",1),arrive,"I03 repeat");
            equal(((int[])base.countries[1].materialOrders.get("SELL"))[0],existing,"I03 live orders");
            int now=base.receipts[1].imports[0];
            var test=competition(total,8,1,rel,false);
            int actual=test.receipts[1].imports[0];
            equal(arrive,actual,"I03 shared");
            System.out.printf("shared total=%d now=%d active=%d score=%.0f suggested=%s quote1=%d actual=%d rival=%d%n",total,now,existing,rel,offer,arrive,actual,test.receipts[2].imports[0]);
        }
    }
    static Fixture sellers(boolean rev,int need,int target,int budget,int a,int b,int old,int other,boolean priority) throws Exception {
        var f=build(102,need,target,budget,old,a,false,-1);
        f.paths.put("1/2/false/",TradeRoutes.LAND);
        f.receipts[2].domestic[0]=2*b;
        f.receipts[2].reservedExport399s[0]=b;
        var c=f.countries[1]; c.materialOrders=new LinkedHashMap<>();
        if(rev)c.materialOrders.put("BBB",Roll.arr(0,other));
        c.materialOrders.put("SELL",Roll.arr(0,old));
        if(!rev)c.materialOrders.put("BBB",Roll.arr(0,other));
        if(priority)c.materialPriority=new LinkedHashSet<>(List.of("SELL/0"));
        f.market.allocate(); return f;
    }
    static void two()throws Exception {
        int n=0,o=0,total=0,broken=0,noStock=0;
        for(int budget:new int[]{1,2,3})for(int need:new int[]{1,2,8,9,16,17,24})for(int target:new int[]{0,7,8,16}) for(int a:new int[]{1,3,8,11,16,17})for(int b:new int[]{4,8,12,16,24}) {
            var f=sellers(false,need,target,budget,a,b,3,3,false);
            int xa=f.receipts[3].exports[0],xb=f.receipts[2].exports[0];
            int first=f.receipts[1].imports[0],pay=f.receipts[1].importFactories;
            int best=0;
            for(int i=0;i<=budget;i++)best=Math.max(best,Math.min(need+target,Math.min(a,i*8)+Math.min(b,(budget-i)*8)));
            var g=sellers(true,need,target,budget,a,b,3,3,false);
            int rev=g.receipts[1].imports[0],pay2=g.receipts[1].importFactories;
            total++;
            if(first<Math.min(need,best))broken++;
            if(target==0&&first<best)noStock++;
            if(first<best&&n++<4)System.out.printf("insufficient need=%d target=%d labor=%d a=%d b=%d first=%d+%d paid=%d expected=%d reversed=%d cost=%d%n",need,target,budget,a,b,xa,xb,pay,best,rev,pay2);
            if((rev!=first || pay!=pay2)&&o++<4)System.out.printf("orderSensitive need=%d target=%d labor=%d a=%d b=%d first=%d+%d paid=%d expected=%d reversed=%d cost=%d%n",need,target,budget,a,b,xa,xb,pay,best,rev,pay2);
        }
        System.out.println("grid="+total+" deviation="+n+" reverse="+o+" productionMiss="+broken+" targetZeroMiss="+noStock);
        equal(n+o+broken+noStock,0,"I02 grid");
    }
    static void rank() throws Exception{
        for(boolean priority:new boolean[]{false,true})for(boolean rev:new boolean[]{false,true}) {
           var f=sellers(rev,16,0,2,11,16,0,2,priority);
           String suggest=suggest(f,"SELL");int quote=arrived(f,"SELL",2);
           var g=sellers(rev,16,0,2,11,16,2,2,priority);
           equal(quote,g.receipts[3].exports[0],"I03 replacement");
           System.out.printf("replace priority=%s reversed=%s offer=%s quote=%d actual=%d + %d%n",priority,rev,suggest,quote,g.receipts[3].exports[0],g.receipts[2].exports[0]);
        }
    }
    static void tie()throws Exception {
        for(int need:new int[]{0,8,16})for(int target:new int[]{0,8,16})if(need+target==16)for(boolean rev:new boolean[]{false,true}){
            var f=sellers(rev,need,target,2,11,8,2,2,false);var r=f.receipts[1];
            CampaignTrade.saveStock(f.countries[1],r,false);
            equal(r.imports[0],16,"I02 stock");
            equal(r.importFactories,2,"I02 labor");
            System.out.printf("stock target=%d need=%d firstOrder=%s sellers=11/8 orders=2/2 actual=%d+%d paid=%d reserved=%.0f%n",target,need,rev?"BBB":"SELL",f.receipts[3].exports[0],f.receipts[2].exports[0],r.importFactories,Roll.stored(f.countries[1],0));
        }
        for(boolean priority:new boolean[]{false,true}){
            var f=sellers(false,16,0,2,11,16,1,2,priority);
            int booked=f.receipts[3].exports[0],other=f.receipts[2].exports[0];
            int quote=arrived(f,"SELL",2);
            var g=sellers(false,16,0,2,11,16,2,2,priority);
            equal(quote,g.receipts[3].exports[0],"I03 priority");
            equal(f.receipts[3].exports[0],booked,"I03 live seller");
            equal(f.receipts[2].exports[0],other,"I03 live rival");
            System.out.printf("increase existing=1 to=2 priority=%s baseline=%d+%d quote=%d actual=%d+%d%n",priority,booked,other,quote,g.receipts[3].exports[0],g.receipts[2].exports[0]);
        }
    }
    static void shortOrder() throws Exception {
        var f=build(101,8,0,1,0,8,false,-1);
        int[] previous = new int[0];
        f.countries[1].materialOrders.put("SELL",previous);
        f.market.allocate();
        equal(arrived(f,"SELL",1),8,"I03 legacy order width");
        if (f.countries[1].materialOrders.get("SELL") != previous) throw new AssertionError("I03 live row");
        System.out.println("PASS I03 legacy order width");
    }
    public static void main(String[] args)throws Exception { shortOrder();tie();shares();rank();two(); }
}
