package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.lang.reflect.*;
public class SpiritProbe {
    static void test(boolean inactive,int turns,int end) throws Exception {
        CivBonus_GameData bonus=new CivBonus_GameData();
        bonus.sName="测试"; bonus.BONUS_TYPE=CivBonus_Type.BONUS;
        bonus.iTurnsLeft=turns; bonus.iEndYear=end;
        bonus.systemSpiritInactive=inactive;
        bonus.fModifier_Research=0.1f; bonus.fModifier_DefenseBonus=-0.1f;
        bonus.fModifier_MilitaryUpkeep=-.12f;
        bonus.systemSupplyUse=.12f;
        bonus.sDescription="+测试描述";
        Class<SpiritPanel399s9> type=SpiritPanel399s9.class;
        Constructor<SpiritPanel399s9> ctor=type.getDeclaredConstructor();
        ctor.setAccessible(true);
        SpiritPanel399s9 owner=ctor.newInstance();
        Method bind=type.getDeclaredMethod("bind",Civilization.class,List.class,int.class);
        bind.setAccessible(true);
        bind.invoke(owner,new Civilization(),Collections.singletonList(bonus),0);
        Method update=type.getDeclaredMethod("updateDetailLines",CivBonus_GameData.class,int.class);
        update.setAccessible(true);
        update.invoke(owner,bonus,400);
        System.out.printf("lines=%s colors=%s%n",ScrollProbe.field(owner,"detailLines"),ScrollProbe.field(owner,"detailColors"));
        Object title=ScrollProbe.field(owner,"header");
        Method duration=type.getDeclaredMethod("duration",CivBonus_GameData.class);
        duration.setAccessible(true);
        String label=(String)duration.invoke(null,bonus);
        String count=(String)ScrollProbe.field(title,"count");
        if (!count.equals(inactive?"生效 0/1":"生效 1/1") || label.contains("暂未生效")!=inactive
                || label.contains("永久生效")!=(!inactive && end<=0 && turns<=0)
                || turns>0 && !label.contains(Integer.toString(turns)) || end>0 && !label.contains(Integer.toString(end)))
            throw new AssertionError(count+" "+label);
        List<?> lines=(List<?>)ScrollProbe.field(owner,"detailLines");
        List<?> colors=(List<?>)ScrollProbe.field(owner,"detailColors");
        Object green=ScrollProbe.field(owner,"GREEN"), red=ScrollProbe.field(owner,"RED"), paper=ScrollProbe.field(owner,"PAPER");
        int checked=0;
        for(int i=0;i<lines.size();i++) {
            String l=(String)lines.get(i);
            Object expected=l.startsWith("科研")||l.startsWith("维护")?green:l.startsWith("防御")||l.startsWith("部队补给消耗")?red:paper;
            if (expected!=paper || l.startsWith("+测试")) {
                checked++;
                if (colors.get(i)!=expected) throw new AssertionError(l);
            }
        }
        if (checked!=5) throw new AssertionError(lines);
        update.invoke(owner,bonus,48);
        List<?> wrapped=(List<?>)ScrollProbe.field(owner,"detailLines");
        List<?> palette=(List<?>)ScrollProbe.field(owner,"detailColors");
        int n=0;
        for(int i=0;i<lines.size();i++) {
            StringBuilder rebuilt=new StringBuilder();
            String original=lines.get(i).toString().replace(" ","");
            while(rebuilt.length()<original.length()){
                if (palette.get(n)!=colors.get(i)) throw new AssertionError("wrapped text color "+original);
                rebuilt.append(wrapped.get(n++).toString().replace(" ",""));
            }
            if(!original.equals(rebuilt.toString())) throw new AssertionError("wrapped text "+rebuilt);
        }
        if(n!=wrapped.size()||n<=lines.size())throw new AssertionError(wrapped);
        System.out.printf("inactive=%s turns=%d endYear=%d title=%s duration=%s detail=%s%n",inactive,turns,end,
            ScrollProbe.field(title,"count"), duration.invoke(null,bonus), SpiritRules.detail(bonus).replace('\n','|'));
    }
    public static void main(String[] args)throws Exception{
        Touch399s6b.densityOverride=2;
        test(false,-1,-1);
        test(false,-1,1939);
        test(false,9999,-1);
        test(true,-1,-1);
        test(true,12,1939);
    }
}
