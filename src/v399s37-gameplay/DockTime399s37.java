package age.of.civilizations2.jakowski.lukasz;

/** Forecast only on hover and when opening a project, never per frame. */
final class DockTime399s37 {
    private static boolean isFinite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    static String preview(ConstructionRows$Site site){
        int c=site.civ,port=site.provinceId;
        NavalRules$SavedState s=NavalDockWorks.saved(c);
        if(s!=null && NavalDockWorks.pending(s,port))return project(c,s,port);
        if(!NavalDockWorks.atPort(c,port))return "港口不可用";
        if(s!=null && NavalDockWorks.built(s,port)>=4)return "船坞已满";
        double free=IndustryRules.freeWorkers(c);
        return time(213,Math.min(5,free),speed(c));
    }
    static double speed(int c){
        return ConstructionCalendar.industrialOutput(c,ConstructionCalendar.strength(c),1);
    }
    static String time(double left,double workers,double rate){
        if(!(rate>0) || !isFinite(rate) || !isFinite(workers))return "施工暂停";
        if(!(workers>0))return "等待民厂";
        return IndustryRules.fmt(workers)+" 民厂 · "+Construction399s37.eta(left,workers*rate);
    }
    static String project(int c,NavalRules$SavedState s,int port){
        if(NavalDockWorks.paused(s,port))return "已暂停";
        IndustryRules$Labor l=IndustryRules.labor(c);
        double free=l.dockBuild+l.idle;
        if(s.dockDue>0 && !NavalDockWorks.paused(s,-1)){
            boolean active=NavalDockWorks.legacyPortAvailable(c,s);
            if(port==-1)return !active?"港口不可用":free<1?"等待民厂":
                    Construction399s37.eta(DockProject.remaining(s),1);
            if(active && free>=1)free--;
        }
        double rate=speed(c);
        if(s.dockProjects!=null)for(Object key:s.dockProjects.keySet()){
            int id=(Integer)key;
            if(NavalDockWorks.paused(s,id))continue;
            if(!NavalDockWorks.atPort(c,id) || NavalDockWorks.built(s,id)>=4){
                if(id==port)return "港口不可用或船坞已满";
                continue;
            }
            Double work=NavalDockWorks.workLeft(s,id);
            if(work==null){
                if(id==port)return free<1?"等待民厂":Construction399s37.eta(NavalDockWorks.order(s,id),1);
                if(free>=1)free--;
                continue;
            }
            double workers=!(rate>0) || !isFinite(rate) || !isFinite(work)?0:Math.min(free,Math.min(NavalDockWorks.crewLimit(s,id),work/rate));
            if(id==port)return time(work,workers,rate);
            free-=workers;
        }
        return "工程已变更";
    }
}
