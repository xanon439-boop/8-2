package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.files.FileHandle;
import java.util.Arrays;
import java.io.*;
import java.lang.reflect.Method;

public class KrParty {
    public static void main(String[] args)throws Exception {
        Scenario_GameData kr=(Scenario_GameData)CFG.deserialize(new FileHandle("/data/kr/test").readBytes());
        PartyOpening399s9b.validate(kr);
        Method summary=PartyChart.class.getDeclaredMethod("share",int.class,int.class);
        summary.setAccessible(true);
        int n=0,total=0,checked=0;
        for(Object row:kr.initialCountrySetup){
            ++n;
            ScenarioSetup.Data d=(ScenarioSetup.Data)row;
            if(d==null||d.partyOpening185==null)continue;
            PartyPolitics.State s=d.partyOpening185;
            total++;
            FrontRoster.viewer=999;
            int[] shown=PartyChart.displayShares(n,s);
            for(int i=0;i<shown.length;i++){
                String value=(String)summary.invoke(null,n,shown[i]);
                if(!value.equals("约 "+PartyPolitics.percent(shown[i]))) throw new AssertionError(value);
                ++checked;
                if((n==52||n==1)&&i==PartyPolitics.incumbent(s))
                    System.out.println("slot="+n+" actual="+PartyPolitics.percent(s.shares[i])+" hover="+value+" details="+PartyPolitics.percent(shown[i]));
            }
            FrontRoster.viewer=n;
            if(!Arrays.equals(s.shares,PartyChart.displayShares(n,s)))throw new AssertionError("domestic vector");
            if(!summary.invoke(null,n,s.shares[0]).equals(PartyPolitics.percent(s.shares[0])))throw new AssertionError("domestic");
        }
        if(total==0)throw new AssertionError("no opening parties");
        System.out.println("D05 KR PASS rows="+total+" checked="+checked);
        for(String name:new String[]{"Law341","LawData400","Advisors","Advisors$Panel","Dip345","Dip400",
                "DipDesk400","DipData400","Diplomacy399s9b","WarDiplomacyRules","WarDiplomacyRules$ClaimState",
                "DecisionsUi","BattlePlans"}){
            Class.forName("age.of.civilizations2.jakowski.lukasz."+name).getDeclaredMethods();
        }
        IndustryRules.Country country=new IndustryRules.Country();
        country.occStart399s9c=new double[]{.5,2,.4,1.15,-15};
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ObjectOutputStream out=new ObjectOutputStream(bytes)){
            out.writeObject(country);
        }
        try(ObjectInputStream in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))){
            IndustryRules.Country copy=(IndustryRules.Country)in.readObject();
            if(!Arrays.equals(copy.occStart399s9c,country.occStart399s9c))throw new AssertionError("lost policy");
        }
        Advisors.Advisor custom=new Advisors.Advisor();
        custom.factorySpeed=-.004;
        if(!"建造 -0.4%".equals(Advisors.effectsText(custom)))throw new AssertionError("format");
        System.out.println("ART PASS class loading, Country serialization, advisor formatting");
    }
}
class FrontRoster {static int viewer=999; static int country(){return viewer;}}
class UnionFlagsToGenerate_Manager {}
