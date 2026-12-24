package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Same host and starting balances, two converted builds. */
public final class BeforeAfter {
    public static void main(String[] args){
        ThreeDayCampaign.setup();DeskProbe.setup();
        CFG.map=new AoCMap();
        CFG.game.cells.put(10,new Province(1,11));
        CFG.game.cells.put(11,new Province(1,10));
        boolean old=args[0].equals("s36");
        SupplyMap399s36.toolbar(new SpriteBatch());
        assert DeskProbe.labels.contains("铺设铁路")!=old;
        IndustryRules.Site a=new IndustryRules.Site(10,1);
        a.job=new IndustryRules.Job(0,1,5,0);
        a.job.requiredWork=6;
        IndustryRules.controlled(1).add(a);
        String status=ConstructionOverview.snapshot(1).entries.get(0).status;
        int elapsed=0;
        while(a.job!=null && elapsed<8){
            IndustryRules.work(1,IndustryRules.controlled(1));
            Game_Calendar.TURN_ID++;elapsed++;
        }
        assert elapsed==4 && status.contains((old?1:4)+" 回合"):status+" "+elapsed;
        System.out.println("PASS "+args[0]+" hidden HUD toolbar "+DeskProbe.labels+" / "+status+" / actual "+elapsed);
    }
}
