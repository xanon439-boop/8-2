package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
class CFG {static int PADDING=5;}
class MenuElement {
    boolean visible=true,clickable=true;
    int pos,height;
    MenuElement(int index,int size){pos=index*size;height=size;}
    boolean getVisible(){return visible;}
    int getHeight(){return height;}
    int getPosY(){return pos;}
    void setPosY(int p){pos=p;}
    void setVisible(boolean v){visible=v;}
    void setClickable(boolean v){clickable=v;}
    void setHeight(int h){height=h;}
}
class Desk348$Mode extends MenuElement {
    boolean sea;
    Desk348$Mode(int i,int size,boolean naval){super(i,size);sea=naval;}
}
public class MenuProbe {
    static void check(int size,boolean desk,boolean stance){
        Set<Integer> keep=new HashSet<>(Arrays.asList(0,1,2,5,8,10,13,15,20,22,23,24,26));
        List<MenuElement> rows=new ArrayList<>();
        for(int i=0;i<30;i++)rows.add(new MenuElement(i,size));
        if(desk)for(boolean naval:new boolean[]{true,false}){
            keep.add(rows.size());rows.add(new Desk348$Mode(rows.size(),size,naval));
        }
        if(stance){keep.add(rows.size());rows.add(new MenuElement(rows.size(),size));}
        List<MenuElement> original=new ArrayList<>(rows);
        TechnologyRetirement.hideRow(rows,4);
        TechnologyRetirement.trimMap399s41(rows);
        GameUiPolish399s9.reorderMapModesElements(rows);
        assert rows.equals(original);
        TreeSet<Integer> tops=new TreeSet<>();
        for(int i=0;i<rows.size();i++){
            MenuElement e=rows.get(i);
            if(keep.contains(i)){
                assert e.visible && e.clickable && e.height==size && tops.add(e.pos):i;
            }else assert !e.visible && !e.clickable && e.height==0 && e.pos<0:i;
        }
        int top=0;
        for(int p:tops){assert p==top:p;top+=size+CFG.PADDING;}
        assert tops.size()==keep.size();
        if(desk && stance)assert tops.size()==16;
    }
    public static void main(String[] args){
        for(int size:new int[]{29,48,76})for(int i=0;i<4;i++)check(size,(i&1)!=0,(i&2)!=0);
        System.out.println("PASS 12 map layouts, exact row identities, no gaps, 16 active, technology hidden");
    }
}
