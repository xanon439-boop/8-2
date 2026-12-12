package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.TradeProbe.*;
import static age.of.civilizations2.jakowski.lukasz.BuildProbe.*;
import static age.of.civilizations2.jakowski.lukasz.ExtraIndustry.reload;
class FuelEvent {
    public static void main(String[] args)throws Exception{
        String previous = null;
        for(boolean old:new boolean[]{true,false}) {
            var f=prepare();var c=f.sellerIndustry;
            Game_Calendar.TURN_ID=100;
            int t=PhaseClock.turn();
            var initial=Fuel391.period(c,t);
            double initialStock=Equipment.stock(1,5);
            long rev=c.fuelRevision391;
            for(double value:new double[]{100,80,999}){
                if(old){
                    var e=new IndustryEvent();e.country=1;e.kind=0;e.equipmentKind=5;e.op=0;e.amount=value;e.validate();e.outcomeAction();
                }else EventData.write("stock.fuel",1,value);
                var p=Fuel391.period(c,t);
                System.out.printf("via=%s value=%.0f initial=%.0f stock=%.0f cap=%d eventIn=%.0f eventOut=%.0f revision=%d period=%d%n",old?"IndustryEvent":"EventData",value,initialStock,Equipment.stock(1,5),FuelStorage.capacity(1),p.adjustmentIn,p.adjustmentOut,c.fuelRevision391-rev,p.turn);
            }
            if (initial.adjustmentIn != 470 || initial.adjustmentOut != 20 ||
                c.fuelRevision391 - rev != 3 || Equipment.stock(1,5) != 450) {
                throw new AssertionError("I04 ledger");
            }
            String report = FuelAccounts.actual(c.fuelHistory391);
            c=reload(f,c);
            if (!report.equals(FuelAccounts.actual(c.fuelHistory391)) ||
                (!old && !report.equals(previous))) throw new AssertionError("I04 reload");
            previous = report;
            System.out.println("reload via="+(old?"IndustryEvent":"EventData")+FuelAccounts.actual(c.fuelHistory391).replace('\n',' '));
        }
    }
}
