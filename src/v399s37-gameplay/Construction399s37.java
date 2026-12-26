package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;

/** Read-only estimate for both construction screens, using the allocation preview. */
final class Construction399s37 {
    private static final Comparator<IndustryRules$Site> JOB_ORDER=new Comparator<IndustryRules$Site>(){
        public int compare(IndustryRules$Site a,IndustryRules$Site b){
            long left=a.job.order,right=b.job.order;
            return left<right?-1:left>right?1:0;
        }
    };

    // Keep source order as well as sorted order. Equal-order jobs use the former
    // as their tie breaker, and a job's order can change in place.
    private static final class ActiveSite {
        final IndustryRules$Site site;
        final IndustryRules$Job job;
        final long order;

        ActiveSite(IndustryRules$Site site){
            this.site=site;
            job=site.job;
            order=job.order;
        }
    }

    private static final class SiteIndex {
        final int queueSize;
        final long queueOrder;
        final Iterable<?> controlled;
        final ArrayList<ActiveSite> active=new ArrayList<ActiveSite>();
        final ArrayList<IndustryRules$Site> sorted=new ArrayList<IndustryRules$Site>();

        SiteIndex(int c,int size,long order){
            queueSize=size;
            queueOrder=order;
            controlled=IndustryRules.controlled(c);
            for(Object item:controlled){
                IndustryRules$Site site=(IndustryRules$Site)item;
                if(site.job==null || site.job.controller!=c)continue;
                active.add(new ActiveSite(site));
                sorted.add(site);
            }
            Collections.sort(sorted,JOB_ORDER);
        }

        boolean matches(int c,int size,long order){
            if(size!=queueSize || order!=queueOrder)return false;
            // Check even previously idle sites for same-turn starts and finishes.
            int i=0;
            for(Object item:controlled){
                IndustryRules$Site site=(IndustryRules$Site)item;
                IndustryRules$Job job=site.job;
                if(job==null || job.controller!=c)continue;
                if(i==active.size())return false;
                ActiveSite old=active.get(i++);
                if(old.site!=site || old.job!=job || old.order!=job.order)return false;
            }
            return i==active.size();
        }
    }

    // Each preview thread owns its map. Drop all civs together on a new game,
    // turn or revision; no preview entries, budgets or progress are cached.
    private static final class PreviewCache {
        final Object game=CFG.game;
        final int turn=Game_Calendar.TURN_ID;
        final long owners=Hoi4State539.ownerRevision();
        final long flushes=Hoi4State539.totalIncrementalFlushes();
        final long rail=RailWorks399s36.stateRevision();
        final HashMap<Integer,SiteIndex> civs=new HashMap<Integer,SiteIndex>();

        boolean current(){
            return game==CFG.game && turn==Game_Calendar.TURN_ID
                && owners==Hoi4State539.ownerRevision()
                && flushes==Hoi4State539.totalIncrementalFlushes()
                && rail==RailWorks399s36.stateRevision();
        }
    }

    private static final ThreadLocal<PreviewCache> CACHE=new ThreadLocal<PreviewCache>();

    private static ArrayList<IndustryRules$Site> factorySites(int c,int size,long order){
        PreviewCache cache=CACHE.get();
        if(cache==null || !cache.current()){
            cache=new PreviewCache();
            CACHE.set(cache);
        }
        Integer key=Integer.valueOf(c);
        SiteIndex index=cache.civs.get(key);
        if(index==null || !index.matches(c,size,order)){
            index=new SiteIndex(c,size,order);
            cache.civs.put(key,index);
        }
        return index.sorted;
    }

    private static boolean isFinite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    static String eta(double remaining,double work){
        if(!isFinite(remaining) || !isFinite(work))return "施工暂停";
        if(remaining<=1e-7)return "等待验收";
        if(!(work>0))return "等待民厂";
        double days=(remaining-1e-7)/work;
        if(!isFinite(days))return "施工暂停";
        return "按当前分配预计还需 "+Math.max(1L,(long)Math.ceil(days))+" 天";
    }

    static void append(ConstructionOverview$Snapshot out,int c){
        IndustryRules$Labor budget=out.labor;
        IndustryRules$Country state=IndustryRules.country(c);
        int[] j=state.railJob36;
        double used=0;
        if(j!=null && j.length>FIRST+1 && j[STEP]>=FIRST && j[STEP]<j.length-1){
            boolean live=valid(c,j);
            used=live?crew(budget.railPool37,j):0;
            out.entries.add(new ConstructionOverview$Entry("rail",j[j[STEP]],"铁路施工",used,MAX_CREW,
                "已通过 "+(j[STEP]-FIRST)+" / "+(j.length-FIRST-1)+" 段",
                live?RailDesk399s37.estimate(j,budget.railPool37):"路线失控 · 暂停施工"));
        }
        double free=Math.max(0,budget.nativeBuild-used);
        double rate=NativeConstruction.rate(c);
        if(!isFinite(rate))rate=0;
        Map progress=state.nativeBuilds;
        HashSet<Long> keys=new HashSet<Long>();
        int queueSize=0;
        long queueOrder=1;
        for(Object item:NativeBuildRules.queue(c)){
            // Fingerprint the live allocation pass, including invalid queue slots.
            queueSize++;
            queueOrder=31*queueOrder+System.identityHashCode(item);
            Construction_GameData b=(Construction_GameData)item;
            if(!NativeBuildRules.valid(c,b))continue;
            NativeBuildRules$Progress p=progress==null?null:(NativeBuildRules$Progress)progress.get(b);
            double left=NativeConstruction.remaining(b,p);
            Long key=NativeConstruction.workKey(b);
            queueOrder=31*queueOrder+(key==null?0:key.longValue());
            boolean first=keys.add(key);
            boolean live=first && NativeConstruction.canAdvance(c,b);
            double n=live && rate>0?Math.min(free,NativeConstruction.need(b,p,rate)):0;
            free-=n;
            String status=left<=1e-7?"等待验收":!first?"等待前一等级":!live?"无法继续施工":
                rate<=0?"施工暂停":eta(left,n*rate);
            out.entries.add(new ConstructionOverview$Entry("native",b.iProvinceID,
                ConstructionOverview.province(b.iProvinceID)+" · "+ConstructionOverview.nativeName(b),
                n,5,"剩余工作量 "+IndustryRules.fmt(left),status));
        }
        ArrayList<IndustryRules$Site> jobs=factorySites(c,queueSize,queueOrder);
        free=budget.factoryBuild;
        double strength=ConstructionCalendar.strength(c);
        for(IndustryRules$Site site:jobs){
            IndustryRules$Job job=site.job;
            boolean blocked=Industry9c.blocked(site);
            double req=ConstructionCalendar.required(job);
            boolean ready=req>0 && isFinite(req) && isFinite(job.progress);
            double n=blocked || !ready?0:Math.min(free,ConstructionCalendar.factoryCrew(c,strength,job));
            free-=n;
            double speed=IndustryRules.factorySpeed(c);
            double made=ConstructionCalendar.adjustFactoryOutput(ConstructionCalendar.output(c,strength,n),job);
            String status=blocked?"槽位已满 · 暂停施工":!ready || !isFinite(speed) || speed<=0?"施工暂停":eta(req-job.progress,made);
            long percent=ready?(long)Math.floor(100*IndustryRules.bound(job.progress/req,0,1)):0;
            ConstructionOverview$Entry entry=new ConstructionOverview$Entry("factory",site.province,
                ConstructionOverview.province(site.province)+" · "+IndustryRules.JOBS[job.kind],n,Math.max(1,job.workers),
                "进度 "+percent+"% · "+(Boolean.TRUE.equals(job.automatic)?"自动分配":"手动上限"),status);
            entry.progress=job.progress;
            out.entries.add(entry);
        }
    }
}
