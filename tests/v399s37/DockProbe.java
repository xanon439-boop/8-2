package age.of.civilizations2.jakowski.lukasz;
import java.util.*;

public class DockProbe {
    public static void main(String[] args){
        ThreeDayCampaign.setup();DeskProbe.setup();
        int c=1;
        CFG.game.cells.put(10,new Province(1,11));CFG.game.cells.put(11,new Province(1,10));
        IndustryRules.Country state=IndustryRules.country(c);
        NavalRules.SavedState s=state.persistedNaval=new NavalRules.SavedState();
        s.dockProjects=new LinkedHashMap<>();s.dockWork=new LinkedHashMap<>();
        FactoryTotals380f.pool=5;
        ConstructionRows.Site site=new ConstructionRows.Site(CFG.game,c,10);
        String preview=DockTime399s37.preview(site);
        assert preview.contains("86 回合"):preview;
        s.dockProjects.put(10,5);s.dockWork.put(10,213.0);
        s.dockProjects.put(11,5);s.dockWork.put(11,10.0);
        s.dockPaused=new HashSet<>();s.dockPaused.add(10);
        assert DockTime399s37.project(c,s,10).contains("暂停");
        assert DockTime399s37.project(c,s,11).contains("4 回合");
        s.dockPaused.clear();
        assert DockTime399s37.project(c,s,11).contains("等待");
        s.dockProjects.remove(11);s.dockWork.remove(11);
        for(int t=0;t<86;t++){
            String info=DockTime399s37.project(c,s,10);
            assert info.contains("还需 "+(86-t)+" 回合"):info;
            assert s.dockyards==0;
            IndustryRules.work(c,IndustryRules.controlled(c));Game_Calendar.TURN_ID++;
        }
        assert s.dockyards==1;
        System.out.println("PASS dock preview and 86 actual settlements, exclusion for paused and queued docks");
    }
}
