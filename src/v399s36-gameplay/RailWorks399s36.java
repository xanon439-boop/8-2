package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;


/** One player-ordered route per country. Jobs contain only save-safe primitive data. */
final class RailWorks399s36 {
    static final int STEP=0, WORK=1, BOOKED=2, CREATED=3, FIRST=4;
    static final int MAX_CREW=3;
    static final int[] COST={0,6,9,12,15,18};
    static volatile int stateRev;
    private static volatile int topoRev;
    private static int hubOwnershipRev;

    public static int topologyRevision(){return topoRev;}
    public static int stateRevision(){return stateRev;}

    static Province province(int id){
        Game g=CFG.game;
        return g!=null && id>=0 && id<g.getProvincesSize()?g.getProvince(id):null;
    }
    static boolean own(int c,int id) {
        Province p=province(id);
        return c>0 && p!=null && !p.getSeaProvince() && p.getWasteland()<0 && p.getCivID()==c;
    }
    static boolean adjacent(int a,int b){
        Province p=province(a);
        if(p==null || a==b)return false;
        for(int i=0;i<p.getNeighboringProvincesSize();i++)if(p.getNeighboringProvinces(i)==b)return true;
        return false;
    }
    static int level(int a,int b) {
        int[] rail=province(a).saveProvinceData.rail361;
        if(rail!=null)for(int i=0;i+1<rail.length;i+=2)if(rail[i]==b)return rail[i+1];
        return 0;
    }
    static int[] link(int[] old,int other,int level) {
        if(old==null)return new int[]{other,level};
        for(int i=0;i+1<old.length;i+=2)if(old[i]==other){
            int[] next=old.clone();
            next[i+1]=level;
            return next;
        }
        int[] next=Arrays.copyOf(old,old.length+2);
        next[old.length]=other;
        next[old.length+1]=level;
        return next;
    }

    // Each accepted tap appends exactly one edge. No path finder or infill.
    static int[] extend(int c,int[] j,int next,int turn){
        if(!own(c,next))return null;
        if(j==null){
            int[] first=new int[FIRST+1];
            first[STEP]=FIRST;first[CREATED]=turn;first[FIRST]=next;
            return first;
        }
        int last=j[j.length-1];
        if(!adjacent(last,next)||!adjacent(next,last))return null;
        for(int i=FIRST;i<j.length;i++)if(j[i]==next)return null;
        int[] result=Arrays.copyOf(j,j.length+1);
        result[j.length]=next;
        return result;
    }
    static int[] undo(int[] j){
        return j==null || j.length<=FIRST+1 ? null : Arrays.copyOf(j,j.length-1);
    }
    static boolean valid(int c,int[] j) {
        if(j==null || j.length<FIRST+2 || j[STEP]<FIRST || j[STEP]>=j.length-1)return false;
        for(int i=j[STEP];i<j.length;i++){
            if(!own(c,j[i]))return false;
            if(i>j[STEP] && (!adjacent(j[i-1],j[i]) || !adjacent(j[i],j[i-1])))return false;
        }
        return true;
    }
    static int cost(int[] j,int i) {
        int n=level(j[i],j[i+1]);
        return n<0 || n>=5?0:COST[n+1];
    }
    static int left(int[] j) {
        int n=-j[WORK];
        for(int i=j[STEP];i<j.length-1;i++)n+=cost(j,i);
        return Math.max(0,n);
    }

    static int crew(double free,int[] job){
        return Math.min(Math.min(MAX_CREW,(int)Math.max(0,free)),left(job));
    }
    static double preview(int c,double free) {
        int[] job=IndustryRules.country(c).railJob36;
        return job==null || !valid(c,job)?free:free-crew(free,job);
    }
    static double reserve(int c,double free){
        pending.remove();
        IndustryRules$Country country=IndustryRules.country(c);
        int[] j=country.railJob36;
        if(!valid(c,j))return free;
        int turn=IndustrySettlement.workTurn();
        if(turn<j[CREATED] || j[BOOKED]>=turn+1)return free;
        int start=j[STEP];
        while(j[STEP]<j.length-1 && cost(j,j[STEP])==0)j[STEP]++;
        if(j[STEP]==j.length-1){
            country.railJob36=null;
            stateRev++;
            return free;
        }
        if(j[STEP]!=start)stateRev++;
        int use=crew(free,j);
        if(use==0)return free;
        pending.set(new Booking(country,c,j,turn,use));
        return free-use;
    }
    // Commit after the game's worker allocation succeeds, never on UI estimates.
    static final ThreadLocal<Booking> pending=new ThreadLocal<Booking>();
    static final class Booking {
        final IndustryRules$Country country;
        final int c,turn,use;
        final int[] job;
        Booking(IndustryRules$Country country,int c,int[] j,int turn,int use){
            this.country=country;this.c=c;this.job=j;this.turn=turn;this.use=use;
        }
    }
    static void finish(int c){
        Booking b=pending.get();
        pending.remove();
        if(b==null || b.c!=c || b.country.railJob36!=b.job || !valid(c,b.job))return;
        if(advance(b.job,b.turn,b.use))b.country.railJob36=null;
    }
    static boolean advance(int[] j,int turn,int use) {
        if(j[BOOKED]>=turn+1 || turn<j[CREATED] || use<=0)return false;
        j[BOOKED]=turn+1;
        j[WORK]+=use;
        boolean changed=false;
        while(j[STEP]<j.length-1){
            int k=j[STEP],need=cost(j,k);
            if(j[WORK]<need)break;
            if(need>0){
                int a=j[k],b=j[k+1],tier=level(a,b)+1;
                Save_Provinces_GameData pa=province(a).saveProvinceData,pb=province(b).saveProvinceData;
                int[] x=link(pa.rail361,b,tier),y=link(pb.rail361,a,tier);
                pa.rail361=x;pb.rail361=y;
                j[WORK]-=need;
                changed=true;
            }
            j[STEP]++;
        }
        stateRev++;
        if(changed){topoRev++;Rail361.changed();SupplyRules.invalidate();}
        return j[STEP]>=j.length-1;
    }

    static void capture(Province p,int to){
        if(p==null || p.saveProvinceData==null || p.getSeaProvince())return;
        int from=p.getCivID();
        if(from==to)return;
        Save_Provinces_GameData s=p.saveProvinceData;
        if(s.iSupply>0)hubOwnershipRev++;
        s.railReady36=s.hubReady36=0;
        if(from>0 && to>0 && CFG.game!=null && CFG.menuManager!=null &&
                CFG.menuManager.getInGameView() && CFG.game.getCivsAtWar(from,to)){
            int now=Game_Calendar.TURN_ID;
            boolean home=p.getTrueOwnerOfProvince()==to;
            if(s.rail361!=null && s.rail361.length>=2)s.railReady36=now+(home?1:2);
            if(s.iSupply>0)s.hubReady36=now+(home?2:3);
        }
        if(s.iSupply>0 || (s.rail361!=null && s.rail361.length>=2))topoRev++;
        stateRev++;
    }

    static int railLeft(Province p){return Math.max(0,p.saveProvinceData.railReady36-Game_Calendar.TURN_ID);}
    static int hubLeft(Province p){return Math.max(0,p.saveProvinceData.hubReady36-Game_Calendar.TURN_ID);}
    static long output(long n,int id) {
        Province p=province(id);
        if(p==null)return n;
        long base=n>Long.MAX_VALUE/2?Long.MAX_VALUE:Math.max(0L,n)*2;
        int rem=hubLeft(p);
        if(rem==0)return base;
        int percent=rem==1?65:rem==2?30:0;
        return (base/100)*percent+(base%100)*percent/100;
    }
    static int transport(int a,int b){
        if(province(a)==null || province(b)==null)return 0;
        return usable(a,b,level(a,b));
    }
    static int usable(int a,int b,int tier){
        if(tier<=0)return 0;
        int rem=Math.max(railLeft(province(a)),railLeft(province(b)));
        return rem==0?tier:rem==1?Math.max(1,tier/2):0;
    }

    // flows holds the class monitor. Nested calls need independent queue stamps
    // and country results because the returned values can outlive the call.
    private static final class FlowSlot {
        int[] queue,queued;
        int epoch;
        FlowCache[] countries;

        FlowCache country(int c,int size,int n){
            if(countries==null)countries=new FlowCache[Math.max(1,size)];
            else if(countries.length<size)countries=Arrays.copyOf(countries,size);
            FlowCache cache=countries[c];
            if(cache==null || cache.values.length!=n)countries[c]=cache=new FlowCache(n);
            return cache;
        }

        int prepare(int n){
            if(queue==null || queue.length<n+1)queue=new int[n+1];
            if(queued==null || queued.length<n)queued=new int[n];
            if(epoch==Integer.MAX_VALUE){
                Arrays.fill(queued,0);
                epoch=0;
            }
            return ++epoch;
        }
    }
    private static final FlowSlot[] flowSlots={new FlowSlot(),new FlowSlot(),new FlowSlot()};
    private static int flowDepth;
    private static Game flowGame;
    private static java.lang.reflect.Field outerGame;

    // Rail361 stamps cacheGame before compute but inserts the result afterwards.
    // Expire that stamp only, keeping domestic topology versions reusable.
    private static void expireForeignFlow(){
        try{
            if(outerGame==null){
                java.lang.reflect.Field field=Rail361.class.getDeclaredField("cacheGame");
                field.setAccessible(true);
                outerGame=field;
            }
            outerGame.set(null,null);
        }catch(ReflectiveOperationException | SecurityException unavailable){
            Rail361.changed();
        }
    }

    // Public results stay province-indexed. Only reached endpoints need clearing.
    private static final class FlowCache {
        final float[] values;
        int[] active=new int[16];
        int count,rev,version,turn;
        long signature;
        int[] hubs;
        boolean valid,repair,foreign;
        FlowCache(int n){
            values=new float[n];
            Arrays.fill(values,-1f);
        }
        void mark(int id){
            if(count==active.length)active=Arrays.copyOf(active,count*2);
            active[count++]=id;
        }
        void reset(){
            valid=false;
            while(count>0)values[active[--count]]=-1f;
            repair=foreign=false;
        }
    }

    // capture tracks ownership changes without rescanning every hub per query.
    private static long topoSignature(int capital,int[] hubs){
        return ((long)capital<<32) ^ ((long)(hubs==null?0:hubs.length)<<16)
                ^ (hubOwnershipRev & 0xffffffffL);
    }

    // Follow the best bottleneck, including parallel detours. The same damaged
    // section never compounds its half-capacity penalty along successive edges.
    static synchronized float[] flows(int c){
        Game g=CFG.game;
        if(flowGame!=g){
            for(FlowSlot slot:flowSlots)slot.countries=null;
            flowGame=g;
        }
        int depth=flowDepth++;
        try{
            FlowSlot slot=depth<flowSlots.length?flowSlots[depth]:new FlowSlot();
            return computeFlow(c,g,slot,depth==0);
        }finally{
            flowDepth=depth;
        }
    }

    private static float[] computeFlow(int c,Game g,FlowSlot slot,boolean outer){
        int n=g.getProvincesSize();
        int size=g.getCivsSize();
        if(c<=0 || c>=size || g.getCiv(c)==null)c=0;
        int capital=c==0?-1:g.getCiv(c).getCapitalProvinceID();
        if(!own(c,capital))capital=-1;
        int turn=Game_Calendar.TURN_ID,rev=topoRev,version=Rail361.version;
        int[] hubs=HubSupply.hubs;
        long signature=topoSignature(capital,hubs);
        FlowCache cache=slot.country(c,size,n);
        if(outer){
            // Both accepted and denied foreign crossings can change within a turn.
            if(cache.valid && !cache.foreign && cache.rev==rev && cache.version==version &&
                    cache.hubs==hubs && cache.signature==signature &&
                    (turn==cache.turn || (turn>cache.turn && !cache.repair))){
                cache.turn=turn;
                return cache.values;
            }
        }
        cache.reset();
        cache.rev=rev;cache.version=version;cache.turn=turn;
        cache.signature=signature;cache.hubs=hubs;
        float[] f=cache.values;
        if(capital<0){cache.valid=true;return f;}
        int qlen=n+1;
        int epoch=slot.prepare(n);
        int[] queue=slot.queue,queued=slot.queued;
        cache.mark(capital);
        f[capital]=1;queue[0]=capital;queued[capital]=epoch;
        int head=0,tail=1;
        while(head!=tail){
            int a=queue[head];head=(head+1)%qlen;queued[a]=0;
            Province p=g.getProvince(a);
            int[] r=p.saveProvinceData.rail361;
            if(r==null || r.length<2)continue;
            int delay=railLeft(p);
            for(int i=0;i+1<r.length;i+=2){
                int b=r[i],tier=r[i+1];
                if(b<0 || b>=n || tier<1 || tier>5 || f[b]>=f[a])continue;
                Province q=g.getProvince(b);
                if(q==null || q.saveProvinceData==null)continue;
                if(q.getCivID()!=c){
                    cache.foreign=true;
                    if(!Rail361.passable(g,c,q))continue;
                }
                int wait=Math.max(delay,railLeft(q));
                if(wait>0)cache.repair=true;
                if(wait>=2)continue;
                float next=Math.min(f[a],Rail361.FLOW[tier]*(wait>0?.5f:1f));
                if(next<=f[b])continue;
                if(f[b]<0)cache.mark(b);
                f[b]=next;
                int[] onward=q.saveProvinceData.rail361;
                if(onward==null || onward.length<2 ||
                        (onward.length==2 && onward[0]==a))continue;
                if(queued[b]!=epoch){queued[b]=epoch;queue[tail]=b;tail=(tail+1)%qlen;}
            }
        }
        if(cache.foreign)expireForeignFlow();
        cache.valid=true;
        return f;
    }
}
