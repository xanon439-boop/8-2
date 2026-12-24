package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
class CFG { static int GAME_WIDTH=1280,GAME_HEIGHT=588; }
class Map382$Layer {Texture texture;}
class MapSupplyOpt399s14 {static void requestImmediateRefresh(){GroundProbe.trace+="R";}}
class SupplyRules {
    static void invalidate(){GroundProbe.trace+="I";}
    static void ensure(){GroundProbe.trace+="E";}
}
class Stats398e {static void queueSupply(){throw new AssertionError("unexpected report");}}
class SeaMap {static void note(String s){throw new AssertionError("unexpected toast");}}
public class GroundProbe {
    static String trace="";
    static void close(float a,float b){assert Math.abs(a-b)<.002f:a+" vs "+b;}
    public static void main(String[] args)throws Exception{
        SupplyView.enter();SupplyView.enter();
        assert trace.equals("RIERIE");
        java.lang.reflect.Field layer=Map382.class.getDeclaredField("railway");
        layer.setAccessible(true);layer.set(null,layer.getType().getDeclaredConstructor().newInstance());
        SpriteBatch b=new SpriteBatch();
        int count=0;
        for(float k:new float[]{0,.06f,.15f,.23f,.37f})
        for(int dx:new int[]{-70,0,130})
        for(float zoom:new float[]{.65f,1,1.7f}){
            Tilt381.drawnK=k;
            float x=220*zoom+dx,y=145*zoom,u=530*zoom+dx,v=300*zoom;
            Map382.railGround399s40(b,x,y,u,v,4,Color.WHITE);
            float[] raw=b.points;
            Map382.railSegment(b,x,y,u,v,4,Color.WHITE);
            float[] road=b.points;
            for(int i:new int[]{0,10}){
                float a=(raw[i]+raw[i+5])/2,c=-(raw[i+1]+raw[i+6])/2;
                close(a,i==0?x:u);close(c,i==0?y:v);
                close(Tilt381.projectedX(a,c),(road[i]+road[i+5])/2);
                close(Tilt381.projectedY(c),-(road[i+1]+road[i+6])/2);
            }
            count++;
        }
        System.out.println("PASS "+count+" projected route pairs and two silent supply refreshes");
    }
}
