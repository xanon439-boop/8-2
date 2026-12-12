package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.Input;
public class KeysProbe {
    static class Detail extends Touch399s6b.Army {
        boolean shown=true;
        boolean open(){return shown;}
        boolean visible(){return shown;}
        void close(){shown=false;}
    }
    public static void main(String[] args){
        CFG.menuManager=null;
        for(int key:new int[]{Input.Keys.ESCAPE,Input.Keys.F1,Input.Keys.BACK}){
            Detail detail=new Detail();
            Touch399s6b.army=detail;
            boolean down=Touch399s6b.keyDown(key), up=Touch399s6b.keyUp(key);
            System.out.println("key="+key+" down="+down+" up="+up+" detailOpen="+detail.shown);
        }
    }
}
