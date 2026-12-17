package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;

/** Supply map only. The terrain pass paints routes; the screen pass owns buttons. */
final class SupplyMap399s36 {
    static final Color FULL=new Color(.11f,.49f,.29f,1), GOOD=new Color(.46f,.72f,.33f,1),
        LOW=new Color(.95f,.76f,.25f,1), BAD=new Color(.95f,.39f,.10f,1),
        EMPTY=new Color(.81f,.13f,.10f,1), LONG=new Color(.36f,.04f,.08f,1),
        TRACE=new Color(.26f,.94f,1,1), INK=new Color(.065f,.10f,.14f,.96f),
        GOLD=new Color(.83f,.72f,.46f,1), WHITE=new Color(.97f,.96f,.90f,1),
        MUTED=new Color(.39f,.44f,.45f,.95f), SEL=new Color(.12f,.27f,.28f,1);
    static final Color saved=new Color();
    static Game session,traceGame;
    static int builder,started,hub=-1,version,traceTurn;
    static boolean editing,railMode;
    static int[] draft,parent;
    static float[] traceFlows;
    static float traceFlow=-1f;
    static int traceCiv=-1,traceCap=-1,traceRailLeft=-1,traceRev=-1;
    static int a,b,tier;
    static int demand(Province p){
        return Logistics399s36.gap(p.getProvinceID(),0);
    }
    static Color tint(int gap,int turns){
        return gap>=100?(turns>=2?LONG:EMPTY):gap>=60?BAD:gap>=30?LOW:gap>=10?GOOD:FULL;
    }
    static Color color(Province p) {
        if(!SupplyView.visible(p))return SupplyView.GREY;
        return tint(demand(p),p.getIsNotSuppliedForXTurns());
    }
    static String label(Province p,int original) {
        int gap=demand(p);
        if(gap>=100)return p.getIsNotSuppliedForXTurns()>=2?"持续断供":"断供";
        if(gap>=60)return "严重短缺";
        if(gap>=30)return "补给紧张";
        if(gap>=10)return "基本充足";
        return original==2?"本地自给":"充足";
    }
    static void detail(StringBuilder out,int id) {
        Province p=province(id);
        if(!SupplyView.visible(p))return;
        int rem=railLeft(p),wait=hubLeft(p);
        if(rem>0)out.append("\n铁路修复还需 ").append(rem).append(" 回合");
        if(wait>0)out.append("\n中心修复还需 ").append(wait).append(" 回合");
        int missing=demand(p);
        if(missing==100)SupplyReplenishment.describeCutoff(out,p.getIsNotSuppliedForXTurns());
        out.append("\n配送满足 ").append(100-missing).append('%');
        if(missing>0){
            int k=Math.min(5,Math.max(1,p.getIsNotSuppliedForXTurns()+1));
            out.append(" · 驻守估算  攻 −").append(Math.round(Logistics399s36.ATTACK[k]*missing))
               .append("%  防 −").append(Math.round(Logistics399s36.DEFENSE[k]*missing))
               .append("%  恢复 −").append(Math.round(Logistics399s36.RECOVERY[k]*missing)).append('%');
        }
    }
    static void rect(SpriteBatch sb,int x,int y,int w,int h,Color c){
        if(w>0&&h>0)AdaptiveUi$Theme.rect(sb,x,y,w,h,c);
    }
    static void warning(SpriteBatch sb,int x,int y,Province p){
        if(p==null || HubSupply.mode() || !SupplyView.visible(p) || demand(p)<60)return;
        saved.set(sb.getColor());
        rect(sb,x+4,y-1,9,13,INK);
        rect(sb,x+7,y,3,7,LOW);
        rect(sb,x+7,y+9,3,2,LOW);
        sb.setColor(saved);
    }

    // Trace a working best-capacity route once per selection or network revision.
    public static void invalidateTrace(){
        hub=-1;parent=null;traceRev=-1;traceCiv=-1;traceCap=-1;traceRailLeft=-1;
        traceFlows=null;traceFlow=-1f;
    }
    static void trace(){
        int selected=HubSupply.selected;
        Province p=province(selected);
        boolean visible=p!=null && SupplyView.visible(p);
        int c=visible?p.getCivID():-1;
        int cap=-1;
        if(visible && CFG.game!=null && c>0 && c<CFG.game.getCivsSize() && CFG.game.getCiv(c)!=null)
            cap=CFG.game.getCiv(c).getCapitalProvinceID();
        int selectedRailLeft=visible && p.saveProvinceData!=null?railLeft(p):-1;
        if(selected==hub && version==Rail361.version && traceRev==RailWorks399s36.stateRev &&
           traceTurn==Game_Calendar.TURN_ID && traceGame==CFG.game && c==traceCiv &&
           cap==traceCap && selectedRailLeft==traceRailLeft)return;
        float[] flow=null;
        if(visible && p.saveProvinceData!=null && CFG.game!=null && c>0 &&
           c<CFG.game.getCivsSize() && CFG.game.getCiv(c)!=null)flow=Rail361.flows(c);
        float selectedFlow=flow!=null && selected>=0 && selected<flow.length?flow[selected]:-1f;
        traceGame=CFG.game;version=Rail361.version;traceTurn=Game_Calendar.TURN_ID;
        traceRev=RailWorks399s36.stateRev;
        traceFlows=flow;traceFlow=selectedFlow;traceCiv=c;traceCap=cap;traceRailLeft=selectedRailLeft;
        hub=selected;parent=null;
        if(!visible || p.saveProvinceData==null || flow==null)return;
        if(hub<0 || hub>=flow.length || cap<0 || cap>=flow.length || flow[hub]<=0 || cap==hub)return;
        int[] prev=new int[flow.length],q=new int[flow.length];
        Arrays.fill(prev,-1);
        prev[cap]=cap;q[0]=cap;
        int end=1;
        for(int i=0;i<end && prev[hub]<0;i++){
            int u=q[i];
            Province from=province(u);
            if(from==null || from.saveProvinceData==null)continue;
            int[] rail=from.saveProvinceData.rail361;
            if(rail==null)continue;
            for(int k=0;k+1<rail.length;k+=2){
                int v=rail[k],lv=rail[k+1];
                if(v<0 || v>=flow.length || prev[v]>=0 || flow[v]<flow[hub] || lv<1 || lv>5)continue;
                Province to=province(v);
                if(to==null || to.saveProvinceData==null)continue;
                int wait=Math.max(railLeft(from),railLeft(to));
                if(wait>=2 || Rail361.FLOW[lv]*(wait>0?.5f:1f)<flow[hub])continue;
                prev[v]=u;q[end++]=v;
            }
        }
        if(prev[hub]<0)return;
        parent=new int[flow.length];
        Arrays.fill(parent,-1);
        for(int i=hub;i!=cap;i=prev[i])parent[i]=prev[i];
    }
    static void beforeRails(){
        railMode=HubSupply.mode();
        if(railMode)trace();
    }
    static void edge(int from,int to,int level){a=from;b=to;tier=level;}
    static void segment(SpriteBatch sb,float x,float y,float u,float v,float width,Color stock){
        if(!railMode){Map382.railSegment(sb,x,y,u,v,width,stock);return;}
        Province p=province(a),q=province(b);
        if(p==null || q==null)return;
        boolean repair=railLeft(p)>0 || railLeft(q)>0;
        boolean cut=stock==Rail361.CUT;
        boolean path=parent!=null && a<parent.length && b<parent.length && (parent[a]==b || parent[b]==a);
        float w=1.5f+.55f*tier;
        if(repair || cut){
            float dx=u-x,dy=v-y;
            int count=Math.min(48,Math.max(1,(int)Math.ceil(Math.sqrt(dx*dx+dy*dy)/14.0)));
            for(int i=0;i<count;i++){
                float start=(float)i/count,stop=(i+.63f)/count;
                Map382.railSegment(sb,x+dx*start,y+dy*start,x+dx*stop,y+dy*stop,w,repair?BAD:EMPTY);
            }
        }else{
            Color tint=path?TRACE:stock==Rail361.OTHER?MUTED:Math.max(demand(p),demand(q))>=30?LOW:WHITE;
            Map382.railSegment(sb,x,y,u,v,w+(path?1:0),tint);
        }
    }

    static void route(SpriteBatch sb,int[] job,float zoom,boolean preview){
        if(job==null)return;
        int x0=0,y0=0;
        for(int i=job[STEP];i<job.length;i++){
            Province p=province(job[i]);
            if(p==null)return;
            int x=RailPos362.x(p,zoom),y=RailPos362.y(p,zoom);
            if(i>job[STEP] && Math.abs(x-x0)<CFG.GAME_WIDTH &&
                Math.max(x,x0)>=0 && Math.min(x,x0)<=CFG.GAME_WIDTH &&
                Math.max(y,y0)>=0 && Math.min(y,y0)<=CFG.GAME_HEIGHT)
                Map382.railSegment(sb,x0,y0,x,y,4,preview?TRACE:GOLD);
            if(x>=0 && x<CFG.GAME_WIDTH && y>=0 && y<CFG.GAME_HEIGHT){
                rect(sb,x-5,y-5,10,10,INK);
                rect(sb,x-3,y-3,6,6,i==job.length-1?WHITE:preview?TRACE:GOLD);
            }
            x0=x;y0=y;
        }
    }

    static void hubs(SpriteBatch sb){
        if(!HubSupply.mode() || CFG.game!=HubSupply.game)return;
        saved.set(sb.getColor());
        try {
            float zoom=CFG.map.getMapScale().getCurrentScale();
            int w=Math.max(24,Math.min(40,CFG.TEXT_HEIGHT+12));
            for(int id:HubSupply.hubs){
                Province p=province(id);
                if(p==null || !p.getDrawProvince() || !SupplyView.visible(p))continue;
                int x=SeaMap.x(p,zoom)-w/2,y=SeaMap.y(p,zoom)+1;
                if(x+w<0 || x>=CFG.GAME_WIDTH || y<0 || y>=CFG.GAME_HEIGHT)continue;
                int gap=demand(p),left=hubLeft(p);
                rect(sb,x,y,w,5,INK);
                int percent=left>0?(int)output(100,id):100-gap;
                rect(sb,x+1,y+1,Math.max(2,(w-2)*percent/100),3,left>0?BAD:tint(gap,0));
                if(left>0 || id==HubSupply.selected){
                    String label=left>0?"修 "+left:percent+"%";
                    int tw=CFG.frontTextWidth(label);
                    rect(sb,x+(w-tw)/2-3,y+6,tw+6,CFG.TEXT_HEIGHT+4,INK);
                    CFG.drawText(sb,label,x+(w-tw)/2,y+8,left>0?LOW:WHITE);
                }
            }
            if(builder>0 && session==CFG.game && !CFG.SPECTATOR_MODE && current()==builder){
                int[] job=IndustryRules.country(builder).railJob36;
                if(editing || (job!=null && valid(builder,job)))route(sb,editing?draft:job,zoom,editing);
            }
        }finally{sb.setColor(saved);}
    }

    static int current(){
        if(CFG.SPECTATOR_MODE || CFG.game==null || CFG.PLAYER_TURNID<0 || CFG.PLAYER_TURNID>=CFG.game.getPlayersSize())return 0;
        return CFG.game.getPlayer(CFG.PLAYER_TURNID).getCivID();
    }
    static void reset(){editing=false;draft=null;}
    private static void clearActive(){
        reset();RailTouch399s39.reset();invalidateTrace();
        builder=0;session=traceGame=null;
    }
    static boolean active(){
        if(OrderMenu.active!=null){
            RailTouch399s39.reset();
            return false;
        }
        if(!HubSupply.mode() || CFG.SPECTATOR_MODE || CFG.game==null || CFG.menuManager==null ||
            !CFG.menuManager.getInGameView() || CFG.menuManager.getInGameView_Options() ||
            CFG.menuManager.getInGameView_EndOfGame() || CFG.brushTool){
            clearActive();
            return false;
        }
        int c=current();
        if(session!=CFG.game || c!=builder || started!=Game_Calendar.TURN_ID){
            clearActive();
            session=CFG.game;builder=c;started=Game_Calendar.TURN_ID;
        }
        return c>0 && !SeaMap.specialPicking() && DivisionTouch.inputReady() &&
            !CFG.menuManager.getVisible_InGame_FlagAction() && !CFG.menuManager.getVisible_InGame_FlagAction_Console();
    }
    static int h(){return Math.max(36,CFG.TEXT_HEIGHT*2+8);}
    static int y(){return Math.max(h()+8,CFG.GAME_HEIGHT/10);}
    static int w(){return Math.min(CFG.GAME_WIDTH/4,Math.max(116,CFG.TEXT_HEIGHT*8));}
    static int x(){return (CFG.GAME_WIDTH-w()*(editing?3:1))/2;}
    static void button(SpriteBatch sb,int i,String label,boolean ready) {
        int x=x()+i*w(),y=y(),w=w()-2,h=h();
        rect(sb,x,y,w,h,INK);
        rect(sb,x+1,y+1,w-2,h-2,ready?GOLD:MUTED);
        rect(sb,x+2,y+2,w-4,h-4,ready?SEL:INK);
        CFG.drawText(sb,label,x+(w-CFG.frontTextWidth(label))/2,y+(h-CFG.TEXT_HEIGHT)/2,ready?WHITE:MUTED);
    }
    static void toolbar(SpriteBatch sb){
        if(!active() || sb==null || !sb.isDrawing())return;
        saved.set(sb.getColor());
        try{
            int[] j=IndustryRules.country(builder).railJob36;
            if(!editing){
                button(sb,0,j==null?"铺设铁路":"铁路施工",true);
                if(j!=null && j.length>=FIRST+2){
                    int width=w()-6;
                    rect(sb,x()+2,y()+h()-6,width,4,INK);
                    rect(sb,x()+2,y()+h()-6,Math.max(2,width*(j[STEP]-FIRST)/(j.length-1-FIRST)),4,GOLD);
                }
            }else{
                button(sb,0,"取消",true);
                button(sb,1,"撤回一格",draft!=null);
                boolean ok=draft!=null && draft.length>FIRST+1;
                button(sb,2,draft==null?"点起点":ok?"确认施工":"点相邻格",ok);
            }
        } finally {sb.setColor(saved);}
    }
    static void note(String text){PBEditSafety.toast(text);}
    static void confirm(final int[] j,final boolean cancel){
        final int country=builder,turn=started;
        final Game game=session;
        final IndustryRules$Country state=IndustryRules.country(country);
        boolean ok=valid(country,j);
        if(!cancel && !ok){note("只能逐格连接己方相邻陆地");return;}
        if(!cancel && left(j)==0){note("这些路段已达五级");return;}
        String summary="铁路 · "+SeaMap.place(j[j[STEP]])+" → "+SeaMap.place(j[j.length-1]);
        if(ok){
            int fresh=0,up=0;
            for(int k=j[STEP];k<j.length-1;k++){
                if(level(j[k],j[k+1])==0)fresh++;
                else if(cost(j,k)>0)up++;
            }
            int remain=left(j);
            summary+="\n新建 "+fresh+" 段 · 升一级 "+up+" 段\n最多 3 座民厂 · 建设至少还需 "+((remain+2)/3)+" 回合";
            if(cancel)summary+="\n本段进度 "+j[WORK]+" / "+cost(j,j[STEP])+" · 剩余工作量 "+remain;
        }else summary+="\n途经地块已失控，暂停施工";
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
    static boolean tap(int mapX,int mapY){
        if(!HubSupply.mode() || !active())return false;
        int sx=Tilt381.screenX-x(),sy=Tilt381.screenY-y();
        if(sy>=0 && sy<h() && sx>=0 && sx<w()*(editing?3:1)){
            int[] job=IndustryRules.country(builder).railJob36;
            if(!editing){
                if(job!=null)confirm(job,true);
                else {editing=true;draft=null;CampaignFix.selectHub(-1);note("点起点，再逐格点相邻陆地");}
            }else if(sx<w())reset();
            else if(sx<2*w())draft=undo(draft);
            else if(draft!=null && draft.length>FIRST+1)confirm(draft,false);
            CFG.setRender_3(true);
            return true;
        }
        if(!editing)return false;
        float z=CFG.map.getMapScale().getCurrentScale();
        if(z<=0)return true;
        int next=CFG.game.setProvinceID_HoverAProvince((int)(mapX/z),(int)(mapY/z));
        int[] changed=extend(builder,draft,next,started);
        if(changed!=null){draft=changed;CFG.setRender_3(true);}
        else note("请点未经过的己方相邻陆地");
        return true;
    }
}
