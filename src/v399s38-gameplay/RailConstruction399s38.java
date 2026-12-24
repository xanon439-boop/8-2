package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;
import static age.of.civilizations2.jakowski.lukasz.SupplyMap399s36.*;

/** One native province construction row. Its site is the first point of a new line. */
final class RailConstruction399s38 extends ConstructionRows$BuildButton {
    private final int opened;
    RailConstruction399s38(ConstructionRows$Site site,int pad,int width){
        super(site,"铺设铁路",Images.b_supply,0,pad,width);
        opened=Game_Calendar.TURN_ID;
        refresh();
    }

    static boolean mapMode(){
        return CFG.game!=null && CFG.menuManager!=null && CFG.menuManager.getInGameView() &&
            CFG.viewsManager!=null && (CFG.viewsManager.getActiveViewID()<0 || HubSupply.mode());
    }

    static void append(List<MenuElement> rows,int width){
        int id=BuildingsManager.iBuildInProvinceID;
        if(id<0 || !mapMode() || CFG.SPECTATOR_MODE)return;
        ConstructionRows$Site site=ConstructionRows.selected(id);
        if(site==null || !own(site.civ,id))return;
        for(MenuElement row:rows)if(row instanceof RailConstruction399s38)return;
        int pad=Math.max(2,CFG.PADDING);
        RailConstruction399s38 button=new RailConstruction399s38(site,pad,width);
        int offset=button.getHeight()+pad;
        // Keep every native index (including index zero used by SliderMenu) intact.
        for(MenuElement row:rows)row.setPosY(row.getPosY()+offset);
        rows.add(button);
    }

    private boolean allowed(){
        return opened==Game_Calendar.TURN_ID && location.current() && mapMode() &&
            current()==location.civ && own(location.civ,location.provinceId);
    }
    @Override long stateStamp(){
        if(!allowed())return -1;
        int[] j=IndustryRules.country(location.civ).railJob36;
        return j==null?0:((long)j.length<<32)+j[STEP];
    }
    @Override void refresh(){
        boolean live=allowed();
        setClickable(live);
        int[] j=live?IndustryRules.country(location.civ).railJob36:null;
        setText(j==null?"铺设铁路":"铁路施工");
        status(j==null?null:(j[STEP]-FIRST)+"/"+(j.length-FIRST-1)+" 段");
    }
    @Override protected void buildElementHover(){
        if(!allowed())return;
        int[] j=IndustryRules.country(location.civ).railJob36;
        if(j==null)hover("从本省出发，逐格点选相邻陆地。已有铁路升一级，最高五级。每回合最多使用 3 座民厂。");
        else hover((valid(location.civ,j)?RailDesk399s37.estimate(j,IndustryRules.labor(location.civ).railPool37):
            "线路失控，暂停施工")+"。点击查看或取消工程。");
    }
    @Override protected void actionElement(int index){
        if(!allowed() || !DivisionTouch.inputReady() || SeaMap.specialPicking())return;
        int c=location.civ;
        int[] job=IndustryRules.country(c).railJob36;
        int[] origin=job==null?extend(c,null,location.provinceId,opened):null;
        if(job==null && origin==null)return;
        CFG.menuManager.setVisible_InGame_ProvinceBuild(false,false);
        reset();
        session=CFG.game;builder=c;started=opened;
        if(job!=null){confirm(job,true);return;}
        CampaignFix.selectHub(-1);
        draft=origin;editing=true;
        note("起点已选 · 请逐格点相邻陆地");
        CFG.setRender_3(true);
    }

    static boolean drawing(){
        return editing && draft!=null && session==CFG.game && builder>0 && current()==builder &&
            started==Game_Calendar.TURN_ID && mapMode();
    }
    static boolean showNetwork(){return HubSupply.mode() || drawing();}
    static void ordinaryPreview(SpriteBatch sb){
        if(!drawing() || HubSupply.mode() || CFG.map==null)return;
        saved.set(sb.getColor());
        try{route(sb,draft,CFG.map.getMapScale().getCurrentScale(),true);}
        finally{sb.setColor(saved);}
    }
    static void controls(SpriteBatch sb){
        if(!editing){
            if(session!=CFG.game){session=null;traceGame=null;parent=null;hub=-1;builder=0;}
            return;
        }
        if(!active() || draft==null || sb==null || !sb.isDrawing())return;
        saved.set(sb.getColor());
        try{
            boolean hasEdge=draft.length>FIRST+1;
            button(sb,0,"取消",true);
            button(sb,1,"撤回一格",hasEdge);
            button(sb,2,hasEdge?"确认施工":"点相邻格",hasEdge);
        }finally{sb.setColor(saved);}
    }
    static boolean point(int mx,int my){
        if(!editing || !active() || draft==null || MapPinch385.suppressMapTap() ||
                !Tilt381.tap() || CFG.map.getMapScale().getScaleMode())return false;
        int sx=Tilt381.screenX-x(),sy=Tilt381.screenY-y();
        if(sy>=0 && sy<h() && sx>=0 && sx<w()*3){
            if(sx<w())reset();
            else if(draft.length>FIRST+1){
                if(sx<2*w())draft=undo(draft);
                else confirm(draft,false);
            }
        }else{
            float zoom=CFG.map.getMapScale().getCurrentScale();
            if(zoom<=0)return true;
            int next=CFG.game.setProvinceID_HoverAProvince((int)(mx/zoom),(int)(my/zoom));
            int[] changed=extend(builder,draft,next,started);
            if(changed!=null)draft=changed;
            else note("请点未经过的己方相邻陆地");
        }
        CFG.setRender_3(true);
        return true;
    }
}
