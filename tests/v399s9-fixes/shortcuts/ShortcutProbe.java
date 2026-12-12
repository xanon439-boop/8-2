package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.reflect.*;

// UI host fixtures. Run the release shortcut callbacks, BoardData400, DomesticDesk,
// CountryPanelLive399s9, IntelPanel399s9, DiplomaticIntel and Dip345 from the game JAR.
class MenuManager {
    int conscription;
    void setUpdateSliderMenuPosY(boolean b) {}
    void openConscriptionLaw() {
        ShortcutProbe.check(FieldTouch.openingNational && FieldTouch.nationalGame==CFG.game
                && FieldTouch.child==6 && FieldTouch.nation==1,"wrong conscription context");
        conscription++;
    }
}
class FieldTouch {static boolean openingNational;static Game nationalGame; static int nation,child;}
class SliderMenuTitle {
    int h;
    SliderMenuTitle(String s,int h,boolean b,boolean c){this.h=h;}
    int getHeight(){return h;}
}
class CFG {
    static MenuManager menuManager=new MenuManager();
    static Game game=new Game();
    static int GAME_WIDTH=1280,GAME_HEIGHT=720,TEXT_HEIGHT=16,PADDING=6,FOG_OF_WAR;
    static boolean SPECTATOR_MODE;
    static int getActiveCivInfo(){return 1;}
    static int frontTextWidth(String s){return s.length()*12;}
    static Image activeCivLeader;
    static void exceptionStack(Throwable t){throw new AssertionError(t);}
}
class Game {
    Civilization[] civs={null,new Civilization(),new Civilization()};
    long campaignIntelSeed=1234;
    int campaignIntelTurn=12;
    int[] intelObservationTurns={-1,9,9};
    long[][] campaignIntelSnapshot={null,{800,12,40,8},{550,100,12,9}};
    Civilization getCurrentCiv(){return civs[1];}
    Civilization getCiv(int i){return civs[i];}
    int getCivsSize(){return civs.length;}
}
class Civilization {
    Save_Civ_GameData civGameData=new Save_Civ_GameData();
    float getStability(){return 0f;}
    int getNumOfUnits(){return 37;}
}
class Save_Civ_GameData {IndustryRules.Country industry=new IndustryRules.Country();}
class IndustryRules {
    static class Country {HashSet<Integer> attache345=new HashSet<>();}
    static List<?> controlled(int civ){return Collections.emptyList();}
}
class EventData {static double read(String key,int civ){return 1000*civ;}}
class NavalDockWorks {static NavalRules.SavedState saved(int civ){return null;}}
class NavalIndustry {static int operationalDocks(int civ,NavalRules.SavedState state){return 14;}}
class DivisionRuntime {static boolean active(int civ){return false;}}
class FrontlineRules {static boolean valid(int civ){return civ>0&&civ<3;}}
class CountryControl {static int player(int id){return -1;}}
class Game_Calendar {static int currentTurn(){return 12;}}
class FrontRoster {static int civ=1; static int country(){return civ;}}
class DivisionTouch {static boolean ready=true;static boolean inputReady(){return ready;}}
class ManpowerSupport {
    static String[] LAWS={"测试法案"};
    static int available(Civilization c){return 210;}
    static long deployed(Civilization c){return 3500;}
    static int law(Civilization c){return 0;}
    static String fmt(long n){return Long.toString(n);}
    static class ManpowerTop extends MenuElement {}
}
class CountrySpirits {
    static void anchor(SliderMenu menu,int x,int y){}
    static int stripHeight(){return 0;}
}
class DeputySupport {static Save_Civ_GameData active(){return null;}}
class UiLayout {
    static List<String> labels=new ArrayList<>();
    static void label(SpriteBatch batch,String text,int x,int y,Color c,float s){labels.add(text);}
}
class AdaptiveUi$Theme {static void rect(SpriteBatch batch,int x,int y,int w,int h,Color color){}}
class StabilityTop extends MenuElement {}
class StabilityFix {static int shortage(Civilization c){return 0;}}
class NationalStability370 {static float base(Civilization c){return .3f;}}
class SpiritRules {static double extra(Civilization c,int kind){return 0d;}}
class WarSupportRules {static float value(Civilization c){return 55f;}}
class PartyChart {
    static class DetailsButton extends MenuElement {}
    static class FocusButton extends MenuElement {}
    static String familyName(Civilization c,PartyPolitics.State s,int i){return "党派";}
    static int[] displayShares(int c,PartyPolitics.State s){return s.shares;}
    static Texture texture(SpriteBatch b,PartyPolitics.State s,int[] shares){return null;}
}
class PartyPolitics {
    static int incumbent(State s){return 0;}
    static String displayName(State s,int i){return s.parties[i];}
    static class State {int[] shares={1000}; String[] parties;State(String... p){parties=p;}}
    static State current;
    static State state(int c){ShortcutProbe.check(c>0,"invalid civ");return current;}
}
class PartyPanel399s9 {
    static int opens;
    static void open(Game g,int c){ShortcutProbe.check(g==CFG.game && c==1,"wrong party context");opens++;}
}
class OrderMenu {
    interface Pick {void choose(int index);}
    static String title;
    static List<String> items;
    static Pick pick;
    static void show(String t,List<String> opts,Pick cb,Runnable r){title=t;items=opts;pick=cb;}
}
class ArmyDesk400 { static int opens; static boolean openPool(){opens++;return true;} }
class Board400 { static int opens; static boolean openPolitics(){opens++;return true;} }
class LawDesk400 { static int opens; static boolean openLaws(){opens++;return true;} }
class DecisionDesk { static int opens; static void open(){opens++;} }

public class ShortcutProbe {
    static void check(boolean ok,String error){if(!ok)throw new AssertionError(error);}
    static Object field(Object x,String key)throws Exception{
        Field f=x.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(x);
    }
    static Menu_InGame hud(MenuElement el) throws Exception {
        Class<?> unsafe=Class.forName("sun.misc.Unsafe");
        Field f=unsafe.getDeclaredField("theUnsafe");f.setAccessible(true);
        Menu_InGame menu=(Menu_InGame)unsafe.getMethod("allocateInstance",Class.class).invoke(f.get(null),Menu_InGame.class);
        el.setVisible(true);
        menu.initMenu(new SliderMenuTitle("",32,false,false),0,32,600,250,Arrays.asList(el),false,true);
        return menu;
    }
    static void manpower() throws Exception {
        MenuElement el=new ManpowerSupport.ManpowerTop();
        Menu_InGame menu=hud(el);
        for(int i=0;i<2;i++) {
            PartyPolitics.current=i==0?null:new PartyPolitics.State("test");
            OrderMenu.pick=null;
            menu.actionElement(0);check(OrderMenu.pick!=null,"manpower unhandled");
            check(OrderMenu.title.contains("测试法案")&&OrderMenu.items.equals(Arrays.asList("调整征兵法案","管理集团军与兵池","打开政治总览")),"manpower menu");
            for(int j=0;j<3;j++) OrderMenu.pick.choose(j);
            check(CFG.menuManager.conscription==i+1&&!FieldTouch.openingNational
                &&ArmyDesk400.opens==i+1&&Board400.opens==i+1&&LawDesk400.opens==0,"wrong target");
            System.out.println("P2-03 manpower parties="+(i>0)+" -> openConscriptionLaw, child=6, nation=1, army and politics preserved");
        }
        BoardData400.Page page=new BoardData400.Page();page.civ=1;
        check(BoardData400.run(page,BoardData400.ACT_CONSCRIPTION)==null&&CFG.menuManager.conscription==3,"board");
        for(int i=0;i<3;i++) {
            OrderMenu.pick=null;
            CFG.SPECTATOR_MODE=i==0; DivisionTouch.ready=i!=1; el.setVisible(i!=2);
            check(GameUiPolish399s9.handleTopBarClick(menu,0)&&OrderMenu.pick==null,"suppression "+i);
        }
        System.out.println("P2-03 board -> same conscription callback; spectator/pending input/hidden -> no menu");
    }
    static void politics() throws Exception {
        Menu_InGame stability=hud(new StabilityTop());
        int before=Board400.opens;
        PartyPolitics.State[] fixtures={null,new PartyPolitics.State((String[])null),new PartyPolitics.State(),new PartyPolitics.State("one"),new PartyPolitics.State("one","two")};
        SliderMenu menu=new SliderMenu();
        MenuElement details=new PartyChart.DetailsButton();
        menu.initMenu(new SliderMenuTitle("",32,false,false),0,32,600,250,Arrays.asList(details),false,true);
        for(int j:new int[]{3,0,4,2,1,3}) {
            PartyPolitics.current=fixtures[j];
            UiLayout.labels.clear();
            CountryPanelLive399s9.drawPoliticsCard(menu,new SpriteBatch(),0,0,false);
            check(details.getClickable()==(j>2)&&details.getVisible()==(j>2)
                    &&(details.getHeight()>0&&details.getWidth()>0)==(j>2),"stale details target "+j);
            check(UiLayout.labels.contains(j>2?"政党详情 >":"暂无政党数据"),"context prompt");
            check(UiLayout.labels.contains("0%")&&UiLayout.labels.contains("55%"),"stability / war support");
            System.out.println("P2-04 card fixture="+j+" clickable="+details.getClickable()+" labels="+UiLayout.labels);
        }
        for(int i=0;i<fixtures.length;i++) {
            PartyPolitics.current=fixtures[i];
            OrderMenu.items=null;stability.actionElement(0);
            boolean enabled=i>2;
            check(OrderMenu.items.size()==(enabled?3:2) && OrderMenu.items.contains("查看执政党与政局")==enabled,"party shortcut "+i);
            for(int j=0;j<OrderMenu.items.size();j++)OrderMenu.pick.choose(j);
            check(Board400.opens==before+i+1&&DecisionDesk.opens==i+1&&PartyPanel399s9.opens==Math.max(0,i-2),"wrong action");
            System.out.println("P2-04 fixture="+i+" menu="+OrderMenu.items);
        }
        FrontRoster.civ=0;
        OrderMenu.items=null;stability.actionElement(0);
        check(OrderMenu.items.size()==2,"no civ");
        FrontRoster.civ=1;
        GameUiPolish399s9.openMetricShortcutMenu("战争支持度",false);
        check(OrderMenu.items.get(2).equals("法案与动员"),"laws hidden");OrderMenu.pick.choose(2);
        check(LawDesk400.opens==1,"laws action");
        System.out.println("P2-04 no civ -> 2 items; war support -> laws retained");
    }
    static void intel() throws Exception {
        Class<IntelPanel399s9> t=IntelPanel399s9.class;
        Constructor<IntelPanel399s9> ctor=t.getDeclaredConstructor();ctor.setAccessible(true);
        IntelPanel399s9 panel=ctor.newInstance();
        Method rebuild=t.getDeclaredMethod("rebuild");rebuild.setAccessible(true);rebuild.invoke(panel);
        Method bind=t.getDeclaredMethod("bind",int.class,int.class);bind.setAccessible(true);
        HashSet<Integer> attaches=CFG.game.getCiv(1).civGameData.industry.attache345;
        for(int i=0;i<5;i++) {
            int target=i==0?1:2;
            if(i==1)attaches.add(2);else attaches.clear();
            CFG.SPECTATOR_MODE=i==3;CFG.FOG_OF_WAR=i==4?2:0;
            if(i==2){ DiplomaticIntel.captureAtTurn();CFG.game.intelObservationTurns[2]=9; }
            bind.invoke(panel,1,target);
            String footer=(String)field(panel,"footer"),status=(String)field(field(panel,"header"),"status");
            String[] vals=(String[])field(panel,"values");
            System.out.println("P2-05 target="+target+" attache="+(i==1)+" spectator="+CFG.SPECTATOR_MODE+" fog="+CFG.FOG_OF_WAR+" "+status+" "+Arrays.toString(vals)+" "+footer);
            check(footer.startsWith(new String[]{"本国实时统计数据","他国精确情报","估算误差","他国精确情报","尚未采集"}[i]),"wrong country label");
            if(i==2) check(footer.contains("旧情报")&&status.contains("第9回合"),"estimate age");
            else check(status.equals(i==4?"暂无可靠情报":"实际数据"),"precision status");
            for(String v:vals)check(v.startsWith("约 ")==(i==2)&&v.equals("未知")==(i==4),"metric precision");
        }
    }
    public static void main(String[] args)throws Exception{
        Touch399s6b.densityOverride=2;
        manpower();politics();intel();
        System.out.println("PASS ui-shortcuts");
    }
}
