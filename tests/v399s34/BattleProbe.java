package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import java.nio.file.*;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionCombat.Force;

class TerrainTypesManager {
    String tag;
    float move;
    int getTerrainsSize(){return 13;}
    String getName(int id){return tag;}
    String getTag(int id){return tag;}
    float getMovementCost(int id){return move;}
    float getDefense(int id){return 0;}
}

public class BattleProbe {
    static void near(double a,double b){assert Math.abs(a-b)<1e-5:a+" != "+b;}
    static double fight(String tag,Terrain_GameData3 data,boolean neutralWear)throws Exception {
        ThreeDayCampaign.setup();
        TerrainTypesManager t=CFG.terrainTypesManager=new TerrainTypesManager();
        t.tag=tag;t.move=data.getMovementCost();
        float attrition=data.frontlineAttrition;
        if(neutralWear)data.frontlineAttrition=0;
        CombatWidth.loaded(t,data,7);
        data.frontlineAttrition=attrition;
        Division attacker=ThreeDayCampaign.add(10,10,0,0,0);
        Division defender=ThreeDayCampaign.add(20,10,0,0,0);
        int width=data.frontlineCombatWidth;
        assert CombatWidth.terrain(20)==width:tag+" width="+CombatWidth.terrain(20);
        near(DivisionBalance.terrain(attacker,20,true),1+data.frontlineAttack);
        near(DivisionBalance.terrain(defender,20,false),1);
        double start=attacker.stability;
        MoveCost399s28.step(attacker,20);
        double charge=start-attacker.stability;
        near(charge,(tag.equals("山地")||tag.equals("河流")||tag.equals("沙漠")||tag.equals("荒芜之地")?4.5:4)*(1+t.move));
        attacker.stability=start;
        List<Force> both=new ArrayList<>();
        both.add(new Force(1,attacker));
        assert CombatWidth.battleWidth(both,20)==width;
        Division flank=ThreeDayCampaign.add(11,10,0,0,0);
        both.add(new Force(1,flank));
        assert CombatWidth.battleWidth(both,20)==width+width/2:"flank "+tag;
        DivisionModel.Order order=new DivisionModel.Order();
        order.id=DivisionRuntime.state(1).next();
        order.from=10;order.to=20;order.created=Game_Calendar.TURN_ID-1;
        order.divisions.add(attacker.id);
        attacker.moving=true;
        DivisionRuntime.state(1).orders.add(order);
        double a=attacker.equipment[0],b=defender.equipment[0];
        Daily398t.Battle battle=ThreeDayCampaign.resolve(new ArrayList<>(Collections.singletonList(new DivisionCombat.Job(1,order))));
        assert battle!=null && battle.days==3:tag;
        double wear=1-attacker.equipment[0]/a,def=1-defender.equipment[0]/b;
        assert wear>0 && def>0;
        if(!neutralWear)System.out.printf(Locale.ROOT,"%s,%d,%d,%.2f,%.2f,%d,%.5f,%.5f%n",tag,width,width+width/2,
            charge,1+data.frontlineAttack,battle.days,wear,def);
        return wear;
    }
    public static void main(String[] argv)throws Exception{
        Path root=Path.of(argv[0]);Json json=new Json();
        json.setSerializer(Color_GameData.class,new ColorSerializer());
        for(String tag:Files.readString(root.resolve("Age_of_Civilizations")).split(";")){
            Terrain_GameData3 cfg=json.fromJson(Terrain_GameData3.class,Files.readString(root.resolve(tag+".json")));
            double actual=fight(tag,cfg,false);
            if(cfg.frontlineAttrition>0)assert actual>fight(tag,cfg,true):"no daily attrition "+tag;
        }
    }
}
