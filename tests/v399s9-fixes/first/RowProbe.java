package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.reflect.*;
import sun.misc.Unsafe;
class AdaptiveUi$Theme {
    static int lastWidth;
    static void rect(SpriteBatch b, int x,int y,int w,int h,Color c) {
        if(h==4)lastWidth=w;
    }
}
class GameUiPolish399s9 {
    static String drawn;
    static String normalizeGlyphs(String x){return x;}
    static void drawBoundedText(SpriteBatch b,String txt,int x,int y,int w,int h,Color c,boolean middle){
        if(txt.endsWith("%"))drawn=txt;
    }
}
class PartyChart {
    static String familyName(Civilization c,PartyPolitics.State st,int i){return "";}
}
class PartyHistory {
    static String badge(PartyPolitics.State st,int i,int turn){return "";}
    static String lastReason(PartyPolitics.State st,int i,int turn){return "";}
}
public class RowProbe {
    static void put(Object target,String key,Object value)throws Exception {
        Field f=target.getClass().getDeclaredField(key);
        f.setAccessible(true);
        f.set(target,value);
    }
    public static void main(String[] args)throws Exception{
        Field field=Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Unsafe u=(Unsafe)field.get(null);
        Touch399s6b.densityOverride=1;
        PartyPanel399s9 owner=(PartyPanel399s9)u.allocateInstance(PartyPanel399s9.class);
        Class<?> rowType=Class.forName(PartyPanel399s9.class.getName()+"$PartyRow");
        MenuElement row=(MenuElement)u.allocateInstance(rowType);
        SpriteBatch batch=(SpriteBatch)u.allocateInstance(SpriteBatch.class);
        put(batch,"color",new Color());
        PartyPolitics.State st=(PartyPolitics.State)u.allocateInstance(PartyPolitics.State.class);
        put(st,"parties",new String[]{"demo"});
        put(st,"banned",new java.util.HashSet<String>());
        put(st,"nominees",new java.util.HashMap<String,Object>());
        put(owner,"state",st);
        put(owner,"pad",8);
        put(row,"owner",owner);
        put(row,"rowHeight",64);
        put(row,"color",Color.WHITE);
        row.setWidth(320);
        for (int share: new int[]{10,30,90,210,215,270,1000}) {
            int[] values=new int[]{share};
            put(st,"shares",values);
            put(owner,"shares",values);
            row.draw(batch,0,0,false,false);
            if(!PartyPolitics.percent(share).equals(GameUiPolish399s9.drawn)
                    || AdaptiveUi$Theme.lastWidth!=Math.round(share*0.3f)) throw new AssertionError(share);
            System.out.printf("raw=%d percent=%s rendered=%s filled=%d/300%n",share,PartyPolitics.percent(share),GameUiPolish399s9.drawn,AdaptiveUi$Theme.lastWidth);
        }
    }
}
