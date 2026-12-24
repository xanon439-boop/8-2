package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;
import static age.of.civilizations2.jakowski.lukasz.RailProbe.near;
class SlotRules292 {static int defaultSlots(int id,int c){return 8;}}

public class QueueProbe {
    static void check(ConstructionOverview.Entry e,double workers,String status){
        near(e.allocated,workers);assert e.status.contains(status):e.title+"/"+e.status;
    }
    public static void main(String[] args){
        ThreeDayCampaign.setup();DeskProbe.setup();
        CFG.game.cells.put(10,new Province(1,11));CFG.game.cells.put(11,new Province(1,10));
        int c=1;IndustryRules.Country country=IndustryRules.country(c);
        FactoryTotals380f.pool=1;
        country.railJob36=extend(c,extend(c,null,10,45),11,45);
        List<IndustryRules.Site> sites=IndustryRules.controlled(c);
        IndustryRules.Site blocked=new IndustryRules.Site(10,c),factory=new IndustryRules.Site(11,c);
        blocked.job=new IndustryRules.Job(0,c,5,0);blocked.slots=0;
        factory.job=new IndustryRules.Job(0,c,5,0);factory.job.order=2;factory.job.requiredWork=6;
        sites.add(factory);sites.add(blocked);
        for(int t=0;t<6;t++){
            ConstructionOverview.Snapshot view=ConstructionOverview.snapshot(c);
            check(view.entries.get(0),1,"还需 "+(6-t)+" 回合");
            check(view.entries.get(1),0,"槽位");
            check(view.entries.get(2),0,"等待");
            assert level(10,11)==0;
            IndustryRules.work(c,sites);
            Game_Calendar.TURN_ID++;
        }
        assert level(10,11)==1 && country.railJob36==null;
        FactoryTotals380f.pool=3;
        for(int t=0;t<4;t++){
            check(ConstructionOverview.snapshot(c).entries.get(1),3,"还需 "+(4-t)+" 回合");
            IndustryRules.work(c,sites);
            Game_Calendar.TURN_ID++;
        }
        assert factory.job==null && factory.factories.size()==1;
        sites.clear();
        FactoryTotals380f.pool=2;
        List<Construction_GameData> list=CFG.game.getCiv(c).civGameData.lConstructions;
        Construction_GameData one=new Construction_GameData(10,2),two=new Construction_GameData(10,2);
        list.add(one);list.add(two);
        for(int t=0;t<10;t++){
            ConstructionOverview.Snapshot view=ConstructionOverview.snapshot(c);
            check(view.entries.get(0),2,"还需 "+(10-t)+" 回合");
            check(view.entries.get(1),0,"前一等级");
            IndustryRules.work(c,sites);Game_Calendar.TURN_ID++;
        }
        near(country.nativeBuilds.get(one).credit,2);
        assert country.nativeBuilds.get(two)==null;
        list.clear();
        System.out.println("PASS actual work vs estimates: 6 rail turns, 4 factory turns with growth 0.5, 10 native credit turns, blocked and queued rows");
    }
}
