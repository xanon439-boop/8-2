package age.of.civilizations2.jakowski.lukasz;

/** Supply is sampled per division, once during the three-day maintenance pass.
 * Tooltips, planning and combat read the sample without charging another turn. */
final class Logistics399s36 {
    static final double[] ATTACK={0,.05,.15,.30,.45,.60};
    static final double[] DEFENSE={0,.02,.08,.15,.25,.40};
    static final double[] RECOVERY={0,.15,.35,.60,.80,.95};
    static final double[] RATE={1,.95,.85,.75,.60,.45,.30,.25,.20,.15,.10,.075,.05};

    static int radius(int setting) {
        // HubSupply.effectiveRange adds two tiles to positive base radii.
        return EarthAlignment386.isRefinedEarth() ? (setting==3?10:setting+3) : setting;
    }

    static double orgRecoveryFactor(int distance) {
        if (distance < 0) return 0.60;
        if (distance <= 10) return 1.0;
        if (distance == 11) return 0.85;
        return distance == 12 ? 0.75 : 0.60;
    }

    static double replacement(SupplyNetwork net,int hub,int distance) {
        if (net==null || net.coverage==null || distance<0 || distance>=RATE.length ||
                hub<0 || hub>=net.coverage.length) return 0;
        float fraction=net.coverage[hub];
        return fraction>0 ? RATE[distance]*Math.min(1f,fraction) : 0;
    }

    static double partial(int country,int id) {
        SupplyNetwork net=SupplyNetwork.published;
        if(net==null || SupplyNetwork.publishedGame!=CFG.game ||
                id<0 || net.nodes==null || id>=net.nodes.length || net.coverage==null ||
                net.replacementDistances==null || id>=net.replacementDistances.length)return 0;
        int hub=net.stationFor(country,id);
        if(hub<0)return 0;
        int distance=net.replacementDistances[id];
        if(CFG.game.getProvince(id).getCivID()!=country){
            if(net.guestStations==null)return 0;
            SupplyNetwork$Station station=(SupplyNetwork$Station)net.guestStations.get(
                    ((long)country<<32)|(id&0xffffffffL));
            if(station==null || station.hub!=hub)return 0;
            distance=station.distance;
        }
        return replacement(net,hub,distance);
    }

    static int gap(int id,int country) {
        SupplyNetwork net=SupplyNetwork.published;
        if (net==null || SupplyNetwork.publishedGame!=CFG.game || id<0 || net.nodes==null || id>=net.nodes.length) return 0;
        int hub=country>0?net.stationFor(country,id):net.nodes[id];
        if (hub<0 || net.coverage==null || hub>=net.coverage.length) {
            return SupplyRules.supplied!=null && id<SupplyRules.supplied.length && SupplyRules.supplied[id]?0:100;
        }
        return Math.max(0,Math.min(100,100-Math.round(100f*net.coverage[hub])));
    }

    // The saved severity is in percent. One full delivery halves the previous
    // effect, the second clears it. A partial delivery never counts as a full one.
    static boolean advance(DivisionModel$Division d,int turn,int missing) {
        if(d.logTurn36==turn+1)return false;
        d.logTurn36=turn+1;
        if(missing>0){
            d.logDays36=d.logRelief36?1:Math.min(5,d.logDays36+1);
            d.logLoss36=Math.min(100,missing);
            d.logRelief36=false;
            if(d.logDays36>=3) d.stability=Math.max(0,d.stability-
                    d.cap()*(d.logDays36-2)*.02*d.logLoss36/100.0);
        } else if(d.logDays36>0 && !d.logRelief36){
            d.logRelief36=true;
            d.logLoss36/=2;
        } else {
            d.logLoss36=d.logDays36=0;
            d.logRelief36=false;
        }
        return true;
    }

    static void maintain(DivisionModel$Division d, DivisionRuntime$World w) {
        int gap=gap(d.province,w.c);
        if(d.supplyShortage>0)gap=100;
        if(!advance(d,w.turn(),gap))return;
        // The original maintenance pass already charges wear on unpaid upkeep.
        if(gap>0 && d.supplyShortage==0)
            Equipment.wear(d,DivisionBalance.upkeep(d)*.10*d.logDays36*gap/100.0);
    }

    static double factor(DivisionModel$Division d,int civ,boolean attack) {
        int days=Math.max(0,Math.min(5,d.logDays36)), missing=d.logLoss36;
        if(days==0 || d.logRelief36){
            int now=gap(d.province,civ);
            if(now>0 && (days==0 || now>missing)){days=1;missing=now;}
        }
        return 1.0-(attack?ATTACK:DEFENSE)[days]*missing/100.0;
    }

    static double recovery(DivisionModel$Division d,double base) {
        int days=Math.max(0,Math.min(5,d.logDays36));
        return base*(1.0-RECOVERY[days]*d.logLoss36/100.0);
    }

    static float estimate(int id) {
        Province p=FrontlineRules.province(id);
        if(p==null || p.getSeaProvince() || p.getCivID()<=0)return 0;
        SupplyRules.ensure();
        return (float)(ATTACK[Math.min(5,Math.max(1,p.getIsNotSuppliedForXTurns()+1))]*gap(id,0)/100.0);
    }
}
