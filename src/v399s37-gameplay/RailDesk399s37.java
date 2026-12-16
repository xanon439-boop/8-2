package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;
import static age.of.civilizations2.jakowski.lukasz.SupplyMap399s36.*;

/** Both entrances use the same draft, hit test and live construction job. */
final class RailDesk399s37 {
    static boolean ready(){
        if(OrderMenu.active!=null && OrderMenu.active.open)return false;
        if(!HubSupply.mode() || CFG.SPECTATOR_MODE || CFG.menuManager==null || CFG.brushTool){
            reset();builder=0;session=traceGame=null;parent=null;hub=-1;return false;
        }
        int c=current();
        if(session!=CFG.game || c!=builder || started!=Game_Calendar.TURN_ID){
            reset();session=CFG.game;builder=c;started=Game_Calendar.TURN_ID;hub=-1;parent=null;
        }
        // The original base HUD can be hidden while the supply overlay is active.
        return c>0 && DivisionTouch.inputReady() && !SeaMap.specialPicking() &&
            !CFG.menuManager.getInGameView_Options() && !CFG.menuManager.getInGameView_EndOfGame() &&
            !CFG.menuManager.getVisible_InGame_FlagAction() && !CFG.menuManager.getVisible_InGame_FlagAction_Console();
    }

    // Catch a short press before the field controls handle counters, plans and hubs.
    // Leave ordinary map taps, pinch and scrolling to their normal dispatchers.
    static boolean first(int mx,int my){
        if(!HubSupply.mode() || MapPinch385.suppressMapTap() || !Tilt381.tap() ||
                CFG.map.getMapScale().getScaleMode())return false;
        int dx=Tilt381.screenX-x(),dy=Tilt381.screenY-y();
        if(!editing && (dx<0 || dx>=w() || dy<0 || dy>=h()))return false;
        if(!tap(mx,my))return false;
        FieldTouch.cancel();
        LineDrag.cancel();
        DivisionTouch.handledMapTap=true;
        return true;
    }

    static void menu(String title,List<String> ranges,final OrderMenu$Pick range,Runnable back,final int start){
        final Game game=CFG.game;
        final int country=current(),turn=Game_Calendar.TURN_ID;
        if(country<=0 || !own(country,start)){
            OrderMenu.show(title,ranges,range,back);return;
        }
        List<String> rows=new ArrayList<String>(ranges);
        final int extra=rows.size();
        rows.add(IndustryRules.country(country).railJob36==null?"铺设铁路 · 从这里开始":"铁路施工 · 查看进度");
        OrderMenu.show(title,rows,new OrderMenu$Pick(){
            public void choose(int i){
                if(i>=0 && i<extra){range.choose(i);return;}
                if(i!=extra || game!=CFG.game || country!=current() || turn!=Game_Calendar.TURN_ID ||
                   !HubSupply.mode() || !own(country,start))return;
                session=game;builder=country;started=turn;
                int[] job=IndustryRules.country(country).railJob36;
                if(job!=null){confirm(job,true);return;}
                draft=extend(country,null,start,turn);
                editing=draft!=null;
                CampaignFix.selectHub(-1);
                note("起点已选 · 逐格点相邻陆地");
                CFG.setRender_3(true);
            }
        },back);
    }

    static String estimate(int[] j,double pool){
        int n=left(j);
        if(n<=0)return "路段已完工";
        int workers=crew(pool,j);
        return workers==0?"等待可用民厂":"按当前 "+workers+" 座民厂 · 预计还需 "+((n+workers-1)/workers)+" 回合";
    }

    static void confirmJob(final int[] j,final boolean cancel){
        final int country=builder,turn=started;
        final Game game=session;
        final IndustryRules$Country state=IndustryRules.country(country);
        boolean ok=valid(country,j);
        if(!cancel && !ok){note("只能逐格连接己方相邻陆地");return;}
        if(!cancel && left(j)==0){note("这些路段已达五级");return;}
        String summary="铁路施工";
        if(ok){
            int fresh=0,up=0;
            for(int k=j[STEP];k<j.length-1;k++){
                if(level(j[k],j[k+1])==0)fresh++;
                else if(cost(j,k)>0)up++;
            }
            summary+=" · "+SeaMap.place(j[j[STEP]])+" → "+SeaMap.place(j[j.length-1])+
                "\n新建 "+fresh+" 段 · 升一级 "+up+" 段\n"+estimate(j,IndustryRules.labor(country).railPool37);
            if(cancel)summary+="\n本段进度 "+j[WORK]+" / "+cost(j,j[STEP])+" · 剩余工作量 "+left(j);
        }else summary+="\n剩余路线失控 · 暂停施工";
        if(cancel)summary+="\n取消后保留已通车路段";
        OrderMenu.show(summary,Arrays.asList(cancel?"继续保留":"返回编辑",cancel?"取消施工":"开始施工"),
            new OrderMenu$Pick(){public void choose(int i){
                if(i!=1 || game!=CFG.game || country!=current() || turn!=Game_Calendar.TURN_ID ||
                   state!=IndustryRules.country(country) || !HubSupply.mode())return;
                if(cancel){
                    if(state.railJob36!=j)return;
                    state.railJob36=null;
                }else{
                    if(state.railJob36!=null || !valid(country,j) || left(j)==0)return;
                    state.railJob36=j.clone();
                }
                reset();Hoi4Hud.invalidateAlerts();CFG.setRender_3(true);
            }},null);
    }
}
