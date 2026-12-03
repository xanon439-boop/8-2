package age.of.civilizations2.jakowski.lukasz;
import java.lang.reflect.*;
import java.util.*;
import sun.misc.Unsafe;

final class MarketPressure {
    static final Unsafe U;
    static final Field RESERVE;
    static {
        try {
            var f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);
            U=(Unsafe) f.get(null);
        } catch(Exception e){throw new RuntimeException(e);}
        Field f=null;
        try {f=CampaignTrade.Result.class.getDeclaredField("reservedExport399s");f.setAccessible(true);}
        catch(NoSuchFieldException ignored) {}
        RESERVE=f;
    }
    static <T>T alloc(Class<T> type)throws Exception{return type.cast(U.allocateInstance(type));}
    static void set(Object o,String name,Object v)throws Exception{
       Field field=o.getClass().getDeclaredField(name);field.setAccessible(true);field.set(o,v);
    }
    static Object get(Object o,String name)throws Exception{
        Field field=o.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(o);
    }
    static class Chart extends HashMap<String,TradeRoutes.Route> {
        int clears, rebuilt;
        final Map<String,TradeRoutes.Route> known=new HashMap<>();
        void define(String key, TradeRoutes.Route route){known.put(key,route);}
        @Override public void clear() { clears++;super.clear(); }
        @Override public boolean containsKey(Object key) {
            if (super.containsKey(key)) return true;
            if (!known.containsKey(key)) return false;
            rebuilt++;super.put((String) key,known.get(key));
            return true;
        }
    }
    static class Tracked extends HashMap<Integer,Object> {
        int writes,removes;
        @Override public Object put(Integer k,Object v){ writes++;return super.put(k,v); }
        @Override public Object remove(Object k){ removes++;return super.remove(k); }
    }
    static record Fixture(CampaignTrade.Market market,CampaignTrade.Result[] results,
                         int buyers,int sellers,int cap,Tracked trace,int mode,Chart charts, TradeRoutes routes,
                         Map<Integer,Integer> room, Object berthRoutes, Object shortestRoutes, Object forecastCharts) {}
    static final int RAW=6;

    static Fixture setup(int nb,int ns,int cap,int demand,int mode,int turn)throws Exception{
        int n=nb+ns+1;
        var game=alloc(Game.class);
        var civs=new ArrayList<Civilization>();
        var people=new ArrayList<Player>();
        var countries=new IndustryRules.Country[n];
        var results=new CampaignTrade.Result[n];
        String[] tags=new String[n];
        var tagN=new HashMap<String,Integer>();
        int[] factory=new int[n],ships=new int[n];
        civs.add(null);tags[0]="NONE";
        for(int i=1;i<n;i++){
            var civ=alloc(Civilization.class);
            civ.civGameData=alloc(Save_Civ_GameData.class);
            countries[i]=new IndustryRules.Country();
            civ.civGameData.industry=countries[i];tags[i]="C"+String.format("%03d",i);tagN.put(tags[i],i);
            civ.civGameData.sCivTag=tags[i];
            civ.civGameData.lRelation=new ArrayList<>(Collections.nCopies(n,100f));
            civs.add(civ);results[i]=new CampaignTrade.Result(turn);
            if(RESERVE!=null)RESERVE.set(results[i],new int[RAW]);
            if(i<=nb){
                factory[i]=mode==4?2:96;
                ships[i]=96;
                if((mode!=2 && mode!=6 && mode!=5) || ((mode==2 || mode==6) && i%2==1)){
                    var p=alloc(Player.class);
                    p.savePlayer=alloc(Save_Player_GameData.class);p.savePlayer.iCivID=i;people.add(p);
                }
                int[] targets = new int[RAW];
                Arrays.fill(targets,mode==4?0:demand);
                countries[i].materialStockTargets148=targets;
            } else {
                Arrays.fill(results[i].domestic,cap*2);
                if(RESERVE!=null) Arrays.fill((int[]) RESERVE.get(results[i]),cap);
            }
        }
        set(game,"lCivs",civs);set(game,"iCivsSize",n);
        set(game,"lPlayers",people);set(game,"iPlayersSize",people.size());CFG.game=game;
        for(int i=1;i<=nb;i++){
            if((mode==2 || mode==6) && i%2==0 || mode==4 || mode==5){
               int types=mode==4?1:3;
               int[] choices=mode==4?new int[]{2}:new int[]{0,2,4};
               for(int j=0;j<types;j++){results[i].workloads[choices[j]]=demand;results[i].equipmentLines[choices[j]]=true;}
               var finish=CampaignTrade.class.getDeclaredMethod("finishDemand",CampaignTrade.Result.class);
               finish.setAccessible(true);finish.invoke(null,results[i]);
            }
            if((mode!=2 && mode!=6 && mode!=5) || ((mode==2 || mode==6) && i%2==1)){
                var orders=new HashMap<String,int[]>();
                for(int raw=0;raw<RAW;raw++){
                    int seller=nb+1+(i+raw)%ns;
                    orders.computeIfAbsent(tags[seller],unused -> new int[RAW])[raw]=(demand+7)/8;
                }
                countries[i].materialOrders=orders;
            }
        }
        if(mode==7) {
          for(int buyer=1;buyer<=nb;buyer++){
             var orders=new HashMap<String,int[]>();
             for(int seller=nb+1;seller<n;seller++) orders.put(tags[seller],new int[]{1,0,0,0,0,0});
             countries[buyer].materialOrders=orders;
             countries[buyer].materialStockTargets148=new int[]{1,0,0,0,0,0};
             countries[buyer].tradeManual323=true;
          }
        }
        if(mode==8 || mode==9) {
          int seller=nb+1;
          for(int buyer=1;buyer<=nb;buyer++){
             countries[buyer].materialOrders=new HashMap<>(Map.of(tags[seller],new int[]{2,0,0,0,0,0}));
             countries[buyer].materialStockTargets148=new int[]{16,0,0,0,0,0};
             countries[buyer].tradeManual323=true;
             civs.get(seller).civGameData.lRelation.set(buyer-1,buyer<=nb/2?100f:-99f);
          }
        }
        var market=alloc(CampaignTrade.Market.class);
        var routes=alloc(TradeRoutes.class);
        set(routes,"game",game);
        var room=new HashMap<Integer,Integer>();
        var charts=new Chart();
        for(int i=1;i<=nb;i++)for(int seller=nb+1;seller<n;seller++){
           TradeRoutes.Route route;
           if(mode==3 || mode==6 || mode==7 || mode==9){
               room.put(1000+i,mode==9?2:1600);room.put(1000+seller,10000);
               route=new TradeRoutes.Route(1000+seller,1000+i,13,mode==7?0.6:0.25);
           } else route=TradeRoutes.LAND;
           charts.define(i+"/"+seller+"/false/",route);
        }
        set(routes,"portRoom",room);
        var berthRoutes = new HashMap<>();
        var shortestRoutes = new HashMap<>();
        Object forecastRoutes = new HashMap<>();
        set(routes,"berthRoutes",berthRoutes);
        set(routes,"shortestBerthRoutes",shortestRoutes);
        try {set(routes,"forecastCharts",forecastRoutes);} catch(NoSuchFieldException ignored) {
            forecastRoutes = null;
        }
        charts.put("unrelated", TradeRoutes.LAND);
        set(market,"routes",routes);set(market,"game",game);set(market,"turn",turn);
        set(market,"results",results);set(market,"countries",countries);
        set(market,"factories",factory);set(market,"ships",ships);
        set(market,"locked",new BitSet());set(market,"changedSeller",new BitSet());
        set(market,"countryTags",tags);set(market,"marketKeys",tags);
        set(market,"tags",tagN);set(market,"identities",new HashMap<>());
        var trace=new Tracked();
        set(market,"openOrders",trace);set(market,"routeCache",charts);
        return new Fixture(market,results,nb,ns,cap,trace,mode,charts,routes,room,berthRoutes,shortestRoutes,forecastRoutes);
    }
    static void verify(Fixture x,double ms,int rep,boolean finalCandidate)throws Exception {
        int imports=0,exports=0,charges=0,credits=0, empty=0,min=Integer.MAX_VALUE,max=0,zeroCharged=0;
        for(int i=1;i<x.results.length;i++) {
           var row=x.results[i];
           int got=Arrays.stream(row.imports).sum();
           int sent=Arrays.stream(row.exports).sum();
           imports+=got;exports+=sent;charges+=row.importFactories;credits+=row.exportFactories;
           if(i<=x.buyers && got==0){empty++;if(row.importFactories>0)zeroCharged++;}
           if(i<=x.buyers){min=Math.min(min,got);max=Math.max(max,got);}
           for(int q:row.exports)if(q>x.cap)throw new AssertionError("seller cap "+q+" > "+x.cap);
        }
        if(charges!=credits || (x.mode!=3 && x.mode!=6 && x.mode!=7 && x.mode!=9 ? imports!=exports : imports>exports))
            throw new AssertionError("trade leaks "+imports+" "+exports+" "+charges+" "+credits);
        if(imports<=0)throw new AssertionError("no actual shipments");
        System.out.printf(Locale.ROOT,
          "mode=%d buyers=%d sellers=%d cap=%d trial=%d elapsed=%.1fms sent=%d arrived=%d labor=%d empty=%d range=%d:%d cachePut=%d remove=%d routeClears=%d quoteRoutes=%d chargedWithoutReceipt=%d%n",
          x.mode,x.buyers,x.sellers,x.cap,rep,ms,exports,imports,charges,empty,min,max,x.trace.writes,x.trace.removes,x.charts.clears,x.charts.rebuilt,zeroCharged);
        if(x.mode==8 && finalCandidate) {
            int high=0,low=0;
            for(int i=1;i<=x.buyers;i++) {
                int got=x.results[i].imports[0];
                if(i<=x.buyers/2){high+=got;if(got!=11 && got!=12)throw new AssertionError("high "+got);}
                else{low+=got;if(got!=2 && got!=3)throw new AssertionError("low "+got);}
            }
            if(high!=780 || low!=130)throw new AssertionError("expected largest-remainder split 780/130, got "+high+"/"+low);
            System.out.printf("weighted assertion total high/low receipt=%d/%d%n",high,low);
        }
    }
    static void verifyCaches(Fixture x,boolean finalCandidate)throws Exception {
        if (!finalCandidate || (x.mode!=3 && x.mode!=6 && x.mode!=9)) return;
        if (get(x.market,"routeCache")!=x.charts || !x.charts.containsKey("unrelated")
                || get(x.routes,"berthRoutes")!=x.berthRoutes
                || get(x.routes,"shortestBerthRoutes")!=x.shortestRoutes
                || get(x.routes,"forecastCharts")!=x.forecastCharts)
            throw new AssertionError("probe lost original chart reference or unrelated cached route");
        if (x.charts.clears!=0) throw new AssertionError("unexpected shared route cache clear");
        if (x.mode==6 && x.charts.rebuilt!=1560)
            throw new AssertionError("unexpected quote cache load count: "+x.charts.rebuilt);
        if (x.mode==9) {
            int exhausted=0, committedLots=0;
            for(int i=1;i<=x.buyers;i++){
                int lots=x.results[i].importLotsByMaterial[0];
                committedLots+=lots;
                if(x.room.get(1000+i)!=2-lots) throw new AssertionError("probe consumed buyer port "+i);
                if(x.room.get(1000+i)==0) exhausted++;
            }
            int seller=x.buyers+1;
            if(x.room.get(1000+seller)!=10000-committedLots || exhausted==0)
                throw new AssertionError("unexpected seller berth count or setup did not exercise berth exhaustion");
            System.out.printf("berth exhaustion assertion buyers=%d committedLots=%d caches=preserved%n",exhausted,committedLots);
        }
    }
    public static void main(String[] args)throws Exception{
       int nb=Integer.parseInt(args[0]),ns=Integer.parseInt(args[1]),cap=Integer.parseInt(args[2]),demand=Integer.parseInt(args[3]),mode=Integer.parseInt(args[4]),reps=Integer.parseInt(args[5]);
       boolean finalCandidate=args.length<7 || !args[6].equals("reference");
       for(int i=0;i<reps;i++){
          var x=setup(nb,ns,cap,demand,mode,1+i);
          long start=System.nanoTime();x.market.allocate();
          verify(x,(System.nanoTime()-start)/1e6,i+1,finalCandidate);
          verifyCaches(x,finalCandidate);
       }
    }
}
