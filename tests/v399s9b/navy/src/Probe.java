package age.of.civilizations2.jakowski.lukasz;
import java.lang.reflect.*;
import java.util.*;
import java.io.*;
public class Probe {
    static void init(Class<?> t,String key,Object o)throws Exception {
        var f=t.getDeclaredField(key); f.setAccessible(true); f.set(null,o);
    }
    public static void main(String[] args)throws Exception{
        trial(0,0,true);
        trial(0,0,false);
        trial(80,0,true);
        trial(0,3,true);
        trial(0,0,true,true);
        dock();
    }
    static void trial(int org,int oldJob,boolean undo)throws Exception{
        trial(org,oldJob,undo,false);
    }
    static void trial(int org,int oldJob,boolean undo,boolean mixed)throws Exception{
        System.out.println("---- mixed="+mixed+" org="+org+" prior="+oldJob+" undo="+undo);
        Game_Calendar.TURN_ID=123;
        NavalHome300.undo=null;

        var st=new NavalRules.SavedState();
        init(NavalRules.class,"cachedGame",CFG.game);
        init(NavalRules.class,"provinceZone",new int[12]);
        NavalRules.STATES.put(1,st);
        var fl=new NavalRules.Fleet();
        fl.mission=0; fl.ships[0]=4; fl.navalFormation=1;
        SeaBattle.status(fl).org=org;
        var voy=new SeaMap.Voyage();
        voy.fleet=fl;voy.slot=-1;voy.home=true;voy.path=new int[]{1,2,3};voy.index=0;voy.rate=1;
        SeaMap.trips(st).add(voy);
        var group=new NavalFormations.Formation(1);
        st.navalFormations=new LinkedHashMap<>(Map.of(1,group));
        var second = new NavalRules.Fleet();
        second.ships[0]=3; second.navalFormation=1;
        var other = new SeaMap.Voyage();
        if(mixed){
            SeaBattle.status(second).org=80;
            other.fleet=second;other.slot=-1;other.home=true;other.path=new int[]{1,2,3};other.rate=1;
            SeaMap.trips(st).add(other);
        }
        var draft=new SeaAreas.Draft(1,mixed?List.of(fl,second):List.of(fl));
        if(oldJob!=0) {
            fl.pendingRouteWaitTurn=0;
            group.job=oldJob; group.areas=new int[]{5}; FormationOrders.queue(fl,oldJob,group.areas);
            fl.pendingRouteWait=3; fl.pendingRouteWaitTurn=122;
        }
        draft.formation=1;draft.job=2;draft.zones.put(0,0);
        var old=NavalHome300.snapshot(draft);
        System.out.println("before org="+SeaBattle.status(fl).org+" ships="+fl.total()+" position="+SeaMap.fleetPosition(st,fl)+" available="+NavalFormations.availableForMission(st,fl,1,1)+" pending="+fl.formationTaskPending+" job="+group.job+" snapshot="+old.size());
        NavalHome300.quickStart(draft); boolean ok=NavalHome300.undoAvailable(1);
        System.out.println("commit="+ok+" issue="+draft.failure+" extra="+draft.partialNotice+" pending="+fl.formationTaskPending+" areas="+Arrays.toString(fl.pendingFormationAreas)+" job="+group.job);
        if(!ok)throw new AssertionError("commit");

        if(!NavalHome300.undoAvailable(1))throw new AssertionError("undo");
        if(mixed&&(!fl.formationTaskPending||second.combat.area==null))throw new AssertionError("mixed order");
        if(undo) NavalHome300.slot0Action();
        System.out.println("afterChoice pending="+fl.formationTaskPending+" areas="+Arrays.toString(fl.pendingFormationAreas)+" pendingJob="+fl.pendingFormationJob+" groupJob="+group.job+" groupAreas="+Arrays.toString(group.areas)+" mission="+fl.mission+" action="+fl.formationTaskIssue);

        int expected=undo?oldJob:2;
        if(group.job!=expected || !Arrays.equals(group.areas,expected==0?null:new int[]{expected==3?5:0}))throw new AssertionError("group undo");
        if(expected==0&&(fl.formationTaskPending||fl.pendingFormationJob!=0||fl.pendingFormationAreas!=null))throw new AssertionError("residual pending");
        if(expected==3&&(fl.pendingRouteWait!=3||fl.pendingRouteWaitTurn!=122||!Arrays.equals(fl.pendingFormationAreas,new int[]{5})))throw new AssertionError("prior queue");
        if(mixed&&(!other.home||second.formationTaskPending||second.combat.area!=null))throw new AssertionError("mixed undo");
        if(mixed){
            var bytes=new ByteArrayOutputStream();
            try(var out=new ObjectOutputStream(bytes)){out.writeObject(st);}
            try(var in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))){st=(NavalRules.SavedState)in.readObject();}
            NavalRules.STATES.put(1,st);
            for(var trip:SeaMap.trips(st)) {
                if(!trip.home||trip.fleet.formationTaskPending||trip.fleet.combat.area!=null)throw new AssertionError("reloaded");
                if(trip.fleet.total()==4){ voy=trip; fl=trip.fleet; }
            }
            group=NavalFormations.find(st,1);
            if(group.job!=0||group.areas!=null)throw new AssertionError("group reloaded");
        }
        Game_Calendar.TURN_ID++;
        SeaBattle.status(fl).org=80;
        FormationOrders.resume(1,st);
        if((fl.combat.area==null?0:fl.combat.area.job)!=expected||fl.formationTaskPending)throw new AssertionError("recovery");
        if(voy.home!=(expected==0)||expected==0&&!Arrays.equals(voy.path,new int[]{1,2,3}))throw new AssertionError("home path");
        System.out.println("afterRecovery pending="+fl.formationTaskPending+" activeArea="+(fl.combat.area==null?"none":Arrays.toString(fl.combat.area.cells))+" mission="+fl.mission+" groupJob="+group.job+" groupAreas="+Arrays.toString(group.areas)+" activeJob="+(fl.combat.area==null?0:fl.combat.area.job)+" home="+voy.home+" route="+Arrays.toString(voy.path));
    }
    static void dock(){
        var state=new NavalRules.SavedState();
        var fleet=new NavalRules.Fleet();
        fleet.ships[0]=2;
        SeaBattle.status(fleet).org=40;
        SeaBattle.hull(fleet,0)[0]=55;
        fleet.fuel230=new FuelLogistics.Usage();
        fleet.fuel230.turn=Game_Calendar.TURN_ID;
        fleet.fuel230.wanted=10;
        fleet.fuel230.supplied=5;
        state.reserve[0]=3;
        var send=new int[state.reserve.length];
        send[0]=2;
        System.out.println("dock start ships="+fleet.total()+" reserve="+state.reserve[0]+" hp="+Arrays.toString(SeaBattle.hull(fleet,0))+" fuel=5/10 org=40");
        if(!NavalCommand.reinforceDocked(state,fleet,send))throw new AssertionError();
        if(fleet.total()!=4 || state.reserve[0]!=1 || !Arrays.equals(SeaBattle.hull(fleet,0),new int[]{55,100,100,100})
                || fleet.fuel230.supplied!=5 || fleet.fuel230.wanted!=10 || fleet.combat.org!=70) throw new AssertionError("dock merge");
        System.out.println("dock end ships="+fleet.total()+" reserve="+state.reserve[0]+" hp="+Arrays.toString(SeaBattle.hull(fleet,0))+" fuel="+fleet.fuel230.supplied+"/"+fleet.fuel230.wanted+" org="+fleet.combat.org);
    }
}
