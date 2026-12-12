package age.of.civilizations2.jakowski.lukasz;
import java.lang.reflect.*;
import java.util.*;
import java.io.*;
public class Navy {
    static void init(Class<?> t,String key,Object o)throws Exception {
        var f=t.getDeclaredField(key); f.setAccessible(true); f.set(null,o);
    }
    static void mount(NavalRules.SavedState st)throws Exception{
        init(NavalRules.class,"cachedGame",CFG.game);
        init(NavalRules.class,"provinceZone",new int[12]);
        NavalRules.STATES.put(1,st);
    }
    static NavalRules.SavedState copy(NavalRules.SavedState st)throws Exception{
        var bytes=new ByteArrayOutputStream();
        try(var out=new ObjectOutputStream(bytes)){out.writeObject(st);}
        try(var in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))){return (NavalRules.SavedState)in.readObject();}
    }
    static void trial(int formation, int reload)throws Exception{
        Game_Calendar.TURN_ID=123;
        NavalHome300.undo=null;
        var st=new NavalRules.SavedState();
        mount(st);
        var fl=new NavalRules.Fleet();
        fl.mission=0; fl.ships[0]=4; fl.navalFormation=formation;
        SeaBattle.status(fl).org=80;
        var voy=new SeaMap.Voyage();
        voy.fleet=fl;voy.slot=-1;voy.home=true;voy.path=new int[]{1,2,3};voy.index=0;voy.rate=1;
        SeaMap.trips(st).add(voy);
        if(formation>0)st.navalFormations=new LinkedHashMap<>(Map.of(1,new NavalFormations.Formation(1)));
        var draft=new SeaAreas.Draft(1,List.of(fl));
        draft.formation=formation;draft.job=2;draft.zones.put(0,0);
        var earlier=copy(st);
        System.out.println("formation="+formation+" reloadMode="+reload+" start="+NavalRules.totalShips(1));
        NavalHome300.quickStart(draft);
        if(!NavalHome300.undoAvailable(1))throw new AssertionError("commit failed");
        if(reload!=0){
            var round=reload==1 ? earlier : copy(st);
            if(reload!=4) NavalRules.reset();
            mount(round);
            st=round;
            if(reload==3)Game_Calendar.TURN_ID++;
        }
        System.out.printf("before undo available=%s ships=%d voyages=%d oldFleetLive=%s%n",NavalHome300.undoAvailable(1),NavalRules.totalShips(1),SeaMap.trips(st).size(),NavalFormations.live(st).contains(fl));
        if(NavalHome300.undoAvailable(1)!=(reload==0))throw new AssertionError("undo availability");
        if(reload==0) NavalHome300.slot0Action();
        else NavalHome300.undoLast();
        if(reload==0 && fl.mission!=0) throw new AssertionError("live order did not undo");
        if(NavalHome300.undoAvailable(1)) throw new AssertionError("stale snapshot");
        System.out.printf("after undo ships=%d voyages=%d oldFleetLive=%s%n",NavalRules.totalShips(1),SeaMap.trips(st).size(),NavalFormations.live(st).contains(fl));
        var round=copy(st);
        mount(round);
        if(NavalRules.totalShips(1)!=4||SeaMap.trips(round).size()!=1)throw new AssertionError("ship count");
        System.out.printf("after resave ships=%d voyages=%d%n",NavalRules.totalShips(1),SeaMap.trips(round).size());
    }
    // 批次中第二支舰队失效，第一支舰队也不能被部分撤回。
    static void mixed()throws Exception{
        var state=new NavalRules.SavedState();
        mount(state);
        var fleets=new ArrayList<NavalRules.Fleet>();
        for(int i=0;i<2;i++) {
            var fleet=new NavalRules.Fleet();
            fleet.ships[0]=4;
            fleets.add(fleet);
            var trip=new SeaMap.Voyage();
            trip.fleet=fleet;
            trip.slot=-1;
            trip.path=new int[]{1,2};
            SeaMap.trips(state).add(trip);
        }
        NavalHome300.remember(1,NavalHome300.snapshot(new SeaAreas.Draft(1,fleets)));
        if(!NavalHome300.undoAvailable(1))throw new AssertionError("live batch");
        fleets.get(0).mission=2;
        SeaMap.trips(state).remove(1);
        if(NavalHome300.undoAvailable(1))throw new AssertionError("stale batch");
        NavalHome300.undoLast();
        if(fleets.get(0).mission!=2||NavalRules.totalShips(1)!=4)throw new AssertionError("partial undo");
        System.out.println("PASS N1 mixed fleet batch");
    }
    public static void main(String[] args)throws Exception{
       mixed();
       for(int formation=0;formation<2;formation++)for(int reload=0;reload<5;reload++)trial(formation,reload);
    }
}
