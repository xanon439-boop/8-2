package age.of.civilizations2.jakowski.lukasz;
import java.util.Map;
public class MarketProbe {
    public static void main(String[] args) throws Exception {
        for(int lots : new int[]{2,8}) for(boolean auto : new boolean[]{false,true}) {
            TradeFixture.Fixture f = new TradeFixture.Fixture(101,84,20,0,0,0,0f,0f);
            f.countries[1].tradeManual323 = !auto;
            f.countries[1].materialOrders = new java.util.HashMap<>(Map.of("SELL",new int[]{lots,0,0,0,0,0}));
            var r = f.receipts[1];
            r.domestic[0]=100;
            r.reservedExport399s[0]=50;
            r.workloads[0]=55;
            r.equipmentLines[0]=true;
            TradeFixture.method(CampaignTrade.class,"finishDemand",CampaignTrade.Result.class).invoke(null,r);
            f.market.allocate();
            System.out.printf("market auto=%s lots=%d demand=%d home=%d imports=%d balance=%d civPaid=%d sellerPaid=%d%n",
                    auto,lots,r.demand[0],r.homeOutput399s(0),r.imports[0],r.balance(0),r.importFactories,f.receipts[3].exportFactories);
        }
    }
}
