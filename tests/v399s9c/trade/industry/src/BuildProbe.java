package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.lang.reflect.*;
import static age.of.civilizations2.jakowski.lukasz.TradeProbe.*;

class BuildProbe {
    static void check(boolean actual, String what) {
        if (!actual) throw new AssertionError(what);
    }
    static Fixture build(int law,int oil) throws Exception {
        Fixture f=new Fixture(law,0);
        Province province = alloc(Province.class);
        province.saveProvinceData = alloc(Save_Provinces_GameData.class);
        province.saveProvinceData.wastelandLevel = -1;
        var army = alloc(Province_Army.class);
        army.setCivID(SELLER);
        set(province.saveProvinceData, "lArmies", List.of(army));
        set(province.saveProvinceData, "iTrueOwnerOfProvince", SELLER);
        set(f.game, "lProvinces", List.of(province));
        set(f.game, "iProvincesSize", 1);
        set(f.seller, "lProvinces", List.of(0));
        set(f.seller, "iNumOfProvinces", 1);
        set(f.seller.civGameData, "iCapitalProvinceID", 0);
        f.game.resourceDeposits = new LinkedHashMap<>();
        f.game.resourceDeposits.put(0, new int[]{0, oil, 0, 0, 0, 0});

        f.seller.civGameData.sCivTag="AAA";
        f.buyer.civGameData.sCivTag="BBB";
        Player pl=alloc(Player.class);
        pl.savePlayer=alloc(Save_Player_GameData.class);
        pl.savePlayer.iCivID=SELLER;
        set(f.game,"lPlayers",new ArrayList<>(List.of(pl)));
        set(f.game,"iPlayersSize",1);
        return f;
    }
    static Fixture prepare()throws Exception{
        var f=build(0,0);
        Game_Calendar.currentYear=1936;Game_Calendar.currentMonth=1;Game_Calendar.currentDay=1;
        var p=f.game.getProvince(0);
        f.game.resourceDeposits.put(0,new int[]{0,0,0,0,0,0});
        set(p,"lNeighboringProvinces",List.of());
        var s=alloc(IndustryRules.Site.class);
        s.province=0;s.controller=1;s.slots=20;s.factories=new ArrayList<>();
        var military=new IndustryRules.Factory(true);
        military.manualEquipment=true; military.product=0; military.efficiency=1;
        s.factories.add(military);
        for(int i=0;i<10;i++)s.factories.add(new IndustryRules.Factory(false));
        f.sellerIndustry.sites.put(0,s);
        IndustryRules.INDEX.clear();
        IndustryRules.INDEX.put(0,s);
        IndustryRules.controlDirty=true;
        f.sellerIndustry.autoEquipment=false;
        return f;
    }

    static void settlement(int kind,int existing,boolean near) throws Exception {
        var f=prepare(); var co=f.sellerIndustry;
        var s=IndustryRules.site(0);
        if(existing==0)s.factories.remove(0);
        co.materialStock148=new int[]{2,0,0,0,0,0};
        String start=IndustryRules.start(1,0,kind,5);
        if(s.job==null)throw new AssertionError(start);
        if(near)s.job.progress=s.job.requiredWork-.01;
        CampaignTrade.invalidatePreview();
        var market=new CampaignTrade.Market(f.game,TURN);
        market.allocate();
        var mat=market.results[1]; co.materialResult=mat;
        System.out.printf("before kind=%d existing=%d last=%s steel=%.1f demand=%d rate=%.4f used=%.2f%n",kind,existing,near,mat.inputs()[0],mat.demand[0],mat.productionRate(0),mat.allocation().used[0]);
        CampaignTrade.saveStock(co,mat,false);
        IndustrySettlement.settle(1,co,Game_Calendar.currentTurn());
        check((s.job == null) == near, "I1 completion");
        check(Equipment.stock(1,0) == 34 * existing && co.lastOutput == 34 * existing, "I1 overproduction");
        check((co.materialStock148==null?0:co.materialStock148[0]) == 2 - 2 * existing, "I1 materials");
        System.out.printf("after mil=%.1f finished=%b steel=%d output=%s stock=%.2f saved=%.4f%n",IndustryRules.factories(1,true),s.job==null,(co.materialStock148==null?0:co.materialStock148[0]),Arrays.toString(co.equipmentOutput), Equipment.stock(1,0),co.lastOutput);
    }

    static void repair(double share) throws Exception {
        var f=prepare(); var co=f.sellerIndustry;
        var s=IndustryRules.site(0);
        var mil=s.factories.get(0); mil.health=0.5;
        co.repairShare=share;
        co.materialStock148=new int[]{1,0,0,0,0,0};
        CampaignTrade.invalidatePreview();
        var market=new CampaignTrade.Market(f.game,TURN); market.allocate();
        var mat=market.results[1]; co.materialResult=mat;
        double fc=EquipmentPlanning.forecast(1,null)[0];
        CampaignTrade.saveStock(co,mat,false);
        IndustrySettlement.settle(1,co,Game_Calendar.currentTurn());
        check(co.equipmentOutput[0] == 17 && mat.allocation().used[0] == 1, "I1 repair");
        System.out.printf("repair share=%.2f health=0.5 -> %.4f demand=%d used=%.2f forecast=%.4f actual=%.2f%n",share, mil.health,mat.demand[0],mat.allocation().used[0],fc,co.equipmentOutput[0]);
    }
    static void time(int kind) throws Exception {
        var f=prepare(); var co=f.sellerIndustry;
        co.tradeLaw341=3;
        var s=IndustryRules.site(0);
        String preview = Industry9c.timing(s,kind);
        System.out.printf("start=%s, strength=%.4f speed=%.4f growth=%.4f timing=%s%n", IndustryRules.start(1,0,kind,5),ConstructionCalendar.strength(1), IndustryRules.factorySpeed(1),GrowthRules292.factoryBuildRate(1),Industry9c.timing(s,kind));
        var job=s.job;
        check(preview.equals(Industry9c.timing(s, kind)), "I6 crew before and after");
        check(preview.contains((kind==0?"144":"96") + " 回合"), "I6 preview " + preview);
        job.workers=3;
        check(Industry9c.timing(s,kind).contains((kind==0?"240":"160") + " 回合"), "I6 crew=3");
        job.workers=5;
        int i=0;
        for(;i<300&&s.job!=null;i++){
            var market=new CampaignTrade.Market(f.game,Game_Calendar.currentTurn()); market.allocate(); co.materialResult=market.results[1]; CampaignTrade.saveStock(co,co.materialResult,false); IndustrySettlement.settle(1,co,Game_Calendar.currentTurn());
            if(i==0)System.out.printf("job=%d total=%.2f workers=%d firstWork=%.4f%n",kind,job.requiredWork,job.workers,job.progress);
            Game_Calendar.TURN_ID++;
        }
        check(s.job == null && preview.contains(i + " 回合（" + (3*i) + " 天）"), "I6 time");
        System.out.printf("actual turns=%d days=%d final progress=%.3f finished=%b%n",i,3*i,job.progress,s.job==null);
    }
    static void cache() throws Exception {
        var f=prepare(); var co=f.sellerIndustry;co.materialStock148=new int[]{2,0,0,0,0,0};
        var s=IndustryRules.site(0);
        CampaignTrade.invalidatePreview();
        System.out.println("before conversion demand="+CampaignTrade.productionEstimate(1).demand[0]);
        System.out.println("start="+IndustryRules.start(1,0,3,5));
        check(CampaignTrade.productionEstimate(1).demand[0] == 0, "I5 start preview");
        System.out.println("during conversion demand="+CampaignTrade.productionEstimate(1).demand[0]);
        CampaignTrade.invalidatePreview();
        System.out.println("during conversion refreshed demand="+CampaignTrade.productionEstimate(1).demand[0]);
        IndustryRules.cancel(0);
        check(CampaignTrade.productionEstimate(1).demand[0] == 2 && EquipmentPlanning.forecast(1,null)[0] > 34, "I5 cancel preview");
        System.out.println("cancelled demand="+CampaignTrade.productionEstimate(1).demand[0]+" forecast="+EquipmentPlanning.forecast(1,null)[0]);
        CampaignTrade.invalidatePreview();
        System.out.println("cancelled refreshed demand="+CampaignTrade.productionEstimate(1).demand[0]+" forecast="+EquipmentPlanning.forecast(1,null)[0]);
    }
    static void event(int kind,int op,double amount) {
        var e=new IndustryEvent();
        e.country=1;e.province=0;e.kind=kind;e.op=op;e.amount=amount;
        e.validate();
        e.outcomeAction();
    }
    static void events()throws Exception{
        for(int change:new int[]{0,1}){
            var f=prepare();var s=IndustryRules.site(0);
            IndustryRules.start(1,0,1,5);
            var job=s.job;job.progress=120;
            int before=IndustryUi.count(s,false);
            event(3,1,change);
            check(IndustryUi.count(s,false)==before+change && s.job==job && job.progress==120, "I2 event");
            System.out.printf("civilian event %+d count=%d->%d old military construction %.2f/%.2f retained=%b%n",change,before,IndustryUi.count(s,false),job.progress,job.requiredWork,s.job==job);
        }
        {
            var f=prepare();var s=IndustryRules.site(0);
            IndustryRules.start(1,0,2,5);
            var job=s.job; var civilian=s.factories.get(job.convertIndex);
            double before=IndustryRules.factories(1,false);
            civilian.health=.75;
            check(IndustryRules.factories(1,false)==before && IndustryRules.effective(civilian,s,1)==0, "I3 legacy save");
            event(6,0,100);
            check(IndustryRules.converting(s,civilian) && IndustryRules.factories(1,false)==before, "I3 double-count");
            System.out.printf("condition event set 100%%, conversion=%b converting=%b health=%.2f civilian=%.2f->%.2f%n",s.job==job,IndustryRules.converting(s,civilian),civilian.health,before,IndustryRules.factories(1,false));
            event(6,0,25);
            IndustryRules.cancel(0);
            check(civilian.health == .25 && s.factories.get(3).health == .25, "I3 cancel");
            System.out.printf("condition event set 25%% then cancel conversion, former converting=%.2f other=%.2f%n",civilian.health,s.factories.get(3).health);
        }
        {
            var f=prepare();var s=IndustryRules.site(0);
            IndustryRules.start(1,0,1,5);var job=s.job;
            job.progress=job.requiredWork-1;
            int cap=s.slots;
            event(5,0,11);
            double before=job.progress;
            double factoryCount=s.factories.size();
            IndustrySettlement.settle(1,f.sellerIndustry,Game_Calendar.currentTurn());
            check(s.job==job && job.progress==239 && f.sellerIndustry.lastBuild==0 && IndustryRules.labor(1).factoryBuild==0, "I4 blocked job");
            check(Industry9c.timing(s,1).contains("槽位已满"), "I4 pause hint");
            System.out.printf("capacity event %d->%d factories=%.0f->%d work=%.2f->%.2f spent=%.4f pending=%b%n",cap,s.slots,factoryCount,s.factories.size(),before,job.progress,f.sellerIndustry.lastBuild,s.job!=null);
            event(5,0,12);
            check(Industry9c.timing(s,1).contains("1 回合"), "I6 remaining work");
            Game_Calendar.TURN_ID++;
            IndustrySettlement.settle(1,f.sellerIndustry,Game_Calendar.currentTurn());
            check(s.job == null && s.factories.size() == 12, "I4 resume");
        }
        {
            var f=prepare();var s=IndustryRules.site(0);
            IndustryRules.start(1,0,2,5);
            var job=s.job;
            var target=s.factories.get(job.convertIndex);
            event(4,0,0);
            check(s.job==job && job.convertIndex==0 && s.factories.get(0)==target, "I2 shift");
            event(6,0,0);
            var buf=new java.io.ByteArrayOutputStream();
            try (var out=new java.io.ObjectOutputStream(buf)) { out.writeObject(job); }
            try (var in=new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(buf.toByteArray()))) {
                s.job=(IndustryRules.Job)in.readObject();
            }
            IndustryRules.cancel(0);
            check(target.health==0, "I3 total damage retained across serialization");
        }
    }
    static void switchLine() throws Exception {
        var f=prepare(); var co=f.sellerIndustry;
        var mil=IndustryRules.site(0).factories.get(0);
        CampaignTrade.invalidatePreview();
        String from=Arrays.toString(CampaignTrade.productionEstimate(1).demand);
        Equipment.transfer(1,0,2,1);
        String to=Arrays.toString(CampaignTrade.productionEstimate(1).demand);
        check(mil.product == 2 && mil.efficiency == .5 && !from.equals(to), "line transfer");
        System.out.printf("transfer product=%d efficiency=%.2f demand=%s -> %s%n",mil.product,mil.efficiency,from,to);
        Equipment.assignCount(1,2,0);
        System.out.printf("unassign product=%d demand=%s%n",mil.product,Arrays.toString(CampaignTrade.productionEstimate(1).demand));
        Equipment.assignCount(1,0,1);
        System.out.printf("reassign product=%d efficiency=%.2f demand=%s%n",mil.product,mil.efficiency,Arrays.toString(CampaignTrade.productionEstimate(1).demand));
    }
    public static void main(String[] args) throws Exception {
        events(); cache(); time(0); time(1);for(double share:new double[]{0,.25,1})repair(share);
        for(int kind:new int[]{1,2})for(int existing:new int[]{1,0})for(boolean near:new boolean[]{false,true})settlement(kind,existing,near);
        switchLine();
    }
}
