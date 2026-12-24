package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import static age.of.civilizations2.jakowski.lukasz.RailWorks399s36.*;
import static age.of.civilizations2.jakowski.lukasz.SupplyMap399s36.*;

/** Only claim the toolbar or a map press that passed native menu hit testing. */
final class RailTouch399s39 {
    private static int px,py;
    private static boolean bar;
    static boolean blocked;
    private static int[] pressed;
    private static long time;
    public static void reset(){
        pressed=null;bar=false;blocked=false;time=0L;
    }
    private static boolean inside(int u,int v){
        return u>=x() && u<x()+3*w() && v>=y() && v<y()+h();
    }
    static void cancel(){
        pressed=null;
        blocked=true;
    }
    static boolean begin(int u,int v,int pointer){
        cancel();
        if(pointer!=0 || !editing || !active() || draft==null)return false;
        px=u;py=v;time=System.nanoTime();
        bar=inside(u,v);
        if(bar)pressed=draft;
        return bar;
    }
    static boolean map(int u,int v){
        if(editing && u==px && v==py && !bar && draft!=null && active()){
            pressed=draft;
            FieldTouch.cancel();
            LineDrag.cancel();
            return true;
        }
        return false;
    }
    private static boolean near(int u,int v){
        int tolerance=Math.max(14,Math.min(36,CFG.GAME_HEIGHT/36));
        return Math.abs(u-px)<=tolerance && Math.abs(v-py)<=tolerance;
    }
    static boolean move(int u,int v,int pointer){
        if(pressed==null)return false;
        if(pointer!=0 || !near(u,v)){cancel();return false;}
        return true;
    }
    static boolean up(int u,int v,int pointer){
        int[] old=pressed;
        pressed=null;
        if(old==null || pointer!=0 || MapPinch385.suppressMapTap())return false;
        if(old!=draft || !editing || !active() || !near(u,v) ||
            System.nanoTime()-time>700000000L)return true;
        FieldTouch.cancel();
        LineDrag.cancel();
        DivisionTouch.handledMapTap=true;
        Tilt381.point(px,py);
        blocked=false;
        try{
            return RailConstruction399s38.point(bar?0:Tilt381.mx(px,py),bar?0:Tilt381.my(px,py));
        }finally{blocked=true;}
    }

    // Draw in the same pass and coordinate system as the preview line.
    static void choices(SpriteBatch sb,int[] line,float zoom){
        if(!editing || line==null || line!=draft || line.length<=FIRST)return;
        int end=line[line.length-1];
        Province p=province(end);
        if(p==null)return;
        int r=Math.max(6,CFG.GAME_HEIGHT/110);
        outer:for(int k=0;k<p.getNeighboringProvincesSize();k++){
            int id=p.getNeighboringProvinces(k);
            if(!own(builder,id) || !adjacent(id,end))continue;
            for(int i=FIRST;i<line.length;i++)if(line[i]==id)continue outer;
            Province q=province(id);
            int u=RailPos362.x(q,zoom),v=RailPos362.y(q,zoom);
            if(u<0 || u>=CFG.GAME_WIDTH || v<0 || v>=CFG.GAME_HEIGHT)continue;
            rect(sb,u-r,v-r,r*2,r*2,INK);
            rect(sb,u-r+2,v-r+2,r*2-4,r*2-4,TRACE);
        }
    }
}
