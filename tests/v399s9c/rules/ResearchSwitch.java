package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.GlobalInstallProbe.*;
import static age.of.civilizations2.jakowski.lukasz.RuntimeRegression.game;
import static age.of.civilizations2.jakowski.lukasz.RuntimeRegression.rows;
import com.badlogic.gdx.Gdx;
import java.util.*;
import java.nio.file.*;

public final class ResearchSwitch {
    static void matrix(){
        String txt = Gdx.files.internal("map/Earth/scenarios/kaissreich/kaissreich_FOCUSES.json").readString("UTF-8").replaceAll("(?m)^\\s*//[^\\n]*$", "");
        Map<?,?> trees=(Map<?,?>)((Map<?,?>)FocusTrees.parseConfig(txt)).get("trees");
        int total=0,failed=0,unique=0;
        for(Object name:trees.keySet()){
            int blocked=0;
            for(Object item:(List<?>)trees.get(name)){
                Map<?,?> row=(Map<?,?>)item;
                FocusTrees.Node node=new FocusTrees.Node();
                node.id=(String)row.get("id");
                CampaignRules.load(node,row);
                if(node.statEffects==null || node.statEffects.trim().isEmpty())continue;
                total++;
                try { CampaignRules.parse(node.statEffects,false); }
                catch(IllegalArgumentException ex){
                    if(++blocked<=1)System.out.println("invalid "+name+" "+node.id+" "+node.statEffects+" usable="+CampaignRules.start(1,node)+" "+ex);
                    failed++;
                    if(row.containsKey("krDays"))unique++;
                }
            }
            System.out.println("tree "+name+" rejected="+blocked);
        }
        if(failed!=0 || total==0) throw new AssertionError("failed stat effects "+failed+"/"+total);
        System.out.println("MATRIX statEffects="+total+" rejected="+failed+" countryNodesRejected="+unique);
    }
    static void one(Game game, int id){
        game.setScenarioID(id);
        Research.load();
        System.out.println("current #"+id+" projects="+Research.catalog.size()+" event specs="+EventData.SPECS.size());
        if(id==0)matrix();
        for (String k : List.of("tech.rifle1","research.boost_industry1","tech.fresh","research.boost_new_era")){
            String known;
            try { known = EventData.spec(k).label+" writable="+EventData.spec(k).writable; }
            catch(IllegalArgumentException ex){known=ex.toString();}
            FocusTrees.Node node=new FocusTrees.Node();
            node.id="probe";
            node.statEffects=k+" add 1";
            System.out.println(k+" known="+CampaignStats.known(k)+" stat="+known+" usable="+CampaignRules.start(1,node));
        }
    }
    public static void main(String[] args)throws Exception {
        Path bundled=Paths.get(args[0]);
        Path local=bundled.resolveSibling("local");
        Gdx.files=mount(bundled,local);
        Game game=game(0,1);
        rows(game.getGameScenarios(),Arrays.asList("kaissreich","other","empty","broken"),Arrays.asList(true,true,true,true));
        int first=Integer.parseInt(args[1]);
        if(first==3) {
            System.out.println("SAME-TAG replace one-project file, then call scenarioLoaded");
            one(game,1);
            Path variant=bundled.resolve("map/Earth/scenarios/other/other_RESEARCH.json");
            String contents=new String(Files.readAllBytes(variant),"UTF-8");
            Files.write(variant,contents.replace("fresh","fresh2").replace("new_era","next_era").getBytes("UTF-8"));
            ScenarioChanges.scenarioLoaded();
            one(game,1);
            if(!CampaignStats.known("tech.fresh2") || !CampaignStats.known("research.boost_next_era")
                    || CampaignStats.known("tech.fresh") || CampaignStats.known("research.boost_new_era"))
                throw new AssertionError("stale catalog");
            System.out.println("catalog="+Research.catalog.keySet()+" newStat="+CampaignStats.known("tech.fresh2")+" newBoost="+CampaignStats.known("research.boost_next_era"));
            return;
        }
        one(game,first);one(game,first==0?1:0);one(game,2);one(game,3);one(game,first);
    }
}
