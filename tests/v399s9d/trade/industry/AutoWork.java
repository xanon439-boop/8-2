package age.of.civilizations2.jakowski.lukasz;
import static age.of.civilizations2.jakowski.lukasz.TradeProbe.*;
import static age.of.civilizations2.jakowski.lukasz.BuildProbe.*;
import java.util.*;
class AutoWork {
    static void run(boolean inactive,boolean release,boolean automatic,boolean almost)throws Exception{
        var f=prepare();
        var p0=f.game.getProvince(0);
        var p1=alloc(Province.class);set(p1,"iProvinceID",1);
        p1.saveProvinceData=alloc(Save_Provinces_GameData.class);
        p1.saveProvinceData.wastelandLevel=-1;
        var army=alloc(Province_Army.class);army.setCivID(1);
        set(p1.saveProvinceData,"lArmies",List.of(army));
        set(p1.saveProvinceData,"iTrueOwnerOfProvince",1);
        set(p1,"lNeighboringProvinces",List.of());
        set(f.game,"lProvinces",List.of(p0,p1));set(f.game,"iProvincesSize",2);
        set(f.seller,"lProvinces",List.of(0,1));set(f.seller,"iNumOfProvinces",2);
        var c=f.sellerIndustry;
        c.tradeLaw341=3;
        var a=IndustryRules.site(0); var b=alloc(IndustryRules.Site.class);
        b.province=1;b.controller=1;b.slots=10;b.factories=new ArrayList<>();
        c.sites.put(1,b);IndustryRules.INDEX.put(1,b);IndustryRules.controlDirty=true;
        String x=IndustryRules.start(1,0,1,5);
        String y=IndustryRules.start(1,1,1,5);
        if(a.job==null||b.job==null)throw new AssertionError(x+" "+y);
        a.job.automatic=automatic;
        b.job.automatic=true;
        c.autoMilitary=true;
        if(almost)a.job.progress=a.job.requiredWork-.1;
        var workA=a.job;
        double old=workA.progress;
        if(inactive)event(5,0,11);
        if(release)IndustryRules.cancel(0);
        double available=IndustryRules.available(1);
        IndustrySettlement.settle(1,c,Game_Calendar.currentTurn());
        if (Math.abs(c.lastBuild - available) > 1e-7) throw new AssertionError("I01 idle");
        if (inactive && workA.progress != old) throw new AssertionError("I01 paused");
        int assigned = inactive || almost ? 6 : (automatic ? 3 : 1);
        if (b.job.workers != assigned) throw new AssertionError("I01 workers=" + b.job.workers);
        System.out.printf("almost=%s paused=%s cancel=%s Aauto=%s crew=%.2f Aprogress=%.2f Aworkers=%d Bprogress=%.2f Bworkers=%d spent=%.2f idle=%.2f%n",
            almost,inactive,release,automatic,available,workA.progress-old,workA.workers,b.job.progress,b.job.workers,c.lastBuild,available-c.lastBuild);
    }
    public static void main(String[] args)throws Exception{
        for(boolean auto:new boolean[]{false,true}){
            run(false,false,auto,false);run(true,false,auto,false);run(true,true,auto,false);run(false,false,auto,true);
        }
    }
}
