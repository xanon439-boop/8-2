package age.of.civilizations2.jakowski.lukasz;
import static age.of.civilizations2.jakowski.lukasz.TradeProbe.*;
import static age.of.civilizations2.jakowski.lukasz.BuildProbe.*;
import java.util.*;
import java.io.*;

public class ExtraIndustry {
    static IndustryRules.Country reload(Fixture f,IndustryRules.Country c)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(var stream=new ObjectOutputStream(out)){stream.writeObject(c);}
        IndustryRules.Country result;
        try(var stream=new ObjectInputStream(new ByteArrayInputStream(out.toByteArray()))){result=(IndustryRules.Country)stream.readObject();}
        f.seller.civGameData.industry=result;
        IndustryRules.INDEX.clear();
        IndustryRules.INDEX.putAll(result.sites);
        IndustryRules.controlDirty=true;
        CampaignTrade.reset();
        return result;
    }
    static void saveCycle(boolean save,boolean iron,boolean near,boolean before)throws Exception{
        var f=prepare();var c=f.sellerIndustry;var s=IndustryRules.site(0);
        Game_Calendar.TURN_ID=100;
        c.materialStock148=new int[]{20,0,0,0,0,0};
        f.game.resourceDeposits.put(0,new int[]{0,iron?0:1,0,0,0,0});
        c.tradeLaw341=3;
        if(!iron)Equipment.set(1,5,429);
        if(near){
            IndustryRules.start(1,0,2,5);
            s.job.progress=s.job.requiredWork-3;
        }
        for(int i=0;i<7;i++){
            int t=Game_Calendar.currentTurn();
            var market=new CampaignTrade.Market(f.game,t);market.allocate();
            var r=market.results[1]; c.materialResult=r;
            CampaignTrade.saveStock(c,r,false);
            if(before&&save)c=reload(f,c);
            IndustrySettlement.settle(1,c,t);
            if(!before&&save)c=reload(f,c);
            System.out.printf("cycle save=%s before=%s near=%s iron=%s turn=%d steel=%d mil=%.2f stock=%.1f out=%.2f fuel=%.2f fuelout=%.2f used=%.3f%n",save,before,near,iron,t,c.materialStock148==null?0:c.materialStock148[0],IndustryRules.factories(1,true),Equipment.stock(1,0),c.equipmentOutput[0],Equipment.stock(1,5),c.equipmentOutput[5],r.inputs()[1]);
            Game_Calendar.TURN_ID++;
        }
    }
    static void mixed(int op)throws Exception{
        var f=prepare(); var c=f.sellerIndustry;var s=IndustryRules.site(0);
        s.factories.get(0).health=.25;
        if(op==1)s.factories.get(1).health=.25;
        c.repairShare=.75;
        c.tradeLaw341=3;
        String msg=IndustryRules.start(1,0,1,5);
        String timing=Industry9c.timing(s,1);
        System.out.printf("mixed msg=%s before=%s free=%.4f workers=%d%n",msg,timing,IndustryRules.freeWorkers(1),s.job.workers);
        double initial=s.job.progress;
        int t=Game_Calendar.currentTurn();
        IndustrySettlement.settle(1,c,t);
        System.out.printf("mixed after=%.3f spent=%.3f repair=%.3f%n",s.job.progress-initial,c.lastBuild,c.lastRepair);
    }
    static void loss()throws Exception{
        var f=prepare();var s=IndustryRules.site(0);
        s.factories.get(0).health=.25;
        var mil=new IndustryRules.Factory(true);s.factories.add(mil);
        int count=IndustryUi.count(s,true);
        IndustryRules.start(1,0,3,5);
        var j=s.job;j.progress=42;
        System.out.printf("removal before n=%d index=%d progress=%.2f fullmil=%.2f%n",count,j.convertIndex,j.progress,IndustryRules.factories(1,true));
        event(4,0,1);
        System.out.printf("removal after n=%d job=%b active=%b fullmil=%.2f%n",IndustryUi.count(s,true),s.job==j,s.factories.contains(mil),IndustryRules.factories(1,true));
    }
    static void repeat()throws Exception{
        var f=prepare();var c=f.sellerIndustry;
        Game_Calendar.TURN_ID=100;
        c.materialStock148=new int[]{10,0,0,0,0,0};
        var market=new CampaignTrade.Market(f.game,100);market.allocate();
        var r=market.results[1];c.materialResult=r;
        CampaignTrade.saveStock(c,r,false);
        for(int i=0;i<3;i++){
            IndustrySettlement.settle(1,c,100);
            System.out.printf("repeat %d steel=%d stock=%.1f out=%.1f mask=%d turn=%d%n",i,c.materialStock148[0],Equipment.stock(1,0),c.equipmentOutput[0],c.industryWorkMask,c.turn);
            if(i==1)c=reload(f,c);
        }
    }
    public static void main(String[] args)throws Exception {
        loss(); mixed(0);mixed(1);repeat();
        for(boolean near:new boolean[]{false,true})for(boolean iron:new boolean[]{false,true})for(boolean before:new boolean[]{false,true})for(boolean save:new boolean[]{false,true}) saveCycle(save,iron,near,before);
    }
}
