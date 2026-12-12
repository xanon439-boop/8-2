package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import sun.misc.Unsafe;

public class SpiritProbe {
    static Field field(Class<?> owner, String name) throws Exception {
        Field f=owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
    static <T>T make(Class<T>type) throws Exception {
        return type.cast(((Unsafe)field(Unsafe.class,"theUnsafe").get(null)).allocateInstance(type));
    }
    static void print(String step,String id) {
        Civilization c=CFG.game.getCiv(1);
        CivBonus_GameData b=c.getBonusesSize()==0?null:c.getBonus(0);
        System.out.println(step+" count="+c.getBonusesSize()+" tag="+(b==null?"-":b.sTag)+" turns="+(b==null?"-":b.iTurnsLeft)+" support="+SpiritRules.extra(c,4)+" mirror="+Kr398g.state(1).values.get("idea/"+id)+" KR.idea="+Kr398g.get(1,"idea",id));
    }
    public static void main(String[] args) throws Exception {
        CFG.game=make(Game.class);
        Civilization c=make(Civilization.class);
        c.civGameData=new Save_Civ_GameData();
        c.civGameData.sCivTag="RUS1_国";
        c.civGameData.lBonuses=new ArrayList<>();
        field(Civilization.class,"iCivID").setInt(c,1);
        field(Civilization.class,"lProvinces").set(c,new ArrayList<Integer>());
        field(Game.class,"lCivs").set(CFG.game,new ArrayList<>(List.of(make(Civilization.class),c)));
        field(Game.class,"iCivsSize").setInt(CFG.game,2);
        Game_Calendar.TURN_ID=10;
        CFG.eventsManager=make(EventsManager.class);
        CFG.eventsManager.eventsGD=make(Events_GameData.class);
        CFG.eventsManager.eventsGD.krContent398j=KrIdeas400s8.build(Files.readString(Path.of(args[0])));
        String id="RUS_military_anger";
        CivBonus_GameData bonus=new CivBonus_GameData();
        bonus.sTag="kr_"+id;
        bonus.BONUS_TYPE=CivBonus_Type.BONUS;
        bonus.iTurnsLeft=2;
        bonus.systemWarSupport=-0.06f;
        c.civGameData.lBonuses.add(bonus);
        if(Kr398g.get(1,"idea",id)!=1) throw new AssertionError("opening idea missing");
        print("opening (synthetic 2-turn fixture)",id);
        Kr398g.spirit(1,id,15,false);
        if(Kr398g.get(1,"idea",id)!=1) throw new AssertionError("renewal idea missing");
        print("renew 15 days",id);
        Kr398g.spirit(1,id,0,true);
        id="RUS_military_anger";
        Kr398g.spirit(1,id,6,false);
        print("event 6 days",id);
        Game_Calendar.TURN_ID=12;
        SpiritRules.update(c);
        print("2 turns later",id);
        java.lang.reflect.Method duration=SpiritPanel399s9.class.getDeclaredMethod("duration",CivBonus_GameData.class);
        duration.setAccessible(true);
        for (int[] setting:new int[][]{{-1,1936},{9999,0},{12,0},{-1,0}}){
            Game_Calendar.TURN_ID=10;
            Game_Calendar.currentYear=1936;
            bonus.iTurnsLeft=setting[0];
            bonus.iEndYear=setting[1];
            bonus.systemSpiritTickInitialized=true;
            bonus.systemSpiritTickTurn=10;
            c.civGameData.lBonuses.clear();
            c.civGameData.lBonuses.add(bonus);
            String label=(String)duration.invoke(null,bonus);
            Game_Calendar.TURN_ID=11;
            Game_Calendar.currentYear=1937;
            SpiritRules.update(c);
            System.out.println("turns="+setting[0]+" endYear="+setting[1]+" UI="+label+" after New Year count="+c.getBonusesSize()+" remaining="+bonus.iTurnsLeft);
        }
        bonus.systemSpiritInactive=true;
        Class<?> h=Class.forName(SpiritPanel399s9.class.getName()+"$HeaderTitle");
        java.lang.reflect.Constructor<?> ctor=h.getDeclaredConstructors()[0];
        ctor.setAccessible(true);
        SpiritPanel399s9 owner=make(SpiritPanel399s9.class);
        field(SpiritPanel399s9.class,"spirits").set(owner,List.of(bonus));
        Object header=ctor.newInstance(owner,c,32,c.getBonusesSize());
        System.out.println("inactive=true count="+c.getBonusesSize()+" support="+SpiritRules.extra(c,4)+" header="+field(h,"count").get(header));

        FocusTrees.Panel panel=make(FocusTrees.Panel.class);
        panel.cid=1;
        panel.st=new FocusTrees.CountryState();
        FocusTrees.Node node=new FocusTrees.Node();
        node.id="RUS_socdems";
        node.krDays391=7;
        node.turns=2;
        panel.st.activeId=node.id;
        java.lang.reflect.Method progress=CountryPanelChrome399s9.class.getDeclaredMethod("focusProgressLabel",FocusTrees.CountryState.class,FocusTrees.Node.class,int.class);
        progress.setAccessible(true);
        for(int turn=1;turn<=3;turn++){
            Game_Calendar.TURN_ID=20+turn;
            FocusRewards.advanceProgress(1,panel.st);
            int days=CountryPanelChrome399s9.focusDays(1,panel.st);
            System.out.println("focus "+node.id+" turn="+Tempo390.focusTurns(panel)+"/"+FocusClock391.displayTurns(node)+" carry="+IndustryRules.country(1).focusDayCarry148+" progressUnits="+panel.st.progress+" days="+(panel.st.progress*6+IndustryRules.country(1).focusDayCarry148)+" label="+progress.invoke(null,panel.st,node,days)+" complete="+FocusClock391.reached(1,panel.st,node));
        }
    }
}
