package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.lang.reflect.*;
class MenuManager {void setUpdateSliderMenuPosY(boolean yes){}}
class CFG {
    static int frontTextWidth(String value){return value.length()*12;}
    static MenuManager menuManager=new MenuManager();
    static int GAME_WIDTH=1280,GAME_HEIGHT=720,TEXT_HEIGHT=16,PADDING=6;
}
class AdaptiveUi {static int bottom=0;}
class SliderMenuTitle {
    int h;
    SliderMenuTitle(String name,int h,boolean a,boolean b){this.h=h;}
    int getHeight(){return h;}
}
class Game {Civilization getCiv(int index){return new Civilization();}}
class Civilization {String getCivName(){return "Test";}}
class FrontRoster {static int country(){return 1;}}
class Game_Calendar {static int currentTurn(){return 1;}}
class ModalGuard399s9 {static void deactivate(SliderMenu panel){}}
class PartyDecisions {static String opened;static void openParty(String p){opened=p;}}
class PartyPolitics {
    static class State {String[] parties; State(int n){parties=new String[n];for(int i=0;i<n;i++) parties[i]="test"+i;}}
    static int incumbent(State s){return 0;}
    static int winner(State s){return 0;}
}
class PartyModels399s6 {static int[] colors(PartyPolitics.State s,int i){return new int[]{0,0,0};}}
class PartyChart {static int[] displayShares(int c,PartyPolitics.State s){return new int[s.parties.length];}}
class PartyGovernment {static String stabilitySummary(Civilization c,PartyPolitics.State s){return "";}}
class PartyElections {
    static String standing(PartyPolitics.State s){return "";}
    static String schedule(Game g,int c,PartyPolitics.State s){return "";}
}
public class ScrollProbe {
    static Object field(Object obj,String key)throws Exception{
        Field f=obj.getClass().getDeclaredField(key);f.setAccessible(true);
        return f.get(obj);
    }
    static void test(boolean party,int n)throws Exception{
        Class<? extends SliderMenu> type=party?PartyPanel399s9.class:SpiritPanel399s9.class;
        Constructor<? extends SliderMenu> ctor=type.getDeclaredConstructor();
        ctor.setAccessible(true);
        SliderMenu owner=ctor.newInstance();
        Method bind=party?type.getDeclaredMethod("bind",Game.class,int.class,PartyPolitics.State.class)
                         :type.getDeclaredMethod("bind",Civilization.class,List.class,int.class);
        bind.setAccessible(true);
        if(party)bind.invoke(owner,new Game(),1,new PartyPolitics.State(n));
        else bind.invoke(owner,new Civilization(),Collections.nCopies(n,new CivBonus_GameData()),0);
        MenuElement last=owner.getMenuElement(n-1);
        MenuElement footer=owner.getMenuElement(n);
        int footerY=footer.getPosY()+owner.getMenuPosY();
        int pad=(Integer)field(owner,"pad");
        int rawHeight=party?(Integer)field(last,"rowHeight"):(Integer)field(owner,"rowH");
        int rawY=(Integer)field(last,"rowY");
        int need=Math.max(0,rawY+rawHeight+pad-owner.getHeight());
        owner.updateMenuPosY(-100000);
        int limit=owner.getScrollableY()?owner.getPosY()-owner.getNewMenuPosY():0;
        owner.setMenuPosYNow399s9(-100000);
        owner.updateMenuElements_IsInView();
        int offset=owner.getPosY()-owner.getMenuPosY();
        int visible=last.getHeight();
        if (offset!=need || limit!=need || visible!=rawHeight || !last.getClickable())
            throw new AssertionError("last row not fully reachable: "+type+" n="+n);
        owner.actionElement(n-2);
        owner.actionElement(n-1);
        System.out.printf("%s n=%d bodyH=%d pad=%d lastY=%d lastH=%d need=%d scrollLimit=%d forcedLimit=%d lastVisible=%d clickable=%b selectedAfterTap=%d%n", type.getSimpleName(),n,owner.getHeight(),pad,rawY,rawHeight,need,limit,offset,visible,last.getClickable(),(Integer)field(owner,"selected"));
        if ((Integer)field(owner,"selected")!=n-1) throw new AssertionError("last row click");
        if(footer.getPosY()+owner.getMenuPosY()!=footerY)throw new AssertionError("footer moved");
        if(party) {
            PartyDecisions.opened=null;
            owner.actionElement(n);
            if (!("test"+(n-1)).equals(PartyDecisions.opened)) throw new AssertionError("wrong party decision");
        }
        if (need>0) {
            owner.setMenuPosYNow399s9(owner.getPosY()-need+rawHeight-1);
            owner.updateMenuElements_IsInView();
            if (last.getHeight()!=1 || last.getClickable()) throw new AssertionError("cutoff slice");
            owner.actionElement(n-2);
            owner.actionElement(n-1);
            if((Integer)field(owner,"selected")!=n-2) throw new AssertionError("clipped row action");
        }
        if(party)bind.invoke(owner,new Game(),1,new PartyPolitics.State(3));
        else bind.invoke(owner,new Civilization(),Collections.nCopies(3,new CivBonus_GameData()),0);
        if(owner.getScrollableY() || owner.getMenuPosY()!=owner.getPosY())
            throw new AssertionError("rebind retained previous scroll");
    }
    public static void main(String[] args)throws Exception{
        for (int[] sample:new int[][]{{1280,720,1},{1280,720,2},{2340,1080,3}}){
            CFG.GAME_WIDTH=sample[0];CFG.GAME_HEIGHT=sample[1];CFG.TEXT_HEIGHT=16*sample[2];
            Touch399s6b.densityOverride=sample[2];
            System.out.printf("W=%d H=%d density=%s%n",sample[0],sample[1],sample[2]);
            for(boolean party:new boolean[]{true,false})for(int n:new int[]{3,10,12,20})test(party,n);
        }
    }
}
